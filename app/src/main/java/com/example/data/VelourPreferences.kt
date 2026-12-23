package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.playback.CustomEqPreset
import com.example.playback.EqualizerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object VelourJsonCodecs {
    fun decodeSettings(raw: String?): Settings {
        if (raw.isNullOrBlank()) return Settings()
        return try {
            val j = JSONObject(raw)
            val d = Settings()
            val homeArr = j.optJSONArray("homeSections")
            val homeList = if (homeArr != null) {
                (0 until homeArr.length()).mapNotNull { HomeSection.fromKey(homeArr.optString(it)) }
            } else d.homeSections
            val navArr = j.optJSONArray("navItems")
            val navList = if (navArr != null) {
                (0 until navArr.length()).mapNotNull { NavId.fromKey(navArr.optString(it)) }
            } else d.navItems
            val hiddenArr = j.optJSONArray("hiddenFolders")
            val hiddenList = if (hiddenArr != null) {
                (0 until hiddenArr.length()).mapNotNull { hiddenArr.optString(it).takeIf { s -> s.isNotEmpty() } }
            } else d.hiddenFolders
            val autoScan = if (j.has("autoScanFolder") && !j.isNull("autoScanFolder")) {
                j.optString("autoScanFolder").takeIf { it.isNotBlank() }
            } else null

            val syncFoldersArr = j.optJSONArray("syncFolders")
            val syncFoldersList = if (syncFoldersArr != null) {
                (0 until syncFoldersArr.length()).mapNotNull { syncFoldersArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else d.syncFolders

            Settings(
                panel = j.optDouble("panel", d.panel.toDouble()).toFloat().coerceIn(0.45f, 0.95f),
                surfaceStyle = SurfaceStyle.fromKey(j.optString("surfaceStyle", d.surfaceStyle.key)),
                accent = Accent.fromKey(j.optString("accent", d.accent.key)),
                dynamicColor = j.optBoolean("dynamicColor", d.dynamicColor),
                cardRadius = j.optInt("cardRadius", d.cardRadius).coerceIn(8, 28),
                artRadius = j.optInt("artRadius", d.artRadius).coerceIn(0, 28),
                density = DensityMode.fromKey(j.optString("density", d.density.key)),
                textScale = TextScaleMode.fromKey(j.optString("textScale", d.textScale.key)),
                homeSections = homeList,
                viewMode = ViewMode.fromKey(j.optString("viewMode", d.viewMode.key)),
                gridColumns = if (j.optInt("gridColumns", d.gridColumns) == 3) 3 else 2,
                thumbSize = ThumbSize.fromKey(j.optString("thumbSize", d.thumbSize.key)),
                playerStyle = PlayerStyle.fromKey(j.optString("playerStyle", d.playerStyle.key)),
                artworkSize = ArtworkSize.fromKey(j.optString("artworkSize", d.artworkSize.key)),
                showShuffle = j.optBoolean("showShuffle", d.showShuffle),
                showRepeat = j.optBoolean("showRepeat", d.showRepeat),
                showFavorite = j.optBoolean("showFavorite", d.showFavorite),
                progressStyle = ProgressStyle.fromKey(j.optString("progressStyle", d.progressStyle.key)),
                transportStyle = TransportStyle.fromKey(j.optString("transportStyle", d.transportStyle.key)),
                gradientAnim = j.optBoolean("gradientAnim", d.gradientAnim),
                ambient = j.optBoolean("ambient", d.ambient),
                playerBg = PlayerBg.fromKey(j.optString("playerBg", d.playerBg.key)),
                miniStyle = MiniStyle.fromKey(j.optString("miniStyle", d.miniStyle.key)),
                miniOpacity = j.optDouble("miniOpacity", d.miniOpacity.toDouble()).toFloat().coerceIn(0.18f, 0.98f),
                miniNext = j.optBoolean("miniNext", d.miniNext),
                miniProgress = j.optBoolean("miniProgress", d.miniProgress),
                miniGradient = j.optBoolean("miniGradient", d.miniGradient),
                miniCompact = j.optBoolean("miniCompact", d.miniCompact),
                navItems = if (navList.isEmpty()) d.navItems else navList.take(5),
                navLabels = j.optBoolean("navLabels", d.navLabels),
                navStyle = NavStyle.fromKey(j.optString("navStyle", d.navStyle.key)),
                navIndicator = NavIndicator.fromKey(j.optString("navIndicator", d.navIndicator.key)),
                navDragEnabled = j.optBoolean("navDragEnabled", d.navDragEnabled),
                navAnimations = j.optBoolean("navAnimations", d.navAnimations),
                navHaptics = j.optBoolean("navHaptics", d.navHaptics),
                navSpringStyle = NavSpringStyle.fromKey(j.optString("navSpringStyle", d.navSpringStyle.key)),
                navGlowEnabled = j.optBoolean("navGlowEnabled", d.navGlowEnabled),
                shuffleDefault = j.optBoolean("shuffleDefault", d.shuffleDefault),
                repeatDefault = RepeatMode.fromKey(j.optString("repeatDefault", d.repeatDefault.key)),
                resumeOnLaunch = j.optBoolean("resumeOnLaunch", d.resumeOnLaunch),
                speed = j.optDouble("speed", d.speed.toDouble()).toFloat().coerceIn(0.75f, 2f),
                pauseWhenHidden = j.optBoolean("pauseWhenHidden", d.pauseWhenHidden),
                crossfadeMs = j.optInt("crossfadeMs", d.crossfadeMs).coerceIn(0, 3000),
                reduceMotion = j.optBoolean("reduceMotion", d.reduceMotion),
                disableEffects = j.optBoolean("disableEffects", d.disableEffects),
                lightweightArt = j.optBoolean("lightweightArt", d.lightweightArt),
                showFileThumbnails = j.optBoolean("showFileThumbnails", d.showFileThumbnails),
                showHiddenFiles = j.optBoolean("showHiddenFiles", d.showHiddenFiles),
                autoScanFolder = autoScan,
                notifPermissionAsked = j.optBoolean("notifPermissionAsked", d.notifPermissionAsked),
                minDuration = j.optInt("minDuration", d.minDuration),
                hiddenFolders = hiddenList,
                sort = SortKey.fromKey(j.optString("sort", d.sort.key)),
                sortDir = SortDir.fromKey(j.optString("sortDir", d.sortDir.key)),
                autoSyncEnabled = j.optBoolean("autoSyncEnabled", d.autoSyncEnabled),
                syncOnLaunch = j.optBoolean("syncOnLaunch", d.syncOnLaunch),
                syncOnResume = j.optBoolean("syncOnResume", d.syncOnResume),
                syncMediaObserver = j.optBoolean("syncMediaObserver", d.syncMediaObserver),
                syncFolders = syncFoldersList,
                lyricsAutoDetect = j.optBoolean("lyricsAutoDetect", d.lyricsAutoDetect),
                lyricsFontSize = j.optInt("lyricsFontSize", d.lyricsFontSize).coerceIn(14, 28),
                lyricsHighlightStyle = LyricsHighlightStyle.fromKey(j.optString("lyricsHighlightStyle", d.lyricsHighlightStyle.key)),
                lyricsAutoScroll = j.optBoolean("lyricsAutoScroll", d.lyricsAutoScroll),
                startupTab = NavId.fromKey(j.optString("startupTab", d.startupTab.key)) ?: d.startupTab,
                rememberLastTab = j.optBoolean("rememberLastTab", d.rememberLastTab),
                playerVolumeGesture = j.optBoolean("playerVolumeGesture", d.playerVolumeGesture),
                playerSwipeTrack = j.optBoolean("playerSwipeTrack", d.playerSwipeTrack),
                playerSwipeDownDismiss = j.optBoolean("playerSwipeDownDismiss", d.playerSwipeDownDismiss),
                playerDoubleTapPlayPause = j.optBoolean("playerDoubleTapPlayPause", d.playerDoubleTapPlayPause),
                playerLongPressMenu = j.optBoolean("playerLongPressMenu", d.playerLongPressMenu),
                gestureSensitivity = GestureSensitivity.fromKey(j.optString("gestureSensitivity", d.gestureSensitivity.key)),
                gestureHaptics = j.optBoolean("gestureHaptics", d.gestureHaptics),
                showVolumeIndicator = j.optBoolean("showVolumeIndicator", d.showVolumeIndicator),
                miniSwipeTrack = j.optBoolean("miniSwipeTrack", d.miniSwipeTrack),
                miniSwipeUpExpand = j.optBoolean("miniSwipeUpExpand", d.miniSwipeUpExpand),
                miniDoubleTapPlayPause = j.optBoolean("miniDoubleTapPlayPause", d.miniDoubleTapPlayPause),
                miniHaptics = j.optBoolean("miniHaptics", d.miniHaptics),
                playerMotionEnabled = j.optBoolean("playerMotionEnabled", d.playerMotionEnabled),
                motionIntensity = MotionIntensity.fromKey(j.optString("motionIntensity", d.motionIntensity.key)),
                artworkGlow = j.optBoolean("artworkGlow", d.artworkGlow),
                artworkTransitionStyle = ArtworkTransitionStyle.fromKey(
                    j.optString("artworkTransitionStyle", d.artworkTransitionStyle.key)
                ),
                allFilesFlowCompleted = j.optBoolean("allFilesFlowCompleted", d.allFilesFlowCompleted),
                playerBgOpacity = j.optDouble("playerBgOpacity", d.playerBgOpacity.toDouble()).toFloat().coerceIn(0.65f, 1.0f),
                playerGradientIntensity = j.optDouble("playerGradientIntensity", d.playerGradientIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                playerAmbientIntensity = j.optDouble("playerAmbientIntensity", d.playerAmbientIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                playerBgPreset = PlayerBgPreset.fromKey(j.optString("playerBgPreset", d.playerBgPreset.key)),
                miniBorderAlpha = j.optDouble("miniBorderAlpha", d.miniBorderAlpha.toDouble()).toFloat().coerceIn(0f, 0.5f),
                miniCornerRadius = j.optInt("miniCornerRadius", d.miniCornerRadius).coerceIn(12, 32),
                miniBottomGap = j.optInt("miniBottomGap", d.miniBottomGap).coerceIn(0, 22),
                miniHorizontalInset = j.optInt("miniHorizontalInset", d.miniHorizontalInset).coerceIn(0, 16),
                navOpacity = j.optDouble("navOpacity", d.navOpacity.toDouble()).toFloat().coerceIn(0.18f, 0.98f),
                navBorderAlpha = j.optDouble("navBorderAlpha", d.navBorderAlpha.toDouble()).toFloat().coerceIn(0f, 0.5f),
                navCornerRadius = j.optInt("navCornerRadius", d.navCornerRadius).coerceIn(14, 32),
                navGlowIntensity = j.optDouble("navGlowIntensity", d.navGlowIntensity.toDouble()).toFloat().coerceIn(0.2f, 1f),
            )
        } catch (_: Throwable) {
            Settings()
        }
    }

    fun encodeSettings(s: Settings): String {
        val j = JSONObject().apply {
            put("panel", s.panel.toDouble())
            put("surfaceStyle", s.surfaceStyle.key)
            put("accent", s.accent.key)
            put("dynamicColor", s.dynamicColor)
            put("cardRadius", s.cardRadius)
            put("artRadius", s.artRadius)
            put("density", s.density.key)
            put("textScale", s.textScale.key)
            put("homeSections", JSONArray(s.homeSections.map { it.key }))
            put("viewMode", s.viewMode.key)
            put("gridColumns", s.gridColumns)
            put("thumbSize", s.thumbSize.key)
            put("playerStyle", s.playerStyle.key)
            put("artworkSize", s.artworkSize.key)
            put("showShuffle", s.showShuffle)
            put("showRepeat", s.showRepeat)
            put("showFavorite", s.showFavorite)
            put("progressStyle", s.progressStyle.key)
            put("transportStyle", s.transportStyle.key)
            put("gradientAnim", s.gradientAnim)
            put("ambient", s.ambient)
            put("playerBg", s.playerBg.key)
            put("miniStyle", s.miniStyle.key)
            put("miniOpacity", s.miniOpacity.toDouble())
            put("miniNext", s.miniNext)
            put("miniProgress", s.miniProgress)
            put("miniGradient", s.miniGradient)
            put("miniCompact", s.miniCompact)
            put("navItems", JSONArray(s.navItems.map { it.key }))
            put("navLabels", s.navLabels)
            put("navStyle", s.navStyle.key)
            put("navIndicator", s.navIndicator.key)
            put("navDragEnabled", s.navDragEnabled)
            put("navAnimations", s.navAnimations)
            put("navHaptics", s.navHaptics)
            put("navSpringStyle", s.navSpringStyle.key)
            put("navGlowEnabled", s.navGlowEnabled)
            put("shuffleDefault", s.shuffleDefault)
            put("repeatDefault", s.repeatDefault.key)
            put("resumeOnLaunch", s.resumeOnLaunch)
            put("speed", s.speed.toDouble())
            put("pauseWhenHidden", s.pauseWhenHidden)
            put("crossfadeMs", s.crossfadeMs.coerceIn(0, 3000))
            put("reduceMotion", s.reduceMotion)
            put("disableEffects", s.disableEffects)
            put("lightweightArt", s.lightweightArt)
            put("showFileThumbnails", s.showFileThumbnails)
            put("showHiddenFiles", s.showHiddenFiles)
            if (s.autoScanFolder != null) put("autoScanFolder", s.autoScanFolder) else put("autoScanFolder", JSONObject.NULL)
            put("notifPermissionAsked", s.notifPermissionAsked)
            put("minDuration", s.minDuration)
            put("hiddenFolders", JSONArray(s.hiddenFolders))
            put("sort", s.sort.key)
            put("sortDir", s.sortDir.key)
            put("autoSyncEnabled", s.autoSyncEnabled)
            put("syncOnLaunch", s.syncOnLaunch)
            put("syncOnResume", s.syncOnResume)
            put("syncMediaObserver", s.syncMediaObserver)
            put("syncFolders", JSONArray(s.syncFolders))
            put("lyricsAutoDetect", s.lyricsAutoDetect)
            put("lyricsFontSize", s.lyricsFontSize)
            put("lyricsHighlightStyle", s.lyricsHighlightStyle.key)
            put("lyricsAutoScroll", s.lyricsAutoScroll)
            put("startupTab", s.startupTab.key)
            put("rememberLastTab", s.rememberLastTab)
            put("playerVolumeGesture", s.playerVolumeGesture)
            put("playerSwipeTrack", s.playerSwipeTrack)
            put("playerSwipeDownDismiss", s.playerSwipeDownDismiss)
            put("playerDoubleTapPlayPause", s.playerDoubleTapPlayPause)
            put("playerLongPressMenu", s.playerLongPressMenu)
            put("gestureSensitivity", s.gestureSensitivity.key)
            put("gestureHaptics", s.gestureHaptics)
            put("showVolumeIndicator", s.showVolumeIndicator)
            put("miniSwipeTrack", s.miniSwipeTrack)
            put("miniSwipeUpExpand", s.miniSwipeUpExpand)
            put("miniDoubleTapPlayPause", s.miniDoubleTapPlayPause)
            put("miniHaptics", s.miniHaptics)
            put("playerMotionEnabled", s.playerMotionEnabled)
            put("motionIntensity", s.motionIntensity.key)
            put("artworkGlow", s.artworkGlow)
            put("artworkTransitionStyle", s.artworkTransitionStyle.key)
            put("allFilesFlowCompleted", s.allFilesFlowCompleted)
            put("playerBgOpacity", s.playerBgOpacity.toDouble())
            put("playerGradientIntensity", s.playerGradientIntensity.toDouble())
            put("playerAmbientIntensity", s.playerAmbientIntensity.toDouble())
            put("playerBgPreset", s.playerBgPreset.key)
            put("miniBorderAlpha", s.miniBorderAlpha.toDouble())
            put("miniCornerRadius", s.miniCornerRadius)
            put("miniBottomGap", s.miniBottomGap)
            put("miniHorizontalInset", s.miniHorizontalInset)
            put("navOpacity", s.navOpacity.toDouble())
            put("navBorderAlpha", s.navBorderAlpha.toDouble())
            put("navCornerRadius", s.navCornerRadius)
            put("navGlowIntensity", s.navGlowIntensity.toDouble())
        }
        return j.toString()
    }

    fun decodeSession(raw: String?): SessionState? {
        if (raw.isNullOrBlank()) return null
        return try {
            val j = JSONObject(raw)
            val arr = j.optJSONArray("queueIds") ?: return null
            val ids = List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }
            if (ids.isEmpty()) return null
            val idx = j.optInt("index", 0).coerceIn(0, ids.lastIndex)
            val trackId = j.optString("currentTrackId").takeIf { it.isNotBlank() } ?: ids[idx]
            SessionState(
                queueIds = ids,
                index = idx,
                position = j.optDouble("position", 0.0),
                shuffle = j.optBoolean("shuffle", false),
                repeat = RepeatMode.fromKey(j.optString("repeat", "off")),
                speed = j.optDouble("speed", 1.0).toFloat().coerceIn(0.75f, 2f),
                wasPlaying = j.optBoolean("wasPlaying", false),
                currentTrackId = trackId,
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun encodeSession(session: SessionState): String = JSONObject().apply {
        put("queueIds", JSONArray(session.queueIds))
        put("index", session.index)
        put("position", session.position)
        put("shuffle", session.shuffle)
        put("repeat", session.repeat.key)
        put("speed", session.speed.toDouble())
        put("wasPlaying", session.wasPlaying)
        if (!session.currentTrackId.isNullOrBlank()) {
            put("currentTrackId", session.currentTrackId)
        }
    }.toString()

    fun decodeEqualizerConfig(raw: String?): EqualizerConfig {
        if (raw.isNullOrBlank()) return EqualizerConfig()
        return try {
            val j = JSONObject(raw)
            val bandsArr = j.optJSONArray("bandLevelsMb")
            val bands = if (bandsArr != null) List(bandsArr.length()) { bandsArr.optInt(it) } else emptyList()
            val customArr = j.optJSONArray("customPresets")
            val customList = if (customArr != null) {
                (0 until customArr.length()).mapNotNull { i ->
                    val o = customArr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = o.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val pBands = o.optJSONArray("bandLevelsMb")?.let { arr ->
                        List(arr.length()) { arr.optInt(it) }
                    } ?: emptyList()
                    CustomEqPreset(
                        id = id,
                        name = name,
                        bandLevelsMb = pBands,
                        bassBoost = o.optInt("bassBoost", 0),
                        virtualizer = o.optInt("virtualizer", 0),
                        loudnessGainMb = o.optInt("loudnessGainMb", 0),
                    )
                }
            } else emptyList()
            EqualizerConfig(
                enabled = j.optBoolean("enabled", false),
                presetKey = j.optString("presetKey", "flat"),
                bandLevelsMb = bands,
                bassBoost = j.optInt("bassBoost", 0).coerceIn(0, 1000),
                virtualizer = j.optInt("virtualizer", 0).coerceIn(0, 1000),
                loudnessGainMb = j.optInt("loudnessGainMb", 0).coerceIn(0, 1500),
                customPresets = customList,
            )
        } catch (_: Throwable) {
            EqualizerConfig()
        }
    }

    fun encodeEqualizerConfig(cfg: EqualizerConfig): String {
        val customArr = JSONArray()
        cfg.customPresets.forEach { p ->
            customArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("bandLevelsMb", JSONArray(p.bandLevelsMb))
                    put("bassBoost", p.bassBoost)
                    put("virtualizer", p.virtualizer)
                    put("loudnessGainMb", p.loudnessGainMb)
                }
            )
        }
        return JSONObject().apply {
            put("enabled", cfg.enabled)
            put("presetKey", cfg.presetKey)
            put("bandLevelsMb", JSONArray(cfg.bandLevelsMb))
            put("bassBoost", cfg.bassBoost)
            put("virtualizer", cfg.virtualizer)
            put("loudnessGainMb", cfg.loudnessGainMb)
            put("customPresets", customArr)
        }.toString()
    }

    fun decodeSearchHistory(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }.take(8)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun encodeSearchHistory(items: List<String>): String =
        JSONArray(items.take(8)).toString()
}

/**
 * Jetpack DataStore Preferences store with automatic one-time migration from legacy SharedPreferences ("velour_prefs").
 * Uses a canonical file path registry so multiple ViewModel/Service instances share one DataStore handle safely.
 */
class VelourPreferences private constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settingsFlow: Flow<Settings> = dataStore.data.map { prefs ->
        VelourJsonCodecs.decodeSettings(prefs[KEY_SETTINGS])
    }

    suspend fun loadSettings(): Settings {
        val prefs = dataStore.data.first()
        return VelourJsonCodecs.decodeSettings(prefs[KEY_SETTINGS])
    }

    suspend fun saveSettings(settings: Settings) {
        val encoded = VelourJsonCodecs.encodeSettings(settings)
        dataStore.edit { prefs ->
            prefs[KEY_SETTINGS] = encoded
        }
    }

    suspend fun loadLastOpenedTab(): NavId? {
        val prefs = dataStore.data.first()
        return NavId.fromKey(prefs[KEY_LAST_TAB])
    }

    suspend fun saveLastOpenedTab(navId: NavId) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_TAB] = navId.key
        }
    }

    suspend fun loadSearchHistory(): List<String> {
        val prefs = dataStore.data.first()
        return VelourJsonCodecs.decodeSearchHistory(prefs[KEY_SEARCH])
    }

    suspend fun saveSearchHistory(items: List<String>) {
        val encoded = VelourJsonCodecs.encodeSearchHistory(items)
        dataStore.edit { prefs ->
            prefs[KEY_SEARCH] = encoded
        }
    }

    suspend fun loadEqualizerConfig(): EqualizerConfig {
        val prefs = dataStore.data.first()
        return VelourJsonCodecs.decodeEqualizerConfig(prefs[KEY_EQ])
    }

    suspend fun saveEqualizerConfig(cfg: EqualizerConfig) {
        val encoded = VelourJsonCodecs.encodeEqualizerConfig(cfg)
        dataStore.edit { prefs ->
            prefs[KEY_EQ] = encoded
        }
    }

    suspend fun loadLastSyncMeta(): SyncMetaSnapshot {
        val prefs = dataStore.data.first()
        return SyncMetaSnapshot(
            lastSyncAt = prefs[KEY_SYNC_AT] ?: 0L,
            lastMediaGeneration = prefs[KEY_SYNC_GEN] ?: -1L,
            added = prefs[KEY_SYNC_ADDED] ?: 0,
            updated = prefs[KEY_SYNC_UPDATED] ?: 0,
            missing = prefs[KEY_SYNC_MISSING] ?: 0,
            total = prefs[KEY_SYNC_TOTAL] ?: 0,
        )
    }

    suspend fun saveLastSyncMeta(meta: SyncMetaSnapshot) {
        dataStore.edit { prefs ->
            prefs[KEY_SYNC_AT] = meta.lastSyncAt
            prefs[KEY_SYNC_GEN] = meta.lastMediaGeneration
            prefs[KEY_SYNC_ADDED] = meta.added
            prefs[KEY_SYNC_UPDATED] = meta.updated
            prefs[KEY_SYNC_MISSING] = meta.missing
            prefs[KEY_SYNC_TOTAL] = meta.total
        }
    }

    suspend fun consumeLegacySessionJson(): String? {
        val prefs = dataStore.data.first()
        val raw = prefs[KEY_SESSION] ?: return null
        dataStore.edit { it.remove(KEY_SESSION) }
        return raw
    }

    companion object {
        const val PREFS_NAME = "velour_prefs"
        private const val DATASTORE_NAME = "velour_preferences"

        private val KEY_SETTINGS = stringPreferencesKey("velour_settings")
        private val KEY_SESSION = stringPreferencesKey("velour_session")
        private val KEY_SEARCH = stringPreferencesKey("velour_search")
        private val KEY_EQ = stringPreferencesKey("velour_eq")
        private val KEY_LAST_TAB = stringPreferencesKey("velour_last_tab")
        private val KEY_SYNC_AT = longPreferencesKey("sync_last_at")
        private val KEY_SYNC_GEN = longPreferencesKey("sync_last_gen")
        private val KEY_SYNC_ADDED = intPreferencesKey("sync_last_added")
        private val KEY_SYNC_UPDATED = intPreferencesKey("sync_last_updated")
        private val KEY_SYNC_MISSING = intPreferencesKey("sync_last_missing")
        private val KEY_SYNC_TOTAL = intPreferencesKey("sync_last_total")

        private val instances = ConcurrentHashMap<String, VelourPreferences>()

        fun get(context: Context): VelourPreferences {
            val appContext = context.applicationContext
            val targetFile = appContext.preferencesDataStoreFile(DATASTORE_NAME)
            return instances.getOrPut(targetFile.absolutePath) {
                val store = PreferenceDataStoreFactory.create(
                    migrations = listOf(SharedPreferencesMigration(appContext, PREFS_NAME)),
                    produceFile = { targetFile },
                )
                VelourPreferences(store)
            }
        }

        fun createForTest(file: File, context: Context? = null): VelourPreferences {
            return instances.getOrPut(file.absolutePath) {
                val migrations = if (context != null) {
                    listOf(SharedPreferencesMigration(context.applicationContext, PREFS_NAME))
                } else emptyList()
                val store = PreferenceDataStoreFactory.create(
                    migrations = migrations,
                    produceFile = { file },
                )
                VelourPreferences(store)
            }
        }
    }
}
