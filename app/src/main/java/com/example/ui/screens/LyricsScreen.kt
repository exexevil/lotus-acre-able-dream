package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LrcParser
import com.example.data.LyricsHighlightStyle
import com.example.data.ParsedLyrics
import com.example.data.formatClock
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.components.ArtImage
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour

@Composable
fun LyricsScreen(
    state: VelourUiState,
    lyrics: ParsedLyrics?,
    loading: Boolean,
    vm: VelourViewModel,
    onImportLyrics: () -> Unit,
    onClose: () -> Unit,
) {
    val t = Velour.tokens
    val s = state.settings
    val track = state.playback.trackId?.let { state.trackById[it] }
    val progressSec by vm.progressSec.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    val positionMs = (progressSec * 1000.0).toLong()
    val activeIndex by remember(lyrics, positionMs) {
        derivedStateOf {
            if (lyrics != null && lyrics.isSynced) {
                LrcParser.findActiveIndex(lyrics.lines, positionMs)
            } else -1
        }
    }

    LaunchedEffect(activeIndex, s.lyricsAutoScroll, listState.isScrollInProgress) {
        if (s.lyricsAutoScroll && activeIndex >= 0 && !listState.isScrollInProgress) {
            val target = (activeIndex - 2).coerceAtLeast(0)
            if (s.reduceMotion) {
                listState.scrollToItem(target)
            } else {
                listState.animateScrollToItem(target)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(t.bg)
            .then(
                if (!s.disableEffects && s.ambient) {
                    Modifier.drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(t.ambient1.copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(size.width * 0.2f, size.height * 0.12f),
                                radius = size.maxDimension * 0.7f,
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(t.ambient2.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(size.width * 0.8f, size.height * 0.85f),
                                radius = size.maxDimension * 0.65f,
                            )
                        )
                    }
                } else Modifier
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = t.pagePaddingX, vertical = 16.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                VelourIconButton(
                    contentDescription = stringResource(R.string.cd_back),
                    onClick = onClose,
                    modifier = Modifier.testTag("lyrics_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(22.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lyrics?.isSynced == true) "SYNCED LYRICS" else "LYRICS",
                        style = MaterialTheme.typography.labelSmall,
                        color = t.muted,
                    )
                    Text(
                        text = track?.title ?: "No song playing",
                        style = MaterialTheme.typography.titleMedium,
                        color = t.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                VelourIconButton(
                    contentDescription = "Import lyrics",
                    onClick = onImportLyrics,
                    modifier = Modifier.testTag("lyrics_import_button"),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = t.accent, modifier = Modifier.size(22.dp))
                }
            }

            if (track != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        ArtImage(
                            path = track.artPath,
                            title = track.title,
                            revision = state.artRevision,
                            targetSizePx = 192,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            lyrics?.source?.takeIf { it.isNotBlank() }?.let { src ->
                                val label = when (src) {
                                    "imported", "linked" -> "Imported file"
                                    "local" -> "Sidecar .lrc"
                                    "matched" -> "Auto-matched"
                                    "embedded" -> "Embedded tag"
                                    else -> "Local lyrics"
                                }
                                Text(label, style = MaterialTheme.typography.labelSmall, color = t.accent)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { vm.patchSettings { it.copy(lyricsAutoScroll = !it.lyricsAutoScroll) } }) {
                            Text(
                                text = if (s.lyricsAutoScroll) "Auto" else "Manual",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (s.lyricsAutoScroll) t.accent else t.muted,
                            )
                        }
                        if (lyrics != null && (lyrics.source == "imported" || lyrics.source == "linked")) {
                            VelourIconButton("Remove linked lyrics", onClick = { vm.unlinkLyrics(track.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = t.muted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Lyrics content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    track == null -> {
                        Text("Play a song to view offline lyrics.", color = t.muted, style = MaterialTheme.typography.bodyLarge)
                    }
                    loading -> {
                        Text("Searching local lyrics…", color = t.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    lyrics == null || lyrics.isEmpty -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = t.faint, modifier = Modifier.size(44.dp))
                            Text("No local lyrics found", style = MaterialTheme.typography.titleMedium, color = t.fg)
                            Text(
                                "Place a matching .lrc file beside your song or import one from storage. Works 100% offline.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.muted,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = onImportLyrics,
                                colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                                shape = CircleShape,
                            ) {
                                Text("Import .lrc / .txt")
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            itemsIndexed(
                                items = lyrics.lines,
                                key = { idx, line -> "${idx}-${line.timeMs ?: -1}" },
                            ) { index, line ->
                                val isActive = lyrics.isSynced && index == activeIndex
                                val isPast = lyrics.isSynced && activeIndex >= 0 && index < activeIndex
                                val targetColor = when {
                                    isActive -> when (s.lyricsHighlightStyle) {
                                        LyricsHighlightStyle.ACCENT -> t.accent
                                        LyricsHighlightStyle.GLOW, LyricsHighlightStyle.BOLD -> t.fg
                                    }
                                    isPast -> t.muted.copy(alpha = 0.55f)
                                    else -> t.muted.copy(alpha = 0.72f)
                                }
                                val lineColor by animateColorAsState(
                                    targetValue = targetColor,
                                    animationSpec = tween(if (s.reduceMotion) 0 else 220),
                                    label = "lyricColor",
                                )
                                val targetScale = if (isActive && !s.reduceMotion) 1.04f else 1f
                                val lineScale by animateFloatAsState(
                                    targetValue = targetScale,
                                    animationSpec = tween(if (s.reduceMotion) 0 else 220),
                                    label = "lyricScale",
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .then(
                                            if (isActive && s.lyricsHighlightStyle == LyricsHighlightStyle.GLOW) {
                                                Modifier.background(t.accent.copy(alpha = 0.12f))
                                            } else Modifier
                                        )
                                        .clickable(enabled = line.timeMs != null) {
                                            line.timeMs?.let { ms -> vm.engine.seek(ms / 1000.0) }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = line.text,
                                            fontSize = s.lyricsFontSize.sp,
                                            lineHeight = (s.lyricsFontSize * 1.38f).sp,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                            color = lineColor,
                                            modifier = Modifier
                                                .weight(1f)
                                                .graphicsLayer {
                                                    scaleX = lineScale
                                                    scaleY = lineScale
                                                },
                                        )
                                        if (isActive && line.timeMs != null) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = formatClock(line.timeMs / 1000.0),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = t.accent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact bottom playback controls inside full-screen lyrics
            if (track != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Text(formatClock(progressSec), style = MaterialTheme.typography.labelMedium, color = t.muted)
                    VelourIconButton(stringResource(R.string.cd_previous), onClick = { vm.engine.previous() }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(t.accent)
                            .clickable { vm.engine.toggle() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = t.accentInk,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    VelourIconButton(stringResource(R.string.cd_next), onClick = { vm.engine.next() }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(28.dp))
                    }
                    Text(formatClock(track.duration), style = MaterialTheme.typography.labelMedium, color = t.muted)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    OutlinedButton(onClick = onImportLyrics, shape = CircleShape) {
                        Text(if (lyrics == null) "Add lyrics" else "Replace lyrics", color = t.fg)
                    }
                }
            }
        }
    }
}
