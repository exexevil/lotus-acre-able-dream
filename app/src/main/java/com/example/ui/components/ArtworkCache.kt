package com.example.ui.components

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.computeInSampleSize
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Byte-bounded, downsampled, deduplicated artwork cache with memory-trim support.
 * Keys entries by canonical "$path@$bucketPx@$revision" so row/mini/full views share optimal bitmaps
 * without inflating full-resolution bitmaps for 48dp thumbnails.
 */
object ArtworkCache {
    private data class CachedArt(
        val bitmap: Bitmap,
        val imageBitmap: ImageBitmap,
    )

    private val maxCacheKb: Int = run {
        val maxMemBytes = Runtime.getRuntime().maxMemory().coerceAtLeast(32L * 1024L * 1024L)
        val targetBytes = (maxMemBytes / 8L).coerceIn(12L * 1024L * 1024L, 48L * 1024L * 1024L)
        (targetBytes / 1024L).toInt()
    }

    private val cache = object : LruCache<String, CachedArt>(maxCacheKb) {
        override fun sizeOf(key: String, value: CachedArt): Int =
            (value.bitmap.allocationByteCount / 1024).coerceAtLeast(1)
    }

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)
    private val prefetchScope = CoroutineScope(SupervisorJob() + decodeDispatcher)

    fun maxSizeKb(): Int = maxCacheKb

    fun currentSizeKb(): Int = cache.size()

    fun bucketFor(targetSizePx: Int): Int = when {
        targetSizePx <= 192 -> 192
        targetSizePx <= 384 -> 384
        else -> 768
    }

    private fun cacheKey(path: String, bucketPx: Int, revision: Int): String =
        "$path@$bucketPx@$revision"

    fun get(path: String?, targetSizePx: Int = 256, revision: Int = 0): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        val bucket = bucketFor(targetSizePx)
        val hit = cache.get(cacheKey(path, bucket, revision)) ?: return null
        if (hit.bitmap.isRecycled) {
            cache.remove(cacheKey(path, bucket, revision))
            return null
        }
        return hit.imageBitmap
    }

    fun put(path: String, bmp: Bitmap, targetSizePx: Int = 256, revision: Int = 0): ImageBitmap {
        val bucket = bucketFor(targetSizePx)
        val img = bmp.asImageBitmap()
        cache.put(cacheKey(path, bucket, revision), CachedArt(bmp, img))
        return img
    }

    suspend fun load(
        context: Context,
        path: String?,
        targetSizePx: Int = 256,
        revision: Int = 0,
    ): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        val bucket = bucketFor(targetSizePx)
        val key = cacheKey(path, bucket, revision)

        cache.get(key)?.takeIf { !it.bitmap.isRecycled }?.let { return it.imageBitmap }

        val existingDeferred = inFlight[key]
        if (existingDeferred != null) {
            return existingDeferred.await()
        }

        val deferred = CompletableDeferred<ImageBitmap?>()
        val prev = inFlight.putIfAbsent(key, deferred)
        if (prev != null) {
            return prev.await()
        }

        val appContext = context.applicationContext
        return try {
            val loaded = withContext(decodeDispatcher) {
                val bmp = decodeDownsampled(appContext, path, bucket) ?: return@withContext null
                put(path, bmp, bucket, revision)
            }
            deferred.complete(loaded)
            loaded
        } catch (t: Throwable) {
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(key, deferred)
        }
    }

    fun prefetch(
        context: Context,
        paths: List<String?>,
        targetSizePx: Int = 192,
        revision: Int = 0,
    ) {
        if (paths.isEmpty()) return
        val appContext = context.applicationContext
        val bucket = bucketFor(targetSizePx)
        val unique = paths.asSequence()
            .filterNotNull()
            .filter { it.isNotBlank() }
            .distinct()
            .filter { cache.get(cacheKey(it, bucket, revision)) == null }
            .take(10)
            .toList()
        if (unique.isEmpty()) return

        prefetchScope.launch {
            for (path in unique) {
                val key = cacheKey(path, bucket, revision)
                if (cache.get(key) != null || inFlight.containsKey(key)) continue
                val bmp = decodeDownsampled(appContext, path, bucket) ?: continue
                put(path, bmp, bucket, revision)
            }
        }
    }

    fun evict(path: String?) {
        if (path.isNullOrBlank()) return
        val prefix = "$path@"
        val keys = cache.snapshot().keys.filter { it.startsWith(prefix) }
        keys.forEach { cache.remove(it) }
    }

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> cache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> cache.trimToSize(maxCacheKb / 2)
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> cache.trimToSize(maxCacheKb / 2)
        }
    }

    fun clear() {
        cache.evictAll()
    }

    private fun decodeDownsampled(context: Context, path: String, targetPx: Int): Bitmap? {
        return runCatching {
            if (path.startsWith("content://")) {
                val uri = Uri.parse(path)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val thumb = runCatching {
                        context.contentResolver.loadThumbnail(uri, Size(targetPx, targetPx), null)
                    }.getOrNull()
                    if (thumb != null) return@runCatching thumb
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetPx, targetPx)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            } else {
                val file = File(path)
                if (!file.exists() || !file.canRead()) return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetPx, targetPx)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(path, opts)
            }
        }.getOrNull()
    }
}
