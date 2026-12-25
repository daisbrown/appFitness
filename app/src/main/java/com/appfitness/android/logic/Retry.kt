package com.appfitness.android.logic

import java.time.Instant
import java.time.ZoneId

/**
 * When to resend a queued AI request after a temporary failure (overload, 429, no network).
 * Only failures known not to have been billed are retried automatically; after GIVE_UP_MS
 * the user decides (except QUOTA_DAY, which waits until midnight Pacific time).
 */
object Retry {
    const val FIRST_MS = 30_000L
    const val MAX_MS = 15 * 60_000L
    const val GIVE_UP_MS = 6 * 60 * 60_000L
    /** Overload refusals after which a queued request goes to the next recognizer with a key. */
    const val BUSY_TRIES = 3
    private val PACIFIC = ZoneId.of("America/Los_Angeles")

    /** Delay after the given failed attempt (1-based): 30 s, 1, 2, 4, 8 min, then every 15 min. */
    fun delayMs(attempt: Int): Long {
        val n = (attempt - 1).coerceIn(0, 20)
        return (FIRST_MS shl n).coerceAtMost(MAX_MS)
    }

    /** Epoch ms of the next midnight in America/Los_Angeles (when Gemini daily quotas reset). */
    fun nextQuotaResetMs(nowMs: Long): Long =
        Instant.ofEpochMilli(nowMs).atZone(PACIFIC).toLocalDate().plusDays(1).atStartOfDay(PACIFIC).toInstant().toEpochMilli()

    /** The request has been failing since sinceMs for too long: stop and let the user decide. */
    fun giveUp(sinceMs: Long, nowMs: Long): Boolean = nowMs - sinceMs >= GIVE_UP_MS

    /**
     * An overload on this try moves on to the next recognizer: the request has failed
     * failedBefore times already, the last of them (lastBusy) for overload, so this is the
     * BUSY_TRIES-th. Waiting longer for one overloaded model left requests hanging for hours.
     */
    fun swapBusy(failedBefore: Int, lastBusy: Boolean): Boolean = lastBusy && failedBefore >= BUSY_TRIES - 1
}
