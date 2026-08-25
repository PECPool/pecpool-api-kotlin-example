package com.pecpool.api.example

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

/** Reads the three allow-listed settings used by the command-line example. */
object Environment {
    const val MAXIMUM_ENVIRONMENT_FILE_BYTES: Int = 64 * 1024

    private val allowedNames = setOf(
        "PECPOOL_API_KEY",
        "PECPOOL_API_SECRET",
        "PECPOOL_API_TIMEOUT",
    )

    /** Configuration values are deliberately redacted when printed. */
    class Configuration internal constructor(
        val apiKey: String?,
        val apiSecret: String?,
        val timeout: String?,
    ) {
        override fun toString(): String =
            "Configuration[apiKey=<redacted>, apiSecret=<redacted>, timeout=$timeout]"
    }

    class ConfigurationException internal constructor(message: String) : Exception(message)

    /** Loads `.env`, then lets matching process-environment values take precedence. */
    @JvmStatic
    @Throws(ConfigurationException::class)
    fun load(path: Path): Configuration = load(path, System.getenv())

    @Throws(ConfigurationException::class)
    internal fun load(path: Path, processEnvironment: Map<String, String>): Configuration {
        val fileValues = readEnvironmentFile(path)
        return Configuration(
            preferred("PECPOOL_API_KEY", processEnvironment, fileValues),
            preferred("PECPOOL_API_SECRET", processEnvironment, fileValues),
            preferred("PECPOOL_API_TIMEOUT", processEnvironment, fileValues),
        )
    }

    @Throws(ConfigurationException::class)
    private fun readEnvironmentFile(path: Path): Map<String, String> {
        val document = try {
            if (Files.size(path) > MAXIMUM_ENVIRONMENT_FILE_BYTES) {
                throw ConfigurationException("the local environment file exceeds the safety limit")
            }
            Files.readAllBytes(path)
        } catch (_: NoSuchFileException) {
            return emptyMap()
        } catch (_: ConfigurationException) {
            throw ConfigurationException("the local environment file exceeds the safety limit")
        } catch (_: IOException) {
            throw ConfigurationException("could not read the local environment file")
        }

        if (document.size > MAXIMUM_ENVIRONMENT_FILE_BYTES) {
            throw ConfigurationException("the local environment file exceeds the safety limit")
        }

        val start = if (
            document.size >= 3 &&
            document[0] == 0xef.toByte() &&
            document[1] == 0xbb.toByte() &&
            document[2] == 0xbf.toByte()
        ) {
            3
        } else {
            0
        }
        val text = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(document, start, document.size - start))
                .toString()
        } catch (_: CharacterCodingException) {
            throw ConfigurationException("the local environment file must contain valid UTF-8")
        } finally {
            document.fill(0)
        }

        val values = linkedMapOf<String, String>()
        text.split('\n').forEachIndexed { index, originalLine ->
            var rawLine = originalLine
            if (rawLine.endsWith('\r')) {
                rawLine = rawLine.dropLast(1)
            }
            if ('\r' in rawLine) {
                throw ConfigurationException(
                    "the local environment file has an invalid line ${index + 1}",
                )
            }
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith('#')) {
                return@forEachIndexed
            }
            val separator = line.indexOf('=')
            if (separator < 0) {
                throw ConfigurationException(
                    "the local environment file has an invalid line ${index + 1}",
                )
            }
            val name = line.substring(0, separator).trim()
            if (name !in allowedNames) {
                return@forEachIndexed
            }
            if (name in values) {
                throw ConfigurationException("the local environment file repeats $name")
            }
            values[name] = unquote(name, line.substring(separator + 1).trim())
        }
        return values.toMap()
    }

    private fun preferred(
        name: String,
        processEnvironment: Map<String, String>,
        fileValues: Map<String, String>,
    ): String? = if (processEnvironment.containsKey(name)) {
        processEnvironment[name]
    } else {
        fileValues[name]
    }

    @Throws(ConfigurationException::class)
    private fun unquote(name: String, value: String): String {
        if ('\u0000' in value || '\r' in value || '\n' in value) {
            throw ConfigurationException("the local environment file has an invalid $name value")
        }
        if (value.length >= 2) {
            val first = value.first()
            if ((first == '\'' || first == '"') && value.last() == first) {
                return value.substring(1, value.length - 1)
            }
        }
        if (
            value.startsWith('"') || value.startsWith('\'') ||
            value.endsWith('"') || value.endsWith('\'')
        ) {
            throw ConfigurationException("the local environment file has an invalid $name value")
        }
        return value
    }
}
