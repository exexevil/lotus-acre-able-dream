package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns

data class ImportedAudioMeta(
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Double,
    val trackNo: Int?,
    val mime: String,
    val displayName: String,
    val sizeBytes: Long,
    val artBytes: ByteArray?,
)

object AudioMetadataReader {
    fun read(context: Context, uri: Uri): ImportedAudioMeta? {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment ?: "Audio"
        var sizeBytes = 0L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

        val mime = resolver.getType(uri) ?: "audio/*"
        val isAudio = mime.startsWith("audio/") ||
            Regex("\\.(mp3|flac|wav|aac|m4a|ogg|opus)$", RegexOption.IGNORE_CASE).containsMatchIn(displayName)
        if (!isAudio) return null

        val (nameArtist, nameTitle) = titleFromFileName(displayName)
        var title = ""
        var artist = ""
        var album = ""
        var durationSec = 0.0
        var trackNo: Int? = null
        var artBytes: ByteArray? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty().trim()
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            durationSec = durMs / 1000.0
            val trackRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            trackNo = trackRaw?.substringBefore('/')?.trim()?.toIntOrNull()
            artBytes = retriever.embeddedPicture
        } catch (_: Throwable) {
            // Fall back to filename metadata when container tags are unreadable.
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }

        return ImportedAudioMeta(
            title = title.ifBlank { nameTitle.ifBlank { "Unknown title" } },
            artist = artist.ifBlank { nameArtist.ifBlank { "Unknown artist" } },
            album = album.ifBlank { "Unknown album" },
            durationSec = durationSec,
            trackNo = trackNo,
            mime = mime,
            displayName = displayName,
            sizeBytes = sizeBytes,
            artBytes = artBytes,
        )
    }

    fun readFile(file: java.io.File): ImportedAudioMeta? {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        val displayName = file.name
        val sizeBytes = file.length()
        val mime = FileRepository.mimeFor(file)
        val isAudio = mime.startsWith("audio/") ||
            Regex("\\.(mp3|flac|wav|aac|m4a|ogg|opus|wma|amr|aiff)$", RegexOption.IGNORE_CASE).containsMatchIn(displayName)
        if (!isAudio) return null

        val (nameArtist, nameTitle) = titleFromFileName(displayName)
        var title = ""
        var artist = ""
        var album = ""
        var durationSec = 0.0
        var trackNo: Int? = null
        var artBytes: ByteArray? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty().trim()
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            durationSec = durMs / 1000.0
            val trackRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            trackNo = trackRaw?.substringBefore('/')?.trim()?.toIntOrNull()
            artBytes = retriever.embeddedPicture
        } catch (_: Throwable) {
            // Fall back to filename metadata when container tags are unreadable.
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }

        return ImportedAudioMeta(
            title = title.ifBlank { nameTitle.ifBlank { "Unknown title" } },
            artist = artist.ifBlank { nameArtist.ifBlank { "Unknown artist" } },
            album = album.ifBlank { "Unknown album" },
            durationSec = durationSec,
            trackNo = trackNo,
            mime = mime,
            displayName = displayName,
            sizeBytes = sizeBytes,
            artBytes = artBytes,
        )
    }
}
