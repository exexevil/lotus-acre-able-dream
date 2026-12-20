# Velour

Velour is a native Android local music player and listening room built with Kotlin, Jetpack Compose, and Material 3.

## Features
- **Local library & built-in sketches**: Synthesizes four playable 18-second WAV sketches with procedural cover artwork on first launch, and imports local audio files or folders using Android's zero-permission Storage Access Framework.
- **Playback engine**: Powered by Android `MediaPlayer`, `PlaybackParams` (pitch-preserving speed from 0.75× to 2×), `AudioManager` focus handling, and `MediaSession` lock-screen controls.
- **Navigation & organization**: Customizable Home sections, Songs, Albums, Artists, Folders, Playlists (with create, rename, delete, and reorder), Favorites, Mixes, and Search with history.
- **Player & mini player**: Four full-screen player styles (`Immersive`, `Stacked`, `Edge`, `Compact`), four mini player styles (`Glass`, `Gradient`, `Ambient`, `Minimal`), dynamic artwork ambient tinting, queue management, and a live sleep timer.
- **Deep customization & persistence**: Eight settings pages stored locally alongside tracks, audio files, artwork, playback session state, and search history.
