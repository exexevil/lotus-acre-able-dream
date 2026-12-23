package com.example.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R

/**
 * Media3 MediaSessionService backing Velour's foreground playback, lock-screen controls,
 * Bluetooth/media-button events, and asynchronous notification artwork loading.
 */
@OptIn(UnstableApi::class)
class VelourPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notif_channel_playback)
            .setNotificationId(NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notif_music)
            }
        setMediaNotificationProvider(notificationProvider)

        val controller = PlaybackController.get(applicationContext)
        val activityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, controller.engine.sessionPlayer)
            .setSessionActivity(activityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.let { session ->
            session.release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "VelourPlaybackService"
        const val CHANNEL_ID = "velour_playback"
        const val NOTIFICATION_ID = 1001

        fun sync(context: Context, hasTrack: Boolean, isPlaying: Boolean) {
            val app = context.applicationContext
            val serviceIntent = Intent(app, VelourPlaybackService::class.java)
            if (!hasTrack) {
                runCatching { app.stopService(serviceIntent) }
                return
            }
            if (isPlaying) {
                runCatching { ContextCompat.startForegroundService(app, serviceIntent) }
                    .onFailure { Log.w(TAG, "Unable to start foreground media service", it) }
            }
        }
    }
}
