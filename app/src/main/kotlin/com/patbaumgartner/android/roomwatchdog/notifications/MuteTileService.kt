package com.patbaumgartner.android.roomwatchdog.notifications

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.patbaumgartner.android.roomwatchdog.R
import com.patbaumgartner.android.roomwatchdog.RoomWatchdogApp

/** A one-swipe mute switch for a day at the office; it shares the Home button's persisted state. */
class MuteTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val toggle = { (application as RoomWatchdogApp).container.mute.toggle() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isLocked) {
            unlockAndRun(toggle)
        } else {
            toggle()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val muted = (application as RoomWatchdogApp).container.mute.isMuted
        tile.state = if (muted) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(
            if (muted) R.string.action_unmute_notifications else R.string.action_mute_notifications,
        )
        tile.contentDescription = getString(
            if (muted) R.string.cd_unmute_notifications else R.string.cd_mute_notifications,
        )
        tile.icon = Icon.createWithResource(
            this,
            if (muted) R.drawable.ic_notifications_off else R.drawable.ic_notifications_none,
        )
        tile.updateTile()
    }
}
