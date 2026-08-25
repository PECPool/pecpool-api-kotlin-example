# Contributor and Automated Tool Guide

This repository is a public Kotlin/JVM connection example for the read-only PECPool API. Keep every change limited to published integration behavior.

## Public Sources of Truth

- API base: `https://api.pecpool.com`
- Documentation: `https://api.pecpool.com/index.html`
- OpenAPI: `https://api.pecpool.com/pecpoolapi/v1/pecpoolapi.json`

Do not add service topology, unpublished endpoints, non-public addresses, real credentials, customer data, account response content, or operational secrets.

## Signing Invariants

- Keep the canonical request at exactly six LF-separated lines with no trailing LF.
- Preserve the exact encoded query order between the signature and final URI.
- Use strict UTF-8 RFC 3986 encoding, not form encoding.
- Encode dynamic values exactly once and protect `.` and `..` path segments.
- Use Unix UTC seconds and a fresh cryptographically random nonce for every request.
- Keep signatures as lowercase hexadecimal HMAC-SHA256.
- Never send or log the API Secret.

## Transport Invariants

- Keep the production origin fixed to `https://api.pecpool.com`.
- Keep normal certificate and hostname verification enabled.
- Keep TLS 1.2 and TLS 1.3, HTTP/1.1, and redirects disabled.
- Keep deadlines between 1 and 300 seconds and the response-body limit at 64 MiB.
- Do not add automatic retries. A new attempt requires a new timestamp, nonce, and signature.
- Keep raw errors, authentication headers, signatures, and transport details out of public exceptions.

## Kotlin and Model Invariants

- Support Kotlin 2.4.10 on JDK 17 and newer.
- Keep every `.kt` source file at the repository root while retaining package `com.pecpool.api.example`.
- Keep application code and offline tests on the Kotlin standard library and JDK.
- Use `*Dto` names for endpoint and domain models; keep the shared `ApiResponse`, `PagedData`, and `PaginationInfo` wrappers unchanged.
- Use nullable properties where current schemas have no required-property lists.
- Keep BTC and USD decimal values as `String`.
- Keep OpenAPI `int32` and `int64` values as `Int` and `Long`.
- Use `java.time.Instant` for published date-time values.
- Continue accepting unknown JSON fields for forward compatibility while rejecting malformed and ambiguous JSON.
- Keep `main-sources.txt` and `test-sources.txt` synchronized with the Kotlin files.

## Verification

Before proposing a change, run:

```bash
sh build.sh all
java -jar build/pecpool-api-kotlin-example.jar --help
java -jar build/pecpool-api-kotlin-example.jar self-test
```

The tests must remain fully offline and must not require credentials.

## Repository Layout

All uploadable files intentionally remain at the repository root. Build output may contain package directories under ignored `build/`, but generated files must never be committed or included in the release ZIP.
