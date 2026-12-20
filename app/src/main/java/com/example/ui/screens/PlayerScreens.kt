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
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import com.example.ui.components.ArtworkMotionStage
import com.example.ui.components.FavIcon
import com.example.ui.components.GlassGesturePill
import com.example.ui.components.GlassVolumeIndicator
import com.example.ui.components.MusicVolumeController
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MiniDragAxis { NONE, HORIZONTAL, VERTICAL }
private enum class ArtDragAxis { NONE, HORIZONTAL, VERTICAL }

@Composable
fun MiniPlayer(
    state: VelourUiState,
    progressSec: Double,
    vm: VelourViewModel,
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
    val pct = if (track.duration > 0.0) (progressSec / track.duration).toFloat().coerceIn(0f, 1f) else 0f
    val corner = if (s.miniCompact || s.miniStyle == MiniStyle.MINIMAL) 16.dp else 24.dp
    val shape = RoundedCornerShape(corner)

    val bgColor = when {
        s.miniStyle == MiniStyle.AMBIENT -> lerp(t.surface, t.ambient1, 0.24f)
        s.surfaceStyle == SurfaceStyle.SOLID -> t.surface
        else -> t.surface.copy(alpha = s.miniOpacity.coerceIn(0.45f, 0.96f))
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
    val touchSlopPx = with(density) { (10.dp * s.gestureSensitivity.thresholdFactor).toPx() }
    val horizontalThresholdPx = with(density) { (64.dp * s.gestureSensitivity.thresholdFactor).toPx() }
    val verticalThresholdPx = with(density) { (44.dp * s.gestureSensitivity.thresholdFactor).toPx() }

    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    var miniAxis by remember { mutableStateOf(MiniDragAxis.NONE) }
    val currentPlayback by rememberUpdatedState(pb)

    val shownDragX = if (miniAxis == MiniDragAxis.HORIZONTAL) rawDragX else dragX.value
    val shownDragY = if (miniAxis == MiniDragAxis.VERTICAL) rawDragY else dragY.value
    val horizontalProgress = (abs(shownDragX) / horizontalThresholdPx).coerceIn(0f, 1f)
    val upwardProgress = ((-shownDragY) / verticalThresholdPx).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX)
            .padding(bottom = 6.dp),
    ) {
        // Subtle background swipe affordance cues visible only while dragging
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
        } else if (miniAxis == MiniDragAxis.VERTICAL && upwardProgress > 0.12f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(t.accent.copy(alpha = 0.10f * upwardProgress)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = t.accent.copy(alpha = upwardProgress * 0.85f),
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = shownDragX * 0.58f
                    translationY = shownDragY * 0.36f
                    val lift = 1f + upwardProgress * 0.018f
                    scaleX = lift
                    scaleY = lift
                }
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
                .pointerInput(swipeTrackEnabled, swipeUpEnabled, hapticsEnabled, touchSlopPx, horizontalThresholdPx, verticalThresholdPx) {
                    if (!swipeTrackEnabled && !swipeUpEnabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var totalDx = 0f
                        var totalDy = 0f
                        var axis = MiniDragAxis.NONE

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
                                        axis = MiniDragAxis.VERTICAL
                                        miniAxis = axis
                                        change.consume()
                                    }
                                } else if (axis == MiniDragAxis.HORIZONTAL) {
                                    change.consume()
                                    rawDragX = totalDx.coerceIn(-horizontalThresholdPx * 1.6f, horizontalThresholdPx * 1.6f)
                                } else if (axis == MiniDragAxis.VERTICAL) {
                                    change.consume()
                                    rawDragY = totalDy.coerceIn(-verticalThresholdPx * 1.7f, 0f)
                                }
                            }
                        } finally {
                            val vel = velocityTracker.calculateVelocity()
                            val completedAxis = axis
                            val releaseX = rawDragX
                            val releaseY = rawDragY
                            rawDragX = 0f
                            rawDragY = 0f
                            if (completedAxis == MiniDragAxis.HORIZONTAL) {
                                val triggerNext = totalDx < -horizontalThresholdPx || vel.x < -900f
                                val triggerPrev = totalDx > horizontalThresholdPx || vel.x > 900f
                                if (triggerNext) {
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.engine.next()
                                } else if (triggerPrev) {
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.engine.previous()
                                }
                            } else if (completedAxis == MiniDragAxis.VERTICAL) {
                                if (totalDy < -verticalThresholdPx || vel.y < -850f) {
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.setPlayerOpen(true)
                                }
                            }
                            miniAxis = MiniDragAxis.NONE
                            if (releaseX != 0f) {
                                scope.launch {
                                    dragX.snapTo(releaseX)
                                    dragX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                            if (releaseY != 0f) {
                                scope.launch {
                                    dragY.snapTo(releaseY)
                                    dragY.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
                                }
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
                    modifier = Modifier.size(if (s.miniCompact) 38.dp else 44.dp),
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
}

@Composable
fun PlayerOverlay(
    state: VelourUiState,
    progressSec: Double,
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

    var gestureFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // label to isPlayIcon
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

    // Cancel transient HUD timers cleanly when player leaves composition
    LaunchedEffect(Unit) {
        // Keep volume snapshot fresh when player opens
        volumeSnapshot = volumeController.snapshot()
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            volumeHideJob?.cancel()
            feedbackJob?.cancel()
        }
    }

    val effects = s.ambient && !s.disableEffects
    val liveAmbient = effects && s.gradientAnim && s.playerMotionEnabled && !s.reduceMotion && s.playerBg == PlayerBg.AMBIENT && pb.playing

    val drift by if (liveAmbient) {
        rememberInfiniteTransition(label = "ambientWash").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(20000, easing = LinearEasing), AnimRepeatMode.Reverse),
            label = "washDrift",
        )
    } else {
        remember { mutableFloatStateOf(0.25f) }
    }

    val dismissOffsetY = remember { Animatable(0f) }
    var rawDismissY by remember { mutableFloatStateOf(0f) }
    var isDismissDragging by remember { mutableStateOf(false) }
    var isArtworkDragging by remember { mutableStateOf(false) }

    val dismissThresholdPx = with(density) { (110.dp * s.gestureSensitivity.thresholdFactor).toPx() }
    val touchSlopPx = with(density) { (8.dp * s.gestureSensitivity.thresholdFactor).toPx() }

    val shownDismissY = if (isDismissDragging) rawDismissY else dismissOffsetY.value
    val dismissFraction = (shownDismissY / (dismissThresholdPx * 2.2f)).coerceIn(0f, 1f)
    val baseBg = if (s.playerBg == PlayerBg.SOLID) t.bg else t.bg.copy(alpha = 0.96f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = shownDismissY.coerceAtLeast(0f)
                alpha = 1f - dismissFraction * 0.28f
            }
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
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(scrollState, enabled = !isArtworkDragging && !isDismissDragging)
                .padding(bottom = 24.dp),
        ) {
            // ZONE 1: Upper Drag Handle & Header Zone (Downward swipe minimizes player)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(s.playerSwipeDownDismiss, s.gestureHaptics, dismissThresholdPx, touchSlopPx) {
                        if (!s.playerSwipeDownDismiss) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)
                            var totalDx = 0f
                            var totalDy = 0f
                            var dismissing = false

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
                                            change.consume()
                                        } else if (abs(totalDx) > touchSlopPx && abs(totalDx) > abs(totalDy)) {
                                            break
                                        }
                                    } else {
                                        change.consume()
                                        rawDismissY = totalDy.coerceAtLeast(0f)
                                    }
                                }
                            } finally {
                                val vy = velocityTracker.calculateVelocity().y
                                val shouldClose = dismissing && (totalDy > dismissThresholdPx || vy > 1050f)
                                val releaseY = rawDismissY
                                rawDismissY = 0f
                                isDismissDragging = false
                                if (shouldClose) {
                                    if (s.gestureHaptics) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    scope.launch {
                                        dismissOffsetY.snapTo(releaseY)
                                        dismissOffsetY.animateTo(
                                            targetValue = dismissThresholdPx * 2.8f,
                                            animationSpec = tween(160),
                                        )
                                        vm.setPlayerOpen(false)
                                    }
                                } else if (releaseY != 0f) {
                                    scope.launch {
                                        dismissOffsetY.snapTo(releaseY)
                                        dismissOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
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
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(t.fg.copy(alpha = if (isDismissDragging) 0.45f else 0.22f)),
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
            }

            // ZONE 2: Artwork Gesture Zone (Vertical = STREAM_MUSIC volume, Horizontal = Skip Track, Double-tap = Play/Pause, Long-press = Menu)
            val artworkGestureModifier: (Modifier, Shape) -> Modifier = { baseModifier, artShape ->
                baseModifier
                    .semantics {
                        contentDescription = "${track.title} album artwork. Swipe vertically for volume, horizontally to skip tracks."
                    }
                    .testTag("player_artwork_gesture_zone")
            }

            @Composable
            fun InteractiveArtwork(
                shape: Shape,
                modifier: Modifier,
            ) {
                val artDragX = remember { Animatable(0f) }
                var rawArtDragX by remember { mutableFloatStateOf(0f) }
                var isArtHorizontal by remember { mutableStateOf(false) }
                val swipeThresholdPx = with(density) { (78.dp * s.gestureSensitivity.thresholdFactor).toPx() }
                val volumeFullSpanPx = with(density) { (230.dp * s.gestureSensitivity.thresholdFactor).toPx() }

                Box(
                    modifier = artworkGestureModifier(modifier, shape)
                        .pointerInput(
                            track.id,
                            s.playerVolumeGesture,
                            s.playerSwipeTrack,
                            s.gestureHaptics,
                            s.showVolumeIndicator,
                            touchSlopPx,
                            swipeThresholdPx,
                            volumeFullSpanPx,
                        ) {
                            if (!s.playerVolumeGesture && !s.playerSwipeTrack) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPosition(down.uptimeMillis, down.position)
                                var totalDx = 0f
                                var totalDy = 0f
                                var axis = ArtDragAxis.NONE
                                var startVolSnap = volumeController.snapshot()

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
                                            if (absY > touchSlopPx && absY > absX * 1.15f && s.playerVolumeGesture) {
                                                axis = ArtDragAxis.VERTICAL
                                                isArtworkDragging = true
                                                startVolSnap = volumeController.snapshot()
                                                volumeSnapshot = startVolSnap
                                                volumeHideJob?.cancel()
                                                if (s.showVolumeIndicator) volumeHudVisible = true
                                                change.consume()
                                            } else if (absX > touchSlopPx && absX > absY * 1.15f && s.playerSwipeTrack) {
                                                axis = ArtDragAxis.HORIZONTAL
                                                isArtworkDragging = true
                                                isArtHorizontal = true
                                                change.consume()
                                            }
                                        } else if (axis == ArtDragAxis.VERTICAL) {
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
                                } finally {
                                    val vx = velocityTracker.calculateVelocity().x
                                    val finalAxis = axis
                                    val releaseArtX = rawArtDragX
                                    rawArtDragX = 0f
                                    isArtHorizontal = false
                                    isArtworkDragging = false
                                    if (finalAxis == ArtDragAxis.VERTICAL) {
                                        showVolumeHudTemporarily()
                                    } else if (finalAxis == ArtDragAxis.HORIZONTAL) {
                                        val nextTrigger = totalDx < -swipeThresholdPx || vx < -950f
                                        val prevTrigger = totalDx > swipeThresholdPx || vx > 950f
                                        if (nextTrigger) {
                                            if (s.gestureHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            vm.engine.next()
                                        } else if (prevTrigger) {
                                            if (s.gestureHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            vm.engine.previous()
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
                        },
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
                            shape = shape,
                            modifier = Modifier.fillMaxSize(),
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
                        PlayerControls(track, state, progressSec, vm)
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
                        PlayerControls(track, state, progressSec, vm)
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

        // Floating Translucent Glass Volume Indicator (never obstructs transport controls)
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
