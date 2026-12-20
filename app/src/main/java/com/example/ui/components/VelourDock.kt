package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NavId
import com.example.data.NavIndicator
import com.example.data.NavSpringStyle
import com.example.data.NavStyle
import com.example.data.Screen
import com.example.data.Settings
import com.example.data.matchesTab
import com.example.data.shouldExpandPlayer
import com.example.data.toScreen
import com.example.ui.theme.Velour
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

fun navIcon(id: NavId): ImageVector = when (id) {
    NavId.HOME -> Icons.Rounded.Home
    NavId.SONGS -> Icons.Rounded.MusicNote
    NavId.ALBUMS -> Icons.Rounded.Album
    NavId.ARTISTS -> Icons.Rounded.People
    NavId.FOLDERS -> Icons.Rounded.Folder
    NavId.FILES -> Icons.Rounded.FolderOpen
    NavId.PLAYLISTS -> Icons.AutoMirrored.Rounded.QueueMusic
    NavId.FAVORITES -> Icons.Rounded.Favorite
    NavId.SEARCH -> Icons.Rounded.Search
}

private enum class DockDragMode { NONE, HORIZONTAL, UPWARD_EXPAND }

/**
 * Independent transparent-glass bottom navigation dock:
 * - Own surface style, opacity, border alpha, corner radius, and glow depth (decoupled from MiniPlayer)
 * - Horizontal finger-following drag with VelocityTracker, spring snapping, haptics, and glow
 * - Upward finger-following player expansion gesture directly connected to [PlayerExpansionState]
 * - Zero coroutine allocations during pointer movement
 * - Preserves instantaneous tab taps and gesture cancellation safety
 */
@Composable
fun VelourDock(
    screen: Screen,
    settings: Settings,
    hasActiveTrack: Boolean,
    expandState: PlayerExpansionState,
    expandTravelPx: Float,
    onExpandCommitted: () -> Unit,
    onSelectTab: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Velour.tokens
    val items = settings.navItems
    if (items.isEmpty()) return

    val activeIndex = remember(screen, items) {
        items.indexOfFirst { screen.matchesTab(it) }.takeIf { it >= 0 } ?: 0
    }
    val hasActiveMatch = remember(screen, items) {
        items.any { screen.matchesTab(it) }
    }

    val animateEnabled = settings.navAnimations && !settings.reduceMotion
    val dragEnabled = settings.navDragEnabled && items.size > 1
    val hapticsEnabled = settings.navHaptics
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val indicatorPos = remember { Animatable(activeIndex.toFloat()) }
    var dragSlot by remember { mutableFloatStateOf(activeIndex.toFloat()) }
    var dragVelocityNorm by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastHapticIndex by remember { mutableIntStateOf(activeIndex) }
    var rowWidthPx by remember { mutableFloatStateOf(0f) }

    val corner = settings.navCornerRadius.coerceIn(14, 32).dp
    val dockShape = RoundedCornerShape(corner)
    val navAlpha = settings.navOpacity.coerceIn(0.18f, 0.98f)
    val borderAlpha = settings.navBorderAlpha.coerceIn(0f, 0.5f)
    val glowStrength = settings.navGlowIntensity.coerceIn(0.2f, 1f)

    val dockBg = when (settings.navStyle) {
        NavStyle.SOLID -> t.surface
        NavStyle.TRANSLUCENT -> t.surface.copy(alpha = (navAlpha * 0.82f).coerceIn(0.18f, 0.88f))
        NavStyle.GLASS -> lerp(Color(0xFF0A0C12), t.surface, 0.58f).copy(alpha = (navAlpha * 0.78f).coerceIn(0.16f, 0.86f))
    }

    val dockBorderBrush = remember(settings.navStyle, borderAlpha, t.fg, t.line) {
        when (settings.navStyle) {
            NavStyle.SOLID -> Brush.verticalGradient(listOf(t.line, t.line))
            NavStyle.TRANSLUCENT, NavStyle.GLASS -> Brush.verticalGradient(
                listOf(
                    t.fg.copy(alpha = borderAlpha.coerceAtLeast(0.02f)),
                    t.fg.copy(alpha = borderAlpha * 0.28f),
                )
            )
        }
    }

    val snapSpec = remember(settings.navSpringStyle) {
        when (settings.navSpringStyle) {
            NavSpringStyle.SNAPPY -> spring<Float>(dampingRatio = 0.80f, stiffness = 680f)
            NavSpringStyle.SMOOTH -> spring<Float>(dampingRatio = 0.88f, stiffness = 420f)
            NavSpringStyle.SOFT -> spring<Float>(dampingRatio = 0.72f, stiffness = 290f)
        }
    }

    LaunchedEffect(activeIndex, items.size, animateEnabled, snapSpec) {
        if (!isDragging) {
            val target = activeIndex.toFloat().coerceIn(0f, (items.size - 1).coerceAtLeast(0).toFloat())
            dragSlot = target
            if (animateEnabled) {
                indicatorPos.animateTo(target, snapSpec)
            } else {
                indicatorPos.snapTo(target)
            }
            lastHapticIndex = activeIndex
        }
    }

    val slotWidthPx = if (items.isNotEmpty() && rowWidthPx > 0f) rowWidthPx / items.size.toFloat() else 0f
    val slotWidthDp = with(density) { slotWidthPx.toDp() }
    val renderedSlot = if (isDragging) dragSlot else indicatorPos.value
    val visualNearestIndex = renderedSlot.roundToInt().coerceIn(0, items.lastIndex)
    val touchSlopPx = with(density) { 8.dp.toPx() }
    val minFlingDispPx = with(density) { 42.dp.toPx() }
    val expandTravel = expandTravelPx.coerceAtLeast(with(density) { 420.dp.toPx() })

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX)
            .padding(bottom = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dockShape)
                .background(dockBg)
                .then(
                    if (settings.navStyle == NavStyle.GLASS && !settings.disableEffects) {
                        Modifier.drawBehind {
                            // Subtle top inner glass specular highlight
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.08f * glowStrength),
                                        Color.Transparent,
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.55f,
                                )
                            )
                            if (settings.navGlowEnabled) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            t.accent.copy(alpha = 0.12f * glowStrength),
                                            Color.Transparent,
                                        ),
                                        center = Offset(
                                            x = (renderedSlot + 0.5f) * slotWidthPx,
                                            y = size.height * 0.5f,
                                        ),
                                        radius = (slotWidthPx * 1.15f).coerceAtLeast(80f),
                                    )
                                )
                            }
                        }
                    } else Modifier
                )
                .border(1.dp, dockBorderBrush, dockShape)
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .onSizeChanged { rowWidthPx = it.width.toFloat() }
                .pointerInput(
                    items,
                    dragEnabled,
                    hasActiveTrack,
                    hapticsEnabled,
                    animateEnabled,
                    slotWidthPx,
                    expandTravel,
                    settings.reduceMotion,
                    snapSpec,
                ) {
                    if (!dragEnabled && !hasActiveTrack) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        var totalDx = 0f
                        var totalDy = 0f
                        var mode = DockDragMode.NONE
                        var currentSlot = activeIndex.toFloat()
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

                                if (mode == DockDragMode.NONE) {
                                    val absX = abs(totalDx)
                                    val absY = abs(totalDy)
                                    if (hasActiveTrack && totalDy < -touchSlopPx && absY > absX * 1.2f) {
                                        mode = DockDragMode.UPWARD_EXPAND
                                        expandState.beginDrag(0f)
                                        expandState.updateDragProgress((-totalDy / expandTravel).coerceIn(0f, 1f))
                                        change.consume()
                                    } else if (dragEnabled && slotWidthPx > 0f && absX > touchSlopPx && absX > absY) {
                                        mode = DockDragMode.HORIZONTAL
                                        currentSlot = ((change.position.x / slotWidthPx) - 0.5f)
                                            .coerceIn(0f, items.lastIndex.toFloat())
                                        dragSlot = currentSlot
                                        isDragging = true
                                        lastHapticIndex = currentSlot.roundToInt().coerceIn(0, items.lastIndex)
                                        change.consume()
                                    } else if (absY > touchSlopPx && totalDy > 0f && absY > absX) {
                                        // Downward movement yields
                                        break
                                    }
                                } else if (mode == DockDragMode.UPWARD_EXPAND) {
                                    change.consume()
                                    // Direct 1:1 finger-following expansion progress
                                    expandState.updateDragProgress((-totalDy / expandTravel).coerceIn(0f, 1f))
                                } else if (mode == DockDragMode.HORIZONTAL) {
                                    change.consume()
                                    currentSlot = ((change.position.x / slotWidthPx) - 0.5f)
                                        .coerceIn(0f, items.lastIndex.toFloat())
                                    dragSlot = currentSlot
                                    dragVelocityNorm = (delta.x / slotWidthPx).coerceIn(-0.45f, 0.45f)
                                    val nearest = currentSlot.roundToInt().coerceIn(0, items.lastIndex)
                                    if (nearest != lastHapticIndex) {
                                        lastHapticIndex = nearest
                                        if (hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            }
                            settled = true
                        } finally {
                            val vel = velocityTracker.calculateVelocity()
                            when (mode) {
                                DockDragMode.UPWARD_EXPAND -> {
                                    val upwardDist = -totalDy
                                    val upwardVel = -vel.y
                                    val open = settled && shouldExpandPlayer(
                                        upwardDistancePx = upwardDist,
                                        expandTravelPx = expandTravel,
                                        upwardVelocityPxPerSec = upwardVel,
                                        minFlingDisplacementPx = minFlingDispPx,
                                    )
                                    if (open && hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    expandState.settleTo(
                                        open = open,
                                        initialVelocityPerSec = upwardVel / expandTravel,
                                        reduceMotion = settings.reduceMotion,
                                        onSettled = { if (open) onExpandCommitted() },
                                    )
                                }

                                DockDragMode.HORIZONTAL -> {
                                    if (settled && slotWidthPx > 0f) {
                                        val vxSlotsPerSec = vel.x / slotWidthPx
                                        val projected = (currentSlot + vxSlotsPerSec * 0.08f)
                                            .roundToInt()
                                            .coerceIn(0, items.lastIndex)
                                        val releasePos = currentSlot
                                        isDragging = false
                                        dragVelocityNorm = 0f
                                        scope.launch {
                                            indicatorPos.snapTo(releasePos)
                                            if (animateEnabled) {
                                                indicatorPos.animateTo(
                                                    targetValue = projected.toFloat(),
                                                    animationSpec = snapSpec,
                                                    initialVelocity = vxSlotsPerSec.coerceIn(-12f, 12f),
                                                )
                                            } else {
                                                indicatorPos.snapTo(projected.toFloat())
                                            }
                                        }
                                        onSelectTab(items[projected].toScreen())
                                    } else {
                                        val releasePos = currentSlot
                                        isDragging = false
                                        dragVelocityNorm = 0f
                                        scope.launch {
                                            indicatorPos.snapTo(releasePos)
                                            if (animateEnabled) {
                                                indicatorPos.animateTo(activeIndex.toFloat(), snapSpec)
                                            } else {
                                                indicatorPos.snapTo(activeIndex.toFloat())
                                            }
                                        }
                                    }
                                }

                                DockDragMode.NONE -> Unit
                            }
                        }
                    }
                },
        ) {
            // Sliding GPU-only active indicator layer
            val indicatorRadius = (corner - 6.dp).coerceAtLeast(10.dp)
            if (slotWidthPx > 0f && (hasActiveMatch || isDragging)) {
                val stretch = if (isDragging && animateEnabled) {
                    1f + abs(dragVelocityNorm).coerceAtMost(0.18f) * 0.65f
                } else 1f
                when (settings.navIndicator) {
                    NavIndicator.PILL -> {
                        Box(
                            modifier = Modifier
                                .width(slotWidthDp)
                                .height(50.dp)
                                .graphicsLayer {
                                    translationX = renderedSlot * slotWidthPx
                                    scaleX = stretch
                                }
                                .clip(RoundedCornerShape(indicatorRadius))
                                .background(
                                    if (settings.navGlowEnabled && isDragging) {
                                        t.accent.copy(alpha = 0.24f * glowStrength)
                                    } else {
                                        t.surface2.copy(alpha = if (settings.navStyle == NavStyle.SOLID) 1f else 0.58f)
                                    }
                                )
                                .then(
                                    if (settings.navGlowEnabled && isDragging) {
                                        Modifier.border(
                                            1.dp,
                                            t.accent.copy(alpha = 0.50f * glowStrength),
                                            RoundedCornerShape(indicatorRadius),
                                        )
                                    } else Modifier
                                ),
                        )
                    }
                    NavIndicator.LINE -> {
                        Box(
                            modifier = Modifier
                                .width(slotWidthDp)
                                .height(50.dp)
                                .graphicsLayer {
                                    translationX = renderedSlot * slotWidthPx
                                },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .width(if (isDragging) 28.dp else 18.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(t.accent),
                            )
                        }
                    }
                    NavIndicator.TINT -> {
                        Box(
                            modifier = Modifier
                                .width(slotWidthDp)
                                .height(50.dp)
                                .graphicsLayer {
                                    translationX = renderedSlot * slotWidthPx
                                    scaleX = stretch
                                    alpha = if (isDragging) 0.44f * glowStrength else if (settings.navGlowEnabled) 0.22f * glowStrength else 0.14f
                                }
                                .clip(RoundedCornerShape(indicatorRadius))
                                .background(t.accent),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, id ->
                    val highlighted = if (isDragging) index == visualNearestIndex else (hasActiveMatch && index == activeIndex)
                    val tint by animateColorAsState(
                        targetValue = if (highlighted) t.accent else t.muted,
                        animationSpec = tween(if (animateEnabled) 140 else 0),
                        label = "navTint",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(indicatorRadius))
                            .clickable {
                                if (index != activeIndex && hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectTab(id.toScreen())
                            }
                            .testTag("nav_tab_${id.key}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.graphicsLayer {
                                val s = if (highlighted && animateEnabled && isDragging) 1.10f else 1f
                                scaleX = s
                                scaleY = s
                            },
                        ) {
                            Icon(
                                imageVector = navIcon(id),
                                contentDescription = id.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp),
                            )
                            if (settings.navLabels) {
                                Text(
                                    text = id.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VelourNavRail(
    screen: Screen,
    settings: Settings,
    onSelectTab: (Screen) -> Unit,
) {
    val t = Velour.tokens
    val navAlpha = settings.navOpacity.coerceIn(0.18f, 0.98f)
    val railBorderAlpha = settings.navBorderAlpha.coerceIn(0f, 0.5f)
    val railBg = when (settings.navStyle) {
        NavStyle.SOLID -> t.surface
        NavStyle.TRANSLUCENT -> t.surface.copy(alpha = (navAlpha * 0.82f).coerceIn(0.18f, 0.88f))
        NavStyle.GLASS -> lerp(Color(0xFF0A0C12), t.surface, 0.58f).copy(alpha = (navAlpha * 0.78f).coerceIn(0.16f, 0.86f))
    }
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(88.dp)
            .background(railBg)
            .drawBehind {
                if (railBorderAlpha > 0f) {
                    drawLine(
                        color = t.fg.copy(alpha = railBorderAlpha * 0.75f),
                        start = Offset(size.width, 0f),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
            .navigationBarsPadding()
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        settings.navItems.forEach { id ->
            val active = screen.matchesTab(id)
            val tint = if (active) t.accent else t.muted
            val pillAlpha = if (settings.navStyle == NavStyle.SOLID) 1f else 0.58f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (active && settings.navIndicator == NavIndicator.PILL) t.surface2.copy(alpha = pillAlpha) else Color.Transparent)
                    .clickable { onSelectTab(id.toScreen()) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(navIcon(id), contentDescription = id.label, tint = tint, modifier = Modifier.size(22.dp))
                if (settings.navLabels) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        id.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
