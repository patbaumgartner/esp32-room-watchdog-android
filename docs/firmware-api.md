# Firmware API Contract

This document describes the API contract between the ESP32-room-watchdog firmware and the Android companion app.

## Overview

The device exposes two main API groups:

- **Control/Sensor API** (`/status`, `/calibrate`, `/ws`) on port 80 (or the announced port via WebSocket hello)
- **Audio Streaming API** (`/audio.pcm`) on port 81

## HTTP Endpoints

### `GET /status`

Returns the current sensor snapshot.

**Response Schema:**

```json
{
  "presence": boolean,
  "targetState": number,
  "movingDistanceCm": number,
  "movingEnergy": number,
  "stationaryDistanceCm": number,
  "stationaryEnergy": number,
  "micPeakToPeak": number,
  "micMin": number,
  "micMax": number,
  "audioStreaming": boolean,
  "audioDroppedSamples": number,
  "telemetryClient": boolean,
  "pushBackingOff": boolean,
  "pushLost": number,
  "uptimeMs": number
}
```

**Fields:**

| Field | Type | Description |
|-------|------|-------------|
| `presence` | boolean | Motion detection result |
| `targetState` | number | Raw target state from sensor (bit 0 = moving) |
| `movingDistanceCm` | number | Distance of moving target in centimetres |
| `stationaryDistanceCm` | number | Distance of stationary target in centimetres |
| `stationaryEnergy` | number | Motion energy for stationary target |
| `micPeakToPeak` | number | Microphone peak-to-peak reading |
| `micMin` | number | Minimum microphone sample |
| `micMax` | number | Maximum microphone sample |
| `audioStreaming` | boolean | Whether an audio client is connected |
| `audioDroppedSamples` | number | Count of dropped audio samples |
| `telemetryClient` | boolean | Whether a telemetry client is connected |
| `uptimeMs` | number | Device uptime in milliseconds |

### `POST /calibrate`

Triggers a radar recalibration. The room must be empty for the reading to mean anything.

**Response:** HTTP 202 Accepted (calibration runs asynchronously)

## WebSocket Endpoint

### `GET /ws`

Establishes a live telemetry connection.

**Hello Frame (sent immediately after connection):**

```json
{
  "type": "hello",
  "host": "string",
  "audioSampleRate": 48000,
  "audioPort": 81,
  "heartbeatMs": 2000,
  "minGate": number,
  "maxGate": number,
  "uptimeMs": number
}
```

**Fields:**

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `type` | string | - | Always "hello" |
| `host` | string | "" | Device hostname |
| `audioSampleRate` | number | 48000 | Audio sampling rate in Hz |
| `audioPort` | number | 81 | Port for audio streaming |
| `heartbeatMs` | number | 2000 | Milliseconds between heartbeats |
| `minGate` | number | 0 | Minimum radar gate |
| `maxGate` | number | 0 | Maximum radar gate |
| `uptimeMs` | number | 0 | Device uptime in milliseconds |

**Telemetry Frame (sent on change, and at least once per heartbeat):**

```json
{
  "type": "telemetry",
  "presence": boolean,
  "targetState": number,
  "movingDistanceCm": number,
  "movingEnergy": number,
  "stationaryDistanceCm": number,
  "stationaryEnergy": number,
  "micPeakToPeak": number,
  "micMin": number,
  "micMax": number,
  "audioStreaming": boolean,
  "audioDroppedSamples": number,
  "telemetryClient": boolean,
  "pushBackingOff": boolean,
  "pushLost": number,
  "uptimeMs": number
}
```

**Event Frame:**

```json
{
  "type": "event",
  "event": "string",
  "message": "string",
  "uptimeMs": number
}
```

**Event Types:**

| Event String | Description |
|--------------|-------------|
| `boot` | Device startup |
| `presence` | Motion detected |
| `cleared` | Motion cleared |
| `moved` | Movement occurred |
| `sound` | Sound event |
| `calibration` | Calibration started |

## Audio Streaming

### `GET /audio.pcm`

Streams raw PCM audio in 16-bit little-endian format.

- **Sample Rate:** 48 kHz
- **Channels:** Mono
- **Encoding:** Linear PCM, 16-bit
- **Format:** Little-endian

The audio server runs on a separate port (default 81, announced in the WebSocket hello frame). Port 80 returns 404 for this endpoint on current firmware.

## Port Selection Rules

### Audio Port Resolution

1. If the device announces an `audioPort` in the hello frame, use that port
2. For IP literal devices or devices with matching hello host, apply the announced/default port
3. For hostnames with mismatching hello host (proxy scenario), keep port 80
4. Explicit `:80` in the device URL overrides the default and keeps the proxy
5. Legacy fallback: port 81 for devices without hello or with absent audioPort

### HTTPS Requirements

- Gotify URLs **must use HTTPS** - the client validates this before any network request
- Device URLs **may use HTTP** only for:
  - Loopback addresses (127.0.0.1, ::1)
  - Link-local addresses (169.254.x.x, fe80::/10)
  - Private addresses (10.x.x.x, 172.16-31.x.x, 192.168.x.x, fc00::/7)
  - Local zone hostnames (single-label, .local, .lan, .home.arpa)

## Authentication

All API calls require an `Authorization: Bearer <token>` header.

- Device token (API key) authorizes `/status`, `/calibrate`, and `/audio.pcm`
- Gotify client token (starts with `gtfyc...`) authorizes `/current/user` and `/stream`

## Error Responses

Devices return standard HTTP status codes:

- **401 Unauthorized** - Invalid or missing token
- **403 Forbidden** - Token rejected
- **409 Conflict** - Another client holds the single audio slot
- **500 Internal Server Error** - Server-side error

## Client Behavior

### Connection Management

- The app maintains one audio client and one telemetry client
- Opening a new audio connection closes any existing one
- The telemetry socket is dropped when the app leaves the foreground

### Heartbeat

- The device sends telemetry frames at least once per heartbeat (default 2000 ms)
- If no frames are received within `heartbeatMs * 5`, the app should force a reconnect

### Offline Handling

- The app polls `/status` as a fallback when the WebSocket is down
- Polling is paused during active listening sessions to avoid interfering with audio

## Event-kind Enum

Used in WebSocket event frames:

```kotlin
enum class EventKind {
    Boot,
    Presence,
    Cleared,
    Moved,
    Sound,
    Calibration,
    Unknown,
}
```

---

*This contract is pinned by `TelemetryFrameTest` in the Android app. Any firmware changes to field names, types, or event strings will break the corresponding tests.*