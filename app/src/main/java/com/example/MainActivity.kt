package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.example.permissions.PermissionManager
import com.example.playback.PlaybackController
import com.example.playback.VelourPlaybackService
import com.example.ui.VelourApp
import com.example.ui.VelourViewModel
import com.example.ui.components.ArtworkCache

class MainActivity : ComponentActivity() {
    private val vm: VelourViewModel by viewModels()
    private var pendingExportPlaylistId: String? = null

    private val filePicker = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            vm.importFileUris(uris)
        }
    }

    private val folderPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            vm.importFolderTreeUri(treeUri)
        }
    }

    private val lyricsPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            vm.importLyricsForCurrentTrack(uri)
        }
    }

    private val exportPlaylistLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        val playlistId = pendingExportPlaylistId
        pendingExportPlaylistId = null
        if (uri != null && playlistId != null) {
            vm.exportPlaylistM3u(playlistId, uri)
        }
    }

    private val importPlaylistLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importPlaylistM3u(uri)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.markNotificationPermissionAsked()
        vm.refreshPermissions()
        if (!granted) {
            vm.notify("Notifications disabled. You can enable them anytime in Settings.")
        }
    }

    private val mediaAudioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.refreshPermissions()
        if (granted) {
            vm.notify("Audio library access granted. Syncing music…")
            vm.syncLibrary(forceFull = false, silent = false)
        } else {
            vm.notify("Audio permission denied. You can still pick files or open Settings.")
        }
    }

    private val legacyStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        vm.onLegacyStoragePermissionResult(results.values.all { it })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VelourPlaybackService.ensureChannel(applicationContext)
        enableEdgeToEdge()
        setContent {
            VelourApp(
                vm = vm,
                onPickFiles = { filePicker.launch(arrayOf("audio/*")) },
                onPickFolder = { folderPicker.launch(null) },
                onImportLyrics = { lyricsPicker.launch(arrayOf("text/*", "application/octet-stream", "*/*")) },
                onExportPlaylist = { id, name ->
                    pendingExportPlaylistId = id
                    val clean = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "playlist" }
                    exportPlaylistLauncher.launch("$clean.m3u8")
                },
                onImportPlaylist = {
                    importPlaylistLauncher.launch(
                        arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*")
                    )
                },
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        PermissionManager.openNotificationSettings(this)
                    }
                },
                onOpenNotificationSettings = { PermissionManager.openNotificationSettings(this) },
                onRequestMediaAudio = {
                    mediaAudioPermissionLauncher.launch(PermissionManager.mediaPermissionForApi())
                },
                onOpenAllFilesSettings = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        vm.markAwaitingAllFilesReturn()
                        PermissionManager.openAllFilesAccessSettings(this)
                    } else {
                        val perms = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                            arrayOf(
                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                            )
                        } else {
                            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                        legacyStoragePermissionLauncher.launch(perms)
                    }
                },
                onOpenAppSettings = { PermissionManager.openAppSettings(this) },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        PlaybackController.get(applicationContext).ensureServiceConnected()
    }

    override fun onResume() {
        super.onResume()
        vm.onAppResumed()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            vm.onAppBackgrounded()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        ArtworkCache.trimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        ArtworkCache.clear()
    }
}
