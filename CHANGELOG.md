# Changelog

All notable changes to this repository are documented here.

## [1.0.0] - 2026-08-26

### Added

- Dependency-free Kotlin/JVM 2.4.10 client for all 14 published PECPool API v1 endpoints
- Exact HMAC-SHA256 signing and ordered UTF-8 RFC 3986 encoding
- Nullable `*Dto` models for all 29 schemas and 81 distinct published JSON fields
- Fixed-origin JDK HTTPS transport with normal TLS verification and redirects disabled
- Bounded strict JSON parsing with explicit DTO mapping
- Allow-listed `.env` configuration with process-environment precedence
- One-operation-per-command CLI and executable fat JAR build scripts
- Shared synthetic signing fixture and a comprehensive deterministic offline suite
- English API, security, contribution, publication, and machine-readable documentation

[1.0.0]: https://github.com/PECPool/pecpool-api-kotlin-example/releases/tag/v1.0.0
