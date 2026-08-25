# PECPool API v1 Integration Reference

This file summarizes the public connection contract used by this repository. The current source of truth is the [PECPool OpenAPI document](https://api.pecpool.com/pecpoolapi/v1/pecpoolapi.json).

- Base URL: `https://api.pecpool.com`
- API version: `v1`
- Access mode: read-only
- Current operations: `GET`
- Authentication: HMAC-SHA256
- Published paths: 14
- Published schemas: 29
- Distinct published JSON fields: 81
- Last verified: 2026-08-26

Only public connection requirements are documented here.

## Required Headers

Every `/v1` request requires:

| Header | Value |
| --- | --- |
| `X-PECPool-Key` | Authorized Farm API Key |
| `X-PECPool-Timestamp` | Current Unix UTC time in seconds |
| `X-PECPool-Nonce` | Unique random string, 8–128 characters |
| `X-PECPool-Signature` | Lowercase hexadecimal HMAC-SHA256 signature |

The API Secret is the local HMAC key. Never send it in a header, URL, body, log, issue, or response.

The default server timestamp tolerance published in the OpenAPI description is 300 seconds. Use an accurately synchronized system clock.

## Canonical Request

Join these values with the literal LF character `\n` and no extra newline at the end:

```text
METHOD
PATH
QUERY_STRING
TIMESTAMP
NONCE
BODY_SHA256
```

For example, this URL:

```text
https://api.pecpool.com/v1/snapshot?hours=24&includeCharts=true&earningsPageSize=100&payoutsPageSize=100
```

produces this canonical request when the shown synthetic timestamp and nonce are used:

```text
GET
/v1/snapshot
hours=24&includeCharts=true&earningsPageSize=100&payoutsPageSize=100
1780000000
8f3c1f0e9d4a4a0c9b2a1f7d6e5c4b3a
e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855
```

The final line is the SHA-256 hash of an empty body. Generate the signature with:

```text
lowercase_hex(HMAC-SHA256(API_SECRET, canonical_request))
```

With the synthetic secret `test-secret`, the signature is:

```text
7fbe58a4ac76d7f17cd289449665cf0f2ba9b3745a106b5672c3bd96f0db95a2
```

These fixture values are public test data, not working credentials.

## Exact Encoding Rules

- Uppercase the HTTP method.
- Sign only the final encoded path beginning with `/`; do not include the domain.
- Do not include the leading `?` in `QUERY_STRING`.
- When the URL has no query, keep the query line empty.
- Preserve identical query parameter order and percent-encoding in the signature and URL.
- Encode query names, values, and individual path segments with UTF-8 RFC 3986 percent-encoding.
- Encode spaces as `%20`, not `+`.
- Encode booleans as lowercase `true` and `false`.
- Use Unix seconds, not milliseconds.
- Create a new nonce, timestamp, canonical request, and signature for every new attempt.
- Never use a platform-specific line separator in the canonical request.

`PecpoolSigner.buildQueryString` accepts ordered query values and builds the query once. The client uses that exact string for the URI and signature, then verifies the final target before sending.

## Public Endpoints

| Method | Path | Query parameters and defaults | Successful Kotlin data type |
| --- | --- | --- | --- |
| `GET` | `/v1/ping` | — | `ApiResponse<PingDto>` |
| `GET` | `/v1/farm` | — | `ApiResponse<FarmDto>` |
| `GET` | `/v1/monitor` | — | `ApiResponse<MonitorDto>` |
| `GET` | `/v1/accounts` | — | `ApiResponse<List<AccountSummaryDto>>` |
| `GET` | `/v1/accounts/{account}/summary` | — | `ApiResponse<AccountSummaryDto>` |
| `GET` | `/v1/accounts/{account}/monitor` | `workersPage=1`, `workersPageSize=100`, `minersPage=1`, `minersPageSize=100`, `hours=24` | `ApiResponse<AccountMonitorDto>` |
| `GET` | `/v1/accounts/{account}/workers` | `page=1`, `pageSize=100`, `includeCharts=false`, `hours=24` | `ApiResponse<List<WorkerDto>>` |
| `GET` | `/v1/accounts/{account}/miners` | `page=1`, `pageSize=100`, `includeCharts=false`, `hours=24` | `ApiResponse<List<MinerDto>>` |
| `GET` | `/v1/accounts/{account}/earnings` | `page=1`, `pageSize=100` | `ApiResponse<List<EarningDto>>` |
| `GET` | `/v1/accounts/{account}/payouts` | `page=1`, `pageSize=100` | `ApiResponse<List<PayoutDto>>` |
| `GET` | `/v1/accounts/{account}/charts/hashrate` | `hours=24` | `ApiResponse<List<ChartPointDto>>` |
| `GET` | `/v1/accounts/{account}/workers/{worker}/charts/hashrate` | `hours=24` | `ApiResponse<List<ChartPointDto>>` |
| `GET` | `/v1/accounts/{account}/miners/{minerKey}/charts/hashrate` | `hours=24` | `ApiResponse<List<ChartPointDto>>` |
| `GET` | `/v1/snapshot` | `hours=24`, `includeCharts=true`, `earningsPageSize=100`, `payoutsPageSize=100` | `ApiResponse<SnapshotDto>` |

All query parameters are optional. All path parameters shown in braces are required. The CLI sends the documented defaults explicitly and signs those exact values. The public specification does not define configured numeric maximums; handle `PAGE_SIZE_TOO_LARGE` without inventing a limit.

## Response Envelope

Successful methods return `ApiResponse<T>` with these public components:

| Component | Kotlin type | Meaning |
| --- | --- | --- |
| `success` | `Boolean?` | Request result flag |
| `data` | `T?` | Endpoint-specific object or list |
| `pagination` | `PaginationInfo?` | Page information |
| `serverTimeUtc` | `Instant?` | Validated server timestamp |

Pagination can contain `page`, `pageSize`, `totalRows`, `totalPages`, and `hasNextPage`. OpenAPI `int64` values remain exact Kotlin `Long` values.

DTO properties are nullable where the current schemas do not require them. BTC and USD values remain `String`. Consumers should tolerate new response fields.

## Rate Limit

Each Farm Key may make one request every 10 seconds across the API. The published description specifies the HTTP `Retry-After` header for `429`. The example also defensively accepts a nonnegative `retryAfterSeconds` body field when the header is absent, but that field is not declared by the current OpenAPI schemas.

The example client performs no automatic retry. Any caller-initiated attempt must wait for the delay and create a new timestamp, nonce, canonical request, and signature.

## Error Envelope

The current OpenAPI document does not declare an error-response component schema. For defensive interoperability, the client recognizes these conventional public fields when present:

```json
{
  "success": false,
  "errorCode": "ERROR_CODE",
  "message": "Response detail not exposed by this client",
  "retryAfterSeconds": null,
  "serverTimeUtc": "2026-08-26T00:00:00Z"
}
```

Documented common codes include:

- `INVALID_KEY`
- `INACTIVE_KEY`
- `INVALID_SIGNATURE`
- `INVALID_TIMESTAMP`
- `INVALID_NONCE`
- `RATE_LIMITED`
- `ACCOUNT_NOT_ALLOWED`
- `PAGE_SIZE_TOO_LARGE`

Treat any non-2xx HTTP status or explicit `success: false` envelope as a failed request. The example intentionally ignores the response `message` and exposes only sanitized error metadata.

## Kotlin/JVM Transport Rules

- Use `java.net.http.HttpClient` from JDK 17 or newer.
- Keep certificate and hostname verification enabled.
- Allow TLS 1.2 and TLS 1.3.
- Disable redirects for signed requests.
- Keep production requests on HTTP/1.1.
- Keep the production origin fixed to `https://api.pecpool.com`.
- Preserve the exact signed raw path and raw query.
- Apply a bounded whole-response deadline and a 64 MiB response-body limit.
- Never print authentication headers, canonical strings, signatures, secrets, or account response content.
- Do not add automatic retries for signed requests.

The package-level injected transport, clock, and nonce seam supports deterministic offline tests. The public production constructor does not accept another API origin.
