package com.patbaumgartner.android.roomwatchdog.data.device

import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * The device's live telemetry socket. The firmware keeps a single client and closes the previous
 * one, so this holds at most one connection; reconnection and backoff belong to the caller.
 */
class TelemetryStream(
    private val http: OkHttpClient,
    private val deviceClient: DeviceClient,
    private val baseUrl: String,
    private val apiToken: String,
    private val onOpen: () -> Unit,
    private val onFrame: (TelemetryFrame) -> Unit,
    private val onClosed: (unauthorised: Boolean) -> Unit,
) {

    private var socket: WebSocket? = null

    @Volatile
    private var active = false

    /** The last time a telemetry frame was received, in milliseconds since epoch. */
    @Volatile
    private var lastFrameAtMillis = 0L

    /** The heartbeat interval in milliseconds, default 2000. */
    @Volatile
    private var heartbeatMs = 2_000L

    fun connect() {
        if (active) return
        active = true
        val request = runCatching { deviceClient.telemetryRequest(baseUrl, apiToken) }.getOrElse {
            active = false
            onClosed(false)
            return
        }
        socket = http.newWebSocket(request, Listener())
    }

    fun close() {
        active = false
        socket?.close(NORMAL_CLOSURE, null)
        socket = null
    }

    /** Returns the last time a telemetry frame was received. */
    fun lastFrameAtMillis(): Long = lastFrameAtMillis

    /** Returns the heartbeat interval in milliseconds. */
    fun heartbeatMillis(): Long = heartbeatMs

    /** Returns true if the connection appears stale (no frames for 5x heartbeat interval). */
    fun isStale(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!active) return false
        val sinceLastFrame = nowMillis - lastFrameAtMillis
        return sinceLastFrame > heartbeatMs * 5
    }

    /** Asks the device to re-baseline the radar; the room has to be empty for it to mean anything. */
    fun requestCalibration(): Boolean = socket?.send("calibrate") == true

    private inner class Listener : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (active) onOpen()
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (!active) return
            lastFrameAtMillis = System.currentTimeMillis()
            parseTelemetryFrame(text)?.let { frame ->
                if (frame is TelemetryFrame.Hello) {
                    heartbeatMs = frame.heartbeatMs
                }
                onFrame(frame)
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (!active) return
            active = false
            onClosed(false)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!active) return
            active = false
            onClosed(response?.code == 401 || response?.code == 403)
        }
    }

    private companion object {
        const val NORMAL_CLOSURE = 1000
    }
}