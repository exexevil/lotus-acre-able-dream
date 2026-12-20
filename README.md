# Velour

Velour is a native Android local music player and storage manager built with Kotlin, Jetpack Compose, and Material 3.

## Features
- **Local library & device storage browser**: Starts cleanly with no demo tracks. Browse internal shared storage with search, sort (name, size, date), multi-select, copy, move, rename, delete, folder creation, file info, open-with-app via `FileProvider`, direct audio import, and downsampled memory + disk thumbnail caching.
- **Permissions & access management**: Dedicated Permissions screen for `POST_NOTIFICATIONS` (with one-time rationale), `MANAGE_EXTERNAL_STORAGE` (special all-files access), and version-specific `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE`, automatically refreshed when returning from Android Settings.
- **Playback notifications & engine**: Foreground `mediaPlayback` service with a single `MediaStyle` notification linked to Velour's `MediaSession` (artwork, Previous, Play/Pause, Next, lock-screen & Bluetooth controls), `PlaybackParams` pitch-preserving speed (0.75×–2×), and audio focus handling.
- **Finger-following navigation**: GPU-accelerated bottom dock with continuous horizontal drag tracking, spring snapping, subtle haptic ticks, customizable destinations (including Files), and optional labels/styles/indicators.
- **Player & deep customization**: Four full-screen player styles (`Immersive`, `Stacked`, `Edge`, `Compact`), four mini player styles (`Glass`, `Gradient`, `Ambient`, `Minimal`), dynamic artwork ambient tinting, playlists, queue management, sleep timer, and ten settings pages including Performance & thumbnail cache controls.
