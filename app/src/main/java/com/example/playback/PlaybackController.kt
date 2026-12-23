package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.MusicSyncEngine
import com.example.data.SessionState
import com.example.data.Track
import com.example.data.VelourDatabase
import com.example.data.VelourPreferences
import com.example.ui.components.ArtworkCache
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Application-scoped singleton owning AudioEngine, AudioEffectsEngine,
 * MusicSyncEngine, VelourPreferences, VelourDatabase, and the Media3 MediaController
 * connection to [VelourPlaybackService] so background playback, EQ DSP, notifications,
 * and MediaStore sync survive configuration changes cleanly.
 */
class PlaybackController private constructor(context: Context) {
    val appContext: Context = context.applicationContext
    val prefs: VelourPreferences = VelourPreferences.get(appContext)
    val db: VelourDatabase = VelourDatabase(appContext)
    val syncEngine: MusicSyncEngine = MusicSyncEngine(appContext, db, prefs)
    val effectsEngine: AudioEffectsEngine = AudioEffectsEngine()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val stateLock = Any()
    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()

    @Volatile
    private var trackMap: Map<String, Track> = emptyMap()

    private val _eqConfig = MutableStateFlow(effectsEngine.config)
    val eqConfig: StateFlow<EqualizerConfig> = _eqConfig.asStateFlow()

    private val _eqCapabilities = MutableStateFlow(effectsEngine.capabilities)
    val eqCapabilities: StateFlow<EqCapabilities> = _eqCapabilities.asStateFlow()

    @Volatile
    private var pendingSession: SessionState? = null
    private var sessionSaveJob: Job? = null

    @Volatile
    private var controllerFuture: ListenableFuture<MediaController>? = null

    @Volatile
    private var mediaController: MediaController? = null

    @Volatile
    private var connectingController: Boolean = false

    init {
        VelourPlaybackService.ensureChannel(appContext)
        ioScope.launch {
            runCatching {
                val loadedEq = prefs.loadEqualizerConfig()
                effectsEngine.applyConfig(loadedEq)
                _eqConfig.value = effectsEngine.config
                _eqCapabilities.value = effectsEngine.capabilities
            }.onFailure { err ->
                PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to load EQ config", err)
            }
        }
    }

    val engine: AudioEngine = AudioEngine(
        context = appContext,
        resolveAudioFile = { id -> resolvePlayableFile(id) },
        resolveTrack = { id -> trackMap[id] },
        onSessionSave = { session, immediate -> scheduleSessionSave(session, immediate) },
        onProgressSave = { id, pos ->
            synchronized(stateLock) {
                val current = trackMap[id]
                if (current != null) {
                    val updated = current.copy(lastPosition = pos)
                    val nextMap = trackMap.toMutableMap()
                    nextMap[id] = updated
                    trackMap = nextMap
                }
            }
            ioScope.launch {
                runCatching { db.patchPosition(id, pos) }
                    .onFailure { err ->
                        PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to persist progress", err)
                    }
            }
        },
        onPlayed = { id ->
            val now = System.currentTimeMillis()
            var countToSave = 0
            synchronized(stateLock) {
                val nextList = _tracks.value.map {
                    if (it.id == id) {
                        countToSave = it.playCount + 1
                        it.copy(playCount = countToSave, lastPlayed = now, lastPosition = 0.0)
                    } else it
                }
                trackMap = nextList.associateBy { it.id }
                _tracks.value = nextList
            }
            val finalCount = countToSave
            ioScope.launch {
                runCatching { db.patchPlayed(id, finalCount, now) }
                    .onFailure { err ->
                        PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to persist play count", err)
                    }
            }
        },
        onStateChangedForNotification = { hasTrack, isPlaying ->
            syncEqSnapshots()
            if (hasTrack || isPlaying) {
                ensureServiceConnected()
            }
        },
        onAudioSessionAttached = { syncEqSnapshots() },
        effectsEngine = effectsEngine,
    )

    /**
     * Binds a Media3 [MediaController] to [VelourPlaybackService] via [SessionToken].
     * This is the official Media3 mechanism that starts the MediaSessionService safely and lets
     * MediaNotificationManager manage foreground promotion and notifications without sending
     * bare startForegroundService() intents.
     */
    fun ensureServiceConnected() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { ensureServiceConnected() }
            return
        }
        val existing = mediaController
        if (existing != null && existing.isConnected) {
            return
        }
        if (connectingController) {
            return
        }
        VelourPlaybackService.ensureChannel(appContext)
        connectingController = true
        runCatching {
            val token = SessionToken(
                appContext,
                ComponentName(appContext, VelourPlaybackService::class.java),
            )
            val future = MediaController.Builder(appContext, token)
                .setListener(object : MediaController.Listener {
                    override fun onDisconnected(controller: MediaController) {
                        if (mediaController === controller) {
                            mediaController = null
                        }
                        controllerFuture = null
                        connectingController = false
                        PlaybackDiagnostics.record(
                            category = DiagCategory.SESSION,
                            message = "MediaController disconnected",
                        )
                    }
                })
                .buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    connectingController = false
                    runCatching {
                        val mc = future.get()
                        mediaController = mc
                        PlaybackDiagnostics.record(
                            category = DiagCategory.SESSION,
                            message = "MediaController connected",
                            detail = "connected=${mc.isConnected}",
                        )
                    }.onFailure { err ->
                        controllerFuture = null
                        mediaController = null
                        PlaybackDiagnostics.recordError(
                            DiagCategory.ERROR,
                            "MediaController connection failed",
                            err,
                        )
                    }
                },
                ContextCompat.getMainExecutor(appContext),
            )
        }.onFailure { err ->
            connectingController = false
            controllerFuture = null
            PlaybackDiagnostics.recordError(
                DiagCategory.ERROR,
                "Unable to initiate MediaController connection",
                err,
            )
        }
    }

    fun isServiceControllerConnected(): Boolean = mediaController?.isConnected == true

    private fun syncEqSnapshots() {
        _eqCapabilities.value = effectsEngine.capabilities
        if (effectsEngine.config != _eqConfig.value) {
            _eqConfig.value = effectsEngine.config
        }
    }

    private fun scheduleSessionSave(session: SessionState, immediate: Boolean) {
        pendingSession = session
        sessionSaveJob?.cancel()
        sessionSaveJob = ioScope.launch {
            if (!immediate) delay(250L)
            val snapshot = pendingSession ?: return@launch
            pendingSession = null
            runCatching { db.saveSession(snapshot) }
                .onFailure { err ->
                    PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to save session", err)
                }
        }
    }

    fun flushPendingSession() {
        val snapshot = pendingSession ?: return
        pendingSession = null
        sessionSaveJob?.cancel()
        ioScope.launch {
            runCatching { db.saveSession(snapshot) }
                .onFailure { err ->
                    PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to flush session", err)
                }
        }
    }

    private fun resolvePlayableFile(id: String): File {
        val privateFile = db.audioFileFor(id)
        if (privateFile.exists() && privateFile.length() > 0L) return privateFile
        val track = trackMap[id]
        val sourcePath = track?.sourcePath
        if (!sourcePath.isNullOrBlank() && !sourcePath.startsWith("content://")) {
            val sourceFile = File(sourcePath)
            if (sourceFile.exists() && sourceFile.length() > 0L) {
                return sourceFile
            }
        }
        return privateFile
    }

    fun updateEqConfig(transform: (EqualizerConfig) -> EqualizerConfig) {
        val next = transform(_eqConfig.value)
        _eqConfig.value = next
        effectsEngine.applyConfig(next)
        _eqCapabilities.value = effectsEngine.capabilities
        ioScope.launch {
            runCatching { prefs.saveEqualizerConfig(next) }
                .onFailure { err ->
                    PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to save EQ config", err)
                }
        }
    }

    fun setTracks(list: List<Track>) {
        synchronized(stateLock) {
            trackMap = list.associateBy { it.id }
            _tracks.value = list
        }
    }

    fun currentTrack(): Track? {
        val id = engine.playback.value.trackId ?: return null
        return trackMap[id]
    }

    fun invalidateArtCache() {
        ArtworkCache.clear()
    }

    companion object {
        @Volatile
        private var instance: PlaybackController? = null

        fun get(context: Context): PlaybackController =
            instance ?: synchronized(this) {
                instance ?: PlaybackController(context.applicationContext).also { instance = it }
            }
    }
}

