package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.MusicSyncEngine
import com.example.data.Track
import com.example.data.VelourDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Application-scoped singleton that owns AudioEngine, AudioEffectsEngine,
 * MusicSyncEngine, and VelourDatabase so background playback, EQ processing,
 * notifications, and MediaStore sync stay independent of Activity lifecycle.
 */
class PlaybackController private constructor(context: Context) {
    val appContext: Context = context.applicationContext
    val db: VelourDatabase = VelourDatabase(appContext)
    val syncEngine: MusicSyncEngine = MusicSyncEngine(appContext, db)
    val effectsEngine: AudioEffectsEngine = AudioEffectsEngine(db.loadEqualizerConfig())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()

    @Volatile
    private var trackMap: Map<String, Track> = emptyMap()

    private val _eqConfig = MutableStateFlow(effectsEngine.config)
    val eqConfig: StateFlow<EqualizerConfig> = _eqConfig.asStateFlow()

    private val _eqCapabilities = MutableStateFlow(effectsEngine.capabilities)
    val eqCapabilities: StateFlow<EqCapabilities> = _eqCapabilities.asStateFlow()

    @Volatile
    private var cachedArtPath: String? = null
    @Volatile
    private var cachedArtBitmap: Bitmap? = null

    val engine: AudioEngine = AudioEngine(
        context = appContext,
        resolveAudioFile = { id -> resolvePlayableFile(id) },
        resolveTrack = { id -> trackMap[id] },
        resolveArtBitmap = { path -> loadNotificationArt(path) },
        onSessionSave = { session -> db.saveSession(session) },
        onProgressSave = { id, pos ->
            val current = trackMap[id]
            if (current != null) {
                val updated = current.copy(lastPosition = pos)
                val nextMap = trackMap.toMutableMap()
                nextMap[id] = updated
                trackMap = nextMap
            }
            ioScope.launch { runCatching { db.patchPosition(id, pos) } }
        },
        onPlayed = { id ->
            val now = System.currentTimeMillis()
            var nextCount = 0
            val nextList = _tracks.value.map {
                if (it.id == id) {
                    nextCount = it.playCount + 1
                    it.copy(playCount = nextCount, lastPlayed = now, lastPosition = 0.0)
                } else it
            }
            trackMap = nextList.associateBy { it.id }
            _tracks.value = nextList
            val countToSave = nextCount
            ioScope.launch { runCatching { db.patchPlayed(id, countToSave, now) } }
        },
        onStateChangedForNotification = { hasTrack, isPlaying ->
            // Keep UI capabilities updated whenever an audio session attaches
            _eqCapabilities.value = effectsEngine.capabilities
            if (effectsEngine.config != _eqConfig.value) {
                _eqConfig.value = effectsEngine.config
            }
            VelourPlaybackService.sync(appContext, hasTrack, isPlaying)
        },
        effectsEngine = effectsEngine,
    )

    private fun resolvePlayableFile(id: String): File {
        val privateFile = db.audioFileFor(id)
        if (privateFile.exists() && privateFile.length() > 0L) return privateFile
        val track = trackMap[id]
        val sourceFile = track?.sourcePath?.let { File(it) }
        if (sourceFile != null && sourceFile.exists() && sourceFile.length() > 0L) {
            return sourceFile
        }
        return privateFile
    }

    fun updateEqConfig(transform: (EqualizerConfig) -> EqualizerConfig) {
        val next = transform(_eqConfig.value)
        _eqConfig.value = next
        effectsEngine.applyConfig(next)
        _eqCapabilities.value = effectsEngine.capabilities
        ioScope.launch { db.saveEqualizerConfig(next) }
    }

    fun setTracks(list: List<Track>) {
        trackMap = list.associateBy { it.id }
        _tracks.value = list
    }

    fun currentTrack(): Track? {
        val id = engine.playback.value.trackId ?: return null
        return trackMap[id]
    }

    fun currentArtBitmap(): Bitmap? = loadNotificationArt(currentTrack()?.artPath)

    private fun loadNotificationArt(path: String?): Bitmap? {
        if (path.isNullOrBlank()) {
            cachedArtPath = null
            cachedArtBitmap = null
            return null
        }
        if (path == cachedArtPath && cachedArtBitmap != null && !cachedArtBitmap!!.isRecycled) {
            return cachedArtBitmap
        }
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val maxDim = 256
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxDim && bounds.outHeight / (sample * 2) >= maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = BitmapFactory.decodeFile(path, opts)
            cachedArtPath = path
            cachedArtBitmap = bmp
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    fun invalidateArtCache() {
        cachedArtPath = null
        cachedArtBitmap = null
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
