package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.test.core.app.ApplicationProvider
import com.example.data.RepeatMode
import com.example.data.SessionState
import com.example.data.Track
import com.example.permissions.PermissionManager
import com.example.playback.AudioEngine
import com.example.playback.DiagCategory
import com.example.playback.PlaybackController
import com.example.playback.PlaybackDiagnostics
import com.example.playback.VelourPlaybackService
import com.google.common.collect.ImmutableList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VelourServiceAndNotificationTest {

    private lateinit var app: Application
    private lateinit var notificationManager: NotificationManager
    private lateinit var tempAudioFile: File

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        PlaybackDiagnostics.clearForTest()
        tempAudioFile = File(app.cacheDir, "test_tone.mp3").apply {
            writeBytes(ByteArray(256) { 0x11 })
        }
    }

    @After
    fun tearDown() {
        if (tempAudioFile.exists()) {
            tempAudioFile.delete()
        }
        PlaybackDiagnostics.clearForTest()
    }

    @Test
    fun ensureChannel_createsLowImportanceSilentChannelAndIsIdempotent() {
        assertTrue(VelourPlaybackService.ensureChannel(app))
        val channel = notificationManager.getNotificationChannel(VelourPlaybackService.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel!!.importance)
        assertFalse(channel.canShowBadge())
        assertFalse(channel.shouldVibrate())
        assertEquals(Notification.VISIBILITY_PUBLIC, channel.lockscreenVisibility)

        // Calling ensureChannel again must preserve user-modified importance (IMPORTANCE_NONE)
        val blocked = NotificationChannel(
            VelourPlaybackService.CHANNEL_ID,
            "Playback controls",
            NotificationManager.IMPORTANCE_NONE,
        )
        notificationManager.createNotificationChannel(blocked)
        assertTrue(VelourPlaybackService.ensureChannel(app))
        val after = notificationManager.getNotificationChannel(VelourPlaybackService.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_NONE, after!!.importance)
    }

    @Test
    fun permissionDiagnostics_detectsRuntimeExemptionAndBlockedChannel() {
        VelourPlaybackService.ensureChannel(app)
        val shadowApp = shadowOf(app)
        val shadowNotif = shadowOf(notificationManager)

        // Case 1: Granted + enabled + channel active
        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowNotif.setNotificationsEnabled(true)
        var snap = PermissionManager.snapshot(app)
        assertTrue(snap.notificationsGranted)
        assertTrue(snap.appNotificationsEnabled)
        assertTrue(snap.playbackChannelExists)
        assertFalse(snap.playbackChannelBlocked)
        assertTrue(snap.mediaControlsLikelyVisible)

        // Case 2: POST_NOTIFICATIONS denied on API 33+, channel still open -> MediaSession exempt
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        snap = PermissionManager.snapshot(app)
        assertFalse(snap.notificationsGranted)
        assertTrue(snap.mediaControlsLikelyVisible)

        // Case 3: App notifications disabled -> media controls blocked
        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowNotif.setNotificationsEnabled(false)
        snap = PermissionManager.snapshot(app)
        assertFalse(snap.notificationsGranted)
        assertFalse(snap.appNotificationsEnabled)
        assertFalse(snap.mediaControlsLikelyVisible)

        // Case 4: Playback channel blocked (IMPORTANCE_NONE) -> detected accurately
        shadowNotif.setNotificationsEnabled(true)
        notificationManager.createNotificationChannel(
            NotificationChannel(
                VelourPlaybackService.CHANNEL_ID,
                "Playback controls",
                NotificationManager.IMPORTANCE_NONE,
            ),
        )
        snap = PermissionManager.snapshot(app)
        assertFalse(snap.notificationsGranted)
        assertTrue(snap.playbackChannelBlocked)
        assertFalse(snap.mediaControlsLikelyVisible)
    }

    @Test
    fun diagnostics_recordsEventsRedactsPathsAndExportsReport() {
        VelourPlaybackService.ensureChannel(app)
        PlaybackDiagnostics.recordError(
            category = DiagCategory.ERROR,
            message = "Simulated open failure",
            error = IllegalStateException("Cannot open /storage/emulated/0/Music/secret_song.mp3"),
        )
        val report = PlaybackDiagnostics.exportReport(app)
        assertTrue(report.contains("Whisper Playback Diagnostics"))
        assertTrue(report.contains(VelourPlaybackService.CHANNEL_ID))
        assertTrue(report.contains("Simulated open failure"))
        assertFalse("Path must be redacted from diagnostics", report.contains("secret_song.mp3"))
    }

    @Test
    fun serviceLifecycle_createBareStartDestroyAndRecreateWithoutReleasingSharedPlayer() {
        val controller = PlaybackController.get(app)
        val initialEnginePlayer = controller.engine.sessionPlayer
        assertNotNull(initialEnginePlayer)

        val serviceCtrl = Robolectric.buildService(VelourPlaybackService::class.java).create()
        val service = serviceCtrl.get()
        assertTrue(VelourPlaybackService.isServiceActive)
        assertTrue(service.sessions.isNotEmpty())
        assertEquals(VelourPlaybackService.SESSION_ID, service.sessions.first().id)

        // Verify bare intent does not crash service (legacy bug guard)
        service.onStartCommand(Intent(app, VelourPlaybackService::class.java), 0, 1)

        // Idle onTaskRemoved must execute safely without crashing
        service.onTaskRemoved(Intent(Intent.ACTION_MAIN))

        // Destroy must release MediaSession but keep PlaybackController's shared player alive
        serviceCtrl.destroy()
        assertFalse(VelourPlaybackService.isServiceActive)
        assertTrue(service.sessions.isEmpty())
        assertNotNull(controller.engine.sessionPlayer)

        // Service recreation attaches cleanly
        val recreatedCtrl = Robolectric.buildService(VelourPlaybackService::class.java).create()
        val recreated = recreatedCtrl.get()
        assertTrue(VelourPlaybackService.isServiceActive)
        assertEquals(1, recreated.sessions.size)
        recreatedCtrl.destroy()
        assertFalse(VelourPlaybackService.isServiceActive)
    }

    @Test
    fun notificationProvider_buildsMediaNotificationWithMetadataActionsAndMissingArtwork() {
        VelourPlaybackService.ensureChannel(app)
        val icon = ContextCompat.getDrawable(app, R.drawable.ic_notif_music)
        assertNotNull("ic_notif_music drawable must resolve cleanly", icon)

        val fakeItem = MediaItem.Builder()
            .setMediaId("track-1")
            .setUri(Uri.fromFile(tempAudioFile))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Midnight City")
                    .setArtist("Velour Ensemble")
                    .setAlbumTitle("Night Drive")
                    .setArtworkUri(Uri.fromFile(File(app.cacheDir, "does_not_exist.jpg")))
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build(),
            )
            .build()

        val testPlayer = object : SimpleBasePlayer(Looper.getMainLooper()) {
            override fun getState(): State = State.Builder()
                .setAvailableCommands(
                    Player.Commands.Builder()
                        .add(Player.COMMAND_PLAY_PAUSE)
                        .add(Player.COMMAND_SEEK_TO_NEXT)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                        .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                        .add(Player.COMMAND_GET_METADATA)
                        .add(Player.COMMAND_GET_TIMELINE)
                        .build(),
                )
                .setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(Player.STATE_READY)
                .setPlaylist(
                    listOf(
                        MediaItemData.Builder("track-1")
                            .setMediaItem(fakeItem)
                            .setDurationUs(180_000_000L)
                            .build(),
                    ),
                )
                .setCurrentMediaItemIndex(0)
                .build()
        }

        val session = MediaSession.Builder(app, testPlayer)
            .setId("notif_test_session")
            .build()
        try {
            val provider = DefaultMediaNotificationProvider.Builder(app)
                .setChannelId(VelourPlaybackService.CHANNEL_ID)
                .setChannelName(R.string.notif_channel_playback)
                .setNotificationId(VelourPlaybackService.NOTIFICATION_ID)
                .build()
                .apply {
                    setSmallIcon(R.drawable.ic_notif_music)
                }

            val mediaNotif: MediaNotification = provider.createNotification(
                session,
                ImmutableList.of<CommandButton>(),
                object : MediaNotification.ActionFactory {
                    override fun createMediaAction(
                        mediaSession: MediaSession,
                        icon: androidx.core.graphics.drawable.IconCompat,
                        title: CharSequence,
                        command: Int,
                    ) = androidx.core.app.NotificationCompat.Action.Builder(icon, title, null).build()

                    override fun createMediaActionPendingIntent(
                        mediaSession: MediaSession,
                        command: Int,
                    ) = android.app.PendingIntent.getBroadcast(
                        app,
                        command,
                        Intent("test.action.$command"),
                        android.app.PendingIntent.FLAG_IMMUTABLE,
                    )

                    override fun createCustomAction(
                        mediaSession: MediaSession,
                        icon: androidx.core.graphics.drawable.IconCompat,
                        title: CharSequence,
                        customAction: String,
                        extras: android.os.Bundle,
                    ) = androidx.core.app.NotificationCompat.Action.Builder(icon, title, null).build()

                    override fun createCustomActionFromCustomCommandButton(
                        mediaSession: MediaSession,
                        customCommandButton: CommandButton,
                    ) = androidx.core.app.NotificationCompat.Action.Builder(
                        R.drawable.ic_notif_music,
                        customCommandButton.displayName,
                        null,
                    ).build()
                },
                object : MediaNotification.Provider.Callback {
                    override fun onNotificationChanged(notification: MediaNotification) {}
                },
            )

            assertEquals(VelourPlaybackService.NOTIFICATION_ID, mediaNotif.notificationId)
            val built = mediaNotif.notification
            assertEquals(VelourPlaybackService.CHANNEL_ID, built.channelId)
            assertEquals("Midnight City", built.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
            assertEquals("Velour Ensemble", built.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
            assertNotNull(built.actions)
            assertTrue("Expected transport actions in notification", built.actions.size >= 2)
        } finally {
            session.release()
            testPlayer.release()
        }
    }

    @Test
    fun audioEngine_sessionPlayerCommandsAreConsistentAndEventDriven() {
        val stateChanges = AtomicInteger(0)
        val tracks = mapOf(
            "t1" to Track(
                id = "t1",
                title = "Track One",
                artist = "Artist A",
                album = "Album A",
                folder = "Music",
                duration = 120.0,
                trackNo = 1,
                mime = "audio/mpeg",
                addedAt = 1L,
                playCount = 0,
                lastPlayed = 0L,
                lastPosition = 0.0,
                favorite = false,
                origin = "file",
                artPath = null,
                sourcePath = tempAudioFile.absolutePath,
                sizeBytes = 256L,
            ),
            "t2" to Track(
                id = "t2",
                title = "Track Two",
                artist = "Artist B",
                album = "Album B",
                folder = "Music",
                duration = 150.0,
                trackNo = 2,
                mime = "audio/mpeg",
                addedAt = 2L,
                playCount = 0,
                lastPlayed = 0L,
                lastPosition = 0.0,
                favorite = false,
                origin = "file",
                artPath = null,
                sourcePath = tempAudioFile.absolutePath,
                sizeBytes = 256L,
            ),
        )

        val engine = AudioEngine(
            context = app,
            resolveAudioFile = { tempAudioFile },
            resolveTrack = { tracks[it] },
            onSessionSave = { _: SessionState, _: Boolean -> },
            onProgressSave = { _, _ -> },
            onPlayed = { _ -> },
            onStateChangedForNotification = { _, _ -> stateChanges.incrementAndGet() },
        )

        try {
            val sp = engine.sessionPlayer
            assertTrue(sp.isCommandAvailable(Player.COMMAND_STOP))
            assertTrue(sp.isCommandAvailable(Player.COMMAND_GET_METADATA))

            engine.playQueue(listOf("t1", "t2"), startIndex = 0, nextShuffle = false)
            assertEquals("t1", engine.playback.value.trackId)
            assertTrue(engine.playback.value.playing)
            assertEquals(1, stateChanges.get())

            // Non-notification parameter changes must not spam callback
            engine.setSpeed(1.25f)
            engine.setRepeat(RepeatMode.ALL)
            assertEquals(1, stateChanges.get())

            // setPlayWhenReady(false) routes cleanly through AudioEngine.pause()
            sp.playWhenReady = false
            assertFalse(engine.playback.value.playing)
            assertEquals(2, stateChanges.get())

            // setPlayWhenReady(true) routes cleanly through AudioEngine.playOrResume()
            sp.playWhenReady = true
            assertTrue(engine.playback.value.playing)
            assertEquals(3, stateChanges.get())

            // seekToNext / seekToPrevious / seekTo / stop
            sp.seekToNext()
            assertEquals("t2", engine.playback.value.trackId)
            sp.seekTo(5_000L)
            assertTrue(engine.progressSec.value >= 5.0)
            sp.seekToDefaultPosition()
            assertEquals(0.0, engine.progressSec.value, 0.01)
            sp.seekToPrevious()
            assertEquals("t1", engine.playback.value.trackId)

            sp.stop()
            assertEquals(null, engine.playback.value.trackId)
            assertFalse(engine.playback.value.playing)
        } finally {
            engine.release()
        }

        // Accessing sessionPlayer after release creates a fresh non-stale wrapper
        val recovered = engine.sessionPlayer
        assertNotNull(recovered)
        engine.release()
    }

    @Test
    fun audioEngine_missingAudioFileFailsGracefullyWithoutCrash() {
        val missing = File(app.cacheDir, "nonexistent_track_xyz.mp3")
        val track = Track(
            id = "missing",
            title = "Missing Song",
            artist = "Unknown",
            album = "Unknown",
            folder = "Music",
            duration = 60.0,
            trackNo = null,
            mime = "audio/mpeg",
            addedAt = 1L,
            playCount = 0,
            lastPlayed = 0L,
            lastPosition = 0.0,
            favorite = false,
            origin = "file",
            artPath = null,
            sourcePath = missing.absolutePath,
            sizeBytes = 0L,
        )
        val engine = AudioEngine(
            context = app,
            resolveAudioFile = { missing },
            resolveTrack = { track },
            onSessionSave = { _, _ -> },
            onProgressSave = { _, _ -> },
            onPlayed = { _ -> },
            onStateChangedForNotification = { _, _ -> },
        )
        try {
            engine.playQueue(listOf("missing"), startIndex = 0, nextShuffle = false)
            assertFalse(engine.playback.value.playing)
            assertNotNull(engine.playback.value.error)
        } finally {
            engine.release()
        }
    }
}
