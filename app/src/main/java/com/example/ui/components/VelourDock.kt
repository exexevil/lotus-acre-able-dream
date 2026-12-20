package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NavId
import com.example.data.NavIndicator
import com.example.data.NavStyle
import com.example.data.Screen
import com.example.data.Settings
import com.example.data.matchesTab
import com.example.data.toScreen
import com.example.ui.theme.Velour
import kotlinx.coroutines.launch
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

/**
 * GPU-accelerated bottom dock with continuous finger-following drag tracking,
 * spring snapping on release, optional haptic feedback on slot crossing, and
 * full support for all NavStyles, NavIndicators, labels, and reduced motion.
 */
@Composable
fun VelourDock(
    screen: Screen,
    settings: Settings,
    onSelectTab: (Screen) -> Unit,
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
    var isDragging by remember { mutableStateOf(false) }
    var lastHapticIndex by remember { mutableIntStateOf(activeIndex) }
    var rowWidthPx by remember { mutableFloatStateOf(0f) }

    val dockBg = when (settings.navStyle) {
        NavStyle.SOLID -> t.surface
        NavStyle.TRANSLUCENT -> t.surface.copy(alpha = 0.88f)
        NavStyle.GLASS -> t.surface.copy(alpha = 0.78f)
    }

    val snapSpec = remember {
        spring<Float>(
            dampingRatio = 0.78f,
            stiffness = 520f,
        )
    }

    LaunchedEffect(activeIndex, items.size, animateEnabled) {
        if (!isDragging) {
            val target = activeIndex.toFloat().coerceIn(0f, (items.size - 1).coerceAtLeast(0).toFloat())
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
    val activeSlotFloat = indicatorPos.value
    val visualNearestIndex = activeSlotFloat.roundToInt().coerceIn(0, items.lastIndex)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX)
            .padding(top = 2.dp, bottom = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(dockBg)
                .border(1.dp, t.line, RoundedCornerShape(26.dp))
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .onSizeChanged { rowWidthPx = it.width.toFloat() }
                .pointerInput(items, dragEnabled, hapticsEnabled, animateEnabled, slotWidthPx) {
                    if (!dragEnabled || slotWidthPx <= 0f) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val startSlot = (offset.x / slotWidthPx)
                                .coerceIn(0f, items.lastIndex.toFloat())
                            lastHapticIndex = startSlot.roundToInt().coerceIn(0, items.lastIndex)
                            scope.launch {
                                indicatorPos.snapTo(startSlot)
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val deltaSlots = dragAmount / slotWidthPx
                            val next = (indicatorPos.value + deltaSlots)
                                .coerceIn(0f, items.lastIndex.toFloat())
                            scope.launch { indicatorPos.snapTo(next) }
                            val nearest = next.roundToInt().coerceIn(0, items.lastIndex)
                            if (nearest != lastHapticIndex) {
                                lastHapticIndex = nearest
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            val target = indicatorPos.value.roundToInt().coerceIn(0, items.lastIndex)
                            isDragging = false
                            scope.launch {
                                if (animateEnabled) {
                                    indicatorPos.animateTo(target.toFloat(), snapSpec)
                                } else {
                                    indicatorPos.snapTo(target.toFloat())
                                }
                            }
                            onSelectTab(items[target].toScreen())
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                if (animateEnabled) {
                                    indicatorPos.animateTo(activeIndex.toFloat(), snapSpec)
                                } else {
                                    indicatorPos.snapTo(activeIndex.toFloat())
                                }
                            }
                        },
                    )
                },
        ) {
            // Sliding GPU-only active indicator layer
            if (slotWidthPx > 0f && (hasActiveMatch || isDragging)) {
                when (settings.navIndicator) {
                    NavIndicator.PILL -> {
                        Box(
                            modifier = Modifier
                                .width(slotWidthDp)
                                .height(50.dp)
                                .graphicsLayer {
                                    translationX = indicatorPos.value * slotWidthPx
                                    val stretch = if (isDragging) 1.04f else 1f
                                    scaleX = stretch
                                }
                                .clip(RoundedCornerShape(18.dp))
                                .background(t.surface2),
                        )
                    }
                    NavIndicator.LINE -> {
                        Box(
                            modifier = Modifier
                                .width(slotWidthDp)
                                .height(50.dp)
                                .graphicsLayer {
                                    translationX = indicatorPos.value * slotWidthPx
                                },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .width(if (isDragging) 26.dp else 18.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(t.accent),
                            )
                        }
                    }
                    NavIndicator.TINT -> {
                        // Subtle glow behind active icon during drag or resting
                        Box(
                            modifier = Modifier
                                .width(slotWidthDp)
                                .height(50.dp)
                                .graphicsLayer {
                                    translationX = indicatorPos.value * slotWidthPx
                                    alpha = if (isDragging) 0.45f else 0.16f
                                }
                                .clip(RoundedCornerShape(18.dp))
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
                    val tint = if (highlighted) t.accent else t.muted
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(18.dp))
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
                                val s = if (highlighted && animateEnabled && isDragging) 1.08f else 1f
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
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(88.dp)
            .background(t.surface)
            .border(width = 1.dp, color = t.line)
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        settings.navItems.forEach { id ->
            val active = screen.matchesTab(id)
            val tint = if (active) t.accent else t.muted
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (active && settings.navIndicator == NavIndicator.PILL) t.surface2 else Color.Transparent)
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
