package com.example.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class FileKind { FOLDER, AUDIO, IMAGE, VIDEO, DOCUMENT, ARCHIVE, OTHER }

enum class FileSort(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date"),
}

@Immutable
data class FileEntry(
    val path: String,
    val name: String,
    val extension: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val childCount: Int,
    val lastModified: Long,
    val kind: FileKind,
    val canWrite: Boolean,
)

sealed interface DirectoryResult {
    data class Loaded(val path: String, val entries: List<FileEntry>) : DirectoryResult
    data class Restricted(val path: String, val reason: String) : DirectoryResult
}

object FileRepository {
    private val dirCache = ConcurrentHashMap<String, Pair<Long, List<FileEntry>>>()
    private const val CACHE_TTL_MS = 20_000L

    private val AUDIO_EXT = setOf("mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "wma", "amr", "aiff")
    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val VIDEO_EXT = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")
    private val DOC_EXT = setOf("pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "csv", "json", "xml")
    private val ARCHIVE_EXT = setOf("zip", "rar", "7z", "tar", "gz")

    fun rootStoragePath(): String =
        Environment.getExternalStorageDirectory().absolutePath

    fun quickRoots(): List<Pair<String, String>> {
        val root = Environment.getExternalStorageDirectory()
        val candidates = listOf(
            "Internal" to root,
            "Music" to File(root, Environment.DIRECTORY_MUSIC),
            "Download" to File(root, Environment.DIRECTORY_DOWNLOADS),
            "Documents" to File(root, Environment.DIRECTORY_DOCUMENTS),
            "DCIM" to File(root, Environment.DIRECTORY_DCIM),
            "Pictures" to File(root, Environment.DIRECTORY_PICTURES),
        )
        return candidates.filter { it.second.exists() || it.first == "Internal" }
            .map { it.first to it.second.absolutePath }
    }

    fun isRestrictedAndroidDir(path: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val root = rootStoragePath()
        val normalized = path.trimEnd('/')
        return normalized.equals("$root/Android/data", ignoreCase = true) ||
            normalized.startsWith("$root/Android/data/", ignoreCase = true) ||
            normalized.equals("$root/Android/obb", ignoreCase = true) ||
            normalized.startsWith("$root/Android/obb/", ignoreCase = true)
    }

    fun invalidate(path: String? = null) {
        if (path == null) dirCache.clear() else dirCache.remove(path)
    }

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        forceRefresh: Boolean = false,
    ): DirectoryResult = withContext(Dispatchers.IO) {
        val dir = File(path)
        if (!dir.exists()) {
            return@withContext DirectoryResult.Restricted(path, "This folder does not exist.")
        }
        if (isRestrictedAndroidDir(path)) {
            return@withContext DirectoryResult.Restricted(
                path,
                "Android restricts direct access to app data folders on this version.",
            )
        }
        if (!dir.canRead()) {
            return@withContext DirectoryResult.Restricted(
                path,
                "Permission is needed to read this folder.",
            )
        }

        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            dirCache[path]?.let { (ts, cached) ->
                if (now - ts < CACHE_TTL_MS) {
                    val filtered = if (showHidden) cached else cached.filterNot { it.name.startsWith('.') }
                    return@withContext DirectoryResult.Loaded(path, filtered)
                }
            }
        }

        val raw = dir.listFiles()
            ?: return@withContext DirectoryResult.Restricted(
                path,
                "Unable to read this directory. Grant All Files Access in Settings.",
            )

        val entries = raw.map { f ->
            currentCoroutineContext().ensureActive()
            fileToEntry(f)
        }
        dirCache[path] = now to entries
        val filtered = if (showHidden) entries else entries.filterNot { it.name.startsWith('.') }
        DirectoryResult.Loaded(path, filtered)
    }

    suspend fun searchInDirectory(
        rootPath: String,
        query: String,
        showHidden: Boolean,
        maxResults: Int = 120,
        maxDepth: Int = 4,
    ): List<FileEntry> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return@withContext emptyList()
        val matches = mutableListOf<FileEntry>()
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(File(rootPath) to 0)

        while (stack.isNotEmpty() && matches.size < maxResults) {
            currentCoroutineContext().ensureActive()
            val (cur, depth) = stack.removeFirst()
            if (isRestrictedAndroidDir(cur.absolutePath)) continue
            val children = cur.listFiles() ?: continue
            for (f in children) {
                currentCoroutineContext().ensureActive()
                if (!showHidden && f.name.startsWith('.')) continue
                if (f.name.lowercase().contains(q)) {
                    matches.add(fileToEntry(f))
                    if (matches.size >= maxResults) break
                }
                if (f.isDirectory && depth < maxDepth && f.canRead()) {
                    stack.add(f to (depth + 1))
                }
            }
        }
        matches
    }

    suspend fun scanAudioFiles(
        rootPath: String,
        maxDepth: Int = 5,
    ): List<File> = withContext(Dispatchers.IO) {
        val out = mutableListOf<File>()
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(File(rootPath) to 0)
        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val (cur, depth) = stack.removeFirst()
            if (isRestrictedAndroidDir(cur.absolutePath)) continue
            val children = cur.listFiles() ?: continue
            for (f in children) {
                if (f.name.startsWith('.')) continue
                if (f.isDirectory) {
                    if (depth < maxDepth && f.canRead()) stack.add(f to (depth + 1))
                } else if (f.extension.lowercase() in AUDIO_EXT && f.length() > 0L) {
                    out.add(f)
                }
            }
        }
        out
    }

    fun sortEntries(entries: List<FileEntry>, sort: FileSort, ascending: Boolean): List<FileEntry> {
        val mult = if (ascending) 1 else -1
        return entries.sortedWith { a, b ->
            // Folders always stay grouped above files
            if (a.isDirectory != b.isDirectory) {
                return@sortedWith if (a.isDirectory) -1 else 1
            }
            when (sort) {
                FileSort.NAME -> a.name.compareTo(b.name, ignoreCase = true) * mult
                FileSort.SIZE -> {
                    val cmp = a.sizeBytes.compareTo(b.sizeBytes) * mult
                    if (cmp != 0) cmp else a.name.compareTo(b.name, ignoreCase = true)
                }
                FileSort.DATE -> {
                    val cmp = a.lastModified.compareTo(b.lastModified) * mult
                    if (cmp != 0) cmp else a.name.compareTo(b.name, ignoreCase = true)
                }
            }
        }
    }

    suspend fun createFolder(parentPath: String, name: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = name.trim()
            require(clean.isNotEmpty() && !clean.contains('/')) { "Invalid folder name." }
            val target = File(parentPath, clean)
            if (target.exists()) error("A folder or file with that name already exists.")
            if (!target.mkdirs()) error("Couldn't create folder.")
            invalidate(parentPath)
            target
        }
    }

    suspend fun renameEntry(path: String, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(path)
            val clean = newName.trim()
            require(clean.isNotEmpty() && !clean.contains('/')) { "Invalid name." }
            val parent = src.parentFile ?: error("Cannot rename root directory.")
            val dst = File(parent, clean)
            if (dst.exists()) error("An item with that name already exists.")
            if (!src.renameTo(dst)) error("Couldn't rename item.")
            invalidate(parent.absolutePath)
            targetInvalidate(path)
            dst
        }
    }

    suspend fun deleteEntries(paths: List<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            paths.forEach { p ->
                val f = File(p)
                if (f.exists()) {
                    val ok = if (f.isDirectory) f.deleteRecursively() else f.delete()
                    if (ok) {
                        count += 1
                        invalidate(f.parentFile?.absolutePath)
                        targetInvalidate(p)
                    }
                }
            }
            if (count == 0) error("Couldn't delete selected items.")
            count
        }
    }

    suspend fun copyEntries(paths: List<String>, targetDirPath: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetDir = File(targetDirPath)
                if (!targetDir.isDirectory || !targetDir.canWrite()) {
                    error("Target folder is not writable.")
                }
                var count = 0
                paths.forEach { p ->
                    val src = File(p)
                    if (!src.exists()) return@forEach
                    val dst = uniqueDestination(targetDir, src.name)
                    if (src.isDirectory) {
                        if (src.copyRecursively(dst, overwrite = false)) count += 1
                    } else {
                        src.copyTo(dst, overwrite = false)
                        count += 1
                    }
                }
                invalidate(targetDirPath)
                if (count == 0) error("Nothing was copied.")
                count
            }
        }

    suspend fun moveEntries(paths: List<String>, targetDirPath: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetDir = File(targetDirPath)
                if (!targetDir.isDirectory || !targetDir.canWrite()) {
                    error("Target folder is not writable.")
                }
                var count = 0
                paths.forEach { p ->
                    val src = File(p)
                    if (!src.exists()) return@forEach
                    if (src.parentFile?.absolutePath == targetDirPath) return@forEach
                    val dst = uniqueDestination(targetDir, src.name)
                    val moved = src.renameTo(dst)
                    if (moved) {
                        count += 1
                    } else {
                        val copied = if (src.isDirectory) src.copyRecursively(dst, false)
                        else {
                            src.copyTo(dst, overwrite = false)
                            true
                        }
                        if (copied) {
                            if (src.isDirectory) src.deleteRecursively() else src.delete()
                            count += 1
                        }
                    }
                    invalidate(src.parentFile?.absolutePath)
                }
                invalidate(targetDirPath)
                if (count == 0) error("Nothing was moved.")
                count
            }
        }

    fun openWithSystem(context: Context, path: String): Boolean {
        val file = File(path)
        if (!file.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val ext = file.extension.lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun mimeFor(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return "%.1f MB".format(mb)
        return "%.2f GB".format(mb / 1024.0)
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "Unknown"
        return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
    }

    private fun uniqueDestination(dir: File, name: String): File {
        val candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (true) {
            val alt = File(dir, "$base (copy $i)$ext")
            if (!alt.exists()) return alt
            i += 1
        }
    }

    private fun targetInvalidate(path: String) {
        dirCache.remove(path)
    }

    private fun fileToEntry(f: File): FileEntry {
        val isDir = f.isDirectory
        val ext = if (isDir) "" else f.extension.lowercase()
        val kind = when {
            isDir -> FileKind.FOLDER
            ext in AUDIO_EXT -> FileKind.AUDIO
            ext in IMAGE_EXT -> FileKind.IMAGE
            ext in VIDEO_EXT -> FileKind.VIDEO
            ext in DOC_EXT -> FileKind.DOCUMENT
            ext in ARCHIVE_EXT -> FileKind.ARCHIVE
            else -> FileKind.OTHER
        }
        val childCount = if (isDir && f.canRead()) {
            f.list()?.size ?: 0
        } else 0
        return FileEntry(
            path = f.absolutePath,
            name = f.name,
            extension = ext,
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else f.length(),
            childCount = childCount,
            lastModified = f.lastModified(),
            kind = kind,
            canWrite = f.canWrite(),
        )
    }
}
