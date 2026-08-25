package com.pecpool.api.example

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.nio.ByteBuffer
import java.time.Duration
import java.util.Arrays
import java.util.Collections
import java.util.LinkedHashMap
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.CompletionStage
import java.util.concurrent.ExecutionException
import java.util.concurrent.Flow
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.net.ssl.SSLParameters

/** Package-private transport seam used by the production client and offline tests. */
internal fun interface PecpoolTransport {
    @Throws(IOException::class, InterruptedException::class)
    fun execute(request: Request): Response

    /** One fixed-origin GET request. Header values are never included in log output. */
    class Request(
        val uri: URI,
        headers: Map<String, String>,
        val timeout: Duration,
    ) {
        val headers: Map<String, String>

        init {
            validateFixedOriginUri(uri)
            require(!timeout.isZero && !timeout.isNegative) { "timeout must be positive" }

            val copy = LinkedHashMap<String, String>(headers.size)
            headers.forEach { (name, value) ->
                require(name.isNotBlank()) { "HTTP header name must not be empty" }
                require('\r' !in name && '\n' !in name) {
                    "HTTP header name must not contain newlines"
                }
                require('\r' !in value && '\n' !in value) {
                    "HTTP header value must not contain newlines"
                }
                copy[name] = value
            }
            this.headers = Collections.unmodifiableMap(copy)
        }

        override fun toString(): String =
            "Request[uri=<redacted>, headers=<redacted>, timeout=$timeout]"
    }

    /** One bounded response. Only a sanitized Retry-After header is retained. */
    class Response(
        val statusCode: Int,
        headers: Map<String, List<String>>? = emptyMap(),
        val body: InputStream?,
    ) : AutoCloseable {
        val headers: Map<String, List<String>> = selectRetryAfter(headers)

        fun firstHeader(name: String): String? =
            if (name.equals("Retry-After", ignoreCase = true)) {
                headers["Retry-After"]?.firstOrNull()
            } else {
                null
            }

        @Throws(IOException::class)
        override fun close() {
            body?.close()
        }

        override fun toString(): String =
            "Response[statusCode=$statusCode, headers=<redacted>, body=<redacted>]"
    }

    /** Signals that the transport stopped a response before buffering too much data. */
    class ResponseTooLargeIOException internal constructor() :
        IOException("response body exceeds the configured safety limit")

    /** Fixed, no-redirect JDK HTTP transport used by the production client. */
    class Jdk(connectTimeout: Duration) : PecpoolTransport {
        private val httpClient: HttpClient

        init {
            require(!connectTimeout.isZero && !connectTimeout.isNegative) {
                "connect timeout must be positive"
            }
            // JDK 17 otherwise permits automatic retries after some connection failures.
            System.setProperty("jdk.httpclient.disableRetryConnect", "true")
            val tlsParameters = SSLParameters().apply {
                protocols = arrayOf("TLSv1.3", "TLSv1.2")
            }
            httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .proxy(DirectProxySelector)
                .sslParameters(tlsParameters)
                .build()
        }

        @Throws(IOException::class, InterruptedException::class)
        override fun execute(request: Request): Response {
            val builder = HttpRequest.newBuilder(request.uri)
                .timeout(request.timeout)
                .GET()
            request.headers.forEach(builder::header)

            val exchange = httpClient.sendAsync(
                builder.build(),
                HttpResponse.BodyHandler {
                    BoundedBodySubscriber(MAXIMUM_RESPONSE_BYTES)
                },
            )
            val response = awaitExchange(exchange, request.timeout)
            val retryAfter = response.headers().firstValue("Retry-After").orElse(null)
            val retainedHeaders = retryAfter?.let {
                mapOf("Retry-After" to listOf(it))
            }.orEmpty()
            return Response(
                statusCode = response.statusCode(),
                headers = retainedHeaders,
                body = WipeableBodyInputStream(response.body()),
            )
        }

        internal companion object {
            private const val MAXIMUM_RESPONSE_BYTES: Int = 64 * 1024 * 1024

            @Throws(IOException::class, InterruptedException::class)
            fun <T> awaitExchange(exchange: CompletableFuture<T>, timeout: Duration): T {
                require(!timeout.isZero && !timeout.isNegative) { "timeout must be positive" }
                val timeoutNanos = try {
                    timeout.toNanos()
                } catch (exception: ArithmeticException) {
                    throw IllegalArgumentException("timeout is too large", exception)
                }
                try {
                    return exchange.get(timeoutNanos, TimeUnit.NANOSECONDS)
                } catch (exception: TimeoutException) {
                    exchange.cancel(true)
                    throw HttpTimeoutException("PECPool response deadline exceeded")
                } catch (exception: ExecutionException) {
                    val cause = unwrap(exception.cause)
                    if (cause is IOException) {
                        throw cause
                    }
                    throw IOException("PECPool HTTP transport failed")
                } catch (exception: InterruptedException) {
                    exchange.cancel(true)
                    throw exception
                }
            }

            private fun unwrap(throwable: Throwable?): Throwable? {
                var current = throwable
                while (current is CompletionException && current.cause != null) {
                    current = current.cause
                }
                return current
            }
        }

        /** Clears the buffered response when the response is closed. */
        private class WipeableBodyInputStream(body: ByteArray) : ByteArrayInputStream(body) {
            override fun close() {
                Arrays.fill(buf, 0.toByte())
                pos = count
                mark = pos
            }
        }

        /** Buffers at most [maximumBytes] before completing the exchange. */
        internal class BoundedBodySubscriber(private val maximumBytes: Int) :
            HttpResponse.BodySubscriber<ByteArray> {
            private val chunks = ArrayList<ByteArray>()
            private val body = CompletableFuture<ByteArray>()
            private var subscription: Flow.Subscription? = null
            private var total = 0
            private var complete = false

            init {
                require(maximumBytes >= 0) { "maximum response size must not be negative" }
            }

            override fun getBody(): CompletionStage<ByteArray> = body

            override fun onSubscribe(newSubscription: Flow.Subscription) {
                if (subscription != null) {
                    newSubscription.cancel()
                    return
                }
                subscription = newSubscription
                newSubscription.request(1)
            }

            override fun onNext(buffers: List<ByteBuffer>) {
                if (complete) {
                    return
                }
                try {
                    for (buffer in buffers) {
                        val count = buffer.remaining()
                        if (count > maximumBytes - total) {
                            fail(ResponseTooLargeIOException())
                            return
                        }
                        if (count > 0) {
                            ByteArray(count).also { chunk ->
                                buffer.get(chunk)
                                chunks.add(chunk)
                            }
                        }
                        total += count
                    }
                    subscription?.request(1)
                } catch (exception: RuntimeException) {
                    fail(exception)
                }
            }

            override fun onError(throwable: Throwable) {
                if (!complete) {
                    complete = true
                    wipeChunks()
                    body.completeExceptionally(throwable)
                }
            }

            override fun onComplete() {
                if (complete) {
                    return
                }
                complete = true
                val result = ByteArray(total)
                var offset = 0
                for (chunk in chunks) {
                    System.arraycopy(chunk, 0, result, offset, chunk.size)
                    offset += chunk.size
                }
                wipeChunks()
                body.complete(result)
            }

            private fun fail(throwable: Throwable) {
                if (complete) {
                    return
                }
                complete = true
                try {
                    subscription?.cancel()
                } catch (_: RuntimeException) {
                    // A cancellation failure must not retain response bytes or block completion.
                } finally {
                    wipeChunks()
                    body.completeExceptionally(throwable)
                }
            }

            private fun wipeChunks() {
                chunks.forEach { chunk -> Arrays.fill(chunk, 0.toByte()) }
                chunks.clear()
            }
        }
    }

    private companion object {
        private object DirectProxySelector : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> = listOf(Proxy.NO_PROXY)

            override fun connectFailed(
                uri: URI?,
                socketAddress: SocketAddress?,
                failure: IOException?,
            ) = Unit
        }

        private fun validateFixedOriginUri(uri: URI) {
            require(uri.scheme.equals("https", ignoreCase = true)) {
                "request URI must use HTTPS"
            }
            require(uri.host.equals("api.pecpool.com", ignoreCase = true)) {
                "request URI must use the PECPool API host"
            }
            require(uri.port == -1 || uri.port == 443) {
                "request URI must use the default HTTPS port"
            }
            require(uri.rawUserInfo == null && uri.rawFragment == null) {
                "request URI must not contain user information or a fragment"
            }
            PecpoolSigner.validateApiPath(uri.rawPath)
        }

        private fun selectRetryAfter(
            headers: Map<String, List<String>>?,
        ): Map<String, List<String>> {
            if (headers == null) {
                return emptyMap()
            }
            val candidate = headers.entries.firstOrNull { entry ->
                entry.key.equals("Retry-After", ignoreCase = true)
            }?.value?.firstOrNull() ?: return emptyMap()
            if (!isSafeRetryAfter(candidate)) {
                return emptyMap()
            }
            return mapOf("Retry-After" to listOf(candidate))
        }

        private fun isSafeRetryAfter(value: String): Boolean =
            value.isNotEmpty() &&
                value.length <= 128 &&
                value == value.trim() &&
                value.all { character -> character.code in 0x20..0x7e }
    }
}
