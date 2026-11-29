package com.patbaumgartner.android.roomwatchdog.data.settings

/** The mute state shown on Home and used by the Quick Settings tile. */
data class MuteStatus(
    val active: Boolean = false,
    val untilMillis: Long? = null,
) {

    val isIndefinite: Boolean get() = active && untilMillis == null
}
