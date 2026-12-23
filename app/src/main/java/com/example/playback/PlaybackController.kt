package com.example.playback

import android.content.Context
import com.example.data.MusicSyncEngine
import com.example.data.SessionState
import com.example.data.Track
import com.example.data.VelourDatabase
import com.example.data.VelourPreferences
import com.example.ui.components.ArtworkCache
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
 * MusicSyncEngine, VelourPreferences, and VelourDatabase so background playback,
 * EQ DSP, notifications, and MediaStore sync survive configuration changes cleanly.
 */
class PlaybackController private constructor(context: Context) {
    val appContext: Context = context.applicationContext
    val prefs: VelourPreferences = VelourPreferences.get(appContext)
    val db: VelourDatabase = VelourDatabase(appContext)
    val syncEngine: MusicSyncEngine = MusicSyncEngine(appContext, db, prefs)
    val effectsEngine: AudioEffectsEngine = AudioEffectsEngine()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

    init {
        ioScope.launch {
            val loadedEq = prefs.loadEqualizerConfig()
            effectsEngine.applyConfig(loadedEq)
            _eqConfig.value = effectsEngine.config
            _eqCapabilities.value = effectsEngine.capabilities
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
            ioScope.launch { runCatching { db.patchPosition(id, pos) } }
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
            ioScope.launch { runCatching { db.patchPlayed(id, finalCount, now) } }
        },
        onStateChangedForNotification = { hasTrack, isPlaying ->
            syncEqSnapshots()
            VelourPlaybackService.sync(appContext, hasTrack, isPlaying)
        },
        onAudioSessionAttached = { syncEqSnapshots() },
        effectsEngine = effectsEngine,
    )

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
        }
    }

    fun flushPendingSession() {
        val snapshot = pendingSession ?: return
        pendingSession = null
        sessionSaveJob?.cancel()
        ioScope.launch { runCatching { db.saveSession(snapshot) } }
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
        ioScope.launch { prefs.saveEqualizerConfig(next) }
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
