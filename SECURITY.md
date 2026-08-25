# Security Policy

## Supported Example Version

Security fixes are applied to the latest version on the default branch. This repository is a public API integration example.

## Protect Farm Credentials

- Run signed API code only in a trusted server-side environment.
- Keep `PECPOOL_API_SECRET` in a secret manager or protected process environment when possible.
- Use `.env` only for local development, restrict its permissions, and never commit it.
- Never place a key or secret in browser code, a mobile application, a distributed desktop application, a command-line argument, a URL, a screenshot, an issue, or a log.
- Rotate a credential immediately if it may have been exposed.
- Grant and retain only the access required for the intended Farm integration.

The client stores a defensive copy of secret bytes and overwrites that retained array on `close()`. Kotlin strings, environment storage, allocator copies, garbage collection, cryptography providers, crash dumps, and runtime behavior mean complete in-memory erasure cannot be guaranteed. Use normal host, process, and secret-manager protections.

## Safe Integration Defaults

The production client:

- Sends signed requests only to `https://api.pecpool.com`
- Uses normal certificate and hostname verification
- Allows TLS 1.2 and TLS 1.3
- Disables redirects
- Uses HTTP/1.1 with a bounded deadline covering headers and the complete body
- Encodes dynamic path values as single RFC 3986 segments
- Reuses the exact ordered query string for signing and transport
- Generates a fresh secure nonce for every request
- Rejects response bodies larger than 64 MiB
- Rejects malformed, ambiguous, excessive-depth, or type-incompatible JSON
- Exposes sanitized errors without raw bodies or low-level transport details
- Performs no automatic retry

If a caller retries after a failure or rate limit, it must wait as required and create a new timestamp, nonce, canonical request, and signature.

## Dependency and Build Safety

Application code and tests use only the Kotlin standard library and JDK. The executable JAR bundles the Kotlin runtime. Review the Kotlin compiler distribution and JDK as part of the normal software supply-chain process.

Run the warning-free build and offline suite before publication:

```bash
sh build.sh all
java -jar build/pecpool-api-kotlin-example.jar self-test
java -jar build/pecpool-api-kotlin-example.jar --help
```

Generated content belongs under ignored `build/` and must not be committed.

## Logging

Do not log:

- API keys or secrets
- Authentication headers
- Canonical request strings
- Signatures or nonces
- Raw error bodies
- Farm, account, worker, miner, earning, or payout response content

Log only sanitized status, error code, retry delay, and operational correlation data that your environment requires.

## Reporting a Vulnerability

Do not publish a vulnerability, credential, or account response in a public issue. Use the official [PECPool contact page](https://pecpool.com/contact/) and provide only the minimum information needed to reproduce the issue safely.

For general API usage questions, use the same official support channel after reviewing the [API documentation](https://api.pecpool.com/index.html).
