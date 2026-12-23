package com.example.data

import androidx.compose.runtime.Immutable

enum class RepeatMode(val key: String) {
    OFF("off"),
    ALL("all"),
    ONE("one");

    companion object {
        fun fromKey(k: String?): RepeatMode = entries.firstOrNull { it.key == k } ?: OFF
    }
}

enum class Accent(val key: String, val label: String) {
    BRASS("brass", "Brass"),
    SAGE("sage", "Sage"),
    ICE("ice", "Ice"),
    ROSE("rose", "Rose");

    companion object {
        fun fromKey(k: String?): Accent = entries.firstOrNull { it.key == k } ?: BRASS
    }
}

enum class SurfaceStyle(val key: String, val label: String) {
    TRANSLUCENT("translucent", "Glass"),
    SOLID("solid", "Solid");

    companion object {
        fun fromKey(k: String?): SurfaceStyle = entries.firstOrNull { it.key == k } ?: TRANSLUCENT
    }
}

enum class DensityMode(val key: String, val label: String) {
    COMPACT("compact", "Compact"),
    COMFORTABLE("comfortable", "Comfortable");

    companion object {
        fun fromKey(k: String?): DensityMode = entries.firstOrNull { it.key == k } ?: COMFORTABLE
    }
}

enum class TextScaleMode(val key: String, val label: String) {
    COMPACT("compact", "Compact"),
    DEFAULT("default", "Default"),
    LARGE("large", "Large");

    companion object {
        fun fromKey(k: String?): TextScaleMode = entries.firstOrNull { it.key == k } ?: DEFAULT
    }
}

enum class ViewMode(val key: String, val label: String) {
    CARD("card", "Cards"),
    LIST("list", "List");

    companion object {
        fun fromKey(k: String?): ViewMode = entries.firstOrNull { it.key == k } ?: LIST
    }
}

enum class ThumbSize(val key: String, val label: String) {
    SM("sm", "S"),
    MD("md", "M"),
    LG("lg", "L");

    companion object {
        fun fromKey(k: String?): ThumbSize = entries.firstOrNull { it.key == k } ?: MD
    }
}

enum class PlayerStyle(val key: String, val label: String) {
    IMMERSIVE("immersive", "Immersive"),
    STACKED("stacked", "Stacked"),
    EDGE("edge", "Edge"),
    COMPACT("compact", "Compact");

    companion object {
        fun fromKey(k: String?): PlayerStyle = entries.firstOrNull { it.key == k } ?: IMMERSIVE
    }
}

enum class ArtworkSize(val key: String, val label: String) {
    MD("md", "Medium"),
    LG("lg", "Large");

    companion object {
        fun fromKey(k: String?): ArtworkSize = entries.firstOrNull { it.key == k } ?: LG
    }
}

enum class ProgressStyle(val key: String, val label: String) {
    THIN("thin", "Line"),
    THICK("thick", "Bar");

    companion object {
        fun fromKey(k: String?): ProgressStyle = entries.firstOrNull { it.key == k } ?: THIN
    }
}

enum class TransportStyle(val key: String, val label: String) {
    FILLED("filled", "Filled"),
    PLAIN("plain", "Plain");

    companion object {
        fun fromKey(k: String?): TransportStyle = entries.firstOrNull { it.key == k } ?: FILLED
    }
}

enum class PlayerBg(val key: String, val label: String) {
    AMBIENT("ambient", "Dynamic Ambient"),
    OBSIDIAN("obsidian", "Deep Obsidian"),
    ARTWORK_GRADIENT("artwork_gradient", "Artwork Gradient"),
    TRANSLUCENT("translucent", "Frosted Glass"),
    AURORA("aurora", "Soft Aurora"),
    SOLID("solid", "Minimal Solid");

    companion object {
        fun fromKey(k: String?): PlayerBg = entries.firstOrNull { it.key == k } ?: AMBIENT
    }
}

enum class PlayerBgPreset(val key: String, val label: String) {
    ARTWORK("artwork", "Artwork"),
    WARM_AMBER("warm", "Warm Amber"),
    MIDNIGHT("midnight", "Midnight"),
    FOREST("forest", "Forest"),
    VELVET_ROSE("crimson", "Velvet Rose"),
    OBSIDIAN_SLATE("slate", "Slate");

    companion object {
        fun fromKey(k: String?): PlayerBgPreset = entries.firstOrNull { it.key == k } ?: ARTWORK
    }
}

enum class MiniStyle(val key: String, val label: String) {
    CLEAR_GLASS("clear_glass", "Clear Glass"),
    FROSTED("frosted", "Soft Frosted"),
    GLASS("glass", "Glass"),
    AMBIENT("ambient", "Ambient Glass"),
    GRADIENT("gradient", "Gradient"),
    MINIMAL("minimal", "Minimal"),
    SOLID("solid", "Solid");

    companion object {
        fun fromKey(k: String?): MiniStyle = entries.firstOrNull { it.key == k } ?: GLASS
    }
}

enum class NavStyle(val key: String, val label: String) {
    GLASS("glass", "Glass"),
    TRANSLUCENT("translucent", "Translucent"),
    SOLID("solid", "Solid");

    companion object {
        fun fromKey(k: String?): NavStyle = entries.firstOrNull { it.key == k } ?: GLASS
    }
}

enum class NavIndicator(val key: String, val label: String) {
    PILL("pill", "Pill"),
    LINE("line", "Line"),
    TINT("tint", "Tint");

    companion object {
        fun fromKey(k: String?): NavIndicator = entries.firstOrNull { it.key == k } ?: PILL
    }
}

enum class NavSpringStyle(val key: String, val label: String) {
    SNAPPY("snappy", "Snappy"),
    SMOOTH("smooth", "Smooth"),
    SOFT("soft", "Soft");

    companion object {
        fun fromKey(k: String?): NavSpringStyle = entries.firstOrNull { it.key == k } ?: SNAPPY
    }
}

enum class LyricsHighlightStyle(val key: String, val label: String) {
    GLOW("glow", "Glow"),
    BOLD("bold", "Bold"),
    ACCENT("accent", "Accent");

    companion object {
        fun fromKey(k: String?): LyricsHighlightStyle = entries.firstOrNull { it.key == k } ?: GLOW
    }
}

enum class GestureSensitivity(val key: String, val label: String, val thresholdFactor: Float) {
    GENTLE("gentle", "Gentle", 1.25f),
    NORMAL("normal", "Normal", 1.0f),
    SNAPPY("snappy", "Snappy", 0.72f);

    companion object {
        fun fromKey(k: String?): GestureSensitivity = entries.firstOrNull { it.key == k } ?: NORMAL
    }
}

enum class MotionIntensity(val key: String, val label: String, val scaleFactor: Float) {
    SUBTLE("subtle", "Subtle", 0.65f),
    BALANCED("balanced", "Balanced", 1.0f),
    EXPRESSIVE("expressive", "Expressive", 1.4f);

    companion object {
        fun fromKey(k: String?): MotionIntensity = entries.firstOrNull { it.key == k } ?: SUBTLE
    }
}

enum class ArtworkTransitionStyle(val key: String, val label: String) {
    CROSSFADE("crossfade", "Fade"),
    SLIDE("slide", "Slide"),
    SCALE("scale", "Scale");

    companion object {
        fun fromKey(k: String?): ArtworkTransitionStyle = entries.firstOrNull { it.key == k } ?: CROSSFADE
    }
}

enum class SortKey(val key: String, val label: String) {
    TITLE("title", "Title"),
    ARTIST("artist", "Artist"),
    ALBUM("album", "Album"),
    ADDED("added", "Date added"),
    DURATION("duration", "Duration"),
    PLAYS("plays", "Play count");

    companion object {
        fun fromKey(k: String?): SortKey = entries.firstOrNull { it.key == k } ?: TITLE
    }
}

enum class SortDir(val key: String) {
    ASC("asc"),
    DESC("desc");

    companion object {
        fun fromKey(k: String?): SortDir = entries.firstOrNull { it.key == k } ?: ASC
    }
}

enum class NavId(val key: String, val label: String) {
    HOME("home", "Home"),
    SONGS("songs", "Songs"),
    ALBUMS("albums", "Albums"),
    ARTISTS("artists", "Artists"),
    FOLDERS("folders", "Folders"),
    FILES("files", "Files"),
    PLAYLISTS("playlists", "Playlists"),
    FAVORITES("favorites", "Favorites"),
    SEARCH("search", "Search");

    companion object {
        fun fromKey(k: String?): NavId? = entries.firstOrNull { it.key == k }
    }
}

enum class HomeSection(val key: String, val label: String) {
    CONTINUE("continue", "Continue listening"),
    RECENT("recent", "Recently played"),
    ADDED("added", "Recently added"),
    MOST("most", "Most played"),
    FAVORITES("favorites", "Favorites"),
    PLAYLISTS("playlists", "Playlists"),
    ALBUMS("albums", "Albums"),
    ARTISTS("artists", "Artists");

    companion object {
        fun fromKey(k: String?): HomeSection? = entries.firstOrNull { it.key == k }
    }
}

enum class SettingsPage(val key: String, val label: String, val detail: String) {
    APPEARANCE("appearance", "Appearance", "Glass, accent, type, density"),
    SYNC("sync", "Music sync", "Auto-detect, folders, sync status"),
    EQUALIZER("equalizer", "Equalizer", "Bands, presets, bass boost, virtualizer"),
    LYRICS("lyrics", "Lyrics", "Local .lrc detection, font size, scroll"),
    PERMISSIONS("permissions", "Permissions", "Notifications, all files, media audio"),
    STORAGE("storage", "Storage & files", "File browser, thumbnails, scanning"),
    HOME("home", "Home", "Sections, order, artwork size"),
    PLAYER("player", "Player", "Live preview, backgrounds, gestures, motion"),
    MINI("mini", "Mini player", "Glass surface, spacing, swipe gestures"),
    NAVIGATION("navigation", "Navigation", "Startup screen, glass dock, drag physics"),
    PLAYBACK("playback", "Playback", "Resume, speed, shuffle, repeat"),
    LIBRARY("library", "Library", "Files, folders, sorting"),
    PERFORMANCE("performance", "Performance", "Motion, artwork, thumbnail cache"),
}

enum class MixKind(val title: String) {
    RECENT("Recently played"),
    ADDED("Recently added"),
    MOST("Most played"),
    CONTINUE("Continue listening"),
}

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val folder: String,
    val duration: Double,
    val trackNo: Int?,
    val mime: String,
    val addedAt: Long,
    val playCount: Int,
    val lastPlayed: Long,
    val lastPosition: Double,
    val favorite: Boolean,
    val origin: String, // "file" or "mediastore"
    val artPath: String?,
    val sourcePath: String? = null,
    val mediaId: Long? = null,
    val dateModified: Long = 0L,
    val sizeBytes: Long = 0L,
    val isMissing: Boolean = false,
    val lyricsPath: String? = null,
    val lyricsSource: String? = null,
)

@Immutable
data class Playlist(
    val id: String,
    val name: String,
    val createdAt: Long,
    val trackIds: List<String>,
)

sealed interface Screen {
    data object Home : Screen
    data object Songs : Screen
    data object Albums : Screen
    data class Album(val album: String, val artist: String) : Screen
    data object Artists : Screen
    data class Artist(val artist: String) : Screen
    data object Folders : Screen
    data class Folder(val folder: String) : Screen
    data class FileBrowser(val initialPath: String? = null) : Screen
    data object Playlists : Screen
    data class PlaylistDetail(val id: String) : Screen
    data object Favorites : Screen
    data class Mix(val mix: MixKind) : Screen
    data object Search : Screen
    data object Equalizer : Screen
    data object Lyrics : Screen
    data object SettingsHome : Screen
    data class SettingsDetail(val page: SettingsPage) : Screen
}

@Immutable
data class Settings(
    val panel: Float = 0.82f,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.TRANSLUCENT,
    val accent: Accent = Accent.BRASS,
    val dynamicColor: Boolean = true,
    val cardRadius: Int = 20,
    val artRadius: Int = 18,
    val density: DensityMode = DensityMode.COMFORTABLE,
    val textScale: TextScaleMode = TextScaleMode.DEFAULT,
    val homeSections: List<HomeSection> = listOf(
        HomeSection.CONTINUE,
        HomeSection.RECENT,
        HomeSection.ALBUMS,
        HomeSection.ARTISTS,
        HomeSection.PLAYLISTS,
    ),
    val viewMode: ViewMode = ViewMode.LIST,
    val gridColumns: Int = 2,
    val thumbSize: ThumbSize = ThumbSize.MD,
    val playerStyle: PlayerStyle = PlayerStyle.IMMERSIVE,
    val artworkSize: ArtworkSize = ArtworkSize.LG,
    val showShuffle: Boolean = true,
    val showRepeat: Boolean = true,
    val showFavorite: Boolean = true,
    val progressStyle: ProgressStyle = ProgressStyle.THIN,
    val transportStyle: TransportStyle = TransportStyle.FILLED,
    val gradientAnim: Boolean = true,
    val ambient: Boolean = true,
    val playerBg: PlayerBg = PlayerBg.AMBIENT,
    val miniStyle: MiniStyle = MiniStyle.GLASS,
    val miniOpacity: Float = 0.78f,
    val miniNext: Boolean = true,
    val miniProgress: Boolean = true,
    val miniGradient: Boolean = true,
    val miniCompact: Boolean = false,
    val navItems: List<NavId> = listOf(
        NavId.HOME,
        NavId.SONGS,
        NavId.ALBUMS,
        NavId.PLAYLISTS,
        NavId.SEARCH,
    ),
    val navLabels: Boolean = true,
    val navStyle: NavStyle = NavStyle.GLASS,
    val navIndicator: NavIndicator = NavIndicator.PILL,
    val navDragEnabled: Boolean = true,
    val navAnimations: Boolean = true,
    val navHaptics: Boolean = true,
    val navSpringStyle: NavSpringStyle = NavSpringStyle.SNAPPY,
    val navGlowEnabled: Boolean = true,
    val shuffleDefault: Boolean = false,
    val repeatDefault: RepeatMode = RepeatMode.OFF,
    val resumeOnLaunch: Boolean = false,
    val speed: Float = 1f,
    val pauseWhenHidden: Boolean = false,
    val crossfadeMs: Int = 0, // 0 = native gapless (default), 500..3000ms smooth transition fade
    val reduceMotion: Boolean = false,
    val disableEffects: Boolean = false,
    val lightweightArt: Boolean = false,
    val showFileThumbnails: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val autoScanFolder: String? = null,
    val notifPermissionAsked: Boolean = false,
    val minDuration: Int = 0,
    val hiddenFolders: List<String> = emptyList(),
    val sort: SortKey = SortKey.TITLE,
    val sortDir: SortDir = SortDir.ASC,
    // Automatic music sync preferences
    val autoSyncEnabled: Boolean = true,
    val syncOnLaunch: Boolean = true,
    val syncOnResume: Boolean = true,
    val syncMediaObserver: Boolean = true,
    val syncFolders: List<String> = emptyList(), // empty = all accessible music directories
    // Local lyrics preferences
    val lyricsAutoDetect: Boolean = true,
    val lyricsFontSize: Int = 20,
    val lyricsHighlightStyle: LyricsHighlightStyle = LyricsHighlightStyle.GLOW,
    val lyricsAutoScroll: Boolean = true,
    // Startup navigation preferences
    val startupTab: NavId = NavId.HOME,
    val rememberLastTab: Boolean = false,
    // Full-screen player gesture preferences
    val playerVolumeGesture: Boolean = true,
    val playerSwipeTrack: Boolean = true,
    val playerSwipeDownDismiss: Boolean = true,
    val playerDoubleTapPlayPause: Boolean = true,
    val playerLongPressMenu: Boolean = true,
    val gestureSensitivity: GestureSensitivity = GestureSensitivity.NORMAL,
    val gestureHaptics: Boolean = true,
    val showVolumeIndicator: Boolean = true,
    // Mini-player gesture preferences
    val miniSwipeTrack: Boolean = true,
    val miniSwipeUpExpand: Boolean = true,
    val miniDoubleTapPlayPause: Boolean = false,
    val miniHaptics: Boolean = true,
    // Lightweight decorative player motion preferences
    val playerMotionEnabled: Boolean = true,
    val motionIntensity: MotionIntensity = MotionIntensity.SUBTLE,
    val artworkGlow: Boolean = true,
    val artworkTransitionStyle: ArtworkTransitionStyle = ArtworkTransitionStyle.CROSSFADE,
    // First-launch All Files Access intro completion (never substitutes real permission check)
    val allFilesFlowCompleted: Boolean = false,
    // Player background customization
    val playerBgOpacity: Float = 0.95f,
    val playerGradientIntensity: Float = 0.72f,
    val playerAmbientIntensity: Float = 0.68f,
    val playerBgPreset: PlayerBgPreset = PlayerBgPreset.ARTWORK,
    // Independent Mini-player glass & spacing customization
    val miniBorderAlpha: Float = 0.16f,
    val miniCornerRadius: Int = 24,
    val miniBottomGap: Int = 8,
    val miniHorizontalInset: Int = 0,
    // Independent Navigation dock glass customization
    val navOpacity: Float = 0.72f,
    val navBorderAlpha: Float = 0.18f,
    val navCornerRadius: Int = 26,
    val navGlowIntensity: Float = 0.72f,
)

@Immutable
data class PlaybackState(
    val trackId: String? = null,
    val queueIds: List<String> = emptyList(),
    val index: Int = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val speed: Float = 1f,
    val playing: Boolean = false,
    val preparing: Boolean = false,
    val error: String? = null,
)

@Immutable
data class SessionState(
    val queueIds: List<String>,
    val index: Int,
    val position: Double,
    val shuffle: Boolean,
    val repeat: RepeatMode,
    val speed: Float,
    val wasPlaying: Boolean,
    val currentTrackId: String? = null,
)

sealed interface MusicSheet {
    data object Queue : MusicSheet
    data class PickPlaylist(val trackIds: List<String>) : MusicSheet
    data class NewPlaylist(val trackIds: List<String>) : MusicSheet
    data object Speed : MusicSheet
    data object Sort : MusicSheet
    data object Sleep : MusicSheet
    data class TrackMenu(val trackId: String) : MusicSheet
}

@Immutable
data class ConfirmDialog(
    val title: String,
    val body: String,
    val confirm: String,
    val danger: Boolean = false,
    val run: () -> Unit,
)

val SPEEDS: List<Float> = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

fun NavId.toScreen(): Screen = when (this) {
    NavId.HOME -> Screen.Home
    NavId.SONGS -> Screen.Songs
    NavId.ALBUMS -> Screen.Albums
    NavId.ARTISTS -> Screen.Artists
    NavId.FOLDERS -> Screen.Folders
    NavId.FILES -> Screen.FileBrowser(null)
    NavId.PLAYLISTS -> Screen.Playlists
    NavId.FAVORITES -> Screen.Favorites
    NavId.SEARCH -> Screen.Search
}

fun Screen.matchesTab(id: NavId): Boolean = when (this) {
    is Screen.Home -> id == NavId.HOME
    is Screen.Songs -> id == NavId.SONGS
    is Screen.Albums -> id == NavId.ALBUMS
    is Screen.Artists -> id == NavId.ARTISTS
    is Screen.Folders -> id == NavId.FOLDERS
    is Screen.FileBrowser -> id == NavId.FILES
    is Screen.Playlists -> id == NavId.PLAYLISTS
    is Screen.Favorites -> id == NavId.FAVORITES
    is Screen.Search -> id == NavId.SEARCH
    else -> false
}
