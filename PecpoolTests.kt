package com.pecpool.api.example

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.PrintStream
import java.net.URI
import java.net.http.HttpTimeoutException
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.Flow
import java.util.concurrent.atomic.AtomicInteger

/** Dependency-free offline regression tests. No credentials or network are used. */
fun main(arguments: Array<String>) {
    require(arguments.isEmpty()) { "offline tests accept no arguments" }
    PecpoolTests().runAll()
}

private class PecpoolTests {
    private var passed = 0

    fun runAll() {
        run("signing vector", ::testSigningVector)
        run("canonical request and headers", ::testCanonicalRequestAndHeaders)
        run("RFC 3986 and path encoding", ::testRfc3986AndPathEncoding)
        run("nonce format", ::testNonceFormat)
        run("all endpoint mappings", ::testAllEndpointMappings)
        run("typed response models", ::testTypedResponseModels)
        run("invalid JSON rejection", ::testInvalidJsonRejection)
        run("JSON Unicode and output", ::testJsonUnicodeAndOutput)
        run("explicit API failures", ::testExplicitApiFailures)
        run("Retry-After parsing", ::testRetryAfterParsing)
        run("redirect blocking", ::testRedirectBlocking)
        run("transport error sanitization", ::testTransportErrorSanitization)
        run("bounded response reader", ::testBoundedResponseReader)
        run("input and fixed-origin validation", ::testInputAndFixedOriginValidation)
        run("client close and credential copying", ::testClientCloseAndCredentialCopying)
        run("environment precedence", ::testEnvironmentPrecedence)
        run("environment syntax validation", ::testEnvironmentSyntaxValidation)
        run("environment size and encoding", ::testEnvironmentSizeAndEncoding)
        run("CLI without credentials", ::testCliWithoutCredentials)
        run("repository signing fixture", ::testRepositorySigningFixture)
        run("response header minimization", ::testResponseHeaderMinimization)
        run("model JSON output", ::testModelJsonOutput)
        println("$passed offline test groups passed.")
    }

    private fun testSigningVector() {
        val canonical = PecpoolSigner.createCanonicalString(
            "GET",
            "/v1/snapshot",
            SNAPSHOT_QUERY,
            FIXTURE_TIMESTAMP,
            FIXTURE_NONCE,
            ByteArray(0),
        )
        val expected = "GET\n/v1/snapshot\n$SNAPSHOT_QUERY\n" +
            "$FIXTURE_TIMESTAMP\n$FIXTURE_NONCE\n${PecpoolSigner.EMPTY_BODY_SHA256}"
        assertEquals(expected, canonical, "canonical signing fixture mismatch")
        val secret = FIXTURE_SECRET.toByteArray(StandardCharsets.UTF_8)
        try {
            assertEquals(
                EXPECTED_SIGNATURE,
                PecpoolSigner.createSignature(secret, canonical),
                "signature fixture mismatch",
            )
        } finally {
            secret.fill(0)
        }
        assertEquals(
            PecpoolSigner.EMPTY_BODY_SHA256,
            PecpoolSigner.sha256Hex(ByteArray(0)),
            "empty body hash mismatch",
        )
    }

    private fun testCanonicalRequestAndHeaders() {
        val canonical = PecpoolSigner.createCanonicalString(
            "get",
            "/v1/ping",
            "",
            FIXTURE_TIMESTAMP,
            "12345678",
            ByteArray(0),
        )
        assertEquals(
            "GET\n/v1/ping\n\n$FIXTURE_TIMESTAMP\n12345678\n${PecpoolSigner.EMPTY_BODY_SHA256}",
            canonical,
            "empty query canonicalization mismatch",
        )
        assertFalse(canonical.endsWith('\n'), "canonical string has a trailing newline")
        assertFalse('\r' in canonical, "canonical string contains CR")

        val secret = FIXTURE_SECRET.toByteArray(StandardCharsets.UTF_8)
        try {
            val authentication = PecpoolSigner.createAuthenticationHeaders(
                FIXTURE_KEY,
                secret,
                "GET",
                "/v1/snapshot",
                SNAPSHOT_QUERY,
                FIXTURE_TIMESTAMP,
                FIXTURE_NONCE,
                ByteArray(0),
            )
            assertEquals(FIXTURE_KEY, authentication.asMap()["X-PECPool-Key"], "key mismatch")
            assertEquals(EXPECTED_SIGNATURE, authentication.signature, "signature mismatch")
            assertEquals(
                "AuthenticationHeaders[redacted]",
                authentication.toString(),
                "authentication was printable",
            )
        } finally {
            secret.fill(0)
        }
        expectThrows<IllegalArgumentException> {
            PecpoolSigner.createCanonicalString(
                "GET\nPOST",
                "/v1/ping",
                "",
                1,
                "12345678",
                ByteArray(0),
            )
        }
    }

    private fun testRfc3986AndPathEncoding() {
        val query = PecpoolSigner.buildQueryString(
            listOf(
                PecpoolSigner.QueryParameter("space", "a b"),
                PecpoolSigner.QueryParameter("reserved", "!'()*~"),
                PecpoolSigner.QueryParameter("slash", "a/b"),
                PecpoolSigner.QueryParameter("plus", "a+b"),
                PecpoolSigner.QueryParameter("unicode", "☃"),
            ),
        )
        assertEquals(
            "space=a%20b&reserved=%21%27%28%29%2A~&slash=a%2Fb&plus=a%2Bb&unicode=%E2%98%83",
            query,
            "ordered query encoding mismatch",
        )
        assertEquals("%2E", PecpoolSigner.encodePathSegment("."), "single dot mismatch")
        assertEquals("%2E%2E", PecpoolSigner.encodePathSegment(".."), "double dot mismatch")
        expectThrows<IllegalArgumentException> { PecpoolSigner.encodeRfc3986("\uD800") }
    }

    private fun testNonceFormat() {
        val first = PecpoolSigner.generateNonce()
        val second = PecpoolSigner.generateNonce()
        assertTrue(first.matches(Regex("[0-9a-f]{32}")), "first nonce format mismatch")
        assertTrue(second.matches(Regex("[0-9a-f]{32}")), "second nonce format mismatch")
        assertFalse(first == second, "secure nonces repeated")
    }

    private fun testAllEndpointMappings() {
        val requests = mutableListOf<PecpoolTransport.Request>()
        val transport = PecpoolTransport { request ->
            requests += request
            jsonResponse(200, body = "{\"success\":true,\"data\":null}")
        }
        fixtureClient(transport).use { client ->
            client.ping()
            client.farm()
            client.monitor()
            client.accounts()
            client.accountSummary("acct")
            client.accountMonitor("acct")
            client.workers("acct")
            client.miners("acct")
            client.earnings("acct")
            client.payouts("acct")
            client.accountHashrateChart("acct")
            client.workerHashrateChart("acct", "worker")
            client.minerHashrateChart("acct", "miner")
            client.snapshot()
        }
        val expected = listOf(
            "https://api.pecpool.com/v1/ping",
            "https://api.pecpool.com/v1/farm",
            "https://api.pecpool.com/v1/monitor",
            "https://api.pecpool.com/v1/accounts",
            "https://api.pecpool.com/v1/accounts/acct/summary",
            "https://api.pecpool.com/v1/accounts/acct/monitor?workersPage=1&workersPageSize=100&minersPage=1&minersPageSize=100&hours=24",
            "https://api.pecpool.com/v1/accounts/acct/workers?page=1&pageSize=100&includeCharts=false&hours=24",
            "https://api.pecpool.com/v1/accounts/acct/miners?page=1&pageSize=100&includeCharts=false&hours=24",
            "https://api.pecpool.com/v1/accounts/acct/earnings?page=1&pageSize=100",
            "https://api.pecpool.com/v1/accounts/acct/payouts?page=1&pageSize=100",
            "https://api.pecpool.com/v1/accounts/acct/charts/hashrate?hours=24",
            "https://api.pecpool.com/v1/accounts/acct/workers/worker/charts/hashrate?hours=24",
            "https://api.pecpool.com/v1/accounts/acct/miners/miner/charts/hashrate?hours=24",
            "https://api.pecpool.com/v1/snapshot?hours=24&includeCharts=true&earningsPageSize=100&payoutsPageSize=100",
        )
        assertEquals(expected.size, requests.size, "endpoint request count mismatch")
        expected.indices.forEach { index ->
            val request = requests[index]
            assertEquals(expected[index], request.uri.toString(), "endpoint URI mismatch")
            assertEquals(FIXTURE_KEY, request.headers["X-PECPool-Key"], "endpoint key mismatch")
            assertEquals("identity", request.headers["Accept-Encoding"], "content coding mismatch")
            val rawQuery = request.uri.rawQuery ?: ""
            val signed = PecpoolSigner.createCanonicalString(
                "GET",
                request.uri.rawPath,
                rawQuery,
                FIXTURE_TIMESTAMP,
                FIXTURE_NONCE,
                ByteArray(0),
            )
            val secret = FIXTURE_SECRET.toByteArray(StandardCharsets.UTF_8)
            try {
                assertEquals(
                    PecpoolSigner.createSignature(secret, signed),
                    request.headers["X-PECPool-Signature"],
                    "endpoint signature mismatch",
                )
            } finally {
                secret.fill(0)
            }
        }
    }

    private fun testTypedResponseModels() {
        val miners = """
            {"success":true,"data":[{"minerKey":"m-1","temperature":71,
            "accepted":9223372036854775807,"hashrateTHs":123.5,
            "lastSeenUtc":"2026-08-26T00:00:00Z"}],
            "pagination":{"page":1,"pageSize":100,"totalRows":1,"totalPages":1,
            "hasNextPage":false}}
        """.trimIndent()
        fixtureClient(PecpoolTransport { jsonResponse(200, body = miners) }).use { client ->
            val response = client.miners("acct")
            assertEquals("m-1", response.data?.single()?.minerKey, "miner key mismatch")
            assertEquals(71, response.data?.single()?.temperature, "temperature mismatch")
            assertEquals(Long.MAX_VALUE, response.data?.single()?.accepted, "long mismatch")
            assertEquals(1L, response.pagination?.totalRows, "pagination mismatch")
        }

        val earningBody =
            "{\"success\":true,\"data\":[{\"earnBTC\":\"0.00010000\"," +
                "\"dateUtc\":\"2026-08-26T00:00:00Z\"}]}"
        fixtureClient(PecpoolTransport { jsonResponse(200, body = earningBody) }).use { client ->
            assertEquals(
                "0.00010000",
                client.earnings("acct").data?.single()?.earnBTC,
                "money string mismatch",
            )
        }
    }

    private fun testInvalidJsonRejection() {
        val invalid = listOf(
            "{\"success\":true,\"data\":{\"farmName\":1}}",
            "{\"success\":true,\"Success\":false}",
            "{\"success\":true,\"success\":false}",
            "{\"success\":true,\"data\":{\"hashrateTHs\":1e400}}",
            "{\"success\":true} {\"success\":false}",
            "null",
            "\"not-an-object\"",
            "[".repeat(130) + "0" + "]".repeat(130),
        )
        invalid.forEach { body ->
            fixtureClient(PecpoolTransport { jsonResponse(200, body = body) }).use { client ->
                val exception = expectPecpool(client::farm)
                assertEquals("INVALID_RESPONSE", exception.code, "invalid JSON code mismatch")
                assertTrue(exception.cause == null, "low-level cause was retained")
            }
        }
        fixtureClient(
            PecpoolTransport { jsonResponse(200, body = "{\"success\":true,\"data\":[null]}") },
        ).use { client ->
            assertEquals("INVALID_RESPONSE", expectPecpool(client::accounts).code, "null item accepted")
        }
    }

    private fun testJsonUnicodeAndOutput() {
        val value = SimpleJson.parse(
            "{\"text\":\"snowman ☃ and \\uD83D\\uDE80\",\"number\":1.25}"
                .toByteArray(StandardCharsets.UTF_8),
        )
        val encoded = SimpleJson.stringify(value, pretty = true)
        val roundTrip = SimpleJson.parse(encoded.toByteArray(StandardCharsets.UTF_8))
        assertEquals(value, roundTrip, "JSON Unicode round trip mismatch")
        expectThrows<SimpleJson.JsonFormatException> {
            SimpleJson.parse("{\"text\":\"\\uD800\"}".toByteArray(StandardCharsets.UTF_8))
        }
        expectThrows<IllegalArgumentException> {
            SimpleJson.stringify(Double.POSITIVE_INFINITY, pretty = false)
        }
    }

    private fun testExplicitApiFailures() {
        val privateText = "private-test-detail"
        val body = "{\"success\":false,\"errorCode\":\"RATE_LIMITED\"," +
            "\"message\":\"$privateText\",\"retryAfterSeconds\":10," +
            "\"serverTimeUtc\":\"2026-08-26T00:00:00Z\"}"
        val calls = AtomicInteger()
        fixtureClient(PecpoolTransport {
            calls.incrementAndGet()
            jsonResponse(429, mapOf("Retry-After" to listOf("11")), body)
        }).use { client ->
            val exception = expectPecpool(client::ping)
            assertEquals(1, calls.get(), "rate-limit request was retried")
            assertEquals(429, exception.statusCode, "rate-limit status mismatch")
            assertEquals("RATE_LIMITED", exception.code, "rate-limit code mismatch")
            assertEquals(11L, exception.retryAfterSeconds, "Retry-After mismatch")
            assertFalse(privateText in exception.message.orEmpty(), "private error detail leaked")
        }
        fixtureClient(
            PecpoolTransport {
                jsonResponse(200, body = "{\"success\":false,\"errorCode\":\"INVALID_SIGNATURE\"}")
            },
        ).use { client ->
            assertEquals("INVALID_SIGNATURE", expectPecpool(client::ping).code, "failure code mismatch")
        }
    }

    private fun testRetryAfterParsing() {
        val now = Instant.parse("2026-08-26T00:00:00Z")
        assertEquals(15L, PecpoolClient.parseRetryAfter("15", now), "delta mismatch")
        val date = DateTimeFormatter.RFC_1123_DATE_TIME.format(now.plusSeconds(16).atZone(ZoneOffset.UTC))
        assertEquals(16L, PecpoolClient.parseRetryAfter(date, now), "date mismatch")
        assertEquals(null, PecpoolClient.parseRetryAfter("-1", now), "negative accepted")
        assertEquals(null, PecpoolClient.parseRetryAfter("invalid", now), "invalid accepted")
    }

    private fun testRedirectBlocking() {
        val calls = AtomicInteger()
        fixtureClient(PecpoolTransport {
            calls.incrementAndGet()
            PecpoolTransport.Response(
                302,
                mapOf("Location" to listOf("https://example.invalid/redirect")),
                CloseFailingInputStream("{}"),
            )
        }).use { client ->
            val exception = expectPecpool(client::ping)
            assertEquals(1, calls.get(), "redirect caused another call")
            assertEquals(302, exception.statusCode, "redirect status mismatch")
            assertEquals("REDIRECT_BLOCKED", exception.code, "redirect code mismatch")
            assertTrue(exception.suppressed.isEmpty(), "close detail was retained")
        }
    }

    private fun testTransportErrorSanitization() {
        val privateText = "private-network-detail"
        fixtureClient(PecpoolTransport { throw IOException(privateText) }).use { client ->
            val exception = expectPecpool(client::ping)
            assertEquals("TRANSPORT_ERROR", exception.code, "transport code mismatch")
            assertFalse(privateText in exception.message.orEmpty(), "transport detail leaked")
            assertTrue(exception.cause == null, "transport cause retained")
        }
    }

    private fun testBoundedResponseReader() {
        val exact = PecpoolClient.readBounded(
            ByteArrayInputStream("12345678".toByteArray(StandardCharsets.UTF_8)),
            8,
        )
        assertEquals("12345678", exact.toString(StandardCharsets.UTF_8), "exact limit failed")
        expectThrows<PecpoolClient.ResponseTooLargeException> {
            PecpoolClient.readBounded(
                ByteArrayInputStream("123456789".toByteArray(StandardCharsets.UTF_8)),
                8,
            )
        }

        val subscriber = PecpoolTransport.Jdk.BoundedBodySubscriber(8)
        subscriber.onSubscribe(TestSubscription())
        subscriber.onNext(listOf(ByteBuffer.wrap("12345678".toByteArray(StandardCharsets.UTF_8))))
        subscriber.onComplete()
        assertEquals(
            "12345678",
            subscriber.body.toCompletableFuture().join().toString(StandardCharsets.UTF_8),
            "transport body limit failed",
        )

        val subscription = TestSubscription()
        val oversized = PecpoolTransport.Jdk.BoundedBodySubscriber(8)
        oversized.onSubscribe(subscription)
        oversized.onNext(listOf(ByteBuffer.wrap("123456789".toByteArray(StandardCharsets.UTF_8))))
        val completion = expectThrows<CompletionException> {
            oversized.body.toCompletableFuture().join()
        }
        assertTrue(
            completion.cause is PecpoolTransport.ResponseTooLargeIOException,
            "bounded signal mismatch",
        )
        assertTrue(subscription.cancelled, "oversized response was not cancelled")

        val stalled = CompletableFuture<Any>()
        expectThrows<HttpTimeoutException> {
            PecpoolTransport.Jdk.awaitExchange(stalled, Duration.ofMillis(1))
        }
        assertTrue(stalled.isCancelled, "timed-out exchange was not cancelled")
    }

    private fun testInputAndFixedOriginValidation() {
        expectThrows<IllegalArgumentException> {
            PecpoolClient(FIXTURE_KEY, FIXTURE_SECRET.toByteArray(), Duration.ZERO)
        }
        expectThrows<IllegalArgumentException> {
            PecpoolClient("unsafe\nkey", FIXTURE_SECRET.toByteArray(), Duration.ofSeconds(30))
        }
        assertEquals(
            URI.create("https://api.pecpool.com/v1/ping"),
            PecpoolClient.buildVerifiedUri("/v1/ping", ""),
            "fixed URI mismatch",
        )
        expectThrows<IllegalArgumentException> {
            PecpoolClient.buildVerifiedUri("https://example.invalid/v1/ping", "")
        }
        fixtureClient(PecpoolTransport { jsonResponse(200, body = "{\"success\":true}") }).use {
            client ->
            expectThrows<IllegalArgumentException> { client.workers("acct", page = 0) }
            client.workerHashrateChart("farm/a b!'()*~", "..")
        }
    }

    private fun testClientCloseAndCredentialCopying() {
        val callerSecret = FIXTURE_SECRET.toByteArray(StandardCharsets.UTF_8)
        val client = PecpoolClient(
            FIXTURE_KEY,
            callerSecret,
            Duration.ofSeconds(30),
            PecpoolTransport { jsonResponse(200, body = "{\"success\":true}") },
            fixedClock(),
            PecpoolClient.NonceSource { FIXTURE_NONCE },
        )
        callerSecret.fill(0)
        client.ping()
        client.close()
        assertTrue(client.credentialsClearedForTest(), "client secret was not cleared")
        assertEquals("CLIENT_CLOSED", expectPecpool(client::ping).code, "closed code mismatch")
        client.close()
    }

    private fun testEnvironmentPrecedence() {
        val file = Files.createTempFile("pecpool-kotlin-env", ".txt")
        try {
            Files.writeString(
                file,
                "\uFEFFPECPOOL_API_KEY=file-key\n" +
                    "PECPOOL_API_SECRET='file-secret'\n" +
                    "PECPOOL_API_TIMEOUT=25\nUNRELATED=value\n",
                StandardCharsets.UTF_8,
            )
            val configuration = Environment.load(file, mapOf("PECPOOL_API_KEY" to "process-key"))
            assertEquals("process-key", configuration.apiKey, "precedence mismatch")
            assertEquals("file-secret", configuration.apiSecret, "quoted secret mismatch")
            assertEquals("25", configuration.timeout, "timeout mismatch")
            assertFalse("process-key" in configuration.toString(), "API key was printable")
            assertFalse("file-secret" in configuration.toString(), "secret was printable")
        } finally {
            Files.deleteIfExists(file)
        }
    }

    private fun testEnvironmentSyntaxValidation() {
        listOf(
            "PECPOOL_API_KEY=one\nPECPOOL_API_KEY=two\n",
            "PECPOOL_API_SECRET=\"unmatched\n",
            "invalid-line\n",
            "PECPOOL_API_KEY=one\rbad\n",
        ).forEach { content ->
            val file = Files.createTempFile("pecpool-kotlin-env-invalid", ".txt")
            try {
                Files.writeString(file, content, StandardCharsets.UTF_8)
                expectThrows<Environment.ConfigurationException> { Environment.load(file, emptyMap()) }
            } finally {
                Files.deleteIfExists(file)
            }
        }
        val absent = Path.of("missing-pecpool-env-${System.nanoTime()}")
        assertEquals(null, Environment.load(absent, emptyMap()).apiKey, "missing file was not empty")
    }

    private fun testEnvironmentSizeAndEncoding() {
        val large = Files.createTempFile("pecpool-kotlin-env-large", ".txt")
        val invalid = Files.createTempFile("pecpool-kotlin-env-utf8", ".txt")
        try {
            Files.write(large, ByteArray(Environment.MAXIMUM_ENVIRONMENT_FILE_BYTES + 1))
            expectThrows<Environment.ConfigurationException> { Environment.load(large, emptyMap()) }
            Files.write(invalid, byteArrayOf(0xff.toByte()))
            expectThrows<Environment.ConfigurationException> { Environment.load(invalid, emptyMap()) }
        } finally {
            Files.deleteIfExists(large)
            Files.deleteIfExists(invalid)
        }
    }

    private fun testCliWithoutCredentials() {
        val output = ByteArrayOutputStream()
        val errors = ByteArrayOutputStream()
        PrintStream(output, true, StandardCharsets.UTF_8).use { stdout ->
            PrintStream(errors, true, StandardCharsets.UTF_8).use { stderr ->
                assertEquals(0, Main.run(arrayOf("--help"), stdout, stderr), "help exit mismatch")
                assertTrue("PECPool API Kotlin Example" in output.toString(StandardCharsets.UTF_8), "help missing")
                output.reset()
                errors.reset()
                assertEquals(0, Main.run(arrayOf("self-test"), stdout, stderr), "self-test mismatch")
                assertTrue("passed" in output.toString(StandardCharsets.UTF_8), "self-test output missing")
                output.reset()
                errors.reset()
                assertEquals(2, Main.run(arrayOf("unknown"), stdout, stderr), "unknown exit mismatch")
                assertTrue("unknown command" in errors.toString(StandardCharsets.UTF_8), "unknown missing")
                output.reset()
                errors.reset()
                assertEquals(2, Main.run(arrayOf("ping", "extra"), stdout, stderr), "validation mismatch")
                assertTrue("Command error" in errors.toString(StandardCharsets.UTF_8), "validation order mismatch")
            }
        }
    }

    private fun testRepositorySigningFixture() {
        val fixture = SimpleJson.parse(Files.readAllBytes(Path.of("signing-test-vector.json")))
        assertTrue(fixture is Map<*, *>, "signing fixture is not an object")
        fixture as Map<*, *>
        assertEquals("GET", fixture["method"], "fixture method mismatch")
        assertEquals(SNAPSHOT_QUERY, fixture["queryString"], "fixture query mismatch")
        assertEquals(EXPECTED_SIGNATURE, fixture["signature"], "fixture signature mismatch")
        assertTrue(
            "not PECPool credentials" in fixture["description"].toString(),
            "fixture safety description missing",
        )
    }

    private fun testResponseHeaderMinimization() {
        PecpoolTransport.Jdk(Duration.ofSeconds(1))
        assertEquals(
            "true",
            System.getProperty("jdk.httpclient.disableRetryConnect"),
            "JDK connection retry switch mismatch",
        )
        val response = PecpoolTransport.Response(
            429,
            mapOf(
                "Retry-After" to listOf("10"),
                "Set-Cookie" to listOf("private=value"),
                "X-Internal" to listOf("private"),
            ),
            ByteArrayInputStream(ByteArray(0)),
        )
        response.use {
            assertEquals(setOf("Retry-After"), it.headers.keys, "unsafe headers retained")
            assertFalse("private" in it.toString(), "response details printable")
        }
    }

    private fun testModelJsonOutput() {
        val model = ApiResponse(
            success = true,
            data = PingDto(
                service = "pecpool-api",
                version = "v1",
                serverTimeUtc = Instant.parse("2026-08-26T00:00:00Z"),
            ),
        )
        val json = PecpoolJson.toJson(model, pretty = true)
        assertTrue("\"success\": true" in json, "response status missing")
        assertTrue("\"service\": \"pecpool-api\"" in json, "model field missing")
        assertTrue("2026-08-26T00:00:00Z" in json, "timestamp missing")
    }

    private fun fixtureClient(transport: PecpoolTransport): PecpoolClient {
        val secret = FIXTURE_SECRET.toByteArray(StandardCharsets.UTF_8)
        return try {
            PecpoolClient(
                FIXTURE_KEY,
                secret,
                Duration.ofSeconds(30),
                transport,
                fixedClock(),
                PecpoolClient.NonceSource { FIXTURE_NONCE },
            )
        } finally {
            secret.fill(0)
        }
    }

    private fun fixedClock(): Clock =
        Clock.fixed(Instant.ofEpochSecond(FIXTURE_TIMESTAMP), ZoneOffset.UTC)

    private fun jsonResponse(
        status: Int,
        headers: Map<String, List<String>> = emptyMap(),
        body: String,
    ): PecpoolTransport.Response = PecpoolTransport.Response(
        status,
        headers,
        ByteArrayInputStream(body.toByteArray(StandardCharsets.UTF_8)),
    )

    private fun run(name: String, test: () -> Unit) {
        try {
            test()
            passed++
        } catch (exception: Exception) {
            throw AssertionError("offline test failed: $name", exception)
        } catch (error: AssertionError) {
            throw AssertionError("offline test failed: $name", error)
        }
    }

    private fun expectPecpool(operation: () -> Unit): PecpoolException {
        try {
            operation()
        } catch (exception: PecpoolException) {
            return exception
        }
        throw AssertionError("expected PecpoolException")
    }

    private inline fun <reified T : Throwable> expectThrows(operation: () -> Unit): T {
        try {
            operation()
        } catch (exception: Throwable) {
            if (exception is T) {
                return exception
            }
            throw AssertionError("expected ${T::class.java.name}, got $exception", exception)
        }
        throw AssertionError("expected ${T::class.java.name}")
    }

    private fun assertTrue(condition: Boolean, message: String) {
        if (!condition) {
            throw AssertionError(message)
        }
    }

    private fun assertFalse(condition: Boolean, message: String) = assertTrue(!condition, message)

    private fun assertEquals(expected: Any?, actual: Any?, message: String) {
        if (expected != actual) {
            throw AssertionError("$message: expected=$expected, actual=$actual")
        }
    }

    private class CloseFailingInputStream(value: String) : InputStream() {
        private val delegate = ByteArrayInputStream(value.toByteArray(StandardCharsets.UTF_8))

        override fun read(): Int = delegate.read()

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            delegate.read(buffer, offset, length)

        override fun close() {
            throw IOException("private-close-detail")
        }
    }

    private class TestSubscription : Flow.Subscription {
        var cancelled: Boolean = false
            private set

        override fun request(count: Long) {
            require(count > 0) { "subscriber requested a nonpositive item count" }
        }

        override fun cancel() {
            cancelled = true
        }
    }

    private companion object {
        const val FIXTURE_KEY: String = "fixture_key_not_a_real_credential"
        const val FIXTURE_SECRET: String = "test-secret"
        const val FIXTURE_TIMESTAMP: Long = 1_780_000_000
        const val FIXTURE_NONCE: String = "8f3c1f0e9d4a4a0c9b2a1f7d6e5c4b3a"
        const val SNAPSHOT_QUERY: String =
            "hours=24&includeCharts=true&earningsPageSize=100&payoutsPageSize=100"
        const val EXPECTED_SIGNATURE: String =
            "7fbe58a4ac76d7f17cd289449665cf0f2ba9b3745a106b5672c3bd96f0db95a2"
    }
}
