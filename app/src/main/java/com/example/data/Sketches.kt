package com.example.data

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class SketchDef(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val bpm: Int,
    val chords: List<List<Int>>,
)

const val SKETCH_SECONDS = 18

val SKETCHES: List<SketchDef> = listOf(
    SketchDef(
        id = "sketch-brass",
        title = "Brass Hour",
        artist = "Velour Ensemble",
        album = "Brass Hour",
        bpm = 72,
        chords = listOf(
            listOf(62, 66, 69, 73),
            listOf(59, 62, 66, 69),
            listOf(55, 59, 62, 66),
            listOf(57, 61, 64, 69),
            listOf(62, 66, 69, 73),
            listOf(54, 57, 61, 64),
            listOf(59, 62, 66, 71),
            listOf(57, 61, 64, 69),
        ),
    ),
    SketchDef(
        id = "sketch-night",
        title = "Night Window",
        artist = "Velour Ensemble",
        album = "Night Window",
        bpm = 66,
        chords = listOf(
            listOf(57, 60, 64, 67),
            listOf(53, 57, 60, 64),
            listOf(48, 52, 55, 60),
            listOf(52, 55, 59, 62),
            listOf(57, 60, 64, 69),
            listOf(55, 59, 62, 67),
            listOf(53, 57, 60, 65),
            listOf(48, 52, 55, 60),
        ),
    ),
    SketchDef(
        id = "sketch-tide",
        title = "Low Tide",
        artist = "Low Room",
        album = "Low Tide",
        bpm = 58,
        chords = listOf(
            listOf(50, 57, 62),
            listOf(55, 59, 62),
            listOf(50, 57, 62),
            listOf(45, 52, 57),
            listOf(50, 57, 64),
            listOf(47, 54, 59),
            listOf(48, 55, 60),
            listOf(50, 57, 62),
        ),
    ),
    SketchDef(
        id = "sketch-lantern",
        title = "Paper Lantern",
        artist = "Low Room",
        album = "Paper Lantern",
        bpm = 84,
        chords = listOf(
            listOf(60, 64, 67),
            listOf(60, 65, 69),
            listOf(62, 65, 69),
            listOf(59, 62, 67),
            listOf(60, 64, 67),
            listOf(57, 60, 64),
            listOf(55, 60, 64),
            listOf(59, 62, 67),
        ),
    ),
)

private fun midiToHz(m: Int): Double = 440.0 * 2.0.pow((m - 69) / 12.0)

private fun addTone(
    data: FloatArray,
    sr: Int,
    freq: Double,
    start: Double,
    dur: Double,
    peak: Float,
) {
    val from = max(0, floor(start * sr).toInt())
    val to = min(data.size, floor((start + dur) * sr).toInt())
    val step = (PI * 2.0 * freq) / sr
    for (i in from until to) {
        val t = (i - from).toDouble() / sr
        val env = exp((-3.4 * t) / dur).toFloat()
        data[i] += sin(step * i).toFloat() * peak * env
    }
}

fun renderSketchToFile(def: SketchDef, outFile: File) {
    val sr = 22050
    val frames = sr * SKETCH_SECONDS
    val data = FloatArray(frames)
    val beat = (60.0 / def.bpm) * 2.0
    val cycle = beat * def.chords.size
    val cycles = ceil(SKETCH_SECONDS / cycle).toInt() + 1

    for (c in 0 until cycles) {
        def.chords.forEachIndexed { i, chord ->
            val time = c * cycle + i * beat
            if (time >= SKETCH_SECONDS) return@forEachIndexed
            chord.forEachIndexed { n, note ->
                addTone(data, sr, midiToHz(note), time, beat * 0.95, if (n == 0) 0.22f else 0.10f)
            }
            addTone(data, sr, midiToHz((chord.firstOrNull() ?: 60) - 12), time, beat * 0.95, 0.16f)
            if (i % 2 == 0) {
                addTone(data, sr, midiToHz((chord.lastOrNull() ?: 64) + 12), time, beat * 0.4, 0.08f)
            }
        }
    }

    var peak = 0.0001f
    for (v in data) {
        val a = abs(v)
        if (a > peak) peak = a
    }
    val gain = 0.85f / peak
    val block = 2
    val dataSize = frames * block
    val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)

    buf.put("RIFF".toByteArray(Charsets.US_ASCII))
    buf.putInt(36 + dataSize)
    buf.put("WAVE".toByteArray(Charsets.US_ASCII))
    buf.put("fmt ".toByteArray(Charsets.US_ASCII))
    buf.putInt(16)
    buf.putShort(1) // PCM
    buf.putShort(1) // Mono
    buf.putInt(sr)
    buf.putInt(sr * block)
    buf.putShort(block.toShort())
    buf.putShort(16) // 16-bit
    buf.put("data".toByteArray(Charsets.US_ASCII))
    buf.putInt(dataSize)

    for (i in 0 until frames) {
        val s = (data[i] * gain).coerceIn(-1f, 1f)
        val pcm = if (s < 0f) (s * 32768f).toInt() else (s * 32767f).toInt()
        buf.putShort(pcm.coerceIn(-32768, 32767).toShort())
    }

    outFile.parentFile?.mkdirs()
    FileOutputStream(outFile).use { it.write(buf.array()) }
}
