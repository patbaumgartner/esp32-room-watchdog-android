package com.patbaumgartner.android.roomwatchdog.notifications

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import com.patbaumgartner.android.roomwatchdog.AppVisibility
import com.patbaumgartner.android.roomwatchdog.data.settings.MuteDuration
import com.patbaumgartner.android.roomwatchdog.data.settings.MuteStatus
import com.patbaumgartner.android.roomwatchdog.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the notification mute deadline. Nothing else writes the flag, so the persisted setting, the
 * suppression rule in `AppVisibility`, the Home screen and the shade controls cannot drift apart.
 */
class NotificationMuteController(
    context: Context,
    private val settings: SettingsRepository,
    private val notifier: AlertNotifier,
) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tile = ComponentName(appContext, MuteTileService::class.java)

    private val _status = MutableStateFlow(MuteStatus())
    val status: StateFlow<MuteStatus> = _status.asStateFlow()

    private var expiryJob: Job? = null

    val isMuted: Boolean get() = _status.value.active

    init {
        val stored = settings.muteUntilMillis
        if (stored != MuteDuration.INDEFINITE_MILLIS && stored in 1..System.currentTimeMillis()) {
            settings.setMuteUntil(0L)
        }
        _status.value = statusFor(settings.muteUntilMillis)
        AppVisibility.onMuteChanged(_status.value.active)
        scheduleExpiry()
        refreshTile()
    }

    @Synchronized
    fun mute(duration: MuteDuration) {
        settings.rememberMuteDuration(duration)
        setUntil(duration.deadlineMillis(System.currentTimeMillis()))
    }

    @Synchronized
    fun unmute() = setUntil(0L)

    /** The notification action and Quick Settings tile reuse the last duration chosen on Home. */
    @Synchronized
    fun toggle() {
        if (isMuted) unmute() else mute(settings.lastMuteDuration())
    }

    @Synchronized
    private fun setUntil(millis: Long) {
        settings.setMuteUntil(millis)
        val next = statusFor(millis)
        _status.value = next
        AppVisibility.onMuteChanged(next.active)
        if (next.active) notifier.cancelEventAlerts()
        scheduleExpiry()
        refreshTile()
    }

    private fun statusFor(untilMillis: Long): MuteStatus = when {
        untilMillis == MuteDuration.INDEFINITE_MILLIS -> MuteStatus(active = true)
        untilMillis > System.currentTimeMillis() -> MuteStatus(active = true, untilMillis = untilMillis)
        else -> MuteStatus()
    }

    private fun scheduleExpiry() {
        expiryJob?.cancel()
        val until = settings.muteUntilMillis
        if (until == MuteDuration.INDEFINITE_MILLIS || until <= 0L) return
        val remaining = until - System.currentTimeMillis()
        if (remaining <= 0L) {
            unmute()
            return
        }
        expiryJob = scope.launch {
            delay(remaining)
            unmute()
        }
    }

    private fun refreshTile() {
        runCatching { TileService.requestListeningState(appContext, tile) }
    }
}
