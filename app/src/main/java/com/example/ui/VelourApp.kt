package com.example.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MusicSheet
import com.example.data.Screen
import com.example.data.shouldExpandPlayer
import com.example.data.toScreen
import com.example.ui.components.AllFilesAccessOverlay
import com.example.ui.components.PlayerExpansionState
import com.example.ui.components.SelectBar
import com.example.ui.components.VelourDock
import com.example.ui.components.VelourNavRail
import com.example.ui.components.VelourToast
import com.example.ui.components.rememberPlayerExpansionState
import com.example.ui.screens.LibraryScreenContent
import com.example.ui.screens.MiniPlayer
import com.example.ui.screens.PlayerOverlay
import com.example.ui.screens.SheetsAndDialogsHost
import com.example.ui.theme.Velour
import com.example.ui.theme.VelourTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Measured height (including system navigation bar inset) of the floating bottom overlay
 * (MiniPlayer + separation gap + VelourDock). Scrollable screens add this to their bottom
 * contentPadding so content flows underneath the transparent floating controls while the
 * final item still scrolls cleanly above them.
 */
val LocalBottomOverlayPadding = staticCompositionLocalOf { 0.dp }

@Composable
fun VelourApp(
    vm: VelourViewModel,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onImportLyrics: () -> Unit,
    onExportPlaylist: (String, String) -> Unit = { _, _ -> },
    onImportPlaylist: () -> Unit = {},
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestMediaAudio: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val tabFade = remember { Animatable(1f) }
    val tabOffsetY = remember { Animatable(0f) }
    val tabOffsetPx = with(density) { 5.dp.toPx() }
    val tabTransitionScope = rememberCoroutineScope()
    var tabTransitionJob by remember { mutableStateOf<Job?>(null) }

    val selectMainTab: (Screen) -> Unit = { target ->
        if (target != state.screen || state.stack.isNotEmpty()) {
            tabTransitionJob?.cancel()
            tabTransitionJob = tabTransitionScope.launch {
                if (state.settings.reduceMotion) {
                    tabFade.snapTo(1f)
                    tabOffsetY.snapTo(0f)
                    vm.tab(target)
                } else {
                    // A quick exit followed by a softer entrance keeps the full
                    // navigation transition close to Material's 300ms guidance.
                    coroutineScope {
                        launch {
                            tabFade.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(120, easing = FastOutLinearInEasing),
                            )
                        }
                        launch {
                            tabOffsetY.animateTo(
                                targetValue = tabOffsetPx,
                                animationSpec = tween(120, easing = FastOutLinearInEasing),
                            )
                        }
                    }
                    vm.tab(target)
                    coroutineScope {
                        launch {
                            tabFade.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(200, easing = LinearOutSlowInEasing),
                            )
                        }
                        launch {
                            tabOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(200, easing = LinearOutSlowInEasing),
                            )
                        }
                    }
                }
            }
        }
    }

    val hasTrack = state.playback.trackId != null
    val expandState = rememberPlayerExpansionState(initialOpen = state.playerOpen && hasTrack)

    LaunchedEffect(state.playerOpen, hasTrack, state.settings.reduceMotion) {
        if (!hasTrack) {
            if (expandState.isVisible) expandState.cancelImmediate(open = false)
        } else {
            expandState.syncProgrammatic(open = state.playerOpen, reduceMotion = state.settings.reduceMotion)
        }
    }

    val rootScreen = state.startupRootNav.toScreen()
    BackHandler(enabled = state.playerOpen || expandState.isVisible || state.stack.isNotEmpty() || state.screen != rootScreen) {
        when {
            state.playerOpen || expandState.isVisible -> {
                expandState.settleTo(
                    open = false,
                    reduceMotion = state.settings.reduceMotion,
                    onSettled = { vm.setPlayerOpen(false) },
                )
            }
            state.stack.isNotEmpty() -> vm.back()
            state.screen != rootScreen -> vm.tab(rootScreen)
        }
    }

    VelourTheme(
        settings = state.settings,
        ambientPair = state.ambient,
    ) {
        val t = Velour.tokens
        var containerHeightPx by remember { mutableFloatStateOf(0f) }
        var bottomOverlayPx by remember { mutableFloatStateOf(0f) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(t.bg)
                .onSizeChanged { containerHeightPx = it.height.toFloat() },
        ) {
            val isWide = maxWidth >= 840.dp
            val isFullScreenLyrics = state.screen is Screen.Lyrics
            val expandTravelPx = containerHeightPx.coerceAtLeast(with(density) { 560.dp.toPx() })
            val dockDropPx = with(density) { 96.dp.toPx() }
            val miniLiftPx = with(density) { 44.dp.toPx() }
            val p = expandState.currentProgress
            val bottomOverlayDp = if (!isFullScreenLyrics) with(density) { bottomOverlayPx.toDp() } else 0.dp

            // Main library layer softly recedes as the player expands under the user's finger
            val mainContentModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (p > 0.001f) {
                        val recede = 1f - p * 0.042f
                        scaleX = recede
                        scaleY = recede
                        alpha = 1f - p * 0.22f
                    }
                }

            CompositionLocalProvider(LocalBottomOverlayPadding provides bottomOverlayDp) {
                if (isWide) {
                    Row(
                        modifier = mainContentModifier.statusBarsPadding(),
                    ) {
                        if (!isFullScreenLyrics) {
                            VelourNavRail(
                                screen = state.screen,
                                settings = state.settings,
                                onSelectTab = selectMainTab,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(if (isFullScreenLyrics) Modifier.navigationBarsPadding() else Modifier),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth()
                                    .widthIn(max = 768.dp)
                                    .align(Alignment.TopCenter),
                            ) {
                                MainBody(
                                    state = state,
                                    vm = vm,
                                    contentAlpha = tabFade.value,
                                    contentOffsetY = tabOffsetY.value,
                                    onPickFiles = onPickFiles,
                                    onPickFolder = onPickFolder,
                                    onImportLyrics = onImportLyrics,
                                    onExportPlaylist = onExportPlaylist,
                                    onImportPlaylist = onImportPlaylist,
                                    onRequestNotifications = onRequestNotifications,
                                    onOpenNotificationSettings = onOpenNotificationSettings,
                                    onRequestMediaAudio = onRequestMediaAudio,
                                    onOpenAllFilesSettings = onOpenAllFilesSettings,
                                    onOpenAppSettings = onOpenAppSettings,
                                )
                            }
                            if (!isFullScreenLyrics) {
                                BottomBars(
                                    state = state,
                                    vm = vm,
                                    onSelectTab = selectMainTab,
                                    includeDock = false,
                                    expandState = expandState,
                                    expandTravelPx = expandTravelPx,
                                    dockDropPx = dockDropPx,
                                    miniLiftPx = miniLiftPx,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .onSizeChanged {
                                            val h = it.height.toFloat()
                                            if (h != bottomOverlayPx) bottomOverlayPx = h
                                        }
                                        .navigationBarsPadding(),
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = mainContentModifier
                            .statusBarsPadding()
                            .then(if (isFullScreenLyrics) Modifier.navigationBarsPadding() else Modifier),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .widthIn(max = 768.dp)
                                .align(Alignment.TopCenter),
                        ) {
                            MainBody(
                                state = state,
                                vm = vm,
                                contentAlpha = tabFade.value,
                                contentOffsetY = tabOffsetY.value,
                                onPickFiles = onPickFiles,
                                onPickFolder = onPickFolder,
                                onImportLyrics = onImportLyrics,
                                onExportPlaylist = onExportPlaylist,
                                onImportPlaylist = onImportPlaylist,
                                onRequestNotifications = onRequestNotifications,
                                onOpenNotificationSettings = onOpenNotificationSettings,
                                onRequestMediaAudio = onRequestMediaAudio,
                                onOpenAllFilesSettings = onOpenAllFilesSettings,
                                onOpenAppSettings = onOpenAppSettings,
                            )
                        }
                        if (!isFullScreenLyrics) {
                            BottomBars(
                                state = state,
                                vm = vm,
                                onSelectTab = selectMainTab,
                                includeDock = true,
                                expandState = expandState,
                                expandTravelPx = expandTravelPx,
                                dockDropPx = dockDropPx,
                                miniLiftPx = miniLiftPx,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .onSizeChanged {
                                        val h = it.height.toFloat()
                                        if (h != bottomOverlayPx) bottomOverlayPx = h
                                    }
                                    .navigationBarsPadding(),
                            )
                        }
                    }
                }
            }

            // Ambient dimming backdrop behind the expanding player sheet
            if (hasTrack && expandState.isVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = (p * 0.45f).coerceIn(0f, 0.45f) }
                        .background(Color.Black),
                )

                val cornerDp = ((1f - p) * 32f).dp
                val shape = if (p >= 0.996f) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = cornerDp, topEnd = cornerDp)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = (1f - p) * expandTravelPx
                            val s = 0.945f + 0.055f * p
                            scaleX = s
                            scaleY = s
                            this.shape = shape
                            clip = p < 0.996f
                        },
                ) {
                    PlayerOverlay(
                        state = state,
                        expandState = expandState,
                        playerHeightPx = expandTravelPx,
                        vm = vm,
                    )
                }
            }

            val toast = state.toast
            AnimatedVisibility(
                visible = toast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(
                        if (bottomOverlayDp > 0.dp) {
                            Modifier.padding(bottom = bottomOverlayDp + 10.dp)
                        } else {
                            Modifier
                                .navigationBarsPadding()
                                .padding(bottom = 24.dp)
                        }
                    ),
            ) {
                if (toast != null) VelourToast(toast)
            }

            SheetsAndDialogsHost(state = state, vm = vm)

            if (state.showAllFilesPrompt && state.ready) {
                AllFilesAccessOverlay(
                    isSpecialAccessApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
                    returnedWithoutGrant = state.allFilesReturnedWithoutGrant,
                    onGrantClick = onOpenAllFilesSettings,
                    onContinueLimited = vm::continueWithoutAllFilesAccess,
                )
            }

            if (state.showNotifRationale && !state.showAllFilesPrompt) {
                AlertDialog(
                    onDismissRequest = { vm.dismissNotifRationale(markAsked = true) },
                    containerColor = t.surface,
                    titleContentColor = t.fg,
                    textContentColor = t.muted,
                    title = { Text(stringResource(R.string.notif_rationale_title)) },
                    text = { Text(stringResource(R.string.notif_rationale_body)) },
                    dismissButton = {
                        TextButton(onClick = { vm.dismissNotifRationale(markAsked = true) }) {
                            Text(stringResource(R.string.not_now), color = t.muted)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            vm.dismissNotifRationale(markAsked = true)
                            onRequestNotifications()
                        }) {
                            Text(stringResource(R.string.allow), color = t.accent)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun MainBody(
    state: VelourUiState,
    vm: VelourViewModel,
    contentAlpha: Float,
    contentOffsetY: Float,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onImportLyrics: () -> Unit,
    onExportPlaylist: (String, String) -> Unit,
    onImportPlaylist: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestMediaAudio: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val t = Velour.tokens
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = contentAlpha
                translationY = contentOffsetY
            },
    ) {
    if (!state.ready) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Text(stringResource(R.string.listening_room).uppercase(), style = MaterialTheme.typography.labelSmall, color = t.muted)
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayLarge.copy(fontStyle = FontStyle.Italic), color = t.fg)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.opening_library),
                    style = MaterialTheme.typography.bodyMedium,
                    color = t.muted,
                )
            }
        }
    } else {
        LibraryScreenContent(
            state = state,
            vm = vm,
            onPickFiles = onPickFiles,
            onPickFolder = onPickFolder,
            onImportLyrics = onImportLyrics,
            onExportPlaylist = onExportPlaylist,
            onImportPlaylist = onImportPlaylist,
            onRequestNotifications = onRequestNotifications,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onRequestMediaAudio = onRequestMediaAudio,
            onOpenAllFilesSettings = onOpenAllFilesSettings,
            onOpenAppSettings = onOpenAppSettings,
        )
    }
    }
}

@Composable
private fun BottomBars(
    state: VelourUiState,
    vm: VelourViewModel,
    onSelectTab: (Screen) -> Unit,
    includeDock: Boolean,
    expandState: PlayerExpansionState,
    expandTravelPx: Float,
    dockDropPx: Float,
    miniLiftPx: Float,
    modifier: Modifier = Modifier,
) {
    val t = Velour.tokens
    val hasTrack = state.playback.trackId != null
    val p = expandState.currentProgress
    val gapDp = state.settings.miniBottomGap.coerceIn(0, 22).dp
    val density = LocalDensity.current
    val touchSlopPx = with(density) { 8.dp.toPx() }
    val minFlingDispPx = with(density) { 42.dp.toPx() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 768.dp),
    ) {
        state.importing?.let { imp ->
            Text(
                text = "Adding ${imp.done + 1} of ${imp.total}",
                style = MaterialTheme.typography.labelMedium,
                color = t.muted,
                modifier = Modifier.padding(horizontal = t.pagePaddingX, vertical = 4.dp),
            )
        }
        if (state.selected.isNotEmpty()) {
            SelectBar(
                count = state.selected.size,
                onPlay = { vm.playIds(state.selected, state.selected.first()) },
                onPlaylist = { vm.setSheet(MusicSheet.PickPlaylist(state.selected)) },
                onFavoriteAll = {
                    state.selected.forEach { vm.toggleFavorite(it) }
                    vm.notify("Updated favorites.")
                },
                onCancel = vm::clearSelection,
            )
        }

        MiniPlayer(
            state = state,
            expandState = expandState,
            expandTravelPx = expandTravelPx,
            vm = vm,
            modifier = Modifier.graphicsLayer {
                if (p > 0.001f) {
                    translationY = -p * miniLiftPx
                    alpha = (1f - p * 1.9f).coerceIn(0f, 1f)
                    val s = 1f + p * 0.03f
                    scaleX = s
                    scaleY = s
                }
            },
        )

        if (includeDock) {
            // Safe upward-drag separation gap between floating MiniPlayer and floating VelourDock
            if (hasTrack && gapDp > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gapDp)
                        .pointerInput(expandTravelPx, state.settings.reduceMotion) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                val tracker = VelocityTracker()
                                tracker.addPosition(down.uptimeMillis, down.position)
                                var totalDx = 0f
                                var totalDy = 0f
                                var dragging = false
                                var settled = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (!change.pressed) {
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            break
                                        }
                                        val delta = change.positionChange()
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        tracker.addPosition(change.uptimeMillis, change.position)
                                        if (!dragging) {
                                            if (totalDy < -touchSlopPx && abs(totalDy) > abs(totalDx)) {
                                                dragging = true
                                                expandState.beginDrag(0f)
                                                expandState.updateDragProgress((-totalDy / expandTravelPx).coerceIn(0f, 1f))
                                                change.consume()
                                            }
                                        } else {
                                            change.consume()
                                            expandState.updateDragProgress((-totalDy / expandTravelPx).coerceIn(0f, 1f))
                                        }
                                    }
                                    settled = true
                                } finally {
                                    if (dragging) {
                                        val velY = -tracker.calculateVelocity().y
                                        val open = settled && shouldExpandPlayer(
                                            upwardDistancePx = -totalDy,
                                            expandTravelPx = expandTravelPx,
                                            upwardVelocityPxPerSec = velY,
                                            minFlingDisplacementPx = minFlingDispPx,
                                        )
                                        expandState.settleTo(
                                            open = open,
                                            initialVelocityPerSec = velY / expandTravelPx,
                                            reduceMotion = state.settings.reduceMotion,
                                            onSettled = { if (open) vm.setPlayerOpen(true) },
                                        )
                                    }
                                }
                            }
                        },
                )
            }

            VelourDock(
                screen = state.screen,
                settings = state.settings,
                hasActiveTrack = hasTrack,
                expandState = expandState,
                expandTravelPx = expandTravelPx,
                onExpandCommitted = { vm.setPlayerOpen(true) },
                onSelectTab = onSelectTab,
                modifier = Modifier.graphicsLayer {
                    if (p > 0.001f) {
                        translationY = p * dockDropPx
                        alpha = (1f - p * 2.2f).coerceIn(0f, 1f)
                    }
                },
            )
        }
    }
}
