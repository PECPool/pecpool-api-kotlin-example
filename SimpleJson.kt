package com.pecpool.api.example

import java.math.BigDecimal
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.LinkedHashMap

/** A small, strict, bounded JSON reader/writer used to keep this example dependency-free. */
internal object SimpleJson {
    internal const val MAXIMUM_DEPTH: Int = 128
    private const val MAXIMUM_NUMBER_CHARACTERS: Int = 1_024

    /** Parses exactly one UTF-8 JSON value. */
    @Throws(JsonFormatException::class)
    internal fun parse(document: ByteArray?): Any? {
        if (document == null) {
            throw JsonFormatException("JSON document must not be null")
        }

        val decoded = try {
            StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(document))
                .toString()
        } catch (_: CharacterCodingException) {
            throw JsonFormatException("JSON response must contain valid UTF-8")
        }

        val text = if (decoded.startsWith('\uFEFF')) decoded.substring(1) else decoded
        val parser = Parser(text)
        val value = parser.parseValue(0)
        parser.skipWhitespace()
        if (!parser.atEnd()) {
            throw JsonFormatException("JSON response must contain exactly one value")
        }
        return value
    }

    /** Encodes supported JSON values without reflection. */
    internal fun stringify(value: Any?, pretty: Boolean): String =
        buildString { writeValue(this, value, pretty, 0) }

    private fun writeValue(output: StringBuilder, value: Any?, pretty: Boolean, depth: Int) {
        require(depth <= MAXIMUM_DEPTH) { "JSON output nesting exceeds the safety limit" }

        when (value) {
            null -> output.append("null")
            is String -> writeString(output, value)
            is Instant -> writeString(output, value.toString())
            is Boolean,
            is Byte,
            is Short,
            is Int,
            is Long,
            is BigDecimal,
            -> output.append(value)
            is Double -> {
                requireFinite(value)
                output.append(value)
            }
            is Float -> {
                requireFinite(value.toDouble())
                output.append(value)
            }
            is Map<*, *> -> writeMap(output, value, pretty, depth)
            is Iterable<*> -> writeIterable(output, value, pretty, depth)
            else -> throw IllegalArgumentException("unsupported JSON output type")
        }
    }

    private fun writeMap(
        output: StringBuilder,
        map: Map<*, *>,
        pretty: Boolean,
        depth: Int,
    ) {
        output.append('{')
        val iterator = map.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val key = entry.key as? String
                ?: throw IllegalArgumentException("JSON object key must be a string")
            newlineAndIndent(output, pretty, depth + 1)
            writeString(output, key)
            output.append(if (pretty) ": " else ":")
            writeValue(output, entry.value, pretty, depth + 1)
            if (iterator.hasNext()) {
                output.append(',')
            }
        }
        if (map.isNotEmpty()) {
            newlineAndIndent(output, pretty, depth)
        }
        output.append('}')
    }

    private fun writeIterable(
        output: StringBuilder,
        iterable: Iterable<*>,
        pretty: Boolean,
        depth: Int,
    ) {
        output.append('[')
        val iterator = iterable.iterator()
        var wroteValue = false
        while (iterator.hasNext()) {
            newlineAndIndent(output, pretty, depth + 1)
            writeValue(output, iterator.next(), pretty, depth + 1)
            wroteValue = true
            if (iterator.hasNext()) {
                output.append(',')
            }
        }
        if (wroteValue) {
            newlineAndIndent(output, pretty, depth)
        }
        output.append(']')
    }

    private fun writeString(output: StringBuilder, value: String) {
        output.append('"')
        var index = 0
        while (index < value.length) {
            val character = value[index]
            when (character) {
                '"' -> output.append("\\\"")
                '\\' -> output.append("\\\\")
                '\b' -> output.append("\\b")
                '\u000C' -> output.append("\\f")
                '\n' -> output.append("\\n")
                '\r' -> output.append("\\r")
                '\t' -> output.append("\\t")
                else -> {
                    when {
                        character < ' ' -> {
                            output.append("\\u")
                            output.append(character.code.toString(16).uppercase().padStart(4, '0'))
                        }
                        Character.isHighSurrogate(character) -> {
                            if (index + 1 >= value.length ||
                                !Character.isLowSurrogate(value[index + 1])
                            ) {
                                throw IllegalArgumentException(
                                    "JSON output string contains invalid Unicode",
                                )
                            }
                            output.append(character)
                            index += 1
                            output.append(value[index])
                        }
                        Character.isLowSurrogate(character) -> {
                            throw IllegalArgumentException(
                                "JSON output string contains invalid Unicode",
                            )
                        }
                        else -> output.append(character)
                    }
                }
            }
            index += 1
        }
        output.append('"')
    }

    private fun newlineAndIndent(output: StringBuilder, pretty: Boolean, depth: Int) {
        if (!pretty) {
            return
        }
        output.append('\n')
        repeat(depth) { output.append("  ") }
    }

    private fun requireFinite(value: Double) {
        require(value.isFinite()) { "JSON output number must be finite" }
    }

    /** Indicates that an input document is not valid JSON or violates the bounded contract. */
    internal class JsonFormatException(message: String) : Exception(message)

    private class Parser(private val text: String) {
        private var index: Int = 0

        @Throws(JsonFormatException::class)
        fun parseValue(depth: Int): Any? {
            if (depth > MAXIMUM_DEPTH) {
                throw JsonFormatException("JSON response nesting exceeds the safety limit")
            }
            skipWhitespace()
            if (atEnd()) {
                throw JsonFormatException("JSON response is malformed")
            }

            return when (val character = text[index]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                else -> {
                    if (character == '-' || isAsciiDigit(character)) {
                        parseNumber()
                    } else {
                        throw JsonFormatException("JSON response is malformed")
                    }
                }
            }
        }

        @Throws(JsonFormatException::class)
        private fun parseObject(depth: Int): Map<String, Any?> {
            index += 1
            val result = LinkedHashMap<String, Any?>()
            val foldedKeys = HashSet<String>()
            skipWhitespace()
            if (consume('}')) {
                return result
            }

            while (true) {
                skipWhitespace()
                if (atEnd() || text[index] != '"') {
                    throw JsonFormatException("JSON object key must be a string")
                }
                val key = parseString()
                if (!foldedKeys.add(foldCase(key))) {
                    throw JsonFormatException(
                        "JSON response contains an ambiguous duplicate key",
                    )
                }
                skipWhitespace()
                requireCharacter(':')
                result[key] = parseValue(depth + 1)
                skipWhitespace()
                if (consume('}')) {
                    return result
                }
                requireCharacter(',')
            }
        }

        @Throws(JsonFormatException::class)
        private fun parseArray(depth: Int): List<Any?> {
            index += 1
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (consume(']')) {
                return result
            }

            while (true) {
                result.add(parseValue(depth + 1))
                skipWhitespace()
                if (consume(']')) {
                    return result
                }
                requireCharacter(',')
            }
        }

        @Throws(JsonFormatException::class)
        private fun parseString(): String {
            requireCharacter('"')
            val value = StringBuilder()
            while (!atEnd()) {
                val character = text[index++]
                when {
                    character == '"' -> return value.toString()
                    character == '\\' -> appendEscape(value)
                    character < ' ' -> {
                        throw JsonFormatException("JSON string contains a control character")
                    }
                    Character.isHighSurrogate(character) -> {
                        if (atEnd() || !Character.isLowSurrogate(text[index])) {
                            throw JsonFormatException("JSON string contains invalid Unicode")
                        }
                        value.append(character).append(text[index++])
                    }
                    Character.isLowSurrogate(character) -> {
                        throw JsonFormatException("JSON string contains invalid Unicode")
                    }
                    else -> value.append(character)
                }
            }
            throw JsonFormatException("JSON response is malformed")
        }

        @Throws(JsonFormatException::class)
        private fun appendEscape(value: StringBuilder) {
            if (atEnd()) {
                throw JsonFormatException("JSON response is malformed")
            }
            when (val escape = text[index++]) {
                '"', '\\', '/' -> value.append(escape)
                'b' -> value.append('\b')
                'f' -> value.append('\u000C')
                'n' -> value.append('\n')
                'r' -> value.append('\r')
                't' -> value.append('\t')
                'u' -> appendUnicodeEscape(value)
                else -> throw JsonFormatException("JSON response contains an invalid escape")
            }
        }

        @Throws(JsonFormatException::class)
        private fun appendUnicodeEscape(value: StringBuilder) {
            val first = parseHexCodeUnit()
            if (Character.isHighSurrogate(first)) {
                if (index + 1 >= text.length || text[index] != '\\' || text[index + 1] != 'u') {
                    throw JsonFormatException("JSON string contains invalid Unicode")
                }
                index += 2
                val second = parseHexCodeUnit()
                if (!Character.isLowSurrogate(second)) {
                    throw JsonFormatException("JSON string contains invalid Unicode")
                }
                value.append(first).append(second)
            } else if (Character.isLowSurrogate(first)) {
                throw JsonFormatException("JSON string contains invalid Unicode")
            } else {
                value.append(first)
            }
        }

        @Throws(JsonFormatException::class)
        private fun parseHexCodeUnit(): Char {
            if (index + 4 > text.length) {
                throw JsonFormatException("JSON response contains an invalid Unicode escape")
            }
            var codeUnit = 0
            repeat(4) {
                val digit = Character.digit(text[index++], 16)
                if (digit < 0) {
                    throw JsonFormatException("JSON response contains an invalid Unicode escape")
                }
                codeUnit = codeUnit * 16 + digit
            }
            return codeUnit.toChar()
        }

        @Throws(JsonFormatException::class)
        private fun parseLiteral(literal: String, value: Any?): Any? {
            if (!text.startsWith(literal, index)) {
                throw JsonFormatException("JSON response is malformed")
            }
            index += literal.length
            return value
        }

        @Throws(JsonFormatException::class)
        private fun parseNumber(): BigDecimal {
            val start = index
            consume('-')
            if (consume('0')) {
                if (!atEnd() && isAsciiDigit(text[index])) {
                    throw JsonFormatException("JSON response contains an invalid number")
                }
            } else {
                requireDigits()
            }
            if (consume('.')) {
                requireDigits()
            }
            if (!atEnd() && (text[index] == 'e' || text[index] == 'E')) {
                index += 1
                if (!atEnd() && (text[index] == '+' || text[index] == '-')) {
                    index += 1
                }
                requireDigits()
            }

            val number = text.substring(start, index)
            if (number.length > MAXIMUM_NUMBER_CHARACTERS) {
                throw JsonFormatException("JSON response number exceeds the safety limit")
            }
            return try {
                BigDecimal(number)
            } catch (_: NumberFormatException) {
                throw JsonFormatException("JSON response contains an invalid number")
            }
        }

        @Throws(JsonFormatException::class)
        private fun requireDigits() {
            val start = index
            while (!atEnd() && isAsciiDigit(text[index])) {
                index += 1
            }
            if (start == index) {
                throw JsonFormatException("JSON response contains an invalid number")
            }
        }

        @Throws(JsonFormatException::class)
        private fun requireCharacter(expected: Char) {
            if (!consume(expected)) {
                throw JsonFormatException("JSON response is malformed")
            }
        }

        private fun consume(expected: Char): Boolean {
            if (!atEnd() && text[index] == expected) {
                index += 1
                return true
            }
            return false
        }

        fun skipWhitespace() {
            while (!atEnd()) {
                when (text[index]) {
                    ' ', '\t', '\r', '\n' -> index += 1
                    else -> return
                }
            }
        }

        fun atEnd(): Boolean = index >= text.length

        private fun foldCase(value: String): String {
            val folded = StringBuilder(value.length)
            var characterIndex = 0
            while (characterIndex < value.length) {
                val codePoint = value.codePointAt(characterIndex)
                val normalized = Character.toLowerCase(Character.toUpperCase(codePoint))
                folded.appendCodePoint(normalized)
                characterIndex += Character.charCount(codePoint)
            }
            return folded.toString()
        }
    }

    private fun isAsciiDigit(value: Char): Boolean = value in '0'..'9'
}
