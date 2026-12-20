package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DirectoryResult
import com.example.data.FileEntry
import com.example.data.FileKind
import com.example.data.FileRepository
import com.example.data.FileSort
import com.example.data.FileThumbCache
import com.example.ui.LocalBottomOverlayPadding
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.components.EmptyLine
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class ClipboardOp { COPY, MOVE }

private data class FileClipboard(
    val op: ClipboardOp,
    val paths: List<String>,
)

@Composable
fun FileBrowserScreen(
    initialPath: String?,
    state: VelourUiState,
    vm: VelourViewModel,
    onOpenAllFilesSettings: () -> Unit,
    onRequestMediaAudio: () -> Unit,
) {
    val context = LocalContext.current
    val t = Velour.tokens
    val scope = rememberCoroutineScope()
    val rootPath = remember { FileRepository.rootStoragePath() }
    val roots = remember { FileRepository.quickRoots() }

    var currentPath by remember(initialPath) {
        mutableStateOf(initialPath?.takeIf { File(it).exists() } ?: rootPath)
    }
    var entries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var restrictedReason by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reloadTick by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var sortKey by remember { mutableStateOf(FileSort.NAME) }
    var sortAsc by remember { mutableStateOf(true) }

    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelecting = selectedPaths.isNotEmpty()
    var clipboard by remember { mutableStateOf<FileClipboard?>(null) }

    var showNewFolder by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var infoTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileEntry>>(emptyList()) }

    val showHidden = state.settings.showHiddenFiles
    val showThumbs = state.settings.showFileThumbnails
    val perms = state.permissions

    val canGoUp = currentPath != rootPath && File(currentPath).parentFile != null

    // Handle Android back inside folder tree or selection mode before popping screen
    BackHandler(enabled = isSelecting || searchQuery.isNotBlank() || canGoUp) {
        when {
            isSelecting -> selectedPaths = emptySet()
            searchQuery.isNotBlank() -> searchQuery = ""
            canGoUp -> {
                val parent = File(currentPath).parentFile?.absolutePath ?: rootPath
                currentPath = if (parent.length < rootPath.length) rootPath else parent
            }
        }
    }

    LaunchedEffect(currentPath, showHidden, reloadTick, perms.allFilesGranted, perms.mediaAudioGranted) {
        if (searchQuery.isNotBlank()) return@LaunchedEffect
        loading = true
        when (val result = FileRepository.listDirectory(currentPath, showHidden, forceRefresh = reloadTick > 0)) {
            is DirectoryResult.Loaded -> {
                restrictedReason = null
                entries = result.entries
            }
            is DirectoryResult.Restricted -> {
                restrictedReason = result.reason
                entries = emptyList()
            }
        }
        loading = false
    }

    LaunchedEffect(searchQuery, currentPath, showHidden) {
        val q = searchQuery.trim()
        if (q.isEmpty()) return@LaunchedEffect
        delay(220L)
        loading = true
        entries = FileRepository.searchInDirectory(currentPath, q, showHidden)
        restrictedReason = null
        loading = false
    }

    val sortedEntries = remember(entries, sortKey, sortAsc) {
        FileRepository.sortEntries(entries, sortKey, sortAsc)
    }

    val folderLabel = remember(currentPath, rootPath) {
        if (currentPath == rootPath) "Internal storage" else File(currentPath).name.ifBlank { currentPath }
    }

    val relativePath = remember(currentPath, rootPath) {
        if (currentPath == rootPath) "/" else currentPath.removePrefix(rootPath).ifBlank { "/" }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = t.pagePaddingX)
                .padding(top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                VelourIconButton(
                    contentDescription = stringResource(R.string.cd_back),
                    onClick = {
                        if (canGoUp) {
                            val parent = File(currentPath).parentFile?.absolutePath ?: rootPath
                            currentPath = if (parent.length < rootPath.length) rootPath else parent
                        } else {
                            vm.back()
                        }
                    },
                    modifier = Modifier.testTag("file_browser_back"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folderLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        color = t.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = relativePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = t.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                VelourIconButton(
                    contentDescription = "New folder",
                    onClick = { showNewFolder = true },
                    modifier = Modifier.testTag("file_browser_new_folder"),
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(21.dp))
                }
                VelourIconButton(
                    contentDescription = "Refresh",
                    onClick = { reloadTick += 1 },
                    modifier = Modifier.testTag("file_browser_refresh"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(21.dp))
                }
            }
        }

        // Quick roots row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = t.pagePaddingX, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            roots.forEach { (label, path) ->
                val active = currentPath == path
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) t.accent else t.surface2)
                        .clickable {
                            searchQuery = ""
                            selectedPaths = emptySet()
                            currentPath = path
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) t.accentInk else t.muted,
                    )
                }
            }
        }

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            placeholder = { Text("Search in $folderLabel", color = t.faint) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = t.muted, modifier = Modifier.size(19.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    VelourIconButton(contentDescription = "Clear search", onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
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
                .padding(horizontal = t.pagePaddingX, vertical = 6.dp)
                .testTag("file_browser_search"),
        )

        // Sort & hidden toggle bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = t.pagePaddingX, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FileSort.entries.forEach { key ->
                    val active = sortKey == key
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) t.surface2 else Color.Transparent)
                            .border(1.dp, if (active) t.accent.copy(alpha = 0.6f) else t.line, CircleShape)
                            .clickable {
                                if (active) sortAsc = !sortAsc else {
                                    sortKey = key
                                    sortAsc = key == FileSort.NAME
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                key.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) t.accent else t.muted,
                            )
                            if (active) {
                                Icon(
                                    if (sortAsc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                    contentDescription = if (sortAsc) "Ascending" else "Descending",
                                    tint = t.accent,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }
            TextButton(onClick = { vm.patchSettings { it.copy(showHiddenFiles = !it.showHiddenFiles) } }) {
                Text(if (showHidden) "Hide dots" else "Show dots", style = MaterialTheme.typography.labelMedium, color = t.muted)
            }
        }

        // Clipboard bar for Copy / Move
        clipboard?.let { clip ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.pagePaddingX, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.surface2)
                    .border(1.dp, t.accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${if (clip.op == ClipboardOp.COPY) "Copy" else "Move"} ${clip.paths.size} item(s)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = t.fg,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { clipboard = null }) {
                        Text("Cancel", color = t.muted)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val res = if (clip.op == ClipboardOp.COPY) {
                                    FileRepository.copyEntries(clip.paths, currentPath)
                                } else {
                                    FileRepository.moveEntries(clip.paths, currentPath)
                                }
                                res.onSuccess { n ->
                                    vm.notify("${if (clip.op == ClipboardOp.COPY) "Copied" else "Moved"} $n item(s).")
                                    clipboard = null
                                    reloadTick += 1
                                }.onFailure { err ->
                                    vm.notify(err.message ?: "Operation failed.")
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Paste here")
                    }
                }
            }
        }

        // Multi-select action bar
        if (isSelecting) {
            val selectedEntries = sortedEntries.filter { it.path in selectedPaths }
            val audioFiles = selectedEntries.filter { it.kind == FileKind.AUDIO }.map { File(it.path) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.pagePaddingX, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.surface2)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "${selectedPaths.size} selected",
                    style = MaterialTheme.typography.labelLarge,
                    color = t.fg,
                    modifier = Modifier.padding(start = 6.dp),
                )
                Row {
                    if (audioFiles.isNotEmpty()) {
                        VelourIconButton("Import audio", onClick = {
                            vm.importAudioFiles(audioFiles, folderLabel)
                            selectedPaths = emptySet()
                        }) {
                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = t.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    VelourIconButton("Copy", onClick = {
                        clipboard = FileClipboard(ClipboardOp.COPY, selectedPaths.toList())
                        selectedPaths = emptySet()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(19.dp))
                    }
                    VelourIconButton("Move", onClick = {
                        clipboard = FileClipboard(ClipboardOp.MOVE, selectedPaths.toList())
                        selectedPaths = emptySet()
                    }) {
                        Icon(Icons.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    VelourIconButton("Delete", onClick = {
                        deleteTargets = selectedEntries
                    }) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = t.danger, modifier = Modifier.size(20.dp))
                    }
                    VelourIconButton("Cancel selection", onClick = { selectedPaths = emptySet() }) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Main directory list
        when {
            restrictedReason != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(t.pagePaddingX),
                ) {
                    val shape = RoundedCornerShape(t.cardRadius)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(t.panelColor)
                            .border(1.dp, t.panelBorder, shape)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = t.accent, modifier = Modifier.size(22.dp))
                            Text("Folder access needed", style = MaterialTheme.typography.titleMedium, color = t.fg)
                        }
                        Text(restrictedReason.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = t.muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (perms.allFilesSpecialAccess && !perms.allFilesGranted) {
                                Button(
                                    onClick = onOpenAllFilesSettings,
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                                    shape = CircleShape,
                                ) {
                                    Text("Allow all files")
                                }
                            } else if (!perms.mediaAudioGranted) {
                                Button(
                                    onClick = onRequestMediaAudio,
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                                    shape = CircleShape,
                                ) {
                                    Text("Grant audio access")
                                }
                            }
                            if (canGoUp) {
                                OutlinedButton(
                                    onClick = {
                                        currentPath = File(currentPath).parentFile?.absolutePath ?: rootPath
                                    },
                                    shape = CircleShape,
                                ) {
                                    Text("Go back", color = t.fg)
                                }
                            }
                        }
                    }
                }
            }

            loading && sortedEntries.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading folder…", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                }
            }

            sortedEntries.isEmpty() -> {
                Box(modifier = Modifier.padding(t.pagePaddingX)) {
                    EmptyLine(if (searchQuery.isNotBlank()) "No files match “${searchQuery.trim()}”." else "This folder is empty.")
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = t.pagePaddingX, end = t.pagePaddingX, top = 4.dp, bottom = 24.dp + LocalBottomOverlayPadding.current),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(sortedEntries, key = { it.path }) { entry ->
                        FileBrowserRow(
                            entry = entry,
                            showThumbnail = showThumbs,
                            selected = entry.path in selectedPaths,
                            selecting = isSelecting,
                            onClick = {
                                if (isSelecting) {
                                    selectedPaths = if (entry.path in selectedPaths) {
                                        selectedPaths - entry.path
                                    } else {
                                        selectedPaths + entry.path
                                    }
                                } else if (entry.isDirectory) {
                                    searchQuery = ""
                                    currentPath = entry.path
                                } else if (entry.kind == FileKind.AUDIO) {
                                    vm.importAndPlayFile(File(entry.path), folderLabel)
                                } else {
                                    if (!FileRepository.openWithSystem(context, entry.path)) {
                                        vm.notify("No app found to open this file.")
                                    }
                                }
                            },
                            onLongClick = {
                                selectedPaths = if (entry.path in selectedPaths) {
                                    selectedPaths - entry.path
                                } else {
                                    selectedPaths + entry.path
                                }
                            },
                            onAction = { action ->
                                when (action) {
                                    RowAction.OPEN -> {
                                        if (entry.isDirectory) {
                                            searchQuery = ""
                                            currentPath = entry.path
                                        } else if (!FileRepository.openWithSystem(context, entry.path)) {
                                            vm.notify("No app found to open this file.")
                                        }
                                    }
                                    RowAction.IMPORT -> {
                                        if (entry.isDirectory) {
                                            vm.scanDeviceFolder(entry.path)
                                        } else {
                                            vm.importAudioFiles(listOf(File(entry.path)), folderLabel)
                                        }
                                    }
                                    RowAction.RENAME -> renameTarget = entry
                                    RowAction.COPY -> clipboard = FileClipboard(ClipboardOp.COPY, listOf(entry.path))
                                    RowAction.MOVE -> clipboard = FileClipboard(ClipboardOp.MOVE, listOf(entry.path))
                                    RowAction.INFO -> infoTarget = entry
                                    RowAction.DELETE -> deleteTargets = listOf(entry)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showNewFolder) {
        TextInputDialog(
            title = "New folder",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { showNewFolder = false },
            onConfirm = { name ->
                showNewFolder = false
                scope.launch {
                    FileRepository.createFolder(currentPath, name)
                        .onSuccess {
                            vm.notify("Folder created.")
                            reloadTick += 1
                        }
                        .onFailure { vm.notify(it.message ?: "Couldn't create folder.") }
                }
            },
        )
    }

    renameTarget?.let { entry ->
        TextInputDialog(
            title = "Rename",
            initial = entry.name,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                scope.launch {
                    FileRepository.renameEntry(entry.path, newName)
                        .onSuccess {
                            vm.notify("Renamed.")
                            reloadTick += 1
                        }
                        .onFailure { vm.notify(it.message ?: "Couldn't rename item.") }
                }
            },
        )
    }

    infoTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            containerColor = t.surface,
            titleContentColor = t.fg,
            textContentColor = t.muted,
            title = { Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoLine("Type", if (entry.isDirectory) "Folder" else entry.extension.uppercase().ifBlank { "File" })
                    InfoLine(
                        "Size",
                        if (entry.isDirectory) "${entry.childCount} item(s)" else FileRepository.formatBytes(entry.sizeBytes),
                    )
                    InfoLine("Modified", FileRepository.formatDate(entry.lastModified))
                    InfoLine("Location", entry.path)
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) {
                    Text("Close", color = t.accent)
                }
            },
        )
    }

    if (deleteTargets.isNotEmpty()) {
        val count = deleteTargets.size
        AlertDialog(
            onDismissRequest = { deleteTargets = emptyList() },
            containerColor = t.surface,
            titleContentColor = t.fg,
            textContentColor = t.muted,
            title = { Text(if (count == 1) "Delete ${deleteTargets.first().name}?" else "Delete $count items?") },
            text = { Text("This permanently deletes the selected item(s) from device storage.") },
            dismissButton = {
                TextButton(onClick = { deleteTargets = emptyList() }) {
                    Text("Cancel", color = t.muted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val paths = deleteTargets.map { it.path }
                    deleteTargets = emptyList()
                    selectedPaths = emptySet()
                    scope.launch {
                        FileRepository.deleteEntries(paths)
                            .onSuccess { n ->
                                vm.notify("Deleted $n item(s).")
                                reloadTick += 1
                            }
                            .onFailure { vm.notify(it.message ?: "Delete failed.") }
                    }
                }) {
                    Text("Delete", color = t.danger)
                }
            },
        )
    }
}

private enum class RowAction { OPEN, IMPORT, RENAME, COPY, MOVE, INFO, DELETE }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileBrowserRow(
    entry: FileEntry,
    showThumbnail: Boolean,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (RowAction) -> Unit,
) {
    val t = Velour.tokens
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }

    val supportsThumb = showThumbnail && (entry.kind == FileKind.AUDIO || entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO)
    var thumb by remember(entry.path, entry.lastModified, supportsThumb) {
        mutableStateOf<ImageBitmap?>(
            if (supportsThumb) FileThumbCache.getFromMemory(entry.path, entry.lastModified, 144) else null
        )
    }

    LaunchedEffect(entry.path, entry.lastModified, supportsThumb) {
        if (!supportsThumb || thumb != null) return@LaunchedEffect
        thumb = FileThumbCache.loadThumbnail(context, entry, 144)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) t.surface2 else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (entry.isDirectory) t.accent.copy(alpha = 0.14f) else t.surface2),
            contentAlignment = Alignment.Center,
        ) {
            val loaded = thumb
            when {
                selected -> Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = t.accent, modifier = Modifier.size(22.dp))
                loaded != null -> Image(
                    bitmap = loaded,
                    contentDescription = entry.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> Icon(
                    imageVector = when (entry.kind) {
                        FileKind.FOLDER -> Icons.Rounded.Folder
                        FileKind.AUDIO -> Icons.Rounded.AudioFile
                        FileKind.IMAGE -> Icons.Rounded.Image
                        FileKind.VIDEO -> Icons.Rounded.VideoFile
                        FileKind.DOCUMENT -> Icons.Rounded.Description
                        FileKind.ARCHIVE -> Icons.Rounded.Archive
                        FileKind.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
                    },
                    contentDescription = null,
                    tint = if (entry.kind == FileKind.FOLDER || entry.kind == FileKind.AUDIO) t.accent else t.muted,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyLarge,
                color = t.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = if (entry.isDirectory) {
                "${entry.childCount} item(s) · ${FileRepository.formatDate(entry.lastModified)}"
            } else {
                val extLabel = entry.extension.uppercase().takeIf { it.isNotBlank() }?.let { "$it · " } ?: ""
                "$extLabel${FileRepository.formatBytes(entry.sizeBytes)} · ${FileRepository.formatDate(entry.lastModified)}"
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium,
                color = t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!selecting) {
            Box {
                VelourIconButton(
                    contentDescription = "File options",
                    onClick = { menuOpen = true },
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = t.muted, modifier = Modifier.size(19.dp))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.background(t.surface),
                ) {
                    DropdownMenuItem(
                        text = { Text(if (entry.isDirectory) "Open folder" else "Open with app", color = t.fg) },
                        onClick = { menuOpen = false; onAction(RowAction.OPEN) },
                    )
                    if (entry.kind == FileKind.AUDIO || entry.isDirectory) {
                        DropdownMenuItem(
                            text = { Text(if (entry.isDirectory) "Scan audio into library" else "Import to library", color = t.accent) },
                            onClick = { menuOpen = false; onAction(RowAction.IMPORT) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Rename", color = t.fg) },
                        onClick = { menuOpen = false; onAction(RowAction.RENAME) },
                    )
                    DropdownMenuItem(
                        text = { Text("Copy", color = t.fg) },
                        onClick = { menuOpen = false; onAction(RowAction.COPY) },
                    )
                    DropdownMenuItem(
                        text = { Text("Move", color = t.fg) },
                        onClick = { menuOpen = false; onAction(RowAction.MOVE) },
                    )
                    DropdownMenuItem(
                        text = { Text("Details", color = t.fg) },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = t.muted, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onAction(RowAction.INFO) },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = t.danger) },
                        onClick = { menuOpen = false; onAction(RowAction.DELETE) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val t = Velour.tokens
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = t.faint)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = t.fg)
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val t = Velour.tokens
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = t.surface,
        titleContentColor = t.fg,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = t.accent,
                    unfocusedBorderColor = t.line,
                    focusedTextColor = t.fg,
                    unfocusedTextColor = t.fg,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = t.muted) }
        },
        confirmButton = {
            TextButton(
                enabled = text.trim().isNotEmpty(),
                onClick = { onConfirm(text.trim()) },
            ) {
                Text(confirmLabel, color = if (text.trim().isNotEmpty()) t.accent else t.faint)
            }
        },
    )
}
