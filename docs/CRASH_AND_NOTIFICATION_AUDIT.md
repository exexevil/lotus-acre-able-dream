# VELOUR / Whisper — Crash & Media Notification Audit

**App ID:** `com.aistudio.velour.mpvqkt`  
**Namespace:** `com.example`  
**SDK Matrix:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`  
**Key Libraries:** AndroidX Media3 `1.11.2`, DataStore `1.3.0`, Kotlin `2.4.21`, AGP `9.1.1`, Gradle `9.3.1`  
**Environment Disclosure:** No physical Android device, emulator, ADB bridge, or uploaded device Logcat was available in this cloud build environment. All root causes below were proven directly from source code inspection and `javap -c` bytecode analysis of `media3-session-1.11.2-runtime.jar`, then verified via Robolectric SDK 36 tests, `lintRelease`, merged manifest inspection, and debug/release APK builds.

---

## Executive Summary

Both reported failures—unexpected app/service crashes during playback and missing/inconsistent media playback notifications—stemmed primarily from a single architectural mismatch with Media3 `1.11.2`'s `MediaSessionService`:

1. **Primary Root Cause:** `VelourPlaybackService.sync()` repeatedly invoked `ContextCompat.startForegroundService()` with a **bare `Intent`** (no media action, no custom action, and no internal Media3 `SELF_INTENT_UID_KEY`), while **no `MediaController` ever bound to the service**. In Media3 `1.11.2`, `MediaSessionService.onStartCommand()` explicitly calls `stopSelfSafely()` on unrecognized intents, killing the notification immediately and violating Android's foreground-service startup contract (`ForegroundServiceDidNotStartInTimeException` / `ForegroundServiceStartNotAllowedException`).
2. **Secondary Root Causes:** Incorrect `onTaskRemoved()` override, missing `ForwardingPlayer` overrides (`setPlayWhenReady`, `seekToDefaultPosition`, `seekTo(index, ms)`, `prepare`), stale player wrapper risk after `release()`, missing explicit notification channel initialization and channel-block diagnostics, and silent error handling with no lifecycle diagnostics buffer.

---

## Proven Root Causes & Exact Fixes

### 1. Bare `startForegroundService()` Intent & Missing `MediaController` Binding (CRITICAL)
- **Previous Code:**
  - `app/src/main/java/com/example/playback/VelourPlaybackService.kt` (`companion.sync`): called `ContextCompat.startForegroundService(app, Intent(app, VelourPlaybackService::class.java))` whenever `isPlaying == true`, and `app.stopService(serviceIntent)` when `!hasTrack`.
  - `app/src/main/java/com/example/playback/PlaybackController.kt`: invoked `VelourPlaybackService.sync()` on every `AudioEngine.emit()` call (including buffering blips, speed/repeat/shuffle edits, and queue mutations).
  - `app/src/main/java/com/example/MainActivity.kt`: never bound a `MediaController` to `VelourPlaybackService` via `SessionToken`.
- **Bytecode Evidence (`media3-session:1.11.2`):**
  - `MediaSessionService.onStartCommand()` checks `actionFactory.isMediaAction(intent)`, `actionFactory.getCustomAction(intent)`, and Media3's internal `MediaNotificationManager.SELF_INTENT_UID_KEY`. A bare intent fails all checks and triggers `stopSelfSafely()`, which attempts to create a shutdown foreground notification (throwing `ForegroundServiceStartNotAllowedException` or `IllegalStateException` if started while backgrounded) and calls `stopForeground(true)` + `stopSelf()`.
  - `MediaNotificationManager.startForeground()` itself calls `ContextCompat.startForegroundService(service, startSelfIntent)` **with** `SELF_INTENT_UID_KEY` and promotes with `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`.
- **Fix Applied:**
  - Removed `VelourPlaybackService.sync()` completely so the app never sends bare `startForegroundService()` intents.
  - Added `PlaybackController.ensureServiceConnected()`, which binds a `Media3` `MediaController` to `VelourPlaybackService` via `SessionToken(appContext, ComponentName(appContext, VelourPlaybackService::class.java))` on the main thread, handles `onDisconnected()`, and guards connection failures with `PlaybackDiagnostics`.
  - Called `ensureServiceConnected()` in `MainActivity.onStart()` (safe foreground binding window) and on event-driven playback transitions when `hasTrack || isPlaying`.
  - Registered `MediaSessionService.Listener.onForegroundServiceStartNotAllowedException()` in `VelourPlaybackService.onCreate()` (0-arg signature verified in `media3-session:1.11.2`) to capture and record system denials cleanly instead of crashing.
  - Set explicit session ID (`SESSION_ID = "velour_main_session"`) and called `addSession(session)` idempotently.

### 2. Service Lifecycle & `onTaskRemoved()` Mismatch
- **Previous Code (`VelourPlaybackService.kt`):**
  - `onTaskRemoved()` checked only `!player.playWhenReady || player.mediaItemCount == 0` and called bare `stopSelf()`, leaving the service alive if playback was stalled/errored/non-ongoing and skipping `pauseAllPlayersAndStopSelf()`.
  - `onDestroy()` released `mediaSession` without clearing listener or explicitly calling `removeSession(session)`.
- **Fix Applied:**
  - `onTaskRemoved()` now checks `!isPlaybackOngoing || player == null || !player.playWhenReady || player.mediaItemCount == 0`, calling `pauseAllPlayersAndStopSelf()` when idle/paused and delegating to `super.onTaskRemoved(rootIntent)` when playback is ongoing.
  - `onDestroy()` calls `clearListener()`, removes the session (`removeSession(session)`), releases `mediaSession`, and intentionally leaves `PlaybackController`'s shared `ExoPlayer` alive so UI playback and service recreation remain crash-free.
  - `onStartCommand()` logs only the intent action name (no extras/URIs) and wraps `super.onStartCommand()` defensively so unexpected platform exceptions cannot crash the process.

### 3. `AudioEngine.sessionPlayer` (`ForwardingPlayer`) Gaps & Notification Spam
- **Previous Code (`AudioEngine.kt`):**
  - `sessionPlayer` was `by lazy { object : ForwardingPlayer(ensurePlayer()) ... }`, permanently holding a stale released `ExoPlayer` if `release()` ever ran.
  - Did not override `setPlayWhenReady(Boolean)`, `prepare()`, `seekToDefaultPosition()`, or `seekTo(mediaItemIndex, positionMs)`, allowing external `MediaController`/SystemUI/Bluetooth calls to bypass `AudioEngine` state, progress ticker, and DB persistence.
  - `emit()` fired `onStateChangedForNotification` on every buffering event, speed change, repeat toggle, shuffle toggle, and queue mutation.
  - `onPlayerError()` swallowed `PlaybackException` details with zero logging.
  - `buildMediaItem()` omitted `displayTitle`, `subtitle`, `isPlayable`, and `mediaType`, and did not guard `File(artPath)` readability/length checks.
- **Fix Applied:**
  - Converted `sessionPlayer` to a managed property invalidated in `release()` so it never retains a released `ExoPlayer` wrapper.
  - Overrode `setPlayWhenReady()`, `prepare()`, `play()` (via dedicated `playOrResume()`), `pause()`, `stop()`, `seekTo(positionMs)`, `seekToDefaultPosition()`, and `seekTo(mediaItemIndex, positionMs)`.
  - Added `COMMAND_PLAY_PAUSE`, `COMMAND_PREPARE`, `COMMAND_SEEK_TO_DEFAULT_POSITION`, `COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM`, `COMMAND_GET_CURRENT_MEDIA_ITEM`, and `COMMAND_GET_METADATA` to `getAvailableCommands()` / `isCommandAvailable()`.
  - Made `onStateChangedForNotification` strictly event-driven (`hasTrack` or `playing` transitions only).
  - Enriched `MediaMetadata` with `displayTitle`, `subtitle`, `isPlayable = true`, and `MEDIA_TYPE_MUSIC`, and guarded artwork file access (`exists() && canRead() && length() > 0L` inside `runCatching`).
  - Logged `PlaybackException.errorCodeName` and consecutive error count via `PlaybackDiagnostics`.

### 4. Notification Channel Initialization & Permission Diagnostics
- **Previous Code (`PermissionManager.kt` & `SettingsScreens.kt`):**
  - Relied solely on `DefaultMediaNotificationProvider` to lazily create the channel on first notification build.
  - Checked `areNotificationsEnabled()` + `POST_NOTIFICATIONS`, **not** whether the `velour_playback` channel itself was set to `IMPORTANCE_NONE`.
  - Did not distinguish Android 13+ MediaSession exemption (`POST_NOTIFICATIONS` denial does not block active `MediaSession` controls if app notifications and the playback channel remain enabled).
- **Fix Applied:**
  - Added idempotent `VelourPlaybackService.ensureChannel(context)` creating `"velour_playback"` with `IMPORTANCE_LOW`, badge off, vibration off, lights off, no sound, and `VISIBILITY_PUBLIC` on API 26+. Invoked in `MainActivity.onCreate()`, `PlaybackController.init`, `PlaybackController.ensureServiceConnected()`, and `VelourPlaybackService.onCreate()`.
  - Extended `PermissionSnapshot` with `appNotificationsEnabled`, `playbackChannelExists`, `playbackChannelBlocked`, `playbackChannelImportance`, and `mediaControlsLikelyVisible`.
  - Added `PermissionManager.openPlaybackChannelSettings(context)` using `Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS`.
  - Updated `SettingsPage.PERMISSIONS` to surface exact channel/app notification status and provide a direct `"Channel settings"` button when blocked.

### 5. Privacy-Safe Diagnostics Ring Buffer
- Added `app/src/main/java/com/example/playback/PlaybackDiagnostics.kt`:
  - Bounded 120-event ring buffer tracking `SERVICE`, `SESSION`, `PLAYER`, `NOTIF`, and `ERROR` events.
  - Never logs track titles, artist names, file paths, or URIs; debug error messages redact path-like segments (`<path>`).
  - `inspectNotificationState(context)` reports live API level, app notification state, `POST_NOTIFICATIONS` grant, and channel existence/importance/blocked state.
  - `exportReport(context)` generates a shareable diagnostic summary without PII.
  - Wired error logging into `PlaybackController` (DB progress/playCount/session/EQ persistence and `MediaController` connection callbacks).

---

## Android Compatibility Summary (API 24–36)

| Platform Range | Relevant Behavior | Handling in Whisper |
| --- | --- | --- |
| Android 7.0–7.1 (API 24–25) | No notification channels; install-time notifications | `ensureChannel()` returns `true` safely; `DefaultMediaNotificationProvider` posts legacy notification |
| Android 8.0–11 (API 26–30) | Notification channels required; FGS must call `startForeground()` promptly | Channel pre-created with `IMPORTANCE_LOW`; Media3 `MediaNotificationManager` handles FGS promotion |
| Android 12–12L (API 31–32) | Background FGS start restrictions (`ForegroundServiceStartNotAllowedException`) | Bare `startForegroundService()` removed; `MediaController` binds from foreground; `Listener` catches denials |
| Android 13–16 (API 33–36) | `POST_NOTIFICATIONS` runtime permission; `FOREGROUND_SERVICE_MEDIA_PLAYBACK` required; active MediaSession exempt from runtime denial | Manifest declares `FOREGROUND_SERVICE_MEDIA_PLAYBACK` + `mediaPlayback`; `PermissionManager` checks channel importance and surfaces MediaSession status honestly |

---

## Remaining Limitations (Unverified Without Physical Device)
- **No device Logcat or hardware testing** was possible in this environment; real-world confirmation on Android 12–16 hardware is still required for:
  - OEM aggressive battery killers (e.g., Realme/ColorOS, MIUI, Samsung Sleeping Apps) killing background playback.
  - Lock-screen / QS shade Media3 artwork rendering with `file://` vs `content://` URIs across Android skins.
  - Bluetooth headset AVRCP transport buttons and wired headset unplug (`ACTION_AUDIO_BECOMING_NOISY`) timing.
  - Exact OEM notification shade styling and swipe-to-dismiss behavior when paused.
