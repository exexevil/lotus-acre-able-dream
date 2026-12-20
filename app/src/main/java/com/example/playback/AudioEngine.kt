package com.example.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.MediaSession
import android.media.session.PlaybackState as AndroidPlaybackState
import android.os.Build
import android.os.PowerManager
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

class AudioEngine(
    private val context: Context,
    private val resolveAudioFile: (String) -> File,
    private val resolveTrack: (String) -> Track?,
    private val resolveArtBitmap: (String?) -> android.graphics.Bitmap?,
    private val onSessionSave: (SessionState) -> Unit,
    private val onProgressSave: (String, Double) -> Unit,
    private val onPlayed: (String) -> Unit,
    private val onStateChangedForNotification: (hasTrack: Boolean, isPlaying: Boolean) -> Unit,
    val effectsEngine: AudioEffectsEngine = AudioEffectsEngine(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var mediaPlayer: MediaPlayer? = null
    private var prepared = false
    private var progressJob: Job? = null
    private var queueIds: MutableList<String> = mutableListOf()
    private var index = 0
    private var shuffle = false
    private var repeat = RepeatMode.OFF
    private var speed = 1f
    private var playing = false
    private var preparing = false
    private var error: String? = null
    private var pendingSeekSec: Double? = null
    private var countedId: String? = null
    private var lastSavedAt = 0L
    private var loadToken = 0

    private val _playback = MutableStateFlow(PlaybackState())
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()

    private val _progressSec = MutableStateFlow(0.0)
    val progressSec: StateFlow<Double> = _progressSec.asStateFlow()

    private var focusRequest: AudioFocusRequest? = null
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            if (playing) pause()
        }
    }

    private val mediaSession: MediaSession = MediaSession(context, "VelourMediaSession").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                if (!playing) toggle()
            }

            override fun onPause() {
                pause()
            }

            override fun onSkipToNext() {
                next()
            }

            override fun onSkipToPrevious() {
                previous()
            }

            override fun onSeekTo(pos: Long) {
                seek(pos / 1000.0)
            }

            override fun onStop() {
                clear()
            }
        })
        isActive = true
    }

    val sessionToken: MediaSession.Token
        get() = mediaSession.sessionToken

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

    private fun persistSession() {
        onSessionSave(
            SessionState(
                queueIds = queueIds.toList(),
                index = index,
                position = _progressSec.value,
                shuffle = shuffle,
                repeat = repeat,
                speed = speed,
                wasPlaying = playing,
            )
        )
    }

    private fun emit(includeMetadata: Boolean = true) {
        val pb = currentPlayback()
        _playback.value = pb
        persistSession()
        syncMediaSession(includeMetadata = includeMetadata)
        onStateChangedForNotification(pb.trackId != null, pb.playing)
    }

    private fun syncMediaSession(includeMetadata: Boolean = true) {
        val id = queueIds.getOrNull(index)
        val track = id?.let { resolveTrack(it) }
        if (track == null) {
            mediaSession.setPlaybackState(
                AndroidPlaybackState.Builder()
                    .setState(AndroidPlaybackState.STATE_NONE, 0L, speed)
                    .build()
            )
            mediaSession.setMetadata(null)
            return
        }
        if (includeMetadata) {
            val metaBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, (track.duration * 1000.0).toLong())
            resolveArtBitmap(track.artPath)?.let { art ->
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, art)
            }
            mediaSession.setMetadata(metaBuilder.build())
        }

        val actions = AndroidPlaybackState.ACTION_PLAY or
            AndroidPlaybackState.ACTION_PAUSE or
            AndroidPlaybackState.ACTION_PLAY_PAUSE or
            AndroidPlaybackState.ACTION_SKIP_TO_NEXT or
            AndroidPlaybackState.ACTION_SKIP_TO_PREVIOUS or
            AndroidPlaybackState.ACTION_SEEK_TO or
            AndroidPlaybackState.ACTION_STOP
        val stateCode = when {
            preparing -> AndroidPlaybackState.STATE_BUFFERING
            playing -> AndroidPlaybackState.STATE_PLAYING
            else -> AndroidPlaybackState.STATE_PAUSED
        }
        mediaSession.setPlaybackState(
            AndroidPlaybackState.Builder()
                .setActions(actions)
                .setState(stateCode, (_progressSec.value * 1000.0).toLong(), speed)
                .build()
        )
    }

    private fun requestAudioFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && prepared && playing) {
                    val sec = try { mp.currentPosition / 1000.0 } catch (_: Throwable) { _progressSec.value }
                    _progressSec.value = sec
                    val id = queueIds.getOrNull(index)
                    val now = System.currentTimeMillis()
                    if (id != null && now - lastSavedAt > 5000L) {
                        lastSavedAt = now
                        onProgressSave(id, sec)
                        persistSession()
                    }
                }
                delay(120L)
            }
        }
    }

    private fun releasePlayer() {
        progressJob?.cancel()
        prepared = false
        preparing = false
        mediaPlayer?.let { mp ->
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Throwable) {
            }
            try {
                mp.reset()
                mp.release()
            } catch (_: Throwable) {
            }
        }
        mediaPlayer = null
    }

    private fun applySpeedParams(mp: MediaPlayer, value: Float) {
        try {
            val wasPlaying = mp.isPlaying
            val params = PlaybackParams().setSpeed(value).setPitch(1f)
            mp.playbackParams = params
            if (!wasPlaying && !playing) {
                mp.pause()
            }
        } catch (_: Throwable) {
            // Some codecs or devices reject speed changes before prepare.
        }
    }

    private fun loadCurrent(autoplay: Boolean) {
        val token = ++loadToken
        val id = queueIds.getOrNull(index)
        if (id == null) {
            releasePlayer()
            playing = false
            preparing = false
            emit()
            return
        }

        val file = resolveAudioFile(id)
        val trackMeta = resolveTrack(id)
        val mediaUri = trackMeta?.mediaId?.takeIf { it > 0L }?.let { mid ->
            android.content.ContentUris.withAppendedId(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                mid,
            )
        }
        val canPlayFile = file.exists() && file.length() > 0L
        if (!canPlayFile && mediaUri == null) {
            error = "This audio file is missing on device."
            playing = false
            preparing = false
            emit()
            if (autoplay && index < queueIds.lastIndex) {
                index += 1
                loadCurrent(true)
            }
            return
        }

        releasePlayer()
        error = null
        preparing = true
        _progressSec.value = 0.0

        if (countedId != id) {
            countedId = id
            onPlayed(id)
        }

        val mp = MediaPlayer()
        mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        mp.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        mp.setOnPreparedListener { readyMp ->
            if (token != loadToken) return@setOnPreparedListener
            prepared = true
            preparing = false
            // Attach real native Equalizer/BassBoost/Virtualizer/LoudnessEnhancer to active session
            runCatching { effectsEngine.attachToSession(readyMp.audioSessionId) }
            val seekTo = pendingSeekSec
            pendingSeekSec = null
            if (seekTo != null && seekTo > 0.0) {
                val maxMs = (readyMp.duration - 250).coerceAtLeast(0)
                val targetMs = (seekTo * 1000.0).toInt().coerceIn(0, maxMs)
                try {
                    readyMp.seekTo(targetMs)
                    _progressSec.value = targetMs / 1000.0
                } catch (_: Throwable) {
                }
            }
            if (autoplay) {
                requestAudioFocus()
                try {
                    readyMp.start()
                    if (speed != 1f) applySpeedParams(readyMp, speed)
                    playing = true
                    startProgressTicker()
                } catch (_: Throwable) {
                    playing = false
                    error = "Playback was blocked. Tap play again."
                }
            } else {
                playing = false
            }
            emit()
        }
        mp.setOnCompletionListener {
            if (token != loadToken) return@setOnCompletionListener
            val finishedId = queueIds.getOrNull(index)
            if (finishedId != null) onProgressSave(finishedId, 0.0)

            if (repeat == RepeatMode.ONE && queueIds.isNotEmpty()) {
                try {
                    mp.seekTo(0)
                    _progressSec.value = 0.0
                    mp.start()
                    playing = true
                    emit()
                } catch (_: Throwable) {
                    playing = false
                    emit()
                }
                return@setOnCompletionListener
            }
            if (index < queueIds.lastIndex) {
                index += 1
                countedId = null
                loadCurrent(true)
                return@setOnCompletionListener
            }
            if (repeat == RepeatMode.ALL && queueIds.isNotEmpty()) {
                index = 0
                countedId = null
                loadCurrent(true)
                return@setOnCompletionListener
            }
            playing = false
            _progressSec.value = 0.0
            emit()
        }
        mp.setOnErrorListener { _, _, _ ->
            if (token != loadToken) return@setOnErrorListener true
            error = "This audio couldn't be played."
            playing = false
            prepared = false
            preparing = false
            emit()
            true
        }

        try {
            if (canPlayFile) {
                mp.setDataSource(file.absolutePath)
            } else if (mediaUri != null) {
                mp.setDataSource(context, mediaUri)
            }
            mediaPlayer = mp
            emit()
            mp.prepareAsync()
        } catch (_: Throwable) {
            // Fall back to MediaStore content URI when direct file path fails under scoped storage
            try {
                if (canPlayFile && mediaUri != null) {
                    mp.reset()
                    mp.setDataSource(context, mediaUri)
                    mediaPlayer = mp
                    emit()
                    mp.prepareAsync()
                } else {
                    error = "This audio couldn't be played."
                    playing = false
                    preparing = false
                    releasePlayer()
                    emit()
                }
            } catch (_: Throwable) {
                error = "This audio couldn't be played."
                playing = false
                preparing = false
                releasePlayer()
                emit()
            }
        }
    }

    fun playQueue(ids: List<String>, startIndex: Int, nextShuffle: Boolean) {
        val clean = ids.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return
        queueIds = clean.toMutableList()
        index = startIndex.coerceIn(0, queueIds.lastIndex)
        shuffle = nextShuffle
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
        speed = session.speed
        pendingSeekSec = session.position
        countedId = queueIds.getOrNull(index)
        loadCurrent(autoplay)
    }

    fun toggle() {
        if (queueIds.isEmpty()) return
        val mp = mediaPlayer
        if (mp == null || !prepared) {
            loadCurrent(true)
            return
        }
        if (playing) {
            pause()
        } else {
            requestAudioFocus()
            try {
                mp.start()
                if (speed != 1f) applySpeedParams(mp, speed)
                playing = true
                error = null
                startProgressTicker()
            } catch (_: Throwable) {
                playing = false
                error = "Playback was blocked. Tap play again."
            }
            emit()
        }
    }

    fun pause() {
        val mp = mediaPlayer
        if (mp != null && prepared) {
            try {
                if (mp.isPlaying) mp.pause()
                val sec = mp.currentPosition / 1000.0
                _progressSec.value = sec
                queueIds.getOrNull(index)?.let { onProgressSave(it, sec) }
            } catch (_: Throwable) {
            }
        }
        playing = false
        progressJob?.cancel()
        emit()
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
        countedId = null
        loadCurrent(true)
    }

    fun previous() {
        val mp = mediaPlayer
        val cur = _progressSec.value
        if (cur > 3.0) {
            seek(0.0)
            return
        }
        if (index > 0) {
            index -= 1
            countedId = null
            loadCurrent(true)
            return
        }
        if (mp != null && prepared) {
            seek(0.0)
        }
    }

    fun seek(sec: Double) {
        if (!sec.isFinite()) return
        val clamped = sec.coerceAtLeast(0.0)
        val mp = mediaPlayer
        if (mp != null && prepared) {
            try {
                val maxMs = mp.duration.coerceAtLeast(0)
                mp.seekTo((clamped * 1000.0).toInt().coerceIn(0, maxMs))
            } catch (_: Throwable) {
            }
        } else {
            pendingSeekSec = clamped
        }
        _progressSec.value = clamped
        queueIds.getOrNull(index)?.let { onProgressSave(it, clamped) }
        syncMediaSession(includeMetadata = false)
    }

    fun retryCurrent() {
        if (queueIds.isEmpty()) return
        countedId = null
        loadCurrent(true)
    }

    fun setSpeed(value: Float) {
        speed = value.coerceIn(0.75f, 2f)
        val mp = mediaPlayer
        if (mp != null && prepared && playing) {
            applySpeedParams(mp, speed)
        }
        emit()
    }

    fun setRepeat(mode: RepeatMode) {
        repeat = mode
        emit()
    }

    fun setShuffle(on: Boolean) {
        shuffle = on
        if (on && queueIds.size > 1) {
            val current = queueIds.getOrNull(index)
            queueIds = shuffleAfter(queueIds, index).toMutableList()
            index = queueIds.indexOf(current).coerceAtLeast(0)
        }
        emit()
    }

    fun playNext(id: String) {
        if (queueIds.isEmpty()) {
            queueIds = mutableListOf(id)
            index = 0
            countedId = null
            loadCurrent(true)
            return
        }
        val without = queueIds.filter { it != id }.toMutableList()
        val at = (index + 1).coerceAtMost(without.size)
        without.add(at, id)
        queueIds = without
        if (index >= queueIds.size) index = queueIds.lastIndex
        emit()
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
        emit()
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
        emit()
    }

    fun move(from: Int, to: Int) {
        if (from == to || from < 0 || to < 0 || from >= queueIds.size || to >= queueIds.size) return
        val size = queueIds.size
        val item = queueIds.removeAt(from)
        queueIds.add(to, item)
        index = adjustIndexAfterMove(index, from, to, size)
        emit(includeMetadata = false)
    }

    fun clear() {
        loadToken += 1
        queueIds.clear()
        index = 0
        playing = false
        preparing = false
        error = null
        releasePlayer()
        abandonAudioFocus()
        _progressSec.value = 0.0
        emit()
    }

    fun release() {
        releasePlayer()
        effectsEngine.release()
        abandonAudioFocus()
        mediaSession.isActive = false
        mediaSession.release()
    }
}
