package com.example.playback

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DiagCategory {
    SERVICE,
    SESSION,
    PLAYER,
    NOTIF,
    ERROR,
}

data class DiagEvent(
    val timestampMs: Long,
    val category: DiagCategory,
    val message: String,
    val detail: String? = null,
)

data class NotificationDiagnostics(
    val sdkInt: Int,
    val appNotificationsEnabled: Boolean,
    val runtimePermissionRequired: Boolean,
    val runtimePermissionGranted: Boolean,
    val channelSupported: Boolean,
    val channelExists: Boolean,
    val channelImportance: Int,
    val channelBlocked: Boolean,
) {
    /**
     * On Android 13+ (API 33+), active MediaSession playback notifications are exempt from
     * POST_NOTIFICATIONS runtime denial as long as app-level notifications and the playback
     * notification channel itself are enabled.
     */
    val mediaControlsLikelyVisible: Boolean
        get() = appNotificationsEnabled && !channelBlocked
}

/**
 * Lightweight, privacy-safe ring-buffer diagnostics helper for playback lifecycle,
 * MediaSession service transitions, notification channel health, and error capture.
 *
 * Privacy contract: callers must NEVER log track titles, artist names, file paths, or URIs.
 */
object PlaybackDiagnostics {
    private const val TAG = "VelourPlaybackDiag"
    private const val MAX_EVENTS = 120

    private val lock = Any()
    private val buffer = ArrayDeque<DiagEvent>(MAX_EVENTS)

    fun record(
        category: DiagCategory,
        message: String,
        detail: String? = null,
        error: Throwable? = null,
    ) {
        val safeDetail = when {
            detail != null && error != null -> "$detail | ${summarizeError(error)}"
            detail != null -> detail
            error != null -> summarizeError(error)
            else -> null
        }
        val event = DiagEvent(
            timestampMs = System.currentTimeMillis(),
            category = category,
            message = message,
            detail = safeDetail,
        )
        synchronized(lock) {
            if (buffer.size >= MAX_EVENTS) {
                buffer.removeFirst()
            }
            buffer.addLast(event)
        }
        val logLine = if (safeDetail != null) "[${category.name}] $message ($safeDetail)" else "[${category.name}] $message"
        if (category == DiagCategory.ERROR || error != null) {
            if (error != null) {
                Log.e(TAG, logLine, if (BuildConfig.DEBUG) error else null)
            } else {
                Log.e(TAG, logLine)
            }
        } else if (BuildConfig.DEBUG) {
            Log.d(TAG, logLine)
        }
    }

    fun recordError(category: DiagCategory = DiagCategory.ERROR, message: String, error: Throwable?) {
        record(category = category, message = message, error = error)
    }

    private fun summarizeError(error: Throwable): String {
        val base = error.javaClass.simpleName
        val causeName = error.cause?.javaClass?.simpleName
        val msg = if (BuildConfig.DEBUG) {
            error.message?.take(120)?.replace(Regex("/[^\\s]+"), "<path>")
        } else {
            null
        }
        return buildString {
            append(base)
            if (!causeName.isNullOrBlank() && causeName != base) {
                append(" <- ")
                append(causeName)
            }
            if (!msg.isNullOrBlank()) {
                append(": ")
                append(msg)
            }
        }
    }

    fun recentEvents(): List<DiagEvent> = synchronized(lock) { buffer.toList() }

    @VisibleForTesting
    fun clearForTest() {
        synchronized(lock) { buffer.clear() }
    }

    fun inspectNotificationState(context: Context): NotificationDiagnostics {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val appEnabled = runCatching { manager?.areNotificationsEnabled() ?: true }.getOrDefault(true)
        val runtimeRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val runtimeGranted = if (runtimeRequired) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val channelSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        var channelExists = false
        var importance = NotificationManager.IMPORTANCE_UNSPECIFIED
        var channelBlocked = false

        if (channelSupported && manager != null) {
            val channel = runCatching {
                manager.getNotificationChannel(VelourPlaybackService.CHANNEL_ID)
            }.getOrNull()
            if (channel != null) {
                channelExists = true
                importance = channel.importance
                channelBlocked = channel.importance == NotificationManager.IMPORTANCE_NONE
            }
        }

        return NotificationDiagnostics(
            sdkInt = Build.VERSION.SDK_INT,
            appNotificationsEnabled = appEnabled,
            runtimePermissionRequired = runtimeRequired,
            runtimePermissionGranted = runtimeGranted,
            channelSupported = channelSupported,
            channelExists = channelExists,
            channelImportance = importance,
            channelBlocked = channelBlocked,
        )
    }

    fun exportReport(context: Context): String {
        val diag = inspectNotificationState(context)
        val events = recentEvents()
        val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return buildString {
            appendLine("Whisper Playback Diagnostics")
            appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) | debug=${BuildConfig.DEBUG}")
            appendLine("Android API: ${diag.sdkInt}")
            appendLine("Notifications: appEnabled=${diag.appNotificationsEnabled} runtimeRequired=${diag.runtimePermissionRequired} runtimeGranted=${diag.runtimePermissionGranted}")
            appendLine("Channel '${VelourPlaybackService.CHANNEL_ID}': exists=${diag.channelExists} importance=${diag.channelImportance} blocked=${diag.channelBlocked}")
            appendLine("Events (${events.size}):")
            events.forEach { ev ->
                append(fmt.format(Date(ev.timestampMs)))
                append(" [")
                append(ev.category.name)
                append("] ")
                append(ev.message)
                if (!ev.detail.isNullOrBlank()) {
                    append(" (")
                    append(ev.detail)
                    append(")")
                }
                appendLine()
            }
        }
    }
}
