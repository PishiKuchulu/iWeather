package com.pishi.iweather.data

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * DAT-10: pure retry/backoff policy for provider requests.
 *
 * Retryable: network failures, HTTP 5xx and HTTP 429 (rate limited).
 * Other 4xx are never retried. Waits grow exponentially, a server-provided
 * Retry-After is honoured, and both the single wait and the total waiting
 * time are capped so a request can never hang the UI indefinitely.
 */
object RetryPolicy {
    /** Total tries including the first attempt. */
    const val MAX_ATTEMPTS = 4
    const val BASE_DELAY_MILLIS = 900L
    const val MAX_DELAY_MILLIS = 30_000L
    /** Retry-After may ask for longer than the normal cap, but never beyond this. */
    const val MAX_RETRY_AFTER_MILLIS = 60_000L
    /** Hard cap on the sum of all waits inside one logical request. */
    const val MAX_TOTAL_WAIT_MILLIS = 90_000L

    fun isRetryableStatus(status: Int): Boolean = status == 429 || status >= 500

    /**
     * Wait before retry number [attempt] (0 = first retry). [retryAfterSec] is the
     * parsed Retry-After header when present; it wins over the exponential schedule
     * (still capped). [jitterFraction] in [-0.2, 0.2] decorrelates clients; tests
     * pass 0.0 for an exact schedule.
     */
    fun delayMillis(attempt: Int, retryAfterSec: Long? = null, jitterFraction: Double = 0.0): Long {
        val base = if (retryAfterSec != null && retryAfterSec > 0) {
            min(retryAfterSec * 1000, MAX_RETRY_AFTER_MILLIS)
        } else {
            min(BASE_DELAY_MILLIS shl attempt.coerceIn(0, 10), MAX_DELAY_MILLIS)
        }
        val jittered = base * (1.0 + jitterFraction.coerceIn(-0.2, 0.2))
        return jittered.roundToLong().coerceAtLeast(0L)
    }

    /**
     * Next wait, or null when no further retry is allowed: attempts exhausted or
     * the wait would push total waiting past [MAX_TOTAL_WAIT_MILLIS].
     */
    fun nextDelayMillis(
        attempt: Int,
        waitedSoFarMillis: Long,
        retryAfterSec: Long? = null,
        jitterFraction: Double = 0.0,
    ): Long? {
        if (attempt >= MAX_ATTEMPTS - 1) return null
        val wait = delayMillis(attempt, retryAfterSec, jitterFraction)
        if (waitedSoFarMillis + wait > MAX_TOTAL_WAIT_MILLIS) return null
        return wait
    }

    /** Parses a Retry-After header value: delta-seconds or an HTTP-date. Null when absent/invalid. */
    fun parseRetryAfterSec(header: String?, nowMillis: Long = System.currentTimeMillis()): Long? {
        val value = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        value.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
        val date = runCatching {
            ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME)
        }.getOrNull() ?: return null
        val deltaSec = (date.toInstant().toEpochMilli() - nowMillis) / 1000
        return deltaSec.coerceAtLeast(0L)
    }
}
