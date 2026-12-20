package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArtworkSize
import com.example.data.MiniStyle
import com.example.data.MusicSheet
import com.example.data.PlayerBg
import com.example.data.PlayerStyle
import com.example.data.ProgressStyle
import com.example.data.RepeatMode
import com.example.data.Screen
import com.example.data.SurfaceStyle
import com.example.data.Track
import com.example.data.TransportStyle
import com.example.data.formatClock
import com.example.data.speedLabel
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.components.ArtImage
import com.example.ui.components.FavIcon
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour

@Composable
fun MiniPlayer(
    state: VelourUiState,
    progressSec: Double,
    vm: VelourViewModel,
) {
    val track = state.tracks.firstOrNull { it.id == state.playback.trackId } ?: return
    val t = Velour.tokens
    val s = state.settings
    val effects = !s.disableEffects && !s.reduceMotion
    val showNext = s.miniStyle != MiniStyle.MINIMAL && s.miniNext
    val showProgress = s.miniStyle != MiniStyle.MINIMAL && s.miniProgress
    val pct = if (track.duration > 0.0) (progressSec / track.duration).toFloat().coerceIn(0f, 1f) else 0f
    val corner = if (s.miniCompact || s.miniStyle == MiniStyle.MINIMAL) 16.dp else 24.dp
    val shape = RoundedCornerShape(corner)

    val bgColor = when {
        s.miniStyle == MiniStyle.AMBIENT -> lerp(t.surface, t.ambient1, 0.24f)
        s.surfaceStyle == SurfaceStyle.SOLID -> t.surface
        else -> t.surface.copy(alpha = s.miniOpacity.coerceIn(0.45f, 0.96f))
    }

    val gradientSweep = s.miniStyle == MiniStyle.GRADIENT && s.miniGradient && effects
    val sweepFraction by if (gradientSweep) {
        rememberInfiniteTransition(label = "miniSweep").animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), AnimRepeatMode.Restart),
            label = "sweepX",
        )
    } else {
        remember { mutableStateOf(0.5f) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX)
            .padding(bottom = 6.dp)
            .clip(shape)
            .background(bgColor)
            .then(
                if (gradientSweep) {
                    Modifier.drawBehind {
                        val center = size.width * sweepFraction
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    t.accent.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                                startX = center - size.width * 0.45f,
                                endX = center + size.width * 0.45f,
                            )
                        )
                    }
                } else Modifier
            )
            .border(1.dp, t.line, shape)
            .testTag("mini_player"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { vm.setPlayerOpen(true) }
                .padding(horizontal = 8.dp, vertical = if (s.miniCompact) 4.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtImage(
                path = track.artPath,
                title = track.title,
                revision = state.artRevision,
                modifier = Modifier.size(if (s.miniCompact) 38.dp else 44.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.labelLarge, color = t.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, style = MaterialTheme.typography.labelMedium, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            VelourIconButton(
                contentDescription = if (state.playback.playing) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                onClick = { vm.engine.toggle() },
                modifier = Modifier.testTag("mini_play_pause_button"),
            ) {
                Icon(
                    imageVector = if (state.playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
            if (showNext) {
                VelourIconButton(
                    contentDescription = stringResource(R.string.cd_next),
                    onClick = { vm.engine.next() },
                    modifier = Modifier.testTag("mini_next_button"),
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
        }
        if (showProgress) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(t.line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct)
                        .height(2.5.dp)
                        .background(t.accent),
                )
            }
        }
    }
}

@Composable
fun PlayerOverlay(
    state: VelourUiState,
    progressSec: Double,
    vm: VelourViewModel,
) {
    val track = state.tracks.firstOrNull { it.id == state.playback.trackId } ?: return
    val t = Velour.tokens
    val s = state.settings
    val effects = s.ambient && !s.disableEffects
    val live = effects && s.gradientAnim && !s.reduceMotion && s.playerBg == PlayerBg.AMBIENT

    val drift by if (live) {
        rememberInfiniteTransition(label = "ambientWash").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(20000, easing = LinearEasing), AnimRepeatMode.Reverse),
            label = "washDrift",
        )
    } else {
        remember { mutableStateOf(0.25f) }
    }

    val baseBg = if (s.playerBg == PlayerBg.SOLID) t.bg else t.bg.copy(alpha = 0.96f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBg)
            .then(
                if (s.playerBg != PlayerBg.SOLID && effects) {
                    Modifier.drawBehind {
                        val c1 = Offset(
                            x = size.width * (0.14f + 0.25f * drift),
                            y = size.height * (0.10f + 0.16f * drift),
                        )
                        val c2 = Offset(
                            x = size.width * (0.86f - 0.22f * drift),
                            y = size.height * (0.88f - 0.16f * drift),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(t.ambient1.copy(alpha = 0.34f), Color.Transparent),
                                center = c1,
                                radius = size.maxDimension * 0.65f,
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(t.ambient2.copy(alpha = 0.32f), Color.Transparent),
                                center = c2,
                                radius = size.maxDimension * 0.6f,
                            )
                        )
                    }
                } else Modifier
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                VelourIconButton(
                    contentDescription = stringResource(R.string.cd_close_player),
                    onClick = { vm.setPlayerOpen(false) },
                    modifier = Modifier.testTag("player_close_button"),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(28.dp))
                }
                Text(
                    text = stringResource(R.string.now_playing).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = t.muted,
                )
                VelourIconButton(
                    contentDescription = stringResource(R.string.cd_queue),
                    onClick = { vm.setSheet(MusicSheet.Queue) },
                    modifier = Modifier.testTag("player_queue_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }

            when (s.playerStyle) {
                PlayerStyle.EDGE -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ArtImage(
                            path = track.artPath,
                            title = track.title,
                            revision = state.artRevision,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                .background(t.surface)
                                .padding(horizontal = 24.dp, vertical = 22.dp),
                        ) {
                            PlayerMeta(track, s.showFavorite, vm)
                            Spacer(Modifier.height(20.dp))
                            PlayerControls(track, state, progressSec, vm)
                        }
                    }
                }

                PlayerStyle.COMPACT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Spacer(Modifier.height(40.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtImage(
                                path = track.artPath,
                                title = track.title,
                                revision = state.artRevision,
                                modifier = Modifier.size(112.dp),
                            )
                            Spacer(Modifier.width(16.dp))
                            Box(Modifier.weight(1f)) {
                                PlayerMeta(track, s.showFavorite, vm)
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        PlayerControls(track, state, progressSec, vm)
                    }
                }

                PlayerStyle.STACKED, PlayerStyle.IMMERSIVE -> {
                    val artFraction = if (s.artworkSize == ArtworkSize.LG) 0.84f else 0.68f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (s.playerStyle == PlayerStyle.IMMERSIVE) {
                            Spacer(Modifier.height(14.dp))
                        }
                        ArtImage(
                            path = track.artPath,
                            title = track.title,
                            revision = state.artRevision,
                            modifier = Modifier
                                .fillMaxWidth(artFraction)
                                .aspectRatio(1f),
                        )
                        Spacer(Modifier.height(24.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            PlayerMeta(track, s.showFavorite, vm)
                        }
                        Spacer(Modifier.height(22.dp))
                        PlayerControls(track, state, progressSec, vm)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(
                    onClick = { vm.engine.clear() },
                    modifier = Modifier.testTag("player_stop_button"),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = t.faint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stop", style = MaterialTheme.typography.bodyMedium, color = t.faint)
                }
            }
        }
    }
}

@Composable
private fun PlayerMeta(track: Track, showFavorite: Boolean, vm: VelourViewModel) {
    val t = Velour.tokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineMedium,
                color = t.fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyLarge,
                color = t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clickable {
                        vm.setPlayerOpen(false)
                        vm.open(Screen.Artist(track.artist))
                    }
                    .padding(vertical = 2.dp),
            )
            Text(
                text = track.album,
                style = MaterialTheme.typography.bodyMedium,
                color = t.faint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clickable {
                        vm.setPlayerOpen(false)
                        vm.open(Screen.Album(track.album, track.artist))
                    },
            )
        }
        if (showFavorite) {
            VelourIconButton(
                contentDescription = if (track.favorite) stringResource(R.string.cd_favorite_remove)
                else stringResource(R.string.cd_favorite_add),
                onClick = { vm.toggleFavorite(track.id) },
                modifier = Modifier.testTag("player_favorite_button"),
            ) {
                FavIcon(track.favorite)
            }
        }
    }
}

@Composable
private fun PlayerControls(
    track: Track,
    state: VelourUiState,
    progressSec: Double,
    vm: VelourViewModel,
) {
    val t = Velour.tokens
    val s = state.settings
    val pb = state.playback
    var dragValue by remember(track.id) { mutableStateOf<Float?>(null) }
    val duration = track.duration.toFloat().coerceAtLeast(0.01f)
    val shown = (dragValue ?: progressSec.toFloat()).coerceIn(0f, duration)
    val thick = s.progressStyle == ProgressStyle.THICK

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = shown,
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                dragValue?.let { vm.engine.seek(it.toDouble()) }
                dragValue = null
            },
            valueRange = 0f..duration,
            colors = SliderDefaults.colors(
                thumbColor = t.fg,
                activeTrackColor = t.accent,
                inactiveTrackColor = t.line,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(if (thick) 36.dp else 28.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatClock(shown.toDouble()), style = MaterialTheme.typography.labelMedium, color = t.muted)
            Text(formatClock(track.duration), style = MaterialTheme.typography.labelMedium, color = t.muted)
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (s.showShuffle) {
                VelourIconButton(
                    contentDescription = stringResource(R.string.cd_shuffle),
                    active = pb.shuffle,
                    onClick = { vm.engine.setShuffle(!pb.shuffle) },
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }

            VelourIconButton(
                contentDescription = stringResource(R.string.cd_previous),
                onClick = { vm.engine.previous() },
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(32.dp))
            }

            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(if (s.transportStyle == TransportStyle.FILLED) t.accent else Color.Transparent)
                    .clickable { vm.engine.toggle() }
                    .testTag("player_play_pause_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (pb.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (pb.playing) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                    tint = if (s.transportStyle == TransportStyle.FILLED) t.accentInk else t.fg,
                    modifier = Modifier.size(34.dp),
                )
            }

            VelourIconButton(
                contentDescription = stringResource(R.string.cd_next),
                onClick = { vm.engine.next() },
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(32.dp))
            }

            if (s.showRepeat) {
                VelourIconButton(
                    contentDescription = stringResource(R.string.cd_repeat),
                    active = pb.repeat != RepeatMode.OFF,
                    onClick = {
                        val next = when (pb.repeat) {
                            RepeatMode.OFF -> RepeatMode.ALL
                            RepeatMode.ALL -> RepeatMode.ONE
                            RepeatMode.ONE -> RepeatMode.OFF
                        }
                        vm.engine.setRepeat(next)
                    },
                ) {
                    Icon(
                        imageVector = if (pb.repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { vm.setSheet(MusicSheet.Speed) },
                modifier = Modifier.testTag("player_speed_button"),
            ) {
                Text("${speedLabel(pb.speed)}", color = t.muted)
            }
            TextButton(
                onClick = {
                    vm.setPlayerOpen(false)
                    vm.open(Screen.Equalizer)
                },
                modifier = Modifier.testTag("player_eq_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (state.eqConfig.enabled) t.accent else t.muted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("EQ", color = if (state.eqConfig.enabled) t.accent else t.muted)
            }
            TextButton(
                onClick = {
                    vm.setPlayerOpen(false)
                    vm.open(Screen.Lyrics)
                },
                modifier = Modifier.testTag("player_lyrics_button"),
            ) {
                val hasLyrics = state.currentLyrics != null && !state.currentLyrics.isEmpty
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = if (hasLyrics) t.accent else t.muted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Lyrics", color = if (hasLyrics) t.accent else t.muted)
            }
            TextButton(
                onClick = { vm.setSheet(MusicSheet.Sleep) },
                modifier = Modifier.testTag("player_sleep_button"),
            ) {
                Text(if (state.sleepUntilMs != null) "Sleep on" else "Sleep", color = if (state.sleepUntilMs != null) t.accent else t.muted)
            }
        }
        if (pb.error != null) {
            Text(
                text = pb.error,
                style = MaterialTheme.typography.bodyMedium,
                color = t.danger,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp),
            )
        }
    }
}

@Composable
fun QueueList(
    state: VelourUiState,
    vm: VelourViewModel,
) {
    val t = Velour.tokens
    val queueIds = state.playback.queueIds
    if (queueIds.isEmpty()) {
        Text(
            "The queue is empty. Play a song and upcoming tracks will wait here.",
            style = MaterialTheme.typography.bodyMedium,
            color = t.muted,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        queueIds.forEachIndexed { idx, id ->
            val track = state.tracks.firstOrNull { it.id == id } ?: return@forEachIndexed
            val isCurrent = idx == state.playback.index
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isCurrent) t.surface2 else Color.Transparent)
                    .clickable { vm.playIds(queueIds, id) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtImage(
                    path = track.artPath,
                    title = track.title,
                    revision = state.artRevision,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        track.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isCurrent) t.accent else t.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (isCurrent) "Playing" else track.artist,
                        style = MaterialTheme.typography.labelMedium,
                        color = t.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (idx > 0) {
                    VelourIconButton("Move up", onClick = { vm.engine.move(idx, idx - 1) }) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                if (idx < queueIds.lastIndex) {
                    VelourIconButton("Move down", onClick = { vm.engine.move(idx, idx + 1) }) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                TextButton(onClick = { vm.engine.removeAt(idx) }) {
                    Text("Remove", style = MaterialTheme.typography.labelMedium, color = t.muted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { vm.setSheet(MusicSheet.NewPlaylist(queueIds)) },
                colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                shape = CircleShape,
            ) {
                Text("Save as playlist")
            }
            OutlinedButton(
                onClick = {
                    vm.ask(
                        title = "Clear queue?",
                        body = "Playback will stop.",
                        confirm = "Clear",
                        danger = true,
                        run = { vm.engine.clear() },
                    )
                },
                shape = CircleShape,
            ) {
                Text("Clear", color = t.fg)
            }
        }
    }
}
