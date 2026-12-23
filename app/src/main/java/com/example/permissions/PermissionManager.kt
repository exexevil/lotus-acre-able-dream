package com.example.permissions

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.example.playback.PlaybackDiagnostics
import com.example.playback.VelourPlaybackService

@Immutable
data class PermissionSnapshot(
    val notificationsGranted: Boolean = true,
    val notificationsRuntimeRequired: Boolean = false,
    val appNotificationsEnabled: Boolean = true,
    val playbackChannelExists: Boolean = false,
    val playbackChannelBlocked: Boolean = false,
    val playbackChannelImportance: Int = NotificationManager.IMPORTANCE_UNSPECIFIED,
    val allFilesGranted: Boolean = false,
    val allFilesSpecialAccess: Boolean = false,
    val mediaAudioGranted: Boolean = false,
    val mediaAudioPermissionName: String = Manifest.permission.READ_EXTERNAL_STORAGE,
) {
    val canBrowseStorage: Boolean
        get() = allFilesGranted || (mediaAudioGranted && !allFilesSpecialAccess)

    val mediaControlsLikelyVisible: Boolean
        get() = appNotificationsEnabled && !playbackChannelBlocked
}

object PermissionManager {
    fun mediaPermissionForApi(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasNotificationPermission(context: Context): Boolean {
        val diag = PlaybackDiagnostics.inspectNotificationState(context)
        if (diag.runtimePermissionRequired) {
            return diag.runtimePermissionGranted && diag.appNotificationsEnabled && !diag.channelBlocked
        }
        return diag.appNotificationsEnabled && !diag.channelBlocked
    }

    private fun isExternalStorageManagerSafe(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            false
        }

    fun hasAllFilesAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            isExternalStorageManagerSafe()
        } else {
            val readOk = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
            val writeOk = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) == PackageManager.PERMISSION_GRANTED
            } else true
            readOk && writeOk
        }
    }

    fun hasMediaAudioAccess(context: Context): Boolean {
        if (isExternalStorageManagerSafe()) {
            return true
        }
        return ContextCompat.checkSelfPermission(
            context,
            mediaPermissionForApi(),
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun snapshot(context: Context): PermissionSnapshot {
        val notif = PlaybackDiagnostics.inspectNotificationState(context)
        val granted = if (notif.runtimePermissionRequired) {
            notif.runtimePermissionGranted && notif.appNotificationsEnabled && !notif.channelBlocked
        } else {
            notif.appNotificationsEnabled && !notif.channelBlocked
        }
        return PermissionSnapshot(
            notificationsGranted = granted,
            notificationsRuntimeRequired = notif.runtimePermissionRequired,
            appNotificationsEnabled = notif.appNotificationsEnabled,
            playbackChannelExists = notif.channelExists,
            playbackChannelBlocked = notif.channelBlocked,
            playbackChannelImportance = notif.channelImportance,
            allFilesGranted = hasAllFilesAccess(context),
            allFilesSpecialAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
            mediaAudioGranted = hasMediaAudioAccess(context),
            mediaAudioPermissionName = mediaPermissionForApi(),
        )
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            appDetailsIntent(context)
        }
        startSafely(context, intent) { startSafely(context, appDetailsIntent(context)) }
    }

    fun openPlaybackChannelSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            VelourPlaybackService.ensureChannel(context)
            val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, VelourPlaybackService.CHANNEL_ID)
            }
            startSafely(context, intent) { openNotificationSettings(context) }
        } else {
            openNotificationSettings(context)
        }
    }

    fun openAllFilesAccessSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val specific = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            val general = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            startSafely(context, specific) {
                startSafely(context, general) {
                    startSafely(context, appDetailsIntent(context))
                }
            }
        } else {
            startSafely(context, appDetailsIntent(context))
        }
    }

    fun openAppSettings(context: Context) {
        startSafely(context, appDetailsIntent(context))
    }

    private fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    private fun startSafely(context: Context, intent: Intent, fallback: (() -> Unit)? = null) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Throwable) {
            fallback?.invoke()
        }
    }
}
