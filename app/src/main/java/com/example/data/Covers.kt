package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class Motif { RING, BARS, HORIZON, LANTERN }

private data class CoverLook(val a: Int, val b: Int, val c: Int, val motif: Motif)

private val NAMED_LOOKS = mapOf(
    "sketch-brass" to CoverLook(0xFF140E0B.toInt(), 0xFF6A3D1C.toInt(), 0xFFE0A15C.toInt(), Motif.RING),
    "sketch-night" to CoverLook(0xFF0B1016.toInt(), 0xFF1C3D57.toInt(), 0xFFD5C6AE.toInt(), Motif.BARS),
    "sketch-tide" to CoverLook(0xFF0E1211.toInt(), 0xFF1A3330.toInt(), 0xFFE4D2B0.toInt(), Motif.HORIZON),
    "sketch-lantern" to CoverLook(0xFF120C0A.toInt(), 0xFF6A341C.toInt(), 0xFFF0C27A.toInt(), Motif.LANTERN),
)

private val FALLBACK_LOOKS = listOf(
    CoverLook(0xFF12110F.toInt(), 0xFF3D3428.toInt(), 0xFFE0A15C.toInt(), Motif.RING),
    CoverLook(0xFF101216.toInt(), 0xFF243044.toInt(), 0xFF97C0D4.toInt(), Motif.BARS),
    CoverLook(0xFF101311.toInt(), 0xFF24302A.toInt(), 0xFF9CBA90.toInt(), Motif.HORIZON),
    CoverLook(0xFF161110.toInt(), 0xFF4A2C28.toInt(), 0xFFE0A09A.toInt(), Motif.LANTERN),
)

private fun fnvHash(s: String): Long {
    var h = 2166136261L
    for (ch in s) {
        h = h xor ch.code.toLong()
        h = (h * 16777619L) and 0xFFFFFFFFL
    }
    return h
}

private fun lookFor(id: String, title: String): CoverLook =
    NAMED_LOOKS[id] ?: FALLBACK_LOOKS[(fnvHash(title + id) % FALLBACK_LOOKS.size).toInt()]

fun paintCoverToFile(id: String, title: String, outFile: File, size: Int = 480) {
    val look = lookFor(id, title)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val s = size.toFloat()

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, s, s, look.a, look.b, Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, s, s, bgPaint)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (look.motif) {
        Motif.RING -> {
            paint.style = Paint.Style.STROKE
            paint.color = look.c
            paint.strokeWidth = s * 0.012f
            paint.alpha = 230
            canvas.drawCircle(s * 0.62f, s * 0.40f, s * 0.28f, paint)
            paint.alpha = 90
            canvas.drawCircle(s * 0.34f, s * 0.68f, s * 0.16f, paint)
        }
        Motif.BARS -> {
            paint.style = Paint.Style.FILL
            paint.color = look.c
            paint.alpha = 204
            val hSeed = fnvHash(id)
            for (i in 0 until 5) {
                val h = s * (0.18f + (((hSeed shr i) % 40L) / 100f))
                val left = s * (0.18f + i * 0.13f)
                val top = s * 0.72f - h
                canvas.drawRect(left, top, left + s * 0.07f, top + h, paint)
            }
        }
        Motif.HORIZON -> {
            paint.style = Paint.Style.STROKE
            paint.color = look.c
            paint.strokeWidth = s * 0.008f
            paint.alpha = 230
            canvas.drawLine(0f, s * 0.62f, s, s * 0.62f, paint)
            paint.style = Paint.Style.FILL
            paint.alpha = 64
            canvas.drawRect(0f, s * 0.62f, s, s, paint)
        }
        Motif.LANTERN -> {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    s * 0.50f, s * 0.46f, s * 0.34f,
                    intArrayOf(look.c, 0x00000000),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(s * 0.50f, s * 0.46f, s * 0.22f, glowPaint)
            paint.style = Paint.Style.STROKE
            paint.color = look.c
            paint.strokeWidth = s * 0.010f
            paint.alpha = 255
            canvas.drawCircle(s * 0.50f, s * 0.46f, s * 0.22f, paint)
        }
    }

    // Subtle film grain matching Velour web cover generator
    val grainPaint = Paint().apply {
        color = 0xFFF4F0E6.toInt()
        alpha = 46
        style = Paint.Style.FILL
    }
    var seed = fnvHash(id + title)
    for (i in 0 until 70) {
        seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
        val x = (seed % 1000L) / 1000f * s
        seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
        val y = (seed % 1000L) / 1000f * s
        canvas.drawRect(x, y, x + 1.5f, y + 1.5f, grainPaint)
    }

    outFile.parentFile?.mkdirs()
    FileOutputStream(outFile).use { stream ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, stream)
    }
    bmp.recycle()
}

fun computeInSampleSize(srcWidth: Int, srcHeight: Int, reqWidth: Int, reqHeight: Int): Int {
    var sample = 1
    if (srcHeight > reqHeight || srcWidth > reqWidth) {
        val halfH = srcHeight / 2
        val halfW = srcWidth / 2
        while ((halfH / sample) >= reqHeight && (halfW / sample) >= reqWidth) {
            sample *= 2
        }
    }
    return sample.coerceAtLeast(1)
}

fun downscaleBytesToFile(bytes: ByteArray, outFile: File, maxDim: Int = 480): Boolean {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return false
        val scale = min(1f, maxDim.toFloat() / max(original.width, original.height).toFloat())
        val w = max(1, (original.width * scale).roundToInt())
        val h = max(1, (original.height * scale).roundToInt())
        val scaled = if (w != original.width || h != original.height) {
            Bitmap.createScaledBitmap(original, w, h, true).also {
                if (it !== original) original.recycle()
            }
        } else {
            original
        }
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { stream ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 78, stream)
        }
        scaled.recycle()
        true
    } catch (_: Throwable) {
        false
    }
}

fun downscaleBitmapToFile(bitmap: Bitmap, outFile: File, maxDim: Int = 480): Boolean {
    return try {
        val scale = min(1f, maxDim.toFloat() / max(bitmap.width, bitmap.height).toFloat())
        val w = max(1, (bitmap.width * scale).roundToInt())
        val h = max(1, (bitmap.height * scale).roundToInt())
        val scaled = if (w != bitmap.width || h != bitmap.height) {
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        } else {
            bitmap
        }
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { stream ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, stream)
        }
        if (scaled !== bitmap) scaled.recycle()
        true
    } catch (_: Throwable) {
        false
    }
}

fun sampleAmbientColors(path: String?): Pair<Color, Color> {
    val defaultPair = Color(0xFFE0A15C) to Color(0xFF3A2A1C)
    if (path.isNullOrBlank()) return defaultPair
    val file = File(path)
    if (!file.exists()) return defaultPair
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return defaultPair
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, 32, 32)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeFile(path, opts) ?: return defaultPair
        val tiny = Bitmap.createScaledBitmap(decoded, 8, 8, true)
        if (tiny !== decoded) decoded.recycle()

        var bestSat = -1f
        var bestColor = 0xFFE0A15C.toInt()
        var secondSat = -1f
        var secondColor = 0xFF3A2A1C.toInt()

        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val px = tiny.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
                if (sat > bestSat && maxC > 40) {
                    secondSat = bestSat
                    secondColor = bestColor
                    bestSat = sat
                    bestColor = px
                } else if (sat > secondSat) {
                    secondSat = sat
                    secondColor = px
                }
            }
        }
        tiny.recycle()
        Color(bestColor) to Color(if (secondSat > 0f) secondColor else bestColor)
    } catch (_: Throwable) {
        defaultPair
    }
}
