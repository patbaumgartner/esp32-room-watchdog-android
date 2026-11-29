package com.patbaumgartner.android.roomwatchdog.data.settings

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class MuteDurationTest {

    @Test
    fun `hour presets end at a fixed offset from now`() {
        val now = Instant.parse("2026-11-29T10:30:00Z").toEpochMilli()

        assertEquals(now + 3_600_000L, MuteDuration.OneHour.deadlineMillis(now))
        assertEquals(now + 14_400_000L, MuteDuration.FourHours.deadlineMillis(now))
    }

    @Test
    fun `end of workday lands at 18 local time when there is still time today`() {
        val now = Instant.parse("2026-11-29T10:30:00Z").toEpochMilli()

        val deadline = MuteDuration.EndOfWorkday.deadlineMillis(now, ZoneOffset.UTC)

        assertEquals(Instant.parse("2026-11-29T18:00:00Z").toEpochMilli(), deadline)
    }

    @Test
    fun `end of workday rolls over after 18 local time`() {
        val now = Instant.parse("2026-11-29T19:15:00Z").toEpochMilli()

        val deadline = MuteDuration.EndOfWorkday.deadlineMillis(now, ZoneOffset.UTC)

        assertEquals(Instant.parse("2026-11-30T18:00:00Z").toEpochMilli(), deadline)
    }

    @Test
    fun `end of workday uses the device time zone rather than UTC`() {
        val now = Instant.parse("2026-11-29T10:30:00Z").toEpochMilli()

        val deadline = MuteDuration.EndOfWorkday.deadlineMillis(now, ZoneOffset.ofHours(2))

        assertEquals(Instant.parse("2026-11-29T16:00:00Z").toEpochMilli(), deadline)
    }

    @Test
    fun `indefinite mute has no deadline`() {
        assertEquals(
            Long.MAX_VALUE,
            MuteDuration.Indefinite.deadlineMillis(Instant.parse("2026-11-29T10:30:00Z").toEpochMilli()),
        )
    }
}
