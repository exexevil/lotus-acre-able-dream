package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlin.math.ln
import kotlin.math.roundToInt

@Immutable
data class EqBandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Int,
)

@Immutable
data class EqCapabilities(
    val eqSupported: Boolean = false,
    val bandCount: Int = 0,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val centerFreqsHz: List<Int> = emptyList(),
    val bassBoostSupported: Boolean = false,
    val virtualizerSupported: Boolean = false,
    val loudnessSupported: Boolean = false,
) {
    val bandLabels: List<String>
        get() = centerFreqsHz.map { formatFreqHz(it) }
}

@Immutable
data class CustomEqPreset(
    val id: String,
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val loudnessGainMb: Int = 0,
)

@Immutable
data class EqualizerConfig(
    val enabled: Boolean = false,
    val presetKey: String = "flat",
    val bandLevelsMb: List<Int> = emptyList(),
    val bassBoost: Int = 0,          // 0..1000
    val virtualizer: Int = 0,        // 0..1000
    val loudnessGainMb: Int = 0,     // 0..1500
    val customPresets: List<CustomEqPreset> = emptyList(),
)

/**
 * Built-in equalizer presets defined as frequency-gain anchor curves (Hz -> dB)
 * so they map accurately onto any Android device regardless of band count (5, 7, 10+).
 */
object EqPresets {
    data class BuiltIn(
        val key: String,
        val label: String,
        val curve: List<Pair<Int, Float>>, // (freqHz, gainDb)
        val bassBoost: Int = 0,
        val virtualizer: Int = 0,
        val loudnessMb: Int = 0,
    )

    val BUILT_IN: List<BuiltIn> = listOf(
        BuiltIn("flat", "Flat", listOf(31 to 0f, 60 to 0f, 230 to 0f, 910 to 0f, 3600 to 0f, 14000 to 0f)),
        BuiltIn("natural", "Natural", listOf(60 to 1.0f, 230 to 0.5f, 910 to 0f, 3600 to 0.8f, 14000 to 1.2f)),
        BuiltIn("balanced", "Balanced", listOf(60 to 2.0f, 230 to 0.8f, 910 to -0.5f, 3600 to 1.5f, 14000 to 2.2f), loudnessMb = 120),
        BuiltIn("bass_boost", "Bass Boost", listOf(60 to 6.5f, 230 to 4.0f, 910 to 0.5f, 3600 to 0f, 14000 to 0.5f), bassBoost = 380),
        BuiltIn("deep_bass", "Deep Bass", listOf(60 to 9.0f, 230 to 5.5f, 910 to 0f, 3600 to -1.0f, 14000 to 0.5f), bassBoost = 680, loudnessMb = 180),
        BuiltIn("pop", "Pop", listOf(60 to 2.5f, 230 to 1.5f, 910 to 0f, 3600 to 2.8f, 14000 to 3.8f), virtualizer = 180),
        BuiltIn("rock", "Rock", listOf(60 to 5.0f, 230 to 2.5f, 910 to -1.5f, 3600 to 3.2f, 14000 to 4.5f), bassBoost = 220),
        BuiltIn("classical", "Classical", listOf(60 to 3.5f, 230 to 1.5f, 910 to -1.0f, 3600 to 2.5f, 14000 to 4.0f), virtualizer = 280),
        BuiltIn("jazz", "Jazz", listOf(60 to 3.2f, 230 to 2.0f, 910 to 1.0f, 3600 to 2.2f, 14000 to 3.0f), virtualizer = 200),
        BuiltIn("acoustic", "Acoustic", listOf(60 to 2.8f, 230 to 2.0f, 910 to 1.2f, 3600 to 3.0f, 14000 to 2.5f)),
        BuiltIn("electronic", "Electronic", listOf(60 to 6.0f, 230 to 3.0f, 910 to -1.5f, 3600 to 2.5f, 14000 to 5.2f), bassBoost = 420, virtualizer = 320),
        BuiltIn("vocal", "Vocal", listOf(60 to -2.0f, 230 to 0.5f, 910 to 4.5f, 3600 to 3.5f, 14000 to 0.5f)),
        BuiltIn("treble_boost", "Treble Boost", listOf(60 to 0f, 230 to 0f, 910 to 1.0f, 3600 to 4.5f, 14000 to 7.0f)),
    )

    fun byKey(key: String): BuiltIn? = BUILT_IN.firstOrNull { it.key == key }

    fun evaluateMb(
        curve: List<Pair<Int, Float>>,
        freqsHz: List<Int>,
        minMb: Int,
        maxMb: Int,
    ): List<Int> {
        if (curve.isEmpty()) return freqsHz.map { 0 }
        val sorted = curve.sortedBy { it.first }
        return freqsHz.map { freq ->
            val safeF = freq.coerceAtLeast(1).toDouble()
            val db = when {
                safeF <= sorted.first().first -> sorted.first().second
                safeF >= sorted.last().first -> sorted.last().second
                else -> {
                    val idx = sorted.indexOfLast { it.first <= safeF }.coerceIn(0, sorted.lastIndex - 1)
                    val (f0, g0) = sorted[idx]
                    val (f1, g1) = sorted[idx + 1]
                    val t = ((ln(safeF) - ln(f0.toDouble())) / (ln(f1.toDouble()) - ln(f0.toDouble())))
                        .toFloat()
                        .coerceIn(0f, 1f)
                    g0 + (g1 - g0) * t
                }
            }
            (db * 100f).roundToInt().coerceIn(minMb, maxMb)
        }
    }
}

fun formatFreqHz(freqHz: Int): String = when {
    freqHz >= 1000 -> {
        val khz = freqHz / 1000f
        if (khz % 1f < 0.05f) "${khz.roundToInt()} kHz"
        else "%.1f kHz".format(khz)
    }
    else -> "$freqHz Hz"
}

/**
 * Real Android native DSP engine managing Equalizer, BassBoost, Virtualizer,
 * and LoudnessEnhancer attached cleanly to the active MediaPlayer audio session.
 */
class AudioEffectsEngine(
    initialConfig: EqualizerConfig = EqualizerConfig(),
) {
    private var attachedSessionId: Int = -1
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    var config: EqualizerConfig = initialConfig
        private set

    var capabilities: EqCapabilities = EqCapabilities()
        private set

    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0) return
        if (sessionId == attachedSessionId && equalizer != null) {
            applyConfig(config)
            return
        }
        release()
        attachedSessionId = sessionId

        var eqOk = false
        var bands = 0
        var minMb = -1500
        var maxMb = 1500
        val freqs = mutableListOf<Int>()

        try {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            bands = eq.numberOfBands.toInt().coerceAtLeast(0)
            val range = eq.bandLevelRange
            if (range.size >= 2) {
                minMb = range[0].toInt()
                maxMb = range[1].toInt()
            }
            for (i in 0 until bands) {
                freqs.add((eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(20))
            }
            eqOk = bands > 0
        } catch (t: Throwable) {
            Log.w(TAG, "Equalizer unsupported on session $sessionId", t)
            equalizer = null
        }

        val bassOk = try {
            val bb = BassBoost(0, sessionId)
            bassBoost = bb
            bb.strengthSupported
        } catch (t: Throwable) {
            Log.w(TAG, "BassBoost unsupported on session $sessionId", t)
            bassBoost = null
            false
        }

        val virtOk = try {
            val vz = Virtualizer(0, sessionId)
            virtualizer = vz
            vz.strengthSupported
        } catch (t: Throwable) {
            Log.w(TAG, "Virtualizer unsupported on session $sessionId", t)
            virtualizer = null
            false
        }

        val loudOk = try {
            loudnessEnhancer = LoudnessEnhancer(sessionId)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "LoudnessEnhancer unsupported on session $sessionId", t)
            loudnessEnhancer = null
            false
        }

        capabilities = EqCapabilities(
            eqSupported = eqOk,
            bandCount = bands,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            centerFreqsHz = freqs,
            bassBoostSupported = bassOk,
            virtualizerSupported = virtOk,
            loudnessSupported = loudOk,
        )

        // Normalize stored band count to match actual device hardware
        if (eqOk && config.bandLevelsMb.size != bands) {
            val preset = EqPresets.byKey(config.presetKey)
            val normalized = if (preset != null) {
                EqPresets.evaluateMb(preset.curve, freqs, minMb, maxMb)
            } else {
                List(bands) { idx -> config.bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(minMb, maxMb) }
            }
            config = config.copy(bandLevelsMb = normalized)
        }

        applyConfig(config)
    }

    fun applyConfig(next: EqualizerConfig) {
        config = next
        val enabled = next.enabled

        equalizer?.let { eq ->
            runCatching {
                eq.enabled = enabled
                val count = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (i in 0 until count) {
                    val target = if (enabled) {
                        next.bandLevelsMb.getOrElse(i) { 0 }.coerceIn(minMb, maxMb)
                    } else 0
                    eq.setBandLevel(i.toShort(), target.toShort())
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                val strength = if (enabled) next.bassBoost.coerceIn(0, 1000) else 0
                bb.enabled = enabled && strength > 0
                if (bb.strengthSupported) bb.setStrength(strength.toShort())
            }
        }

        virtualizer?.let { vz ->
            runCatching {
                val strength = if (enabled) next.virtualizer.coerceIn(0, 1000) else 0
                vz.enabled = enabled && strength > 0
                if (vz.strengthSupported) vz.setStrength(strength.toShort())
            }
        }

        loudnessEnhancer?.let { le ->
            runCatching {
                val gain = if (enabled) next.loudnessGainMb.coerceIn(0, 1500) else 0
                le.enabled = enabled && gain > 0
                le.setTargetGain(gain)
            }
        }
    }

    fun effectiveBandsForDisplay(): List<EqBandInfo> {
        val freqs = capabilities.centerFreqsHz.ifEmpty { listOf(60, 230, 910, 3600, 14000) }
        return freqs.mapIndexed { idx, hz ->
            EqBandInfo(
                index = idx,
                centerFreqHz = hz,
                label = formatFreqHz(hz),
                levelMb = config.bandLevelsMb.getOrElse(idx) { 0 }
                    .coerceIn(capabilities.minLevelMb, capabilities.maxLevelMb),
            )
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        attachedSessionId = -1
    }

    companion object {
        private const val TAG = "AudioEffectsEngine"
    }
}
