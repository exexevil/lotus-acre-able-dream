package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ArtworkSize
import com.example.data.PlayerStyle
import com.example.data.ProgressStyle
import com.example.data.Settings
import com.example.data.Track
import com.example.data.TransportStyle
import com.example.ui.theme.Velour

/**
 * Lightweight, real-time miniature player preview pinned inside Player customization settings.
 * Reuses the actual [PlayerBackgroundLayer], [ArtImage], and styling tokens so changes reflect immediately
 * without instantiating a second heavy full-screen player.
 */
@Composable
fun PlayerLivePreview(
    settings: Settings,
    track: Track?,
    isPlaying: Boolean,
    artRevision: Int,
    compactHeight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val t = Velour.tokens
    val frameShape = RoundedCornerShape(22.dp)
    val previewTitle = track?.title ?: "Velvet Echoes"
    val previewArtist = track?.artist ?: "Whisper Night Session"
    val artPath = track?.artPath
    val artCorner = settings.artRadius.coerceIn(0, 20).dp
    val artShape = RoundedCornerShape((artCorner * 0.65f))
    val glowAlpha by animateColorAsState(
        targetValue = if (settings.playerMotionEnabled && settings.artworkGlow && !settings.disableEffects) {
            t.ambient1.copy(alpha = 0.28f * settings.motionIntensity.scaleFactor.coerceAtMost(1.2f))
        } else Color.Transparent,
        animationSpec = tween(220),
        label = "previewGlow",
    )
    val previewHeight: Dp = if (compactHeight) 172.dp else 212.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("player_live_preview"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "LIVE PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = t.accent,
            )
            Text(
                text = "${settings.playerStyle.label} · ${settings.playerBg.label}",
                style = MaterialTheme.typography.labelMedium,
                color = t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .clip(frameShape)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(t.fg.copy(alpha = 0.18f), t.line.copy(alpha = 0.4f))
                    ),
                    shape = frameShape,
                ),
        ) {
            // Real reusable background renderer (no duplicate animation loop)
            PlayerBackgroundLayer(
                settings = settings,
                isPlaying = false,
                isVisible = true,
                modifier = Modifier.fillMaxSize(),
            )

            // Handle indicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 7.dp)
                    .width(26.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(t.fg.copy(alpha = 0.28f)),
            )

            if (settings.playerMotionEnabled && !settings.disableEffects) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 10.dp)
                        .clip(CircleShape)
                        .background(t.bg.copy(alpha = 0.42f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = t.accent,
                            modifier = Modifier.size(10.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = settings.motionIntensity.label,
                            fontSize = 9.sp,
                            color = t.fg.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            when (settings.playerStyle) {
                PlayerStyle.COMPACT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PreviewArt(
                                artPath = artPath,
                                title = previewTitle,
                                artRevision = artRevision,
                                artShape = artShape,
                                glowColor = glowAlpha,
                                modifier = Modifier.size(if (compactHeight) 58.dp else 72.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(previewTitle, style = MaterialTheme.typography.titleMedium, color = t.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(previewArtist, style = MaterialTheme.typography.labelMedium, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (settings.showFavorite) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = t.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        PreviewControls(settings, isPlaying)
                    }
                }

                PlayerStyle.EDGE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PreviewArt(
                            artPath = artPath,
                            title = previewTitle,
                            artRevision = artRevision,
                            artShape = RoundedCornerShape(0.dp),
                            glowColor = glowAlpha,
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(0.95f),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                                .background(t.surface.copy(alpha = 0.88f))
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(previewTitle, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = t.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(previewArtist, style = MaterialTheme.typography.labelMedium, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (settings.showFavorite) {
                                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = t.accent, modifier = Modifier.size(15.dp))
                                }
                            }
                            PreviewControls(settings, isPlaying)
                        }
                    }
                }

                PlayerStyle.IMMERSIVE, PlayerStyle.STACKED -> {
                    val artSize = when {
                        compactHeight && settings.artworkSize == ArtworkSize.LG -> 72.dp
                        compactHeight -> 58.dp
                        settings.artworkSize == ArtworkSize.LG -> 94.dp
                        else -> 76.dp
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Spacer(Modifier.height(2.dp))
                        PreviewArt(
                            artPath = artPath,
                            title = previewTitle,
                            artRevision = artRevision,
                            artShape = artShape,
                            glowColor = glowAlpha,
                            modifier = Modifier.size(artSize),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(previewTitle, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = t.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(previewArtist, style = MaterialTheme.typography.labelMedium, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (settings.showFavorite) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = t.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                        PreviewControls(settings, isPlaying)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewArt(
    artPath: String?,
    title: String,
    artRevision: Int,
    artShape: RoundedCornerShape,
    glowColor: Color,
    modifier: Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (glowColor.alpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                        )
                    ),
            )
        }
        ArtImage(
            path = artPath,
            title = title,
            revision = artRevision,
            shape = artShape,
            modifier = Modifier.fillMaxSize(0.92f),
        )
    }
}

@Composable
private fun PreviewControls(settings: Settings, isPlaying: Boolean) {
    val t = Velour.tokens
    val barHeight = if (settings.progressStyle == ProgressStyle.THICK) 5.dp else 2.5.dp
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(CircleShape)
                .background(t.line),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(t.accent),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (settings.showShuffle) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = t.muted, modifier = Modifier.size(14.dp))
            } else {
                Spacer(Modifier.size(14.dp))
            }
            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = t.fg, modifier = Modifier.size(18.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (settings.transportStyle == TransportStyle.FILLED) t.accent else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (settings.transportStyle == TransportStyle.FILLED) t.accentInk else t.fg,
                    modifier = Modifier.size(18.dp),
                )
            }
            Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = t.fg, modifier = Modifier.size(18.dp))
            if (settings.showRepeat) {
                Icon(Icons.Rounded.Repeat, contentDescription = null, tint = t.muted, modifier = Modifier.size(14.dp))
            } else {
                Spacer(Modifier.size(14.dp))
            }
        }
    }
}
