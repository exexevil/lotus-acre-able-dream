# VELOUR / Whisper — Verification & Testing Report

**Date:** 2026-12-23  
**App ID:** `com.aistudio.velour.mpvqkt`  
**Build Variant Checks:** `debug` and R8-shrunk `release` (`minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`)

---

## Environment Notice (Honest Testing Status)

- **Automated JVM / Robolectric / Build / Lint / Manifest / Signature checks:** **Executed and verified directly in this environment.**
- **Physical Android device / Emulator / ADB / Logcat:** **NOT available** in this cloud build environment. No device-side playback, lock-screen rendering, Bluetooth button, or OEM battery-optimization tests were executed.

---

## 1. Automated Unit & Robolectric Test Suite

Command:
```bash
./gradlew --no-daemon :app:testDebugUnitTest
```

Result: **BUILD SUCCESSFUL — 33 / 33 tests passed, 0 failures, 0 errors, 0 skipped.**

| Test Suite | Tests | Failures | Errors | Duration |
| --- | ---: | ---: | ---: | ---: |
| `com.example.VelourComposeUiTest` | 1 | 0 | 0 | 12.716s |
| `com.example.VelourDataAndStorageTest` | 3 | 0 | 0 | 0.941s |
| `com.example.VelourPlaybackLogicTest` | 8 | 0 | 0 | 0.087s |
| `com.example.VelourServiceAndNotificationTest` | 7 | 0 | 0 | 0.703s |
| `com.example.VelourUpgradeTest` | 14 | 0 | 0 | 0.006s |
| **Total** | **33** | **0** | **0** | **14.453s** |

### Key Scenarios Verified in New Suite (`VelourServiceAndNotificationTest`)
1. `ensureChannel_createsLowImportanceSilentChannelAndIsIdempotent` — verifies `velour_playback` channel creation (`IMPORTANCE_LOW`, no badge, no vibration, `VISIBILITY_PUBLIC`) and verifies repeated calls preserve user-blocked `IMPORTANCE_NONE`.
2. `permissionDiagnostics_detectsRuntimeExemptionAndBlockedChannel` — verifies all 4 notification states: granted/active, `POST_NOTIFICATIONS` denied with active channel (MediaSession exemption), app notifications disabled, and channel blocked (`IMPORTANCE_NONE`).
3. `diagnostics_recordsEventsRedactsPathsAndExportsReport` — verifies ring-buffer recording, report contents, and `<path>` redaction (no filenames leaked).
4. `serviceLifecycle_createBareStartDestroyAndRecreateWithoutReleasingSharedPlayer` — verifies `VelourPlaybackService.onCreate()`, session ID registration, non-crashing bare-intent `onStartCommand()`, idle `onTaskRemoved()`, non-destructive `onDestroy()`, and clean recreation.
5. `notificationProvider_buildsMediaNotificationWithMetadataActionsAndMissingArtwork` — verifies `ic_notif_music` vector drawable loading, `DefaultMediaNotificationProvider.createNotification()` output (`channelId`, `EXTRA_TITLE`, `EXTRA_TEXT`, transport actions), and graceful missing-artwork handling.
6. `audioEngine_sessionPlayerCommandsAreConsistentAndEventDriven` — verifies `ForwardingPlayer` overrides (`playWhenReady`, `seekToNext`, `seekToPrevious`, `seekTo`, `seekToDefaultPosition`, `stop`), event-driven callback suppression on non-notification settings changes (`setSpeed`, `setRepeat`), and recovery after `release()`.
7. `audioEngine_missingAudioFileFailsGracefullyWithoutCrash` — verifies missing local file produces a non-crashing error state with `playing = false`.

### Issue Caught & Fixed During Testing
- During the initial test run after wiring `MainActivity.onStart()` -> `PlaybackController.ensureServiceConnected()`, `VelourComposeUiTest` hit a Robolectric `NullPointerException` inside `MediaControllerImplBase$SessionServiceConnection.onServiceConnected` because Robolectric returns `(null, null)` for unbound service intents unless registered.
- Updating `VelourComposeUiTest` to register the real `VelourPlaybackService.onBind(Intent(MediaSessionService.SERVICE_INTERFACE))` binder via a JUnit `RuleChain` outer rule fixed the test and now exercises the full `MainActivity` -> `PlaybackController` -> `MediaController` -> `VelourPlaybackService` -> `MediaSession` connection path end-to-end.

---

## 2. Release Lint Verification

Command:
```bash
./gradlew --no-daemon :app:lintRelease :app:assembleDebug :app:assembleRelease
```

- **Lint Errors:** `0`
- **Lint Warnings:** `56` (pre-existing/non-blocking; no new errors introduced)
- **HTML Report:** `app/build/reports/lint-results-release.html`
- **Compiler Note:** 1 deprecation warning (`Icons.Rounded.DriveFileMove` in `FileBrowserScreen.kt`, pre-existing and outside emergency scope).

---

## 3. Merged Release Manifest Check

Inspected: `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`

- `android.permission.FOREGROUND_SERVICE` — present (line 13)
- `android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK` — present (line 14)
- `android.permission.POST_NOTIFICATIONS` — present (line 17)
- `com.example.playback.VelourPlaybackService` — **single** playback service declaration (line 60), `android:foregroundServiceType="mediaPlayback"` (line 62), intent filter `androidx.media3.session.MediaSessionService` (line 64)
- `androidx.media3.session.MediaButtonReceiver` — present (line 70)

---

## 4. APK Build & Signature Verification

| Artifact | Size | Signature Check |
| --- | ---: | --- |
| `app/build/outputs/apk/debug/app-debug.apk` | `22 MB` | V2 verified (`CN=Android Debug`, SHA-256 `371a0f694ce3d76b2209960f3f13b4da8cff78d94db59baede10200720d1393f`) |
| `app/build/outputs/apk/release/app-release.apk` | `3.1 MB` (R8 shrunk) | V2 verified (`CN=Android Debug`, SHA-256 `371a0f694ce3d76b2209960f3f13b4da8cff78d94db59baede10200720d1393f`) |

Tool used: `/opt/android/sdk/build-tools/37.0.0/apksigner verify --print-certs`.  
Both debug and release APKs preserve the exact existing signing identity and `applicationId` (`com.aistudio.velour.mpvqkt`), supporting in-place updates.

---

## 5. Manual Checks Still Required on a Real Android Device

1. Start playback, press Home, lock screen, and verify the Media3 playback notification appears immediately with track title, artist, album art, and working play/pause/next/previous buttons.
2. Deny `POST_NOTIFICATIONS` on Android 13–16 and confirm playback continues and MediaSession controls remain available unless the app or `Playback controls` channel is disabled in Settings.
3. Block the `Playback controls` channel in Android Settings, open Whisper Settings -> Permissions, and confirm the UI reports the blocked channel and `"Channel settings"` opens the channel screen directly.
4. Swipe Whisper away from Recents while **paused** (service stops cleanly) vs while **playing** (playback and notification persist).
5. Test Bluetooth headset play/pause/skip buttons and wired headphone unplug pause.
6. Test long background playback (screen off 15+ minutes) on target OEM hardware (e.g., Realme/ColorOS, MIUI, Samsung) to verify battery-optimization behavior.
7. Run an explicit device Logcat check for `VelourPlaybackDiag`, `ForegroundServiceStartNotAllowedException`, and `ForegroundServiceDidNotStartInTimeException`.
