package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.PlayerBg
import com.example.data.PlayerBgPreset
import com.example.data.Settings
import com.example.ui.theme.Velour
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Resolves the two atmospheric palette tones for the player background.
 * Cached by preset + artwork ambient pair so zero allocations happen during frames.
 */
@Composable
fun rememberPlayerBgPalette(
    preset: PlayerBgPreset,
    ambient1: Color,
    ambient2: Color,
): Pair<Color, Color> = remember(preset, ambient1, ambient2) {
    when (preset) {
        PlayerBgPreset.ARTWORK -> ambient1 to ambient2
        PlayerBgPreset.WARM_AMBER -> Color(0xFFE0A15C) to Color(0xFF5D2F1C)
        PlayerBgPreset.MIDNIGHT -> Color(0xFF4A78A8) to Color(0xFF1A223A)
        PlayerBgPreset.FOREST -> Color(0xFF5D9672) to Color(0xFF1B3028)
        PlayerBgPreset.VELVET_ROSE -> Color(0xFFC97882) to Color(0xFF3E1E2B)
        PlayerBgPreset.OBSIDIAN_SLATE -> Color(0xFF6B7785) to Color(0xFF20252E)
    }
}

/**
 * Lightweight, GPU-friendly customizable full-screen player background.
 * Supports Dynamic Ambient, Deep Obsidian, Artwork Gradient, Frosted Glass, Soft Aurora, and Minimal Solid.
 * Never performs expensive per-frame full-screen blur; pauses drift immediately when paused/hidden/reduced motion.
 */
@Composable
fun PlayerBackgroundLayer(
    settings: Settings,
    isPlaying: Boolean,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val t = Velour.tokens
    val (tone1, tone2) = rememberPlayerBgPalette(
        preset = settings.playerBgPreset,
        ambient1 = t.ambient1,
        ambient2 = t.ambient2,
    )

    val allowEffects = settings.ambient && !settings.disableEffects
    val gradStrength = settings.playerGradientIntensity.coerceIn(0f, 1f)
    val ambStrength = settings.playerAmbientIntensity.coerceIn(0f, 1f)
    val opacity = settings.playerBgOpacity.coerceIn(0.65f, 1f)

    val animateDrift = allowEffects &&
        isVisible &&
        isPlaying &&
        settings.gradientAnim &&
        settings.playerMotionEnabled &&
        !settings.reduceMotion &&
        (settings.playerBg == PlayerBg.AMBIENT || settings.playerBg == PlayerBg.AURORA)

    val drift by if (animateDrift) {
        rememberInfiniteTransition(label = "velourBgDrift").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (settings.playerBg == PlayerBg.AURORA) 18000 else 22000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "driftPhase",
        )
    } else {
        remember { mutableFloatStateOf(0.28f) }
    }

    val baseBg = when (settings.playerBg) {
        PlayerBg.OBSIDIAN -> Color(0xFF06070A).copy(alpha = opacity)
        PlayerBg.SOLID -> t.bg.copy(alpha = opacity.coerceAtLeast(0.92f))
        PlayerBg.TRANSLUCENT -> lerp(t.bg, tone2, 0.14f * gradStrength).copy(alpha = (opacity * 0.88f).coerceIn(0.60f, 0.96f))
        PlayerBg.ARTWORK_GRADIENT -> lerp(Color(0xFF090A0E), tone2, 0.28f * gradStrength).copy(alpha = opacity)
        PlayerBg.AURORA -> Color(0xFF080A10).copy(alpha = opacity)
        PlayerBg.AMBIENT -> t.bg.copy(alpha = opacity)
    }

    Box(
        modifier = modifier
            .background(baseBg)
            .then(
                if (allowEffects && settings.playerBg != PlayerBg.SOLID) {
                    Modifier.drawBehind {
                        when (settings.playerBg) {
                            PlayerBg.AMBIENT -> {
                                val c1 = Offset(
                                    x = size.width * (0.14f + 0.26f * drift),
                                    y = size.height * (0.12f + 0.16f * drift),
                                )
                                val c2 = Offset(
                                    x = size.width * (0.86f - 0.24f * drift),
                                    y = size.height * (0.86f - 0.18f * drift),
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(tone1.copy(alpha = 0.42f * ambStrength), Color.Transparent),
                                        center = c1,
                                        radius = size.maxDimension * (0.58f + 0.14f * gradStrength),
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(tone2.copy(alpha = 0.40f * ambStrength), Color.Transparent),
                                        center = c2,
                                        radius = size.maxDimension * (0.52f + 0.14f * gradStrength),
                                    )
                                )
                            }

                            PlayerBg.OBSIDIAN -> {
                                // Ultra-dark velvet obsidian with subtle top crown glow
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            tone1.copy(alpha = 0.20f * ambStrength),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.18f),
                                        radius = size.maxDimension * 0.56f,
                                    )
                                )
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0xFF040507).copy(alpha = 0.62f * gradStrength),
                                        )
                                    )
                                )
                            }

                            PlayerBg.ARTWORK_GRADIENT -> {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            tone1.copy(alpha = 0.46f * gradStrength),
                                            tone2.copy(alpha = 0.34f * gradStrength),
                                            Color(0xFF090A0D).copy(alpha = 0.92f),
                                        )
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            tone1.copy(alpha = 0.22f * ambStrength),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.34f),
                                        radius = size.width * 0.92f,
                                    )
                                )
                            }

                            PlayerBg.TRANSLUCENT -> {
                                // Frosted glass sheen without expensive real-time blur passes
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.08f * ambStrength),
                                            tone1.copy(alpha = 0.22f * gradStrength),
                                            Color.Transparent,
                                            tone2.copy(alpha = 0.26f * gradStrength),
                                        ),
                                        start = Offset.Zero,
                                        end = Offset(size.width, size.height),
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.06f * ambStrength),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width * 0.22f, size.height * 0.14f),
                                        radius = size.maxDimension * 0.48f,
                                    )
                                )
                            }

                            PlayerBg.AURORA -> {
                                val angle = drift * 2f * PI.toFloat()
                                val thirdTone = lerp(tone1, t.accent, 0.45f)
                                val a1 = Offset(
                                    x = size.width * (0.30f + 0.24f * cos(angle)),
                                    y = size.height * (0.20f + 0.14f * sin(angle)),
                                )
                                val a2 = Offset(
                                    x = size.width * (0.72f + 0.20f * sin(angle)),
                                    y = size.height * (0.38f + 0.18f * cos(angle)),
                                )
                                val a3 = Offset(
                                    x = size.width * (0.45f - 0.20f * cos(angle)),
                                    y = size.height * (0.78f + 0.12f * sin(angle)),
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(tone1.copy(alpha = 0.36f * ambStrength), Color.Transparent),
                                        center = a1,
                                        radius = size.maxDimension * (0.46f + 0.16f * gradStrength),
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(thirdTone.copy(alpha = 0.28f * ambStrength), Color.Transparent),
                                        center = a2,
                                        radius = size.maxDimension * (0.42f + 0.14f * gradStrength),
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(tone2.copy(alpha = 0.34f * ambStrength), Color.Transparent),
                                        center = a3,
                                        radius = size.maxDimension * (0.48f + 0.12f * gradStrength),
                                    )
                                )
                            }

                            PlayerBg.SOLID -> Unit
                        }
                    }
                } else Modifier
            ),
    )
}
