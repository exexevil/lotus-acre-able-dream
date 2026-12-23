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

@Immutable
data class PermissionSnapshot(
    val notificationsGranted: Boolean = true,
    val notificationsRuntimeRequired: Boolean = false,
    val allFilesGranted: Boolean = false,
    val allFilesSpecialAccess: Boolean = false,
    val mediaAudioGranted: Boolean = false,
    val mediaAudioPermissionName: String = Manifest.permission.READ_EXTERNAL_STORAGE,
) {
    val canBrowseStorage: Boolean
        get() = allFilesGranted || (mediaAudioGranted && !allFilesSpecialAccess)
}

object PermissionManager {
    fun mediaPermissionForApi(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasNotificationPermission(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val channelEnabled = manager?.areNotificationsEnabled() ?: true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val runtimeGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            return runtimeGranted && channelEnabled
        }
        return channelEnabled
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

    fun snapshot(context: Context): PermissionSnapshot = PermissionSnapshot(
        notificationsGranted = hasNotificationPermission(context),
        notificationsRuntimeRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        allFilesGranted = hasAllFilesAccess(context),
        allFilesSpecialAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
        mediaAudioGranted = hasMediaAudioAccess(context),
        mediaAudioPermissionName = mediaPermissionForApi(),
    )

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
