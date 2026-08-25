package com.pecpool.api.example

import java.time.Instant

/** A sanitized API, transport, redirect, or response failure. */
class PecpoolException internal constructor(
    message: String?,
    val statusCode: Int,
    val code: String?,
    val retryAfterSeconds: Long?,
    val serverTimeUtc: Instant?,
) : Exception(message.takeUnless { it.isNullOrEmpty() } ?: "the PECPool API request failed")
