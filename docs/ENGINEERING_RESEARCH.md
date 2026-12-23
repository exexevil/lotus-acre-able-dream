# VELOUR / Whisper — Engineering Research & Architectural Decisions

- **Date:** 2026-12-22
- **Application ID:** `com.aistudio.velour.mpvqkt` (`namespace = "com.example"`)
- **SDK Targets:** `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`, JDK 21, AGP `9.1.1`, Gradle `9.3.1`, Kotlin `2.4.21`

---

## 1. Audited Codebase Findings (Pre-Upgrade Baseline)

1. **Root-level 120ms Recomposition Cascade (`VelourApp.kt`)**:
   - `VelourApp` collected `progressSec` at the root composable and passed it as a raw `Double` down into `MainBody -> LibraryScreenContent` and `BottomBars`. Every 120ms playback progress tick invalidated broad parent scopes while browsing the library.
2. **Main-Thread Queue & Session Serialization (`AudioEngine.kt`, `VelourDatabase.kt`)**:
   - `AudioEngine.emit()` triggered `onSessionSave()` synchronously on `Dispatchers.Main.immediate` every 5 seconds and on every queue change, serializing the entire `queueIds` list into JSON inside `SharedPreferences` (`velour_prefs`). At 2,000–5,000 tracks, JSON serialization + `SharedPreferences` mutations degrade frame times and risk ANRs.
   - `VelourPlaybackService` + `PlaybackController` also decoded notification artwork (`BitmapFactory.decodeFile`) synchronously on the main thread during `emit()`.
3. **Queue Index Corruption on Missing Track Pruning (`VelourViewModel.kt`)**:
   - `boot()` filtered `session.queueIds.filter { it in knownIds }` and then reused the unadjusted raw `session.index`, shifting the restored song to the wrong item whenever tracks earlier in the queue were removed or deleted.
4. **Unbounded Full-Resolution Artwork Decoding (`VelourComponents.kt`, `Covers.kt`)**:
   - `ArtworkCache` was count-bounded (40 entries max) rather than byte-bounded, had no `inSampleSize` target sizing for 48dp thumbnails vs full-screen artwork, had no `ComponentCallbacks2.onTrimMemory` eviction, and `Covers.downscaleBytesToFile` decoded full-resolution bitmaps before scaling.
   - `MusicSyncEngine.extractCoverIfNeeded` generated/wrote `artPath` even when embedded/album extraction did not yield an actual artwork file.
5. **O(N) Main-Thread Lookups, Unkeyed Lazy Grid Rows, & Repeated Derived Computations (`LibraryViews.kt`, `VelourViewModel.kt`)**:
   - `PlaylistDetailView`, `HomeView`, `AlbumsView`, and `LyricsScreen` scanned `state.tracks.firstOrNull { it.id == ... }` linearly instead of `O(1)` indexed lookup (`trackById`).
   - `TrackBrowser` and `AlbumsView` multi-column row chunks omitted stable `key` and `contentType` metadata.
   - Switching main tabs recreated `LazyListState` and re-ran sorting/grouping work synchronously in composition.
6. **Startup I/O Bottlenecks (`VelourViewModel.kt`)**:
   - `boot()` serialized 7 separate `withContext(Dispatchers.IO)` calls plus `FileThumbCache.diskCacheSizeBytes(appContext)` filesystem traversal before flipping `ready = true`.
7. **Legacy `MediaPlayer` Playback Constraints (`AudioEngine.kt`, `VelourPlaybackService.kt`)**:
   - Lacked gapless transitions, automated `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK` / focus-gain resume recovery, `ACTION_AUDIO_BECOMING_NOISY` headset-unplug auto-pause, and native `MediaSessionService` notification lifecycle.

---

## 2. Technical Decisions & Live Documentation Research

### A. Playback Engine: Jetpack Media3 (`1.11.2`) vs Legacy `MediaPlayer`
- **Researched Sources (2026-12-22):**
  - AndroidX Media3 Releases & Maven metadata (`https://developer.android.com/jetpack/androidx/releases/media3`, verified `1.11.2` stable).
  - Media3 ExoPlayer Audio Focus, Becoming Noisy & WakeLock (`https://developer.android.com/media/media3` — `setAudioAttributes(..., handleAudioFocus = true)`, `setHandleAudioBecomingNoisy(true)`, `setWakeMode(C.WAKE_MODE_LOCAL)`).
  - Media3 `AudioSessionId` / `AnalyticsListener.onAudioSessionIdChanged` & `ForwardingPlayer` with `MediaSessionService`.
- **Decision:** Migrate `AudioEngine` + `VelourPlaybackService` cleanly to **Jetpack Media3 (`media3-exoplayer`, `media3-session`, `media3-common` 1.11.2)**.
  - **Windowed ExoPlayer Feed + Authoritative Logical Queue:** Rather than pushing 5,000 `MediaItem` Bundles across `MediaSession` Binder IPC, `AudioEngine` maintains the full indexed logical queue in memory/SQLite and feeds ExoPlayer a lightweight sliding window (`[current, next]`), syncing queue boundary changes incrementally and exposing lock-screen/Bluetooth Next/Previous/Play/Pause/Seek through a `ForwardingPlayer` + `MediaSessionService`.
  - **Gapless & Optional Smooth Fade Transition:** Single ExoPlayer natively strips encoder padding for zero-gap playback (`crossfadeMs = 0`, default). An optional smooth boundary fade (`crossfadeMs > 0`) ramps `player.volume` cleanly without allocating a second hardware decoder instance—preserving RAM and battery on low-end devices (e.g., realme C31).
  - **Audio Effects:** `AudioEffectsEngine` binds dynamically to ExoPlayer's active `audioSessionId` via `AnalyticsListener.onAudioSessionIdChanged` (ignoring `0` / `C.AUDIO_SESSION_ID_UNSET`) and persists across track changes.
  - **Alternative Rejected:** Keeping raw `android.media.MediaPlayer` with manual dual-player crossfade + hand-rolled `Notification.MediaStyle` and `AudioFocusRequest` plumbing (higher glitch/crash risk across OEM HALs, lacks native gapless padding stripping).

### B. Persistence, Migrations, & Settings Storage
- **Researched Sources (2026-12-22):**
  - Jetpack DataStore (`https://developer.android.com/jetpack/androidx/releases/datastore`, verified `1.3.0` stable).
  - AGP `9.1.1` + Kotlin `2.4.21` built-in Kotlin & KSP2 migration constraints (`https://developer.android.com/studio/releases/gradle-plugin`).
- **Decision:**
  1. **Keep & Upgrade `velour.db` (`SQLiteOpenHelper` v2 -> v3)** with WAL mode (`enableWriteAheadLogging()`), relational `queue_entries` and `playback_session` tables, indexes (`tracks(media_id)`, `tracks(source_path)`, `tracks(album, artist)`, `tracks(last_played)`, `queue_entries(position)`), batch `SQLiteStatement` transactions, and explicit lossless migration importing legacy v1/v2 `velour_session` JSON queues.
  2. **Add Jetpack `datastore-preferences:1.3.0`** backed by `SharedPreferencesMigration(context, "velour_prefs")` for settings, EQ config, sync metadata, search history, and last opened tab—removing synchronous `SharedPreferences` blocking while preserving 100% of existing user data.
  - **Alternative Rejected:** Migrating existing SQLite tables to Room + KSP2 under bleeding-edge Kotlin `2.4.21` plugin tooling where KSP compiler plugin alignment risks build fragility without adding measurable benefit over prepared indexed SQLite WAL + transactional DAOs.

### C. Compose Performance & State Isolation
- **Researched Sources (2026-12-22):**
  - Jetpack Compose Performance, Strong Skipping Mode & State Reads (`https://developer.android.com/develop/ui/compose/performance`, `https://developer.android.com/develop/ui/compose/performance/stability`).
  - `LazyListState` & `ProfileInstaller` (`1.4.1` verified on Google Maven).
- **Decision:**
  - Isolate `progressSec: StateFlow<Double>` out of `VelourApp` root composition so only `MiniPlayer`, `PlayerOverlay`, and `LyricsScreen` time/line consumers observe the 120ms ticker.
  - Move `LibraryDerivedState` computation (filtering, sorting, album/artist/folder grouping, Home mixes, `trackById` map) to `Dispatchers.Default` inside `VelourViewModel`, preserving per-tab `LazyListState` instances via a keyed state map and adding stable `key` + `contentType` to all list/grid `LazyColumn` items.
  - Bundle `androidx.profileinstaller:profileinstaller:1.4.1` for faster cold-start JIT/AOT compilation on Android 7.0–15+.

### D. Byte-Bounded & Downsampled Artwork Pipeline
- **Researched Sources (2026-12-22):**
  - `BitmapFactory.Options` (`inJustDecodeBounds`, `inSampleSize`) & Scoped Storage `ContentResolver.loadThumbnail(uri, Size, null)` on API 29+ (`https://developer.android.com/reference/android/content/ContentResolver#loadThumbnail(android.net.Uri,%20android.util.Size,%20android.os.CancellationSignal)`).
- **Decision:**
  - Replace count-only `ArtworkCache` with a **byte-bounded `LruCache<ArtCacheKey, Bitmap>`** (`maxMemory / 8`, capped safely for low-RAM devices), keyed by `(path, targetBucketPx, revision)`.
  - Deduplicate concurrent loads, limit decode concurrency (`Dispatchers.IO.limitedParallelism(2)`), downsample with `inSampleSize` matching requested Compose box size (thumbnail bucket ~192px vs hero ~768px), support `content://` URIs via `loadThumbnail` (API 29+) / `openFileDescriptor`, register `ComponentCallbacks2.onTrimMemory` eviction, and avoid fabricating dummy placeholder bitmaps into track `artPath`.

### E. MediaStore Sync, Scoped Storage & Play Policy Compliance
- **Researched Sources (2026-12-22):**
  - Scoped Storage `READ_MEDIA_AUDIO` (API 33+), `READ_EXTERNAL_STORAGE` (API <= 32), `ContentResolver.loadThumbnail`, and Google Play Storage Policy (`MANAGE_EXTERNAL_STORAGE` justification for dedicated `FileBrowserScreen`).
- **Decision:**
  - Query `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` preserving valid `content://` URIs even when legacy `DATA` paths are inaccessible under Scoped Storage, ensuring library playback & `MediaMetadataRetriever` work reliably without requiring `MANAGE_EXTERNAL_STORAGE`.
  - Keep `MANAGE_EXTERNAL_STORAGE` strictly scoped to the full-device `FileBrowserScreen` with non-blocking onboarding/dismissal and no nagging prompts for standard library users.
  - Add M3U / M3U8 playlist import and export using Android's zero-permission SAF (`OpenDocument` / `CreateDocument`) + `FileProvider` sharing.

---

## 3. Verification Matrix (Updated After Implementation)

### A. Build, Lint, & Packaging Checks
| Check | Command | Observed Result |
| :--- | :--- | :--- |
| Kotlin & Compose Compile | `compile_applet` | Passed |
| Unit & Robolectric Suite | `./gradlew --no-daemon :app:testDebugUnitTest --info` | **26 tests: 26 passed, 0 failed, 0 skipped** (`VelourUpgradeTest`: 14, `VelourPlaybackLogicTest`: 8, `VelourDataAndStorageTest`: 3, `VelourComposeUiTest`: 1) |
| Android Lint (Release) | `./gradlew --no-daemon :app:lintRelease` | Passed (**0 errors**, 56 non-fatal warnings) |
| Signed Debug APK | `./gradlew --no-daemon :app:assembleDebug` | Passed — `app/build/outputs/apk/debug/app-debug.apk` (**21 MB**, APK Signature Scheme v2 verified via `apksigner`) |
| Signed Release APK (R8 + Shrunk + ART Profile) | `./gradlew --no-daemon :app:assembleRelease` | Passed — `app/build/outputs/apk/release/app-release.apk` (**3.0 MB**, APK Signature Scheme v2 verified via `apksigner`) |

### B. Measured JVM / Robolectric Scale Benchmarks (`VelourDataAndStorageTest`)
Measured with `System.nanoTime()` inside `VelourDataAndStorageTest.benchmark_scale500_2000_5000TracksAndLargeQueuePersistence` (SQLite v3 WAL + `SQLiteStatement` batch insert + relational `queue_entries`/`playback_session` up to 1,000 queued items):

| Library Scale (`n`) | Batch Insert (`putTracksBatch`) | Full Read (`allTracks`) | Derived State (`computeLibraryDerived`) | Save Session (`saveSession`) | Load Session (`loadSession`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `500` tracks (500-item queue) | `90.13 ms` | `79.19 ms` | `11.54 ms` | `17.34 ms` | `7.77 ms` |
| `2,000` tracks (1,000-item queue) | `115.68 ms` | `59.27 ms` | `12.05 ms` | `14.74 ms` | `6.58 ms` |
| `5,000` tracks (1,000-item queue) | `154.72 ms` | `68.42 ms` | `14.78 ms` | `9.37 ms` | `4.30 ms` |

### C. Migration & UI CUJ Verification Coverage
- **SQLite v1 -> v3 Migration (`VelourDataAndStorageTest.sqliteMigration_v1ToV3PreservesTracksAndCreatesRelationalQueueTables`)**: Verified lossless upgrade preserving legacy tracks/playlists while creating `queue_entries`, `playback_session`, and lookup indexes.
- **SharedPreferences -> DataStore + Legacy Session (`VelourDataAndStorageTest.preferencesMigration_migratesSharedPreferencesAndLegacySessionCleanly`)**: Verified automatic migration of `"velour_prefs"` settings, custom EQ presets, search history, last opened tab, sync metadata, and one-time `"velour_session"` import into relational SQLite tables.
- **Core UI & Navigation (`VelourComposeUiTest.launchesHome_navigatesDockTabs_andOpensPlaybackCrossfadeSetting`)**: Verified launch onboarding dismissal, dock navigation (`Home` -> `Songs` -> `Playlists` with M3U8 import entry), and `Settings -> Playback -> Track transitions` (`Gapless` / `1s` / `2s` / `3s`) selection.

