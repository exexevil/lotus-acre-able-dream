package com.example.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.permissions.PermissionManager

/**
 * Lightweight foreground media playback service using a single MediaStyle notification
 * backed by Velour's active MediaSession. Handles lock-screen & Bluetooth controls,
 * notification actions, and graceful degradation when POST_NOTIFICATIONS is denied.
 */
class VelourPlaybackService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = PlaybackController.get(applicationContext)
        val engine = controller.engine

        when (intent?.action) {
            ACTION_TOGGLE -> engine.toggle()
            ACTION_NEXT -> engine.next()
            ACTION_PREV -> engine.previous()
            ACTION_STOP -> {
                engine.clear()
                stopForegroundCompat(remove = true)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val track = controller.currentTrack()
        val pb = engine.playback.value
        if (track == null) {
            stopForegroundCompat(remove = true)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(
            context = this,
            controller = controller,
            title = track.title,
            artist = track.artist,
            album = track.album,
            isPlaying = pb.playing,
        )

        val canNotify = PermissionManager.hasNotificationPermission(this)
        if (pb.playing) {
            startForegroundCompat(notification)
        } else {
            stopForegroundCompat(remove = false)
            if (canNotify) {
                runCatching {
                    notificationManager(this).notify(NOTIFICATION_ID, notification)
                }.onFailure {
                    Log.w(TAG, "Unable to update paused notification", it)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopForegroundCompat(remove = true)
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground failed", t)
        }
    }

    private fun stopForegroundCompat(remove: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(if (remove) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(remove)
            }
            if (remove) {
                notificationManager(this).cancel(NOTIFICATION_ID)
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val TAG = "VelourPlaybackService"
        const val CHANNEL_ID = "velour_playback"
        const val NOTIFICATION_ID = 1001

        const val ACTION_SYNC = "com.example.velour.action.SYNC"
        const val ACTION_TOGGLE = "com.example.velour.action.TOGGLE"
        const val ACTION_NEXT = "com.example.velour.action.NEXT"
        const val ACTION_PREV = "com.example.velour.action.PREV"
        const val ACTION_STOP = "com.example.velour.action.STOP"

        fun sync(context: Context, hasTrack: Boolean, isPlaying: Boolean) {
            val app = context.applicationContext
            if (!hasTrack) {
                runCatching { notificationManager(app).cancel(NOTIFICATION_ID) }
                runCatching { app.stopService(Intent(app, VelourPlaybackService::class.java)) }
                return
            }
            val intent = Intent(app, VelourPlaybackService::class.java).apply {
                action = ACTION_SYNC
            }
            try {
                if (isPlaying) {
                    ContextCompat.startForegroundService(app, intent)
                } else {
                    // Only push paused update when permitted; avoids background start crashes
                    if (PermissionManager.hasNotificationPermission(app)) {
                        val controller = PlaybackController.get(app)
                        val track = controller.currentTrack() ?: return
                        ensureChannel(app)
                        val notification = buildNotification(
                            context = app,
                            controller = controller,
                            title = track.title,
                            artist = track.artist,
                            album = track.album,
                            isPlaying = false,
                        )
                        notificationManager(app).notify(NOTIFICATION_ID, notification)
                    }
                    runCatching { app.startService(intent) }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to sync playback notification", t)
            }
        }

        private fun notificationManager(context: Context): NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = notificationManager(context)
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        "Playback",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = "Shows the current song with lock-screen playback controls"
                        setShowBadge(false)
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        private fun buildNotification(
            context: Context,
            controller: PlaybackController,
            title: String,
            artist: String,
            album: String,
            isPlaying: Boolean,
        ): Notification {
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val prevIntent = servicePendingIntent(context, 1, ACTION_PREV)
            val toggleIntent = servicePendingIntent(context, 2, ACTION_TOGGLE)
            val nextIntent = servicePendingIntent(context, 3, ACTION_NEXT)
            val stopIntent = servicePendingIntent(context, 4, ACTION_STOP)

            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }

            val mediaStyle = Notification.MediaStyle()
                .setMediaSession(controller.engine.sessionToken)
                .setShowActionsInCompactView(0, 1, 2)

            val largeIcon = controller.currentArtBitmap()

            builder
                .setSmallIcon(R.drawable.ic_notif_music)
                .setContentTitle(title)
                .setContentText(if (album.isNotBlank() && album != "Unknown album") "$artist · $album" else artist)
                .setSubText(if (isPlaying) "Playing" else "Paused")
                .setContentIntent(contentIntent)
                .setDeleteIntent(stopIntent)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setOnlyAlertOnce(true)
                .setOngoing(isPlaying)
                .setShowWhen(false)
                .setStyle(mediaStyle)
                .addAction(
                    Notification.Action.Builder(
                        android.R.drawable.ic_media_previous,
                        "Previous",
                        prevIntent,
                    ).build()
                )
                .addAction(
                    Notification.Action.Builder(
                        if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                        if (isPlaying) "Pause" else "Play",
                        toggleIntent,
                    ).build()
                )
                .addAction(
                    Notification.Action.Builder(
                        android.R.drawable.ic_media_next,
                        "Next",
                        nextIntent,
                    ).build()
                )

            if (largeIcon != null) {
                builder.setLargeIcon(largeIcon)
            }
            return builder.build()
        }

        private fun servicePendingIntent(context: Context, requestCode: Int, action: String): PendingIntent {
            val intent = Intent(context, VelourPlaybackService::class.java).apply {
                this.action = action
            }
            return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
