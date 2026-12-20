package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MusicSheet
import com.example.data.Screen
import com.example.data.toScreen
import com.example.ui.components.SelectBar
import com.example.ui.components.VelourDock
import com.example.ui.components.VelourNavRail
import com.example.ui.components.VelourToast
import com.example.ui.screens.LibraryScreenContent
import com.example.ui.screens.MiniPlayer
import com.example.ui.screens.PlayerOverlay
import com.example.ui.screens.SheetsAndDialogsHost
import com.example.ui.theme.Velour
import com.example.ui.theme.VelourTheme

@Composable
fun VelourApp(
    vm: VelourViewModel,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onImportLyrics: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestMediaAudio: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val progressSec by vm.progressSec.collectAsStateWithLifecycle()

    val rootScreen = state.startupRootNav.toScreen()
    BackHandler(enabled = state.playerOpen || state.stack.isNotEmpty() || state.screen != rootScreen) {
        when {
            state.playerOpen -> vm.setPlayerOpen(false)
            state.stack.isNotEmpty() -> vm.back()
            state.screen != rootScreen -> vm.tab(rootScreen)
        }
    }

    VelourTheme(
        settings = state.settings,
        ambientPair = state.ambient,
    ) {
        val t = Velour.tokens
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(t.bg),
        ) {
            val isWide = maxWidth >= 840.dp
            val isFullScreenLyrics = state.screen is Screen.Lyrics

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    if (!isFullScreenLyrics) {
                        VelourNavRail(
                            screen = state.screen,
                            settings = state.settings,
                            onSelectTab = vm::tab,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .widthIn(max = 768.dp),
                        ) {
                            MainBody(
                                state = state,
                                progressSec = progressSec,
                                vm = vm,
                                onPickFiles = onPickFiles,
                                onPickFolder = onPickFolder,
                                onImportLyrics = onImportLyrics,
                                onRequestNotifications = onRequestNotifications,
                                onOpenNotificationSettings = onOpenNotificationSettings,
                                onRequestMediaAudio = onRequestMediaAudio,
                                onOpenAllFilesSettings = onOpenAllFilesSettings,
                                onOpenAppSettings = onOpenAppSettings,
                            )
                        }
                        if (!isFullScreenLyrics) {
                            BottomBars(state, progressSec, vm, includeDock = false)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 768.dp),
                    ) {
                        MainBody(
                            state = state,
                            progressSec = progressSec,
                            vm = vm,
                            onPickFiles = onPickFiles,
                            onPickFolder = onPickFolder,
                            onImportLyrics = onImportLyrics,
                            onRequestNotifications = onRequestNotifications,
                            onOpenNotificationSettings = onOpenNotificationSettings,
                            onRequestMediaAudio = onRequestMediaAudio,
                            onOpenAllFilesSettings = onOpenAllFilesSettings,
                            onOpenAppSettings = onOpenAppSettings,
                        )
                    }
                    if (!isFullScreenLyrics) {
                        BottomBars(state, progressSec, vm, includeDock = true)
                    }
                }
            }

            AnimatedVisibility(
                visible = state.playerOpen && state.playback.trackId != null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
            ) {
                PlayerOverlay(state = state, progressSec = progressSec, vm = vm)
            }

            val toast = state.toast
            AnimatedVisibility(
                visible = toast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 104.dp),
            ) {
                if (toast != null) VelourToast(toast)
            }

            SheetsAndDialogsHost(state = state, vm = vm)

            if (state.showNotifRationale) {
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
    progressSec: Double,
    vm: VelourViewModel,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onImportLyrics: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestMediaAudio: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val t = Velour.tokens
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
            progressSec = progressSec,
            vm = vm,
            onPickFiles = onPickFiles,
            onPickFolder = onPickFolder,
            onImportLyrics = onImportLyrics,
            onRequestNotifications = onRequestNotifications,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onRequestMediaAudio = onRequestMediaAudio,
            onOpenAllFilesSettings = onOpenAllFilesSettings,
            onOpenAppSettings = onOpenAppSettings,
        )
    }
}

@Composable
private fun BottomBars(
    state: VelourUiState,
    progressSec: Double,
    vm: VelourViewModel,
    includeDock: Boolean,
) {
    val t = Velour.tokens
    Column(
        modifier = Modifier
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
        MiniPlayer(state = state, progressSec = progressSec, vm = vm)
        if (includeDock) {
            VelourDock(
                screen = state.screen,
                settings = state.settings,
                onSelectTab = vm::tab,
            )
        }
    }
}
