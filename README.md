# 𝚆𝚑𝚒𝚜𝚙𝚎𝚛 (Whisper)

Whisper is a native Android local music player and storage manager built with Kotlin, Jetpack Compose, and Material 3.

## Features
- **Automatic music library sync**: MediaStore-based discovery with incremental sync (`MediaStore.getGeneration()` on API 30+), debounced `ContentObserver`, rename & duplicate detection that preserves favorites, playlists, play counts, playback positions, and lyrics links, plus direct playback without wasting storage copies.
- **System-integrated equalizer**: Native Android `Equalizer`, `BassBoost`, `Virtualizer`, and `LoudnessEnhancer` attached to the active playback session, live frequency response curve, dynamic per-device bands, 13 built-in presets, and custom preset save/rename/delete.
- **Offline local lyrics**: Automatic lookup across linked files, sidecar `.lrc`/`.txt`, common local folders, and embedded ID3v2 `USLT` tags, with UTF-8/Unicode/Bengali LRC parsing, binary-search live sync, tap-to-seek, auto-scroll, font size, and highlight styles.
- **Finger-following navigation**: GPU-accelerated bottom dock with synchronous zero-allocation drag tracking, `VelocityTracker` spring snapping (`Snappy`/`Smooth`/`Soft`), optional drag glow, haptics, and clean yield to vertical scrolling.
- **Device storage browser & permissions**: Built-in file manager with search, sort, multi-select, copy/move/rename/delete, thumbnail caching, and dedicated Permissions management for notifications, all-files access, and media audio.
- **Playback engine & deep customization**: Foreground `mediaPlayback` service with `MediaStyle` notification and `MediaSession`, pitch-preserving speed (0.75×–2×), sleep timer, four player styles, four mini player styles, dynamic artwork ambient tinting, and 13 settings pages.
