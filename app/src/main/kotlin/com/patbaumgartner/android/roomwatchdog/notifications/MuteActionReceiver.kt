package com.patbaumgartner.android.roomwatchdog.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.patbaumgartner.android.roomwatchdog.RoomWatchdogApp

/** Handles the mute action on the ongoing notification without bringing the UI to the foreground. */
class MuteActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as RoomWatchdogApp
        if (!app.container.notifier.muteFrom(intent)) return
        app.container.mute.toggle()
    }
}
