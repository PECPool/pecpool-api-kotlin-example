package com.pecpool.api.example

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/** A fixed-origin typed client for every published PECPool API v1 endpoint. */
class PecpoolClient internal constructor(
    apiKey: String,
    apiSecret: ByteArray,
    timeout: Duration,
    private val transport: PecpoolTransport,
    private val clock: Clock,
    private val nonceSource: NonceSource,
) : AutoCloseable {
    private val credentialLock = ReentrantReadWriteLock()
    private val apiKey: String
    private val timeout: Duration
    private var apiSecret: ByteArray
    private var closed = false

    init {
        val checkedTimeout = requireTimeout(timeout)
        require(apiSecret.isNotEmpty()) { "API secret must not be empty" }
        PecpoolSigner.createAuthenticationHeaders(
            apiKey,
            apiSecret,
            "GET",
            "/v1/ping",
            "",
            1,
            "12345678",
            EMPTY_BODY,
        )
        this.timeout = checkedTimeout
        this.apiKey = apiKey
        this.apiSecret = apiSecret.copyOf()
    }

    @JvmOverloads
    constructor(
        apiKey: String,
        apiSecret: ByteArray,
        timeout: Duration = Duration.ofSeconds(30),
    ) : this(
        apiKey,
        apiSecret,
        requireTimeout(timeout),
        PecpoolTransport.Jdk(requireTimeout(timeout)),
        Clock.systemUTC(),
        NonceSource(PecpoolSigner::generateNonce),
    )

    @Throws(PecpoolException::class, InterruptedException::class)
    fun ping(): ApiResponse<PingDto> = doGet("/v1/ping", emptyList(), PecpoolJson::decodePing)

    @Throws(PecpoolException::class, InterruptedException::class)
    fun farm(): ApiResponse<FarmDto> = doGet("/v1/farm", emptyList(), PecpoolJson::decodeFarm)

    @Throws(PecpoolException::class, InterruptedException::class)
    fun monitor(): ApiResponse<MonitorDto> =
        doGet("/v1/monitor", emptyList(), PecpoolJson::decodeMonitor)

    @Throws(PecpoolException::class, InterruptedException::class)
    fun accounts(): ApiResponse<List<AccountSummaryDto>> =
        doGet("/v1/accounts", emptyList(), PecpoolJson::decodeAccountSummaryList)

    @Throws(PecpoolException::class, InterruptedException::class)
    fun accountSummary(account: String): ApiResponse<AccountSummaryDto> {
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}/summary"
        return doGet(path, emptyList(), PecpoolJson::decodeAccountSummary)
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun accountMonitor(
        account: String,
        workersPage: Int = 1,
        workersPageSize: Int = 100,
        minersPage: Int = 1,
        minersPageSize: Int = 100,
        hours: Int = 24,
    ): ApiResponse<AccountMonitorDto> {
        requirePositiveValues(workersPage, workersPageSize, minersPage, minersPageSize, hours)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}/monitor"
        return doGet(
            path,
            listOf(
                query("workersPage", workersPage),
                query("workersPageSize", workersPageSize),
                query("minersPage", minersPage),
                query("minersPageSize", minersPageSize),
                query("hours", hours),
            ),
            PecpoolJson::decodeAccountMonitor,
        )
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun workers(
        account: String,
        page: Int = 1,
        pageSize: Int = 100,
        includeCharts: Boolean = false,
        hours: Int = 24,
    ): ApiResponse<List<WorkerDto>> {
        requirePositiveValues(page, pageSize, hours)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}/workers"
        return doGet(
            path,
            listOf(
                query("page", page),
                query("pageSize", pageSize),
                query("includeCharts", includeCharts.toString()),
                query("hours", hours),
            ),
            PecpoolJson::decodeWorkerList,
        )
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun miners(
        account: String,
        page: Int = 1,
        pageSize: Int = 100,
        includeCharts: Boolean = false,
        hours: Int = 24,
    ): ApiResponse<List<MinerDto>> {
        requirePositiveValues(page, pageSize, hours)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}/miners"
        return doGet(
            path,
            listOf(
                query("page", page),
                query("pageSize", pageSize),
                query("includeCharts", includeCharts.toString()),
                query("hours", hours),
            ),
            PecpoolJson::decodeMinerList,
        )
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun earnings(
        account: String,
        page: Int = 1,
        pageSize: Int = 100,
    ): ApiResponse<List<EarningDto>> {
        requirePositiveValues(page, pageSize)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}/earnings"
        return doGet(
            path,
            listOf(query("page", page), query("pageSize", pageSize)),
            PecpoolJson::decodeEarningList,
        )
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun payouts(
        account: String,
        page: Int = 1,
        pageSize: Int = 100,
    ): ApiResponse<List<PayoutDto>> {
        requirePositiveValues(page, pageSize)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}/payouts"
        return doGet(
            path,
            listOf(query("page", page), query("pageSize", pageSize)),
            PecpoolJson::decodePayoutList,
        )
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun accountHashrateChart(
        account: String,
        hours: Int = 24,
    ): ApiResponse<List<ChartPointDto>> {
        requirePositiveValues(hours)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}/charts/hashrate"
        return doGet(path, listOf(query("hours", hours)), PecpoolJson::decodeChartPointList)
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun workerHashrateChart(
        account: String,
        worker: String,
        hours: Int = 24,
    ): ApiResponse<List<ChartPointDto>> {
        requirePositiveValues(hours)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}" +
            "/workers/${PecpoolSigner.encodePathSegment(worker)}/charts/hashrate"
        return doGet(path, listOf(query("hours", hours)), PecpoolJson::decodeChartPointList)
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun minerHashrateChart(
        account: String,
        minerKey: String,
        hours: Int = 24,
    ): ApiResponse<List<ChartPointDto>> {
        requirePositiveValues(hours)
        val path = "/v1/accounts/${PecpoolSigner.encodePathSegment(account)}" +
            "/miners/${PecpoolSigner.encodePathSegment(minerKey)}/charts/hashrate"
        return doGet(path, listOf(query("hours", hours)), PecpoolJson::decodeChartPointList)
    }

    @JvmOverloads
    @Throws(PecpoolException::class, InterruptedException::class)
    fun snapshot(
        hours: Int = 24,
        includeCharts: Boolean = true,
        earningsPageSize: Int = 100,
        payoutsPageSize: Int = 100,
    ): ApiResponse<SnapshotDto> {
        requirePositiveValues(hours, earningsPageSize, payoutsPageSize)
        return doGet(
            "/v1/snapshot",
            listOf(
                query("hours", hours),
                query("includeCharts", includeCharts.toString()),
                query("earningsPageSize", earningsPageSize),
                query("payoutsPageSize", payoutsPageSize),
            ),
            PecpoolJson::decodeSnapshot,
        )
    }

    override fun close() {
        credentialLock.write {
            if (!closed) {
                apiSecret.fill(0)
                closed = true
            }
        }
    }

    internal fun credentialsClearedForTest(): Boolean = credentialLock.read {
        closed && apiSecret.all { it == 0.toByte() }
    }

    @Throws(PecpoolException::class, InterruptedException::class)
    private fun <T> doGet(
        path: String,
        parameters: List<PecpoolSigner.QueryParameter>,
        decoder: PecpoolJson.Decoder<T>,
    ): ApiResponse<T> {
        val credentials = copyCredentials()
        try {
            val queryString = PecpoolSigner.buildQueryString(parameters)
            val authentication = try {
                PecpoolSigner.createAuthenticationHeaders(
                    credentials.apiKey,
                    credentials.apiSecret,
                    "GET",
                    path,
                    queryString,
                    clock.instant().epochSecond,
                    nonceSource.create(),
                    EMPTY_BODY,
                )
            } catch (_: RuntimeException) {
                throw failure("could not create the signed request", 0, "SIGNING_ERROR")
            }
            val uri = buildVerifiedUri(path, queryString)
            val headers = linkedMapOf(
                "Accept" to "application/json",
                "Accept-Encoding" to "identity",
                "User-Agent" to "pecpool-api-kotlin-example/1.0",
            )
            headers.putAll(authentication.asMap())

            val response = try {
                transport.execute(PecpoolTransport.Request(uri, headers.toMap(), timeout))
            } catch (exception: InterruptedException) {
                throw exception
            } catch (_: PecpoolTransport.ResponseTooLargeIOException) {
                throw failure(
                    "the PECPool API response exceeded the client safety limit",
                    0,
                    "RESPONSE_TOO_LARGE",
                )
            } catch (_: IOException) {
                throw failure(
                    "the PECPool API request failed before a complete response was received",
                    0,
                    "TRANSPORT_ERROR",
                )
            } catch (_: RuntimeException) {
                throw failure(
                    "the PECPool API request failed before a complete response was received",
                    0,
                    "TRANSPORT_ERROR",
                )
            }

            try {
                val received = response
                val statusCode = received.statusCode
                if (statusCode !in 100..599) {
                    throw failure(
                        "the PECPool API transport returned an invalid response",
                        0,
                        "INVALID_RESPONSE",
                    )
                }
                val responseBody = received.body ?: throw failure(
                    "the PECPool API transport returned an invalid response",
                    statusCode,
                    "INVALID_RESPONSE",
                )
                val body = try {
                    readBounded(responseBody, MAXIMUM_RESPONSE_BYTES)
                } catch (_: ResponseTooLargeException) {
                    throw failure(
                        "the PECPool API response exceeded the client safety limit",
                        statusCode,
                        "RESPONSE_TOO_LARGE",
                    )
                } catch (_: IOException) {
                    throw failure(
                        "the PECPool API response could not be read",
                        statusCode,
                        "INVALID_RESPONSE",
                    )
                }
                try {
                    if (statusCode !in 200..299) {
                        throw createApiFailure(statusCode, received, body)
                    }
                    val parsed = try {
                        PecpoolJson.decodeApiResponse(body, decoder)
                    } catch (_: SimpleJson.JsonFormatException) {
                        throw failure(
                            "the PECPool API returned an invalid JSON response",
                            statusCode,
                            "INVALID_RESPONSE",
                        )
                    }
                    if (parsed.success == false) {
                        throw createApiFailure(statusCode, received, body)
                    }
                    return parsed
                } finally {
                    body.fill(0)
                }
            } finally {
                try {
                    response.close()
                } catch (_: IOException) {
                    // The complete result or sanitized read error is already authoritative.
                }
            }
        } finally {
            credentials.apiSecret.fill(0)
        }
    }

    @Throws(PecpoolException::class)
    private fun copyCredentials(): Credentials = credentialLock.read {
        if (closed) {
            throw failure("PECPool client is closed", 0, "CLIENT_CLOSED")
        }
        Credentials(apiKey, apiSecret.copyOf())
    }

    private fun createApiFailure(
        statusCode: Int,
        response: PecpoolTransport.Response,
        body: ByteArray,
    ): PecpoolException {
        val envelope = try {
            PecpoolJson.decodeErrorEnvelope(body)
        } catch (_: SimpleJson.JsonFormatException) {
            null
        }
        var code = sanitizeErrorCode(envelope?.errorCode)
        var retryAfter = parseRetryAfter(response.firstHeader("Retry-After"), clock.instant())
        if (retryAfter == null && envelope?.retryAfterSeconds != null && envelope.retryAfterSeconds >= 0) {
            retryAfter = envelope.retryAfterSeconds
        }
        var message = "the PECPool API returned an unsuccessful response"
        if (statusCode in 300..399) {
            message = "the PECPool API returned a redirect that was not followed"
            if (code == null) {
                code = "REDIRECT_BLOCKED"
            }
        } else if (statusCode == 429) {
            message = "the PECPool API rate limit was reached"
        }
        return failure(message, statusCode, code, retryAfter, envelope?.serverTimeUtc)
    }

    private class Credentials(val apiKey: String, val apiSecret: ByteArray) {
        override fun toString(): String = "Credentials[redacted]"
    }

    internal fun interface NonceSource {
        fun create(): String
    }

    internal class ResponseTooLargeException : Exception()

    companion object {
        const val MAXIMUM_RESPONSE_BYTES: Int = 64 * 1024 * 1024
        private val EMPTY_BODY = ByteArray(0)
        private val MINIMUM_TIMEOUT: Duration = Duration.ofSeconds(1)
        private val MAXIMUM_TIMEOUT: Duration = Duration.ofSeconds(300)

        internal fun buildVerifiedUri(path: String, queryString: String): URI {
            PecpoolSigner.validateApiPath(path)
            require('\r' !in queryString && '\n' !in queryString) { "query string is invalid" }
            val raw = buildString {
                append(PecpoolSigner.API_BASE_URL)
                append(path)
                if (queryString.isNotEmpty()) {
                    append('?')
                    append(queryString)
                }
            }
            val uri = URI.create(raw)
            val expectedQuery = queryString.ifEmpty { null }
            require(
                uri.scheme == "https" &&
                    uri.host == "api.pecpool.com" &&
                    uri.port == -1 &&
                    uri.userInfo == null &&
                    uri.fragment == null &&
                    uri.rawPath == path &&
                    uri.rawQuery == expectedQuery &&
                    uri.toASCIIString() == raw
            ) { "request target must use the fixed PECPool API origin" }
            return uri
        }

        @Throws(IOException::class, ResponseTooLargeException::class)
        internal fun readBounded(input: InputStream, maximumBytes: Int): ByteArray {
            require(maximumBytes >= 0) { "response reader arguments are invalid" }
            val output = ByteArrayOutputStream(minOf(maximumBytes, 8_192))
            val buffer = ByteArray(8_192)
            try {
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) {
                        return output.toByteArray()
                    }
                    if (count == 0) {
                        continue
                    }
                    if (total > maximumBytes - count) {
                        throw ResponseTooLargeException()
                    }
                    output.write(buffer, 0, count)
                    total += count
                }
            } finally {
                buffer.fill(0)
            }
        }

        internal fun parseRetryAfter(value: String?, now: Instant): Long? {
            val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            trimmed.toLongOrNull()?.let { return it.takeIf { seconds -> seconds >= 0 } }
            return try {
                val retryTime = ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant()
                val delay = Duration.between(now, retryTime)
                if (delay.isNegative) {
                    0
                } else if (delay.nano == 0) {
                    delay.seconds
                } else {
                    Math.addExact(delay.seconds, 1)
                }
            } catch (_: DateTimeParseException) {
                null
            } catch (_: ArithmeticException) {
                null
            }
        }

        private fun sanitizeErrorCode(value: String?): String? = value?.takeIf { candidate ->
            candidate.isNotEmpty() &&
                candidate.length <= 64 &&
                candidate.all { it in 'A'..'Z' || it in '0'..'9' || it == '_' }
        }

        private fun requireTimeout(timeout: Duration): Duration {
            require(timeout >= MINIMUM_TIMEOUT && timeout <= MAXIMUM_TIMEOUT) {
                "timeout must be from 1 to 300 seconds"
            }
            return timeout
        }

        private fun requirePositiveValues(vararg values: Int) {
            require(values.all { it >= 1 }) {
                "page, page size, and hour values must be positive integers"
            }
        }

        private fun query(name: String, value: Int): PecpoolSigner.QueryParameter =
            query(name, value.toString())

        private fun query(name: String, value: String): PecpoolSigner.QueryParameter =
            PecpoolSigner.QueryParameter(name, value)

        private fun failure(
            message: String,
            statusCode: Int,
            code: String?,
            retryAfterSeconds: Long? = null,
            serverTimeUtc: Instant? = null,
        ): PecpoolException =
            PecpoolException(message, statusCode, code, retryAfterSeconds, serverTimeUtc)
    }
}
