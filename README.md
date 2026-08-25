<div align="center">

# PECPool API — Kotlin Example

**A secure, typed Kotlin/JVM client and command-line example for the read-only PECPool API v1.**

[![Kotlin 2.4.10](https://img.shields.io/badge/Kotlin-2.4.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/docs/command-line.html)
[![JDK 17+](https://img.shields.io/badge/JDK-17%2B-ED8B00?logo=openjdk&logoColor=white)](https://adoptium.net/temurin/releases/)
[![Third-party dependencies](https://img.shields.io/badge/third--party_dependencies-none-2EA44F)](main-sources.txt)
[![API v1](https://img.shields.io/badge/PECPool_API-v1-0A7EA4)](https://api.pecpool.com/)
[![Read only](https://img.shields.io/badge/access-read--only-2EA44F)](https://api.pecpool.com/index.html)
[![MIT License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

[Official Website](https://pecpool.com/) · [Control Panel](https://cp.pecpool.com/) · [API Documentation](https://api.pecpool.com/index.html) · [OpenAPI](https://api.pecpool.com/pecpoolapi/v1/pecpoolapi.json) · [Support](https://pecpool.com/contact/)

</div>

> [!IMPORTANT]
> Run this project only in a trusted server-side environment. Never embed a Farm API Secret in browser code, a mobile application, a distributed desktop program, a public repository, a screenshot, a command-line argument, or a log.

## What This Repository Is

This repository is the official Kotlin/JVM connection example for the public PECPool API at `https://api.pecpool.com`. It implements only the technical details required to authenticate and call the published read-only endpoints.

It includes:

- Kotlin 2.4.10 source targeting JDK 17 and newer
- Typed nullable DTO mapping coverage for all 29 published response schemas
- Explicit mapping for all 81 distinct published JSON fields
- Exact HMAC-SHA256 signing through Java Cryptography Architecture
- Ordered UTF-8 RFC 3986 query and path-segment encoding
- A typed synchronous method for every published API v1 endpoint
- Fixed-host HTTPS through the JDK HTTP client
- Normal certificate and hostname verification, TLS 1.2 and TLS 1.3, HTTP/1.1, and redirect blocking
- Request deadlines and a 64 MiB response-body limit
- Safe API and `Retry-After` handling without automatic retries
- A bounded strict JSON reader with explicit DTO mapping
- A CLI that performs exactly one API operation per invocation
- A comprehensive deterministic offline test suite using an injected transport seam
- Human-readable and machine-readable repository metadata

Application code and tests use the Kotlin standard library and JDK only. The executable JAR bundles the Kotlin runtime and needs no third-party runtime library. Gradle and Maven are not required.

Every uploadable file remains at the repository root for direct GitHub upload. Kotlin files still use the named package `com.pecpool.api.example`; package directories are created only inside ignored build output.

This repository contains only public API connection behavior and synthetic test data.

## Official Resources

| Resource | Official URL |
| --- | --- |
| PECPool website | [https://pecpool.com](https://pecpool.com/) |
| PECPool control panel | [https://cp.pecpool.com](https://cp.pecpool.com/) |
| API base URL | [https://api.pecpool.com](https://api.pecpool.com/) |
| Interactive API documentation | [https://api.pecpool.com/index.html](https://api.pecpool.com/index.html) |
| Canonical OpenAPI document | [OpenAPI JSON](https://api.pecpool.com/pecpoolapi/v1/pecpoolapi.json) |
| Help and FAQs | [https://pecpool.com/faqs](https://pecpool.com/faqs/) |
| Contact and support | [https://pecpool.com/contact](https://pecpool.com/contact/) |

Always verify the complete hostname before using an API key or secret. The production client sends signed requests only to `https://api.pecpool.com`.

## Requirements

- Kotlin command-line compiler 2.4.10, including `kotlinc`
- JDK 17 or newer, including `java`
- An authorized PECPool Farm API Key and Secret

Check the local toolchain:

```bash
kotlinc -version
java -version
```

No package manager or dependency download is required by the project.

## 60-Second Quick Start

### Linux or macOS

1. Build and run the complete offline suite:

   ```bash
   sh build.sh all
   ```

2. Copy the example configuration:

   ```bash
   cp .env.example .env
   ```

3. Put your authorized Farm credentials in `.env`:

   ```dotenv
   PECPOOL_API_KEY=your_farm_api_key
   PECPOOL_API_SECRET=your_farm_api_secret
   PECPOOL_API_TIMEOUT=30
   ```

4. Protect the local file where supported:

   ```bash
   chmod 600 .env
   ```

5. Make one signed request:

   ```bash
   java -jar build/pecpool-api-kotlin-example.jar ping
   ```

### Windows PowerShell

```powershell
./build.ps1 all
Copy-Item .env.example .env
java -jar build/pecpool-api-kotlin-example.jar ping
```

The CLI reads only the three documented settings. Existing operating-system environment variables take precedence over `.env`; the loader does not expand variables or modify the process environment.

> [!NOTE]
> Every API command performs exactly one operation. Wait at least 10 seconds before running another command with the same Farm Key.

## Build Commands

The included scripts accept `all`, `compile`, `test`, `jar`, or `clean`.

```bash
sh build.sh all
sh build.sh test
sh build.sh jar
```

```powershell
./build.ps1 all
./build.ps1 test
./build.ps1 jar
```

The build targets JVM 17, uses UTF-8, treats Kotlin compiler warnings as errors, runs the offline suite, and creates an executable JAR containing the Kotlin runtime. Generated classes and JARs remain under ignored `build/`.

Deterministic source lists keep production and test compilation separate:

- `main-sources.txt` contains application source files.
- `test-sources.txt` contains the offline test entry point.

## CLI Examples

Show every command without requiring credentials:

```bash
java -jar build/pecpool-api-kotlin-example.jar --help
```

Retrieve high-level data:

```bash
java -jar build/pecpool-api-kotlin-example.jar ping
java -jar build/pecpool-api-kotlin-example.jar farm
java -jar build/pecpool-api-kotlin-example.jar monitor
java -jar build/pecpool-api-kotlin-example.jar accounts
java -jar build/pecpool-api-kotlin-example.jar snapshot
```

Retrieve account-specific data:

```bash
java -jar build/pecpool-api-kotlin-example.jar account-summary YOUR_ACCOUNT
java -jar build/pecpool-api-kotlin-example.jar account-monitor YOUR_ACCOUNT
java -jar build/pecpool-api-kotlin-example.jar workers YOUR_ACCOUNT
java -jar build/pecpool-api-kotlin-example.jar miners YOUR_ACCOUNT
java -jar build/pecpool-api-kotlin-example.jar earnings YOUR_ACCOUNT 1 100
java -jar build/pecpool-api-kotlin-example.jar payouts YOUR_ACCOUNT 1 100
```

Request charts or custom snapshot options:

```bash
java -jar build/pecpool-api-kotlin-example.jar account-chart YOUR_ACCOUNT 24
java -jar build/pecpool-api-kotlin-example.jar worker-chart YOUR_ACCOUNT YOUR_WORKER 24
java -jar build/pecpool-api-kotlin-example.jar miner-chart YOUR_ACCOUNT YOUR_MINER_KEY 24
java -jar build/pecpool-api-kotlin-example.jar snapshot 24 true 100 100
```

Boolean arguments must be the literal lowercase word `true` or `false`. Page numbers, page sizes, and hours must be positive 32-bit integers. This is local input validation; the public API may enforce additional configured limits.

## Endpoint and Command Reference

All published operations are `GET` and require HMAC authentication.

| CLI command | API path | Optional arguments and defaults |
| --- | --- | --- |
| `ping` | `/v1/ping` | — |
| `farm` | `/v1/farm` | — |
| `monitor` | `/v1/monitor` | — |
| `accounts` | `/v1/accounts` | — |
| `account-summary ACCOUNT` | `/v1/accounts/{account}/summary` | — |
| `account-monitor ACCOUNT` | `/v1/accounts/{account}/monitor` | `workersPage=1`, `workersPageSize=100`, `minersPage=1`, `minersPageSize=100`, `hours=24` |
| `workers ACCOUNT` | `/v1/accounts/{account}/workers` | `page=1`, `pageSize=100`, `includeCharts=false`, `hours=24` |
| `miners ACCOUNT` | `/v1/accounts/{account}/miners` | `page=1`, `pageSize=100`, `includeCharts=false`, `hours=24` |
| `earnings ACCOUNT` | `/v1/accounts/{account}/earnings` | `page=1`, `pageSize=100` |
| `payouts ACCOUNT` | `/v1/accounts/{account}/payouts` | `page=1`, `pageSize=100` |
| `account-chart ACCOUNT` | `/v1/accounts/{account}/charts/hashrate` | `hours=24` |
| `worker-chart ACCOUNT WORKER` | `/v1/accounts/{account}/workers/{worker}/charts/hashrate` | `hours=24` |
| `miner-chart ACCOUNT MINER_KEY` | `/v1/accounts/{account}/miners/{minerKey}/charts/hashrate` | `hours=24` |
| `snapshot` | `/v1/snapshot` | `hours=24`, `includeCharts=true`, `earningsPageSize=100`, `payoutsPageSize=100` |

For current parameter and response definitions, use the [canonical OpenAPI document](https://api.pecpool.com/pecpoolapi/v1/pecpoolapi.json). `API.md` provides a compact integration reference.

## Authentication

Every `/v1` request sends these headers:

```http
X-PECPool-Key: your_farm_key
X-PECPool-Timestamp: unix_timestamp_seconds
X-PECPool-Nonce: unique_random_string
X-PECPool-Signature: lowercase_hex_hmac_sha256
```

The API Secret is never sent. It is used locally as the HMAC key.

Create the canonical string with exactly six LF-separated values:

```text
METHOD
PATH
QUERY_STRING
TIMESTAMP
NONCE
BODY_SHA256
```

Signing rules:

- `METHOD` is uppercase, currently `GET`.
- `PATH` contains only the final encoded URL path, never the scheme or hostname.
- `QUERY_STRING` is the exact encoded query sent in the URL, without `?`.
- An empty query still occupies an empty line in the canonical string.
- `TIMESTAMP` is current Unix time in UTC seconds, not milliseconds.
- `NONCE` is unique for every request and contains 8–128 characters.
- `BODY_SHA256` is the SHA-256 hash of the exact request body.
- Canonical lines always use the literal character `\n`, including on Windows.
- There is no newline after the final line.

All current operations are `GET` requests with an empty body. Their body hash is:

```text
e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855
```

Generate the header value as:

```text
lowercase_hex(HMAC-SHA256(API_SECRET, canonical_string))
```

`PecpoolSigner.kt` builds an ordered query exactly once and reuses the same encoded string in the signature and final URI.

> [!WARNING]
> Do not use form encoding for a canonical query and do not sign a separately reconstructed or sorted query. Form encoding can write spaces as `+`; PECPool signing requires RFC 3986 `%20`. Any change in order, encoding, boolean case, path, or newline placement produces `INVALID_SIGNATURE`.

## Use the Typed Client

The CLI demonstrates all fourteen methods. A trusted Kotlin/JVM application can use the client directly:

```kotlin
import com.pecpool.api.example.ApiResponse
import com.pecpool.api.example.PecpoolClient
import com.pecpool.api.example.SnapshotDto
import java.time.Duration

val secret = System.getenv("PECPOOL_API_SECRET").toByteArray(Charsets.UTF_8)
try {
    PecpoolClient(
        System.getenv("PECPOOL_API_KEY"),
        secret,
        Duration.ofSeconds(30),
    ).use { client ->
        val response: ApiResponse<SnapshotDto> =
            client.snapshot(24, true, 100, 100)
        // Use response.data only inside the trusted server process.
    }
} finally {
    secret.fill(0)
}
```

The client owns a defensive secret-byte copy and clears that retained buffer on `close()`. Kotlin strings, environment storage, allocator copies, cryptography providers, garbage collection, crash dumps, and runtime behavior mean complete in-memory erasure cannot be guaranteed. Use normal process isolation and secret-manager controls.

## Responses and Types

Successful methods return `ApiResponse<T>`. DTO property mappings preserve the published JSON names.

Important type choices:

- Properties not required by the current schemas use nullable Kotlin types.
- Arrays use nullable immutable `List<T>` values where the schema permits absence or null.
- BTC and USD decimal values remain `String` and are never converted to binary floating point.
- OpenAPI `int32` and `int64` values use `Int` and `Long`.
- Published date-time values use `java.time.Instant`.
- Unknown JSON fields are ignored for forward compatibility.
- Known fields are type-checked; incompatible JSON produces `INVALID_RESPONSE`.
- Invalid UTF-8, trailing JSON, excessive nesting, and duplicate object keys are rejected.

The CLI writes indented JSON with the included encoder.

## Errors and Rate Limits

The API allows one request every 10 seconds per Farm Key. The published description specifies the HTTP `Retry-After` header for `429` responses. The client also defensively recognizes a nonnegative `retryAfterSeconds` field when the header is absent; that body field is not declared by the current OpenAPI schemas.

The client performs no automatic retry. Any caller-initiated attempt must wait for the required delay and generate a new timestamp, nonce, canonical request, and signature.

`PecpoolException` exposes only sanitized metadata:

- HTTP status, when a response exists
- Public error code
- Retry delay
- Server time
- A generic safe description

It does not retain authentication material, raw response content, or low-level transport details.

Common public error codes include:

- `INVALID_KEY`
- `INACTIVE_KEY`
- `INVALID_SIGNATURE`
- `INVALID_TIMESTAMP`
- `INVALID_NONCE`
- `RATE_LIMITED`
- `ACCOUNT_NOT_ALLOWED`
- `PAGE_SIZE_TOO_LARGE`

## Security Defaults

- The production origin is fixed to `https://api.pecpool.com`.
- Standard certificate and hostname verification remain enabled.
- TLS 1.2 and TLS 1.3 are allowed.
- Redirects are disabled so signed headers cannot be forwarded.
- Production requests use HTTP/1.1.
- The transport sets the documented JDK 17 connection-retry switch before creating its HTTP client.
- Every dynamic path value is encoded as one path segment.
- Query order and encoding are verified against the final URI before sending.
- A cryptographically random 32-character hexadecimal nonce is generated per request.
- A 1–300 second deadline covers headers and the complete response body.
- Response bodies larger than 64 MiB are rejected.
- No automatic retry can accidentally reuse a nonce.
- `.env`, compiled classes, JARs, build output, logs, and editor files are ignored by Git.

Read `SECURITY.md` before integrating credentials into a production application.

## Verify Offline

The tests use synthetic values and injected responses. They make no live PECPool requests and require no credentials:

```bash
sh build.sh test
```

Run the complete warning-free build and create the executable JAR:

```bash
sh build.sh all
```

Run the signing smoke test through the executable JAR:

```bash
java -jar build/pecpool-api-kotlin-example.jar self-test
```

The deterministic offline suite covers the shared HMAC fixture, exact LF canonicalization, RFC 3986 encoding, Unicode validation, header generation, nonce quality, all fourteen endpoint mappings, final signed URIs, path-segment safety, nullable DTOs, monetary strings, exact `Long` values, rate-limit handling, explicit API failures, malformed JSON, transport-detail redaction, redirect blocking, bounded responses, local configuration, credential copying, fixed-origin enforcement, CLI validation, help, and self-test behavior.

## Repository Files

| File | Purpose |
| --- | --- |
| `PecpoolClient.kt` | Fixed-host client and all typed endpoint methods |
| `PecpoolTransport.kt` | JDK HTTP transport and offline injection seam |
| `PecpoolSigner.kt` | Encoding, canonical request, hashes, HMAC, and nonce generation |
| `PecpoolModels.kt` | DTO mappings for all 29 response schemas and their 81 distinct JSON fields |
| `PecpoolJson.kt` | Explicit public response-to-DTO mapping |
| `SimpleJson.kt` | Bounded strict JSON reader and writer |
| `PecpoolException.kt` | Sanitized public error type |
| `Environment.kt` | Minimal allow-listed local `.env` reader |
| `Main.kt` | One-operation-per-command CLI |
| `PecpoolTests.kt` | Deterministic offline regression suite |
| `main-sources.txt` | Deterministic production compilation list |
| `test-sources.txt` | Deterministic offline test compilation list |
| `build.sh` and `build.ps1` | Cross-platform compile, test, and executable JAR commands |
| `signing-test-vector.json` | Synthetic deterministic signing fixture |
| `API.md` | Public API integration reference |
| `SECURITY.md` | Credential handling and reporting guidance |
| `GITHUB.md` | Exact repository publication settings |
| `AGENTS.md` and `llms.txt` | Guardrails and context for automated tools |
| `project-metadata.json` | Machine-readable repository metadata |

## Public-Only Scope

This example intentionally contains only information required to connect to the published API. If a required integration detail is not in the public documentation or canonical OpenAPI document, ask PECPool support instead of guessing.

## Support

- API documentation: [https://api.pecpool.com/index.html](https://api.pecpool.com/index.html)
- Help and FAQs: [https://pecpool.com/faqs](https://pecpool.com/faqs/)
- Contact: [https://pecpool.com/contact](https://pecpool.com/contact/)

Never include a real API Secret or account response content in a support request.

## License

Released under the MIT License. See `LICENSE`.
