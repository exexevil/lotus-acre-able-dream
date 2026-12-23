package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import android.content.Intent
import android.net.Uri
import android.os.Environment
import java.io.File
import com.example.data.FileRepository
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.permissions.PermissionManager
import com.example.data.Accent
import com.example.data.ArtworkSize
import com.example.data.ArtworkTransitionStyle
import com.example.data.DensityMode
import com.example.data.GestureSensitivity
import com.example.data.HomeSection
import com.example.data.LyricsHighlightStyle
import com.example.data.MiniStyle
import com.example.data.MotionIntensity
import com.example.data.NavId
import com.example.data.NavIndicator
import com.example.data.NavSpringStyle
import com.example.data.NavStyle
import com.example.data.PlayerBg
import com.example.data.PlayerBgPreset
import com.example.data.PlayerStyle
import com.example.data.ProgressStyle
import com.example.data.RepeatMode
import com.example.data.SPEEDS
import com.example.data.Screen
import com.example.data.SettingsPage
import com.example.data.SortDir
import com.example.data.SortKey
import com.example.data.SurfaceStyle
import com.example.data.SyncPhase
import com.example.data.TextScaleMode
import com.example.data.ThumbSize
import com.example.data.TransportStyle
import com.example.data.ViewMode
import com.example.data.groupFolders
import com.example.data.moveItem
import com.example.data.speedLabel
import com.example.playback.EqPresets
import com.example.ui.LocalBottomOverlayPadding
import com.example.ui.VelourUiState
import com.example.ui.VelourViewModel
import com.example.ui.components.PlayerLivePreview
import com.example.ui.theme.Velour
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsHomeView(vm: VelourViewModel) {
    val t = Velour.tokens
    val context = LocalContext.current
    val websiteUrl = stringResource(R.string.official_website_url)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.pagePaddingX,
            end = t.pagePaddingX,
            top = 20.dp,
            bottom = 36.dp + LocalBottomOverlayPadding.current,
        ),
    ) {
        item {
            SettingsBackLink(onBack = vm::back)
            Spacer(Modifier.height(8.dp))
            Text("Settings", style = MaterialTheme.typography.headlineLarge, color = t.fg)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = t.muted,
            )
            Spacer(Modifier.height(14.dp))
        }
        items(SettingsPage.entries, key = { it.key }) { page ->
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.open(Screen.SettingsDetail(page)) }
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(page.label, style = MaterialTheme.typography.bodyLarge, color = t.fg)
                        Text(page.detail, style = MaterialTheme.typography.bodyMedium, color = t.muted)
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = t.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                HorizontalDivider(color = t.line)
            }
        }
        item(key = "official_website") {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("official_website_row")
                        .clickable {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(websiteUrl))
                                context.startActivity(intent)
                            }
                        }
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.settings_official_website),
                            style = MaterialTheme.typography.bodyLarge,
                            color = t.accent,
                        )
                        Text(
                            stringResource(R.string.settings_official_website_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = t.muted,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.settings_official_website),
                        tint = t.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                HorizontalDivider(color = t.line)
            }
        }
    }
}

@Composable
fun SettingsDetailView(
    page: SettingsPage,
    state: VelourUiState,
    vm: VelourViewModel,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestMediaAudio: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val t = Velour.tokens
    val context = LocalContext.current
    val s = state.settings
    val perms = state.permissions
    LaunchedEffect(page) {
        if (page == SettingsPage.PERMISSIONS) vm.refreshPermissions()
        if (page == SettingsPage.STORAGE || page == SettingsPage.PERFORMANCE) vm.refreshThumbCacheSize()
    }
    val folders = remember(state.tracks) { groupFolders(state.tracks) }

    if (page == SettingsPage.PLAYER) {
        val currentTrack = state.playback.trackId?.let { state.trackById[it] }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val compactPreview = maxHeight < 680.dp
            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned compact header + live preview that stays visible while scrolling controls below
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(t.bg)
                        .padding(
                            start = t.pagePaddingX,
                            end = t.pagePaddingX,
                            top = 12.dp,
                            bottom = 12.dp,
                        ),
                ) {
                    SettingsBackLink(onBack = vm::back)
                    Spacer(Modifier.height(4.dp))
                    Text(page.label, style = MaterialTheme.typography.headlineMedium, color = t.fg)
                    Spacer(Modifier.height(10.dp))
                    PlayerLivePreview(
                        settings = s,
                        track = currentTrack,
                        isPlaying = state.playback.playing,
                        artRevision = state.artRevision,
                        compactHeight = compactPreview,
                    )
                }
                HorizontalDivider(color = t.line)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = t.pagePaddingX,
                        end = t.pagePaddingX,
                        top = 6.dp,
                        bottom = 36.dp + LocalBottomOverlayPadding.current,
                    ),
                ) {
                    item {
                        SettingGroupHeader("Layout & controls")
                        SettingChoiceRow(
                            label = "Style",
                            selected = s.playerStyle,
                            options = PlayerStyle.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(playerStyle = v) } },
                        )
                        SettingChoiceRow(
                            label = "Artwork size",
                            selected = s.artworkSize,
                            options = ArtworkSize.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(artworkSize = v) } },
                        )
                        SettingChoiceRow(
                            label = "Progress",
                            selected = s.progressStyle,
                            options = ProgressStyle.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(progressStyle = v) } },
                        )
                        SettingChoiceRow(
                            label = "Buttons",
                            selected = s.transportStyle,
                            options = TransportStyle.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(transportStyle = v) } },
                        )
                        SettingToggleRow("Shuffle button", checked = s.showShuffle) { v -> vm.patchSettings { it.copy(showShuffle = v) } }
                        SettingToggleRow("Repeat button", checked = s.showRepeat) { v -> vm.patchSettings { it.copy(showRepeat = v) } }
                        SettingToggleRow("Favorite button", checked = s.showFavorite) { v -> vm.patchSettings { it.copy(showFavorite = v) } }

                        SettingGroupHeader("Player background")
                        SettingChoiceRow(
                            label = "Style",
                            detail = "Customize the player backdrop without changing the global app theme.",
                            selected = s.playerBg,
                            options = PlayerBg.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(playerBg = v) } },
                        )
                        SettingChoiceRow(
                            label = "Color tone",
                            selected = s.playerBgPreset,
                            options = PlayerBgPreset.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(playerBgPreset = v) } },
                        )
                        SettingSliderRow(
                            label = "Background opacity",
                            detail = "${(s.playerBgOpacity * 100).roundToInt()}%",
                            value = s.playerBgOpacity,
                            range = 0.65f..1.0f,
                            onChange = { v -> vm.patchSettings { it.copy(playerBgOpacity = v) } },
                        )
                        SettingSliderRow(
                            label = "Gradient intensity",
                            detail = "${(s.playerGradientIntensity * 100).roundToInt()}%",
                            value = s.playerGradientIntensity,
                            range = 0f..1f,
                            onChange = { v -> vm.patchSettings { it.copy(playerGradientIntensity = v) } },
                        )
                        SettingSliderRow(
                            label = "Ambient lighting",
                            detail = "${(s.playerAmbientIntensity * 100).roundToInt()}%",
                            value = s.playerAmbientIntensity,
                            range = 0f..1f,
                            onChange = { v -> vm.patchSettings { it.copy(playerAmbientIntensity = v) } },
                        )

                        SettingGroupHeader("Full-screen gestures")
                        SettingToggleRow(
                            label = "Vertical volume gesture",
                            detail = "Swipe up or down over album artwork to adjust media volume.",
                            checked = s.playerVolumeGesture,
                            onToggle = { v -> vm.patchSettings { it.copy(playerVolumeGesture = v) } },
                        )
                        SettingToggleRow(
                            label = "Horizontal track swipe",
                            detail = "Swipe left for next track, right for previous on artwork.",
                            checked = s.playerSwipeTrack,
                            onToggle = { v -> vm.patchSettings { it.copy(playerSwipeTrack = v) } },
                        )
                        SettingToggleRow(
                            label = "Downward swipe to minimize",
                            detail = "Drag down from the header or upper artwork strip (70% or fast fling).",
                            checked = s.playerSwipeDownDismiss,
                            onToggle = { v -> vm.patchSettings { it.copy(playerSwipeDownDismiss = v) } },
                        )
                        SettingToggleRow(
                            label = "Double-tap artwork to play/pause",
                            checked = s.playerDoubleTapPlayPause,
                            onToggle = { v -> vm.patchSettings { it.copy(playerDoubleTapPlayPause = v) } },
                        )
                        SettingToggleRow(
                            label = "Long-press artwork for track menu",
                            checked = s.playerLongPressMenu,
                            onToggle = { v -> vm.patchSettings { it.copy(playerLongPressMenu = v) } },
                        )
                        SettingChoiceRow(
                            label = "Gesture sensitivity",
                            detail = "Adjusts swipe distance thresholds across player gestures.",
                            selected = s.gestureSensitivity,
                            options = GestureSensitivity.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(gestureSensitivity = v) } },
                        )
                        SettingToggleRow(
                            label = "Gesture haptics",
                            detail = "Subtle tactile ticks for volume steps, skips, and dismiss.",
                            checked = s.gestureHaptics,
                            onToggle = { v -> vm.patchSettings { it.copy(gestureHaptics = v) } },
                        )
                        SettingToggleRow(
                            label = "Show glass volume indicator",
                            checked = s.showVolumeIndicator,
                            onToggle = { v -> vm.patchSettings { it.copy(showVolumeIndicator = v) } },
                        )

                        SettingGroupHeader("Visual experience")
                        SettingToggleRow(
                            label = "Player motion",
                            detail = "Lightweight playback-aware glow and breath animation. No audio capture.",
                            checked = s.playerMotionEnabled,
                            onToggle = { v -> vm.patchSettings { it.copy(playerMotionEnabled = v) } },
                        )
                        SettingChoiceRow(
                            label = "Animation intensity",
                            selected = s.motionIntensity,
                            options = MotionIntensity.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(motionIntensity = v) } },
                        )
                        SettingToggleRow(
                            label = "Artwork ambient glow",
                            checked = s.artworkGlow,
                            onToggle = { v -> vm.patchSettings { it.copy(artworkGlow = v) } },
                        )
                        SettingChoiceRow(
                            label = "Artwork transition",
                            selected = s.artworkTransitionStyle,
                            options = ArtworkTransitionStyle.entries.map { it to it.label },
                            onSelect = { v -> vm.patchSettings { it.copy(artworkTransitionStyle = v) } },
                        )
                        SettingToggleRow(
                            label = "Gradient motion",
                            detail = "Pauses when paused, closed, or when reduce motion is active.",
                            checked = s.gradientAnim,
                            onToggle = { v -> vm.patchSettings { it.copy(gradientAnim = v) } },
                        )
                        SettingToggleRow("Ambient artwork tint", checked = s.ambient) { v -> vm.patchSettings { it.copy(ambient = v) } }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.pagePaddingX,
            end = t.pagePaddingX,
            top = 20.dp,
            bottom = 36.dp + LocalBottomOverlayPadding.current,
        ),
    ) {
        item {
            SettingsBackLink(onBack = vm::back)
            Spacer(Modifier.height(8.dp))
            Text(page.label, style = MaterialTheme.typography.headlineLarge, color = t.fg)
            Spacer(Modifier.height(12.dp))
        }

        item {
            when (page) {
                SettingsPage.APPEARANCE -> {
                    SettingChoiceRow(
                        label = "Surface",
                        detail = "Solid keeps more contrast. Translucent is the glass look.",
                        selected = s.surfaceStyle,
                        options = SurfaceStyle.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(surfaceStyle = v) } },
                    )
                    SettingSliderRow(
                        label = "Glass strength",
                        detail = "${(s.panel * 100).roundToInt()}%",
                        value = s.panel,
                        range = 0.45f..0.95f,
                        onChange = { v -> vm.patchSettings { it.copy(panel = v) } },
                    )
                    SettingChoiceRow(
                        label = "Accent",
                        selected = s.accent,
                        options = Accent.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(accent = v) } },
                    )
                    SettingToggleRow(
                        label = "Colors from artwork",
                        checked = s.dynamicColor,
                        onToggle = { v -> vm.patchSettings { it.copy(dynamicColor = v) } },
                    )
                    SettingSliderRow(
                        label = "Card corners",
                        detail = "${s.cardRadius}dp",
                        value = s.cardRadius.toFloat(),
                        range = 8f..28f,
                        onChange = { v -> vm.patchSettings { it.copy(cardRadius = v.roundToInt()) } },
                    )
                    SettingSliderRow(
                        label = "Artwork corners",
                        detail = "${s.artRadius}dp",
                        value = s.artRadius.toFloat(),
                        range = 0f..28f,
                        onChange = { v -> vm.patchSettings { it.copy(artRadius = v.roundToInt()) } },
                    )
                    SettingChoiceRow(
                        label = "Text size",
                        selected = s.textScale,
                        options = TextScaleMode.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(textScale = v) } },
                    )
                    SettingChoiceRow(
                        label = "Spacing",
                        selected = s.density,
                        options = DensityMode.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(density = v) } },
                    )
                }

                SettingsPage.SYNC -> {
                    val sync = state.syncStatus
                    val isScanning = sync.phase == SyncPhase.SCANNING
                    val canSync = perms.mediaAudioGranted || perms.allFilesGranted
                    val shape = RoundedCornerShape(t.cardRadius)
                    val lastSyncLabel = remember(sync.lastSyncAt) {
                        if (sync.lastSyncAt <= 0L) "Never"
                        else SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(sync.lastSyncAt))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(t.surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when (sync.phase) {
                                    SyncPhase.SCANNING -> "Syncing…"
                                    SyncPhase.ERROR -> "Sync error"
                                    SyncPhase.NO_PERMISSION -> "Permission needed"
                                    else -> "Library sync"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = t.fg,
                            )
                            Text(
                                text = lastSyncLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = t.muted,
                            )
                        }
                        Text(sync.message, style = MaterialTheme.typography.bodyMedium, color = t.muted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SyncStatItem("Found", sync.totalDiscovered.toString())
                            SyncStatItem("Added", "+${sync.added}")
                            SyncStatItem("Updated", sync.updated.toString())
                            SyncStatItem("Missing", sync.missing.toString())
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canSync) {
                                Button(
                                    enabled = !isScanning,
                                    onClick = { vm.syncLibrary(forceFull = false, silent = false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                                    shape = CircleShape,
                                ) {
                                    Text(if (isScanning) "Syncing…" else "Sync now")
                                }
                                OutlinedButton(
                                    enabled = !isScanning,
                                    onClick = { vm.syncLibrary(forceFull = true, silent = false) },
                                    shape = CircleShape,
                                ) {
                                    Text("Full rescan", color = t.fg)
                                }
                            } else {
                                Button(
                                    onClick = { vm.open(Screen.SettingsDetail(SettingsPage.PERMISSIONS)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                                    shape = CircleShape,
                                ) {
                                    Text("Grant audio access")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    SettingToggleRow(
                        label = "Automatic music sync",
                        detail = "Keep your library updated without copying audio files.",
                        checked = s.autoSyncEnabled,
                        onToggle = { v -> vm.patchSettings { it.copy(autoSyncEnabled = v) } },
                    )
                    SettingToggleRow(
                        label = "Sync on launch",
                        detail = "Run a fast incremental MediaStore check when opening the app.",
                        checked = s.syncOnLaunch,
                        onToggle = { v -> vm.patchSettings { it.copy(syncOnLaunch = v) } },
                    )
                    SettingToggleRow(
                        label = "Sync on resume",
                        detail = "Check for new or renamed tracks when returning to the app.",
                        checked = s.syncOnResume,
                        onToggle = { v -> vm.patchSettings { it.copy(syncOnResume = v) } },
                    )
                    SettingToggleRow(
                        label = "Watch device media changes",
                        detail = "Use a debounced MediaStore observer for live library updates.",
                        checked = s.syncMediaObserver,
                        onToggle = { v -> vm.patchSettings { it.copy(syncMediaObserver = v) } },
                    )

                    val rootDir = remember { Environment.getExternalStorageDirectory().absolutePath }
                    val quickDirs = remember(rootDir) {
                        listOf(
                            "Music" to "$rootDir/${Environment.DIRECTORY_MUSIC}",
                            "Download" to "$rootDir/${Environment.DIRECTORY_DOWNLOADS}",
                            "Documents" to "$rootDir/${Environment.DIRECTORY_DOCUMENTS}",
                            "Audio" to "$rootDir/Audio",
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Sync folders", style = MaterialTheme.typography.bodyLarge, color = t.fg)
                        if (s.syncFolders.isNotEmpty()) {
                            TextButton(onClick = vm::clearSyncFolders) {
                                Text("All folders", color = t.accent)
                            }
                        }
                    }
                    Text(
                        text = if (s.syncFolders.isEmpty()) "Scanning all accessible audio folders."
                        else "Limiting scans to ${s.syncFolders.size} selected folder(s).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.muted,
                    )
                    Spacer(Modifier.height(8.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        quickDirs.forEach { (label, fullPath) ->
                            val clean = fullPath.trimEnd('/')
                            val active = clean in s.syncFolders
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) t.accent else t.surface2)
                                    .clickable { vm.toggleSyncFolder(clean) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = if (active) t.accentInk else t.muted)
                            }
                        }
                    }
                }

                SettingsPage.EQUALIZER -> {
                    val eq = state.eqConfig
                    val caps = state.eqCapabilities
                    val presetName = EqPresets.byKey(eq.presetKey)?.label
                        ?: eq.customPresets.firstOrNull { it.id == eq.presetKey }?.name
                        ?: "Custom"
                    val shape = RoundedCornerShape(t.cardRadius)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(t.surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Hardware Equalizer", style = MaterialTheme.typography.titleMedium, color = t.fg)
                        Text(
                            text = if (caps.eqSupported) "${caps.bandCount}-band DSP ready · Preset: $presetName"
                            else "Preset: $presetName · Plays live once a track starts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = t.muted,
                        )
                        Button(
                            onClick = { vm.open(Screen.Equalizer) },
                            colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                            shape = CircleShape,
                        ) {
                            Text("Open equalizer studio")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingToggleRow(
                        label = "Enable equalizer",
                        detail = "Applies bands, Bass Boost, Virtualizer, and Loudness to playback.",
                        checked = eq.enabled,
                        onToggle = { enabled -> vm.updateEqConfig { it.copy(enabled = enabled) } },
                    )
                    SettingChoiceRow(
                        label = "Quick preset",
                        selected = eq.presetKey,
                        options = EqPresets.BUILT_IN.map { it.key to it.label },
                        onSelect = { key -> vm.applyBuiltInEqPreset(key) },
                    )
                }

                SettingsPage.LYRICS -> {
                    SettingToggleRow(
                        label = "Auto-detect local lyrics",
                        detail = "Checks linked files, sidecar .lrc, common lyrics folders, and embedded ID3 tags.",
                        checked = s.lyricsAutoDetect,
                        onToggle = { v -> vm.patchSettings { it.copy(lyricsAutoDetect = v) } },
                    )
                    SettingToggleRow(
                        label = "Auto-scroll synced lyrics",
                        detail = "Keeps the active lyric centered while pausing during manual scrolling.",
                        checked = s.lyricsAutoScroll,
                        onToggle = { v -> vm.patchSettings { it.copy(lyricsAutoScroll = v) } },
                    )
                    SettingSliderRow(
                        label = "Lyrics font size",
                        detail = "${s.lyricsFontSize} sp",
                        value = s.lyricsFontSize.toFloat(),
                        range = 14f..28f,
                        onChange = { v -> vm.patchSettings { it.copy(lyricsFontSize = v.roundToInt()) } },
                    )
                    SettingChoiceRow(
                        label = "Highlight style",
                        selected = s.lyricsHighlightStyle,
                        options = LyricsHighlightStyle.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(lyricsHighlightStyle = v) } },
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { vm.open(Screen.Lyrics) },
                        shape = CircleShape,
                    ) {
                        Text("Open lyrics view", color = t.fg)
                    }
                }

                SettingsPage.PERMISSIONS -> {
                    Text(
                        "Permissions update automatically when you return from Android Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.muted,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    val notifDetail = when {
                        !perms.appNotificationsEnabled ->
                            "App notifications are turned off in Android Settings. Re-enable them to show track info and lock-screen playback controls."
                        perms.playbackChannelBlocked ->
                            "The 'Playback controls' notification channel is blocked. Open Channel Settings to restore lock-screen and shade controls."
                        perms.notificationsRuntimeRequired && !perms.notificationsGranted ->
                            "Notification permission is off, though Android 13+ still allows active media playback controls. Grant permission for full reliability."
                        else ->
                            "Shows the current track, album art, and play/pause/next/previous controls on the lock screen and notification shade."
                    }
                    PermissionCardRow(
                        title = "Notification Access",
                        description = notifDetail,
                        granted = perms.notificationsGranted,
                        primaryLabel = when {
                            perms.playbackChannelBlocked || !perms.appNotificationsEnabled -> "Channel settings"
                            perms.notificationsRuntimeRequired -> "Enable"
                            else -> "Settings"
                        },
                        onPrimary = {
                            when {
                                perms.playbackChannelBlocked -> PermissionManager.openPlaybackChannelSettings(context)
                                !perms.appNotificationsEnabled -> onOpenNotificationSettings()
                                perms.notificationsRuntimeRequired -> onRequestNotifications()
                                else -> onOpenNotificationSettings()
                            }
                        },
                        onOpenSettings = {
                            if (perms.playbackChannelExists) PermissionManager.openPlaybackChannelSettings(context)
                            else onOpenNotificationSettings()
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    PermissionCardRow(
                        title = "Manage All Files Access",
                        description = "Special access allowing Whisper's built-in file manager to browse, organize, copy, move, and delete files across shared storage.",
                        granted = perms.allFilesGranted,
                        primaryLabel = if (perms.allFilesGranted) "Manage" else "Allow access",
                        onPrimary = onOpenAllFilesSettings,
                        onOpenSettings = onOpenAllFilesSettings,
                    )
                    Spacer(Modifier.height(10.dp))
                    PermissionCardRow(
                        title = "Music Library Access",
                        description = "Allows scanning audio folders directly from your device without picking files one by one.",
                        granted = perms.mediaAudioGranted,
                        primaryLabel = if (perms.mediaAudioGranted) "Granted" else "Grant access",
                        onPrimary = onRequestMediaAudio,
                        onOpenSettings = onOpenAppSettings,
                    )
                }

                SettingsPage.STORAGE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { vm.open(Screen.FileBrowser(null)) },
                            colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                            shape = CircleShape,
                        ) { Text("Open file browser") }
                        OutlinedButton(
                            onClick = {
                                val musicDir = File(Environment.getExternalStorageDirectory(), Environment.DIRECTORY_MUSIC)
                                vm.scanDeviceFolder(musicDir.absolutePath)
                            },
                            shape = CircleShape,
                        ) { Text("Scan Music", color = t.fg) }
                    }
                    SettingToggleRow(
                        label = "Show file thumbnails",
                        detail = "Embedded album art, image previews, and video frames with disk caching.",
                        checked = s.showFileThumbnails,
                        onToggle = { v -> vm.patchSettings { it.copy(showFileThumbnails = v) } },
                    )
                    SettingToggleRow(
                        label = "Show hidden files",
                        detail = "Display files and folders starting with a dot (.).",
                        checked = s.showHiddenFiles,
                        onToggle = { v -> vm.patchSettings { it.copy(showHiddenFiles = v) } },
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Thumbnail cache: ${FileRepository.formatBytes(state.thumbCacheBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.muted,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = vm::clearThumbnailCache,
                        shape = CircleShape,
                    ) {
                        Text("Clear thumbnail cache", color = t.fg)
                    }
                }

                SettingsPage.HOME -> {
                    Text(
                        "Show, hide, and reorder home sections.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.muted,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    HomeSection.entries.forEach { item ->
                        val on = item in s.homeSections
                        val idx = s.homeSections.indexOf(item)
                        ReorderToggleRow(
                            label = item.label,
                            on = on,
                            canUp = on && idx > 0,
                            canDown = on && idx < s.homeSections.lastIndex,
                            onUp = { vm.patchSettings { it.copy(homeSections = moveItem(it.homeSections, idx, idx - 1)) } },
                            onDown = { vm.patchSettings { it.copy(homeSections = moveItem(it.homeSections, idx, idx + 1)) } },
                            onToggle = { enabled -> vm.setHomeSectionEnabled(item, enabled) },
                        )
                    }
                    SettingChoiceRow(
                        label = "Default library view",
                        selected = s.viewMode,
                        options = listOf(ViewMode.LIST to "List", ViewMode.CARD to "Cards"),
                        onSelect = { v -> vm.patchSettings { it.copy(viewMode = v) } },
                    )
                    SettingChoiceRow(
                        label = "Grid columns",
                        selected = s.gridColumns,
                        options = listOf(2 to "2", 3 to "3"),
                        onSelect = { v -> vm.patchSettings { it.copy(gridColumns = v) } },
                    )
                    SettingChoiceRow(
                        label = "Thumbnail size",
                        selected = s.thumbSize,
                        options = ThumbSize.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(thumbSize = v) } },
                    )
                }

                SettingsPage.PLAYER -> Unit

                SettingsPage.MINI -> {
                    SettingGroupHeader("Glass appearance")
                    SettingChoiceRow(
                        label = "Surface style",
                        detail = "Independent from your bottom navigation bar.",
                        selected = s.miniStyle,
                        options = MiniStyle.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(miniStyle = v) } },
                    )
                    SettingSliderRow(
                        label = "Transparency",
                        detail = "${(s.miniOpacity * 100).roundToInt()}%",
                        value = s.miniOpacity,
                        range = 0.18f..0.98f,
                        onChange = { v -> vm.patchSettings { it.copy(miniOpacity = v) } },
                    )
                    SettingSliderRow(
                        label = "Edge highlight",
                        detail = "${(s.miniBorderAlpha * 100).roundToInt()}%",
                        value = s.miniBorderAlpha,
                        range = 0f..0.5f,
                        onChange = { v -> vm.patchSettings { it.copy(miniBorderAlpha = v) } },
                    )
                    SettingSliderRow(
                        label = "Corner radius",
                        detail = "${s.miniCornerRadius}dp",
                        value = s.miniCornerRadius.toFloat(),
                        range = 12f..32f,
                        onChange = { v -> vm.patchSettings { it.copy(miniCornerRadius = v.roundToInt()) } },
                    )

                    SettingGroupHeader("Floating layout")
                    SettingSliderRow(
                        label = "Gap above navigation bar",
                        detail = "${s.miniBottomGap}dp",
                        value = s.miniBottomGap.toFloat(),
                        range = 0f..22f,
                        onChange = { v -> vm.patchSettings { it.copy(miniBottomGap = v.roundToInt()) } },
                    )
                    SettingSliderRow(
                        label = "Side margin",
                        detail = "+${s.miniHorizontalInset}dp",
                        value = s.miniHorizontalInset.toFloat(),
                        range = 0f..16f,
                        onChange = { v -> vm.patchSettings { it.copy(miniHorizontalInset = v.roundToInt()) } },
                    )
                    SettingToggleRow("Next button", checked = s.miniNext) { v -> vm.patchSettings { it.copy(miniNext = v) } }
                    SettingToggleRow("Progress line", checked = s.miniProgress) { v -> vm.patchSettings { it.copy(miniProgress = v) } }
                    SettingToggleRow("Gradient motion", checked = s.miniGradient) { v -> vm.patchSettings { it.copy(miniGradient = v) } }
                    SettingToggleRow("Compact height", checked = s.miniCompact) { v -> vm.patchSettings { it.copy(miniCompact = v) } }

                    SettingGroupHeader("Mini-player gestures")
                    SettingToggleRow(
                        label = "Horizontal track swipe",
                        detail = "Swipe left for next track, right for previous.",
                        checked = s.miniSwipeTrack,
                        onToggle = { v -> vm.patchSettings { it.copy(miniSwipeTrack = v) } },
                    )
                    SettingToggleRow(
                        label = "Swipe up to expand",
                        detail = "Pull upward on the mini-player to open the full player.",
                        checked = s.miniSwipeUpExpand,
                        onToggle = { v -> vm.patchSettings { it.copy(miniSwipeUpExpand = v) } },
                    )
                    SettingToggleRow(
                        label = "Double-tap to play/pause",
                        detail = "Off keeps single-tap opening instant with zero delay.",
                        checked = s.miniDoubleTapPlayPause,
                        onToggle = { v -> vm.patchSettings { it.copy(miniDoubleTapPlayPause = v) } },
                    )
                    SettingToggleRow(
                        label = "Gesture haptics",
                        checked = s.miniHaptics,
                        onToggle = { v -> vm.patchSettings { it.copy(miniHaptics = v) } },
                    )
                }

                SettingsPage.NAVIGATION -> {
                    SettingGroupHeader("Startup")
                    SettingChoiceRow(
                        label = "Default launch screen",
                        detail = if (s.startupTab in s.navItems) {
                            "Opens directly to ${s.startupTab.label} when launching Whisper."
                        } else {
                            "${s.startupTab.label} is hidden from the bar. Fallback will be used until shown again."
                        },
                        selected = s.startupTab,
                        options = NavId.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(startupTab = v) } },
                    )
                    SettingToggleRow(
                        label = "Remember last opened tab",
                        detail = "Reopens your last main tab instead of the fixed launch screen.",
                        checked = s.rememberLastTab,
                        onToggle = { v -> vm.patchSettings { it.copy(rememberLastTab = v) } },
                    )

                    SettingGroupHeader("Navigation bar")
                    Text(
                        "Up to five destinations. Home stays if you hide everything else.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.muted,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    NavId.entries.forEach { item ->
                        val on = item in s.navItems
                        val idx = s.navItems.indexOf(item)
                        ReorderToggleRow(
                            label = item.label,
                            on = on,
                            canUp = on && idx > 0,
                            canDown = on && idx < s.navItems.lastIndex,
                            onUp = { vm.patchSettings { it.copy(navItems = moveItem(it.navItems, idx, idx - 1)) } },
                            onDown = { vm.patchSettings { it.copy(navItems = moveItem(it.navItems, idx, idx + 1)) } },
                            onToggle = { enabled -> vm.setNavItemEnabled(item, enabled) },
                        )
                    }
                    SettingToggleRow("Labels", checked = s.navLabels) { v -> vm.patchSettings { it.copy(navLabels = v) } }
                    SettingGroupHeader("Glass dock appearance")
                    SettingChoiceRow(
                        label = "Dock style",
                        detail = "Independent from the mini-player surface.",
                        selected = s.navStyle,
                        options = NavStyle.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(navStyle = v) } },
                    )
                    SettingSliderRow(
                        label = "Dock transparency",
                        detail = "${(s.navOpacity * 100).roundToInt()}%",
                        value = s.navOpacity,
                        range = 0.18f..0.98f,
                        onChange = { v -> vm.patchSettings { it.copy(navOpacity = v) } },
                    )
                    SettingSliderRow(
                        label = "Edge highlight",
                        detail = "${(s.navBorderAlpha * 100).roundToInt()}%",
                        value = s.navBorderAlpha,
                        range = 0f..0.5f,
                        onChange = { v -> vm.patchSettings { it.copy(navBorderAlpha = v) } },
                    )
                    SettingSliderRow(
                        label = "Corner radius",
                        detail = "${s.navCornerRadius}dp",
                        value = s.navCornerRadius.toFloat(),
                        range = 14f..32f,
                        onChange = { v -> vm.patchSettings { it.copy(navCornerRadius = v.roundToInt()) } },
                    )
                    SettingSliderRow(
                        label = "Glass glow depth",
                        detail = "${(s.navGlowIntensity * 100).roundToInt()}%",
                        value = s.navGlowIntensity,
                        range = 0.2f..1.0f,
                        onChange = { v -> vm.patchSettings { it.copy(navGlowIntensity = v) } },
                    )
                    SettingChoiceRow(
                        label = "Active indicator",
                        selected = s.navIndicator,
                        options = NavIndicator.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(navIndicator = v) } },
                    )

                    SettingGroupHeader("Drag physics")
                    SettingToggleRow(
                        label = "Finger-following drag",
                        detail = "Drag horizontally along the bottom bar to switch screens smoothly.",
                        checked = s.navDragEnabled,
                        onToggle = { v -> vm.patchSettings { it.copy(navDragEnabled = v) } },
                    )
                    SettingToggleRow(
                        label = "Spring indicator animation",
                        detail = "Use smooth spring physics when switching or releasing tabs.",
                        checked = s.navAnimations,
                        onToggle = { v -> vm.patchSettings { it.copy(navAnimations = v) } },
                    )
                    SettingToggleRow(
                        label = "Touch feedback",
                        detail = "Subtle haptic tick when crossing each navigation destination.",
                        checked = s.navHaptics,
                        onToggle = { v -> vm.patchSettings { it.copy(navHaptics = v) } },
                    )
                    SettingChoiceRow(
                        label = "Spring feel",
                        detail = "Adjusts snap responsiveness when releasing a dragged tab.",
                        selected = s.navSpringStyle,
                        options = NavSpringStyle.entries.map { it to it.label },
                        onSelect = { v -> vm.patchSettings { it.copy(navSpringStyle = v) } },
                    )
                    SettingToggleRow(
                        label = "Drag indicator glow",
                        detail = "Shows a subtle accent halo while sliding across the bar.",
                        checked = s.navGlowEnabled,
                        onToggle = { v -> vm.patchSettings { it.copy(navGlowEnabled = v) } },
                    )
                }

                SettingsPage.PLAYBACK -> {
                    SettingToggleRow("Shuffle new sessions", checked = s.shuffleDefault) { v -> vm.patchSettings { it.copy(shuffleDefault = v) } }
                    SettingChoiceRow(
                        label = "Repeat",
                        selected = s.repeatDefault,
                        options = RepeatMode.entries.map { it to it.key.replaceFirstChar(Char::uppercase) },
                        onSelect = { v -> vm.patchSettings { it.copy(repeatDefault = v) } },
                    )
                    SettingToggleRow(
                        label = "Resume on return",
                        detail = "Off restores the last song paused. On continues only if it was playing.",
                        checked = s.resumeOnLaunch,
                        onToggle = { v -> vm.patchSettings { it.copy(resumeOnLaunch = v) } },
                    )
                    SettingToggleRow(
                        label = "Pause when app goes to background",
                        checked = s.pauseWhenHidden,
                        onToggle = { v -> vm.patchSettings { it.copy(pauseWhenHidden = v) } },
                    )
                    SettingChoiceRow(
                        label = "Speed",
                        detail = "Pitch stays natural. System lock-screen controls are integrated.",
                        selected = s.speed,
                        options = SPEEDS.map { it to speedLabel(it) },
                        onSelect = { v -> vm.patchSettings { it.copy(speed = v) } },
                    )
                    SettingChoiceRow(
                        label = "Track transitions",
                        detail = "Gapless preserves seamless album flow; crossfade softens track boundaries.",
                        selected = s.crossfadeMs,
                        options = listOf(0 to "Gapless", 1000 to "1s", 2000 to "2s", 3000 to "3s"),
                        onSelect = { v -> vm.patchSettings { it.copy(crossfadeMs = v) } },
                    )
                }

                SettingsPage.LIBRARY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onPickFiles,
                            colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                            shape = CircleShape,
                        ) { Text("Add files") }
                        Button(
                            onClick = onPickFolder,
                            colors = ButtonDefaults.buttonColors(containerColor = t.surface2, contentColor = t.fg),
                            shape = CircleShape,
                        ) { Text("Add folder") }
                    }
                    TextButton(onClick = { vm.open(Screen.FileBrowser(null)) }) {
                        Text("Browse device storage", color = t.accent)
                    }
                    SettingChoiceRow(
                        label = "Hide songs shorter than",
                        selected = s.minDuration,
                        options = listOf(0 to "Off", 15 to "15s", 30 to "30s", 60 to "60s"),
                        onSelect = { v -> vm.patchSettings { it.copy(minDuration = v) } },
                    )
                    SettingChoiceRow(
                        label = "Sort",
                        selected = s.sort,
                        options = listOf(
                            SortKey.TITLE to "Title",
                            SortKey.ARTIST to "Artist",
                            SortKey.ADDED to "Added",
                            SortKey.PLAYS to "Plays",
                        ),
                        onSelect = { v -> vm.patchSettings { it.copy(sort = v) } },
                    )
                    SettingChoiceRow(
                        label = "Direction",
                        selected = s.sortDir,
                        options = listOf(SortDir.ASC to "Asc", SortDir.DESC to "Desc"),
                        onSelect = { v -> vm.patchSettings { it.copy(sortDir = v) } },
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("Folders", style = MaterialTheme.typography.bodyMedium, color = t.muted)
                    if (folders.isEmpty()) {
                        Text("No folders yet.", style = MaterialTheme.typography.bodyMedium, color = t.faint, modifier = Modifier.padding(vertical = 8.dp))
                    } else {
                        folders.forEach { folder ->
                            val hidden = folder.folder in s.hiddenFolders
                            SettingToggleRow(
                                label = folder.folder,
                                detail = if (hidden) "Hidden" else "${folder.tracks.size} songs",
                                checked = hidden,
                                onToggle = { hide ->
                                    vm.patchSettings { cur ->
                                        cur.copy(
                                            hiddenFolders = if (hide) (cur.hiddenFolders + folder.folder).distinct()
                                            else cur.hiddenFolders.filter { it != folder.folder }
                                        )
                                    }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    TextButton(
                        onClick = {
                            vm.ask(
                                title = "Clear the whole library?",
                                body = "Imported songs and cached audio in Whisper will be removed. Your original device files are untouched.",
                                confirm = "Clear library",
                                danger = true,
                                run = vm::clearLibrary,
                            )
                        },
                    ) {
                        Text("Clear library", color = t.danger)
                    }
                }

                SettingsPage.PERFORMANCE -> {
                    SettingToggleRow(
                        label = "Reduce animations",
                        detail = "Slows or disables ambient motion across Whisper.",
                        checked = s.reduceMotion,
                        onToggle = { v -> vm.patchSettings { it.copy(reduceMotion = v) } },
                    )
                    SettingToggleRow(
                        label = "Disable ambient effects",
                        checked = s.disableEffects,
                        onToggle = { v -> vm.patchSettings { it.copy(disableEffects = v) } },
                    )
                    SettingToggleRow(
                        label = "Lightweight artwork",
                        detail = "New imports use smaller covers to save memory.",
                        checked = s.lightweightArt,
                        onToggle = { v -> vm.patchSettings { it.copy(lightweightArt = v) } },
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "File thumbnail cache: ${FileRepository.formatBytes(state.thumbCacheBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = vm::reloadArt,
                            colors = ButtonDefaults.buttonColors(containerColor = t.surface2, contentColor = t.fg),
                            shape = CircleShape,
                        ) {
                            Text("Reload artwork")
                        }
                        OutlinedButton(
                            onClick = vm::clearThumbnailCache,
                            shape = CircleShape,
                        ) {
                            Text("Clear thumbs", color = t.fg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsBackLink(onBack: () -> Unit) {
    val t = Velour.tokens
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onBack)
            .padding(vertical = 6.dp, horizontal = 2.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = t.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Back", style = MaterialTheme.typography.bodyMedium, color = t.accent)
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    detail: String? = null,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val t = Velour.tokens
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = t.fg)
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = t.muted)
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = t.fg,
                    checkedTrackColor = t.accent,
                    uncheckedThumbColor = t.muted,
                    uncheckedTrackColor = t.surface2,
                    uncheckedBorderColor = t.line,
                ),
            )
        }
        HorizontalDivider(color = t.line)
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    detail: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val t = Velour.tokens
    Column {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = t.fg)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = t.muted)
            }
            Slider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onChange,
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = t.fg,
                    activeTrackColor = t.accent,
                    inactiveTrackColor = t.line,
                ),
            )
        }
        HorizontalDivider(color = t.line)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingChoiceRow(
    label: String,
    detail: String? = null,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    val t = Velour.tokens
    Column {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = t.fg)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = t.muted)
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEach { (id, text) ->
                    val active = id == selected
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) t.accent else t.surface2)
                            .clickable { onSelect(id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (active) t.accentInk else t.muted,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = t.line)
    }
}

@Composable
private fun ReorderToggleRow(
    label: String,
    on: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val t = Velour.tokens
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = t.fg, modifier = Modifier.weight(1f))
            if (on) {
                TextButton(enabled = canUp, onClick = onUp) {
                    Text("Up", color = if (canUp) t.accent else t.faint)
                }
                TextButton(enabled = canDown, onClick = onDown) {
                    Text("Down", color = if (canDown) t.accent else t.faint)
                }
            }
            Switch(
                checked = on,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = t.fg,
                    checkedTrackColor = t.accent,
                    uncheckedThumbColor = t.muted,
                    uncheckedTrackColor = t.surface2,
                    uncheckedBorderColor = t.line,
                ),
            )
        }
        HorizontalDivider(color = t.line)
    }
}

@Composable
private fun PermissionCardRow(
    title: String,
    description: String,
    granted: Boolean,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val t = Velour.tokens
    val shape = RoundedCornerShape(t.cardRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = t.fg)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (granted) t.accent.copy(alpha = 0.2f) else t.danger.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (granted) "Granted" else "Not granted",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) t.accent else t.danger,
                )
            }
        }
        Text(description, style = MaterialTheme.typography.bodyMedium, color = t.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!granted) {
                Button(
                    onClick = onPrimary,
                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                    shape = CircleShape,
                ) {
                    Text(primaryLabel)
                }
            }
            OutlinedButton(onClick = onOpenSettings, shape = CircleShape) {
                Text("System settings", color = t.fg)
            }
        }
    }
}

@Composable
private fun SyncStatItem(label: String, value: String) {
    val t = Velour.tokens
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = t.fg)
        Text(label, style = MaterialTheme.typography.labelSmall, color = t.muted)
    }
}

@Composable
private fun SettingGroupHeader(title: String) {
    val t = Velour.tokens
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = t.accent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 6.dp),
    )
}

