package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MusicSheet
import com.example.data.NavId
import com.example.data.NavIndicator
import com.example.data.NavStyle
import com.example.data.Screen
import com.example.data.matchesTab
import com.example.data.toScreen
import com.example.ui.components.SelectBar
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
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val progressSec by vm.progressSec.collectAsStateWithLifecycle()

    BackHandler(enabled = state.playerOpen || state.stack.isNotEmpty() || state.screen != Screen.Home) {
        when {
            state.playerOpen -> vm.setPlayerOpen(false)
            state.stack.isNotEmpty() -> vm.back()
            state.screen != Screen.Home -> vm.tab(Screen.Home)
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

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    VelourNavRail(state = state, vm = vm)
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
                            MainBody(state, vm, onPickFiles, onPickFolder)
                        }
                        BottomBars(state, progressSec, vm, includeDock = false)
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
                        MainBody(state, vm, onPickFiles, onPickFolder)
                    }
                    BottomBars(state, progressSec, vm, includeDock = true)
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
        }
    }
}

@Composable
private fun MainBody(
    state: VelourUiState,
    vm: VelourViewModel,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
) {
    val t = Velour.tokens
    if (!state.ready) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Text(stringResource(R.string.listening_room).uppercase(), style = MaterialTheme.typography.labelSmall, color = t.muted)
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayLarge.copy(fontStyle = FontStyle.Italic), color = t.fg)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.preparing?.let { "Preparing $it" } ?: stringResource(R.string.opening_library),
                    style = MaterialTheme.typography.bodyMedium,
                    color = t.muted,
                )
            }
        }
    } else {
        LibraryScreenContent(state, vm, onPickFiles, onPickFolder)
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
            VelourDock(state = state, vm = vm)
        }
    }
}

private fun navIcon(id: NavId): ImageVector = when (id) {
    NavId.HOME -> Icons.Rounded.Home
    NavId.SONGS -> Icons.Rounded.MusicNote
    NavId.ALBUMS -> Icons.Rounded.Album
    NavId.ARTISTS -> Icons.Rounded.People
    NavId.FOLDERS -> Icons.Rounded.Folder
    NavId.PLAYLISTS -> Icons.Rounded.QueueMusic
    NavId.FAVORITES -> Icons.Rounded.Favorite
    NavId.SEARCH -> Icons.Rounded.Search
}

@Composable
private fun VelourDock(state: VelourUiState, vm: VelourViewModel) {
    val t = Velour.tokens
    val s = state.settings
    val dockBg = when (s.navStyle) {
        NavStyle.SOLID -> t.surface
        NavStyle.TRANSLUCENT -> t.surface.copy(alpha = 0.88f)
        NavStyle.GLASS -> t.surface.copy(alpha = 0.78f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX)
            .padding(top = 2.dp, bottom = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(dockBg)
                .border(1.dp, t.line, RoundedCornerShape(26.dp))
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            s.navItems.forEach { id ->
                val active = state.screen.matchesTab(id)
                val pillBg = if (active && s.navIndicator == NavIndicator.PILL) t.surface2 else Color.Transparent
                val tint = if (active) t.accent else t.muted
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(pillBg)
                        .clickable { vm.tab(id.toScreen()) }
                        .testTag("nav_tab_${id.key}"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (active && s.navIndicator == NavIndicator.LINE) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 4.dp)
                                .width(18.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(t.accent),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = navIcon(id),
                            contentDescription = id.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp),
                        )
                        if (s.navLabels) {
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

@Composable
private fun VelourNavRail(state: VelourUiState, vm: VelourViewModel) {
    val t = Velour.tokens
    val s = state.settings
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
        s.navItems.forEach { id ->
            val active = state.screen.matchesTab(id)
            val tint = if (active) t.accent else t.muted
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (active && s.navIndicator == NavIndicator.PILL) t.surface2 else Color.Transparent)
                    .clickable { vm.tab(id.toScreen()) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(navIcon(id), contentDescription = id.label, tint = tint, modifier = Modifier.size(22.dp))
                if (s.navLabels) {
                    Spacer(Modifier.height(2.dp))
                    Text(id.label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
