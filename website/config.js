/**
 * VELOUR Website Release Configuration
 * -------------------------------------
 * Update these fields whenever a new Android APK release is published.
 * Never leave placeholder fake download links — when `apkDownloadUrl` is empty,
 * the website cleanly directs visitors to the GitHub Releases page & Actions artifacts.
 */
window.VELOUR_CONFIG = {
  brandName: "VELOUR",
  appDisplayName: "VELOUR",
  androidLabel: "𝚆𝚑𝚒𝚜𝚙𝚎𝚛",
  tagline: "Feel Every Frequency.",
  websiteUrl: "https://exexevil.github.io/lotus-acre-able-dream/",
  packageId: "com.aistudio.velour.mpvqkt",
  version: "1.0.0",
  versionCode: 1,
  minAndroid: "Android 7.0+ (API 24)",
  targetAndroid: "Android 16 (API 36)",
  releaseDate: "December 2026",
  buildChannel: "Stable · Release",
  apkFileSize: "12 MB (Release) · 17 MB (Debug)",
  /**
   * Set to a direct verified APK URL from GitHub Releases when published, e.g.:
   * "https://github.com/exexevil/lotus-acre-able-dream/releases/download/v1.0.0/Whisper-release.apk"
   */
  apkDownloadUrl: "",
  githubRepoUrl: "https://github.com/exexevil/lotus-acre-able-dream",
  githubReleasesUrl: "https://github.com/exexevil/lotus-acre-able-dream/releases",
  githubActionsUrl: "https://github.com/exexevil/lotus-acre-able-dream/actions/workflows/android-apk.yml",
  changelog: [
    {
      version: "v1.0.0",
      date: "Dec 2026",
      badge: "Latest",
      highlights: [
        "Automatic MediaStore music library sync with incremental API 30+ generation tracking and debounced ContentObserver.",
        "System-integrated hardware Equalizer studio with live frequency curve, 13 built-in presets, custom presets, Bass Boost, Virtualizer & Loudness Enhancer.",
        "100% offline local lyrics engine supporting sidecar .lrc/.txt, common folders, ID3v2 USLT embedded tags, Unicode/Bengali parsing, and tap-to-seek sync.",
        "Zero-allocation finger-following glass navigation dock with VelocityTracker spring physics (Snappy, Smooth, Soft) and optional drag glow.",
        "Full-featured device file browser, thumbnail disk cache, permissions manager, and foreground MediaStyle notification controls."
      ]
    },
    {
      version: "v0.9.0",
      date: "Preview",
      badge: "Milestone",
      highlights: [
        "Foreground mediaPlayback service linked to MediaSession for lock-screen & Bluetooth controls.",
        "Permissions manager for POST_NOTIFICATIONS, MANAGE_EXTERNAL_STORAGE, and READ_MEDIA_AUDIO.",
        "Built-in storage manager with search, sort, copy, move, rename, delete, and FileProvider opening."
      ]
    },
    {
      version: "v0.5.0",
      date: "Foundation",
      badge: "Core",
      highlights: [
        "Jetpack Compose Material 3 dark listening room with dynamic artwork ambient tinting.",
        "Four full-screen player styles, four mini player styles, playlists, queue management, and sleep timer."
      ]
    }
  ]
};
