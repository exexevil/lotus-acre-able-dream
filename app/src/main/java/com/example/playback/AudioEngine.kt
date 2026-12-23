package com.example.playback

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.example.data.PlaybackState
import com.example.data.RepeatMode
import com.example.data.SessionState
import com.example.data.Track
import com.example.data.adjustIndexAfterMove
import com.example.data.shuffleAfter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Media3 ExoPlayer-backed playback engine featuring:
 * - Authoritative logical queue with O(1) 2-item sliding window [current, next?] for sample-accurate gapless playback
 * - Incremental next-item sync when queue mutates (no interruption to active track)
 * - Optional smooth boundary fade transitions (0ms = pure gapless, 500..3000ms)
 * - Hardware audio-session DSP attachment (Equalizer, BassBoost, Virtualizer, LoudnessEnhancer)
 * - Built-in Media3 audio focus, noisy headphone unplug pause, and partial wake-lock handling
 * - ForwardingPlayer bridge for MediaSessionService lock-screen / Bluetooth transport commands
 */
@OptIn(UnstableApi::class)
class AudioEngine(
    private val context: Context,
    private val resolveAudioFile: (String) -> File,
    private val resolveTrack: (String) -> Track?,
    private val onSessionSave: (SessionState, Boolean) -> Unit,
    private val onProgressSave: (String, Double) -> Unit,
    private val onPlayed: (String) -> Unit,
    private val onStateChangedForNotification: (hasTrack: Boolean, isPlaying: Boolean) -> Unit,
    private val onAudioSessionAttached: () -> Unit = {},
    val effectsEngine: AudioEffectsEngine = AudioEffectsEngine(),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var exoInstance: ExoPlayer? = null
    private var sessionPlayerInstance: Player? = null
    private var progressJob: Job? = null

    private var queueIds: MutableList<String> = mutableListOf()
    private var index = 0
    private var shuffle = false
    private var repeat = RepeatMode.OFF
    private var speed = 1f
    private var crossfadeMs = 0
    private var playing = false
    private var preparing = false
    private var error: String? = null
    private var pendingSeekSec: Double? = null
    private var countedId: String? = null
    private var lastSavedAt = 0L
    private var consecutiveErrors = 0
    private var fadeInUntilMs = 0L
    private var suppressPlayerEvents = false
    private var lastNotifiedHasTrack: Boolean? = null
    private var lastNotifiedIsPlaying: Boolean? = null

    private val _playback = MutableStateFlow(PlaybackState())
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()

    private val _progressSec = MutableStateFlow(0.0)
    val progressSec: StateFlow<Double> = _progressSec.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        exoInstance?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                addListener(playerListener)
                addAnalyticsListener(analyticsListener)
                exoInstance = this
                PlaybackDiagnostics.record(DiagCategory.PLAYER, "ExoPlayer created")
            }
    }

    val sessionPlayer: Player
        get() {
            sessionPlayerInstance?.let { existing ->
                if (exoInstance != null) return existing
            }
            val backing = ensurePlayer()
            val wrapper = object : ForwardingPlayer(backing) {
                override fun getAvailableCommands(): Player.Commands {
                    val builder = super.getAvailableCommands().buildUpon()
                        .add(Player.COMMAND_PLAY_PAUSE)
                        .add(Player.COMMAND_PREPARE)
                        .add(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)
                        .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_TO_NEXT)
                        .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .add(Player.COMMAND_STOP)
                        .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                        .add(Player.COMMAND_GET_METADATA)
                    return builder.build()
                }

                override fun isCommandAvailable(command: Int): Boolean = when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> hasNextTrack()
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> queueIds.isNotEmpty()
                    Player.COMMAND_PLAY_PAUSE -> queueIds.isNotEmpty()
                    Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM -> queueIds.isNotEmpty()
                    Player.COMMAND_STOP -> true
                    Player.COMMAND_PREPARE -> true
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA -> true
                    else -> super.isCommandAvailable(command)
                }

                override fun prepare() {
                    if (queueIds.isNotEmpty() &&
                        (backing.playbackState == Player.STATE_IDLE || backing.mediaItemCount == 0)
                    ) {
                        loadCurrent(autoplay = false)
                    } else {
                        super.prepare()
                    }
                }

                override fun setPlayWhenReady(playWhenReady: Boolean) {
                    if (playWhenReady) {
                        playOrResume()
                    } else {
                        this@AudioEngine.pause()
                    }
                }

                override fun seekToNext() { next() }
                override fun seekToNextMediaItem() { next() }
                override fun seekToPrevious() { previous() }
                override fun seekToPreviousMediaItem() { previous() }
                override fun play() { playOrResume() }
                override fun pause() { this@AudioEngine.pause() }
                override fun stop() { clear() }
                override fun seekTo(positionMs: Long) { seek(positionMs / 1000.0) }
                override fun seekToDefaultPosition() { seek(0.0) }
                override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
                    if (mediaItemIndex == super.getCurrentMediaItemIndex()) {
                        seek(positionMs / 1000.0)
                    } else {
                        val safeMs = positionMs.coerceAtLeast(0L)
                        seek(safeMs / 1000.0)
                    }
                }
            }
            sessionPlayerInstance = wrapper
            return wrapper
        }

    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioSessionIdChanged(
            eventTime: AnalyticsListener.EventTime,
            audioSessionId: Int,
        ) {
            if (audioSessionId > 0) {
                runCatching { effectsEngine.attachToSession(audioSessionId) }
                onAudioSessionAttached()
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (suppressPlayerEvents) return
            val player = exoInstance ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    preparing = true
                    emit(persistSession = false)
                }
                Player.STATE_READY -> {
                    preparing = false
                    if (player.playWhenReady) {
                        consecutiveErrors = 0
                    }
                    playing = player.playWhenReady
                    if (playing) startProgressTicker() else progressJob?.cancel()
                    emit(persistSession = false)
                }
                Player.STATE_ENDED -> {
                    preparing = false
                    playing = false
                    progressJob?.cancel()
                    player.volume = 1f
                    queueIds.getOrNull(index)?.let { onProgressSave(it, 0.0) }
                    _progressSec.value = 0.0
                    emit(persistSession = true)
                }
                Player.STATE_IDLE -> {
                    preparing = false
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (suppressPlayerEvents) return
            val player = exoInstance ?: return
            if (player.playbackState == Player.STATE_READY) {
                playing = isPlaying
                if (isPlaying) {
                    consecutiveErrors = 0
                    startProgressTicker()
                } else {
                    progressJob?.cancel()
                    player.volume = 1f
                    val sec = (player.currentPosition.coerceAtLeast(0L)) / 1000.0
                    _progressSec.value = sec
                    queueIds.getOrNull(index)?.let { onProgressSave(it, sec) }
                }
                emit(persistSession = !isPlaying)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (suppressPlayerEvents) return
            val player = exoInstance ?: return
            when (reason) {
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> {
                    val finishedId = queueIds.getOrNull(index)
                    if (finishedId != null) onProgressSave(finishedId, 0.0)

                    val advancedIdx = nextTrackIndex()
                    if (advancedIdx != null) {
                        index = advancedIdx
                    }
                    while (player.mediaItemCount > 1 && player.currentMediaItemIndex > 0) {
                        player.removeMediaItem(0)
                    }
                    _progressSec.value = 0.0
                    countedId = null
                    queueIds.getOrNull(index)?.let { currentId ->
                        countedId = currentId
                        onPlayed(currentId)
                    }
                    syncUpcomingWindowItem()
                    if (crossfadeMs > 0) {
                        val fadeInDur = (crossfadeMs / 2L).coerceIn(180L, 700L)
                        fadeInUntilMs = System.currentTimeMillis() + fadeInDur
                        player.volume = 0.12f
                    } else {
                        fadeInUntilMs = 0L
                        player.volume = 1f
                    }
                    emit(persistSession = true)
                }
                Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> {
                    _progressSec.value = 0.0
                    queueIds.getOrNull(index)?.let { onProgressSave(it, 0.0) }
                    emit(persistSession = false)
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (suppressPlayerEvents) return
            consecutiveErrors += 1
            preparing = false
            this@AudioEngine.error = "This audio couldn't be played."
            PlaybackDiagnostics.record(
                category = DiagCategory.ERROR,
                message = "Player error encountered",
                detail = "code=${error.errorCodeName} consecutive=$consecutiveErrors",
                error = error,
            )
            val nextIdx = nextTrackIndex()
            if (consecutiveErrors < MAX_CONSECUTIVE_ERRORS && nextIdx != null && playing) {
                index = nextIdx
                countedId = null
                loadCurrent(autoplay = true)
            } else {
                playing = false
                progressJob?.cancel()
                exoInstance?.volume = 1f
                emit(persistSession = true)
            }
        }
    }

    private fun nextTrackIndex(): Int? = when {
        queueIds.isEmpty() -> null
        repeat == RepeatMode.ONE -> index.coerceIn(0, queueIds.lastIndex)
        index < queueIds.lastIndex -> index + 1
        repeat == RepeatMode.ALL && queueIds.size > 1 -> 0
        repeat == RepeatMode.ALL -> 0
        else -> null
    }

    private fun hasNextTrack(): Boolean = when {
        queueIds.isEmpty() -> false
        index < queueIds.lastIndex -> true
        repeat == RepeatMode.ALL -> true
        else -> false
    }

    private fun currentPlayback(): PlaybackState = PlaybackState(
        trackId = queueIds.getOrNull(index),
        queueIds = queueIds.toList(),
        index = index,
        shuffle = shuffle,
        repeat = repeat,
        speed = speed,
        playing = playing,
        preparing = preparing,
        error = error,
    )

    private fun persistSession(immediate: Boolean = false) {
        onSessionSave(
            SessionState(
                queueIds = queueIds.toList(),
                index = index,
                position = _progressSec.value,
                shuffle = shuffle,
                repeat = repeat,
                speed = speed,
                wasPlaying = playing,
                currentTrackId = queueIds.getOrNull(index),
            ),
            immediate,
        )
    }

    private fun emit(persistSession: Boolean = true, immediatePersist: Boolean = false) {
        val pb = currentPlayback()
        _playback.value = pb
        if (persistSession) {
            persistSession(immediate = immediatePersist)
        }
        val hasTrack = pb.trackId != null
        if (hasTrack != lastNotifiedHasTrack || pb.playing != lastNotifiedIsPlaying) {
            lastNotifiedHasTrack = hasTrack
            lastNotifiedIsPlaying = pb.playing
            PlaybackDiagnostics.record(
                category = DiagCategory.PLAYER,
                message = "Playback state transition",
                detail = "hasTrack=$hasTrack playing=${pb.playing} preparing=${pb.preparing} queueSize=${pb.queueIds.size}",
            )
            onStateChangedForNotification(hasTrack, pb.playing)
        }
    }

    private fun resolvePlayableUri(id: String): Uri? {
        val file = resolveAudioFile(id)
        if (file.exists() && file.length() > 0L) {
            return Uri.fromFile(file)
        }
        val track = resolveTrack(id)
        val sourcePath = track?.sourcePath
        if (!sourcePath.isNullOrBlank()) {
            if (sourcePath.startsWith("content://")) {
                return Uri.parse(sourcePath)
            }
            val srcFile = File(sourcePath)
            if (srcFile.exists() && srcFile.length() > 0L) {
                return Uri.fromFile(srcFile)
            }
        }
        val mediaId = track?.mediaId
        if (mediaId != null && mediaId > 0L) {
            return ContentUris.withAppendedId(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                mediaId,
            )
        }
        return null
    }

    private fun buildMediaItem(id: String): MediaItem? {
        val uri = resolvePlayableUri(id) ?: return null
        val track = resolveTrack(id)
        val title = track?.title?.takeIf { it.isNotBlank() } ?: "Unknown title"
        val artist = track?.artist?.takeIf { it.isNotBlank() } ?: "Unknown artist"
        val album = track?.album?.takeIf { it.isNotBlank() } ?: "Unknown album"
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setDisplayTitle(title)
            .setArtist(artist)
            .setSubtitle(artist)
            .setAlbumTitle(album)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)

        val artPath = track?.artPath
        if (!artPath.isNullOrBlank()) {
            val artUri = runCatching {
                if (artPath.startsWith("content://")) {
                    Uri.parse(artPath)
                } else {
                    val f = File(artPath)
                    if (f.exists() && f.canRead() && f.length() > 0L) Uri.fromFile(f) else null
                }
            }.getOrNull()
            if (artUri != null) {
                metaBuilder.setArtworkUri(artUri)
            }
        }

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private fun applyExoRepeatMode(player: ExoPlayer) {
        player.repeatMode = when (repeat) {
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF // Handled via 2-item sliding window even for REPEAT_MODE_ALL
        }
    }

    /**
     * Keeps ExoPlayer's upcoming window item (index 1) synchronized with the logical queue
     * without interrupting the currently playing item (index 0).
     */
    private fun syncUpcomingWindowItem() {
        val player = exoInstance ?: return
        if (queueIds.isEmpty()) return
        applyExoRepeatMode(player)

        val upcomingId = if (repeat == RepeatMode.ONE) {
            null
        } else {
            val nextIdx = when {
                index < queueIds.lastIndex -> index + 1
                repeat == RepeatMode.ALL -> 0
                else -> -1
            }
            queueIds.getOrNull(nextIdx)
        }

        val upcomingItem = upcomingId?.let { buildMediaItem(it) }
        val curIdx = player.currentMediaItemIndex.coerceAtLeast(0)
        // Trim any items beyond curIdx + 1
        while (player.mediaItemCount > curIdx + 1) {
            player.removeMediaItem(curIdx + 1)
        }
        if (upcomingItem != null) {
            player.addMediaItem(upcomingItem)
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = exoInstance
                if (player != null && playing) {
                    val posMs = player.currentPosition.coerceAtLeast(0L)
                    val sec = posMs / 1000.0
                    _progressSec.value = sec

                    if (crossfadeMs > 0 && player.playbackState == Player.STATE_READY) {
                        val nowMs = System.currentTimeMillis()
                        val durMs = player.duration
                        val remainingMs = if (durMs > 0L) durMs - posMs else Long.MAX_VALUE
                        val vol = when {
                            repeat != RepeatMode.ONE && hasNextTrack() && remainingMs in 1L..crossfadeMs ->
                                (remainingMs.toFloat() / crossfadeMs.toFloat()).coerceIn(0.08f, 1f)
                            fadeInUntilMs > nowMs -> {
                                val fadeInDur = (crossfadeMs / 2L).coerceIn(180L, 700L).toFloat()
                                val elapsed = fadeInDur - (fadeInUntilMs - nowMs).toFloat()
                                (elapsed / fadeInDur).coerceIn(0.12f, 1f)
                            }
                            else -> 1f
                        }
                        if (kotlin.math.abs(player.volume - vol) > 0.01f) {
                            player.volume = vol
                        }
                    } else if (player.volume < 0.99f) {
                        player.volume = 1f
                    }

                    val id = queueIds.getOrNull(index)
                    val now = System.currentTimeMillis()
                    if (id != null && now - lastSavedAt > 5_000L) {
                        lastSavedAt = now
                        onProgressSave(id, sec)
                        persistSession(immediate = false)
                    }
                }
                delay(120L)
            }
        }
    }

    private fun loadCurrent(autoplay: Boolean) {
        val id = queueIds.getOrNull(index)
        if (id == null) {
            clear()
            return
        }

        val currentItem = buildMediaItem(id)
        if (currentItem == null) {
            error = "This audio file is missing on device."
            playing = false
            preparing = false
            emit(persistSession = true)
            if (autoplay && consecutiveErrors < MAX_CONSECUTIVE_ERRORS && index < queueIds.lastIndex) {
                consecutiveErrors += 1
                index += 1
                loadCurrent(true)
            }
            return
        }

        val player = ensurePlayer()
        val seekSec = pendingSeekSec
        pendingSeekSec = null
        val startPosMs = if (seekSec != null && seekSec > 0.0) (seekSec * 1000.0).toLong() else 0L

        error = null
        fadeInUntilMs = 0L
        preparing = true
        playing = autoplay
        _progressSec.value = startPosMs / 1000.0

        if (countedId != id) {
            countedId = id
            onPlayed(id)
        }

        val items = mutableListOf(currentItem)
        if (repeat != RepeatMode.ONE) {
            val nextIdx = when {
                index < queueIds.lastIndex -> index + 1
                repeat == RepeatMode.ALL -> 0
                else -> -1
            }
            queueIds.getOrNull(nextIdx)?.let { buildMediaItem(it) }?.let { items.add(it) }
        }

        suppressPlayerEvents = true
        try {
            applyExoRepeatMode(player)
            player.volume = 1f
            player.playbackParameters = PlaybackParameters(speed)
            player.setMediaItems(items, 0, startPosMs)
            player.playWhenReady = autoplay
            player.prepare()
        } finally {
            suppressPlayerEvents = false
        }

        if (autoplay) {
            startProgressTicker()
        } else {
            progressJob?.cancel()
        }
        emit(persistSession = true, immediatePersist = !autoplay)
    }

    fun playQueue(ids: List<String>, startIndex: Int, nextShuffle: Boolean) {
        val clean = ids.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return
        queueIds = clean.toMutableList()
        index = startIndex.coerceIn(0, queueIds.lastIndex)
        shuffle = nextShuffle
        consecutiveErrors = 0
        countedId = null
        pendingSeekSec = null
        loadCurrent(true)
    }

    fun restore(session: SessionState, autoplay: Boolean) {
        val clean = session.queueIds.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return
        queueIds = clean.toMutableList()
        index = session.index.coerceIn(0, queueIds.lastIndex)
        shuffle = session.shuffle
        repeat = session.repeat
        speed = session.speed.coerceIn(0.75f, 2f)
        pendingSeekSec = session.position
        countedId = queueIds.getOrNull(index)
        consecutiveErrors = 0
        loadCurrent(autoplay)
    }

    fun playOrResume() {
        if (queueIds.isEmpty()) return
        val player = ensurePlayer()
        if (player.playbackState == Player.STATE_IDLE || player.mediaItemCount == 0) {
            loadCurrent(true)
            return
        }
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
        }
        if (!playing || !player.playWhenReady) {
            error = null
            fadeInUntilMs = 0L
            player.volume = 1f
            player.playbackParameters = PlaybackParameters(speed)
            player.playWhenReady = true
            playing = true
            startProgressTicker()
            emit(persistSession = true)
        }
    }

    fun toggle() {
        if (queueIds.isEmpty()) return
        val player = ensurePlayer()
        if (player.playbackState == Player.STATE_IDLE || player.mediaItemCount == 0) {
            loadCurrent(true)
            return
        }
        if (playing) {
            pause()
        } else {
            playOrResume()
        }
    }

    fun pause() {
        val player = exoInstance
        if (player != null) {
            player.playWhenReady = false
            player.volume = 1f
            val sec = player.currentPosition.coerceAtLeast(0L) / 1000.0
            _progressSec.value = sec
            queueIds.getOrNull(index)?.let { onProgressSave(it, sec) }
        }
        playing = false
        progressJob?.cancel()
        emit(persistSession = true, immediatePersist = true)
    }

    fun next() {
        if (queueIds.isEmpty()) return
        if (index < queueIds.lastIndex) {
            index += 1
        } else if (repeat == RepeatMode.ALL) {
            index = 0
        } else {
            return
        }
        consecutiveErrors = 0
        countedId = null
        loadCurrent(true)
    }

    fun previous() {
        val cur = _progressSec.value
        if (cur > 3.0) {
            seek(0.0)
            return
        }
        if (index > 0) {
            index -= 1
            consecutiveErrors = 0
            countedId = null
            loadCurrent(true)
            return
        }
        seek(0.0)
    }

    fun seek(sec: Double) {
        if (!sec.isFinite()) return
        val clamped = sec.coerceAtLeast(0.0)
        val player = exoInstance
        if (player != null && player.playbackState != Player.STATE_IDLE) {
            val durMs = player.duration
            val maxMs = if (durMs > 0L) durMs else Long.MAX_VALUE
            val targetMs = (clamped * 1000.0).toLong().coerceIn(0L, maxMs)
            player.seekTo(targetMs)
            player.volume = 1f
            fadeInUntilMs = 0L
        } else {
            pendingSeekSec = clamped
        }
        _progressSec.value = clamped
        queueIds.getOrNull(index)?.let { onProgressSave(it, clamped) }
    }

    fun retryCurrent() {
        if (queueIds.isEmpty()) return
        consecutiveErrors = 0
        countedId = null
        loadCurrent(true)
    }

    fun setSpeed(value: Float) {
        speed = value.coerceIn(0.75f, 2f)
        exoInstance?.playbackParameters = PlaybackParameters(speed)
        emit(persistSession = true)
    }

    fun setCrossfadeMs(ms: Int) {
        crossfadeMs = ms.coerceIn(0, 3000)
        if (crossfadeMs == 0) {
            fadeInUntilMs = 0L
            exoInstance?.volume = 1f
        }
    }

    fun setRepeat(mode: RepeatMode) {
        repeat = mode
        syncUpcomingWindowItem()
        emit(persistSession = true)
    }

    fun setShuffle(on: Boolean) {
        shuffle = on
        if (on && queueIds.size > 1) {
            val current = queueIds.getOrNull(index)
            queueIds = shuffleAfter(queueIds, index).toMutableList()
            index = queueIds.indexOf(current).coerceAtLeast(0)
        }
        syncUpcomingWindowItem()
        emit(persistSession = true)
    }

    fun playNext(id: String) {
        if (queueIds.isEmpty()) {
            queueIds = mutableListOf(id)
            index = 0
            countedId = null
            loadCurrent(true)
            return
        }
        val currentId = queueIds.getOrNull(index)
        val without = ArrayList<String>(queueIds.size + 1)
        var newIndex = index
        queueIds.forEachIndexed { i, qId ->
            if (i == index || qId != id) {
                if (i == index) newIndex = without.size
                without.add(qId)
            }
        }
        if (currentId != id) {
            val at = (newIndex + 1).coerceAtMost(without.size)
            without.add(at, id)
        }
        queueIds = without
        index = newIndex.coerceIn(0, queueIds.lastIndex)
        syncUpcomingWindowItem()
        emit(persistSession = true)
    }

    fun enqueue(id: String): Boolean {
        if (queueIds.isEmpty()) {
            queueIds = mutableListOf(id)
            index = 0
            countedId = null
            loadCurrent(false)
            return true
        }
        if (queueIds.contains(id)) return false
        queueIds.add(id)
        syncUpcomingWindowItem()
        emit(persistSession = true)
        return true
    }

    fun removeAt(position: Int) {
        if (position < 0 || position >= queueIds.size) return
        val wasCurrent = position == index
        queueIds.removeAt(position)
        if (queueIds.isEmpty()) {
            clear()
            return
        }
        if (position < index) index -= 1
        if (wasCurrent) {
            index = position.coerceAtMost(queueIds.lastIndex)
            countedId = null
            loadCurrent(playing)
            return
        }
        syncUpcomingWindowItem()
        emit(persistSession = true)
    }

    fun move(from: Int, to: Int) {
        if (from == to || from < 0 || to < 0 || from >= queueIds.size || to >= queueIds.size) return
        val size = queueIds.size
        val item = queueIds.removeAt(from)
        queueIds.add(to, item)
        index = adjustIndexAfterMove(index, from, to, size)
        syncUpcomingWindowItem()
        emit(persistSession = true)
    }

    fun clear() {
        queueIds.clear()
        index = 0
        playing = false
        preparing = false
        error = null
        consecutiveErrors = 0
        fadeInUntilMs = 0L
        progressJob?.cancel()
        exoInstance?.let { player ->
            suppressPlayerEvents = true
            try {
                player.stop()
                player.clearMediaItems()
                player.volume = 1f
            } finally {
                suppressPlayerEvents = false
            }
        }
        _progressSec.value = 0.0
        emit(persistSession = true, immediatePersist = true)
    }

    fun release() {
        progressJob?.cancel()
        sessionPlayerInstance = null
        exoInstance?.let { player ->
            runCatching {
                player.removeListener(playerListener)
                player.removeAnalyticsListener(analyticsListener)
                player.release()
            }.onFailure { err ->
                PlaybackDiagnostics.recordError(DiagCategory.ERROR, "Failed to release ExoPlayer", err)
            }
        }
        exoInstance = null
        effectsEngine.release()
        PlaybackDiagnostics.record(DiagCategory.PLAYER, "ExoPlayer released")
    }

    companion object {
        private const val MAX_CONSECUTIVE_ERRORS = 3
    }
}
