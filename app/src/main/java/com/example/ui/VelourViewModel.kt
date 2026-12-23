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
import com.example.data.LibraryDerivedState
import com.example.data.LyricsRepository
import com.example.data.M3uPlaylistCodec
import com.example.data.MusicSheet
import com.example.data.NavId
import com.example.data.ParsedLyrics
import com.example.data.PlaybackState
import com.example.data.Playlist
import com.example.data.Screen
import com.example.data.SearchResults
import com.example.data.Settings
import com.example.data.SyncStatus
import com.example.data.Track
import com.example.data.computeLibraryDerived
import com.example.data.downscaleBytesToFile
import com.example.data.paintCoverToFile
import com.example.data.resolveStartupNavId
import com.example.data.restoreValidSession
import com.example.data.sampleAmbientColors
import com.example.data.searchLibrary
import com.example.data.shuffleAfter
import com.example.data.toScreen
import com.example.permissions.PermissionManager
import com.example.permissions.PermissionSnapshot
import com.example.playback.AudioEngine
import com.example.playback.CustomEqPreset
import com.example.playback.EqCapabilities
import com.example.playback.EqPresets
import com.example.playback.EqualizerConfig
import com.example.playback.PlaybackController
import com.example.ui.components.ArtworkCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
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
    val trackById: Map<String, Track> = emptyMap(),
    val libraryDerived: LibraryDerivedState = LibraryDerivedState(),
    val searchResults: SearchResults = SearchResults(),
    val playlists: List<Playlist> = emptyList(),
    val settings: Settings = Settings(),
    val playback: PlaybackState = PlaybackState(),
    val screen: Screen = Screen.Home,
    val startupRootNav: NavId = NavId.HOME,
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
    val showAllFilesPrompt: Boolean = false,
    val allFilesReturnedWithoutGrant: Boolean = false,
    // New: Sync, Equalizer, Lyrics
    val syncStatus: SyncStatus = SyncStatus(),
    val eqConfig: EqualizerConfig = EqualizerConfig(),
    val eqCapabilities: EqCapabilities = EqCapabilities(),
    val currentLyrics: ParsedLyrics? = null,
    val lyricsLoading: Boolean = false,
)

class VelourViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val controller = PlaybackController.get(appContext)
    private val db = controller.db
    private val prefs = controller.prefs
    private val syncEngine = controller.syncEngine

    private val _uiState = MutableStateFlow(
        VelourUiState(
            permissions = PermissionManager.snapshot(appContext),
            playback = controller.engine.playback.value,
            eqConfig = controller.eqConfig.value,
            eqCapabilities = controller.eqCapabilities.value,
            syncStatus = syncEngine.status.value,
        )
    )
    val uiState: StateFlow<VelourUiState> = _uiState.asStateFlow()

    val engine: AudioEngine = controller.engine
    val progressSec: StateFlow<Double> = engine.progressSec

    private var toastJob: Job? = null
    private var sleepJob: Job? = null
    private var syncJob: Job? = null
    private var lyricsJob: Job? = null
    private var derivedJob: Job? = null
    private var searchJob: Job? = null
    private var lastSampledArtKey: String? = null
    private var lastLoadedLyricsTrackId: String? = null
    private var lastOpenedTab: NavId? = null
    private var awaitingAllFilesReturn = false

    init {
        viewModelScope.launch {
            engine.playback.collect { pb ->
                _uiState.update { it.copy(playback = pb) }
                refreshAmbientIfNeeded(pb.trackId)
                refreshLyricsIfNeeded(pb.trackId)
                prefetchQueueArtwork(pb)
            }
        }
        viewModelScope.launch {
            controller.tracks.collect { list ->
                if (_uiState.value.ready) {
                    val map = list.associateBy { it.id }
                    _uiState.update { it.copy(tracks = list, trackById = map) }
                    scheduleDerivedUpdate(list, _uiState.value.settings)
                }
            }
        }
        viewModelScope.launch {
            syncEngine.status.collect { st ->
                _uiState.update { it.copy(syncStatus = st) }
            }
        }
        viewModelScope.launch {
            controller.eqConfig.collect { cfg ->
                _uiState.update { it.copy(eqConfig = cfg) }
            }
        }
        viewModelScope.launch {
            controller.eqCapabilities.collect { cap ->
                _uiState.update { it.copy(eqCapabilities = cap) }
            }
        }
        boot()
    }

    private fun prefetchQueueArtwork(pb: PlaybackState) {
        val state = _uiState.value
        if (!state.ready || pb.queueIds.isEmpty()) return
        val nextPaths = ((pb.index + 1)..(pb.index + 6))
            .mapNotNull { idx -> pb.queueIds.getOrNull(idx)?.let { state.trackById[it]?.artPath } }
        if (nextPaths.isNotEmpty()) {
            ArtworkCache.prefetch(
                context = appContext,
                paths = nextPaths,
                targetSizePx = 192,
                revision = state.artRevision,
            )
        }
    }

    private fun scheduleDerivedUpdate(
        tracks: List<Track> = _uiState.value.tracks,
        settings: Settings = _uiState.value.settings,
    ) {
        derivedJob?.cancel()
        derivedJob = viewModelScope.launch {
            val derived = withContext(Dispatchers.Default) {
                computeLibraryDerived(tracks, settings)
            }
            val q = _uiState.value.query
            val playlistsSnap = _uiState.value.playlists
            val searchRes = if (q.isBlank()) {
                SearchResults()
            } else {
                withContext(Dispatchers.Default) {
                    searchLibrary(q, derived.visibleTracks, playlistsSnap)
                }
            }
            _uiState.update { it.copy(libraryDerived = derived, searchResults = searchRes) }
        }
    }

    private fun scheduleSearchUpdate(query: String, debounce: Boolean) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = SearchResults()) }
            return
        }
        searchJob = viewModelScope.launch {
            if (debounce) delay(120L)
            val snap = _uiState.value
            val results = withContext(Dispatchers.Default) {
                searchLibrary(query, snap.libraryDerived.visibleTracks, snap.playlists)
            }
            _uiState.update { it.copy(searchResults = results) }
        }
    }

    private fun refreshAmbientIfNeeded(trackId: String?) {
        val state = _uiState.value
        val track = trackId?.let { state.trackById[it] }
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

    private fun refreshLyricsIfNeeded(trackId: String?, force: Boolean = false) {
        if (trackId == null) {
            lastLoadedLyricsTrackId = null
            if (_uiState.value.currentLyrics != null) {
                _uiState.update { it.copy(currentLyrics = null, lyricsLoading = false) }
            }
            return
        }
        if (!force && trackId == lastLoadedLyricsTrackId) return
        val track = _uiState.value.trackById[trackId] ?: return
        lastLoadedLyricsTrackId = trackId
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _uiState.update { it.copy(lyricsLoading = true, currentLyrics = LyricsRepository.getCached(trackId)) }
            val loaded = LyricsRepository.loadLyricsForTrack(
                context = appContext,
                db = db,
                track = track,
                autoDetect = _uiState.value.settings.lyricsAutoDetect,
            )
            if (lastLoadedLyricsTrackId == trackId) {
                _uiState.update { it.copy(currentLyrics = loaded, lyricsLoading = false) }
            }
        }
    }

    private fun boot() {
        viewModelScope.launch {
            val prefsBootDeferred = async(Dispatchers.IO) {
                val settings = prefs.loadSettings()
                val lastTab = prefs.loadLastOpenedTab()
                val history = prefs.loadSearchHistory()
                val legacySessionJson = prefs.consumeLegacySessionJson()
                listOf(settings, lastTab, history, legacySessionJson)
            }
            val dbBootDeferred = async(Dispatchers.IO) {
                runCatching { db.purgeDemoSketches() }
                db.allTracks() to db.allPlaylists()
            }

            val prefsBoot = prefsBootDeferred.await()
            val settings = prefsBoot[0] as Settings
            val lastTab = prefsBoot[1] as NavId?
            @Suppress("UNCHECKED_CAST")
            val history = prefsBoot[2] as List<String>
            val legacySessionJson = prefsBoot[3] as String?
            lastOpenedTab = lastTab

            val (loadedTracks, loadedPlaylists) = dbBootDeferred.await()
            val trackMap = loadedTracks.associateBy { it.id }
            val derived = withContext(Dispatchers.Default) {
                computeLibraryDerived(loadedTracks, settings)
            }
            val perms = PermissionManager.snapshot(appContext)

            controller.setTracks(loadedTracks)
            engine.setCrossfadeMs(settings.crossfadeMs)

            val startupNav = resolveStartupNavId(
                startupTab = settings.startupTab,
                rememberLastTab = settings.rememberLastTab,
                lastOpenedTab = lastTab,
                navItems = settings.navItems,
            )

            val shouldPromptAllFiles = !perms.allFilesGranted && !settings.allFilesFlowCompleted
            val shouldPromptNotif = !shouldPromptAllFiles &&
                perms.notificationsRuntimeRequired &&
                !perms.notificationsGranted &&
                !settings.notifPermissionAsked

            _uiState.update {
                it.copy(
                    settings = settings,
                    searchHistory = history,
                    tracks = loadedTracks,
                    trackById = trackMap,
                    libraryDerived = derived,
                    playlists = loadedPlaylists,
                    permissions = perms,
                    showAllFilesPrompt = shouldPromptAllFiles,
                    showNotifRationale = shouldPromptNotif,
                    screen = startupNav.toScreen(),
                    startupRootNav = startupNav,
                    ready = true,
                )
            }

            updateMediaObserver(settings)
            refreshThumbCacheSize()

            // Restore session only if nothing is already playing in background
            if (engine.playback.value.queueIds.isEmpty()) {
                val rawSession = withContext(Dispatchers.IO) { db.loadSession(legacySessionJson) }
                val restored = restoreValidSession(rawSession, trackMap.keys)
                if (restored != null) {
                    val autoplay = settings.resumeOnLaunch && restored.wasPlaying
                    engine.restore(restored, autoplay)
                } else {
                    engine.setRepeat(settings.repeatDefault)
                    engine.setSpeed(settings.speed)
                }
            } else {
                prefetchQueueArtwork(engine.playback.value)
            }

            // Trigger automatic incremental sync on launch if enabled and permitted
            if (settings.autoSyncEnabled && settings.syncOnLaunch && (perms.mediaAudioGranted || perms.allFilesGranted)) {
                syncLibrary(forceFull = false, silent = true)
            }
        }
    }

    private fun updateMediaObserver(settings: Settings) {
        if (settings.autoSyncEnabled && settings.syncMediaObserver) {
            syncEngine.registerObserver {
                if (_uiState.value.settings.autoSyncEnabled && _uiState.value.settings.syncMediaObserver) {
                    syncLibrary(forceFull = false, silent = true)
                }
            }
        } else {
            syncEngine.unregisterObserver()
        }
    }

    fun onAppResumed() {
        val prevPerms = _uiState.value.permissions
        val newPerms = PermissionManager.snapshot(appContext)
        val wasAwaiting = awaitingAllFilesReturn
        awaitingAllFilesReturn = false
        _uiState.update { it.copy(permissions = newPerms) }

        val s = _uiState.value.settings
        val ready = _uiState.value.ready

        if (newPerms.allFilesGranted && !prevPerms.allFilesGranted) {
            val shouldShowNotifNext = _uiState.value.showAllFilesPrompt &&
                newPerms.notificationsRuntimeRequired &&
                !newPerms.notificationsGranted &&
                !s.notifPermissionAsked
            _uiState.update {
                it.copy(
                    showAllFilesPrompt = false,
                    allFilesReturnedWithoutGrant = false,
                    showNotifRationale = it.showNotifRationale || shouldShowNotifNext,
                )
            }
            if (!s.allFilesFlowCompleted) {
                patchSettings { it.copy(allFilesFlowCompleted = true) }
            }
            if (ready) {
                notify("File access granted. Syncing music library…")
                syncLibrary(forceFull = false, silent = true)
            }
            return
        }

        if (wasAwaiting && !newPerms.allFilesGranted && _uiState.value.showAllFilesPrompt) {
            _uiState.update { it.copy(allFilesReturnedWithoutGrant = true) }
        } else if (!newPerms.allFilesGranted && prevPerms.allFilesGranted && ready) {
            notify("File access was revoked. Imported playback still works; re-enable it in Permissions anytime.")
        }

        if (ready && s.autoSyncEnabled && s.syncOnResume && (newPerms.mediaAudioGranted || newPerms.allFilesGranted)) {
            syncLibrary(forceFull = false, silent = true)
        }
    }

    fun markAwaitingAllFilesReturn() {
        awaitingAllFilesReturn = true
    }

    fun onLegacyStoragePermissionResult(granted: Boolean) {
        val newPerms = PermissionManager.snapshot(appContext)
        _uiState.update { it.copy(permissions = newPerms) }
        if (granted || newPerms.allFilesGranted) {
            val s = _uiState.value.settings
            val shouldShowNotifNext = _uiState.value.showAllFilesPrompt &&
                newPerms.notificationsRuntimeRequired &&
                !newPerms.notificationsGranted &&
                !s.notifPermissionAsked
            _uiState.update {
                it.copy(
                    showAllFilesPrompt = false,
                    allFilesReturnedWithoutGrant = false,
                    showNotifRationale = it.showNotifRationale || shouldShowNotifNext,
                )
            }
            if (!s.allFilesFlowCompleted) {
                patchSettings { it.copy(allFilesFlowCompleted = true) }
            }
            notify("Storage access granted. Syncing music…")
            syncLibrary(forceFull = false, silent = true)
        } else if (_uiState.value.showAllFilesPrompt) {
            _uiState.update { it.copy(allFilesReturnedWithoutGrant = true) }
        } else {
            notify("Storage permission denied. You can still pick individual files or open Settings.")
        }
    }

    fun continueWithoutAllFilesAccess() {
        val p = _uiState.value.permissions
        val s = _uiState.value.settings
        val shouldShowNotifNext = p.notificationsRuntimeRequired &&
            !p.notificationsGranted &&
            !s.notifPermissionAsked
        _uiState.update {
            it.copy(
                showAllFilesPrompt = false,
                allFilesReturnedWithoutGrant = false,
                showNotifRationale = it.showNotifRationale || shouldShowNotifNext,
            )
        }
        if (!s.allFilesFlowCompleted) {
            patchSettings { it.copy(allFilesFlowCompleted = true) }
        }
    }

    fun syncLibrary(forceFull: Boolean = false, silent: Boolean = false) {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            val s = _uiState.value.settings
            val res = syncEngine.sync(
                existingTracks = _uiState.value.tracks,
                selectedFolders = s.syncFolders,
                lightweightArt = s.lightweightArt,
                forceFull = forceFull,
            )
            controller.setTracks(res.tracks)
            _uiState.update { it.copy(tracks = res.tracks, trackById = res.tracks.associateBy { t -> t.id }) }
            scheduleDerivedUpdate(res.tracks, _uiState.value.settings)
            if (!silent) {
                val msg = when {
                    res.added > 0 && res.updated > 0 -> "Synced: +${res.added} new, ${res.updated} updated."
                    res.added > 0 -> "Synced ${res.added} new song(s)."
                    res.updated > 0 -> "Updated ${res.updated} song(s)."
                    res.missing > 0 -> "Up to date · ${res.missing} missing."
                    else -> "Library is up to date."
                }
                notify(msg)
            }
            refreshLyricsIfNeeded(_uiState.value.playback.trackId)
        }
    }

    fun toggleSyncFolder(path: String) {
        val clean = path.trimEnd('/')
        patchSettings { s ->
            val next = if (clean in s.syncFolders) s.syncFolders.filter { it != clean } else s.syncFolders + clean
            s.copy(syncFolders = next)
        }
    }

    fun clearSyncFolders() {
        patchSettings { it.copy(syncFolders = emptyList()) }
    }

    // ---- Equalizer Controls ----

    fun updateEqConfig(transform: (EqualizerConfig) -> EqualizerConfig) {
        controller.updateEqConfig(transform)
    }

    fun applyBuiltInEqPreset(presetKey: String) {
        val preset = EqPresets.byKey(presetKey) ?: return
        val caps = controller.eqCapabilities.value
        val freqs = caps.centerFreqsHz.ifEmpty { listOf(60, 230, 910, 3600, 14000) }
        val levels = EqPresets.evaluateMb(preset.curve, freqs, caps.minLevelMb, caps.maxLevelMb)
        controller.updateEqConfig { cur ->
            cur.copy(
                presetKey = preset.key,
                bandLevelsMb = levels,
                bassBoost = preset.bassBoost,
                virtualizer = preset.virtualizer,
                loudnessGainMb = preset.loudnessMb,
            )
        }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val caps = controller.eqCapabilities.value
        val count = caps.centerFreqsHz.size.coerceAtLeast(5)
        controller.updateEqConfig { cur ->
            val mutable = List(count) { i -> cur.bandLevelsMb.getOrElse(i) { 0 } }.toMutableList()
            if (bandIndex in mutable.indices) {
                mutable[bandIndex] = levelMb.coerceIn(caps.minLevelMb, caps.maxLevelMb)
            }
            cur.copy(presetKey = "custom", bandLevelsMb = mutable)
        }
    }

    fun saveCustomEqPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val cur = controller.eqConfig.value
        val id = "eq-${UUID.randomUUID().toString().take(8)}"
        val preset = CustomEqPreset(
            id = id,
            name = clean,
            bandLevelsMb = cur.bandLevelsMb,
            bassBoost = cur.bassBoost,
            virtualizer = cur.virtualizer,
            loudnessGainMb = cur.loudnessGainMb,
        )
        controller.updateEqConfig { it.copy(presetKey = id, customPresets = it.customPresets + preset) }
        notify("Saved preset “$clean”.")
    }

    fun applyCustomEqPreset(id: String) {
        val preset = controller.eqConfig.value.customPresets.firstOrNull { it.id == id } ?: return
        controller.updateEqConfig {
            it.copy(
                presetKey = preset.id,
                bandLevelsMb = preset.bandLevelsMb,
                bassBoost = preset.bassBoost,
                virtualizer = preset.virtualizer,
                loudnessGainMb = preset.loudnessGainMb,
            )
        }
    }

    fun renameCustomEqPreset(id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        controller.updateEqConfig { cur ->
            cur.copy(customPresets = cur.customPresets.map { if (it.id == id) it.copy(name = clean) else it })
        }
    }

    fun deleteCustomEqPreset(id: String) {
        controller.updateEqConfig { cur ->
            cur.copy(
                presetKey = if (cur.presetKey == id) "flat" else cur.presetKey,
                customPresets = cur.customPresets.filterNot { it.id == id },
            )
        }
        notify("Preset deleted.")
    }

    // ---- Offline Lyrics Controls ----

    fun importLyricsForCurrentTrack(uri: Uri) {
        val trackId = _uiState.value.playback.trackId ?: return
        viewModelScope.launch {
            LyricsRepository.importLyricsFromUri(appContext, db, trackId, uri)
                .onSuccess { parsed ->
                    _uiState.update { it.copy(currentLyrics = parsed, lyricsLoading = false) }
                    notify("Lyrics imported.")
                }
                .onFailure { err ->
                    notify(err.message ?: "Couldn't read lyrics file.")
                }
        }
    }

    fun unlinkLyrics(trackId: String) {
        viewModelScope.launch {
            LyricsRepository.unlinkLyrics(db, trackId)
            notify("Removed linked lyrics.")
            refreshLyricsIfNeeded(trackId, force = true)
        }
    }

    fun refreshCurrentLyrics() {
        val id = _uiState.value.playback.trackId ?: return
        LyricsRepository.invalidate(id)
        refreshLyricsIfNeeded(id, force = true)
    }

    // ---- Permissions & Cache ----

    fun refreshPermissions() {
        val snap = PermissionManager.snapshot(appContext)
        _uiState.update { it.copy(permissions = snap) }
    }

    fun dismissNotifRationale(markAsked: Boolean) {
        _uiState.update { it.copy(showNotifRationale = false) }
        if (markAsked) markNotificationPermissionAsked()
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
        val resolvedRoot = resolveStartupNavId(
            startupTab = next.startupTab,
            rememberLastTab = next.rememberLastTab,
            lastOpenedTab = if (next.rememberLastTab) lastOpenedTab else null,
            navItems = next.navItems,
        )
        _uiState.update { it.copy(settings = next, startupRootNav = resolvedRoot) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveSettings(next) }
        if (next.speed != prev.speed) engine.setSpeed(next.speed)
        if (next.crossfadeMs != prev.crossfadeMs) engine.setCrossfadeMs(next.crossfadeMs)
        if (next.repeatDefault != prev.repeatDefault && _uiState.value.playback.queueIds.isEmpty()) {
            engine.setRepeat(next.repeatDefault)
        }
        if (next.minDuration != prev.minDuration ||
            next.hiddenFolders != prev.hiddenFolders ||
            next.sort != prev.sort ||
            next.sortDir != prev.sortDir
        ) {
            scheduleDerivedUpdate(_uiState.value.tracks, next)
        }
        if (next.dynamicColor != prev.dynamicColor) {
            lastSampledArtKey = null
            refreshAmbientIfNeeded(_uiState.value.playback.trackId)
        }
        if (next.autoSyncEnabled != prev.autoSyncEnabled || next.syncMediaObserver != prev.syncMediaObserver) {
            updateMediaObserver(next)
        }
        if (next.lyricsAutoDetect != prev.lyricsAutoDetect) {
            refreshLyricsIfNeeded(_uiState.value.playback.trackId, force = true)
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
        val mainNav = NavId.entries.firstOrNull { nav ->
            when (screen) {
                is Screen.Home -> nav == NavId.HOME
                is Screen.Songs -> nav == NavId.SONGS
                is Screen.Albums -> nav == NavId.ALBUMS
                is Screen.Artists -> nav == NavId.ARTISTS
                is Screen.Folders -> nav == NavId.FOLDERS
                is Screen.FileBrowser -> nav == NavId.FILES
                is Screen.Playlists -> nav == NavId.PLAYLISTS
                is Screen.Favorites -> nav == NavId.FAVORITES
                is Screen.Search -> nav == NavId.SEARCH
                else -> false
            }
        }
        if (mainNav != null) {
            lastOpenedTab = mainNav
            viewModelScope.launch(Dispatchers.IO) { prefs.saveLastOpenedTab(mainNav) }
        }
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
        scheduleSearchUpdate(query, debounce = true)
    }

    fun rememberSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val next = (listOf(trimmed) + _uiState.value.searchHistory.filter { it != trimmed }).take(8)
        _uiState.update { it.copy(searchHistory = next) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveSearchHistory(next) }
    }

    fun clearSearchHistory() {
        _uiState.update { it.copy(searchHistory = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveSearchHistory(emptyList()) }
    }

    fun playIds(ids: List<String>, startId: String) {
        val state = _uiState.value
        val known = state.trackById.keys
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
        val current = _uiState.value.trackById[id] ?: return
        val nextFav = !current.favorite
        val updated = _uiState.value.tracks.map { if (it.id == id) it.copy(favorite = nextFav) else it }
        controller.setTracks(updated)
        _uiState.update { it.copy(tracks = updated, trackById = updated.associateBy { t -> t.id }) }
        scheduleDerivedUpdate(updated, _uiState.value.settings)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { db.patchFavorite(id, nextFav) }.onFailure {
                val reverted = _uiState.value.tracks.map { if (it.id == id) it.copy(favorite = current.favorite) else it }
                controller.setTracks(reverted)
                _uiState.update { it.copy(tracks = reverted, trackById = reverted.associateBy { t -> t.id }) }
                scheduleDerivedUpdate(reverted, _uiState.value.settings)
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
        val exists = _uiState.value.trackById.containsKey(imported.id)
        val next = if (exists) cur.map { if (it.id == imported.id) imported else it } else cur + imported
        controller.setTracks(next)
        _uiState.update { it.copy(tracks = next, trackById = next.associateBy { t -> t.id }) }
        scheduleDerivedUpdate(next, _uiState.value.settings)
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

        val existing = _uiState.value.trackById[id]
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
            sizeBytes = meta.sizeBytes,
            dateModified = System.currentTimeMillis() / 1000L,
            isMissing = false,
            lyricsPath = existing?.lyricsPath,
            lyricsSource = existing?.lyricsSource,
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

        val existing = _uiState.value.trackById[id]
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
            sourcePath = file.absolutePath,
            dateModified = file.lastModified() / 1000L,
            sizeBytes = file.length(),
            isMissing = false,
            lyricsPath = existing?.lyricsPath,
            lyricsSource = existing?.lyricsSource,
        )
        db.putTrack(track)
        return track
    }

    fun removeTrack(id: String) {
        viewModelScope.launch {
            val track = _uiState.value.trackById[id]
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
                        trackById = remainingTracks.associateBy { it.id },
                        playlists = updatedPlaylists,
                        selected = s.selected.filter { it != id },
                    )
                }
                scheduleDerivedUpdate(remainingTracks, _uiState.value.settings)
            }
            LyricsRepository.invalidate(id)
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
        LyricsRepository.invalidate()
        controller.invalidateArtCache()
        controller.setTracks(emptyList())
        viewModelScope.launch(Dispatchers.IO) {
            db.clearTracks()
        }
        _uiState.update { s ->
            s.copy(
                tracks = emptyList(),
                trackById = emptyMap(),
                libraryDerived = LibraryDerivedState(),
                searchResults = SearchResults(),
                playback = PlaybackState(speed = s.settings.speed, repeat = s.settings.repeatDefault),
                playerOpen = false,
                selected = emptyList(),
                selecting = false,
                currentLyrics = null,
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

    fun exportPlaylistM3u(playlistId: String, uri: Uri) {
        val state = _uiState.value
        val playlist = state.playlists.firstOrNull { it.id == playlistId } ?: return
        val rows = playlist.trackIds.mapNotNull { state.trackById[it] }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val content = M3uPlaylistCodec.export(playlist.name, rows)
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open destination file.")
                }
            }
            res.onSuccess {
                notify("Exported ${playlist.name}.m3u8 (${rows.size} tracks).")
            }.onFailure {
                notify("Couldn't export playlist file.")
            }
        }
    }

    fun importPlaylistM3u(uri: Uri) {
        val state = _uiState.value
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Cannot open playlist file.")
                    val fallbackTitle = uri.lastPathSegment
                        ?.substringAfterLast('/')
                        ?.substringAfterLast(':')
                        ?.substringBeforeLast('.')
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: "Imported playlist"
                    val (parsedTitle, ids) = M3uPlaylistCodec.parseTrackIds(raw, state.tracks)
                    (parsedTitle ?: fallbackTitle) to ids
                }
            }
            parsed.onSuccess { (name, ids) ->
                if (ids.isEmpty()) {
                    notify("No matching library songs found in that M3U8 file.")
                } else {
                    val playlist = Playlist(
                        id = "pl-${UUID.randomUUID().toString().take(8)}",
                        name = name,
                        createdAt = System.currentTimeMillis(),
                        trackIds = ids,
                    )
                    _uiState.update { s -> s.copy(playlists = s.playlists + playlist) }
                    withContext(Dispatchers.IO) { db.putPlaylist(playlist) }
                    notify("Imported “$name” (${ids.size} songs).")
                }
            }.onFailure {
                notify("Couldn't read that playlist file.")
            }
        }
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
        controller.flushPendingSession()
        if (_uiState.value.settings.pauseWhenHidden && _uiState.value.playback.playing) {
            engine.pause()
        }
    }

    override fun onCleared() {
        syncJob?.cancel()
        lyricsJob?.cancel()
        derivedJob?.cancel()
        searchJob?.cancel()
        // Keep PlaybackController & ContentObserver alive only while app process lives
        super.onCleared()
    }
}
