package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.Playlist
import com.example.data.RepeatMode
import com.example.data.SessionState
import com.example.data.Settings
import com.example.data.SortKey
import com.example.data.Track
import com.example.data.VelourDatabase
import com.example.data.VelourJsonCodecs
import com.example.data.VelourPreferences
import com.example.data.computeLibraryDerived
import com.example.playback.CustomEqPreset
import com.example.playback.EqualizerConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VelourDataAndStorageTest {

    private fun appContext(): Context = ApplicationProvider.getApplicationContext()

    private fun syntheticTrack(i: Int): Track = Track(
        id = "track-$i",
        title = "Composition $i",
        artist = "Artist ${i % 40}",
        album = "Record ${i % 120}",
        folder = "Folder ${i % 12}",
        duration = 160.0 + (i % 90),
        trackNo = (i % 12) + 1,
        mime = "audio/mp4",
        addedAt = 1_700_000_000L + i,
        playCount = i % 15,
        lastPlayed = if (i % 3 == 0) 1_700_010_000L + i else 0L,
        lastPosition = if (i % 5 == 0) 35.0 else 0.0,
        favorite = i % 7 == 0,
        origin = "media",
        artPath = null,
        sourcePath = "/storage/emulated/0/Music/track_$i.m4a",
        mediaId = 10_000L + i,
    )

    @Test
    fun sqliteMigration_v1ToV3PreservesTracksAndCreatesRelationalQueueTables() {
        val ctx = appContext()
        val dbName = "velour_mig_${UUID.randomUUID()}.db"
        val dbFile = ctx.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create a schema matching DB_VERSION = 1 cleanly
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { rawDb ->
            rawDb.version = 1
            rawDb.execSQL(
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
            rawDb.execSQL(
                """
                CREATE TABLE playlists (
                    id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    track_ids TEXT NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                """
                INSERT INTO tracks VALUES (
                    'legacy-1', 'Old Song', 'Old Artist', 'Old Album', 'Downloads',
                    205.0, 2, 'audio/mpeg', 1700000000, 4, 1700001000, 12.0, 1, 'import', NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                """
                INSERT INTO playlists VALUES ('pl-1', 'Favorites Mix', 1700000500, '["legacy-1"]')
                """.trimIndent()
            )
        }

        val upgraded = VelourDatabase(ctx, dbName)
        try {
            val tracks = upgraded.allTracks()
            assertEquals(1, tracks.size)
            assertEquals("legacy-1", tracks.first().id)
            assertEquals("Old Song", tracks.first().title)
            assertTrue(tracks.first().favorite)
            assertNull(tracks.first().lyricsPath)

            val playlists = upgraded.allPlaylists()
            assertEquals(1, playlists.size)
            assertEquals(listOf("legacy-1"), playlists.first().trackIds)

            // Verify v3 relational queue_entries + playback_session tables operate immediately
            val session = SessionState(
                queueIds = listOf("legacy-1"),
                index = 0,
                position = 44.5,
                shuffle = false,
                repeat = RepeatMode.ONE,
                speed = 1.15f,
                wasPlaying = false,
                currentTrackId = "legacy-1",
            )
            upgraded.saveSession(session)
            val loaded = upgraded.loadSession()
            assertNotNull(loaded)
            assertEquals(listOf("legacy-1"), loaded!!.queueIds)
            assertEquals(44.5, loaded.position, 0.001)
            assertEquals(RepeatMode.ONE, loaded.repeat)
        } finally {
            upgraded.close()
            dbFile.delete()
        }
    }

    @Test
    fun preferencesMigration_migratesSharedPreferencesAndLegacySessionCleanly() = runTest {
        val ctx = appContext()
        val legacyPrefs = ctx.getSharedPreferences(VelourPreferences.PREFS_NAME, Context.MODE_PRIVATE)
        legacyPrefs.edit().clear().commit()

        val legacySettings = Settings(
            crossfadeMs = 2000,
            sort = SortKey.ARTIST,
            rememberLastTab = true,
            startupTab = com.example.data.NavId.ALBUMS,
        )
        val legacyEq = EqualizerConfig(
            enabled = true,
            presetKey = "custom_1",
            bandLevelsMb = listOf(300, 100, 0, 200, 400),
            bassBoost = 350,
            customPresets = listOf(CustomEqPreset(id = "custom_1", name = "Warm Studio", bandLevelsMb = listOf(300, 100, 0, 200, 400))),
        )
        val legacySession = SessionState(
            queueIds = listOf("t1", "t2", "t3"),
            index = 1,
            position = 88.25,
            shuffle = true,
            repeat = RepeatMode.ALL,
            speed = 1.0f,
            wasPlaying = false,
            currentTrackId = "t2",
        )

        legacyPrefs.edit()
            .putString("velour_settings", VelourJsonCodecs.encodeSettings(legacySettings))
            .putString("velour_eq", VelourJsonCodecs.encodeEqualizerConfig(legacyEq))
            .putString("velour_search", VelourJsonCodecs.encodeSearchHistory(listOf("miles", "ambient")))
            .putString("velour_last_tab", "playlists")
            .putString("velour_session", VelourJsonCodecs.encodeSession(legacySession))
            .putLong("sync_last_at", 123456789L)
            .putInt("sync_last_total", 42)
            .commit()

        val dsFile = File(ctx.filesDir, "test_prefs_${UUID.randomUUID()}.preferences_pb")
        val dbName = "velour_sess_mig_${UUID.randomUUID()}.db"
        val db = VelourDatabase(ctx, dbName)
        try {
            val store = VelourPreferences.createForTest(dsFile, ctx)
            val migratedSettings = store.loadSettings()
            val migratedEq = store.loadEqualizerConfig()
            val migratedHistory = store.loadSearchHistory()
            val migratedTab = store.loadLastOpenedTab()
            val migratedSync = store.loadLastSyncMeta()
            val legacySessionJson = store.consumeLegacySessionJson()

            assertEquals(2000, migratedSettings.crossfadeMs)
            assertEquals(SortKey.ARTIST, migratedSettings.sort)
            assertTrue(migratedSettings.rememberLastTab)
            assertTrue(migratedEq.enabled)
            assertEquals("Warm Studio", migratedEq.customPresets.first().name)
            assertEquals(listOf("miles", "ambient"), migratedHistory)
            assertEquals(com.example.data.NavId.PLAYLISTS, migratedTab)
            assertEquals(42, migratedSync.total)
            assertNotNull(legacySessionJson)

            // Import legacy session into SQLite v3 tables and verify one-time consumption
            val importedSession = db.loadSession(legacySessionJson)
            assertNotNull(importedSession)
            assertEquals(listOf("t1", "t2", "t3"), importedSession!!.queueIds)
            assertEquals(1, importedSession.index)
            assertEquals(88.25, importedSession.position, 0.001)
            assertNull(store.consumeLegacySessionJson())
        } finally {
            db.close()
            ctx.getDatabasePath(dbName).delete()
            dsFile.delete()
        }
    }

    @Test
    fun benchmark_scale500_2000_5000TracksAndLargeQueuePersistence() {
        val ctx = appContext()
        val counts = listOf(500, 2000, 5000)
        for (n in counts) {
            val dbName = "bench_${n}_${UUID.randomUUID()}.db"
            val db = VelourDatabase(ctx, dbName)
            try {
                val tracks = List(n) { syntheticTrack(it) }

                val t0 = System.nanoTime()
                db.putTracksBatch(tracks)
                val insertMs = (System.nanoTime() - t0) / 1_000_000.0

                val t1 = System.nanoTime()
                val loaded = db.allTracks()
                val readMs = (System.nanoTime() - t1) / 1_000_000.0

                val t2 = System.nanoTime()
                val derived = computeLibraryDerived(loaded, Settings())
                val derivedMs = (System.nanoTime() - t2) / 1_000_000.0

                val queueSize = minOf(n, 1000)
                val session = SessionState(
                    queueIds = loaded.take(queueSize).map { it.id },
                    index = queueSize / 2,
                    position = 55.0,
                    shuffle = false,
                    repeat = RepeatMode.OFF,
                    speed = 1f,
                    wasPlaying = false,
                    currentTrackId = loaded[queueSize / 2].id,
                )
                val t3 = System.nanoTime()
                db.saveSession(session)
                val saveSessionMs = (System.nanoTime() - t3) / 1_000_000.0

                val t4 = System.nanoTime()
                val loadedSession = db.loadSession()
                val loadSessionMs = (System.nanoTime() - t4) / 1_000_000.0

                assertEquals(n, loaded.size)
                assertEquals(n, derived.sortedSongs.size)
                assertEquals(queueSize, loadedSession?.queueIds?.size)

                println(
                    "[BENCHMARK] n=$n insertMs=%.2f readMs=%.2f derivedMs=%.2f saveSessionMs=%.2f loadSessionMs=%.2f"
                        .format(insertMs, readMs, derivedMs, saveSessionMs, loadSessionMs)
                )
            } finally {
                db.close()
                ctx.getDatabasePath(dbName).delete()
            }
        }
    }
}
