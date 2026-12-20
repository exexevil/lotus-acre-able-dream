package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class VelourDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val appContext = context.applicationContext
    val audioDir: File = File(appContext.filesDir, "audio").apply { mkdirs() }
    val artDir: File = File(appContext.filesDir, "art").apply { mkdirs() }
    val lyricsDir: File = File(appContext.filesDir, "lyrics").apply { mkdirs() }
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE tracks (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT NOT NULL,
                folder TEXT NOT NULL,
                duration REAL NOT NULL,
                track_no INTEGER,
                mime TEXT NOT NULL,
                added_at INTEGER NOT NULL,
                play_count INTEGER NOT NULL,
                last_played INTEGER NOT NULL,
                last_position REAL NOT NULL,
                favorite INTEGER NOT NULL,
                origin TEXT NOT NULL,
                art_path TEXT,
                source_path TEXT,
                media_id INTEGER,
                date_modified INTEGER NOT NULL DEFAULT 0,
                size_bytes INTEGER NOT NULL DEFAULT 0,
                is_missing INTEGER NOT NULL DEFAULT 0,
                lyrics_path TEXT,
                lyrics_source TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE playlists (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                track_ids TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE lyrics_links (
                track_id TEXT PRIMARY KEY,
                path TEXT NOT NULL,
                source TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            val alters = listOf(
                "ALTER TABLE tracks ADD COLUMN source_path TEXT",
                "ALTER TABLE tracks ADD COLUMN media_id INTEGER",
                "ALTER TABLE tracks ADD COLUMN date_modified INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE tracks ADD COLUMN size_bytes INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE tracks ADD COLUMN is_missing INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE tracks ADD COLUMN lyrics_path TEXT",
                "ALTER TABLE tracks ADD COLUMN lyrics_source TEXT",
            )
            alters.forEach { sql ->
                runCatching { db.execSQL(sql) }
            }
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS lyrics_links (
                    track_id TEXT PRIMARY KEY,
                    path TEXT NOT NULL,
                    source TEXT NOT NULL,
                    updated_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    fun audioFileFor(id: String): File {
        val safe = id.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(audioDir, "$safe.bin")
    }

    fun artFileFor(id: String): File {
        val safe = id.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(artDir, "$safe.jpg")
    }

    /**
     * Removes any previously generated built-in demo sketches and their private files
     * without touching any user-imported songs or device files.
     */
    fun purgeDemoSketches(): Set<String> {
        val removedIds = mutableSetOf<String>()
        val db = writableDatabase
        db.rawQuery(
            "SELECT id, art_path FROM tracks WHERE origin = ? OR id IN (?, ?, ?, ?)",
            arrayOf("sketch", "sketch-brass", "sketch-night", "sketch-tide", "sketch-lantern"),
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val artPath = if (c.isNull(1)) null else c.getString(1)
                removedIds.add(id)
                audioFileFor(id).delete()
                artFileFor(id).delete()
                if (!artPath.isNullOrBlank()) {
                    val f = File(artPath)
                    if (f.absolutePath.startsWith(appContext.filesDir.absolutePath)) {
                        f.delete()
                    }
                }
            }
        }
        // Clean orphan sketch files even if DB rows were already removed
        LEGACY_SKETCH_IDS.forEach { legacyId ->
            audioFileFor(legacyId).takeIf { it.exists() }?.delete()
            artFileFor(legacyId).takeIf { it.exists() }?.delete()
            removedIds.add(legacyId)
        }
        db.delete(
            "tracks",
            "origin = ? OR id IN (?, ?, ?, ?)",
            arrayOf("sketch", "sketch-brass", "sketch-night", "sketch-tide", "sketch-lantern"),
        )
        // Strip removed sketch IDs from existing playlists
        val playlists = allPlaylists()
        playlists.forEach { p ->
            val filtered = p.trackIds.filterNot { it in removedIds }
            if (filtered.size != p.trackIds.size) {
                putPlaylist(p.copy(trackIds = filtered))
            }
        }
        // Strip removed sketch IDs from saved playback session
        loadSession()?.let { sess ->
            val filtered = sess.queueIds.filterNot { it in removedIds }
            if (filtered.size != sess.queueIds.size) {
                if (filtered.isEmpty()) {
                    clearSession()
                } else {
                    saveSession(sess.copy(queueIds = filtered, index = sess.index.coerceIn(0, filtered.lastIndex)))
                }
            }
        }
        return removedIds
    }

    fun allTracks(): List<Track> {
        val out = mutableListOf<Track>()
        readableDatabase.rawQuery("SELECT * FROM tracks", null).use { c ->
            fun optString(col: String): String? {
                val idx = c.getColumnIndex(col)
                return if (idx < 0 || c.isNull(idx)) null else c.getString(idx)
            }
            fun optLong(col: String): Long? {
                val idx = c.getColumnIndex(col)
                return if (idx < 0 || c.isNull(idx)) null else c.getLong(idx)
            }
            fun optInt(col: String): Int? {
                val idx = c.getColumnIndex(col)
                return if (idx < 0 || c.isNull(idx)) null else c.getInt(idx)
            }
            while (c.moveToNext()) {
                out.add(
                    Track(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        artist = c.getString(c.getColumnIndexOrThrow("artist")),
                        album = c.getString(c.getColumnIndexOrThrow("album")),
                        folder = c.getString(c.getColumnIndexOrThrow("folder")),
                        duration = c.getDouble(c.getColumnIndexOrThrow("duration")),
                        trackNo = optInt("track_no"),
                        mime = c.getString(c.getColumnIndexOrThrow("mime")),
                        addedAt = c.getLong(c.getColumnIndexOrThrow("added_at")),
                        playCount = c.getInt(c.getColumnIndexOrThrow("play_count")),
                        lastPlayed = c.getLong(c.getColumnIndexOrThrow("last_played")),
                        lastPosition = c.getDouble(c.getColumnIndexOrThrow("last_position")),
                        favorite = c.getInt(c.getColumnIndexOrThrow("favorite")) != 0,
                        origin = c.getString(c.getColumnIndexOrThrow("origin")),
                        artPath = optString("art_path"),
                        sourcePath = optString("source_path"),
                        mediaId = optLong("media_id"),
                        dateModified = optLong("date_modified") ?: 0L,
                        sizeBytes = optLong("size_bytes") ?: 0L,
                        isMissing = (optInt("is_missing") ?: 0) != 0,
                        lyricsPath = optString("lyrics_path"),
                        lyricsSource = optString("lyrics_source"),
                    )
                )
            }
        }
        return out
    }

    fun putTrack(track: Track) {
        val cv = ContentValues().apply {
            put("id", track.id)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("folder", track.folder)
            put("duration", track.duration)
            if (track.trackNo != null) put("track_no", track.trackNo) else putNull("track_no")
            put("mime", track.mime)
            put("added_at", track.addedAt)
            put("play_count", track.playCount)
            put("last_played", track.lastPlayed)
            put("last_position", track.lastPosition)
            put("favorite", if (track.favorite) 1 else 0)
            put("origin", track.origin)
            if (track.artPath != null) put("art_path", track.artPath) else putNull("art_path")
            if (track.sourcePath != null) put("source_path", track.sourcePath) else putNull("source_path")
            if (track.mediaId != null) put("media_id", track.mediaId) else putNull("media_id")
            put("date_modified", track.dateModified)
            put("size_bytes", track.sizeBytes)
            put("is_missing", if (track.isMissing) 1 else 0)
            if (track.lyricsPath != null) put("lyrics_path", track.lyricsPath) else putNull("lyrics_path")
            if (track.lyricsSource != null) put("lyrics_source", track.lyricsSource) else putNull("lyrics_source")
        }
        writableDatabase.insertWithOnConflict("tracks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun putTracksBatch(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            tracks.forEach { putTrack(it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun setTrackMissing(id: String, missing: Boolean) {
        val cv = ContentValues().apply { put("is_missing", if (missing) 1 else 0) }
        writableDatabase.update("tracks", cv, "id = ?", arrayOf(id))
    }

    fun lyricsFileFor(trackId: String, ext: String = "lrc"): File {
        val safe = trackId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(lyricsDir, "$safe.$ext")
    }

    fun saveLyricsLink(trackId: String, path: String, source: String) {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("track_id", trackId)
            put("path", path)
            put("source", source)
            put("updated_at", now)
        }
        writableDatabase.insertWithOnConflict("lyrics_links", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        val tcv = ContentValues().apply {
            put("lyrics_path", path)
            put("lyrics_source", source)
        }
        writableDatabase.update("tracks", tcv, "id = ?", arrayOf(trackId))
    }

    fun getLyricsLink(trackId: String): Pair<String, String>? {
        readableDatabase.rawQuery(
            "SELECT path, source FROM lyrics_links WHERE track_id = ?",
            arrayOf(trackId),
        ).use { c ->
            if (c.moveToFirst()) {
                return c.getString(0) to c.getString(1)
            }
        }
        return null
    }

    fun deleteLyricsLink(trackId: String) {
        writableDatabase.delete("lyrics_links", "track_id = ?", arrayOf(trackId))
        val tcv = ContentValues().apply {
            putNull("lyrics_path")
            putNull("lyrics_source")
        }
        writableDatabase.update("tracks", tcv, "id = ?", arrayOf(trackId))
        // Clean private imported lyric copies only
        lyricsFileFor(trackId, "lrc").delete()
        lyricsFileFor(trackId, "txt").delete()
    }

    fun patchFavorite(id: String, favorite: Boolean) {
        val cv = ContentValues().apply { put("favorite", if (favorite) 1 else 0) }
        writableDatabase.update("tracks", cv, "id = ?", arrayOf(id))
    }

    fun patchPosition(id: String, position: Double) {
        val cv = ContentValues().apply { put("last_position", position) }
        writableDatabase.update("tracks", cv, "id = ?", arrayOf(id))
    }

    fun patchPlayed(id: String, playCount: Int, lastPlayed: Long) {
        val cv = ContentValues().apply {
            put("play_count", playCount)
            put("last_played", lastPlayed)
            put("last_position", 0.0)
        }
        writableDatabase.update("tracks", cv, "id = ?", arrayOf(id))
    }

    fun deleteTrack(id: String) {
        writableDatabase.delete("tracks", "id = ?", arrayOf(id))
        writableDatabase.delete("lyrics_links", "track_id = ?", arrayOf(id))
        audioFileFor(id).delete()
        artFileFor(id).delete()
        lyricsFileFor(id, "lrc").delete()
        lyricsFileFor(id, "txt").delete()
    }

    fun clearTracks() {
        writableDatabase.delete("tracks", null, null)
        audioDir.listFiles()?.forEach { it.delete() }
        artDir.listFiles()?.forEach { it.delete() }
    }

    fun allPlaylists(): List<Playlist> {
        val out = mutableListOf<Playlist>()
        readableDatabase.rawQuery("SELECT * FROM playlists ORDER BY created_at ASC", null).use { c ->
            while (c.moveToNext()) {
                val idsJson = c.getString(c.getColumnIndexOrThrow("track_ids"))
                val arr = try { JSONArray(idsJson) } catch (_: Throwable) { JSONArray() }
                val ids = List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }
                out.add(
                    Playlist(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        trackIds = ids,
                    )
                )
            }
        }
        return out
    }

    fun putPlaylist(playlist: Playlist) {
        val arr = JSONArray()
        playlist.trackIds.forEach { arr.put(it) }
        val cv = ContentValues().apply {
            put("id", playlist.id)
            put("name", playlist.name)
            put("created_at", playlist.createdAt)
            put("track_ids", arr.toString())
        }
        writableDatabase.insertWithOnConflict("playlists", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deletePlaylist(id: String) {
        writableDatabase.delete("playlists", "id = ?", arrayOf(id))
    }

    fun loadSettings(): Settings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return Settings()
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

    fun saveSettings(s: Settings) {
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
        prefs.edit().putString(KEY_SETTINGS, j.toString()).apply()
    }

    fun loadLastOpenedTab(): NavId? = NavId.fromKey(prefs.getString(KEY_LAST_TAB, null))

    fun saveLastOpenedTab(navId: NavId) {
        prefs.edit().putString(KEY_LAST_TAB, navId.key).apply()
    }

    fun loadSession(): SessionState? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return try {
            val j = JSONObject(raw)
            val arr = j.optJSONArray("queueIds") ?: return null
            val ids = List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }
            if (ids.isEmpty()) return null
            SessionState(
                queueIds = ids,
                index = j.optInt("index", 0),
                position = j.optDouble("position", 0.0),
                shuffle = j.optBoolean("shuffle", false),
                repeat = RepeatMode.fromKey(j.optString("repeat", "off")),
                speed = j.optDouble("speed", 1.0).toFloat().coerceIn(0.75f, 2f),
                wasPlaying = j.optBoolean("wasPlaying", false),
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun saveSession(session: SessionState) {
        val j = JSONObject().apply {
            put("queueIds", JSONArray(session.queueIds))
            put("index", session.index)
            put("position", session.position)
            put("shuffle", session.shuffle)
            put("repeat", session.repeat.key)
            put("speed", session.speed.toDouble())
            put("wasPlaying", session.wasPlaying)
        }
        prefs.edit().putString(KEY_SESSION, j.toString()).apply()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    fun loadSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }.take(8)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveSearchHistory(items: List<String>) {
        prefs.edit().putString(KEY_SEARCH, JSONArray(items.take(8)).toString()).apply()
    }

    fun loadEqualizerConfig(): com.example.playback.EqualizerConfig {
        val raw = prefs.getString(KEY_EQ, null) ?: return com.example.playback.EqualizerConfig()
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
                    com.example.playback.CustomEqPreset(
                        id = id,
                        name = name,
                        bandLevelsMb = pBands,
                        bassBoost = o.optInt("bassBoost", 0),
                        virtualizer = o.optInt("virtualizer", 0),
                        loudnessGainMb = o.optInt("loudnessGainMb", 0),
                    )
                }
            } else emptyList()
            com.example.playback.EqualizerConfig(
                enabled = j.optBoolean("enabled", false),
                presetKey = j.optString("presetKey", "flat"),
                bandLevelsMb = bands,
                bassBoost = j.optInt("bassBoost", 0).coerceIn(0, 1000),
                virtualizer = j.optInt("virtualizer", 0).coerceIn(0, 1000),
                loudnessGainMb = j.optInt("loudnessGainMb", 0).coerceIn(0, 1500),
                customPresets = customList,
            )
        } catch (_: Throwable) {
            com.example.playback.EqualizerConfig()
        }
    }

    fun saveEqualizerConfig(cfg: com.example.playback.EqualizerConfig) {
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
        val j = JSONObject().apply {
            put("enabled", cfg.enabled)
            put("presetKey", cfg.presetKey)
            put("bandLevelsMb", JSONArray(cfg.bandLevelsMb))
            put("bassBoost", cfg.bassBoost)
            put("virtualizer", cfg.virtualizer)
            put("loudnessGainMb", cfg.loudnessGainMb)
            put("customPresets", customArr)
        }
        prefs.edit().putString(KEY_EQ, j.toString()).apply()
    }

    fun loadLastSyncMeta(): SyncMetaSnapshot = SyncMetaSnapshot(
        lastSyncAt = prefs.getLong(KEY_SYNC_AT, 0L),
        lastMediaGeneration = prefs.getLong(KEY_SYNC_GEN, -1L),
        added = prefs.getInt(KEY_SYNC_ADDED, 0),
        updated = prefs.getInt(KEY_SYNC_UPDATED, 0),
        missing = prefs.getInt(KEY_SYNC_MISSING, 0),
        total = prefs.getInt(KEY_SYNC_TOTAL, 0),
    )

    fun saveLastSyncMeta(meta: SyncMetaSnapshot) {
        prefs.edit()
            .putLong(KEY_SYNC_AT, meta.lastSyncAt)
            .putLong(KEY_SYNC_GEN, meta.lastMediaGeneration)
            .putInt(KEY_SYNC_ADDED, meta.added)
            .putInt(KEY_SYNC_UPDATED, meta.updated)
            .putInt(KEY_SYNC_MISSING, meta.missing)
            .putInt(KEY_SYNC_TOTAL, meta.total)
            .apply()
    }

    companion object {
        private const val DB_NAME = "velour.db"
        private const val DB_VERSION = 2
        private const val PREFS_NAME = "velour_prefs"
        private const val KEY_SETTINGS = "velour_settings"
        private const val KEY_SESSION = "velour_session"
        private const val KEY_SEARCH = "velour_search"
        private const val KEY_EQ = "velour_eq"
        private const val KEY_SYNC_AT = "sync_last_at"
        private const val KEY_SYNC_GEN = "sync_last_gen"
        private const val KEY_SYNC_ADDED = "sync_last_added"
        private const val KEY_SYNC_UPDATED = "sync_last_updated"
        private const val KEY_SYNC_MISSING = "sync_last_missing"
        private const val KEY_SYNC_TOTAL = "sync_last_total"
        private const val KEY_LAST_TAB = "velour_last_tab"
        private val LEGACY_SKETCH_IDS = listOf(
            "sketch-brass",
            "sketch-night",
            "sketch-tide",
            "sketch-lantern",
        )
    }
}

data class SyncMetaSnapshot(
    val lastSyncAt: Long = 0L,
    val lastMediaGeneration: Long = -1L,
    val added: Int = 0,
    val updated: Int = 0,
    val missing: Int = 0,
    val total: Int = 0,
)
