<div align="center">

  <img src="./website/assets/og-preview.png" alt="VELOUR — Feel Every Frequency" width="100%" />

  # VELOUR · 𝚆𝚑𝚒𝚜𝚙𝚎𝚛

  **Feel Every Frequency.**

  An offline-first Android music player and personal listening space, built with Kotlin, Jetpack Compose and Material 3.

  <p>
    <a href="https://exexevil.github.io/lotus-acre-able-dream/"><strong>Official Website</strong></a>
    · <a href="https://github.com/exexevil/lotus-acre-able-dream/releases"><strong>Releases</strong></a>
    · <a href="https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml"><strong>Build APK</strong></a>
    · <a href="https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/deploy.yml"><strong>Website Deployment</strong></a>
  </p>

  ![Android APK workflow](https://img.shields.io/github/actions/workflow/status/exexevil/lotus-acre-able-dream/android-apk.yml?branch=main&style=flat-square&label=Android%20APK)
  ![Website deployment](https://img.shields.io/github/actions/workflow/status/exexevil/lotus-acre-able-dream/deploy.yml?branch=main&style=flat-square&label=Website)
  ![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-9CBA90?style=flat-square&logo=android&logoColor=white)
  ![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
  ![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)

</div>

---

## About

VELOUR is a local-first music player designed to make an on-device music collection feel organised, immersive and personal. The Android launcher label is **𝚆𝚑𝚒𝚜𝚙𝚎𝚛**. Music discovery, playback and lyrics are designed around files stored on the device; an online streaming account is not required for the core listening experience.

The project combines a dark visual identity, glass-inspired controls, flexible player layouts and practical library tools.

## Highlights

| Area | Included capabilities |
|---|---|
| Music library | MediaStore discovery, automatic library sync, incremental updates, playlists, favourites and play history |
| Audio playback | Background playback service, MediaSession, notification and lock-screen controls, queue, repeat and shuffle |
| Audio effects | System-integrated Equalizer, Bass Boost, Virtualizer and Loudness Enhancer, with built-in and custom presets |
| Lyrics | Local .lrc and .txt files, embedded lyrics, Unicode and Bengali text support, synced line display and tap-to-seek |
| Player experience | Multiple full-screen and mini-player layouts, artwork-led ambient backgrounds, playback speed and sleep timer |
| Navigation | Finger-following dock interaction, spring-based movement, optional haptics and appearance settings |
| File browser | Folder browsing, search, sorting, multi-select, copy, move, rename, delete and thumbnail caching |
| Customisation | Player appearance, backgrounds, navigation and mini-player settings |

Feature availability can vary with Android version, device audio-effect support and granted storage permissions.

## Screenshots

<p align="center">
  <img src="./website/assets/screenshots/now-playing.webp" alt="VELOUR now playing screen" width="24%" />
  <img src="./website/assets/screenshots/equalizer.webp" alt="VELOUR equalizer" width="24%" />
  <img src="./website/assets/screenshots/storage.webp" alt="VELOUR file browser" width="24%" />
  <img src="./website/assets/screenshots/navigation.webp" alt="VELOUR navigation dock" width="24%" />
</p>

More screenshots and interactive previews are available on the [official website](https://exexevil.github.io/lotus-acre-able-dream/#screenshots).

## Platform and technology

- **Minimum Android:** Android 7.0 (API 24) or later.
- **Target SDK:** Android 16 (API 36), as configured in the current project.
- **Language:** Kotlin.
- **UI:** Jetpack Compose and Material 3.
- **Media and audio:** Android media APIs, MediaSession and supported platform audio effects.
- **Build:** Gradle Kotlin DSL.
- **Automation:** GitHub Actions for Android APK builds and website deployment.

**Application ID:** `com.aistudio.velour.mpvqkt`

## Download and install

1. Visit [GitHub Releases](https://github.com/exexevil/lotus-acre-able-dream/releases) to check for a published release.
2. If no release APK is listed, open the [Android APK workflow](https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml).
3. Open a successful workflow run and download its APK artifact, if one is available.
4. Install the APK on a compatible Android device. Android may ask you to allow installation from the browser or file manager you used.

Only download builds from this repository's Releases or Actions artifacts. Do not treat an unverified third-party APK link as an official build.

## Build from source

You can build the Android project with Android Studio or the included Gradle wrapper.

```bash
git clone https://github.com/exexevil/lotus-acre-able-dream.git
cd lotus-acre-able-dream
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`.

The debug APK is normally generated under:

```text
app/build/outputs/apk/debug/
```

The repository also includes a GitHub Actions workflow for automated APK builds. Check the workflow run logs for the actual build result and artifact.

## Official website

The project website includes the product overview, feature explanations, screenshot gallery, interactive audio demonstrations and download links.

**[Open VELOUR — Official Website](https://exexevil.github.io/lotus-acre-able-dream/)**

The website source is maintained in the `website/` directory and is deployed using [GitHub Actions](.github/workflows/deploy.yml).

## Repository structure

```text
.
├── .github/workflows/
│   ├── android-apk.yml
│   └── deploy.yml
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
├── build.gradle.kts
└── settings.gradle.kts
```

## Privacy and permissions

VELOUR is designed for local music playback and local library management. Android permissions are used for the features that need them, such as reading media, managing files where supported and showing playback notifications. Grant only the permissions you are comfortable with; Android may limit some file-management features when broad storage access is not granted.

## Project identity

- **Product:** VELOUR
- **Android app label:** 𝚆𝚑𝚒𝚜𝚙𝚎𝚛
- **Tagline:** Feel Every Frequency.
- **Repository:** [exexevil/lotus-acre-able-dream](https://github.com/exexevil/lotus-acre-able-dream)
- **Website:** [exexevil.github.io/lotus-acre-able-dream](https://exexevil.github.io/lotus-acre-able-dream/)

---

<div align="center">

  Made for the moments between the notes.

  **VELOUR · Whisper**

</div>
