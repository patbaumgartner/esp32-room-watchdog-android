package com.patbaumgartner.android.roomwatchdog.service

import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectBackoffTest {

    @Test
    fun `attempt 0 returns minimum backoff`() {
        val delay = backoffMillis(0) { 0 }
        assertTrue("delay must be at least MIN_BACKOFF_MS (5000) plus jitter 0-2000", delay >= 5_000L)
        assertTrue("delay must be at most MAX_BACKOFF_MS (1200000) plus jitter 2000", delay <= 1_200_000L)
    }

    @Test
    fun `attempt 1 doubles the minimum backoff`() {
        val delay = backoffMillis(1) { 0 }
        assertTrue("delay must be at least 10000 with no jitter", delay >= 10_000L)
    }

    @Test
    fun `exponential growth until maximum`() {
        val delays = (0..20).map { backoffMillis(it) { 0 } }

        // First few should grow exponentially
        assertTrue("attempt 0 < attempt 1", delays[0] < delays[1])
        assertTrue("attempt 1 < attempt 2", delays[1] < delays[2])
        assertTrue("attempt 2 < attempt 3", delays[2] < delays[3])
        assertTrue("attempt 3 < attempt 4", delays[3] < delays[4])

        // Eventually capped at MAX_BACKOFF_MS
        assertTrue("attempt 20 should be at or near max", delays[20] <= 1_200_000L + 2_000L)
    }

    @Test
    fun `jitter adds variability within bounds`() {
        // Same attempt with different jitter values should vary
        val delay1 = backoffMillis(5) { 0 }
        val delay2 = backoffMillis(5) { 1000 }
        val delay3 = backoffMillis(5) { 2000 }

        assertTrue("different jitter should produce different delays", delay1 != delay2 || delay2 != delay3)
    }

    @Test
    fun `jitter stays within valid range`() {
        for (i in 0..10) {
            val delay = backoffMillis(i) { (0..2000).random().toLong() }
            assertTrue("delay must be non-negative", delay >= 0L)
            assertTrue("delay must not exceed max + jitter", delay <= 1_200_000L + 2_000L)
        }
    }

    @Test
    fun `bounds check with minimum jitter`() {
        // With minimum jitter (0), the delay should be exactly capped
        val delay = backoffMillis(10) { 0 }
        assertTrue("capped delay should be exactly MAX_BACKOFF_MS (1200000)", delay == 1_200_000L)
    }
}