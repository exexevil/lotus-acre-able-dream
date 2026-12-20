package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AudioMetadataReader
import com.example.data.ConfirmDialog
import com.example.data.FileRepository
import com.example.data.FileThumbCache
import com.example.data.HomeSection
import com.example.data.MusicSheet
import com.example.data.NavId
import com.example.data.PlaybackState
import com.example.data.Playlist
import com.example.data.Screen
import com.example.data.Settings
import com.example.data.Track
import com.example.data.downscaleBytesToFile
import com.example.data.paintCoverToFile
import com.example.data.sampleAmbientColors
import com.example.data.shuffleAfter
import com.example.permissions.PermissionManager
import com.example.permissions.PermissionSnapshot
import com.example.playback.AudioEngine
import com.example.playback.PlaybackController
import com.example.ui.components.ArtworkCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

@Immutable
data class ImportProgress(val done: Int, val total: Int)

@Immutable
data class VelourUiState(
    val ready: Boolean = false,
    val importing: ImportProgress? = null,
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val settings: Settings = Settings(),
    val playback: PlaybackState = PlaybackState(),
    val screen: Screen = Screen.Home,
    val stack: List<Screen> = emptyList(),
    val playerOpen: Boolean = false,
    val selected: List<String> = emptyList(),
    val selecting: Boolean = false,
    val sheet: MusicSheet? = null,
    val dialog: ConfirmDialog? = null,
    val toast: String? = null,
    val query: String = "",
    val searchHistory: List<String> = emptyList(),
    val ambient: Pair<Color, Color>? = null,
    val sleepUntilMs: Long? = null,
    val artRevision: Int = 0,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val thumbCacheBytes: Long = 0L,
    val showNotifRationale: Boolean = false,
)

class VelourViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val controller = PlaybackController.get(appContext)
    private val db = controller.db

    private val _uiState = MutableStateFlow(
        VelourUiState(
            permissions = PermissionManager.snapshot(appContext),
            playback = controller.engine.playback.value,
        )
    )
    val uiState: StateFlow<VelourUiState> = _uiState.asStateFlow()

    val engine: AudioEngine = controller.engine
    val progressSec: StateFlow<Double> = engine.progressSec

    private var toastJob: Job? = null
    private var sleepJob: Job? = null
    private var lastSampledArtKey: String? = null

    init {
        viewModelScope.launch {
            engine.playback.collect { pb ->
                _uiState.update { it.copy(playback = pb) }
                refreshAmbientIfNeeded(pb.trackId)
            }
        }
        viewModelScope.launch {
            controller.tracks.collect { list ->
                if (_uiState.value.ready) {
                    _uiState.update { it.copy(tracks = list) }
                }
            }
        }
        boot()
    }

    private fun refreshAmbientIfNeeded(trackId: String?) {
        val state = _uiState.value
        val track = trackId?.let { id -> state.tracks.firstOrNull { it.id == id } }
        if (track?.artPath == null || !state.settings.dynamicColor) {
            if (state.ambient != null) _uiState.update { it.copy(ambient = null) }
            lastSampledArtKey = null
            return
        }
        val key = "${track.id}:${track.artPath}:${state.artRevision}"
        if (key == lastSampledArtKey) return
        lastSampledArtKey = key
        viewModelScope.launch(Dispatchers.IO) {
            val pair = sampleAmbientColors(track.artPath)
            _uiState.update { it.copy(ambient = pair) }
        }
    }

    private fun boot() {
        viewModelScope.launch {
            val settings = withContext(Dispatchers.IO) { db.loadSettings() }
            val history = withContext(Dispatchers.IO) { db.loadSearchHistory() }
            // Always purge legacy demo sketch rows and private sketch files without touching user music
            withContext(Dispatchers.IO) { runCatching { db.purgeDemoSketches() } }

            val loadedTracks = withContext(Dispatchers.IO) { db.allTracks() }
            val loadedPlaylists = withContext(Dispatchers.IO) { db.allPlaylists() }
            val cacheBytes = withContext(Dispatchers.IO) { FileThumbCache.diskCacheSizeBytes(appContext) }
            val perms = PermissionManager.snapshot(appContext)

            controller.setTracks(loadedTracks)

            val shouldPromptNotif = perms.notificationsRuntimeRequired &&
                !perms.notificationsGranted &&
                !settings.notifPermissionAsked

            _uiState.update {
                it.copy(
                    settings = settings,
                    searchHistory = history,
                    tracks = loadedTracks,
                    playlists = loadedPlaylists,
                    permissions = perms,
                    thumbCacheBytes = cacheBytes,
                    showNotifRationale = shouldPromptNotif,
                    ready = true,
                )
            }

            // Do not interrupt an already-active background playback session on Activity recreate
            if (engine.playback.value.queueIds.isEmpty()) {
                val session = withContext(Dispatchers.IO) { db.loadSession() }
                val knownIds = loadedTracks.map { it.id }.toSet()
                if (session != null && session.queueIds.any { it in knownIds }) {
                    val validQueue = session.queueIds.filter { it in knownIds }
                    val idx = session.index.coerceIn(0, validQueue.lastIndex)
                    val autoplay = settings.resumeOnLaunch && session.wasPlaying
                    engine.restore(session.copy(queueIds = validQueue, index = idx), autoplay)
                } else {
                    engine.setRepeat(settings.repeatDefault)
                    engine.setSpeed(settings.speed)
                }
            }
        }
    }

    fun refreshPermissions() {
        val snap = PermissionManager.snapshot(appContext)
        _uiState.update { it.copy(permissions = snap) }
    }

    fun dismissNotifRationale(markAsked: Boolean) {
        _uiState.update { it.copy(showNotifRationale = false) }
        if (markAsked) {
            markNotificationPermissionAsked()
        }
    }

    fun markNotificationPermissionAsked() {
        if (!_uiState.value.settings.notifPermissionAsked) {
            patchSettings { it.copy(notifPermissionAsked = true) }
        }
    }

    fun refreshThumbCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = FileThumbCache.diskCacheSizeBytes(appContext)
            _uiState.update { it.copy(thumbCacheBytes = bytes) }
        }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val before = FileThumbCache.diskCacheSizeBytes(appContext)
            FileThumbCache.clearDisk(appContext)
            ArtworkCache.clear()
            controller.invalidateArtCache()
            val after = FileThumbCache.diskCacheSizeBytes(appContext)
            _uiState.update { it.copy(thumbCacheBytes = after, artRevision = it.artRevision + 1) }
            val msg = if (before > 0L) {
                "Cleared ${FileRepository.formatBytes(before)} thumbnail cache."
            } else {
                "Thumbnail cache is already empty."
            }
            notify(msg)
        }
    }

    fun patchSettings(transform: (Settings) -> Settings) {
        val prev = _uiState.value.settings
        var next = transform(prev)
        if (next.navItems.isEmpty()) next = next.copy(navItems = listOf(NavId.HOME))
        if (next.navItems.size > 5) next = next.copy(navItems = next.navItems.take(5))
        _uiState.update { it.copy(settings = next) }
        viewModelScope.launch(Dispatchers.IO) { db.saveSettings(next) }
        if (next.speed != prev.speed) engine.setSpeed(next.speed)
        if (next.repeatDefault != prev.repeatDefault && _uiState.value.playback.queueIds.isEmpty()) {
            engine.setRepeat(next.repeatDefault)
        }
        if (next.dynamicColor != prev.dynamicColor) {
            lastSampledArtKey = null
            refreshAmbientIfNeeded(_uiState.value.playback.trackId)
        }
    }

    fun setHomeSectionEnabled(id: HomeSection, enabled: Boolean) {
        patchSettings { s ->
            if (enabled) {
                if (id in s.homeSections) s else s.copy(homeSections = s.homeSections + id)
            } else {
                s.copy(homeSections = s.homeSections.filter { it != id })
            }
        }
    }

    fun setNavItemEnabled(id: NavId, enabled: Boolean) {
        val cur = _uiState.value.settings.navItems
        if (enabled) {
            if (id in cur) return
            if (cur.size >= 5) {
                notify("Five items fit the bar. Hide one first.")
                return
            }
            patchSettings { it.copy(navItems = cur + id) }
        } else {
            val next = cur.filter { it != id }
            patchSettings { it.copy(navItems = next.ifEmpty { listOf(NavId.HOME) }) }
        }
    }

    fun open(screen: Screen) {
        _uiState.update { s ->
            s.copy(stack = s.stack + s.screen, screen = screen, selecting = false, selected = emptyList())
        }
    }

    fun back() {
        _uiState.update { s ->
            if (s.stack.isEmpty()) {
                s.copy(screen = Screen.Home, selecting = false, selected = emptyList())
            } else {
                s.copy(
                    stack = s.stack.dropLast(1),
                    screen = s.stack.last(),
                    selecting = false,
                    selected = emptyList(),
                )
            }
        }
    }

    fun tab(screen: Screen) {
        _uiState.update { it.copy(screen = screen, stack = emptyList(), selecting = false, selected = emptyList()) }
    }

    fun setPlayerOpen(open: Boolean) {
        _uiState.update { it.copy(playerOpen = open) }
    }

    fun setSheet(sheet: MusicSheet?) {
        _uiState.update { it.copy(sheet = sheet) }
    }

    fun setDialog(dialog: ConfirmDialog?) {
        _uiState.update { it.copy(dialog = dialog) }
    }

    fun ask(title: String, body: String, confirm: String, danger: Boolean = false, run: () -> Unit) {
        _uiState.update { it.copy(dialog = ConfirmDialog(title, body, confirm, danger, run)) }
    }

    fun notify(message: String) {
        _uiState.update { it.copy(toast = message) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2600L)
            _uiState.update { if (it.toast == message) it.copy(toast = null) else it }
        }
    }

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun rememberSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val next = (listOf(trimmed) + _uiState.value.searchHistory.filter { it != trimmed }).take(8)
        _uiState.update { it.copy(searchHistory = next) }
        viewModelScope.launch(Dispatchers.IO) { db.saveSearchHistory(next) }
    }

    fun clearSearchHistory() {
        _uiState.update { it.copy(searchHistory = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) { db.saveSearchHistory(emptyList()) }
    }

    fun playIds(ids: List<String>, startId: String) {
        val state = _uiState.value
        val known = state.tracks.map { it.id }.toSet()
        var queue = ids.filter { it in known }
        var at = queue.indexOf(startId)
        if (at < 0 || queue.isEmpty()) {
            notify("That song isn't in the library anymore.")
            return
        }
        val fresh = state.playback.queueIds.isEmpty()
        val useShuffle = if (fresh) state.settings.shuffleDefault else state.playback.shuffle
        if (useShuffle) {
            queue = shuffleAfter(queue, at)
            at = queue.indexOf(startId).coerceAtLeast(0)
        }
        if (fresh) {
            engine.setRepeat(state.settings.repeatDefault)
            engine.setSpeed(state.settings.speed)
        }
        engine.playQueue(queue, at, useShuffle)
    }

    fun toggleFavorite(id: String) {
        val current = _uiState.value.tracks.firstOrNull { it.id == id } ?: return
        val nextFav = !current.favorite
        val updated = _uiState.value.tracks.map { if (it.id == id) it.copy(favorite = nextFav) else it }
        controller.setTracks(updated)
        _uiState.update { it.copy(tracks = updated) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { db.patchFavorite(id, nextFav) }.onFailure {
                val reverted = _uiState.value.tracks.map { if (it.id == id) it.copy(favorite = current.favorite) else it }
                controller.setTracks(reverted)
                _uiState.update { it.copy(tracks = reverted) }
                notify("Couldn't update favorites.")
            }
        }
    }

    fun importFileUris(uris: List<Uri>, folderName: String = "Imported") {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val artSize = if (_uiState.value.settings.lightweightArt) 280 else 480
            var added = 0
            var failed = 0
            uris.forEachIndexed { i, uri ->
                _uiState.update { it.copy(importing = ImportProgress(i, uris.size)) }
                val imported = withContext(Dispatchers.IO) {
                    runCatching { importSingleUri(uri, folderName, artSize) }.getOrNull()
                }
                if (imported != null) {
                    upsertTrack(imported)
                    added += 1
                } else {
                    failed += 1
                }
            }
            _uiState.update { it.copy(importing = null) }
            when {
                added > 0 && failed > 0 -> notify("Added $added. $failed could not be read.")
                added == 1 -> notify("Added 1 song.")
                added > 1 -> notify("Added $added songs.")
                else -> notify("No playable audio files in that selection.")
            }
        }
    }

    fun importAudioFiles(files: List<File>, folderName: String = "Imported") {
        if (files.isEmpty()) return
        viewModelScope.launch {
            val artSize = if (_uiState.value.settings.lightweightArt) 280 else 480
            var added = 0
            var failed = 0
            files.forEachIndexed { i, file ->
                _uiState.update { it.copy(importing = ImportProgress(i, files.size)) }
                val imported = withContext(Dispatchers.IO) {
                    runCatching { importSingleFile(file, folderName, artSize) }.getOrNull()
                }
                if (imported != null) {
                    upsertTrack(imported)
                    added += 1
                } else {
                    failed += 1
                }
            }
            _uiState.update { it.copy(importing = null) }
            when {
                added > 0 && failed > 0 -> notify("Imported $added song(s). $failed skipped.")
                added == 1 -> notify("Imported 1 song.")
                added > 1 -> notify("Imported $added songs.")
                else -> notify("No playable audio files found.")
            }
        }
    }

    fun importAndPlayFile(file: File, folderName: String) {
        viewModelScope.launch {
            val artSize = if (_uiState.value.settings.lightweightArt) 280 else 480
            val track = withContext(Dispatchers.IO) {
                runCatching { importSingleFile(file, folderName, artSize) }.getOrNull()
            }
            if (track != null) {
                upsertTrack(track)
                playIds(_uiState.value.tracks.map { it.id }, track.id)
                setPlayerOpen(true)
            } else {
                notify("Couldn't read that audio file.")
            }
        }
    }

    fun scanDeviceFolder(folderPath: String) {
        viewModelScope.launch {
            val folderLabel = File(folderPath).name.ifBlank { "Device" }
            notify("Scanning $folderLabel…")
            val files = FileRepository.scanAudioFiles(folderPath)
            if (files.isEmpty()) {
                notify("No audio files found in $folderLabel.")
            } else {
                importAudioFiles(files, folderLabel)
            }
        }
    }

    fun importFolderTreeUri(treeUri: Uri) {
        viewModelScope.launch {
            val (folderName, childUris) = withContext(Dispatchers.IO) {
                val resolver = appContext.contentResolver
                val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val folderLabel = treeDocId.substringAfterLast('/').substringAfterLast(':').ifBlank { "Imported" }
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
                val collected = mutableListOf<Uri>()
                resolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    ),
                    null, null, null
                )?.use { c ->
                    while (c.moveToNext()) {
                        val docId = c.getString(0)
                        val mime = c.getString(1).orEmpty()
                        val name = c.getString(2).orEmpty()
                        val isAudio = mime.startsWith("audio/") ||
                            Regex("\\.(mp3|flac|wav|aac|m4a|ogg|opus)$", RegexOption.IGNORE_CASE).containsMatchIn(name)
                        if (isAudio) {
                            collected.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                        }
                    }
                }
                folderLabel to collected
            }
            if (childUris.isEmpty()) {
                notify("No playable audio files in that folder.")
            } else {
                importFileUris(childUris, folderName)
            }
        }
    }

    private fun upsertTrack(imported: Track) {
        val cur = _uiState.value.tracks
        val exists = cur.any { it.id == imported.id }
        val next = if (exists) cur.map { if (it.id == imported.id) imported else it } else cur + imported
        controller.setTracks(next)
        _uiState.update { it.copy(tracks = next) }
        ArtworkCache.evict(imported.artPath)
        controller.invalidateArtCache()
    }

    private fun importSingleUri(uri: Uri, folderName: String, artSize: Int): Track? {
        val meta = AudioMetadataReader.read(appContext, uri) ?: return null
        val id = "file-${meta.sizeBytes}-${meta.displayName.hashCode().toUInt()}"
        val audioFile = db.audioFileFor(id)
        val artFile = db.artFileFor(id)

        val input = appContext.contentResolver.openInputStream(uri) ?: return null
        input.use { src ->
            FileOutputStream(audioFile).use { dst -> src.copyTo(dst) }
        }
        if (audioFile.length() <= 0L) {
            audioFile.delete()
            return null
        }

        val wroteEmbedded = meta.artBytes?.let { downscaleBytesToFile(it, artFile, artSize) } ?: false
        if (!wroteEmbedded) {
            paintCoverToFile(id, meta.title, artFile, artSize)
        }

        val existing = _uiState.value.tracks.firstOrNull { it.id == id }
        val track = Track(
            id = id,
            title = meta.title,
            artist = meta.artist,
            album = meta.album,
            folder = folderName,
            duration = meta.durationSec,
            trackNo = meta.trackNo,
            mime = meta.mime,
            addedAt = existing?.addedAt ?: System.currentTimeMillis(),
            playCount = existing?.playCount ?: 0,
            lastPlayed = existing?.lastPlayed ?: 0L,
            lastPosition = existing?.lastPosition ?: 0.0,
            favorite = existing?.favorite ?: false,
            origin = "file",
            artPath = artFile.absolutePath,
        )
        db.putTrack(track)
        return track
    }

    private fun importSingleFile(file: File, folderName: String, artSize: Int): Track? {
        val meta = AudioMetadataReader.readFile(file) ?: return null
        val id = "file-${meta.sizeBytes}-${meta.displayName.hashCode().toUInt()}"
        val audioFile = db.audioFileFor(id)
        val artFile = db.artFileFor(id)

        if (!audioFile.exists() || audioFile.length() != file.length()) {
            FileInputStream(file).use { src ->
                FileOutputStream(audioFile).use { dst -> src.copyTo(dst) }
            }
        }
        if (audioFile.length() <= 0L) {
            audioFile.delete()
            return null
        }

        val wroteEmbedded = meta.artBytes?.let { downscaleBytesToFile(it, artFile, artSize) } ?: false
        if (!wroteEmbedded && !artFile.exists()) {
            paintCoverToFile(id, meta.title, artFile, artSize)
        }

        val existing = _uiState.value.tracks.firstOrNull { it.id == id }
        val track = Track(
            id = id,
            title = meta.title,
            artist = meta.artist,
            album = meta.album,
            folder = folderName,
            duration = meta.durationSec,
            trackNo = meta.trackNo,
            mime = meta.mime,
            addedAt = existing?.addedAt ?: System.currentTimeMillis(),
            playCount = existing?.playCount ?: 0,
            lastPlayed = existing?.lastPlayed ?: 0L,
            lastPosition = existing?.lastPosition ?: 0.0,
            favorite = existing?.favorite ?: false,
            origin = "file",
            artPath = artFile.absolutePath,
        )
        db.putTrack(track)
        return track
    }

    fun removeTrack(id: String) {
        viewModelScope.launch {
            val track = _uiState.value.tracks.firstOrNull { it.id == id }
            withContext(Dispatchers.IO) {
                db.deleteTrack(id)
                val updatedPlaylists = _uiState.value.playlists.map { p ->
                    if (id in p.trackIds) {
                        p.copy(trackIds = p.trackIds.filter { it != id }).also { db.putPlaylist(it) }
                    } else p
                }
                val remainingTracks = _uiState.value.tracks.filter { it.id != id }
                controller.setTracks(remainingTracks)
                _uiState.update { s ->
                    s.copy(
                        tracks = remainingTracks,
                        playlists = updatedPlaylists,
                        selected = s.selected.filter { it != id },
                    )
                }
            }
            ArtworkCache.evict(track?.artPath)
            controller.invalidateArtCache()
            val positions = _uiState.value.playback.queueIds
                .mapIndexedNotNull { idx, qid -> if (qid == id) idx else null }
                .asReversed()
            for (pos in positions) engine.removeAt(pos)
        }
    }

    fun clearLibrary() {
        engine.clear()
        ArtworkCache.clear()
        controller.invalidateArtCache()
        controller.setTracks(emptyList())
        viewModelScope.launch(Dispatchers.IO) {
            db.clearTracks()
        }
        _uiState.update { s ->
            s.copy(
                tracks = emptyList(),
                playback = PlaybackState(speed = s.settings.speed, repeat = s.settings.repeatDefault),
                playerOpen = false,
                selected = emptyList(),
                selecting = false,
            )
        }
        notify("Library cleared.")
    }

    fun createPlaylist(name: String, trackIds: List<String>) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            notify("Name the playlist first.")
            return
        }
        val playlist = Playlist(
            id = "pl-${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            createdAt = System.currentTimeMillis(),
            trackIds = trackIds.distinct(),
        )
        _uiState.update { s -> s.copy(playlists = s.playlists + playlist, sheet = null) }
        viewModelScope.launch(Dispatchers.IO) { db.putPlaylist(playlist) }
        notify("Saved “$trimmed”.")
    }

    fun renamePlaylist(id: String, name: String) {
        val trimmed = name.trim()
        val current = _uiState.value.playlists.firstOrNull { it.id == id } ?: return
        if (trimmed.isEmpty()) return
        val next = current.copy(name = trimmed)
        _uiState.update { s -> s.copy(playlists = s.playlists.map { if (it.id == id) next else it }) }
        viewModelScope.launch(Dispatchers.IO) { db.putPlaylist(next) }
    }

    fun deletePlaylist(id: String) {
        _uiState.update { s -> s.copy(playlists = s.playlists.filter { it.id != id }) }
        viewModelScope.launch(Dispatchers.IO) { db.deletePlaylist(id) }
        val screen = _uiState.value.screen
        if (screen is Screen.PlaylistDetail && screen.id == id) back()
        notify("Playlist deleted.")
    }

    fun addToPlaylist(playlistId: String, trackIds: List<String>) {
        val current = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val next = current.copy(trackIds = (current.trackIds + trackIds).distinct())
        _uiState.update { s ->
            s.copy(
                playlists = s.playlists.map { if (it.id == playlistId) next else it },
                sheet = null,
                selecting = false,
                selected = emptyList(),
            )
        }
        viewModelScope.launch(Dispatchers.IO) { db.putPlaylist(next) }
        notify("Added to ${next.name}.")
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) {
        val current = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val next = current.copy(trackIds = current.trackIds.filter { it != trackId })
        _uiState.update { s -> s.copy(playlists = s.playlists.map { if (it.id == playlistId) next else it }) }
        viewModelScope.launch(Dispatchers.IO) { db.putPlaylist(next) }
    }

    fun moveInPlaylist(playlistId: String, from: Int, to: Int) {
        val current = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        if (from == to || from < 0 || to < 0 || from >= current.trackIds.size || to >= current.trackIds.size) return
        val mutable = current.trackIds.toMutableList()
        val item = mutable.removeAt(from)
        mutable.add(to, item)
        val next = current.copy(trackIds = mutable)
        _uiState.update { s -> s.copy(playlists = s.playlists.map { if (it.id == playlistId) next else it }) }
        viewModelScope.launch(Dispatchers.IO) { db.putPlaylist(next) }
    }

    fun toggleSelect(id: String) {
        _uiState.update { s ->
            val next = if (id in s.selected) s.selected.filter { it != id } else s.selected + id
            s.copy(selected = next, selecting = true)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selected = emptyList(), selecting = false) }
    }

    fun setSelecting(on: Boolean) {
        _uiState.update { s -> s.copy(selecting = on, selected = if (on) s.selected else emptyList()) }
    }

    fun setSleep(minutes: Int?) {
        sleepJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepUntilMs = null) }
            return
        }
        val until = System.currentTimeMillis() + minutes * 60_000L
        _uiState.update { it.copy(sleepUntilMs = until, sheet = null) }
        sleepJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            engine.pause()
            _uiState.update { it.copy(sleepUntilMs = null) }
            notify("Sleep timer paused playback.")
        }
    }

    fun reloadArt() {
        ArtworkCache.clear()
        controller.invalidateArtCache()
        lastSampledArtKey = null
        _uiState.update { it.copy(artRevision = it.artRevision + 1) }
        refreshAmbientIfNeeded(_uiState.value.playback.trackId)
        notify("Artwork reloaded.")
    }

    fun onAppBackgrounded() {
        if (_uiState.value.settings.pauseWhenHidden && _uiState.value.playback.playing) {
            engine.pause()
        }
    }

    override fun onCleared() {
        // PlaybackController is application-scoped so background playback & MediaSession keep running
        super.onCleared()
    }
}
