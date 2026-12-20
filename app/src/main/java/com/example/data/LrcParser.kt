package com.example.data

import androidx.compose.runtime.Immutable

/**
 * Represents a single parsed lyric line.
 * [timeMs] is null for unsynchronized plain text lines.
 */
@Immutable
data class LyricLine(
    val timeMs: Long?,
    val text: String,
)

@Immutable
data class ParsedLyrics(
    val lines: List<LyricLine> = emptyList(),
    val isSynced: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val offsetMs: Long = 0L,
    val source: String = "",
    val path: String? = null,
) {
    val isEmpty: Boolean get() = lines.isEmpty()
}

/**
 * Reliable offline LRC / plain-text lyrics parser supporting:
 * - Standard [mm:ss.xx], [mm:ss.xxx], [mm:ss:xx], and [mm:ss] timestamps
 * - Multiple timestamps per single lyric line
 * - Metadata tags: [ti:], [ar:], [al:], [offset:]
 * - UTF-8 BOM, Unicode, Bengali, English, and multilingual text
 * - Graceful skipping of malformed tags and empty lines
 */
object LrcParser {
    private val TAG_REGEX = Regex("\\[([^\\[\\]]*)]")
    private val TIME_REGEX = Regex("^(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?$")
    private val META_REGEX = Regex("^([a-zA-Z]{2,8}):(.*)$")

    fun parse(rawContent: String, source: String = "lrc", path: String? = null): ParsedLyrics {
        val cleaned = rawContent.removePrefix("\uFEFF")
        if (cleaned.isBlank()) return ParsedLyrics(source = source, path = path)

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var offsetMs = 0L

        val timedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<LyricLine>()

        cleaned.lineSequence().forEach { originalLine ->
            val line = originalLine.trim()
            if (line.isEmpty()) return@forEach

            val matches = TAG_REGEX.findAll(line).toList()
            if (matches.isEmpty()) {
                plainLines.add(LyricLine(timeMs = null, text = line))
                return@forEach
            }

            val timestamps = mutableListOf<Long>()
            var lastTagEnd = 0
            var onlyMetadata = true

            for (match in matches) {
                val inner = match.groupValues[1].trim()
                val timeMs = parseTimestampMs(inner)
                if (timeMs != null) {
                    timestamps.add(timeMs)
                    onlyMetadata = false
                    lastTagEnd = match.range.last + 1
                    continue
                }
                val meta = META_REGEX.matchEntire(inner)
                if (meta != null) {
                    val key = meta.groupValues[1].lowercase()
                    val value = meta.groupValues[2].trim()
                    when (key) {
                        "ti" -> if (value.isNotEmpty()) title = value
                        "ar" -> if (value.isNotEmpty()) artist = value
                        "al" -> if (value.isNotEmpty()) album = value
                        "offset" -> value.toLongOrNull()?.let { offsetMs = it }
                    }
                    lastTagEnd = match.range.last + 1
                    continue
                }
                // Unknown or malformed bracketed tag: leave text intact if it follows
                if (match.range.first == lastTagEnd) {
                    lastTagEnd = match.range.last + 1
                }
            }

            val text = if (lastTagEnd <= line.length) line.substring(lastTagEnd).trim() else ""
            if (timestamps.isNotEmpty()) {
                // Keep empty timestamped lines only as subtle instrumental breaks if text is non-empty
                if (text.isNotEmpty()) {
                    for (ts in timestamps) {
                        timedLines.add(LyricLine(timeMs = ts, text = text))
                    }
                }
            } else if (!onlyMetadata && text.isNotEmpty()) {
                plainLines.add(LyricLine(timeMs = null, text = text))
            }
        }

        return if (timedLines.isNotEmpty()) {
            // Apply [offset:] tag: positive offset makes lyrics appear earlier
            val adjusted = timedLines
                .map { line ->
                    val raw = line.timeMs ?: 0L
                    line.copy(timeMs = (raw - offsetMs).coerceAtLeast(0L))
                }
                .sortedBy { it.timeMs ?: 0L }
            ParsedLyrics(
                lines = adjusted,
                isSynced = true,
                title = title,
                artist = artist,
                album = album,
                offsetMs = offsetMs,
                source = source,
                path = path,
            )
        } else {
            ParsedLyrics(
                lines = plainLines,
                isSynced = false,
                title = title,
                artist = artist,
                album = album,
                offsetMs = offsetMs,
                source = source,
                path = path,
            )
        }
    }

    /**
     * Binary search for the active lyric line index given playback position in milliseconds.
     * Returns -1 before the first timestamped line or for unsynchronized lyrics.
     */
    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        if (lines.first().timeMs == null) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val ts = lines[mid].timeMs ?: 0L
            if (ts <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    private fun parseTimestampMs(raw: String): Long? {
        val m = TIME_REGEX.matchEntire(raw) ?: return null
        val minutes = m.groupValues[1].toLongOrNull() ?: return null
        val seconds = m.groupValues[2].toLongOrNull() ?: return null
        if (seconds >= 60L) return null
        val fracRaw = m.groupValues[3]
        val millis = when (fracRaw.length) {
            0 -> 0L
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return (minutes * 60_000L) + (seconds * 1_000L) + millis
    }
}
