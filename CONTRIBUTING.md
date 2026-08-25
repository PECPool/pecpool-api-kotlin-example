# Contributing

Thank you for improving the PECPool Kotlin API example. Contributions should remain focused on the published read-only API integration.

## Before You Start

- Read `README.md`, `API.md`, `SECURITY.md`, and `AGENTS.md`.
- Treat the [canonical OpenAPI document](https://api.pecpool.com/pecpoolapi/v1/pecpoolapi.json) as the source of truth.
- Do not include a real key, secret, response, account identifier, wallet, log, address, or unpublished service information.
- Keep every uploadable source and documentation file at the repository root.
- Preserve package `com.pecpool.api.example` in every Kotlin file.
- Keep application code and tests on the Kotlin standard library and JDK unless maintainers explicitly approve a scope change.

## Development

Use Kotlin 2.4.10 and JDK 17 or newer.

On Linux or macOS:

```bash
sh build.sh all
```

On Windows PowerShell:

```powershell
./build.ps1 all
```

The build treats Kotlin compiler warnings as errors, runs the complete offline suite, and creates the executable JAR. No test may contact a live service or require a credential.

Keep `main-sources.txt` and `test-sources.txt` synchronized when adding, renaming, or removing Kotlin files.

## Change Requirements

- Preserve the six-line signing format and literal LF separators.
- Preserve exact query order and RFC 3986 encoding.
- Preserve the fixed HTTPS origin, normal TLS validation, redirect blocking, deadlines, response limit, and sanitized errors.
- Add or update offline tests for behavior changes.
- Keep all published monetary strings exact.
- Use nullable Kotlin properties where the current schemas do not require values.
- Keep OpenAPI `int32` and `int64` values as `Int` and `Long`.
- Use `java.time.Instant` for published date-time values.
- Accept unknown JSON fields for forward compatibility.
- Reject malformed JSON and incompatible known field values.
- Do not invent unpublished limits, endpoints, fields, or error schemas.
- Update README and API reference when public behavior changes.

## Pull Requests

Describe the public integration problem, the change, and the offline validation performed. Keep each pull request focused. Confirm that build output, `.env`, credentials, account responses, editor state, and logs are absent.
