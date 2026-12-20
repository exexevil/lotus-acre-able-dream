package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.data.ArtworkTransitionStyle
import com.example.data.MotionIntensity
import com.example.data.Track
import com.example.ui.theme.Velour
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Refined decorative playback-aware motion stage around album artwork.
 *
 * Strictly lightweight GPU transforms + simple Canvas layered halo & hairline ring.
 * Does NOT capture, analyze, or visualize audio (no RECORD_AUDIO or Visualizer API).
 * Automatically settles and stops all infinite transitions when paused, disabled,
 * or when reduced-motion preferences are active.
 */
@Composable
fun ArtworkMotionStage(
    track: Track,
    isPlaying: Boolean,
    motionEnabled: Boolean,
    artworkGlowEnabled: Boolean,
    intensity: MotionIntensity,
    transitionStyle: ArtworkTransitionStyle,
    reduceMotion: Boolean,
    disableEffects: Boolean,
    artRevision: Int,
    modifier: Modifier = Modifier,
    artworkContent: @Composable (Track) -> Unit,
) {
    val t = Velour.tokens
    val allowDecor = !disableEffects
    val animateActive = motionEnabled && isPlaying && !reduceMotion && allowDecor
    val factor = intensity.scaleFactor

    // Only instantiate InfiniteTransitions when actively playing & enabled so zero CPU/GPU frames run when idle
    val breathPhase by if (animateActive) {
        rememberInfiniteTransition(label = "velourArtworkBreath").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breathPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val ringPhase by if (animateActive) {
        rememberInfiniteTransition(label = "velourArtworkRing").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 11000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ringPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Smoothly settle scale and floating offset when pausing or toggling Motion off
    val targetScale = when {
        !motionEnabled || reduceMotion || disableEffects -> 1f
        isPlaying -> 1f + (0.018f * factor * (0.35f + 0.65f * breathPhase))
        else -> 0.968f
    }
    val artworkScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = if (isPlaying) 320 else 460, easing = FastOutSlowInEasing),
        label = "artworkScale",
    )

    val targetFloatDp = if (animateActive) (sin(ringPhase * 2f * PI).toFloat() * 2.2f * factor.coerceAtMost(1.25f)) else 0f
    val floatY by animateFloatAsState(
        targetValue = targetFloatDp,
        animationSpec = tween(durationMillis = if (animateActive) 180 else 420),
        label = "artworkFloatY",
    )

    val showGlow = artworkGlowEnabled && allowDecor
    val glowAlphaTarget = when {
        !showGlow -> 0f
        animateActive -> (0.22f + 0.14f * breathPhase) * factor.coerceAtMost(1.25f)
        isPlaying -> 0.22f
        else -> 0.10f
    }
    val glowAlpha by animateFloatAsState(
        targetValue = glowAlphaTarget.coerceIn(0f, 0.44f),
        animationSpec = tween(durationMillis = 440),
        label = "glowAlpha",
    )

    val accent1 = t.ambient1
    val accent2 = t.ambient2

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (showGlow && glowAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDim = size.minDimension
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val driftAngle = ringPhase * 2f * PI.toFloat()

                // Primary breathing core halo
                val pulseRadius = minDim * (0.62f + if (animateActive) 0.08f * factor * breathPhase else 0f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent1.copy(alpha = glowAlpha),
                            accent2.copy(alpha = glowAlpha * 0.42f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = pulseRadius,
                    ),
                    radius = pulseRadius,
                    center = center,
                )

                // Secondary subtle orbiting light accent while playing
                if (animateActive) {
                    val orbitCenter = Offset(
                        x = center.x + cos(driftAngle) * minDim * 0.14f,
                        y = center.y + sin(driftAngle) * minDim * 0.10f,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                t.accent.copy(alpha = glowAlpha * 0.34f),
                                Color.Transparent,
                            ),
                            center = orbitCenter,
                            radius = minDim * 0.46f,
                        ),
                        radius = minDim * 0.46f,
                        center = orbitCenter,
                    )

                    // Twin gentle expanding hairline rings
                    for (offset in listOf(0f, 0.5f)) {
                        val expand = (ringPhase + offset) % 1f
                        val ringAlpha = (1f - expand) * 0.18f * factor.coerceAtMost(1.25f)
                        if (ringAlpha > 0.01f) {
                            val ringRadius = minDim * (0.49f + 0.16f * expand)
                            drawCircle(
                                color = accent1.copy(alpha = ringAlpha),
                                radius = ringRadius,
                                center = center,
                                style = Stroke(width = 1.1.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = artworkScale
                    scaleY = artworkScale
                    translationY = floatY.dp.toPx()
                },
            contentAlignment = Alignment.Center,
        ) {
            val useTransition = !reduceMotion && motionEnabled && !disableEffects
            AnimatedContent(
                targetState = track,
                contentKey = { "${it.id}:${it.artPath}:$artRevision" },
                transitionSpec = {
                    artworkContentTransform(transitionStyle, useTransition)
                },
                label = "artworkTransition",
            ) { currentTrack ->
                artworkContent(currentTrack)
            }
        }
    }
}

private fun artworkContentTransform(
    style: ArtworkTransitionStyle,
    enabled: Boolean,
): ContentTransform {
    if (!enabled) {
        return fadeIn(tween(0)) togetherWith fadeOut(tween(0))
    }
    return when (style) {
        ArtworkTransitionStyle.CROSSFADE -> {
            (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.97f, animationSpec = tween(300, easing = FastOutSlowInEasing))) togetherWith
                fadeOut(tween(220, easing = FastOutSlowInEasing))
        }
        ArtworkTransitionStyle.SLIDE -> {
            (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 5 } +
                fadeIn(tween(250))) togetherWith
                (slideOutHorizontally(tween(250, easing = FastOutSlowInEasing)) { -it / 5 } +
                    fadeOut(tween(190)))
        }
        ArtworkTransitionStyle.SCALE -> {
            (scaleIn(initialScale = 0.90f, animationSpec = tween(300, easing = FastOutSlowInEasing)) +
                fadeIn(tween(260))) togetherWith
                (scaleOut(targetScale = 1.05f, animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                    fadeOut(tween(180)))
        }
    }
}
