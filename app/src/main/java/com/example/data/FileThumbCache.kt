package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min

/**
 * Memory + disk thumbnail cache with bounded IO parallelism and inSampleSize decoding
 * so large folders scroll smoothly even on low-end devices.
 */
object FileThumbCache {
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    private val memoryCache: LruCache<String, ImageBitmap> = object : LruCache<String, ImageBitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 14L).toInt().coerceIn(4096, 28672)
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width * value.height * 4L) / 1024L).toInt().coerceAtLeast(1)
    }

    private fun thumbDir(context: Context): File =
        File(context.cacheDir, "thumbs").apply { if (!exists()) mkdirs() }

    private fun keyFor(path: String, modified: Long, sizePx: Int): String {
        val raw = "$path|$modified|$sizePx"
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun getFromMemory(path: String, modified: Long, sizePx: Int): ImageBitmap? =
        memoryCache.get(keyFor(path, modified, sizePx))

    suspend fun loadThumbnail(
        context: Context,
        entry: FileEntry,
        sizePx: Int = 160,
    ): ImageBitmap? = withContext(decodeDispatcher) {
        if (entry.isDirectory) return@withContext null
        val kind = entry.kind
        if (kind != FileKind.AUDIO && kind != FileKind.IMAGE && kind != FileKind.VIDEO) {
            return@withContext null
        }

        val cacheKey = keyFor(entry.path, entry.lastModified, sizePx)
        memoryCache.get(cacheKey)?.let { return@withContext it }

        val diskFile = File(thumbDir(context), "$cacheKey.jpg")
        if (diskFile.exists() && diskFile.length() > 0L) {
            val fromDisk = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
            if (fromDisk != null) {
                val img = fromDisk.asImageBitmap()
                memoryCache.put(cacheKey, img)
                return@withContext img
            }
        }

        val decoded: Bitmap? = when (kind) {
            FileKind.AUDIO -> decodeAudioArt(entry.path, sizePx)
            FileKind.IMAGE -> decodeImageDownsampled(entry.path, sizePx)
            FileKind.VIDEO -> decodeVideoFrame(entry.path, sizePx)
            else -> null
        }

        if (decoded != null) {
            val scaled = scaleToMax(decoded, sizePx)
            runCatching {
                FileOutputStream(diskFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
                }
            }
            val imageBitmap = scaled.asImageBitmap()
            memoryCache.put(cacheKey, imageBitmap)
            imageBitmap
        } else {
            null
        }
    }

    fun clearMemory() {
        memoryCache.evictAll()
    }

    fun clearDisk(context: Context) {
        clearMemory()
        thumbDir(context).listFiles()?.forEach { it.delete() }
    }

    fun diskCacheSizeBytes(context: Context): Long {
        var total = 0L
        thumbDir(context).listFiles()?.forEach { total += it.length() }
        return total
    }

    private fun decodeAudioArt(path: String, maxPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val bytes = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxPx, maxPx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeImageDownsampled(path: String, maxPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxPx, maxPx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeVideoFrame(path: String, maxPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val frame = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    maxPx,
                    maxPx,
                )
            } else {
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            frame
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleToMax(src: Bitmap, maxPx: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxPx || largest <= 0) return src
        val ratio = maxPx.toFloat() / largest.toFloat()
        val w = max(1, (src.width * ratio).toInt())
        val h = max(1, (src.height * ratio).toInt())
        val scaled = Bitmap.createScaledBitmap(src, w, h, true)
        if (scaled !== src) src.recycle()
        return scaled
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var sample = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / sample) >= reqH && (halfW / sample) >= reqW) {
                sample *= 2
            }
        }
        return min(sample, 16)
    }
}
