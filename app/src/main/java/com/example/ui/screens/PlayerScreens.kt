package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ArtworkSize
import com.example.data.MiniStyle
import com.example.data.MusicSheet
import com.example.data.PlayerStyle
import com.example.data.ProgressStyle
import com.example.data.RepeatMode
import com.example.data.Screen
import com.example.data.Track
import com.example.data.TransportStyle
import com.example.data.formatClock
import com.example.data.shouldDismissPlayer
import com.example.data.shouldExpandPlayer
import com.example.data.shouldExpandPlayerFromThumbnail
import com.example.data.speedLabel
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.components.ArtImage
import com.example.ui.components.ArtworkMotionStage
import com.example.ui.components.FavIcon
import com.example.ui.components.GlassGesturePill
import com.example.ui.components.GlassVolumeIndicator
import com.example.ui.components.MusicVolumeController
import com.example.ui.components.PlayerBackgroundLayer
import com.example.ui.components.PlayerExpansionState
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MiniDragAxis { NONE, HORIZONTAL, VERTICAL_EXPAND }
private enum class ArtDragAxis { NONE, HORIZONTAL, VERTICAL_VOLUME, VERTICAL_DISMISS }

/**
 * Smooth frame-rate display interpolation between AudioEngine's 120ms position emissions.
 * Snaps immediately on seeks (>0.35s jump), track changes, pause, or reduce-motion mode.
 */
@Composable
private fun rememberSmoothProgress(
    trackId: String,
    reportedSec: Double,
    durationSec: Double,
    isPlaying: Boolean,
    speed: Float,
    active: Boolean,
): Float {
    val dur = durationSec.toFloat().coerceAtLeast(0.01f)
    var displaySec by remember(trackId) { mutableFloatStateOf(reportedSec.toFloat().coerceIn(0f, dur)) }

    LaunchedEffect(trackId, reportedSec, isPlaying, speed, active) {
        val target = reportedSec.toFloat().coerceIn(0f, dur)
        if (!isPlaying || !active || abs(displaySec - target) > 0.35f) {
            displaySec = target
        } else {
            // Gently converge toward latest reported MediaPlayer position
            displaySec = displaySec * 0.35f + target * 0.65f
        }
        if (isPlaying && active) {
            var lastNs = 0L
            while (true) {
                val frameNs = withFrameNanos { it }
                if (lastNs != 0L) {
                    val dtSec = ((frameNs - lastNs) / 1_000_000_000.0f).coerceIn(0f, 0.08f)
                    displaySec = (displaySec + dtSec * speed).coerceIn(0f, dur)
                }
                lastNs = frameNs
            }
        }
    }
    return displaySec.coerceIn(0f, dur)
}

@Composable
fun MiniPlayer(
    state: VelourUiState,
    expandState: PlayerExpansionState,
    expandTravelPx: Float,
    vm: VelourViewModel,
    modifier: Modifier = Modifier,
) {
    val track = state.playback.trackId?.let { state.trackById[it] } ?: return
    val t = Velour.tokens
    val s = state.settings
    val pb = state.playback
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val effects = !s.disableEffects && !s.reduceMotion
    val showNext = s.miniStyle != MiniStyle.MINIMAL && s.miniNext
    val showProgress = s.miniStyle != MiniStyle.MINIMAL && s.miniProgress

    // Independent mini-player geometry & glass surface (completely decoupled from VelourDock)
    val corner = s.miniCornerRadius.coerceIn(12, 32).dp
    val shape = RoundedCornerShape(corner)
    val miniAlpha = s.miniOpacity.coerceIn(0.18f, 0.98f)
    val miniBorderAlpha = s.miniBorderAlpha.coerceIn(0f, 0.5f)
    val extraInset = s.miniHorizontalInset.coerceIn(0, 16).dp

    val bgColor = when (s.miniStyle) {
        MiniStyle.CLEAR_GLASS -> Color(0xFF0A0C12).copy(alpha = (miniAlpha * 0.48f).coerceIn(0.12f, 0.66f))
        MiniStyle.FROSTED -> lerp(t.surface, Color.White, 0.08f).copy(alpha = (miniAlpha * 0.72f).coerceIn(0.20f, 0.84f))
        MiniStyle.GLASS -> lerp(Color(0xFF0C0E14), t.surface, 0.60f).copy(alpha = (miniAlpha * 0.76f).coerceIn(0.16f, 0.86f))
        MiniStyle.AMBIENT -> lerp(t.surface, t.ambient1, 0.28f).copy(alpha = (miniAlpha * 0.78f).coerceIn(0.22f, 0.88f))
        MiniStyle.GRADIENT -> t.surface.copy(alpha = (miniAlpha * 0.78f).coerceIn(0.20f, 0.88f))
        MiniStyle.MINIMAL -> t.surface.copy(alpha = (miniAlpha * 0.56f).coerceIn(0.12f, 0.78f))
        MiniStyle.SOLID -> t.surface
    }

    val borderBrush = remember(s.miniStyle, miniBorderAlpha, t.fg, t.line) {
        when (s.miniStyle) {
            MiniStyle.SOLID -> Brush.verticalGradient(listOf(t.line, t.line))
            else -> Brush.verticalGradient(
                listOf(
                    t.fg.copy(alpha = miniBorderAlpha.coerceAtLeast(0.02f)),
                    t.fg.copy(alpha = miniBorderAlpha * 0.28f),
                )
            )
        }
    }

    // Stop ambient sweep animation whenever full-screen player covers the mini-player or music is paused
    val gradientSweep = s.miniStyle == MiniStyle.GRADIENT && s.miniGradient && effects && pb.playing && !state.playerOpen
    val sweepFraction by if (gradientSweep) {
        rememberInfiniteTransition(label = "miniSweep").animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), AnimRepeatMode.Restart),
            label = "sweepX",
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }

    val swipeTrackEnabled = s.miniSwipeTrack
    val swipeUpEnabled = s.miniSwipeUpExpand
    val doubleTapEnabled = s.miniDoubleTapPlayPause
    val hapticsEnabled = s.miniHaptics
    val touchSlopPx = with(density) { (8.dp * s.gestureSensitivity.thresholdFactor).toPx() }
    val horizontalThresholdPx = with(density) { (64.dp * s.gestureSensitivity.thresholdFactor).toPx() }
    val minFlingDispPx = with(density) { 42.dp.toPx() }
    val expandTravel = expandTravelPx.coerceAtLeast(with(density) { 420.dp.toPx() })

    val dragX = remember { Animatable(0f) }
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var miniAxis by remember { mutableStateOf(MiniDragAxis.NONE) }
    var cardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var thumbCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentPlayback by rememberUpdatedState(pb)

    val shownDragX = if (miniAxis == MiniDragAxis.HORIZONTAL) rawDragX else dragX.value
    val horizontalProgress = (abs(shownDragX) / horizontalThresholdPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX + extraInset)
            .padding(bottom = if (s.miniBottomGap == 0) 6.dp else 0.dp),
    ) {
        // Subtle background swipe affordance cues visible only while horizontally dragging
        if (miniAxis == MiniDragAxis.HORIZONTAL && horizontalProgress > 0.08f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(t.accent.copy(alpha = 0.12f * horizontalProgress))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = t.accent.copy(alpha = if (shownDragX > 0f) horizontalProgress else 0f),
                    modifier = Modifier.size(22.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = t.accent.copy(alpha = if (shownDragX < 0f) horizontalProgress else 0f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = shownDragX * 0.62f
                }
                .clip(shape)
                .background(bgColor)
                .then(
                    if (s.miniStyle != MiniStyle.SOLID && s.miniStyle != MiniStyle.MINIMAL && !s.disableEffects) {
                        Modifier.drawBehind {
                            // Subtle top inner glass specular sheen
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (s.miniStyle == MiniStyle.FROSTED) 0.11f else 0.07f),
                                        Color.Transparent,
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.52f,
                                )
                            )
                            if (gradientSweep) {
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
                        }
                    } else Modifier
                )
                .border(1.dp, borderBrush, shape)
                .onGloballyPositioned { cardCoords = it }
                .pointerInput(
                    swipeTrackEnabled,
                    swipeUpEnabled,
                    hapticsEnabled,
                    touchSlopPx,
                    horizontalThresholdPx,
                    expandTravel,
                    s.reduceMotion,
                ) {
                    if (!swipeTrackEnabled && !swipeUpEnabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        val c = cardCoords
                        val tc = thumbCoords
                        val startedOnThumbnail = if (c != null && tc != null && c.isAttached && tc.isAttached) {
                            c.localBoundingBoxOf(tc, clipBounds = false).contains(down.position)
                        } else {
                            false
                        }
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var totalDx = 0f
                        var totalDy = 0f
                        var axis = MiniDragAxis.NONE
                        var settled = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    break
                                }
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y
                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                if (axis == MiniDragAxis.NONE) {
                                    val absX = abs(totalDx)
                                    val absY = abs(totalDy)
                                    if (absX > touchSlopPx && absX > absY * 1.15f && swipeTrackEnabled) {
                                        axis = MiniDragAxis.HORIZONTAL
                                        miniAxis = axis
                                        change.consume()
                                    } else if (totalDy < -touchSlopPx && absY > absX * 1.15f && swipeUpEnabled) {
                                        axis = MiniDragAxis.VERTICAL_EXPAND
                                        miniAxis = axis
                                        expandState.beginDrag(0f)
                                        expandState.updateDragProgress((-totalDy / expandTravel).coerceIn(0f, 1f))
                                        change.consume()
                                    }
                                } else if (axis == MiniDragAxis.HORIZONTAL) {
                                    change.consume()
                                    rawDragX = totalDx.coerceIn(-horizontalThresholdPx * 1.6f, horizontalThresholdPx * 1.6f)
                                } else if (axis == MiniDragAxis.VERTICAL_EXPAND) {
                                    change.consume()
                                    // Direct 1:1 finger-following expansion of the full-screen player
                                    expandState.updateDragProgress((-totalDy / expandTravel).coerceIn(0f, 1f))
                                }
                            }
                            settled = true
                        } finally {
                            val vel = velocityTracker.calculateVelocity()
                            val completedAxis = axis
                            val releaseX = rawDragX
                            rawDragX = 0f
                            miniAxis = MiniDragAxis.NONE

                            if (completedAxis == MiniDragAxis.HORIZONTAL) {
                                if (settled) {
                                    val triggerNext = totalDx < -horizontalThresholdPx || vel.x < -900f
                                    val triggerPrev = totalDx > horizontalThresholdPx || vel.x > 900f
                                    if (triggerNext) {
                                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        vm.engine.next()
                                    } else if (triggerPrev) {
                                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        vm.engine.previous()
                                    }
                                }
                                if (releaseX != 0f) {
                                    scope.launch {
                                        dragX.snapTo(releaseX)
                                        dragX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                            } else if (completedAxis == MiniDragAxis.VERTICAL_EXPAND) {
                                val upwardDist = -totalDy
                                val upwardVel = -vel.y
                                val open = settled && if (startedOnThumbnail) {
                                    shouldExpandPlayerFromThumbnail(
                                        upwardDistancePx = upwardDist,
                                        expandTravelPx = expandTravel,
                                        upwardVelocityPxPerSec = upwardVel,
                                        minFlingDisplacementPx = minFlingDispPx,
                                    )
                                } else {
                                    shouldExpandPlayer(
                                        upwardDistancePx = upwardDist,
                                        expandTravelPx = expandTravel,
                                        upwardVelocityPxPerSec = upwardVel,
                                        minFlingDisplacementPx = minFlingDispPx,
                                    )
                                }
                                if (open && hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                expandState.settleTo(
                                    open = open,
                                    initialVelocityPerSec = upwardVel / expandTravel,
                                    reduceMotion = s.reduceMotion,
                                    onSettled = { if (open) vm.setPlayerOpen(true) },
                                )
                            }
                        }
                    }
                }
                .testTag("mini_player"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (doubleTapEnabled) {
                            Modifier.pointerInput(currentPlayback.trackId, hapticsEnabled) {
                                detectTapGestures(
                                    onTap = { vm.setPlayerOpen(true) },
                                    onDoubleTap = {
                                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        vm.engine.toggle()
                                    },
                                )
                            }
                        } else {
                            // Zero-latency single tap when double-tap is disabled
                            Modifier.clickable { vm.setPlayerOpen(true) }
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = if (s.miniCompact) 4.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtImage(
                    path = track.artPath,
                    title = track.title,
                    revision = state.artRevision,
                    targetSizePx = 192,
                    shape = RoundedCornerShape((corner * 0.62f).coerceAtLeast(8.dp)),
                    modifier = Modifier
                        .size(if (s.miniCompact) 38.dp else 44.dp)
                        .onGloballyPositioned { thumbCoords = it }
                        .testTag("mini_player_artwork"),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.labelLarge, color = t.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (pb.preparing) "Preparing…" else track.artist,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (pb.preparing) t.accent else t.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (pb.preparing) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = t.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    }
                } else {
                    VelourIconButton(
                        contentDescription = if (pb.playing) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                        onClick = { vm.engine.toggle() },
                        modifier = Modifier.testTag("mini_play_pause_button"),
                    ) {
                        Icon(
                            imageVector = if (pb.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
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
                MiniPlayerProgressBar(
                    track = track,
                    isPlaying = pb.playing,
                    speed = pb.speed,
                    playerOpen = state.playerOpen,
                    reduceMotion = s.reduceMotion,
                    vm = vm,
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    track: Track,
    isPlaying: Boolean,
    speed: Float,
    playerOpen: Boolean,
    reduceMotion: Boolean,
    vm: VelourViewModel,
) {
    val t = Velour.tokens
    val progressSec by vm.progressSec.collectAsStateWithLifecycle()
    val smoothSec = rememberSmoothProgress(
        trackId = track.id,
        reportedSec = progressSec,
        durationSec = track.duration,
        isPlaying = isPlaying,
        speed = speed,
        active = !playerOpen && !reduceMotion,
    )
    val pct = if (track.duration > 0.0) (smoothSec / track.duration).coerceIn(0.0, 1.0).toFloat() else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(t.fg.copy(alpha = 0.14f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(pct)
                .height(2.5.dp)
                .background(t.accent),
        )
    }
}

@Composable
fun PlayerOverlay(
    state: VelourUiState,
    expandState: PlayerExpansionState,
    playerHeightPx: Float,
    vm: VelourViewModel,
) {
    val track = state.playback.trackId?.let { state.trackById[it] } ?: return
    val t = Velour.tokens
    val s = state.settings
    val pb = state.playback
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val volumeController = remember(context) { MusicVolumeController(context) }
    var volumeSnapshot by remember { mutableStateOf(volumeController.snapshot()) }
    var volumeHudVisible by remember { mutableStateOf(false) }
    var volumeHideJob by remember { mutableStateOf<Job?>(null) }

    var gestureFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var feedbackJob by remember { mutableStateOf<Job?>(null) }

    fun showVolumeHudTemporarily() {
        volumeHideJob?.cancel()
        if (s.showVolumeIndicator) {
            volumeHudVisible = true
            volumeHideJob = scope.launch {
                delay(950L)
                volumeHudVisible = false
            }
        }
    }

    fun showGestureFeedback(label: String, isPlayIcon: Boolean) {
        feedbackJob?.cancel()
        gestureFeedback = label to isPlayIcon
        feedbackJob = scope.launch {
            delay(850L)
            gestureFeedback = null
        }
    }

    LaunchedEffect(Unit) {
        volumeSnapshot = volumeController.snapshot()
    }
    DisposableEffect(Unit) {
        onDispose {
            volumeHideJob?.cancel()
            feedbackJob?.cancel()
        }
    }

    var measuredHeightPx by remember { mutableFloatStateOf(playerHeightPx) }
    val dismissTravelPx = measuredHeightPx.coerceAtLeast(playerHeightPx).coerceAtLeast(with(density) { 520.dp.toPx() })
    val minFlingDispPx = with(density) { 48.dp.toPx() }
    val flingVelThresholdPx = with(density) { 1250.dp.toPx() }
    val touchSlopPx = with(density) { (8.dp * s.gestureSensitivity.thresholdFactor).toPx() }

    var isDismissDragging by remember { mutableStateOf(false) }
    var isArtworkDragging by remember { mutableStateOf(false) }
    var showArtworkPullCue by remember { mutableStateOf(false) }

    fun finishDismissDrag(totalDy: Float, velocityY: Float, settled: Boolean) {
        isDismissDragging = false
        showArtworkPullCue = false
        val close = settled && shouldDismissPlayer(
            dragDistancePx = totalDy,
            containerHeightPx = dismissTravelPx,
            velocityYPxPerSec = velocityY,
            minFlingDisplacementPx = minFlingDispPx,
            dismissFraction = 0.70f,
            flingVelocityThresholdPx = flingVelThresholdPx,
        )
        if (close && s.gestureHaptics) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        expandState.settleTo(
            open = !close,
            initialVelocityPerSec = -velocityY / dismissTravelPx,
            reduceMotion = s.reduceMotion,
            onSettled = { if (close) vm.setPlayerOpen(false) },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { if (it.height > 0) measuredHeightPx = it.height.toFloat() },
        contentAlignment = Alignment.TopCenter,
    ) {
        PlayerBackgroundLayer(
            settings = s,
            isPlaying = pb.playing,
            isVisible = expandState.isVisible,
            modifier = Modifier.fillMaxSize(),
        )

        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 520.dp)
                .verticalScroll(scrollState, enabled = !isArtworkDragging && !isDismissDragging)
                .padding(bottom = 24.dp),
        ) {
            // ZONE 1: Upper Drag Handle & Header Zone (Downward swipe follows finger, 70% or fast fling minimizes)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(s.playerSwipeDownDismiss, s.gestureHaptics, dismissTravelPx, touchSlopPx) {
                        if (!s.playerSwipeDownDismiss) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)
                            var totalDx = 0f
                            var totalDy = 0f
                            var dismissing = false
                            var settled = false

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        break
                                    }
                                    val delta = change.positionChange()
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)

                                    if (!dismissing) {
                                        if (totalDy > touchSlopPx && abs(totalDy) > abs(totalDx)) {
                                            dismissing = true
                                            isDismissDragging = true
                                            expandState.beginDrag(1f)
                                            expandState.updateDragProgress((1f - totalDy / dismissTravelPx).coerceIn(0f, 1f))
                                            change.consume()
                                        } else if (abs(totalDx) > touchSlopPx && abs(totalDx) > abs(totalDy)) {
                                            break
                                        }
                                    } else {
                                        change.consume()
                                        expandState.updateDragProgress((1f - totalDy / dismissTravelPx).coerceIn(0f, 1f))
                                    }
                                }
                                settled = true
                            } finally {
                                if (dismissing) {
                                    val vy = velocityTracker.calculateVelocity().y
                                    finishDismissDrag(totalDy = totalDy, velocityY = vy, settled = settled)
                                }
                            }
                        }
                    }
                    .testTag("player_dismiss_header"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp, bottom = 2.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(t.fg.copy(alpha = if (isDismissDragging) 0.50f else 0.24f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    VelourIconButton(
                        contentDescription = stringResource(R.string.cd_close_player),
                        onClick = {
                            expandState.settleTo(
                                open = false,
                                reduceMotion = s.reduceMotion,
                                onSettled = { vm.setPlayerOpen(false) },
                            )
                        },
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
            }

            // ZONE 2: Artwork Gesture Zone
            // - Upper 18% strip: downward swipe = dismiss player (70% threshold or fast fling), horizontal = skip
            // - Lower 82% region: vertical swipe = STREAM_MUSIC volume, horizontal = skip
            // - Everywhere on artwork: double-tap = play/pause, long-press = track menu
            @Composable
            fun InteractiveArtwork(
                shape: Shape,
                modifier: Modifier,
            ) {
                val artDragX = remember { Animatable(0f) }
                var rawArtDragX by remember { mutableFloatStateOf(0f) }
                var isArtHorizontal by remember { mutableStateOf(false) }
                var artHeightPx by remember { mutableFloatStateOf(0f) }
                val swipeThresholdPx = with(density) { (78.dp * s.gestureSensitivity.thresholdFactor).toPx() }
                val volumeFullSpanPx = with(density) { (230.dp * s.gestureSensitivity.thresholdFactor).toPx() }

                Box(
                    modifier = modifier
                        .onSizeChanged { artHeightPx = it.height.toFloat() }
                        .semantics {
                            contentDescription = "${track.title} album artwork. Pull down from top edge to minimize, swipe vertically for volume, or horizontally to skip tracks."
                        }
                        .pointerInput(
                            track.id,
                            s.playerVolumeGesture,
                            s.playerSwipeTrack,
                            s.playerSwipeDownDismiss,
                            s.gestureHaptics,
                            s.showVolumeIndicator,
                            touchSlopPx,
                            swipeThresholdPx,
                            volumeFullSpanPx,
                            dismissTravelPx,
                        ) {
                            if (!s.playerVolumeGesture && !s.playerSwipeTrack && !s.playerSwipeDownDismiss) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                val startInDismissStrip = s.playerSwipeDownDismiss &&
                                    artHeightPx > 0f &&
                                    down.position.y <= artHeightPx * 0.18f

                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPosition(down.uptimeMillis, down.position)
                                var totalDx = 0f
                                var totalDy = 0f
                                var axis = ArtDragAxis.NONE
                                var startVolSnap = volumeController.snapshot()
                                var settled = false

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (!change.pressed) {
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            break
                                        }
                                        val delta = change.positionChange()
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                                        if (axis == ArtDragAxis.NONE) {
                                            val absX = abs(totalDx)
                                            val absY = abs(totalDy)
                                            if (startInDismissStrip && totalDy > touchSlopPx && absY > absX * 1.1f) {
                                                // Priority downward dismissal from upper 18% artwork strip
                                                axis = ArtDragAxis.VERTICAL_DISMISS
                                                isArtworkDragging = true
                                                isDismissDragging = true
                                                showArtworkPullCue = true
                                                expandState.beginDrag(1f)
                                                expandState.updateDragProgress((1f - totalDy / dismissTravelPx).coerceIn(0f, 1f))
                                                change.consume()
                                            } else if (absX > touchSlopPx && absX > absY * 1.15f && s.playerSwipeTrack) {
                                                axis = ArtDragAxis.HORIZONTAL
                                                isArtworkDragging = true
                                                isArtHorizontal = true
                                                change.consume()
                                            } else if (absY > touchSlopPx && absY > absX * 1.15f && s.playerVolumeGesture) {
                                                // Lower 82% (or upward swipe from top strip) adjusts STREAM_MUSIC volume
                                                axis = ArtDragAxis.VERTICAL_VOLUME
                                                isArtworkDragging = true
                                                startVolSnap = volumeController.snapshot()
                                                volumeSnapshot = startVolSnap
                                                volumeHideJob?.cancel()
                                                if (s.showVolumeIndicator) volumeHudVisible = true
                                                change.consume()
                                            }
                                        } else if (axis == ArtDragAxis.VERTICAL_DISMISS) {
                                            change.consume()
                                            expandState.updateDragProgress((1f - totalDy / dismissTravelPx).coerceIn(0f, 1f))
                                        } else if (axis == ArtDragAxis.VERTICAL_VOLUME) {
                                            change.consume()
                                            val fractionDelta = (-totalDy / volumeFullSpanPx).coerceIn(-1f, 1f)
                                            val (updated, stepChanged) = volumeController.applyDragDelta(startVolSnap, fractionDelta)
                                            volumeSnapshot = updated
                                            if (stepChanged && s.gestureHaptics) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            if (s.showVolumeIndicator) volumeHudVisible = true
                                        } else if (axis == ArtDragAxis.HORIZONTAL) {
                                            change.consume()
                                            rawArtDragX = totalDx.coerceIn(-swipeThresholdPx * 1.45f, swipeThresholdPx * 1.45f)
                                        }
                                    }
                                    settled = true
                                } finally {
                                    val vel = velocityTracker.calculateVelocity()
                                    val finalAxis = axis
                                    val releaseArtX = rawArtDragX
                                    rawArtDragX = 0f
                                    isArtHorizontal = false
                                    isArtworkDragging = false
                                    when (finalAxis) {
                                        ArtDragAxis.VERTICAL_DISMISS -> {
                                            finishDismissDrag(totalDy = totalDy, velocityY = vel.y, settled = settled)
                                        }
                                        ArtDragAxis.VERTICAL_VOLUME -> {
                                            showVolumeHudTemporarily()
                                        }
                                        ArtDragAxis.HORIZONTAL -> {
                                            if (settled) {
                                                val nextTrigger = totalDx < -swipeThresholdPx || vel.x < -950f
                                                val prevTrigger = totalDx > swipeThresholdPx || vel.x > 950f
                                                if (nextTrigger) {
                                                    if (s.gestureHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    vm.engine.next()
                                                } else if (prevTrigger) {
                                                    if (s.gestureHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    vm.engine.previous()
                                                }
                                            }
                                            if (releaseArtX != 0f) {
                                                scope.launch {
                                                    artDragX.snapTo(releaseArtX)
                                                    artDragX.animateTo(
                                                        0f,
                                                        spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                                                    )
                                                }
                                            }
                                        }
                                        ArtDragAxis.NONE -> Unit
                                    }
                                }
                            }
                        }
                        .pointerInput(track.id, s.playerDoubleTapPlayPause, s.playerLongPressMenu, s.gestureHaptics) {
                            if (!s.playerDoubleTapPlayPause && !s.playerLongPressMenu) return@pointerInput
                            detectTapGestures(
                                onDoubleTap = if (s.playerDoubleTapPlayPause) {
                                    {
                                        if (s.gestureHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val willPlay = !pb.playing
                                        vm.engine.toggle()
                                        showGestureFeedback(if (willPlay) "Playing" else "Paused", willPlay)
                                    }
                                } else null,
                                onLongPress = if (s.playerLongPressMenu) {
                                    {
                                        if (s.gestureHaptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        vm.setSheet(MusicSheet.TrackMenu(track.id))
                                    }
                                } else null,
                            )
                        }
                        .testTag("player_artwork_gesture_zone"),
                    contentAlignment = Alignment.Center,
                ) {
                    ArtworkMotionStage(
                        track = track,
                        isPlaying = pb.playing,
                        motionEnabled = s.playerMotionEnabled,
                        artworkGlowEnabled = s.artworkGlow,
                        intensity = s.motionIntensity,
                        transitionStyle = s.artworkTransitionStyle,
                        reduceMotion = s.reduceMotion,
                        disableEffects = s.disableEffects,
                        artRevision = state.artRevision,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val dx = if (isArtHorizontal) rawArtDragX else artDragX.value
                                translationX = dx * 0.55f
                                rotationZ = (dx / swipeThresholdPx).coerceIn(-1f, 1f) * 2.4f
                                alpha = 1f - (abs(dx) / (swipeThresholdPx * 3.4f)).coerceIn(0f, 0.25f)
                            },
                    ) { shownTrack ->
                        ArtImage(
                            path = shownTrack.artPath,
                            title = shownTrack.title,
                            revision = state.artRevision,
                            targetSizePx = if (s.playerStyle == PlayerStyle.COMPACT) 384 else 768,
                            shape = shape,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Subtle translucent top pull cue visible ONLY during upper-artwork dismiss drag
                    if (showArtworkPullCue) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.65f)),
                        )
                    }

                    // Transient Double-Tap Play/Pause Pill
                    val fb = gestureFeedback
                    GlassGesturePill(
                        visible = fb != null,
                        label = fb?.first.orEmpty(),
                        icon = {
                            Icon(
                                imageVector = if (fb?.second == true) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                tint = t.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }

            when (s.playerStyle) {
                PlayerStyle.EDGE -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        InteractiveArtwork(
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                .background(t.surface.copy(alpha = 0.90f))
                                .padding(horizontal = 24.dp, vertical = 22.dp),
                        ) {
                            PlayerMeta(track, s.showFavorite, vm)
                            Spacer(Modifier.height(20.dp))
                            PlayerControls(track, state, vm)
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
                        Spacer(Modifier.height(36.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InteractiveArtwork(
                                shape = RoundedCornerShape(t.artRadius),
                                modifier = Modifier.size(116.dp),
                            )
                            Spacer(Modifier.width(16.dp))
                            Box(Modifier.weight(1f)) {
                                PlayerMeta(track, s.showFavorite, vm)
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        PlayerControls(track, state, vm)
                    }
                }

                PlayerStyle.STACKED, PlayerStyle.IMMERSIVE -> {
                    val artFraction = if (s.artworkSize == ArtworkSize.LG) 0.84f else 0.68f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (s.playerStyle == PlayerStyle.IMMERSIVE) {
                            Spacer(Modifier.height(10.dp))
                        }
                        InteractiveArtwork(
                            shape = RoundedCornerShape(t.artRadius),
                            modifier = Modifier
                                .fillMaxWidth(artFraction)
                                .aspectRatio(1f),
                        )
                        Spacer(Modifier.height(24.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            PlayerMeta(track, s.showFavorite, vm)
                        }
                        Spacer(Modifier.height(22.dp))
                        PlayerControls(track, state, vm)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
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

        // Floating Translucent Glass Volume Indicator
        GlassVolumeIndicator(
            visible = volumeHudVisible && s.showVolumeIndicator,
            volume = volumeSnapshot,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 20.dp, bottom = 120.dp)
                .testTag("player_volume_indicator"),
        )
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
                modifier = Modifier.clickable {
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
    vm: VelourViewModel,
) {
    val t = Velour.tokens
    val s = state.settings
    val pb = state.playback
    val progressSec by vm.progressSec.collectAsStateWithLifecycle()
    var dragValue by remember(track.id) { mutableStateOf<Float?>(null) }
    val duration = track.duration.toFloat().coerceAtLeast(0.01f)
    val smoothSec = rememberSmoothProgress(
        trackId = track.id,
        reportedSec = progressSec,
        durationSec = track.duration,
        isPlaying = pb.playing && dragValue == null,
        speed = pb.speed,
        active = !s.reduceMotion,
    )
    val shown = (dragValue ?: smoothSec).coerceIn(0f, duration)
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
            if (pb.preparing) {
                Text("Preparing…", style = MaterialTheme.typography.labelMedium, color = t.accent)
            }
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
                if (pb.preparing) {
                    CircularProgressIndicator(
                        color = if (s.transportStyle == TransportStyle.FILLED) t.accentInk else t.accent,
                        strokeWidth = 2.6.dp,
                        modifier = Modifier.size(26.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (pb.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (pb.playing) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                        tint = if (s.transportStyle == TransportStyle.FILLED) t.accentInk else t.fg,
                        modifier = Modifier.size(34.dp),
                    )
                }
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

        // Utility row: Speed, EQ, Lyrics, Motion ON/OFF, Sleep
        val motionActive = s.playerMotionEnabled && !s.reduceMotion && !s.disableEffects
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { vm.setSheet(MusicSheet.Speed) },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.testTag("player_speed_button"),
            ) {
                Text(speedLabel(pb.speed), fontSize = 12.5.sp, color = t.muted, maxLines = 1)
            }
            TextButton(
                onClick = {
                    vm.setPlayerOpen(false)
                    vm.open(Screen.Equalizer)
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.testTag("player_eq_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (state.eqConfig.enabled) t.accent else t.muted,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text("EQ", fontSize = 12.5.sp, color = if (state.eqConfig.enabled) t.accent else t.muted, maxLines = 1)
            }
            TextButton(
                onClick = {
                    vm.setPlayerOpen(false)
                    vm.open(Screen.Lyrics)
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.testTag("player_lyrics_button"),
            ) {
                val hasLyrics = state.currentLyrics != null && !state.currentLyrics.isEmpty
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = if (hasLyrics) t.accent else t.muted,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text("Lyrics", fontSize = 12.5.sp, color = if (hasLyrics) t.accent else t.muted, maxLines = 1)
            }
            TextButton(
                onClick = {
                    val next = !s.playerMotionEnabled
                    vm.patchSettings { it.copy(playerMotionEnabled = next) }
                    if (next && (s.reduceMotion || s.disableEffects)) {
                        vm.notify("Reduce motion is active in Performance settings.")
                    }
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.testTag("player_motion_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = if (motionActive) "Motion on" else "Motion off",
                    tint = if (motionActive) t.accent else t.muted,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "Motion",
                    fontSize = 12.5.sp,
                    color = if (motionActive) t.accent else t.muted,
                    maxLines = 1,
                )
            }
            TextButton(
                onClick = { vm.setSheet(MusicSheet.Sleep) },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.testTag("player_sleep_button"),
            ) {
                Text(
                    text = if (state.sleepUntilMs != null) "Sleep on" else "Sleep",
                    fontSize = 12.5.sp,
                    color = if (state.sleepUntilMs != null) t.accent else t.muted,
                    maxLines = 1,
                )
            }
        }
        if (pb.error != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = pb.error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = t.danger,
                )
                TextButton(onClick = { vm.engine.retryCurrent() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = t.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Retry", color = t.accent)
                }
            }
        }
    }
}
