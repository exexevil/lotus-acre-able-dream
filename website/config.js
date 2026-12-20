/**
 * VELOUR Website Release Configuration
 * -------------------------------------
 * Keep public website details aligned with app/build.gradle.kts.
 * The current project version is 1.1 (versionCode 2).
 * No direct APK URL is configured because the published release asset
 * is a debug build and should be verified before being promoted as stable.
 */
window.VELOUR_CONFIG = {
  brandName: "VELOUR",
  appDisplayName: "VELOUR",
  androidLabel: "Whisper",
  tagline: "Feel Every Frequency.",
  websiteUrl: "https://exexevil.github.io/lotus-acre-able-dream/",
  packageId: "com.aistudio.velour.mpvqkt",
  version: "1.1",
  versionCode: 2,
  minAndroid: "Android 7.0+ (API 24)",
  targetAndroid: "Android 16 (API 36)",
  releaseDate: "December 20, 2026",
  buildChannel: "Debug build · Testing",
  apkFileSize: "See the latest GitHub Actions build artifact",
  apkDownloadUrl: "",
  githubRepoUrl: "https://github.com/exexevil/lotus-acre-able-dream",
  githubReleasesUrl: "https://github.com/exexevil/lotus-acre-able-dream/releases",
  githubActionsUrl: "https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml",
  changelog: [
    {
      version: "v1.1",
      date: "Dec 20, 2026",
      badge: "Current project version",
      highlights: [
        "Current Android project configuration: versionCode 2, minimum Android 7.0 (API 24), and target SDK 36.",
        "Local music library discovery and synchronisation, with data and playback components organised in dedicated modules.",
        "Local lyrics parsing and presentation, including support for common lyric formats and Unicode text.",
        "Playback service and MediaSession integration for background media controls.",
        "Device file browsing and file-management tools, subject to Android storage permissions.",
        "Player presentation, custom navigation dock, and player motion components."
      ]
    },
    {
      version: "v1.0",
      date: "Earlier milestone",
      badge: "Foundation",
      highlights: [
        "Jetpack Compose and Material 3 dark player interface.",
        "Core local music playback, library, player and navigation foundations."
      ]
    }
  ]
};
