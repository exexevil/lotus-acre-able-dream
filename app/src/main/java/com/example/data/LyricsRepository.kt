package com.example.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * Offline lyrics resolver & cache supporting:
 * 1. Manually linked / imported local lyric files (stored in private storage)
 * 2. Sidecar .lrc/.txt files next to the audio file
 * 3. Normalized title/artist matching in Music/Lyrics, Lyrics, and Download
 * 4. Embedded ID3v2 USLT unsynchronized lyrics frames inside MP3 files
 */
object LyricsRepository {
    private val cache = object : LruCache<String, ParsedLyrics>(48) {}

    fun getCached(trackId: String): ParsedLyrics? = cache.get(trackId)

    fun invalidate(trackId: String? = null) {
        if (trackId == null) cache.evictAll() else cache.remove(trackId)
    }

    suspend fun loadLyricsForTrack(
        context: Context,
        db: VelourDatabase,
        track: Track,
        autoDetect: Boolean,
    ): ParsedLyrics? = withContext(Dispatchers.IO) {
        cache.get(track.id)?.let { return@withContext it }

        // 1. Manually linked / imported lyrics (always preferred)
        val link = db.getLyricsLink(track.id) ?: (track.lyricsPath?.let { it to (track.lyricsSource ?: "imported") })
        if (link != null) {
            val file = File(link.first)
            if (file.exists() && file.length() > 0L) {
                val parsed = readAndParse(file, source = link.second)
                if (!parsed.isEmpty) {
                    cache.put(track.id, parsed)
                    return@withContext parsed
                }
            }
        }

        if (!autoDetect) return@withContext null

        val sourceFile = track.sourcePath?.let { File(it) }?.takeIf { it.exists() }

        // 2. Sidecar .lrc / .txt file next to audio file
        if (sourceFile != null) {
            val parent = sourceFile.parentFile
            val base = sourceFile.nameWithoutExtension
            if (parent != null && parent.canRead()) {
                for (ext in listOf("lrc", "LRC", "txt")) {
                    val candidate = File(parent, "$base.$ext")
                    if (candidate.exists() && candidate.isFile && candidate.canRead()) {
                        val parsed = readAndParse(candidate, source = "local")
                        if (!parsed.isEmpty) {
                            cache.put(track.id, parsed)
                            return@withContext parsed
                        }
                    }
                }
            }
        }

        // 3. Normalized title/artist matching in common local lyrics folders
        val matchedFile = findNormalizedLrcFile(track, sourceFile?.parentFile)
        if (matchedFile != null) {
            val parsed = readAndParse(matchedFile, source = "matched")
            if (!parsed.isEmpty) {
                cache.put(track.id, parsed)
                return@withContext parsed
            }
        }

        // 4. Embedded ID3v2 USLT frame inside MP3 audio file
        val audioFile = sourceFile ?: db.audioFileFor(track.id).takeIf { it.exists() }
        if (audioFile != null && audioFile.exists() && audioFile.canRead()) {
            val embeddedText = extractEmbeddedId3Lyrics(audioFile)
            if (!embeddedText.isNullOrBlank()) {
                val parsed = LrcParser.parse(embeddedText, source = "embedded", path = audioFile.absolutePath)
                if (!parsed.isEmpty) {
                    cache.put(track.id, parsed)
                    return@withContext parsed
                }
            }
        }

        null
    }

    suspend fun importLyricsFromUri(
        context: Context,
        db: VelourDatabase,
        trackId: String,
        uri: Uri,
    ): Result<ParsedLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(StandardCharsets.UTF_8)
            } ?: error("Could not read selected lyrics file.")
            val isLrc = raw.contains(Regex("\\[\\d{1,3}:\\d{2}"))
            val ext = if (isLrc) "lrc" else "txt"
            val dest = db.lyricsFileFor(trackId, ext)
            dest.writeText(raw, StandardCharsets.UTF_8)
            val parsed = LrcParser.parse(raw, source = "imported", path = dest.absolutePath)
            if (parsed.isEmpty) error("That file doesn't contain any readable lyrics.")
            db.saveLyricsLink(trackId, dest.absolutePath, "imported")
            cache.put(trackId, parsed)
            parsed
        }
    }

    suspend fun linkLocalLyricsFile(
        db: VelourDatabase,
        trackId: String,
        file: File,
    ): Result<ParsedLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || !file.canRead()) error("Lyrics file is not accessible.")
            val raw = file.readText(StandardCharsets.UTF_8)
            val ext = if (file.extension.equals("lrc", ignoreCase = true)) "lrc" else "txt"
            val dest = db.lyricsFileFor(trackId, ext)
            dest.writeText(raw, StandardCharsets.UTF_8)
            val parsed = LrcParser.parse(raw, source = "linked", path = dest.absolutePath)
            if (parsed.isEmpty) error("No lyrics found in selected file.")
            db.saveLyricsLink(trackId, dest.absolutePath, "linked")
            cache.put(trackId, parsed)
            parsed
        }
    }

    suspend fun unlinkLyrics(db: VelourDatabase, trackId: String) = withContext(Dispatchers.IO) {
        db.deleteLyricsLink(trackId)
        cache.remove(trackId)
    }

    private fun readAndParse(file: File, source: String): ParsedLyrics {
        return try {
            val bytes = file.readBytes()
            val text = decodeSmartUtf(bytes)
            LrcParser.parse(text, source = source, path = file.absolutePath)
        } catch (_: Throwable) {
            ParsedLyrics(source = source, path = file.absolutePath)
        }
    }

    private fun decodeSmartUtf(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun normalizeToken(s: String): String =
        s.lowercase()
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), "")
            .trim()

    private fun findNormalizedLrcFile(track: Track, audioParent: File?): File? {
        val normTitle = normalizeToken(track.title)
        if (normTitle.length < 3) return null
        val normArtist = normalizeToken(track.artist)
            .takeIf { it.isNotBlank() && it != "unknownartist" }

        val root = Environment.getExternalStorageDirectory()
        val searchDirs = buildList {
            if (audioParent != null) add(audioParent)
            add(File(root, "Music/Lyrics"))
            add(File(root, "Lyrics"))
            add(File(root, "Music"))
            add(File(root, Environment.DIRECTORY_DOWNLOADS))
        }.distinctBy { it.absolutePath }.filter { it.exists() && it.isDirectory && it.canRead() }

        var bestMatch: File? = null
        var bestScore = 0

        for (dir in searchDirs) {
            val files = dir.listFiles { f ->
                f.isFile && (f.extension.equals("lrc", ignoreCase = true) || f.extension.equals("txt", ignoreCase = true))
            } ?: continue
            for (f in files) {
                val baseNorm = normalizeToken(f.nameWithoutExtension)
                if (baseNorm.isEmpty()) continue
                val isLrc = f.extension.equals("lrc", ignoreCase = true)
                var score = 0
                if (normArtist != null && baseNorm == "$normArtist$normTitle") {
                    score = 100
                } else if (normArtist != null && baseNorm == "$normTitle$normArtist") {
                    score = 95
                } else if (baseNorm == normTitle) {
                    score = 80
                } else if (normArtist != null && baseNorm.contains(normArtist) && baseNorm.contains(normTitle)) {
                    score = 70
                }
                if (score > 0 && isLrc) score += 10
                if (score > bestScore) {
                    bestScore = score
                    bestMatch = f
                }
            }
            if (bestScore >= 100) return bestMatch
        }
        return bestMatch
    }

    /**
     * Minimal, safe ID3v2.3 / v2.4 USLT frame extractor so embedded MP3 lyrics work
     * completely offline with zero external tag-parsing dependencies.
     */
    private fun extractEmbeddedId3Lyrics(file: File): String? {
        return try {
            RandomAccessFile(file, "r").use { raf ->
                if (raf.length() < 16L) return null
                val header = ByteArray(10)
                raf.readFully(header)
                if (header[0].toInt().toChar() != 'I' ||
                    header[1].toInt().toChar() != 'D' ||
                    header[2].toInt().toChar() != '3'
                ) return null

                val majorVersion = header[3].toInt() and 0xFF
                if (majorVersion != 3 && majorVersion != 4) return null
                val tagSize = syncSafeInt(header, 6)
                val limit = (10 + tagSize).coerceAtMost(minOf(raf.length(), 2_000_000L).toInt())

                while (raf.filePointer + 10 < limit) {
                    val frameHeader = ByteArray(10)
                    raf.readFully(frameHeader)
                    val frameId = String(frameHeader, 0, 4, Charsets.ISO_8859_1)
                    if (frameId.all { it == '\u0000' }) break
                    val frameSize = if (majorVersion == 4) {
                        syncSafeInt(frameHeader, 4)
                    } else {
                        ((frameHeader[4].toInt() and 0xFF) shl 24) or
                            ((frameHeader[5].toInt() and 0xFF) shl 16) or
                            ((frameHeader[6].toInt() and 0xFF) shl 8) or
                            (frameHeader[7].toInt() and 0xFF)
                    }
                    if (frameSize <= 0 || raf.filePointer + frameSize > limit) break
                    if (frameId == "USLT") {
                        val payload = ByteArray(frameSize)
                        raf.readFully(payload)
                        return parseUsltPayload(payload)
                    } else {
                        raf.seek(raf.filePointer + frameSize)
                    }
                }
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseUsltPayload(data: ByteArray): String? {
        if (data.size < 5) return null
        val encoding = data[0].toInt() and 0xFF
        val charset: Charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> StandardCharsets.UTF_8
            else -> StandardCharsets.UTF_8
        }
        // Skip encoding (1 byte) + language (3 bytes) + content descriptor (null-terminated)
        var pos = 4
        if (encoding == 1 || encoding == 2) {
            while (pos + 1 < data.size) {
                if (data[pos] == 0.toByte() && data[pos + 1] == 0.toByte()) {
                    pos += 2
                    break
                }
                pos += 2
            }
        } else {
            while (pos < data.size) {
                if (data[pos] == 0.toByte()) {
                    pos += 1
                    break
                }
                pos += 1
            }
        }
        if (pos >= data.size) return null
        return String(data, pos, data.size - pos, charset).trim().takeIf { it.isNotEmpty() }
    }

    private fun syncSafeInt(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0x7F) shl 21) or
            ((buf[offset + 1].toInt() and 0x7F) shl 14) or
            ((buf[offset + 2].toInt() and 0x7F) shl 7) or
            (buf[offset + 3].toInt() and 0x7F)
}
