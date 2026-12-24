package com.patbaumgartner.android.roomwatchdog.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import com.patbaumgartner.android.roomwatchdog.AppVisibility
import com.patbaumgartner.android.roomwatchdog.R
import com.patbaumgartner.android.roomwatchdog.RoomWatchdogApp
import com.patbaumgartner.android.roomwatchdog.data.gotify.GotifyClient.Companion.MAX_MESSAGES
import com.patbaumgartner.android.roomwatchdog.data.gotify.toWatchdogEvent
import com.patbaumgartner.android.roomwatchdog.data.gotify.GotifyStream
import com.patbaumgartner.android.roomwatchdog.data.model.WatchdogEvent
import com.patbaumgartner.android.roomwatchdog.data.model.WatchdogEventType
import com.patbaumgartner.android.roomwatchdog.data.settings.WatchdogConfig
import com.patbaumgartner.android.roomwatchdog.notifications.AlertNotifier
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

enum class ConnectionState { Connecting, Connected, Reconnecting, Unauthorised }

/**
 * Keeps one Gotify websocket alive so alerts arrive without a cloud push service.
 * Android requires a foreground service for this, hence the quiet ongoing notification.
 */
class AlertConnectionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var app: RoomWatchdogApp

    private var stream: GotifyStream? = null
    private var reconnectJob: Job? = null
    private var handshakeJob: Job? = null
    private var attempt = 0
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        app = application as RoomWatchdogApp
        startForeground(getString(R.string.status_connecting), null)
        scope.launch {
            app.container.mute.status.collect { refreshForeground() }
        }
        registerNetworkCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        connect()
        return START_STICKY
    }

    override fun onDestroy() {
        stream?.close()
        unregisterNetworkCallback()
        scope.cancel()
        state.value = ConnectionState.Connecting
        super.onDestroy()
    }

    /**
     * Reachable from the system callback thread, the reconnect coroutine and `onStartCommand` at
     * once. Without serialising, two callers each replace [stream] and the loser's socket stays
     * open, delivering every alert twice.
     */
    @Synchronized
    private fun connect() {
        val config = app.container.settings.current
        if (!config.isConfigured) {
            stopSelf()
            return
        }
        reconnectJob?.cancel()
        stream?.close()

        state.value = if (attempt == 0) ConnectionState.Connecting else ConnectionState.Reconnecting

        stream = app.container.gotifyStream(
            baseUrl = config.gotifyUrl,
            clientToken = config.gotifyClientToken,
            onOpen = {
                attempt = 0
                state.value = ConnectionState.Connected
                refreshForeground()
                scope.launch { syncMissed(config) }
            },
            onMessage = { message -> scope.launch { handle(message.toWatchdogEvent(), config) } },
            onClosed = { unauthorised ->
                if (unauthorised) {
                    state.value = ConnectionState.Unauthorised
                    refreshForeground()
                } else {
                    scheduleReconnect()
                }
            },
        ).also { it.connect() }

        // The streaming client has no read or call timeout, so a server that accepts the socket
        // and never completes the handshake would leave alerts silently dead. Retry instead.
        handshakeJob?.cancel()
        handshakeJob = scope.launch {
            delay(HANDSHAKE_TIMEOUT_MS)
            if (state.value != ConnectionState.Connected && state.value != ConnectionState.Unauthorised) {
                scheduleReconnect()
            }
        }
    }

    private fun scheduleReconnect() {
        if (reconnectJob?.isActive == true) return
        state.value = ConnectionState.Reconnecting
        refreshForeground()
        val delayMillis = backoffMillis(attempt++)
        reconnectJob = scope.launch {
            delay(delayMillis)
            connect()
        }
    }

    private suspend fun syncMissed(config: WatchdogConfig) {
        val since = app.container.settings.current.lastMessageId
        if (since <= 0) return
        var currentSince = since
        var hasMore = true
        while (hasMore) {
            val messages = app.container.gotifyClient
                .messagesSince(config.gotifyUrl, config.gotifyClientToken, currentSince)
                .getOrNull()
                ?: break
            val filtered = messages.filter { it.id > currentSince }
            if (filtered.isEmpty()) break
            hasMore = messages.size == MAX_MESSAGES
            filtered.forEach { handle(it.toWatchdogEvent(), config) }
            // Advance cursor past the oldest fetched message for next page
            val oldestFetchedId = messages.first().id
            app.container.settings.rememberMessageId(oldestFetchedId - 1)
            currentSince = oldestFetchedId - 1
        }
    }

    private fun handle(event: WatchdogEvent, config: WatchdogConfig) {
        if (event.type == WatchdogEventType.Unknown) {
            app.container.settings.rememberMessageId(event.messageId)
            return
        }
        if (!app.container.events.record(event)) return
        app.container.settings.rememberMessageId(event.messageId)
        if (AppVisibility.isAlertSuppressed) {
            // The live screen, the audio already playing, or a deliberate mute says this better than
            // a banner would. The event is already recorded, so Home still shows it.
            app.container.notifier.cancelEventAlerts()
            return
        }
        app.container.notifier.notifyEvent(event, config.roomName.ifBlank { getString(R.string.app_name) })
    }

    /** Keeps the connection state and the mute action on the ongoing notification in step. */
    private fun refreshForeground() {
        val title = when (state.value) {
            ConnectionState.Connecting -> R.string.status_connecting
            ConnectionState.Connected -> R.string.status_connected
            ConnectionState.Reconnecting -> R.string.status_reconnecting
            ConnectionState.Unauthorised -> R.string.status_action_required
        }
        val detail = if (state.value == ConnectionState.Connected) {
            app.container.settings.current.roomName.ifBlank { null }
        } else {
            null
        }
        startForeground(getString(title), detail)
    }

    private fun startForeground(title: String, detail: String?) {
        val notification = app.container.notifier.foregroundNotification(
            title,
            detail,
            app.container.mute.isMuted,
        )
        ServiceCompat.startForeground(
            this,
            AlertNotifier.ID_FOREGROUND,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
    }

    private fun registerNetworkCallback() {
        val manager = getSystemService<ConnectivityManager>() ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (state.value != ConnectionState.Connected) {
                    attempt = 0
                    connect()
                }
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
            .onSuccess { networkCallback = callback }
    }

    private fun unregisterNetworkCallback() {
        val manager = getSystemService<ConnectivityManager>() ?: return
        networkCallback?.let { runCatching { manager.unregisterNetworkCallback(it) } }
        networkCallback = null
    }

    companion object {
        private const val HANDSHAKE_TIMEOUT_MS = 20_000L

        /** The connection state drives the ongoing notification; nothing outside the service sets it. */
        private val state = MutableStateFlow(ConnectionState.Connecting)

        fun start(context: Context) {
            val intent = Intent(context, AlertConnectionService::class.java)
            context.startForegroundService(intent)
        }
    }
}
