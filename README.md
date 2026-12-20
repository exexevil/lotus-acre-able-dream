<div align="center">

  <img src="./website/assets/og-preview.png" alt="VELOUR — Feel Every Frequency" width="100%" />

  <br />

  # VELOUR <sup>·</sup> Whisper

  **A quieter kind of listening.**

  An offline-first Android music player built around your local library, immersive playback and thoughtful controls.

  <br />

  [**Explore the website ↗**](https://exexevil.github.io/lotus-acre-able-dream/) &nbsp;·&nbsp;
  [Download & releases](https://github.com/exexevil/lotus-acre-able-dream/releases) &nbsp;·&nbsp;
  [Build APK](https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml)

  <br />

  ![Android build](https://img.shields.io/github/actions/workflow/status/exexevil/lotus-acre-able-dream/android-apk.yml?branch=main&style=for-the-badge&label=ANDROID%20BUILD)
  ![Website](https://img.shields.io/github/actions/workflow/status/exexevil/lotus-acre-able-dream/deploy.yml?branch=main&style=for-the-badge&label=WEBSITE)
  ![Android](https://img.shields.io/badge/ANDROID-7.0%2B-9DBB91?style=for-the-badge&logo=android&logoColor=white)
  ![Kotlin](https://img.shields.io/badge/KOTLIN-2.x-8B72D8?style=for-the-badge&logo=kotlin&logoColor=white)
  ![Jetpack Compose](https://img.shields.io/badge/BUILT%20WITH-JETPACK%20COMPOSE-5278C8?style=for-the-badge&logo=jetpackcompose&logoColor=white)

</div>

---

## The listening experience

VELOUR is a local-first music player for Android. The app is labelled **Whisper** on the device. It is designed to make music stored on your phone feel organised, personal and immersive—without requiring a streaming account for its core playback experience.

Its visual direction pairs a deep, understated interface with artwork-led colour, glass-inspired surfaces and responsive motion. The goal is simple: keep the interface out of the way and keep the music close.

## Explore the features

<table>
<tr>
<td width="50%" valign="top">

### Your music library
Discover audio stored on your device, keep the library in sync, and organise listening with playlists, favourites, history and queue management.

### Immersive player
Explore multiple full-screen player layouts and mini-player styles, artwork-focused presentation, ambient backgrounds, playback speed and a sleep timer.

### Local lyrics
Read supported local lyric files and embedded lyrics, with synced line presentation and tap-to-seek support. Unicode text, including Bengali, is supported by the lyrics parser.

</td>
<td width="50%" valign="top">

### Audio controls
Use the device-supported audio effects exposed by Android, including Equalizer, Bass Boost, Virtualizer and Loudness Enhancer where available.

### Gesture-led navigation
A custom navigation dock uses finger-following movement and spring-based motion, with appearance options and optional haptic feedback.

### File browsing
Browse device storage with search, sorting and file operations such as copy, move, rename and delete. Access to files depends on Android permissions and storage rules.

</td>
</tr>
</table>

## A closer look

<p align="center">
  <img src="./website/assets/screenshots/now-playing.webp" alt="VELOUR now playing interface" width="24%" />
  <img src="./website/assets/screenshots/equalizer.webp" alt="VELOUR equalizer screen" width="24%" />
  <img src="./website/assets/screenshots/library.webp" alt="VELOUR music library" width="24%" />
  <img src="./website/assets/screenshots/navigation.webp" alt="VELOUR navigation dock" width="24%" />
</p>

<p align="center">
  <a href="https://exexevil.github.io/lotus-acre-able-dream/#screenshots">View the complete screenshot gallery ↗</a>
</p>

## App information

| Detail | Value |
|---|---|
| Product name | VELOUR |
| Android app label | Whisper |
| Current project version | **1.1** |
| Version code | **2** |
| Application ID | `com.aistudio.velour.mpvqkt` |
| Minimum Android | Android 7.0 · API 24 |
| Compile / target SDK | API 36 |
| Main language | Kotlin |
| UI toolkit | Jetpack Compose · Material 3 |
| Build system | Gradle · Kotlin DSL |
| Repository | Public GitHub repository |

> **Build status:** The repository currently builds a Debug APK through GitHub Actions. A Debug APK is intended for testing and should not be confused with a production-signed release.

## Download

The Releases page is the place to check for published APKs. You can also inspect the Actions workflow for build artifacts.

- **[Browse GitHub Releases](https://github.com/exexevil/lotus-acre-able-dream/releases)**
- **[Open Android APK workflow](https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml)**
- **[Open all workflow runs](https://github.com/exexevil/lotus-acre-able-dream/actions)**

Only install APKs obtained from this repository's Releases or Actions artifacts. Check the build status and release notes before installing. Android may ask you to allow app installation from the app used to open the APK.

## Build from source

### Requirements

- Android Studio with a compatible Android SDK
- JDK 21
- Android SDK Platform 36
- Internet access for the first Gradle dependency download

### Build a debug APK

```bash
git clone https://github.com/exexevil/lotus-acre-able-dream.git
cd lotus-acre-able-dream
./gradlew assembleDebug
```

On Windows, run:

```bat
gradlew.bat assembleDebug
```

The generated debug APK is normally located at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Automated build

The repository includes a GitHub Actions workflow that builds the Android project and uploads an APK artifact.

1. Open the [Android APK workflow](https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml).
2. Select a completed workflow run.
3. Check that the build job succeeded.
4. Download the APK from the run's Artifacts section.

Workflow artifacts have a limited retention period. Published releases, when available, are listed separately on the Releases page.

## Website

The official VELOUR website contains the product overview, feature explanations, interactive audio demonstrations, screenshots and download links.

**[exexevil.github.io/lotus-acre-able-dream ↗](https://exexevil.github.io/lotus-acre-able-dream/)**

Website source lives in `website/` and is deployed to GitHub Pages by `.github/workflows/deploy.yml`.

## Project structure

```text
.
├── .github/
│   └── workflows/
│       ├── android-apk.yml
│       └── deploy.yml
├── app/
│   └── src/main/
│       ├── java/com/example/
│       │   ├── data/
│       │   ├── permissions/
│       │   ├── playback/
│       │   └── ui/
│       └── AndroidManifest.xml
├── screenshots/
├── website/
│   ├── assets/
│   ├── app.js
│   ├── config.js
│   ├── index.html
│   └── styles.css
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

## Permissions and privacy

VELOUR works with music and files stored on the Android device. Depending on the Android version and the feature being used, the app may request media-reading, notification or broader file-management access. Android controls these permissions; some file operations may be unavailable unless the required access is granted.

The app's core local playback experience does not require a streaming subscription. Review Android's permission screens and grant only the access you are comfortable with.

## Links

| Destination | Link |
|---|---|
| Official website | [Open VELOUR](https://exexevil.github.io/lotus-acre-able-dream/) |
| Source code | [GitHub repository](https://github.com/exexevil/lotus-acre-able-dream) |
| Published releases | [Releases](https://github.com/exexevil/lotus-acre-able-dream/releases) |
| Android builds | [GitHub Actions](https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml) |
| Website deployment | [Pages workflow](https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/deploy.yml) |

---

<div align="center">

  **VELOUR · Whisper**

  *Feel Every Frequency.*

  Made for the moments between the notes.

</div>
