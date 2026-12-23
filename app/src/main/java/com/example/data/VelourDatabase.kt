package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import java.io.File

class VelourDatabase(
    context: Context,
    dbName: String? = DB_NAME,
) : SQLiteOpenHelper(context.applicationContext, dbName, null, DB_VERSION) {

    private val appContext = context.applicationContext
    val audioDir: File = File(appContext.filesDir, "audio").apply { mkdirs() }
    val artDir: File = File(appContext.filesDir, "art").apply { mkdirs() }
    val lyricsDir: File = File(appContext.filesDir, "lyrics").apply { mkdirs() }
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        if (db.path != ":memory:") {
            db.enableWriteAheadLogging()
        }
        runCatching {
            db.rawQuery("PRAGMA synchronous=NORMAL", null).use { }
            db.rawQuery("PRAGMA temp_store=MEMORY", null).use { }
        }
    }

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
        createQueueTables(db)
        createIndexes(db)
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
        if (oldVersion < 3) {
            createQueueTables(db)
            createIndexes(db)
        }
    }

    private fun createQueueTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS queue_entries (
                position INTEGER PRIMARY KEY,
                track_id TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playback_session (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                current_index INTEGER NOT NULL DEFAULT 0,
                current_track_id TEXT,
                position_sec REAL NOT NULL DEFAULT 0.0,
                shuffle INTEGER NOT NULL DEFAULT 0,
                repeat_mode TEXT NOT NULL DEFAULT 'off',
                speed REAL NOT NULL DEFAULT 1.0,
                was_playing INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tracks_media_id ON tracks(media_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tracks_source_path ON tracks(source_path)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tracks_last_played ON tracks(last_played DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tracks_album_artist ON tracks(album, artist)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_queue_entries_track_id ON queue_entries(track_id)")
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
        val playlists = allPlaylists()
        playlists.forEach { p ->
            val filtered = p.trackIds.filterNot { it in removedIds }
            if (filtered.size != p.trackIds.size) {
                putPlaylist(p.copy(trackIds = filtered))
            }
        }
        loadSession()?.let { sess ->
            val filtered = sess.queueIds.filterNot { it in removedIds }
            if (filtered.size != sess.queueIds.size) {
                if (filtered.isEmpty()) {
                    clearSession()
                } else {
                    val newIdx = sess.index.coerceIn(0, filtered.lastIndex)
                    saveSession(
                        sess.copy(
                            queueIds = filtered,
                            index = newIdx,
                            currentTrackId = filtered[newIdx],
                        )
                    )
                }
            }
        }
        return removedIds
    }

    fun allTracks(): List<Track> {
        val out = mutableListOf<Track>()
        readableDatabase.rawQuery("SELECT * FROM tracks", null).use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val titleIdx = c.getColumnIndexOrThrow("title")
            val artistIdx = c.getColumnIndexOrThrow("artist")
            val albumIdx = c.getColumnIndexOrThrow("album")
            val folderIdx = c.getColumnIndexOrThrow("folder")
            val durationIdx = c.getColumnIndexOrThrow("duration")
            val trackNoIdx = c.getColumnIndex("track_no")
            val mimeIdx = c.getColumnIndexOrThrow("mime")
            val addedAtIdx = c.getColumnIndexOrThrow("added_at")
            val playCountIdx = c.getColumnIndexOrThrow("play_count")
            val lastPlayedIdx = c.getColumnIndexOrThrow("last_played")
            val lastPosIdx = c.getColumnIndexOrThrow("last_position")
            val favIdx = c.getColumnIndexOrThrow("favorite")
            val originIdx = c.getColumnIndexOrThrow("origin")
            val artIdx = c.getColumnIndex("art_path")
            val sourceIdx = c.getColumnIndex("source_path")
            val mediaIdIdx = c.getColumnIndex("media_id")
            val dateModIdx = c.getColumnIndex("date_modified")
            val sizeIdx = c.getColumnIndex("size_bytes")
            val missingIdx = c.getColumnIndex("is_missing")
            val lyricsPathIdx = c.getColumnIndex("lyrics_path")
            val lyricsSrcIdx = c.getColumnIndex("lyrics_source")

            while (c.moveToNext()) {
                out.add(
                    Track(
                        id = c.getString(idIdx),
                        title = c.getString(titleIdx),
                        artist = c.getString(artistIdx),
                        album = c.getString(albumIdx),
                        folder = c.getString(folderIdx),
                        duration = c.getDouble(durationIdx),
                        trackNo = if (trackNoIdx < 0 || c.isNull(trackNoIdx)) null else c.getInt(trackNoIdx),
                        mime = c.getString(mimeIdx),
                        addedAt = c.getLong(addedAtIdx),
                        playCount = c.getInt(playCountIdx),
                        lastPlayed = c.getLong(lastPlayedIdx),
                        lastPosition = c.getDouble(lastPosIdx),
                        favorite = c.getInt(favIdx) != 0,
                        origin = c.getString(originIdx),
                        artPath = if (artIdx < 0 || c.isNull(artIdx)) null else c.getString(artIdx),
                        sourcePath = if (sourceIdx < 0 || c.isNull(sourceIdx)) null else c.getString(sourceIdx),
                        mediaId = if (mediaIdIdx < 0 || c.isNull(mediaIdIdx)) null else c.getLong(mediaIdIdx),
                        dateModified = if (dateModIdx < 0 || c.isNull(dateModIdx)) 0L else c.getLong(dateModIdx),
                        sizeBytes = if (sizeIdx < 0 || c.isNull(sizeIdx)) 0L else c.getLong(sizeIdx),
                        isMissing = if (missingIdx < 0 || c.isNull(missingIdx)) false else c.getInt(missingIdx) != 0,
                        lyricsPath = if (lyricsPathIdx < 0 || c.isNull(lyricsPathIdx)) null else c.getString(lyricsPathIdx),
                        lyricsSource = if (lyricsSrcIdx < 0 || c.isNull(lyricsSrcIdx)) null else c.getString(lyricsSrcIdx),
                    )
                )
            }
        }
        return out
    }

    fun putTrack(track: Track) {
        putTracksBatch(listOf(track))
    }

    fun putTracksBatch(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val db = writableDatabase
        val sql =
            """
            INSERT OR REPLACE INTO tracks (
                id, title, artist, album, folder, duration, track_no, mime,
                added_at, play_count, last_played, last_position, favorite, origin,
                art_path, source_path, media_id, date_modified, size_bytes, is_missing,
                lyrics_path, lyrics_source
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        db.beginTransaction()
        val stmt = db.compileStatement(sql)
        try {
            for (t in tracks) {
                stmt.clearBindings()
                stmt.bindString(1, t.id)
                stmt.bindString(2, t.title)
                stmt.bindString(3, t.artist)
                stmt.bindString(4, t.album)
                stmt.bindString(5, t.folder)
                stmt.bindDouble(6, t.duration)
                if (t.trackNo != null) stmt.bindLong(7, t.trackNo.toLong()) else stmt.bindNull(7)
                stmt.bindString(8, t.mime)
                stmt.bindLong(9, t.addedAt)
                stmt.bindLong(10, t.playCount.toLong())
                stmt.bindLong(11, t.lastPlayed)
                stmt.bindDouble(12, t.lastPosition)
                stmt.bindLong(13, if (t.favorite) 1L else 0L)
                stmt.bindString(14, t.origin)
                if (t.artPath != null) stmt.bindString(15, t.artPath) else stmt.bindNull(15)
                if (t.sourcePath != null) stmt.bindString(16, t.sourcePath) else stmt.bindNull(16)
                if (t.mediaId != null) stmt.bindLong(17, t.mediaId) else stmt.bindNull(17)
                stmt.bindLong(18, t.dateModified)
                stmt.bindLong(19, t.sizeBytes)
                stmt.bindLong(20, if (t.isMissing) 1L else 0L)
                if (t.lyricsPath != null) stmt.bindString(21, t.lyricsPath) else stmt.bindNull(21)
                if (t.lyricsSource != null) stmt.bindString(22, t.lyricsSource) else stmt.bindNull(22)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            stmt.close()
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
            val idIdx = c.getColumnIndexOrThrow("id")
            val nameIdx = c.getColumnIndexOrThrow("name")
            val createdIdx = c.getColumnIndexOrThrow("created_at")
            val idsIdx = c.getColumnIndexOrThrow("track_ids")
            while (c.moveToNext()) {
                val idsJson = c.getString(idsIdx)
                val arr = try { JSONArray(idsJson) } catch (_: Throwable) { JSONArray() }
                val ids = List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }
                out.add(
                    Playlist(
                        id = c.getString(idIdx),
                        name = c.getString(nameIdx),
                        createdAt = c.getLong(createdIdx),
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

    fun loadSession(legacyFallbackJson: String? = null): SessionState? {
        val db = readableDatabase
        val queueIds = ArrayList<String>()
        db.rawQuery("SELECT track_id FROM queue_entries ORDER BY position ASC", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                if (!id.isNullOrBlank()) queueIds.add(id)
            }
        }

        if (queueIds.isNotEmpty()) {
            var index = 0
            var currentTrackId: String? = queueIds.first()
            var position = 0.0
            var shuffle = false
            var repeat = RepeatMode.OFF
            var speed = 1f
            var wasPlaying = false

            db.rawQuery(
                "SELECT current_index, current_track_id, position_sec, shuffle, repeat_mode, speed, was_playing FROM playback_session WHERE id = 1",
                null,
            ).use { c ->
                if (c.moveToFirst()) {
                    index = c.getInt(0).coerceIn(0, queueIds.lastIndex)
                    currentTrackId = if (c.isNull(1)) queueIds[index] else c.getString(1)
                    position = c.getDouble(2).coerceAtLeast(0.0)
                    shuffle = c.getInt(3) != 0
                    repeat = RepeatMode.fromKey(c.getString(4))
                    speed = c.getFloat(5).coerceIn(0.75f, 2f)
                    wasPlaying = c.getInt(6) != 0
                }
            }
            return SessionState(
                queueIds = queueIds,
                index = index,
                position = position,
                shuffle = shuffle,
                repeat = repeat,
                speed = speed,
                wasPlaying = wasPlaying,
                currentTrackId = currentTrackId,
            )
        }

        // One-time import from legacy SharedPreferences/DataStore JSON session
        val legacyRaw = legacyFallbackJson ?: prefs.getString(KEY_SESSION, null)
        val imported = VelourJsonCodecs.decodeSession(legacyRaw) ?: return null
        saveSession(imported)
        if (prefs.contains(KEY_SESSION)) {
            prefs.edit().remove(KEY_SESSION).apply()
        }
        return imported
    }

    fun saveSession(session: SessionState) {
        if (session.queueIds.isEmpty()) {
            clearSession()
            return
        }
        val db = writableDatabase
        val safeIdx = session.index.coerceIn(0, session.queueIds.lastIndex)
        val safeCurrentId = session.currentTrackId ?: session.queueIds[safeIdx]
        val insertEntrySql = "INSERT INTO queue_entries (position, track_id) VALUES (?, ?)"
        db.beginTransaction()
        val entryStmt = db.compileStatement(insertEntrySql)
        try {
            db.delete("queue_entries", null, null)
            session.queueIds.forEachIndexed { pos, trackId ->
                entryStmt.clearBindings()
                entryStmt.bindLong(1, pos.toLong())
                entryStmt.bindString(2, trackId)
                entryStmt.executeInsert()
            }
            val cv = ContentValues().apply {
                put("id", 1)
                put("current_index", safeIdx)
                put("current_track_id", safeCurrentId)
                put("position_sec", session.position.coerceAtLeast(0.0))
                put("shuffle", if (session.shuffle) 1 else 0)
                put("repeat_mode", session.repeat.key)
                put("speed", session.speed.coerceIn(0.75f, 2f))
                put("was_playing", if (session.wasPlaying) 1 else 0)
                put("updated_at", System.currentTimeMillis())
            }
            db.insertWithOnConflict("playback_session", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            entryStmt.close()
            db.endTransaction()
        }
        if (prefs.contains(KEY_SESSION)) {
            prefs.edit().remove(KEY_SESSION).apply()
        }
    }

    fun clearSession() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("queue_entries", null, null)
            db.delete("playback_session", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (prefs.contains(KEY_SESSION)) {
            prefs.edit().remove(KEY_SESSION).apply()
        }
    }

    fun loadSettings(): Settings =
        VelourJsonCodecs.decodeSettings(prefs.getString(KEY_SETTINGS, null))

    fun saveSettings(s: Settings) {
        prefs.edit().putString(KEY_SETTINGS, VelourJsonCodecs.encodeSettings(s)).apply()
    }

    fun loadLastOpenedTab(): NavId? = NavId.fromKey(prefs.getString(KEY_LAST_TAB, null))

    fun saveLastOpenedTab(navId: NavId) {
        prefs.edit().putString(KEY_LAST_TAB, navId.key).apply()
    }

    fun loadSearchHistory(): List<String> =
        VelourJsonCodecs.decodeSearchHistory(prefs.getString(KEY_SEARCH, null))

    fun saveSearchHistory(items: List<String>) {
        prefs.edit().putString(KEY_SEARCH, VelourJsonCodecs.encodeSearchHistory(items)).apply()
    }

    fun loadEqualizerConfig(): com.example.playback.EqualizerConfig =
        VelourJsonCodecs.decodeEqualizerConfig(prefs.getString(KEY_EQ, null))

    fun saveEqualizerConfig(cfg: com.example.playback.EqualizerConfig) {
        prefs.edit().putString(KEY_EQ, VelourJsonCodecs.encodeEqualizerConfig(cfg)).apply()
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
        private const val DB_VERSION = 3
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
