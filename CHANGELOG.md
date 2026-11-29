# Changelog

All notable changes are documented here. The project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## Unreleased

### Added

- Mute notifications from Home for an hour, four hours, until 18:00 or until turned back on.
  The Quick Settings tile and the connection notification's action use the same persisted state,
  and events are still recorded and shown in the app while muted.

### Fixed

- Direct no-port HTTP audio follows the valid port announced by the current endpoint, with a
  bounded port-81 fallback for legacy devices; HTTPS and explicit HTTP ports (including the `:80`
  proxy override) keep their configured endpoint, and stale telemetry cannot leak ports across
  device configuration changes

## [0.2.0] - 2026-11-16

### Added

- The About screen now shows the build commit next to the version
- WebSocket and audio port configuration is simplified: one device address,
  with the ports announced by the device

### Changed

- The About screen is aligned with the other apps (design, typeface licence
  location, author note layout)
- CI, the release workflow, and local builds now run on JDK 27 (Gradle 9.8.2 / AGP 9.5.1; the bytecode target stays 17)

### Fixed

- The snapshot release and tag are recreated on rebuild, so the source
  archives match the uploaded binaries

## [0.1.0] - 2026-11-14

### Added

- Downloadable builds on the GitHub Releases page: every push to `main`
  publishes a signed **Snapshot** APK (prerelease), and every `vX.Y.Z` tag
  publishes a signed release with APK, AAB, and `SHA256SUMS`
  (`.github/workflows/release.yml`, ADR-0001)
- Release signing is configurable via `SR_*` environment variables or a local
  `keystore.properties`; `versionName`/`versionCode` can be set with
  `-PversionName` / `-PversionCode`
- Live telemetry over the device's `/ws` socket, with the REST poll kept as a fallback
- Self-tuning noise reduction that learns the room in the first seconds of a session
- Recording playback, sharing, renaming, and deletion
- Mute and compact live-session controls
- In-app presence and recent-noise indicators
- System-aware light and dark themes
- CI, CodeQL, dependency review, and Dependabot automation

### Changed

- Launcher headphones are larger and white on the blue circle
- The home header uses the room name from Settings, including the prefilled name before setup is saved
- Audio now streams from the device's dedicated audio port, announced by the socket
- Presence status now uses the blue brand colour
- Gotify setup now validates HTTPS and the client token before saving
- REST and live-stream clients now use separate timeout policies
- ESP32 HTTPS uses Android's system trust store and hostname verification

### Fixed

- Cleartext HTTP is no longer accepted for public hosts whose name merely starts
  like a private IPv6 range, such as `feature.example.com`, or for public IPv6
  literals, which previously passed the "a host with no dot is a LAN name" rule
- Device and Gotify responses are read with a size limit, so an oversized reply
  cannot exhaust memory
- A listening session now ends when the device stops sending instead of staying
  live and silent forever
- An implausible audio port announced by the device no longer fails the session
  with a network error; the configured address is used instead
- A mistyped Gotify address is reported as a bad address rather than as an
  unreachable server
- Corrected the Android application ID and Kotlin namespace to
  `com.patbaumgartner.roomwatchdog`
- Stopping listening now finalizes an active recording
- Notification actions can no longer be spoofed by another installed app
- Unknown Gotify messages no longer become presence alerts
- Recorder shutdown is bounded and cleans incomplete output
- Presence and sound event notifications are suppressed while the app is visible,
  including when a second activity instance is started from a notification
- Notifications no longer interrupt an active listening session, where the audio
  already tells the user what the alert would
- Withdrew acoustic echo cancellation: on the real signal path its reference was
  the playback of the capture itself, so it fed back and amplified a quiet room
  by tens of decibels instead of cancelling anything
- A listening session no longer stops after about a minute on a short network read
- The Gotify client token is sent as a header instead of a URL query parameter,
  keeping it out of reverse-proxy access logs
- Stored event text is bounded, so an overlong message cannot slow app startup
- A live session and the UI no longer overwrite each other's state, which could
  revert a mute or recording tap
- A websocket that never completes its handshake is retried instead of leaving
  alerts and telemetry silently dead
- Recordings orphaned by a killed process are removed instead of accumulating
- Android 17 now requests local-network access before connecting to the ESP32
- Gotify background streaming no longer fails before opening its WebSocket

### Removed

- The unused `gotify_app_id` preference and the message filter behind it. Nothing
  could set it, so every install already ran with it disabled; unrelated Gotify
  messages are still kept out by the event-type check. The stale key is ignored,
  so no action is needed on upgrade.
