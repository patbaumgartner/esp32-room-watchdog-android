package com.patbaumgartner.android.roomwatchdog.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.patbaumgartner.android.roomwatchdog.data.settings.MuteDuration
import com.patbaumgartner.android.roomwatchdog.data.settings.SettingsRepository
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationMuteControllerTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = SettingsRepository(context)
    private val notifier = AlertNotifier(context)

    @After
    fun unmute() {
        settings.setMuteUntil(0L)
    }

    @Test
    fun muteSurvivesNewController() {
        val controller = NotificationMuteController(context, settings, notifier)
        controller.unmute()
        controller.mute(MuteDuration.OneHour)

        val restored = NotificationMuteController(context, settings, notifier)
        assertTrue("the new controller sees the mute", restored.status.value.active)
        assertTrue(
            "the deadline is persisted in the future",
            settings.muteUntilMillis > System.currentTimeMillis(),
        )

        restored.unmute()
        val afterUnmute = NotificationMuteController(context, settings, notifier)
        assertFalse("unmute clears the persisted deadline", afterUnmute.status.value.active)
    }

    @Test
    fun indefiniteMuteHasNoCountdown() {
        val controller = NotificationMuteController(context, settings, notifier)

        controller.mute(MuteDuration.Indefinite)

        assertTrue("still muted", controller.status.value.active)
        assertTrue("no deadline shown", controller.status.value.isIndefinite)
    }
}
