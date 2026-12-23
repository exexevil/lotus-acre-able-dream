package com.example

import com.example.data.LrcParser
import com.example.data.M3uPlaylistCodec
import com.example.data.RepeatMode
import com.example.data.SessionState
import com.example.data.Settings
import com.example.data.Track
import com.example.data.computeInSampleSize
import com.example.data.computeLibraryDerived
import com.example.data.restoreValidSession
import com.example.playback.EqPresets
import com.example.ui.components.ArtworkCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VelourPlaybackLogicTest {

    private fun sampleTrack(
        id: String,
        title: String = "Title $id",
        artist: String = "Artist $id",
        album: String = "Album $id",
        duration: Double = 185.0,
        sourcePath: String? = "/storage/emulated/0/Music/$id.flac",
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        folder = "Music",
        duration = duration,
        trackNo = 1,
        mime = "audio/flac",
        addedAt = 1_700_000_000L,
        playCount = 0,
        lastPlayed = 0L,
        lastPosition = 0.0,
        favorite = false,
        origin = "media",
        artPath = null,
        sourcePath = sourcePath,
    )

    @Test
    fun restoreValidSession_preservesDuplicateTrackOccurrenceAndPosition() {
        val session = SessionState(
            queueIds = listOf("a", "b", "c", "b", "d"),
            index = 3,
            position = 42.5,
            shuffle = true,
            repeat = RepeatMode.ALL,
            speed = 1.25f,
            wasPlaying = true,
            currentTrackId = "b",
        )
        // Deleting index 0 ("a") and index 2 ("c") should anchor to the second "b" (now index 1)
        val restored = restoreValidSession(session, knownIds = setOf("b", "d"))
        assertNotNull(restored)
        assertEquals(listOf("b", "b", "d"), restored!!.queueIds)
        assertEquals(1, restored.index)
        assertEquals("b", restored.currentTrackId)
        assertEquals(42.5, restored.position, 0.001)
        assertTrue(restored.shuffle)
        assertEquals(RepeatMode.ALL, restored.repeat)
        assertEquals(1.25f, restored.speed, 0.001f)
    }

    @Test
    fun restoreValidSession_advancesToNextRemainingTrackAndResetsPositionWhenActiveRemoved() {
        val session = SessionState(
            queueIds = listOf("a", "b", "c", "d"),
            index = 1,
            position = 64.0,
            shuffle = false,
            repeat = RepeatMode.OFF,
            speed = 1f,
            wasPlaying = false,
            currentTrackId = "b",
        )
        val restored = restoreValidSession(session, knownIds = setOf("a", "c", "d"))
        assertNotNull(restored)
        assertEquals(listOf("a", "c", "d"), restored!!.queueIds)
        assertEquals(1, restored.index) // "c"
        assertEquals("c", restored.currentTrackId)
        assertEquals(0.0, restored.position, 0.001)
    }

    @Test
    fun restoreValidSession_returnsNullWhenAllTracksMissing() {
        val session = SessionState(
            queueIds = listOf("x", "y"),
            index = 0,
            position = 12.0,
            shuffle = false,
            repeat = RepeatMode.OFF,
            speed = 1f,
            wasPlaying = false,
        )
        assertNull(restoreValidSession(session, knownIds = setOf("a", "b")))
        assertNull(restoreValidSession(null, knownIds = setOf("a")))
    }

    @Test
    fun m3uCodec_roundTripsByPathFilenameAndExtInfMetadata() {
        val t1 = sampleTrack(id = "t1", title = "Midnight", artist = "Nora", sourcePath = "/music/01.flac")
        val t2 = sampleTrack(id = "t2", title = "Harbor", artist = "Sol", sourcePath = "/other/folder/harbor_mix.mp3")
        val t3 = sampleTrack(id = "t3", title = "Echoes", artist = "Kiran", sourcePath = null)

        val exported = M3uPlaylistCodec.export("Late Night", listOf(t1, t2))
        assertTrue(exported.startsWith("#EXTM3U"))
        assertTrue(exported.contains("#PLAYLIST:Late Night"))

        val m3uInput = "\uFEFF" + """
            #EXTM3U
            #PLAYLIST:Imported Mix
            #EXTINF:185,Nora - Midnight
            /music/01.flac
            #EXTINF:200,Sol - Harbor
            C:\Users\Phone\harbor_mix.mp3
            #EXTINF:240,Kiran - Echoes
            /missing/renamed/track99.wav
        """.trimIndent()

        val (name, ids) = M3uPlaylistCodec.parseTrackIds(m3uInput, listOf(t1, t2, t3))
        assertEquals("Imported Mix", name)
        assertEquals(listOf("t1", "t2", "t3"), ids)
    }

    @Test
    fun lrcParser_handlesMultistampOffsetUnicodeAndBinarySearch() {
        val lrc = "\uFEFF" + """
            [ti:সন্ধ্যা তারা]
            [ar:রবীন্দ্র]
            [offset:500]
            [00:10.00][00:30.50]Repeated chorus line
            [00:20.250]আলো ছায়ার খেলা
        """.trimIndent()

        val parsed = LrcParser.parse(lrc)
        assertTrue(parsed.isSynced)
        assertEquals("সন্ধ্যা তারা", parsed.title)
        assertEquals("রবীন্দ্র", parsed.artist)
        assertEquals(500L, parsed.offsetMs)
        assertEquals(3, parsed.lines.size)
        // Offset 500ms shifts timestamps earlier by 500ms
        assertEquals(9_500L, parsed.lines[0].timeMs)
        assertEquals(19_750L, parsed.lines[1].timeMs)
        assertEquals(30_000L, parsed.lines[2].timeMs)

        assertEquals(-1, LrcParser.findActiveIndex(parsed.lines, 5_000L))
        assertEquals(0, LrcParser.findActiveIndex(parsed.lines, 9_500L))
        assertEquals(1, LrcParser.findActiveIndex(parsed.lines, 25_000L))
        assertEquals(2, LrcParser.findActiveIndex(parsed.lines, 40_000L))
    }

    @Test
    fun covers_inSampleSizeAndArtworkCacheBucketsWorkCleanly() {
        assertEquals(1, computeInSampleSize(400, 400, 400, 400))
        assertEquals(2, computeInSampleSize(1024, 1024, 384, 384))
        assertEquals(4, computeInSampleSize(2400, 2400, 384, 384))

        assertEquals(192, ArtworkCache.bucketFor(96))
        assertEquals(192, ArtworkCache.bucketFor(192))
        assertEquals(384, ArtworkCache.bucketFor(256))
        assertEquals(384, ArtworkCache.bucketFor(384))
        assertEquals(768, ArtworkCache.bucketFor(512))
        assertTrue(ArtworkCache.maxSizeKb() in (12 * 1024)..(48 * 1024))
    }

    @Test
    fun eqPresets_interpolatesAndClampsAcrossArbitraryBandCounts() {
        val bassBoost = EqPresets.byKey("bass_boost")!!
        val freqs5 = listOf(60, 230, 910, 3600, 14000)
        val freqs10 = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

        val mb5 = EqPresets.evaluateMb(bassBoost.curve, freqs5, minMb = -1500, maxMb = 1500)
        val mb10 = EqPresets.evaluateMb(bassBoost.curve, freqs10, minMb = -600, maxMb = 600)

        assertEquals(5, mb5.size)
        assertEquals(650, mb5[0]) // +6.5 dB at 60 Hz
        assertEquals(10, mb10.size)
        assertTrue(mb10.all { it in -600..600 })
        // Clamped maxMb at 600 mB for sub-bass anchor
        assertEquals(600, mb10[0])
    }

    @Test
    fun computeLibraryDerived_hidesFilteredFoldersAndShortTracks() {
        val tracks = listOf(
            sampleTrack("keep", duration = 200.0).copy(folder = "Albums", favorite = true, playCount = 3),
            sampleTrack("short", duration = 8.0).copy(folder = "Albums"),
            sampleTrack("hidden", duration = 210.0).copy(folder = "VoiceNotes"),
        )
        val settings = Settings(minDuration = 30, hiddenFolders = listOf("VoiceNotes"))
        val derived = computeLibraryDerived(tracks, settings)
        assertEquals(listOf("keep"), derived.visibleTracks.map { it.id })
        assertEquals(listOf("keep"), derived.favorites.map { it.id })
        assertEquals(listOf("Albums"), derived.folders.map { it.folder })
        assertFalse(derived.sortedSongs.any { it.id == "hidden" })
    }
}
