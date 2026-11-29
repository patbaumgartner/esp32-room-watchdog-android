package com.patbaumgartner.android.roomwatchdog.notifications

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.patbaumgartner.android.roomwatchdog.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlertNotifierTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun ongoingNotificationOffersMuteActionThatFlipsWithState() {
        val notifier = AlertNotifier(context)
        val unmuted = notifier.foregroundNotification("connected", null, false)
        val muted = notifier.foregroundNotification("connected", null, true)

        assertNotNull("the ongoing notification has an action", unmuted.actions)
        assertEquals(1, unmuted.actions.size)
        assertEquals(
            context.getString(R.string.action_mute_notifications),
            unmuted.actions[0].title.toString(),
        )
        assertEquals(
            context.getString(R.string.action_unmute_notifications),
            muted.actions[0].title.toString(),
        )
    }

    @Test
    fun forgedMuteActionIsRefused() {
        val notifier = AlertNotifier(context)

        assertFalse("no token means no action", notifier.muteFrom(Intent()))
        assertFalse(
            "an arbitrary token is not trusted",
            notifier.muteFrom(Intent().putExtra("mute_intent_token", "guess")),
        )
    }
}
