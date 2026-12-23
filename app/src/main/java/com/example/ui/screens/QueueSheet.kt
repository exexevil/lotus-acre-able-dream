package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.MusicSheet
import com.example.data.Track
import com.example.data.formatClock
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.components.ArtImage
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour
import kotlinx.coroutines.launch

@Immutable
private data class QueueEntry(
    val queueIndex: Int,
    val trackId: String,
    val stableKey: String,
    val track: Track?,
)

/**
 * Optimized LazyColumn playback queue sheet:
 * - O(1) track lookups via state.trackById (no per-row library scans)
 * - Unique occurrence-aware stable keys so duplicate track IDs never collide
 * - Distinct Currently Playing, Up Next, and Played Earlier sections
 * - Real preparing/error/missing/skeleton/empty states (no fake loading delays)
 * - Smooth drag-to-reorder handle + reliable accessible Move Up / Move Down buttons
 * - Pinned bottom actions bar (Save as playlist / Clear queue)
 */
@Composable
fun QueueSheetContent(
    state: VelourUiState,
    vm: VelourViewModel,
    onClose: () -> Unit,
) {
    val t = Velour.tokens
    val pb = state.playback
    val queueIds = pb.queueIds
    val trackById = state.trackById
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 64.dp.toPx() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Build occurrence-keyed queue entries once whenever queue or library map changes
    val entries = remember(queueIds, trackById) {
        val seenCounts = HashMap<String, Int>(queueIds.size)
        queueIds.mapIndexed { idx, id ->
            val occ = (seenCounts[id] ?: 0) + 1
            seenCounts[id] = occ
            QueueEntry(
                queueIndex = idx,
                trackId = id,
                stableKey = "$id#$occ",
                track = trackById[id],
            )
        }
    }

    val currentIdx = pb.index.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    val currentEntry = entries.getOrNull(currentIdx)
    val upNextEntries = remember(entries, currentIdx) {
        if (currentIdx + 1 < entries.size) entries.subList(currentIdx + 1, entries.size) else emptyList()
    }
    val earlierEntries = remember(entries, currentIdx) {
        if (currentIdx > 0) entries.subList(0, currentIdx) else emptyList()
    }

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .padding(bottom = 24.dp),
    ) {
        // Fixed Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Queue", style = MaterialTheme.typography.titleLarge, color = t.fg)
                val statusLabel = when {
                    queueIds.isEmpty() -> "Nothing lined up"
                    pb.preparing -> "Preparing track · ${queueIds.size} in queue"
                    pb.error != null -> "Playback issue · ${queueIds.size} in queue"
                    else -> "${currentIdx + 1} of ${queueIds.size} · ${upNextEntries.size} up next"
                }
                Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = if (pb.error != null) t.danger else t.muted)
            }
            if (queueIds.isNotEmpty()) {
                TextButton(
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier.testTag("queue_scroll_to_current"),
                ) {
                    Text("Current", color = t.accent)
                }
            }
            TextButton(onClick = onClose, modifier = Modifier.testTag("queue_close_button")) {
                Text("Close", color = t.muted)
            }
        }

        // Empty State
        if (queueIds.isEmpty()) {
            QueueEmptyState()
            return
        }

        // Genuine Loading Skeleton only when queue IDs exist before library finishes loading
        if (!state.ready && trackById.isEmpty()) {
            QueueLoadingSkeleton()
            return
        }

        // Scrollable LazyColumn queue body (capped height to coexist cleanly with ModalBottomSheet)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(max = 430.dp)
                .testTag("queue_lazy_list"),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Currently Playing Section
            if (currentEntry != null) {
                item(key = "header_now") {
                    QueueSectionLabel("NOW PLAYING")
                }
                item(key = "current_${currentEntry.stableKey}") {
                    NowPlayingQueueCard(
                        entry = currentEntry,
                        isPlaying = pb.playing,
                        isPreparing = pb.preparing,
                        errorMessage = pb.error,
                        artRevision = state.artRevision,
                        onToggle = { vm.engine.toggle() },
                        onRetry = { vm.engine.retryCurrent() },
                        onRemove = { vm.engine.removeAt(currentEntry.queueIndex) },
                    )
                }
            }

            // Up Next Section
            if (upNextEntries.isNotEmpty()) {
                item(key = "header_next") {
                    Spacer(Modifier.height(10.dp))
                    QueueSectionLabel("UP NEXT · ${upNextEntries.size}")
                }
                items(
                    items = upNextEntries,
                    key = { it.stableKey },
                    contentType = { "queue_row" },
                ) { entry ->
                    val isDragging = draggingKey == entry.stableKey
                    QueueItemRow(
                        entry = entry,
                        positionLabel = "${entry.queueIndex + 1}",
                        artRevision = state.artRevision,
                        isDragging = isDragging,
                        dragTranslationY = if (isDragging) dragOffsetPx else 0f,
                        canMoveUp = entry.queueIndex > 0,
                        canMoveDown = entry.queueIndex < queueIds.lastIndex,
                        onPlay = { vm.engine.playQueue(queueIds, entry.queueIndex, pb.shuffle) },
                        onMoveUp = { vm.engine.move(entry.queueIndex, entry.queueIndex - 1) },
                        onMoveDown = { vm.engine.move(entry.queueIndex, entry.queueIndex + 1) },
                        onRemove = { vm.engine.removeAt(entry.queueIndex) },
                        onDragStart = {
                            draggingKey = entry.stableKey
                            dragCurrentIndex = entry.queueIndex
                            dragOffsetPx = 0f
                            if (state.settings.gestureHaptics) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDragDelta = { dy ->
                            dragOffsetPx += dy
                            val stepDelta = (dragOffsetPx / rowHeightPx).toInt()
                            if (stepDelta != 0) {
                                val from = dragCurrentIndex
                                val to = (from + stepDelta).coerceIn(0, queueIds.lastIndex)
                                if (to != from) {
                                    vm.engine.move(from, to)
                                    dragCurrentIndex = to
                                    dragOffsetPx -= stepDelta * rowHeightPx
                                    if (state.settings.gestureHaptics) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        },
                        onDragEnd = {
                            draggingKey = null
                            dragCurrentIndex = -1
                            dragOffsetPx = 0f
                        },
                    )
                }
            }

            // Played Earlier Section
            if (earlierEntries.isNotEmpty()) {
                item(key = "header_earlier") {
                    Spacer(Modifier.height(10.dp))
                    QueueSectionLabel("PLAYED EARLIER · ${earlierEntries.size}")
                }
                items(
                    items = earlierEntries,
                    key = { it.stableKey },
                    contentType = { "queue_row" },
                ) { entry ->
                    val isDragging = draggingKey == entry.stableKey
                    QueueItemRow(
                        entry = entry,
                        positionLabel = "${entry.queueIndex + 1}",
                        artRevision = state.artRevision,
                        isDragging = isDragging,
                        dragTranslationY = if (isDragging) dragOffsetPx else 0f,
                        canMoveUp = entry.queueIndex > 0,
                        canMoveDown = entry.queueIndex < queueIds.lastIndex,
                        dimmed = true,
                        onPlay = { vm.engine.playQueue(queueIds, entry.queueIndex, pb.shuffle) },
                        onMoveUp = { vm.engine.move(entry.queueIndex, entry.queueIndex - 1) },
                        onMoveDown = { vm.engine.move(entry.queueIndex, entry.queueIndex + 1) },
                        onRemove = { vm.engine.removeAt(entry.queueIndex) },
                        onDragStart = {
                            draggingKey = entry.stableKey
                            dragCurrentIndex = entry.queueIndex
                            dragOffsetPx = 0f
                            if (state.settings.gestureHaptics) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDragDelta = { dy ->
                            dragOffsetPx += dy
                            val stepDelta = (dragOffsetPx / rowHeightPx).toInt()
                            if (stepDelta != 0) {
                                val from = dragCurrentIndex
                                val to = (from + stepDelta).coerceIn(0, queueIds.lastIndex)
                                if (to != from) {
                                    vm.engine.move(from, to)
                                    dragCurrentIndex = to
                                    dragOffsetPx -= stepDelta * rowHeightPx
                                    if (state.settings.gestureHaptics) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        },
                        onDragEnd = {
                            draggingKey = null
                            dragCurrentIndex = -1
                            dragOffsetPx = 0f
                        },
                    )
                }
            }
        }

        // Pinned Actions Bar
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { vm.setSheet(MusicSheet.NewPlaylist(queueIds)) },
                colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .testTag("queue_save_playlist_button"),
            ) {
                Text("Save as playlist", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                modifier = Modifier.testTag("queue_clear_button"),
            ) {
                Text("Clear", color = t.fg)
            }
        }
    }
}

@Composable
private fun QueueSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Velour.tokens.muted,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

@Composable
private fun NowPlayingQueueCard(
    entry: QueueEntry,
    isPlaying: Boolean,
    isPreparing: Boolean,
    errorMessage: String?,
    artRevision: Int,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val t = Velour.tokens
    val track = entry.track
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (errorMessage != null) t.danger.copy(alpha = 0.55f) else t.accent.copy(alpha = 0.45f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.surface2)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = if (errorMessage != null) onRetry else onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("queue_now_playing_card"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (track != null) {
            ArtImage(
                path = track.artPath,
                title = track.title,
                revision = artRevision,
                targetSizePx = 192,
                modifier = Modifier.size(48.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(t.bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = "Missing track", tint = t.danger, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track?.title ?: "Unavailable track",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (errorMessage != null) t.danger else t.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = when {
                errorMessage != null -> errorMessage
                isPreparing -> "Preparing audio…"
                track == null -> "File missing from library"
                else -> "${track.artist} · ${formatClock(track.duration)}"
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (errorMessage != null) t.danger else t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            isPreparing -> {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = t.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            errorMessage != null -> {
                VelourIconButton(
                    contentDescription = "Retry playback",
                    onClick = onRetry,
                    active = true,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            else -> {
                VelourIconButton(
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    onClick = onToggle,
                    active = true,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        VelourIconButton(
            contentDescription = "Remove from queue",
            onClick = onRemove,
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, tint = t.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun QueueItemRow(
    entry: QueueEntry,
    positionLabel: String,
    artRevision: Int,
    isDragging: Boolean,
    dragTranslationY: Float,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    dimmed: Boolean = false,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val t = Velour.tokens
    val track = entry.track
    val bg by animateColorAsState(
        targetValue = if (isDragging) t.surface2 else Color.Transparent,
        animationSpec = tween(120),
        label = "queueRowBg",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragTranslationY
                val s = if (isDragging) 1.02f else 1f
                scaleX = s
                scaleY = s
                alpha = if (dimmed && !isDragging) 0.72f else 1f
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(
                if (isDragging) Modifier.border(1.dp, t.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                else Modifier
            )
            .clickable(enabled = track != null, onClick = onPlay)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Drag-to-reorder handle (minimum 48dp touch height)
        Box(
            modifier = Modifier
                .size(width = 30.dp, height = 48.dp)
                .pointerInput(entry.stableKey) {
                    detectVerticalDragGestures(
                        onDragStart = { onDragStart() },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = "Drag to reorder $positionLabel",
                tint = if (isDragging) t.accent else t.faint,
                modifier = Modifier.size(18.dp),
            )
        }

        if (track != null) {
            ArtImage(
                path = track.artPath,
                title = track.title,
                revision = artRevision,
                targetSizePx = 192,
                modifier = Modifier.size(40.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(t.surface2),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = "Missing track", tint = t.faint, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track?.title ?: "Unavailable track",
                style = MaterialTheme.typography.labelLarge,
                color = if (track != null) t.fg else t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (track != null) "$positionLabel · ${track.artist}" else "$positionLabel · Missing file",
                style = MaterialTheme.typography.labelMedium,
                color = t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (canMoveUp) {
            VelourIconButton("Move up", onClick = onMoveUp) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = t.muted, modifier = Modifier.size(16.dp))
            }
        }
        if (canMoveDown) {
            VelourIconButton("Move down", onClick = onMoveDown) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = t.muted, modifier = Modifier.size(16.dp))
            }
        }
        VelourIconButton("Remove from queue", onClick = onRemove) {
            Icon(Icons.Rounded.Close, contentDescription = null, tint = t.faint, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun QueueEmptyState() {
    val t = Velour.tokens
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(t.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = null,
                tint = t.accent,
                modifier = Modifier.size(26.dp),
            )
        }
        Text("Your queue is quiet", style = MaterialTheme.typography.titleMedium, color = t.fg)
        Text(
            "Play any song, album, or playlist and upcoming tracks will appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = t.muted,
        )
    }
}

@Composable
private fun QueueLoadingSkeleton() {
    val t = Velour.tokens
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.surface2.copy(alpha = 0.65f)),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(t.surface2.copy(alpha = 0.65f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(t.surface2.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}
