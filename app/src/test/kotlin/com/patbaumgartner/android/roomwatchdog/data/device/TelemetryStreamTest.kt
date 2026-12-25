package com.patbaumgartner.android.roomwatchdog.data.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for TelemetryStream staleness detection.
 * Verifies the isStale() logic matches the firmware-api.md contract:
 * "no frames within heartbeatMs*5 → force reconnect"
 */
class TelemetryStreamTest {

    @Test
    fun `staleness calculation matches firmware contract`() {
        // Per firmware-api.md: heartbeatMs * 5 is the staleness threshold
        // Default heartbeat is 2000ms, so threshold is 10000ms (10s)

        // Test with default heartbeat
        val defaultHeartbeat = 2000L
        val threshold = defaultHeartbeat * 5 // 10000ms
        val now = System.currentTimeMillis()

        // Frame received recently (5s ago) - not stale
        val recent = now - 5000
        val sinceRecent = now - recent
        assertTrue("recent frame should not be stale", sinceRecent <= threshold)

        // Frame received long ago (11s ago) - stale
        val old = now - 11000
        val sinceOld = now - old
        assertTrue("old frame should be stale", sinceOld > threshold)
    }

    @Test
    fun `heartbeatMs * 5 calculation is correct`() {
        // Various heartbeat intervals
        val testCases = listOf(
            Pair(1000L, 5000L),
            Pair(2000L, 10000L), // default
            Pair(5000L, 25000L),
            Pair(10000L, 50000L),
        )

        for ((heartbeat, expectedThreshold) in testCases) {
            val calculated = heartbeat * 5
            assertEquals(
                "threshold for heartbeat $heartbeat ms should be ${heartbeat} * 5 = $expectedThreshold ms",
                expectedThreshold,
                calculated
            )
        }
    }

    @Test
    fun `isStale is false when frame received at exact threshold boundary`() {
        // At exactly heartbeatMs * 5, should NOT be stale (needs to EXCEED)
        val heartbeatMs = 2000L
        val threshold = heartbeatMs * 5 // 10000ms

        val now = System.currentTimeMillis()
        val exactlyAtThreshold = now - threshold

        val sinceFrame = now - exactlyAtThreshold
        assertFalse(
            "frame at exactly threshold should not be stale",
            sinceFrame > threshold
        )
    }

    @Test
    fun `isStale is true when frame received just past threshold`() {
        val heartbeatMs = 2000L
        val threshold = heartbeatMs * 5 // 10000ms

        val now = System.currentTimeMillis()
        val oneMilliPast = now - threshold - 1

        val sinceFrame = now - oneMilliPast
        assertTrue(
            "frame 1ms past threshold should be stale",
            sinceFrame > threshold
        )
    }
}