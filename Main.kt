package com.pecpool.api.example

import java.io.PrintStream
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.time.Duration
import kotlin.system.exitProcess

/** Command-line entry point for the PECPool Kotlin example. */
fun main(arguments: Array<String>) {
    exitProcess(Main.run(arguments, System.out, System.err))
}

internal object Main {
    internal fun run(
        arguments: Array<String>,
        stdout: PrintStream,
        stderr: PrintStream,
    ): Int {
        if (arguments.isEmpty() || arguments[0] == "--help" || arguments[0] == "help") {
            printHelp(stdout)
            return 0
        }
        if (arguments[0] == "self-test") {
            if (arguments.size != 1) {
                stderr.println("Command error: self-test accepts no arguments.")
                return 2
            }
            return runSigningSelfTest(stdout, stderr)
        }

        val command = try {
            buildCliCommand(arguments)
        } catch (exception: IllegalArgumentException) {
            stderr.println("Command error: ${exception.message}")
            return 2
        }

        val configuration = try {
            Environment.load(Path.of(".env"))
        } catch (exception: Environment.ConfigurationException) {
            stderr.println("Configuration error: ${exception.message}")
            return 2
        }
        val apiKey = configuration.apiKey
        if (apiKey.isNullOrEmpty()) {
            stderr.println("Configuration error: PECPOOL_API_KEY is not configured.")
            return 2
        }
        val configuredSecret = configuration.apiSecret
        if (configuredSecret.isNullOrEmpty()) {
            stderr.println("Configuration error: PECPOOL_API_SECRET is not configured.")
            return 2
        }

        val timeout: Duration
        val secret: ByteArray
        try {
            timeout = parseTimeout(configuration.timeout)
            secret = encodeSecret(configuredSecret)
        } catch (exception: IllegalArgumentException) {
            stderr.println("Configuration error: ${exception.message}")
            return 2
        }

        return try {
            PecpoolClient(apiKey, secret, timeout).use { client ->
                val result = try {
                    command.execute(client)
                } catch (exception: PecpoolException) {
                    writeApiError(stderr, exception)
                    return 1
                } catch (exception: InterruptedException) {
                    Thread.currentThread().interrupt()
                    writeApiError(
                        stderr,
                        PecpoolException(
                            "the PECPool API request was interrupted",
                            0,
                            "INTERRUPTED",
                            null,
                            null,
                        ),
                    )
                    return 1
                } catch (exception: IllegalArgumentException) {
                    stderr.println("Command error: ${exception.message}")
                    return 2
                }
                try {
                    stdout.println(PecpoolJson.toJson(result, pretty = true))
                } catch (_: IllegalArgumentException) {
                    stderr.println("Output error: the response could not be encoded.")
                    return 1
                }
                0
            }
        } catch (exception: IllegalArgumentException) {
            stderr.println("Configuration error: ${exception.message}")
            2
        } finally {
            secret.fill(0)
        }
    }

    private fun buildCliCommand(arguments: Array<String>): CliCommand {
        val command = arguments[0]
        val parameters = arguments.drop(1)
        return when (command) {
            "ping" -> {
                requireArgumentCount(command, parameters, 0, 0)
                CliCommand { it.ping() }
            }
            "farm" -> {
                requireArgumentCount(command, parameters, 0, 0)
                CliCommand { it.farm() }
            }
            "monitor" -> {
                requireArgumentCount(command, parameters, 0, 0)
                CliCommand { it.monitor() }
            }
            "accounts" -> {
                requireArgumentCount(command, parameters, 0, 0)
                CliCommand { it.accounts() }
            }
            "account-summary" -> {
                requireArgumentCount(command, parameters, 1, 1)
                requireText("account", parameters[0])
                CliCommand { it.accountSummary(parameters[0]) }
            }
            "account-monitor" -> {
                requireArgumentCount(command, parameters, 1, 6)
                requireText("account", parameters[0])
                val workersPage = optionalPositiveInteger(parameters, 1, 1)
                val workersPageSize = optionalPositiveInteger(parameters, 2, 100)
                val minersPage = optionalPositiveInteger(parameters, 3, 1)
                val minersPageSize = optionalPositiveInteger(parameters, 4, 100)
                val hours = optionalPositiveInteger(parameters, 5, 24)
                CliCommand {
                    it.accountMonitor(
                        parameters[0],
                        workersPage,
                        workersPageSize,
                        minersPage,
                        minersPageSize,
                        hours,
                    )
                }
            }
            "workers", "miners" -> {
                requireArgumentCount(command, parameters, 1, 5)
                requireText("account", parameters[0])
                val page = optionalPositiveInteger(parameters, 1, 1)
                val pageSize = optionalPositiveInteger(parameters, 2, 100)
                val includeCharts = optionalBoolean(parameters, 3, false)
                val hours = optionalPositiveInteger(parameters, 4, 24)
                if (command == "workers") {
                    CliCommand { it.workers(parameters[0], page, pageSize, includeCharts, hours) }
                } else {
                    CliCommand { it.miners(parameters[0], page, pageSize, includeCharts, hours) }
                }
            }
            "earnings", "payouts" -> {
                requireArgumentCount(command, parameters, 1, 3)
                requireText("account", parameters[0])
                val page = optionalPositiveInteger(parameters, 1, 1)
                val pageSize = optionalPositiveInteger(parameters, 2, 100)
                if (command == "earnings") {
                    CliCommand { it.earnings(parameters[0], page, pageSize) }
                } else {
                    CliCommand { it.payouts(parameters[0], page, pageSize) }
                }
            }
            "account-chart" -> {
                requireArgumentCount(command, parameters, 1, 2)
                requireText("account", parameters[0])
                val hours = optionalPositiveInteger(parameters, 1, 24)
                CliCommand { it.accountHashrateChart(parameters[0], hours) }
            }
            "worker-chart", "miner-chart" -> {
                requireArgumentCount(command, parameters, 2, 3)
                requireText("account", parameters[0])
                requireText("worker or miner key", parameters[1])
                val hours = optionalPositiveInteger(parameters, 2, 24)
                if (command == "worker-chart") {
                    CliCommand { it.workerHashrateChart(parameters[0], parameters[1], hours) }
                } else {
                    CliCommand { it.minerHashrateChart(parameters[0], parameters[1], hours) }
                }
            }
            "snapshot" -> {
                requireArgumentCount(command, parameters, 0, 4)
                val hours = optionalPositiveInteger(parameters, 0, 24)
                val includeCharts = optionalBoolean(parameters, 1, true)
                val earningsPageSize = optionalPositiveInteger(parameters, 2, 100)
                val payoutsPageSize = optionalPositiveInteger(parameters, 3, 100)
                CliCommand {
                    it.snapshot(hours, includeCharts, earningsPageSize, payoutsPageSize)
                }
            }
            else -> throw IllegalArgumentException(
                "unknown command \"$command\"; run with --help",
            )
        }
    }

    private fun requireArgumentCount(
        command: String,
        parameters: List<String>,
        minimum: Int,
        maximum: Int,
    ) {
        require(parameters.size in minimum..maximum) {
            "invalid arguments for $command; run with --help"
        }
    }

    private fun optionalPositiveInteger(
        parameters: List<String>,
        index: Int,
        defaultValue: Int,
    ): Int {
        if (index >= parameters.size) {
            return defaultValue
        }
        return parameters[index].toIntOrNull()?.takeIf { it >= 1 }
            ?: throw IllegalArgumentException(
                "numeric arguments must be positive 32-bit integers",
            )
    }

    private fun optionalBoolean(
        parameters: List<String>,
        index: Int,
        defaultValue: Boolean,
    ): Boolean {
        if (index >= parameters.size) {
            return defaultValue
        }
        return when (parameters[index]) {
            "true" -> true
            "false" -> false
            else -> throw IllegalArgumentException(
                "boolean arguments must be the lowercase word true or false",
            )
        }
    }

    private fun requireText(label: String, value: String) {
        PecpoolSigner.requireNonEmpty(label, value)
    }

    private fun parseTimeout(rawValue: String?): Duration {
        val value = rawValue?.takeIf { it.isNotEmpty() } ?: "30"
        val seconds = value.toIntOrNull()?.takeIf { it in 1..300 }
            ?: throw IllegalArgumentException(
                "PECPOOL_API_TIMEOUT must be an integer from 1 to 300 seconds",
            )
        return Duration.ofSeconds(seconds.toLong())
    }

    private fun encodeSecret(value: String): ByteArray {
        return try {
            val encoded = StandardCharsets.UTF_8.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(value))
            ByteArray(encoded.remaining()).also(encoded::get)
        } catch (_: CharacterCodingException) {
            throw IllegalArgumentException("PECPOOL_API_SECRET must contain valid Unicode")
        }
    }

    private fun runSigningSelfTest(stdout: PrintStream, stderr: PrintStream): Int {
        return try {
            val canonical = PecpoolSigner.createCanonicalString(
                "GET",
                "/v1/snapshot",
                "hours=24&includeCharts=true&earningsPageSize=100&payoutsPageSize=100",
                1_780_000_000,
                "8f3c1f0e9d4a4a0c9b2a1f7d6e5c4b3a",
                ByteArray(0),
            )
            val secret = "test-secret".toByteArray(StandardCharsets.UTF_8)
            try {
                check(
                    PecpoolSigner.createSignature(secret, canonical) ==
                        "7fbe58a4ac76d7f17cd289449665cf0f2ba9b3745a106b5672c3bd96f0db95a2",
                )
            } finally {
                secret.fill(0)
            }
            stdout.println("PECPool signing self-test passed.")
            0
        } catch (_: RuntimeException) {
            stderr.println("PECPool signing self-test failed.")
            1
        }
    }

    private fun writeApiError(writer: PrintStream, exception: PecpoolException) {
        val output = linkedMapOf<String, Any?>(
            "success" to false,
            "status_code" to exception.statusCode.takeIf { it > 0 },
            "error_code" to exception.code,
            "message" to exception.message,
            "retry_after_seconds" to exception.retryAfterSeconds,
            "server_time_utc" to exception.serverTimeUtc,
        )
        writer.println(PecpoolJson.toJson(output, pretty = true))
    }

    private fun printHelp(writer: PrintStream) {
        writer.print(
            """
            PECPool API Kotlin Example

            Usage:
              java -jar build/pecpool-api-kotlin-example.jar COMMAND [ARGUMENTS]

            Commands:
              self-test
              ping
              farm
              monitor
              accounts
              account-summary ACCOUNT
              account-monitor ACCOUNT [WORKERS_PAGE] [WORKERS_PAGE_SIZE] [MINERS_PAGE] [MINERS_PAGE_SIZE] [HOURS]
              workers ACCOUNT [PAGE] [PAGE_SIZE] [INCLUDE_CHARTS] [HOURS]
              miners ACCOUNT [PAGE] [PAGE_SIZE] [INCLUDE_CHARTS] [HOURS]
              earnings ACCOUNT [PAGE] [PAGE_SIZE]
              payouts ACCOUNT [PAGE] [PAGE_SIZE]
              account-chart ACCOUNT [HOURS]
              worker-chart ACCOUNT WORKER [HOURS]
              miner-chart ACCOUNT MINER_KEY [HOURS]
              snapshot [HOURS] [INCLUDE_CHARTS] [EARNINGS_PAGE_SIZE] [PAYOUTS_PAGE_SIZE]

            Configuration:
              PECPOOL_API_KEY
              PECPOOL_API_SECRET
              PECPOOL_API_TIMEOUT (default: 30 seconds)

            Boolean arguments must be exactly true or false. Each API command sends one request.
            """.trimIndent() + "\n",
        )
    }

    private fun interface CliCommand {
        @Throws(PecpoolException::class, InterruptedException::class)
        fun execute(client: PecpoolClient): Any?
    }
}
