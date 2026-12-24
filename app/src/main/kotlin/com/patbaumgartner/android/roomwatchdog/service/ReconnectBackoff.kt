package com.patbaumgartner.android.roomwatchdog.service

import kotlin.math.min
import kotlin.math.pow

/**
 * Exponential backoff with jitter for reconnect attempts.
 * The jitter prevents thundering herd when multiple clients reconnect simultaneously.
 */
private const val MIN_BACKOFF_MS = 5_000L
private const val MAX_BACKOFF_MS = 20 * 60 * 1000L
private const val JITTER_MS = 2_000L

/**
 * Calculates the delay before the next reconnect attempt.
 * @param attempt The attempt number (0 = first attempt).
 * @param jitter Supplies the jitter in milliseconds to add to the capped exponential delay.
 * @return Delay in milliseconds, bounded by [MIN_BACKOFF_MS] and [MAX_BACKOFF_MS] plus jitter.
 */
fun backoffMillis(
    attempt: Int,
    jitter: (Long) -> Long = { (0..JITTER_MS).random().toLong() }
): Long {
    val exponential = MIN_BACKOFF_MS * 2.0.pow(attempt)
    val capped = min(exponential, MAX_BACKOFF_MS.toDouble()).toLong()
    return capped + jitter(0L)
}
