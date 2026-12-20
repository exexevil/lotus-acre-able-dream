package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.computeTargetVolumeStep
import com.example.ui.theme.Velour
import kotlin.math.roundToInt

@Immutable
data class VolumeSnapshot(
    val current: Int = 0,
    val min: Int = 0,
    val max: Int = 15,
    val isFixed: Boolean = false,
    val dragFraction: Float = 0f,
) {
    val fraction: Float
        get() = if (max <= min) 0f else ((current - min).toFloat() / (max - min).toFloat()).coerceIn(0f, 1f)

    val displayFraction: Float
        get() = dragFraction.coerceIn(0f, 1f)

    val percent: Int
        get() = (displayFraction * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Lightweight controller for Android's STREAM_MUSIC volume only.
 * Never touches ringtone, alarm, or notification volume streams.
 * Respects hardware fixed-volume policies gracefully.
 */
class MusicVolumeController(context: Context) {
    private val audioManager: AudioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun snapshot(): VolumeSnapshot {
        val minVol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
        } else {
            0
        }
        val maxVol = runCatching { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
            .getOrDefault(15)
            .coerceAtLeast(minVol)
        val curVol = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }
            .getOrDefault(minVol)
            .coerceIn(minVol, maxVol)
        val fixed = runCatching { audioManager.isVolumeFixed }.getOrDefault(false)
        val frac = if (maxVol <= minVol) 0f else ((curVol - minVol).toFloat() / (maxVol - minVol).toFloat()).coerceIn(0f, 1f)
        return VolumeSnapshot(
            current = curVol,
            min = minVol,
            max = maxVol,
            isFixed = fixed,
            dragFraction = frac,
        )
    }

    /**
     * Applies a cumulative normalized delta relative to [startSnapshot].
     * Returns updated snapshot and whether the integer hardware volume step changed.
     */
    fun applyDragDelta(startSnapshot: VolumeSnapshot, cumulativeDeltaFraction: Float): Pair<VolumeSnapshot, Boolean> {
        if (startSnapshot.isFixed || startSnapshot.max <= startSnapshot.min) {
            return startSnapshot to false
        }
        val smoothFrac = (startSnapshot.fraction + cumulativeDeltaFraction).coerceIn(0f, 1f)
        val targetStep = computeTargetVolumeStep(
            startVolume = startSnapshot.current,
            cumulativeDeltaFraction = cumulativeDeltaFraction,
            minVolume = startSnapshot.min,
            maxVolume = startSnapshot.max,
        )
        val prev = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(startSnapshot.current)
        val changed = targetStep != prev
        if (changed) {
            runCatching {
                audioManager.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    targetStep,
                    0, // Suppress system HUD so VELOUR's glass indicator stays clean and calm
                )
            }
        }
        return startSnapshot.copy(current = targetStep, dragFraction = smoothFrac) to changed
    }
}

/**
 * Translucent obsidian glass volume indicator shown during vertical artwork volume drags.
 * Uses only lightweight shapes, alpha, and transform animations (no heavy blur passes).
 */
@Composable
fun GlassVolumeIndicator(
    visible: Boolean,
    volume: VolumeSnapshot,
    modifier: Modifier = Modifier,
) {
    val t = Velour.tokens
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.92f, animationSpec = tween(140)),
        exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.94f, animationSpec = tween(220)),
        modifier = modifier,
    ) {
        val icon = when {
            volume.isFixed -> Icons.AutoMirrored.Rounded.VolumeOff
            volume.displayFraction <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeMute
            volume.displayFraction < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
            else -> Icons.AutoMirrored.Rounded.VolumeUp
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(t.bg.copy(alpha = 0.78f))
                .border(1.dp, t.fg.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "Media volume",
                    tint = if (volume.isFixed) t.muted else t.accent,
                    modifier = Modifier.size(22.dp),
                )
                if (volume.isFixed) {
                    Text(
                        text = "Fixed",
                        style = MaterialTheme.typography.labelMedium,
                        color = t.muted,
                    )
                } else {
                    // Vertical translucent level bar
                    Box(
                        modifier = Modifier
                            .width(7.dp)
                            .height(104.dp)
                            .clip(CircleShape)
                            .background(t.fg.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(volume.displayFraction)
                                .clip(CircleShape)
                                .background(t.accent),
                        )
                    }
                    Text(
                        text = "${volume.percent}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                        ),
                        color = t.fg,
                    )
                }
            }
        }
    }
}

/**
 * Compact horizontal glass feedback pill (used for gesture confirmations like play/pause or skip).
 */
@Composable
fun GlassGesturePill(
    visible: Boolean,
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Velour.tokens
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.88f, animationSpec = tween(140)),
        exit = fadeOut(tween(240)) + scaleOut(targetScale = 0.92f, animationSpec = tween(220)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(t.bg.copy(alpha = 0.80f))
                .border(1.dp, t.fg.copy(alpha = 0.14f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = t.fg,
            )
        }
    }
}
