package com.example.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R

/**
 * Media3 MediaSessionService backing Whisper's foreground playback, lock-screen controls,
 * Bluetooth/media-button events, and asynchronous notification artwork loading.
 *
 * Lifecycle invariant:
 * - Never start this service with a bare startForegroundService() Intent. Media3's
 *   MediaSessionService.onStartCommand() calls stopSelfSafely() on unrecognized intents.
 * - Instead, PlaybackController binds a MediaController via SessionToken so Media3's
 *   MediaNotificationManager promotes, updates, and dismisses the foreground notification
 *   using its own authenticated SELF_INTENT_UID_KEY intents.
 * - PlaybackController owns the shared ExoPlayer instance; onDestroy() releases only the
 *   MediaSession so UI playback and service recreation remain crash-free.
 */
@OptIn(UnstableApi::class)
class VelourPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    private val serviceListener = object : Listener {
        override fun onForegroundServiceStartNotAllowedException() {
            lastForegroundStartDeniedAtMs = System.currentTimeMillis()
            PlaybackDiagnostics.record(
                category = DiagCategory.ERROR,
                message = "Foreground service start denied by system",
                detail = "api=${Build.VERSION.SDK_INT}",
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceActive = true
        ensureChannel(this)

        val notifState = PlaybackDiagnostics.inspectNotificationState(this)
        PlaybackDiagnostics.record(
            category = DiagCategory.SERVICE,
            message = "onCreate",
            detail = "appNotif=${notifState.appNotificationsEnabled} chExists=${notifState.channelExists} chImp=${notifState.channelImportance}",
        )

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notif_channel_playback)
            .setNotificationId(NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notif_music)
            }
        setMediaNotificationProvider(notificationProvider)
        setListener(serviceListener)

        val controller = PlaybackController.get(applicationContext)
        val activityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val session = runCatching {
            MediaSession.Builder(this, controller.engine.sessionPlayer)
                .setId(SESSION_ID)
                .setSessionActivity(activityIntent)
                .build()
        }.onFailure { err ->
            PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to build MediaSession", err)
        }.getOrNull()

        if (session != null) {
            mediaSession = session
            if (!isSessionAdded(session)) {
                addSession(session)
            }
            PlaybackDiagnostics.record(
                category = DiagCategory.SESSION,
                message = "MediaSession created and added",
                detail = "id=$SESSION_ID mediaItems=${session.player.mediaItemCount}",
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: "<none>"
        PlaybackDiagnostics.record(
            category = DiagCategory.SERVICE,
            message = "onStartCommand",
            detail = "action=$action startId=$startId",
        )
        return runCatching {
            super.onStartCommand(intent, flags, startId)
        }.onFailure { err ->
            PlaybackDiagnostics.recordError(
                DiagCategory.ERROR,
                "onStartCommand failed",
                err,
            )
        }.getOrDefault(START_NOT_STICKY)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        PlaybackDiagnostics.record(
            category = DiagCategory.SESSION,
            message = "onGetSession",
            detail = "pkg=${controllerInfo.packageName} hasSession=${mediaSession != null}",
        )
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        val ongoing = runCatching { isPlaybackOngoing }.getOrDefault(false)
        PlaybackDiagnostics.record(
            category = DiagCategory.SERVICE,
            message = "onTaskRemoved",
            detail = "ongoing=$ongoing playWhenReady=${player?.playWhenReady} items=${player?.mediaItemCount}",
        )
        // Delegate to Media3's contract: pauses all players & stops self unless ongoing playback is active.
        if (!ongoing || player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            pauseAllPlayersAndStopSelf()
        } else {
            super.onTaskRemoved(rootIntent)
        }
    }

    override fun onDestroy() {
        PlaybackDiagnostics.record(
            category = DiagCategory.SERVICE,
            message = "onDestroy",
            detail = "hadSession=${mediaSession != null}",
        )
        isServiceActive = false
        clearListener()
        mediaSession?.let { session ->
            runCatching {
                if (isSessionAdded(session)) {
                    removeSession(session)
                }
            }.onFailure { err ->
                PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to remove MediaSession", err)
            }
            runCatching {
                session.release()
            }.onFailure { err ->
                PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to release MediaSession", err)
            }
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "velour_playback"
        const val NOTIFICATION_ID = 1001
        const val SESSION_ID = "velour_main_session"

        @Volatile
        var isServiceActive: Boolean = false
            private set

        @Volatile
        var lastForegroundStartDeniedAtMs: Long = 0L
            private set

        /**
         * Idempotently creates the low-importance playback controls notification channel on API 26+.
         * Safe to call from Activity, Service, or Application initialization.
         */
        fun ensureChannel(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
            return runCatching {
                val existing = manager.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val name = context.getString(R.string.notif_channel_playback)
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        name,
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        setShowBadge(false)
                        enableLights(false)
                        enableVibration(false)
                        setSound(null, null)
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    }
                    manager.createNotificationChannel(channel)
                    PlaybackDiagnostics.record(
                        category = DiagCategory.NOTIF,
                        message = "Created playback notification channel",
                        detail = "id=$CHANNEL_ID imp=${NotificationManager.IMPORTANCE_LOW}",
                    )
                }
                true
            }.onFailure { err ->
                PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to ensure notification channel", err)
            }.getOrDefault(false)
        }
    }
}

