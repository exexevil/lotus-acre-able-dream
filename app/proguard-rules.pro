# Media3 keeps reflection-free rules bundled via consumer ProGuard files, plus explicit guards:
-keepclassmembers class * extends androidx.media3.common.Player { *; }
-dontwarn androidx.media3.**

# Android audio effects & MediaMetadataRetriever
-keepclassmembers class android.media.audiofx.** { *; }

# Keep Coroutines ServiceLoader / MainDispatcherFactory cleanly intact
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
