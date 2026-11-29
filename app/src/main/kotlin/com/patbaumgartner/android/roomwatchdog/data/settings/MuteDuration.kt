package com.patbaumgartner.android.roomwatchdog.data.settings

import java.time.Instant
import java.time.ZoneId

/** How long a notification mute lasts, chosen on Home or remembered for the shade controls. */
enum class MuteDuration {

    OneHour,
    FourHours,
    EndOfWorkday,
    Indefinite,
    ;

    fun deadlineMillis(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long = when (this) {
        OneHour -> nowMillis + HOUR_MILLIS
        FourHours -> nowMillis + 4 * HOUR_MILLIS
        EndOfWorkday -> {
            val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
            val end = now.toLocalDate().atTime(18, 0).atZone(zone)
            if (end.toInstant().isAfter(now.toInstant())) {
                end.toInstant().toEpochMilli()
            } else {
                end.plusDays(1).toInstant().toEpochMilli()
            }
        }

        Indefinite -> INDEFINITE_MILLIS
    }

    companion object {
        const val INDEFINITE_MILLIS = Long.MAX_VALUE
        private const val HOUR_MILLIS = 3_600_000L
    }
}
