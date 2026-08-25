package com.pecpool.api.example

import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Creates the exact HMAC-SHA256 authentication values required by PECPool. */
object PecpoolSigner {
    const val API_BASE_URL: String = "https://api.pecpool.com"
    const val EMPTY_BODY_SHA256: String =
        "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

    private val secureRandom = SecureRandom()
    private val uppercaseHex = "0123456789ABCDEF".toCharArray()
    private val lowercaseHex = "0123456789abcdef".toCharArray()

    /** One ordered name/value pair in a signed query string. */
    data class QueryParameter(val name: String, val value: String) {
        init {
            requireNonEmpty("query parameter name", name)
            requireWellFormedUnicode("query parameter value", value, allowEmpty = true)
        }

        override fun toString(): String = "QueryParameter[name=$name, value=<redacted>]"
    }

    /** The four public PECPool authentication headers. */
    data class AuthenticationHeaders(
        val apiKey: String,
        val timestamp: String,
        val nonce: String,
        val signature: String,
    ) {
        init {
            validateHeaderValue("API key", apiKey)
            validateHeaderValue("timestamp", timestamp)
            validateHeaderValue("nonce", nonce)
            validateHeaderValue("signature", signature)
        }

        /** Returns the exact HTTP header names in deterministic order. */
        fun asMap(): Map<String, String> {
            val values = LinkedHashMap<String, String>(4)
            values["X-PECPool-Key"] = apiKey
            values["X-PECPool-Timestamp"] = timestamp
            values["X-PECPool-Nonce"] = nonce
            values["X-PECPool-Signature"] = signature
            values.forEach { (name, value) -> validateHeaderValue(name, value) }
            return Collections.unmodifiableMap(values)
        }

        override fun toString(): String = "AuthenticationHeaders[redacted]"
    }

    /** Percent-encodes UTF-8 bytes with the RFC 3986 unreserved set. */
    fun encodeRfc3986(value: String): String {
        requireWellFormedUnicode("value", value, allowEmpty = true)
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        val encoded = StringBuilder(bytes.size * 3)
        for (element in bytes) {
            val unsigned = element.toInt() and 0xff
            if (isUnreserved(unsigned)) {
                encoded.append(unsigned.toChar())
            } else {
                encoded.append('%')
                encoded.append(uppercaseHex[unsigned ushr 4])
                encoded.append(uppercaseHex[unsigned and 0x0f])
            }
        }
        return encoded.toString()
    }

    /** Encodes one non-empty dynamic path segment exactly once. */
    fun encodePathSegment(value: String): String {
        requireNonEmpty("path segment", value)
        return when (val encoded = encodeRfc3986(value)) {
            "." -> "%2E"
            ".." -> "%2E%2E"
            else -> encoded
        }
    }

    /** Renders ordered query parameters exactly once. */
    fun buildQueryString(parameters: List<QueryParameter>): String =
        parameters.joinToString("&") { parameter ->
            encodeRfc3986(parameter.name) + "=" + encodeRfc3986(parameter.value)
        }

    /** Returns a lowercase SHA-256 hexadecimal digest. */
    fun sha256Hex(body: ByteArray): String {
        val digest = try {
            MessageDigest.getInstance("SHA-256").digest(body)
        } catch (exception: GeneralSecurityException) {
            throw IllegalStateException("SHA-256 is unavailable", exception)
        }
        return try {
            encodeLowercaseHex(digest)
        } finally {
            Arrays.fill(digest, 0.toByte())
        }
    }

    /** Builds the exact six-line canonical request representation. */
    fun createCanonicalString(
        method: String,
        path: String,
        queryString: String,
        timestamp: Long,
        nonce: String,
        body: ByteArray,
    ): String {
        validateCanonicalComponent("method", method, allowEmpty = false)
        validateApiPath(path)
        validateCanonicalComponent("query string", queryString, allowEmpty = true)
        validateCanonicalComponent("nonce", nonce, allowEmpty = false)
        require(timestamp > 0) { "timestamp must be a positive Unix second" }
        val nonceLength = nonce.codePointCount(0, nonce.length)
        require(nonceLength in 8..128) {
            "nonce length must be from 8 to 128 characters"
        }

        return listOf(
            method.uppercase(Locale.ROOT),
            path,
            queryString,
            timestamp.toString(),
            nonce,
            sha256Hex(body),
        ).joinToString("\n")
    }

    /** Returns a lowercase hexadecimal HMAC-SHA256 signature. */
    fun createSignature(apiSecret: ByteArray, canonicalString: String): String {
        require(apiSecret.isNotEmpty()) { "API secret must not be empty" }
        requireWellFormedUnicode("canonical string", canonicalString, allowEmpty = false)

        val secretCopy = apiSecret.clone()
        var signature: ByteArray? = null
        return try {
            val hmac = Mac.getInstance("HmacSHA256")
            hmac.init(SecretKeySpec(secretCopy, "HmacSHA256"))
            signature = hmac.doFinal(canonicalString.toByteArray(StandardCharsets.UTF_8))
            encodeLowercaseHex(signature)
        } catch (exception: GeneralSecurityException) {
            throw IllegalStateException("HMAC-SHA256 is unavailable", exception)
        } finally {
            Arrays.fill(secretCopy, 0.toByte())
            signature?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    /** Creates signed authentication headers for one request. */
    fun createAuthenticationHeaders(
        apiKey: String,
        apiSecret: ByteArray,
        method: String,
        path: String,
        queryString: String,
        timestamp: Long,
        nonce: String,
        body: ByteArray,
    ): AuthenticationHeaders {
        validateHeaderValue("API key", apiKey)
        val canonical = createCanonicalString(
            method,
            path,
            queryString,
            timestamp,
            nonce,
            body,
        )
        return AuthenticationHeaders(
            apiKey = apiKey,
            timestamp = timestamp.toString(),
            nonce = nonce,
            signature = createSignature(apiSecret, canonical),
        )
    }

    /** Returns a cryptographically random 32-character lowercase hexadecimal nonce. */
    fun generateNonce(): String {
        val randomBytes = ByteArray(16)
        secureRandom.nextBytes(randomBytes)
        return try {
            encodeLowercaseHex(randomBytes)
        } finally {
            Arrays.fill(randomBytes, 0.toByte())
        }
    }

    internal fun validateApiPath(path: String) {
        validateCanonicalComponent("path", path, allowEmpty = false)
        require(path.startsWith("/v1/")) { "API path must start with /v1/" }
        require('?' !in path && '#' !in path) {
            "API path must not contain a query string or fragment"
        }
    }

    internal fun requireNonEmpty(label: String, value: String) {
        requireWellFormedUnicode(label, value, allowEmpty = false)
        require(value.isNotBlank()) { "$label must not be empty" }
    }

    private fun isUnreserved(value: Int): Boolean =
        value in 'a'.code..'z'.code ||
            value in 'A'.code..'Z'.code ||
            value in '0'.code..'9'.code ||
            value == '-'.code ||
            value == '.'.code ||
            value == '_'.code ||
            value == '~'.code

    private fun validateCanonicalComponent(
        label: String,
        value: String,
        allowEmpty: Boolean,
    ) {
        requireWellFormedUnicode(label, value, allowEmpty)
        require('\r' !in value && '\n' !in value) { "$label must not contain newlines" }
    }

    private fun validateHeaderValue(label: String, value: String) {
        requireNonEmpty(label, value)
        require('\r' !in value && '\n' !in value) { "$label must not contain newlines" }
        require(value == value.trim()) { "$label must not have surrounding whitespace" }
    }

    private fun requireWellFormedUnicode(
        label: String,
        value: String,
        allowEmpty: Boolean,
    ) {
        if (!allowEmpty) {
            require(value.isNotEmpty()) { "$label must not be empty" }
        }
        var index = 0
        while (index < value.length) {
            val character = value[index]
            when {
                Character.isHighSurrogate(character) -> {
                    require(
                        index + 1 < value.length &&
                            Character.isLowSurrogate(value[index + 1]),
                    ) { "$label must contain valid Unicode" }
                    index += 2
                }

                Character.isLowSurrogate(character) ->
                    throw IllegalArgumentException("$label must contain valid Unicode")

                else -> index++
            }
        }
    }

    private fun encodeLowercaseHex(bytes: ByteArray): String {
        val encoded = CharArray(bytes.size * 2)
        var outputIndex = 0
        for (element in bytes) {
            val unsigned = element.toInt() and 0xff
            encoded[outputIndex++] = lowercaseHex[unsigned ushr 4]
            encoded[outputIndex++] = lowercaseHex[unsigned and 0x0f]
        }
        return String(encoded)
    }
}
