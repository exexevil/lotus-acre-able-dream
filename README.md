<div align="center">

  <a href="https://exexevil.github.io/lotus-acre-able-dream/">
    <img src="./website/assets/og-preview.png" alt="VELOUR — Feel Every Frequency" width="100%" />
  </a>

  <h1>VELOUR · 𝚆𝚑𝚒𝚜𝚙𝚎𝚛</h1>

  <p><strong>Feel Every Frequency.</strong><br />A modern, offline-first Android music player and listening room built with Kotlin, Jetpack Compose, and Material 3.</p>

  <p>
    <a href="https://exexevil.github.io/lotus-acre-able-dream/">
      <img src="https://img.shields.io/badge/Official%20Website-exexevil.github.io-E0A15C?style=for-the-badge&logo=googlechrome&logoColor=24170C&labelColor=141416" alt="Official Website" />
    </a>
    <a href="https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/exexevil/lotus-acre-able-dream/android-apk.yml?branch=main&style=for-the-badge&label=Android%20APK&logo=android&logoColor=white&labelColor=141416" alt="Android APK Build Status" />
    </a>
    <a href="https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/deploy.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/exexevil/lotus-acre-able-dream/deploy.yml?branch=main&style=for-the-badge&label=Website%20Deploy&logo=githubpages&logoColor=white&labelColor=141416" alt="Website Deploy Status" />
    </a>
    <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--36)-9CBA90?style=for-the-badge&labelColor=141416" alt="Android 7.0+" />
  </p>

  <p>
    <a href="https://exexevil.github.io/lotus-acre-able-dream/"><strong>Explore Official Website →</strong></a>
    &nbsp;&nbsp;·&nbsp;&nbsp;
    <a href="https://github.com/exexevil/lotus-acre-able-dream/releases">Releases</a>
    &nbsp;&nbsp;·&nbsp;&nbsp;
    <a href="https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml">Build APK</a>
    &nbsp;&nbsp;·&nbsp;&nbsp;
    <a href="#features">Features</a>
  </p>

</div>

---

## Official Website

Experience the full interactive showcase on the official **VELOUR** website:

**https://exexevil.github.io/lotus-acre-able-dream/**

- **Liquid Glass dark aesthetic** matching the Android app's exact obsidian & brass design language.
- **Live Theme Accent Switcher** (`Brass`, `Sage`, `Ice`, `Rose`) synced with the app's `Theme.kt` palettes.
- **Interactive Equalizer & Spectrum Lab** with real frequency curves, 16-bar reactive meters, and 13 built-in presets.
- **Interactive App Showcase** featuring authentic screenshots with full-resolution lightbox navigation.
- **Download & Release Hub** linked directly to verified GitHub Actions APK builds and releases.

---

## Screenshots

<p align="center">
  <img src="./website/assets/screenshots/now-playing.webp" alt="Now Playing" width="18%" />
  <img src="./website/assets/screenshots/library.webp" alt="Library" width="18%" />
  <img src="./website/assets/screenshots/equalizer.webp" alt="Equalizer" width="18%" />
  <img src="./website/assets/screenshots/settings.webp" alt="Settings" width="18%" />
  <img src="./website/assets/screenshots/navigation.webp" alt="Navigation" width="18%" />
</p>

---

## Features

- **Automatic music library sync**: MediaStore-based discovery with incremental sync (`MediaStore.getGeneration()` on API 30+), debounced `ContentObserver`, rename & duplicate detection that preserves favorites, playlists, play counts, playback positions, and lyrics links, plus direct playback without wasting storage copies.
- **System-integrated equalizer**: Native Android `Equalizer`, `BassBoost`, `Virtualizer`, and `LoudnessEnhancer` attached to the active playback session, live frequency response curve, dynamic per-device bands, 13 built-in presets, and custom preset save/rename/delete.
- **Offline local lyrics**: Automatic lookup across linked files, sidecar `.lrc`/`.txt`, common local folders, and embedded ID3v2 `USLT` tags, with UTF-8/Unicode/Bengali LRC parsing, binary-search live sync, tap-to-seek, auto-scroll, font size, and highlight styles.
- **Finger-following navigation**: GPU-accelerated bottom dock with synchronous zero-allocation drag tracking, `VelocityTracker` spring snapping (`Snappy`/`Smooth`/`Soft`), optional drag glow, haptics, and clean yield to vertical scrolling.
- **Device storage browser & permissions**: Built-in file manager with search, sort, multi-select, copy/move/rename/delete, thumbnail caching, and dedicated Permissions management for notifications, all-files access, and media audio.
- **Playback engine & deep customization**: Foreground `mediaPlayback` service with `MediaStyle` notification and `MediaSession`, pitch-preserving speed (0.75×–2×), sleep timer, four player styles, four mini player styles, dynamic artwork ambient tinting, and 13 settings pages.

> Note: On Android devices, the installed launcher app appears under the name **`𝚆𝚑𝚒𝚜𝚙𝚎𝚛`** (Whisper), representing the VELOUR listening experience.

---

## Download & Build APK

Automated Android APK builds run via GitHub Actions on every push to `main` and on manual dispatch.

1. Open the [**Android APK Build Workflow**](https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml) in GitHub Actions.
2. Select the latest successful run (or click **Run workflow** to trigger a fresh build).
3. Download the APK artifact from the bottom of the run summary, extract the `.apk`, and install on Android 7.0+ (API 24+).

You can also check [**GitHub Releases**](https://github.com/exexevil/lotus-acre-able-dream/releases) for tagged builds, or visit the [**Official Website**](https://exexevil.github.io/lotus-acre-able-dream/#download) for guided download links.

---

## Website & GitHub Pages Deployment

The static website lives in [`./website/`](./website/) and deploys automatically to GitHub Pages via [`.github/workflows/deploy.yml`](./.github/workflows/deploy.yml).

- Push changes inside `website/` to `main` (or run the workflow manually) to rebuild, validate asset references & JS syntax, inject canonical/Open Graph URLs, and deploy.
- To enable Pages for a fork: open **Settings → Pages** and set **Source** to **GitHub Actions**.

---

## Links

- **Official Website**: https://exexevil.github.io/lotus-acre-able-dream/
- **Repository**: https://github.com/exexevil/lotus-acre-able-dream
- **Releases**: https://github.com/exexevil/lotus-acre-able-dream/releases
- **APK Workflow**: https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml
- **Website Workflow**: https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/deploy.yml
