package com.patbaumgartner.android.roomwatchdog.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.core.content.getSystemService
import com.patbaumgartner.android.roomwatchdog.AppVisibility
import com.patbaumgartner.android.roomwatchdog.data.device.DeviceClient
import com.patbaumgartner.android.roomwatchdog.recordings.M4aRecorder
import com.patbaumgartner.android.roomwatchdog.recordings.RecordingStore
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient

enum class StreamPhase { Idle, Connecting, Live }

enum class StreamError { Unreachable, Auth, Busy, Unknown }

data class StreamStatus(
    val phase: StreamPhase = StreamPhase.Idle,
    val recording: Boolean = false,
    val muted: Boolean = false,
    val noiseFiltered: Boolean = true,
    val noiseLearning: Boolean = false,
    val listeningSinceMillis: Long? = null,
    val recordingSinceMillis: Long? = null,
    val error: StreamError? = null,
)

/**
 * Owns the device's single `/audio.pcm` connection and fans the same samples out to
 * playback, level metering and optional recording.
 */
class PcmStreamSession(
    private val context: Context,
    private val http: OkHttpClient,
    private val deviceClient: DeviceClient,
    private val recordingStore: RecordingStore,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService<AudioManager>()

    private val _status = MutableStateFlow(StreamStatus())
    val status: StateFlow<StreamStatus> = _status.asStateFlow()

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    private var job: Job? = null
    private var call: Call? = null
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    private val recorder = M4aRecorder(recordingStore.directory)
    private val noiseFilter = NoiseFilter(DeviceClient.SAMPLE_RATE)
    private val byteAligner = PcmByteAligner()

    @Volatile
    private var recordingRequested = false

    @Volatile
    private var noiseFilterEnabled = true

    val isActive: Boolean get() = _status.value.phase != StreamPhase.Idle

    fun start(
        baseUrl: String,
        apiToken: String,
        alsoRecord: Boolean = false,
        audioPort: Int = DeviceClient.DEFAULT_AUDIO_PORT,
        helloHost: String? = null,
    ) {
        if (isActive) {
            if (alsoRecord) startRecording()
            return
        }
        recordingRequested = alsoRecord
        _status.value = StreamStatus(phase = StreamPhase.Connecting, noiseFiltered = noiseFilterEnabled)
        job = scope.launch { stream(baseUrl, apiToken, audioPort, helloHost) }
    }

    fun stop() {
        // Recording and playback share this session. Stopping it must always finalise the
        // recording before the stream is torn down.
        stopRecording()
        call?.cancel()
        job?.cancel()
    }

    fun startRecording() {
        if (_status.value.phase == StreamPhase.Live) recordingRequested = true
    }

    fun stopRecording() {
        recordingRequested = false
    }

    fun toggleMuted() {
        if (_status.value.phase != StreamPhase.Live) return
        val muted = !_status.value.muted
        activeTrack?.setVolume(if (muted) 0f else 1f)
        _status.update { it.copy(muted = muted) }
    }

    /** Playback, metering and any running recording all follow this switch. */
    fun toggleNoiseFilter() {
        noiseFilterEnabled = !noiseFilterEnabled
        if (noiseFilterEnabled) noiseFilter.reset()
        _status.update {
            it.copy(
                noiseFiltered = noiseFilterEnabled,
                noiseLearning = noiseFilterEnabled && it.phase == StreamPhase.Live,
            )
        }
    }

    private suspend fun stream(baseUrl: String, apiToken: String, audioPort: Int, helloHost: String?) {
        var track: AudioTrack? = null
        var error: StreamError? = null
        var recordingStartedAt = 0L

        try {
            val response = http.newCall(deviceClient.audioRequest(baseUrl, apiToken, audioPort, helloHost))
                .also { call = it }
                .execute()

            response.use { open ->
                when {
                    open.code == 401 || open.code == 403 -> throw StreamFailure(StreamError.Auth)
                    open.code == 409 -> throw StreamFailure(StreamError.Busy)
                    !open.isSuccessful -> throw StreamFailure(StreamError.Unknown)
                }
                val source = open.body.byteStream()

                track = buildTrack().apply { play() }
                activeTrack = track
                noiseFilter.reset()
                byteAligner.reset()
                requestFocus()
                AppVisibility.onListeningStarted()
                _status.update {
                    it.copy(
                        phase = StreamPhase.Live,
                        noiseLearning = noiseFilterEnabled,
                        listeningSinceMillis = System.currentTimeMillis(),
                    )
                }

                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    currentCoroutineContext().ensureActive()

                    // If we have a carry byte from previous read, prepend it by shifting buffer
                    // and reading into the remaining space
                    val read = if (byteAligner.hasCarry) {
                        // Shift all bytes left by one, discarding position 0
                        for (i in 0 until buffer.size - 1) {
                            buffer[i] = buffer[i + 1]
                        }
                        // Read into the end of the buffer (starting at position 1)
                        source.read(buffer, 1, buffer.size - 1)
                    } else {
                        source.read(buffer, 0, buffer.size)
                    }

                    if (read <= 0) break

                    // Calculate total length: 1 if we have carry, plus the read
                    // Note: hasCarry refers to the state BEFORE this read (from previous finalizeRead)
                    val totalLength = if (byteAligner.hasCarry) read + 1 else read
                    val alignedBytes = byteAligner.finalizeRead(buffer, totalLength, 0)

                    // Only process/emit whole 16-bit samples
                    if (alignedBytes > 0) {
                        if (noiseFilterEnabled) noiseFilter.process(buffer, alignedBytes)
                        track.write(buffer, 0, alignedBytes)
                        _level.value = levelOf(buffer, alignedBytes)
                    }

                    val learning = noiseFilterEnabled && noiseFilter.isLearning
                    if (learning != _status.value.noiseLearning) {
                        _status.update { it.copy(noiseLearning = learning) }
                    }

                    if (recordingRequested && !recorder.isRecording) {
                        recorder.start()
                        recordingStartedAt = System.currentTimeMillis()
                        _status.update {
                            it.copy(
                                recording = true,
                                recordingSinceMillis = recordingStartedAt,
                            )
                        }
                    }
                    if (recorder.isRecording) {
                        if (recordingRequested) {
                            recorder.feed(buffer, alignedBytes)
                        } else {
                            finishRecording(recordingStartedAt)
                            _status.update {
                                it.copy(
                                    recording = false,
                                    recordingSinceMillis = null,
                                )
                            }
                        }
                    }
                }
            }
        } catch (failure: StreamFailure) {
            error = failure.error
        } catch (_: kotlinx.coroutines.CancellationException) {
            // Deliberate stop; fall through to cleanup.
        } catch (_: Exception) {
            error = if (_status.value.phase == StreamPhase.Connecting) {
                StreamError.Unreachable
            } else {
                StreamError.Unknown
            }
        } finally {
            if (recorder.isRecording) {
                finishRecording(recordingStartedAt)
            }
            track?.runCatching { stop() }
            track?.runCatching { release() }
            activeTrack = null
            AppVisibility.onListeningStopped()
            abandonFocus()
            call = null
            recordingRequested = false
            _level.value = 0f
            _status.value = StreamStatus(
                noiseFiltered = noiseFilterEnabled,
                error = error,
            )
        }
    }

    private fun finishRecording(startedAt: Long) {
        val result = recorder.stop() ?: return
        recordingStore.add(
            file = result.file,
            durationMs = result.durationMs,
            sizeBytes = result.sizeBytes,
            startedAtMillis = if (startedAt > 0) startedAt else System.currentTimeMillis(),
        )
    }

    private fun buildTrack(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            DeviceClient.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        return AudioTrack.Builder()
            .setAudioAttributes(audioAttributes())
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(DeviceClient.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minBuffer, BUFFER_BYTES * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun audioAttributes() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private fun requestFocus() {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(audioAttributes())
            .build()
        focusRequest = request
        audioManager?.requestAudioFocus(request)
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun levelOf(buffer: ByteArray, length: Int): Float {
        var sum = 0.0
        var count = 0
        var index = 0
        while (index + 1 < length) {
            val sample = ((buffer[index + 1].toInt() shl 8) or (buffer[index].toInt() and 0xFF)).toShort()
            sum += sample.toDouble() * sample.toDouble()
            count++
            index += 2
        }
        if (count == 0) return 0f
        val rms = sqrt(sum / count) / Short.MAX_VALUE
        return min(1f, (rms * LEVEL_GAIN).toFloat())
    }

    private class StreamFailure(val error: StreamError) : Exception()

    private companion object {
        const val BUFFER_BYTES = 4096
        const val LEVEL_GAIN = 4.0
    }
}