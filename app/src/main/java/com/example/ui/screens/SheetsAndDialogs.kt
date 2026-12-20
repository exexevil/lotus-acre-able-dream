package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.MusicSheet
import com.example.data.SPEEDS
import com.example.data.Screen
import com.example.data.SortDir
import com.example.data.SortKey
import com.example.data.formatClock
import com.example.data.speedLabel
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.theme.Velour
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SheetsAndDialogsHost(
    state: VelourUiState,
    vm: VelourViewModel,
) {
    val t = Velour.tokens
    val sheet = state.sheet
    if (sheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { vm.setSheet(null) },
            sheetState = sheetState,
            containerColor = t.surface,
            contentColor = t.fg,
        ) {
            if (sheet is MusicSheet.Queue) {
                QueueSheetContent(
                    state = state,
                    vm = vm,
                    onClose = { vm.setSheet(null) },
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp)
                        .padding(bottom = 28.dp),
                ) {
                    val title = when (sheet) {
                        is MusicSheet.Queue -> "Queue"
                        is MusicSheet.Sort -> "Sort"
                        is MusicSheet.Speed -> "Speed"
                        is MusicSheet.Sleep -> "Sleep"
                        is MusicSheet.PickPlaylist -> "Add to playlist"
                        is MusicSheet.NewPlaylist -> "New playlist"
                        is MusicSheet.TrackMenu -> state.trackById[sheet.trackId]?.title ?: "Track"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = t.fg, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.setSheet(null) }) {
                            Text("Close", color = t.muted)
                        }
                    }

                    when (sheet) {
                        is MusicSheet.Queue -> Unit

                    is MusicSheet.Sort -> {
                        SortKey.entries.forEach { key ->
                            val active = state.settings.sort == key
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) t.surface2 else Color.Transparent)
                                    .clickable { vm.patchSettings { it.copy(sort = key) } }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text(key.label, color = if (active) t.accent else t.fg, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                vm.patchSettings {
                                    it.copy(sortDir = if (it.sortDir == SortDir.ASC) SortDir.DESC else SortDir.ASC)
                                }
                            },
                        ) {
                            Text(if (state.settings.sortDir == SortDir.ASC) "Ascending" else "Descending", color = t.accent)
                        }
                    }

                    is MusicSheet.Speed -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SPEEDS.forEach { sp ->
                                val active = state.playback.speed == sp
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) t.accent else t.surface2)
                                        .clickable {
                                            vm.engine.setSpeed(sp)
                                            vm.patchSettings { it.copy(speed = sp) }
                                            vm.setSheet(null)
                                        }
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                ) {
                                    Text(speedLabel(sp), color = if (active) t.accentInk else t.fg)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Pitch is preserved during speed changes.", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                    }

                    is MusicSheet.Sleep -> {
                        var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(state.sleepUntilMs) {
                            while (state.sleepUntilMs != null) {
                                nowMs = System.currentTimeMillis()
                                delay(1000L)
                            }
                        }
                        val until = state.sleepUntilMs
                        Text(
                            text = if (until != null) {
                                "Pauses in ${formatClock(((until - nowMs) / 1000.0).coerceAtLeast(0.0))}."
                            } else {
                                "Playback pauses when the timer ends."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = t.muted,
                        )
                        Spacer(Modifier.height(14.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(5, 15, 30, 45, 60).forEach { mins ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(t.surface2)
                                        .clickable { vm.setSleep(mins) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                ) {
                                    Text("$mins min", color = t.fg)
                                }
                            }
                            OutlinedButton(onClick = { vm.setSleep(null) }, shape = CircleShape) {
                                Text("Cancel timer", color = t.fg)
                            }
                        }
                    }

                    is MusicSheet.TrackMenu -> {
                        val track = state.trackById[sheet.trackId]
                        if (track != null) {
                            SheetAction("Play") { vm.playIds(listOf(track.id), track.id); vm.setSheet(null) }
                            SheetAction("Play next") { vm.engine.playNext(track.id); vm.notify("Will play next."); vm.setSheet(null) }
                            SheetAction("Add to queue") {
                                val added = vm.engine.enqueue(track.id)
                                vm.notify(if (added) "Added to queue." else "Already in the queue.")
                                vm.setSheet(null)
                            }
                            SheetAction("Add to playlist") { vm.setSheet(MusicSheet.PickPlaylist(listOf(track.id))) }
                            SheetAction(if (track.favorite) "Remove from favorites" else "Add to favorites") {
                                vm.toggleFavorite(track.id)
                                vm.setSheet(null)
                            }
                            SheetAction("Go to album") {
                                vm.setPlayerOpen(false)
                                vm.setSheet(null)
                                vm.open(Screen.Album(track.album, track.artist))
                            }
                            SheetAction("Go to artist") {
                                vm.setPlayerOpen(false)
                                vm.setSheet(null)
                                vm.open(Screen.Artist(track.artist))
                            }
                            val screen = state.screen
                            if (screen is Screen.PlaylistDetail) {
                                SheetAction("Remove from playlist") {
                                    vm.removeFromPlaylist(screen.id, track.id)
                                    vm.setSheet(null)
                                }
                            }
                            Text(
                                text = "${track.mime.ifBlank { "Audio" }} · ${formatClock(track.duration)} · ${track.folder}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.muted,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                            SheetAction("Remove from library", color = t.danger) {
                                vm.setSheet(null)
                                vm.ask(
                                    title = "Remove ${track.title}?",
                                    body = "It will leave this device's library.",
                                    confirm = "Remove",
                                    danger = true,
                                    run = { vm.removeTrack(track.id) },
                                )
                            }
                        }
                    }

                    is MusicSheet.PickPlaylist -> {
                        if (state.playlists.isEmpty()) {
                            Text("No playlists yet.", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                        } else {
                            state.playlists.forEach { p ->
                                SheetAction(p.name) { vm.addToPlaylist(p.id, sheet.trackIds) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = { vm.setSheet(MusicSheet.NewPlaylist(sheet.trackIds)) }) {
                            Text("New playlist", color = t.accent)
                        }
                    }

                    is MusicSheet.NewPlaylist -> {
                        var name by remember { mutableStateOf("") }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            singleLine = true,
                            label = { Text("Name") },
                            placeholder = { Text("Late hours") },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = t.accent,
                                unfocusedBorderColor = t.line,
                                focusedContainerColor = t.bg,
                                unfocusedContainerColor = t.bg,
                                focusedTextColor = t.fg,
                                unfocusedTextColor = t.fg,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { vm.createPlaylist(name, sheet.trackIds) },
                            colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                            shape = CircleShape,
                        ) {
                            Text("Save")
                        }
                    }
                    }
                }
            }
        }
    }

    val dialog = state.dialog
    if (dialog != null) {
        AlertDialog(
            onDismissRequest = { vm.setDialog(null) },
            containerColor = t.surface,
            titleContentColor = t.fg,
            textContentColor = t.muted,
            title = { Text(dialog.title, style = MaterialTheme.typography.titleLarge) },
            text = { Text(dialog.body, style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(onClick = { vm.setDialog(null) }) {
                    Text("Cancel", color = t.fg)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val action = dialog.run
                        vm.setDialog(null)
                        action()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (dialog.danger) t.danger else t.accent,
                        contentColor = if (dialog.danger) t.bg else t.accentInk,
                    ),
                    shape = CircleShape,
                ) {
                    Text(dialog.confirm)
                }
            },
        )
    }
}

@Composable
private fun SheetAction(label: String, color: Color = Velour.tokens.fg, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
    )
}
