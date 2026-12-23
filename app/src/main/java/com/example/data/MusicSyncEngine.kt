package com.example.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import androidx.compose.runtime.Immutable
import com.example.permissions.PermissionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

enum class SyncPhase { IDLE, SCANNING, DONE, ERROR, NO_PERMISSION }

@Immutable
data class SyncStatus(
    val phase: SyncPhase = SyncPhase.IDLE,
    val message: String = "Ready to sync",
    val totalDiscovered: Int = 0,
    val added: Int = 0,
    val updated: Int = 0,
    val missing: Int = 0,
    val lastSyncAt: Long = 0L,
)

@Immutable
data class SyncResult(
    val tracks: List<Track>,
    val added: Int,
    val updated: Int,
    val missing: Int,
    val totalDiscovered: Int,
    val skippedUnchanged: Boolean = false,
)

/**
 * Automatic MediaStore + custom folder music synchronization engine.
 * Features:
 * - Incremental sync using MediaStore.getGeneration() on API 30+, with dateModified/size fallback
 * - Scoped storage safe MediaStore queries & API 29+ ContentResolver.loadThumbnail extraction
 * - O(1) bucketed rename detection without full O(N^2) scans
 * - Preserves favorites, playlists, play counts, last played, last position, and lyrics links
 * - Marks disappeared files as missing instead of deleting user data or original files
 * - Debounced ContentObserver for live device media change detection
 */
class MusicSyncEngine(
    context: Context,
    private val db: VelourDatabase,
    private val prefs: VelourPreferences = VelourPreferences.get(context),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeSyncJob: Job? = null
    private var debounceJob: Job? = null
    private var observer: ContentObserver? = null

    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    init {
        scope.launch {
            val meta = prefs.loadLastSyncMeta()
            if (_status.value.phase == SyncPhase.IDLE) {
                _status.value = SyncStatus(
                    phase = SyncPhase.IDLE,
                    message = if (meta.lastSyncAt > 0L) "Up to date" else "Not synced yet",
                    totalDiscovered = meta.total,
                    added = meta.added,
                    updated = meta.updated,
                    missing = meta.missing,
                    lastSyncAt = meta.lastSyncAt,
                )
            }
        }
    }

    fun registerObserver(onChangeTriggered: () -> Unit) {
        if (observer != null) return
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                debounceJob?.cancel()
                debounceJob = scope.launch {
                    delay(2_500L)
                    if (isActive) onChangeTriggered()
                }
            }
        }
        runCatching {
            appContext.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                obs,
            )
            observer = obs
        }
    }

    fun unregisterObserver() {
        debounceJob?.cancel()
        observer?.let { runCatching { appContext.contentResolver.unregisterContentObserver(it) } }
        observer = null
    }

    fun cancelActive() {
        activeSyncJob?.cancel()
        activeSyncJob = null
    }

    suspend fun sync(
        existingTracks: List<Track>,
        selectedFolders: List<String>,
        lightweightArt: Boolean,
        forceFull: Boolean = false,
    ): SyncResult = withContext(Dispatchers.IO) {
        if (!PermissionManager.hasMediaAudioAccess(appContext) && !PermissionManager.hasAllFilesAccess(appContext)) {
            _status.value = _status.value.copy(
                phase = SyncPhase.NO_PERMISSION,
                message = "Grant audio access to sync device music",
            )
            return@withContext SyncResult(existingTracks, 0, 0, existingTracks.count { it.isMissing }, existingTracks.size)
        }

        _status.value = _status.value.copy(phase = SyncPhase.SCANNING, message = "Checking device music…")

        val lastMeta = prefs.loadLastSyncMeta()
        val currentGen = currentMediaGeneration()
        if (!forceFull &&
            currentGen >= 0L &&
            lastMeta.lastMediaGeneration == currentGen &&
            selectedFolders.isEmpty() &&
            existingTracks.isNotEmpty()
        ) {
            val now = System.currentTimeMillis()
            _status.value = SyncStatus(
                phase = SyncPhase.DONE,
                message = "Library is up to date",
                totalDiscovered = lastMeta.total,
                added = 0,
                updated = 0,
                missing = existingTracks.count { it.isMissing },
                lastSyncAt = now,
            )
            prefs.saveLastSyncMeta(lastMeta.copy(lastSyncAt = now))
            return@withContext SyncResult(
                tracks = existingTracks,
                added = 0,
                updated = 0,
                missing = existingTracks.count { it.isMissing },
                totalDiscovered = lastMeta.total,
                skippedUnchanged = true,
            )
        }

        val discovered = mutableListOf<DiscoveredAudio>()
        val seenKeys = mutableSetOf<String>()

        // 1. MediaStore discovery (fast, indexed, scoped-storage safe)
        discovered += queryMediaStore(selectedFolders, seenKeys)

        // 2. Fallback / supplemental File scan for custom selected folders when All Files Access granted
        if (selectedFolders.isNotEmpty() && PermissionManager.hasAllFilesAccess(appContext)) {
            for (folderPath in selectedFolders) {
                val files = FileRepository.scanAudioFiles(folderPath, maxDepth = 5)
                for (f in files) {
                    val canonical = f.absolutePath
                    if (seenKeys.add(canonical)) {
                        val (nameArtist, nameTitle) = titleFromFileName(f.name)
                        discovered.add(
                            DiscoveredAudio(
                                mediaId = null,
                                sourcePath = canonical,
                                displayName = f.name,
                                title = nameTitle.ifBlank { f.nameWithoutExtension },
                                artist = nameArtist.ifBlank { "Unknown artist" },
                                album = f.parentFile?.name ?: "Unknown album",
                                folder = f.parentFile?.name ?: "Music",
                                durationSec = 0.0,
                                trackNo = null,
                                mime = FileRepository.mimeFor(f),
                                dateModifiedSec = f.lastModified() / 1000L,
                                sizeBytes = f.length(),
                                albumId = null,
                            )
                        )
                    }
                }
            }
        }

        val existingById = existingTracks.associateBy { it.id }.toMutableMap()
        val existingByMediaId = existingTracks.mapNotNull { t -> t.mediaId?.let { it to t } }.toMap()
        val existingByPath = existingTracks.mapNotNull { t -> t.sourcePath?.let { it to t } }.toMap()
        val existingBySize = existingTracks.filter { it.sizeBytes > 0L }.groupBy { it.sizeBytes }
        val matchedIds = mutableSetOf<String>()
        val toPersist = mutableListOf<Track>()

        val artSize = if (lightweightArt) 280 else 480
        var added = 0
        var updated = 0
        val now = System.currentTimeMillis()

        discovered.forEachIndexed { idx, item ->
            if (idx % 25 == 0) {
                _status.value = _status.value.copy(
                    phase = SyncPhase.SCANNING,
                    message = "Syncing ${idx + 1} of ${discovered.size}…",
                    totalDiscovered = discovered.size,
                )
            }

            // Smart identity resolution prevents duplicates & detects renames
            val existing = item.mediaId?.let { existingByMediaId[it] }
                ?: existingByPath[item.sourcePath]
                ?: existingById["file-${item.sizeBytes}-${item.displayName.hashCode().toUInt()}"]
                ?: findRenameCandidate(existingBySize[item.sizeBytes], item, matchedIds)

            val trackId = existing?.id ?: (item.mediaId?.let { "ms-$it" }
                ?: "file-${item.sizeBytes}-${item.sourcePath.hashCode().toUInt()}")

            if (!matchedIds.add(trackId)) return@forEachIndexed

            val modifiedChanged = existing == null ||
                existing.dateModified != item.dateModifiedSec ||
                existing.sizeBytes != item.sizeBytes ||
                existing.sourcePath != item.sourcePath ||
                existing.isMissing

            val artFile = db.artFileFor(trackId)
            val artPath = when {
                existing?.artPath != null && File(existing.artPath).exists() && !modifiedChanged -> existing.artPath
                modifiedChanged -> {
                    val extracted = extractCoverIfNeeded(item, artFile, artSize)
                    when {
                        extracted -> artFile.absolutePath
                        existing?.artPath != null && File(existing.artPath).exists() -> existing.artPath
                        else -> null
                    }
                }
                else -> existing?.artPath?.takeIf { File(it).exists() }
            }

            val merged = Track(
                id = trackId,
                title = item.title.ifBlank { existing?.title ?: "Unknown title" },
                artist = item.artist.ifBlank { existing?.artist ?: "Unknown artist" },
                album = item.album.ifBlank { existing?.album ?: "Unknown album" },
                folder = item.folder.ifBlank { existing?.folder ?: "Music" },
                duration = if (item.durationSec > 0.0) item.durationSec else (existing?.duration ?: 0.0),
                trackNo = item.trackNo ?: existing?.trackNo,
                mime = item.mime.ifBlank { existing?.mime ?: "audio/*" },
                addedAt = existing?.addedAt ?: now,
                playCount = existing?.playCount ?: 0,
                lastPlayed = existing?.lastPlayed ?: 0L,
                lastPosition = existing?.lastPosition ?: 0.0,
                favorite = existing?.favorite ?: false,
                origin = existing?.origin?.takeIf { it == "file" && db.audioFileFor(trackId).exists() } ?: "mediastore",
                artPath = artPath,
                sourcePath = item.sourcePath,
                mediaId = item.mediaId ?: existing?.mediaId,
                dateModified = item.dateModifiedSec,
                sizeBytes = item.sizeBytes,
                isMissing = false,
                lyricsPath = existing?.lyricsPath,
                lyricsSource = existing?.lyricsSource,
            )

            if (existing == null) {
                added += 1
                toPersist.add(merged)
                existingById[trackId] = merged
            } else if (
                modifiedChanged ||
                merged.title != existing.title ||
                merged.artist != existing.artist ||
                merged.album != existing.album ||
                merged.artPath != existing.artPath
            ) {
                updated += 1
                toPersist.add(merged)
                existingById[trackId] = merged
            }
        }

        // Detect missing files WITHOUT deleting user records (favorites/playlists/history preserved)
        var missingCount = 0
        for (existing in existingTracks) {
            if (existing.id in matchedIds) continue
            val hasPrivateAudio = db.audioFileFor(existing.id).exists()
            val hasSourceFile = existing.sourcePath?.let { p ->
                !p.startsWith("content://") && File(p).exists()
            } == true
            val nowMissing = !hasPrivateAudio && !hasSourceFile
            if (nowMissing) {
                missingCount += 1
                if (!existing.isMissing) {
                    val flagged = existing.copy(isMissing = true)
                    toPersist.add(flagged)
                    existingById[existing.id] = flagged
                }
            } else if (existing.isMissing) {
                val restored = existing.copy(isMissing = false)
                toPersist.add(restored)
                existingById[existing.id] = restored
            }
        }

        if (toPersist.isNotEmpty()) {
            db.putTracksBatch(toPersist)
        }

        val finalList = existingById.values.toList()
        val summary = buildString {
            when {
                added > 0 && updated > 0 -> append("Added $added · Updated $updated")
                added > 0 -> append("Added $added new song(s)")
                updated > 0 -> append("Updated $updated song(s)")
                else -> append("Up to date")
            }
            if (missingCount > 0) append(" · $missingCount missing")
        }

        val meta = SyncMetaSnapshot(
            lastSyncAt = now,
            lastMediaGeneration = currentGen,
            added = added,
            updated = updated,
            missing = missingCount,
            total = discovered.size,
        )
        prefs.saveLastSyncMeta(meta)
        _status.value = SyncStatus(
            phase = SyncPhase.DONE,
            message = summary,
            totalDiscovered = discovered.size,
            added = added,
            updated = updated,
            missing = missingCount,
            lastSyncAt = now,
        )

        SyncResult(
            tracks = finalList,
            added = added,
            updated = updated,
            missing = missingCount,
            totalDiscovered = discovered.size,
        )
    }

    private fun currentMediaGeneration(): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.getGeneration(appContext, MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }.getOrDefault(-1L)
        } else {
            -1L
        }
    }

    private fun queryMediaStore(
        selectedFolders: List<String>,
        seenKeys: MutableSet<String>,
    ): List<DiscoveredAudio> {
        val out = mutableListOf<DiscoveredAudio>()
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.SIZE} > 0"
        val normalizedFolders = selectedFolders.map { it.trimEnd('/').lowercase() }

        runCatching {
            appContext.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection.toTypedArray(),
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_MODIFIED} DESC",
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val modIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val albumIdIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val dataIdx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (c.moveToNext()) {
                    val mediaId = c.getLong(idIdx)
                    if (mediaId <= 0L) continue
                    val rawPath = if (dataIdx >= 0 && !c.isNull(dataIdx)) c.getString(dataIdx) else null
                    val relPath = if (relPathIdx >= 0 && !c.isNull(relPathIdx)) c.getString(relPathIdx) else null
                    val contentUriStr = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId,
                    ).toString()
                    val effectiveSourcePath = rawPath?.takeIf { it.isNotBlank() } ?: contentUriStr

                    if (normalizedFolders.isNotEmpty()) {
                        val lower = effectiveSourcePath.lowercase()
                        val relLower = relPath.orEmpty().lowercase()
                        val matchFolder = normalizedFolders.any { folder ->
                            lower.startsWith(folder) ||
                                (relLower.isNotEmpty() && folder.endsWith("/${relLower.trimEnd('/')}"))
                        }
                        if (!matchFolder) continue
                    }
                    if (!seenKeys.add(effectiveSourcePath)) continue

                    val fileObj = rawPath?.takeIf { it.startsWith("/") }?.let { File(it) }
                    val displayName = c.getString(nameIdx).orEmpty().ifBlank { fileObj?.name ?: "Track $mediaId" }
                    val (fnArtist, fnTitle) = titleFromFileName(displayName)
                    val rawTitle = c.getString(titleIdx).orEmpty().trim()
                    val rawArtist = c.getString(artistIdx).orEmpty().trim().takeUnless { it == "<unknown>" }.orEmpty()
                    val rawAlbum = c.getString(albumIdx).orEmpty().trim().takeUnless { it == "<unknown>" }.orEmpty()
                    val rawTrack = c.getInt(trackIdx)
                    val trackNo = if (rawTrack > 0) rawTrack % 1000 else null
                    val folder = fileObj?.parentFile?.name?.takeIf { it.isNotBlank() }
                        ?: relPath?.trimEnd('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                        ?: "Music"

                    out.add(
                        DiscoveredAudio(
                            mediaId = mediaId,
                            sourcePath = effectiveSourcePath,
                            displayName = displayName,
                            title = rawTitle.ifBlank { fnTitle.ifBlank { displayName } },
                            artist = rawArtist.ifBlank { fnArtist.ifBlank { "Unknown artist" } },
                            album = rawAlbum.ifBlank { folder },
                            folder = folder,
                            durationSec = (c.getLong(durIdx) / 1000.0).coerceAtLeast(0.0),
                            trackNo = trackNo,
                            mime = c.getString(mimeIdx).orEmpty().ifBlank {
                                fileObj?.let { FileRepository.mimeFor(it) } ?: "audio/*"
                            },
                            dateModifiedSec = c.getLong(modIdx),
                            sizeBytes = c.getLong(sizeIdx),
                            albumId = if (c.isNull(albumIdIdx)) null else c.getLong(albumIdIdx),
                        )
                    )
                }
            }
        }
        return out
    }

    private fun findRenameCandidate(
        candidates: List<Track>?,
        item: DiscoveredAudio,
        matchedIds: Set<String>,
    ): Track? {
        if (candidates.isNullOrEmpty() || item.sizeBytes <= 0L || item.durationSec <= 0.0) return null
        return candidates.firstOrNull { t ->
            t.id !in matchedIds &&
                abs(t.duration - item.durationSec) < 1.5 &&
                t.title.equals(item.title, ignoreCase = true)
        }
    }

    private fun extractCoverIfNeeded(item: DiscoveredAudio, artFile: File, artSize: Int): Boolean {
        // 1. Scoped-storage safe platform thumbnail extraction (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && item.mediaId != null && item.mediaId > 0L) {
            val mediaUri = ContentUris.withAppendedId(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                item.mediaId,
            )
            val thumbOk = runCatching {
                val bmp = appContext.contentResolver.loadThumbnail(mediaUri, Size(artSize, artSize), null)
                try {
                    downscaleBitmapToFile(bmp, artFile, artSize)
                } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }.getOrDefault(false)
            if (thumbOk) return true
        }

        // 2. MediaStore album art URI fallback
        if (item.albumId != null && item.albumId > 0L) {
            val albumArtUri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                item.albumId,
            )
            val ok = runCatching {
                appContext.contentResolver.openInputStream(albumArtUri)?.use { input ->
                    val bytes = input.readBytes()
                    downscaleBytesToFile(bytes, artFile, artSize)
                } ?: false
            }.getOrDefault(false)
            if (ok) return true
        }

        // 3. Embedded artwork inside audio file or content URI
        val metaArt = runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                if (item.sourcePath.startsWith("content://")) {
                    retriever.setDataSource(appContext, Uri.parse(item.sourcePath))
                } else {
                    retriever.setDataSource(item.sourcePath)
                }
                retriever.embeddedPicture
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
        if (metaArt != null && downscaleBytesToFile(metaArt, artFile, artSize)) {
            return true
        }

        // Leave artPath null when no cover exists; ArtImage renders crisp monogram without disk bloat.
        return false
    }

    private data class DiscoveredAudio(
        val mediaId: Long?,
        val sourcePath: String,
        val displayName: String,
        val title: String,
        val artist: String,
        val album: String,
        val folder: String,
        val durationSec: Double,
        val trackNo: Int?,
        val mime: String,
        val dateModifiedSec: Long,
        val sizeBytes: Long,
        val albumId: Long?,
    )
}
