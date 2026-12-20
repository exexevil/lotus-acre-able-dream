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
                art_path TEXT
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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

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
            while (c.moveToNext()) {
                val trackNo = if (c.isNull(c.getColumnIndexOrThrow("track_no"))) null
                else c.getInt(c.getColumnIndexOrThrow("track_no"))
                val artPath = if (c.isNull(c.getColumnIndexOrThrow("art_path"))) null
                else c.getString(c.getColumnIndexOrThrow("art_path"))
                out.add(
                    Track(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        artist = c.getString(c.getColumnIndexOrThrow("artist")),
                        album = c.getString(c.getColumnIndexOrThrow("album")),
                        folder = c.getString(c.getColumnIndexOrThrow("folder")),
                        duration = c.getDouble(c.getColumnIndexOrThrow("duration")),
                        trackNo = trackNo,
                        mime = c.getString(c.getColumnIndexOrThrow("mime")),
                        addedAt = c.getLong(c.getColumnIndexOrThrow("added_at")),
                        playCount = c.getInt(c.getColumnIndexOrThrow("play_count")),
                        lastPlayed = c.getLong(c.getColumnIndexOrThrow("last_played")),
                        lastPosition = c.getDouble(c.getColumnIndexOrThrow("last_position")),
                        favorite = c.getInt(c.getColumnIndexOrThrow("favorite")) != 0,
                        origin = c.getString(c.getColumnIndexOrThrow("origin")),
                        artPath = artPath,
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
        }
        writableDatabase.insertWithOnConflict("tracks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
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
        audioFileFor(id).delete()
        artFileFor(id).delete()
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
                miniOpacity = j.optDouble("miniOpacity", d.miniOpacity.toDouble()).toFloat().coerceIn(0.45f, 0.96f),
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
        }
        prefs.edit().putString(KEY_SETTINGS, j.toString()).apply()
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

    companion object {
        private const val DB_NAME = "velour.db"
        private const val DB_VERSION = 1
        private const val PREFS_NAME = "velour_prefs"
        private const val KEY_SETTINGS = "velour_settings"
        private const val KEY_SESSION = "velour_session"
        private const val KEY_SEARCH = "velour_search"
        private val LEGACY_SKETCH_IDS = listOf(
            "sketch-brass",
            "sketch-night",
            "sketch-tide",
            "sketch-lantern",
        )
    }
}
