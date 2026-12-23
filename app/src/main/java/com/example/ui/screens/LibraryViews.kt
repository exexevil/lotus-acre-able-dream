package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlbumGroup
import com.example.data.ArtistGroup
import com.example.data.FolderGroup
import com.example.data.HomeSection
import com.example.data.MixKind
import com.example.data.MusicSheet
import com.example.data.Screen
import com.example.data.SortKey
import com.example.data.SyncPhase
import com.example.data.Track
import com.example.data.ViewMode
import com.example.data.formatClock
import com.example.data.greeting
import com.example.data.sortTracks
import com.example.ui.LocalBottomOverlayPadding
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.components.ArtImage
import com.example.ui.components.CollectionCard
import com.example.ui.components.EmptyLine
import com.example.ui.components.LibraryHeader
import com.example.ui.components.SectionTitle
import com.example.ui.components.SongCard
import com.example.ui.components.TrackRow
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour

@Composable
fun LibraryScreenContent(
    state: VelourUiState,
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
    val derived = state.libraryDerived
    val homeListState = rememberLazyListState()
    val songsListState = rememberLazyListState()
    val albumsListState = rememberLazyListState()
    val artistsListState = rememberLazyListState()
    val foldersListState = rememberLazyListState()
    val playlistsListState = rememberLazyListState()
    val favoritesListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    when (val screen = state.screen) {
        is Screen.Home -> HomeView(state, vm, homeListState, onPickFiles)
        is Screen.Songs -> TrackBrowser("Songs", derived.sortedSongs, showBack = false, state, vm, onPickFiles, songsListState)
        is Screen.Mix -> {
            val list = when (screen.mix) {
                MixKind.RECENT -> derived.recentMix
                MixKind.ADDED -> derived.addedMix
                MixKind.MOST -> derived.mostMix
                MixKind.CONTINUE -> derived.continueMix
            }
            TrackBrowser(screen.mix.title, list, showBack = true, state, vm, onPickFiles)
        }
        is Screen.Favorites -> TrackBrowser("Favorites", derived.favorites, showBack = true, state, vm, onPickFiles, favoritesListState)
        is Screen.Albums -> AlbumsView(derived.albums, state, vm, albumsListState, onPickFiles)
        is Screen.Album -> {
            val list = remember(derived.visibleTracks, screen.album, screen.artist) {
                derived.visibleTracks.filter { it.album == screen.album && it.artist == screen.artist }
                    .sortedWith(compareBy<Track> { it.trackNo ?: 999 }.thenBy { it.title.lowercase() })
            }
            TrackBrowser(screen.album, list, showBack = true, state, vm, onPickFiles)
        }
        is Screen.Artists -> ArtistsView(derived.artists, state, vm, artistsListState, onPickFiles)
        is Screen.Artist -> {
            val list = remember(derived.visibleTracks, screen.artist, state.settings.sortDir) {
                sortTracks(derived.visibleTracks.filter { it.artist == screen.artist }, SortKey.ALBUM, state.settings.sortDir)
            }
            TrackBrowser(screen.artist, list, showBack = true, state, vm, onPickFiles)
        }
        is Screen.Folders -> FoldersView(derived.folders, vm, foldersListState, onPickFiles)
        is Screen.Folder -> {
            val list = remember(derived.visibleTracks, screen.folder) {
                derived.visibleTracks.filter { it.folder == screen.folder }
            }
            TrackBrowser(screen.folder, list, showBack = true, state, vm, onPickFiles)
        }
        is Screen.FileBrowser -> FileBrowserScreen(
            initialPath = screen.initialPath,
            state = state,
            vm = vm,
            onOpenAllFilesSettings = onOpenAllFilesSettings,
            onRequestMediaAudio = onRequestMediaAudio,
        )
        is Screen.Playlists -> PlaylistsView(state, vm, playlistsListState, onPickFiles, onImportPlaylist)
        is Screen.PlaylistDetail -> PlaylistDetailView(screen.id, state, vm, onPickFiles, onExportPlaylist)
        is Screen.Search -> SearchView(state, vm, searchListState)
        is Screen.Equalizer -> EqualizerScreen(
            config = state.eqConfig,
            capabilities = state.eqCapabilities,
            vm = vm,
        )
        is Screen.Lyrics -> LyricsScreen(
            state = state,
            lyrics = state.currentLyrics,
            loading = state.lyricsLoading,
            vm = vm,
            onImportLyrics = onImportLyrics,
            onClose = vm::back,
        )
        is Screen.SettingsHome -> SettingsHomeView(vm)
        is Screen.SettingsDetail -> SettingsDetailView(
            page = screen.page,
            state = state,
            vm = vm,
            onPickFiles = onPickFiles,
            onPickFolder = onPickFolder,
            onRequestNotifications = onRequestNotifications,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onRequestMediaAudio = onRequestMediaAudio,
            onOpenAllFilesSettings = onOpenAllFilesSettings,
            onOpenAppSettings = onOpenAppSettings,
        )
    }
}

@Composable
private fun HomeView(
    state: VelourUiState,
    vm: VelourViewModel,
    listState: LazyListState,
    onPickFiles: () -> Unit,
) {
    val t = Velour.tokens
    val derived = state.libraryDerived
    val tracks = derived.visibleTracks
    val albums = remember(derived.albums) { derived.albums.take(12) }
    val artists = remember(derived.artists) { derived.artists.take(12) }
    val cont = derived.continueMix
    val recent = remember(derived.recentMix) { derived.recentMix.take(8) }
    val added = remember(derived.addedMix) { derived.addedMix.take(8) }
    val most = remember(derived.mostMix) { derived.mostMix.filter { it.playCount > 0 }.take(8) }
    val favorites = remember(derived.favorites) { derived.favorites.take(8) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.pagePaddingX,
            end = t.pagePaddingX,
            top = 20.dp,
            bottom = 28.dp + LocalBottomOverlayPadding.current,
        ),
        verticalArrangement = Arrangement.spacedBy(t.stackGap),
    ) {
        item(key = "home-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.listening_room).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = t.muted,
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge.copy(fontStyle = FontStyle.Italic),
                        color = t.fg,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = greeting(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = t.muted,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VelourIconButton(
                        contentDescription = stringResource(R.string.cd_add_music),
                        onClick = onPickFiles,
                        modifier = Modifier.testTag("home_add_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                    VelourIconButton(
                        contentDescription = stringResource(R.string.cd_search),
                        onClick = { vm.open(Screen.Search) },
                        modifier = Modifier.testTag("home_search_button"),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(21.dp))
                    }
                    VelourIconButton(
                        contentDescription = stringResource(R.string.cd_settings),
                        onClick = { vm.open(Screen.SettingsHome) },
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(21.dp))
                    }
                }
            }
        }

        val canSync = state.permissions.mediaAudioGranted || state.permissions.allFilesGranted
        val isScanning = state.syncStatus.phase == SyncPhase.SCANNING
        if (isScanning || (canSync && tracks.isNotEmpty())) {
            item(key = "home-sync-pill") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isScanning) t.accent.copy(alpha = 0.16f) else t.surface)
                            .border(1.dp, t.line, CircleShape)
                            .clickable(enabled = !isScanning) { vm.syncLibrary(forceFull = false, silent = false) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("home_sync_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.8.dp,
                                color = t.accent,
                            )
                            Text(
                                text = state.syncStatus.message,
                                style = MaterialTheme.typography.labelMedium,
                                color = t.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = t.muted,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (state.syncStatus.missing > 0) {
                                    "${tracks.size} songs · ${state.syncStatus.missing} missing"
                                } else {
                                    "Sync library"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = t.muted,
                            )
                        }
                    }
                    if (!isScanning && state.syncStatus.lastSyncAt > 0L) {
                        TextButton(onClick = { vm.open(Screen.SettingsDetail(com.example.data.SettingsPage.SYNC)) }) {
                            Text("Sync settings", style = MaterialTheme.typography.labelMedium, color = t.faint)
                        }
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            item(key = "empty-room") {
                val shape = RoundedCornerShape(t.cardRadius)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(t.panelColor)
                        .border(1.dp, t.panelBorder, shape)
                        .padding(20.dp),
                ) {
                    Text(
                        text = stringResource(R.string.room_is_quiet),
                        style = MaterialTheme.typography.headlineMedium,
                        color = t.fg,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.add_music_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.muted,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        if (canSync) {
                            Button(
                                onClick = { vm.syncLibrary(forceFull = true, silent = false) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = t.accent,
                                    contentColor = t.accentInk,
                                ),
                                shape = CircleShape,
                                modifier = Modifier.testTag("empty_sync_device"),
                            ) {
                                Text("Sync device")
                            }
                            OutlinedButton(
                                onClick = { vm.open(Screen.FileBrowser(null)) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("empty_browse_storage"),
                            ) {
                                Text(stringResource(R.string.browse_storage), color = t.fg)
                            }
                        } else {
                            Button(
                                onClick = { vm.open(Screen.FileBrowser(null)) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = t.accent,
                                    contentColor = t.accentInk,
                                ),
                                shape = CircleShape,
                                modifier = Modifier.testTag("empty_browse_storage"),
                            ) {
                                Text(stringResource(R.string.browse_storage))
                            }
                        }
                        OutlinedButton(
                            onClick = onPickFiles,
                            shape = CircleShape,
                            modifier = Modifier.testTag("empty_add_music"),
                        ) {
                            Text(stringResource(R.string.add_music), color = t.fg)
                        }
                    }
                }
            }
        }

        items(state.settings.homeSections, key = { it.key }) { section ->
            Column(modifier = Modifier.fillMaxWidth()) {
                when (section) {
                    HomeSection.CONTINUE -> {
                        SectionTitle("Continue listening", "See all") { vm.open(Screen.Mix(MixKind.CONTINUE)) }
                        val first = cont.firstOrNull()
                        if (first == null) {
                            EmptyLine("Nothing in progress yet.")
                        } else {
                            val shape = RoundedCornerShape(t.cardRadius)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(t.panelColor)
                                    .border(1.dp, t.panelBorder, shape)
                                    .clickable { vm.playIds(cont.map { it.id }, first.id) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ArtImage(
                                    path = first.artPath,
                                    title = first.title,
                                    revision = state.artRevision,
                                    targetSizePx = 192,
                                    modifier = Modifier.size(64.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(first.title, style = MaterialTheme.typography.bodyLarge, color = t.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(first.artist, style = MaterialTheme.typography.bodyMedium, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatClock(first.lastPosition)} in", style = MaterialTheme.typography.labelMedium, color = t.faint)
                                }
                            }
                        }
                    }

                    HomeSection.RECENT -> {
                        SectionTitle("Recently played", "See all") { vm.open(Screen.Mix(MixKind.RECENT)) }
                        if (recent.isEmpty()) {
                            EmptyLine("Songs you play will gather here.")
                        } else {
                            recent.forEach { track ->
                                TrackRow(
                                    track = track,
                                    isCurrent = state.playback.trackId == track.id,
                                    isPlaying = state.playback.playing,
                                    selecting = state.selecting,
                                    selected = track.id in state.selected,
                                    artRevision = state.artRevision,
                                    onPlay = { vm.playIds(recent.map { it.id }, track.id) },
                                    onLongPress = { vm.toggleSelect(track.id) },
                                    onMenu = { vm.setSheet(MusicSheet.TrackMenu(track.id)) },
                                )
                            }
                        }
                    }

                    HomeSection.ADDED -> {
                        SectionTitle("Recently added", "See all") { vm.open(Screen.Mix(MixKind.ADDED)) }
                        if (added.isEmpty()) {
                            EmptyLine("Add music and it will show up here.")
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                added.forEach { track ->
                                    CollectionCard(
                                        title = track.title,
                                        subtitle = track.artist,
                                        artPath = track.artPath,
                                        artRevision = state.artRevision,
                                        onClick = { vm.playIds(added.map { it.id }, track.id) },
                                    )
                                }
                            }
                        }
                    }

                    HomeSection.MOST -> {
                        SectionTitle("Most played", "See all") { vm.open(Screen.Mix(MixKind.MOST)) }
                        if (most.isEmpty()) {
                            EmptyLine("Play counts will appear after you listen.")
                        } else {
                            most.forEach { track ->
                                TrackRow(
                                    track = track,
                                    isCurrent = state.playback.trackId == track.id,
                                    isPlaying = state.playback.playing,
                                    selecting = state.selecting,
                                    selected = track.id in state.selected,
                                    artRevision = state.artRevision,
                                    subtitle = "${track.playCount} plays",
                                    onPlay = { vm.playIds(most.map { it.id }, track.id) },
                                    onLongPress = { vm.toggleSelect(track.id) },
                                    onMenu = { vm.setSheet(MusicSheet.TrackMenu(track.id)) },
                                )
                            }
                        }
                    }

                    HomeSection.FAVORITES -> {
                        SectionTitle("Favorites", "See all") { vm.open(Screen.Favorites) }
                        if (favorites.isEmpty()) {
                            EmptyLine("Heart a song and it stays here.")
                        } else {
                            favorites.forEach { track ->
                                TrackRow(
                                    track = track,
                                    isCurrent = state.playback.trackId == track.id,
                                    isPlaying = state.playback.playing,
                                    selecting = state.selecting,
                                    selected = track.id in state.selected,
                                    artRevision = state.artRevision,
                                    onPlay = { vm.playIds(favorites.map { it.id }, track.id) },
                                    onLongPress = { vm.toggleSelect(track.id) },
                                    onMenu = { vm.setSheet(MusicSheet.TrackMenu(track.id)) },
                                )
                            }
                        }
                    }

                    HomeSection.PLAYLISTS -> {
                        SectionTitle("Playlists", "See all") { vm.open(Screen.Playlists) }
                        if (state.playlists.isEmpty()) {
                            EmptyLine("No playlists yet.")
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                state.playlists.forEach { p ->
                                    val firstTrack = p.trackIds.firstOrNull()?.let { state.trackById[it] }
                                    CollectionCard(
                                        title = p.name,
                                        subtitle = "${p.trackIds.size} songs",
                                        artPath = firstTrack?.artPath,
                                        artRevision = state.artRevision,
                                        onClick = { vm.open(Screen.PlaylistDetail(p.id)) },
                                    )
                                }
                            }
                        }
                    }

                    HomeSection.ALBUMS -> {
                        SectionTitle("Albums", "See all") { vm.open(Screen.Albums) }
                        if (albums.isEmpty()) {
                            EmptyLine("Albums appear after you add music.")
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                albums.forEach { album ->
                                    CollectionCard(
                                        title = album.album,
                                        subtitle = album.artist,
                                        artPath = album.tracks.firstOrNull()?.artPath,
                                        artRevision = state.artRevision,
                                        onClick = { vm.open(Screen.Album(album.album, album.artist)) },
                                    )
                                }
                            }
                        }
                    }

                    HomeSection.ARTISTS -> {
                        SectionTitle("Artists", "See all") { vm.open(Screen.Artists) }
                        if (artists.isEmpty()) {
                            EmptyLine("Artists appear after you add music.")
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                artists.forEach { artist ->
                                    CollectionCard(
                                        title = artist.artist,
                                        subtitle = "${artist.albums} albums",
                                        artPath = artist.tracks.firstOrNull()?.artPath,
                                        artRevision = state.artRevision,
                                        onClick = { vm.open(Screen.Artist(artist.artist)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackBrowser(
    title: String,
    tracks: List<Track>,
    showBack: Boolean,
    state: VelourUiState,
    vm: VelourViewModel,
    onPickFiles: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val t = Velour.tokens
    val ids = remember(tracks) { tracks.map { it.id } }
    val cols = state.settings.gridColumns

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomOverlayPadding.current),
    ) {
        item(key = "header") {
            LibraryHeader(
                title = title,
                showBack = showBack,
                onBack = vm::back,
                onAdd = onPickFiles,
                onSort = { vm.setSheet(MusicSheet.Sort) },
                onSettings = { vm.open(Screen.SettingsHome) },
            )
        }
        item(key = "controls") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.pagePaddingX)
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { vm.setSelecting(!state.selecting) }) {
                    Text(if (state.selecting) "Done" else "Select", color = t.muted)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(t.surface)
                        .padding(3.dp),
                ) {
                    ModePill("List", state.settings.viewMode == ViewMode.LIST) {
                        vm.patchSettings { it.copy(viewMode = ViewMode.LIST) }
                    }
                    ModePill("Cards", state.settings.viewMode == ViewMode.CARD) {
                        vm.patchSettings { it.copy(viewMode = ViewMode.CARD) }
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            item(key = "empty") {
                Box(modifier = Modifier.padding(horizontal = t.pagePaddingX)) {
                    EmptyLine("Nothing here yet.")
                }
            }
        } else if (state.settings.viewMode == ViewMode.CARD) {
            val chunked = tracks.chunked(cols)
            items(
                items = chunked,
                key = { row -> row.joinToString("|") { it.id } },
                contentType = { "card_row" },
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = t.pagePaddingX, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { track ->
                        SongCard(
                            track = track,
                            selecting = state.selecting,
                            selected = track.id in state.selected,
                            artRevision = state.artRevision,
                            onPlay = { vm.playIds(ids, track.id) },
                            onLongPress = { vm.toggleSelect(track.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(cols - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(
                items = tracks,
                key = { it.id },
                contentType = { "track_row" },
            ) { track ->
                Box(modifier = Modifier.padding(horizontal = t.pagePaddingX)) {
                    TrackRow(
                        track = track,
                        isCurrent = state.playback.trackId == track.id,
                        isPlaying = state.playback.playing,
                        selecting = state.selecting,
                        selected = track.id in state.selected,
                        artRevision = state.artRevision,
                        onPlay = { vm.playIds(ids, track.id) },
                        onLongPress = { vm.toggleSelect(track.id) },
                        onMenu = { vm.setSheet(MusicSheet.TrackMenu(track.id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModePill(label: String, active: Boolean, onClick: () -> Unit) {
    val t = Velour.tokens
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) t.surface2 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (active) t.fg else t.muted,
        )
    }
}

@Composable
private fun AlbumsView(
    albums: List<AlbumGroup>,
    state: VelourUiState,
    vm: VelourViewModel,
    listState: LazyListState,
    onPickFiles: () -> Unit,
) {
    val t = Velour.tokens
    val cols = state.settings.gridColumns
    val rows = remember(albums, cols) { albums.chunked(cols) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomOverlayPadding.current),
    ) {
        item(key = "header") {
            LibraryHeader("Albums", showBack = true, vm::back, onPickFiles, { vm.setSheet(MusicSheet.Sort) }) {
                vm.open(Screen.SettingsHome)
            }
        }
        if (albums.isEmpty()) {
            item(key = "empty") { Box(Modifier.padding(horizontal = t.pagePaddingX)) { EmptyLine("No albums yet.") } }
        } else {
            items(
                items = rows,
                key = { row -> row.joinToString("|") { "${it.album}\u0000${it.artist}" } },
                contentType = { "album_row" },
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = t.pagePaddingX, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { album ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(t.artRadius))
                                .clickable { vm.open(Screen.Album(album.album, album.artist)) },
                        ) {
                            ArtImage(
                                path = album.tracks.firstOrNull()?.artPath,
                                title = album.album,
                                revision = state.artRevision,
                                targetSizePx = 384,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(album.album, style = MaterialTheme.typography.labelLarge, color = t.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(album.artist, style = MaterialTheme.typography.labelMedium, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ArtistsView(
    artists: List<ArtistGroup>,
    state: VelourUiState,
    vm: VelourViewModel,
    listState: LazyListState,
    onPickFiles: () -> Unit,
) {
    val t = Velour.tokens

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomOverlayPadding.current),
    ) {
        item(key = "header") {
            LibraryHeader("Artists", showBack = true, vm::back, onPickFiles, { vm.setSheet(MusicSheet.Sort) }) {
                vm.open(Screen.SettingsHome)
            }
        }
        if (artists.isEmpty()) {
            item(key = "empty") { Box(Modifier.padding(horizontal = t.pagePaddingX)) { EmptyLine("No artists yet.") } }
        } else {
            items(
                items = artists,
                key = { it.artist },
                contentType = { "artist_row" },
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = t.rowMinHeight)
                        .clickable { vm.open(Screen.Artist(item.artist)) }
                        .padding(horizontal = t.pagePaddingX, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtImage(
                        path = item.tracks.firstOrNull()?.artPath,
                        title = item.artist,
                        revision = state.artRevision,
                        targetSizePx = 192,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(item.artist, style = MaterialTheme.typography.bodyLarge, color = t.fg)
                        Text("${item.tracks.size} songs", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldersView(
    folders: List<FolderGroup>,
    vm: VelourViewModel,
    listState: LazyListState,
    onPickFiles: () -> Unit,
) {
    val t = Velour.tokens

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomOverlayPadding.current),
    ) {
        item(key = "header") {
            LibraryHeader("Folders", showBack = true, vm::back, onPickFiles, { vm.setSheet(MusicSheet.Sort) }) {
                vm.open(Screen.SettingsHome)
            }
        }
        item(key = "browse_storage") {
            Box(modifier = Modifier.padding(horizontal = t.pagePaddingX, vertical = 6.dp)) {
                OutlinedButton(
                    onClick = { vm.open(Screen.FileBrowser(null)) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Browse device storage", color = t.accent)
                }
            }
        }
        if (folders.isEmpty()) {
            item(key = "empty") { Box(Modifier.padding(horizontal = t.pagePaddingX)) { EmptyLine("No library folders yet.") } }
        } else {
            items(
                items = folders,
                key = { it.folder },
                contentType = { "folder_row" },
            ) { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable { vm.open(Screen.Folder(folder.folder)) }
                        .padding(horizontal = t.pagePaddingX, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(folder.folder, style = MaterialTheme.typography.bodyLarge, color = t.fg)
                    Text("${folder.tracks.size}", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                }
            }
        }
    }
}

@Composable
private fun PlaylistsView(
    state: VelourUiState,
    vm: VelourViewModel,
    listState: LazyListState,
    onPickFiles: () -> Unit,
    onImportPlaylist: () -> Unit,
) {
    val t = Velour.tokens
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomOverlayPadding.current),
    ) {
        item(key = "header") {
            LibraryHeader("Playlists", showBack = true, vm::back, onPickFiles, { vm.setSheet(MusicSheet.Sort) }) {
                vm.open(Screen.SettingsHome)
            }
        }
        item(key = "actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.pagePaddingX - 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { vm.setSheet(MusicSheet.NewPlaylist(emptyList())) },
                    modifier = Modifier.testTag("playlists_new_button"),
                ) {
                    Text("New playlist", color = t.accent)
                }
                TextButton(
                    onClick = onImportPlaylist,
                    modifier = Modifier.testTag("playlists_import_m3u_button"),
                ) {
                    Text(stringResource(R.string.import_m3u), color = t.muted)
                }
            }
        }
        if (state.playlists.isEmpty()) {
            item(key = "empty") {
                Box(Modifier.padding(horizontal = t.pagePaddingX)) {
                    EmptyLine("Create one from the queue, or import an M3U8 playlist.")
                }
            }
        } else {
            items(
                items = state.playlists,
                key = { it.id },
                contentType = { "playlist_row" },
            ) { p ->
                val first = p.trackIds.firstOrNull()?.let { state.trackById[it] }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable { vm.open(Screen.PlaylistDetail(p.id)) }
                        .padding(horizontal = t.pagePaddingX, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtImage(
                        path = first?.artPath,
                        title = p.name,
                        revision = state.artRevision,
                        targetSizePx = 192,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(p.name, style = MaterialTheme.typography.bodyLarge, color = t.fg)
                        Text("${p.trackIds.size} songs", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailView(
    id: String,
    state: VelourUiState,
    vm: VelourViewModel,
    onPickFiles: () -> Unit,
    onExportPlaylist: (String, String) -> Unit,
) {
    val t = Velour.tokens
    val playlist = state.playlists.firstOrNull { it.id == id }
    if (playlist == null) {
        Column(modifier = Modifier.padding(t.pagePaddingX)) {
            Spacer(Modifier.height(32.dp))
            EmptyLine("That playlist is gone.")
            TextButton(onClick = vm::back) { Text("Back", color = t.accent) }
        }
        return
    }

    var nameInput by remember(playlist.id, playlist.name) { mutableStateOf(playlist.name) }
    val rows = remember(playlist.trackIds, state.trackById) {
        playlist.trackIds.mapNotNull { tid -> state.trackById[tid] }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp + LocalBottomOverlayPadding.current)) {
        item(key = "header") {
            LibraryHeader(playlist.name, showBack = true, vm::back, onPickFiles, { vm.setSheet(MusicSheet.Sort) }) {
                vm.open(Screen.SettingsHome)
            }
        }
        item(key = "meta") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.pagePaddingX),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    placeholder = { Text("Playlist name") },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = t.accent,
                        unfocusedBorderColor = t.line,
                        focusedContainerColor = t.surface,
                        unfocusedContainerColor = t.surface,
                        focusedTextColor = t.fg,
                        unfocusedTextColor = t.fg,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { vm.renamePlaylist(playlist.id, nameInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = t.surface2, contentColor = t.fg),
                    shape = CircleShape,
                ) {
                    Text("Rename")
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .padding(horizontal = t.pagePaddingX - 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    enabled = rows.isNotEmpty(),
                    onClick = { vm.playIds(rows.map { it.id }, rows.first().id) },
                ) {
                    Text("Play", color = if (rows.isNotEmpty()) t.accent else t.faint)
                }
                TextButton(
                    enabled = rows.isNotEmpty(),
                    onClick = { onExportPlaylist(playlist.id, playlist.name) },
                    modifier = Modifier.testTag("playlist_export_m3u_button"),
                ) {
                    Text(stringResource(R.string.export_m3u), color = if (rows.isNotEmpty()) t.muted else t.faint)
                }
                TextButton(
                    onClick = {
                        vm.ask(
                            title = "Delete ${playlist.name}?",
                            body = "Songs stay in your library.",
                            confirm = "Delete",
                            danger = true,
                            run = { vm.deletePlaylist(playlist.id) },
                        )
                    },
                ) {
                    Text("Delete", color = t.danger)
                }
            }
        }
        if (rows.isEmpty()) {
            item(key = "empty") { Box(Modifier.padding(horizontal = t.pagePaddingX)) { EmptyLine("This playlist is empty.") } }
        } else {
            itemsIndexed(
                items = rows,
                key = { idx, tr -> "${tr.id}-$idx" },
                contentType = { _, _ -> "playlist_track_row" },
            ) { index, track ->
                Box(Modifier.padding(horizontal = t.pagePaddingX)) {
                    TrackRow(
                        track = track,
                        isCurrent = state.playback.trackId == track.id,
                        isPlaying = state.playback.playing,
                        selecting = state.selecting,
                        selected = track.id in state.selected,
                        artRevision = state.artRevision,
                        showMove = true,
                        onPlay = { vm.playIds(rows.map { it.id }, track.id) },
                        onLongPress = { vm.toggleSelect(track.id) },
                        onMenu = { vm.setSheet(MusicSheet.TrackMenu(track.id)) },
                        onMoveUp = { vm.moveInPlaylist(playlist.id, index, index - 1) },
                        onMoveDown = { vm.moveInPlaylist(playlist.id, index, index + 1) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchView(
    state: VelourUiState,
    vm: VelourViewModel,
    listState: LazyListState,
) {
    val t = Velour.tokens
    val results = state.searchResults

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.pagePaddingX,
            end = t.pagePaddingX,
            top = 20.dp,
            bottom = 28.dp + LocalBottomOverlayPadding.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("SEARCH", style = MaterialTheme.typography.labelSmall, color = t.muted)
                Spacer(Modifier.height(2.dp))
                Text("Find", style = MaterialTheme.typography.headlineLarge, color = t.fg)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_placeholder), color = t.faint) },
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.rememberSearch(state.query) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = t.accent,
                        unfocusedBorderColor = t.line,
                        focusedContainerColor = t.surface,
                        unfocusedContainerColor = t.surface,
                        focusedTextColor = t.fg,
                        unfocusedTextColor = t.fg,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input"),
                )
            }
        }

        if (state.query.isBlank()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                    if (state.searchHistory.isNotEmpty()) {
                        TextButton(onClick = vm::clearSearchHistory) {
                            Text("Clear", color = t.accent)
                        }
                    }
                }
                if (state.searchHistory.isEmpty()) {
                    EmptyLine("Searches you run will be remembered on this device.")
                } else {
                    state.searchHistory.forEach { term ->
                        Text(
                            text = term,
                            style = MaterialTheme.typography.bodyLarge,
                            color = t.fg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.setQuery(term) }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            }
        } else if (results.isEmpty) {
            item { EmptyLine("No matches for “${state.query.trim()}”.") }
        } else {
            if (results.tracks.isNotEmpty()) {
                item { Text("Songs", style = MaterialTheme.typography.bodyMedium, color = t.muted) }
                items(results.tracks, key = { "sr-t-${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = state.playback.trackId == track.id,
                        isPlaying = state.playback.playing,
                        selecting = state.selecting,
                        selected = track.id in state.selected,
                        artRevision = state.artRevision,
                        onPlay = {
                            vm.rememberSearch(state.query)
                            vm.playIds(results.tracks.map { it.id }, track.id)
                        },
                        onLongPress = { vm.toggleSelect(track.id) },
                        onMenu = { vm.setSheet(MusicSheet.TrackMenu(track.id)) },
                    )
                }
            }
            if (results.albums.isNotEmpty()) {
                item { Text("Albums", style = MaterialTheme.typography.bodyMedium, color = t.muted) }
                items(results.albums) { a ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.rememberSearch(state.query)
                                vm.open(Screen.Album(a.album, a.artist))
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        Text(a.album, style = MaterialTheme.typography.bodyLarge, color = t.fg)
                        Text(" · ${a.artist}", style = MaterialTheme.typography.bodyLarge, color = t.muted)
                    }
                }
            }
            if (results.artists.isNotEmpty()) {
                item { Text("Artists", style = MaterialTheme.typography.bodyMedium, color = t.muted) }
                items(results.artists) { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = t.fg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.rememberSearch(state.query)
                                vm.open(Screen.Artist(name))
                            }
                            .padding(vertical = 10.dp),
                    )
                }
            }
            if (results.playlists.isNotEmpty()) {
                item { Text("Playlists", style = MaterialTheme.typography.bodyMedium, color = t.muted) }
                items(results.playlists) { p ->
                    Text(
                        text = p.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = t.fg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.rememberSearch(state.query)
                                vm.open(Screen.PlaylistDetail(p.id))
                            }
                            .padding(vertical = 10.dp),
                    )
                }
            }
            if (results.folders.isNotEmpty()) {
                item { Text("Folders", style = MaterialTheme.typography.bodyMedium, color = t.muted) }
                items(results.folders) { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = t.fg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.rememberSearch(state.query)
                                vm.open(Screen.Folder(name))
                            }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }
    }
}
