package com.patbaumgartner.android.roomwatchdog

import java.util.concurrent.atomic.AtomicInteger

/**
 * Tracks whether the user is already being told what an alert would say, or has asked not to be
 * told at all.
 *
 * That is true while the UI is on screen, while a listening session is running: the phone is playing
 * the room live, usually with the screen off in a pocket, so a "sound detected" banner is noise on
 * top of the sound itself. It is also true while notifications are muted, which is a persisted user
 * choice mirrored here at every change so the service and notifier share one suppression rule.
 *
 * Activities are counted rather than flagged: opening the app from a notification action can start
 * a second instance before the first one stops, and a boolean would then be left reading
 * "background" while the app is plainly on screen.
 */
object AppVisibility {

    private val startedActivities = AtomicInteger(0)

    @Volatile
    private var listening = false

    @Volatile
    private var muted = false

    val isForeground: Boolean get() = startedActivities.get() > 0

    val isAttendingRoom: Boolean get() = isForeground || listening

    /** The single condition both alert call sites consult. */
    val isAlertSuppressed: Boolean get() = isAttendingRoom || muted

    fun onEnterForeground() {
        startedActivities.incrementAndGet()
    }

    fun onLeaveForeground() {
        startedActivities.updateAndGet { started -> if (started > 0) started - 1 else 0 }
    }

    fun onListeningStarted() {
        listening = true
    }

    fun onListeningStopped() {
        listening = false
    }

    fun onMuteChanged(active: Boolean) {
        muted = active
    }
}
