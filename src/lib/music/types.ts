export type RepeatMode = "off" | "all" | "one";
export type Accent = "brass" | "sage" | "ice" | "rose";
export type PlayerStyle = "immersive" | "stacked" | "edge" | "compact";
export type MiniStyle = "glass" | "gradient" | "ambient" | "minimal";
export type ViewMode = "card" | "list";
export type SortKey = "title" | "artist" | "album" | "added" | "duration" | "plays";
export type NavId = "home" | "songs" | "albums" | "playlists" | "search" | "artists" | "folders" | "favorites";
export type HomeSection =
  | "continue"
  | "recent"
  | "added"
  | "most"
  | "favorites"
  | "playlists"
  | "albums"
  | "artists";
export type SettingsPage =
  | "appearance"
  | "home"
  | "player"
  | "mini"
  | "navigation"
  | "playback"
  | "library"
  | "performance";

export type Track = {
  id: string;
  title: string;
  artist: string;
  album: string;
  folder: string;
  duration: number;
  trackNo: number | null;
  mime: string;
  addedAt: number;
  playCount: number;
  lastPlayed: number;
  lastPosition: number;
  favorite: boolean;
  origin: "sketch" | "file";
  artUrl: string | null;
};

export type Playlist = {
  id: string;
  name: string;
  createdAt: number;
  trackIds: string[];
};

export type Screen =
  | { kind: "home" }
  | { kind: "songs" }
  | { kind: "albums" }
  | { kind: "album"; album: string; artist: string }
  | { kind: "artists" }
  | { kind: "artist"; artist: string }
  | { kind: "folders" }
  | { kind: "folder"; folder: string }
  | { kind: "playlists" }
  | { kind: "playlist"; id: string }
  | { kind: "favorites" }
  | { kind: "mix"; mix: "recent" | "added" | "most" | "continue" }
  | { kind: "search" }
  | { kind: "settings" }
  | { kind: "settings-page"; page: SettingsPage };

export type Settings = {
  panel: number;
  surfaceStyle: "solid" | "translucent";
  accent: Accent;
  dynamicColor: boolean;
  cardRadius: number;
  artRadius: number;
  density: "compact" | "comfortable";
  textScale: "compact" | "default" | "large";
  homeSections: HomeSection[];
  viewMode: ViewMode;
  gridColumns: 2 | 3;
  thumbSize: "sm" | "md" | "lg";
  playerStyle: PlayerStyle;
  artworkSize: "md" | "lg";
  showShuffle: boolean;
  showRepeat: boolean;
  showFavorite: boolean;
  progressStyle: "thin" | "thick";
  transportStyle: "filled" | "plain";
  gradientAnim: boolean;
  ambient: boolean;
  playerBg: "solid" | "translucent" | "ambient";
  miniStyle: MiniStyle;
  miniOpacity: number;
  miniNext: boolean;
  miniProgress: boolean;
  miniGradient: boolean;
  miniCompact: boolean;
  navItems: NavId[];
  navLabels: boolean;
  navStyle: "solid" | "translucent" | "glass";
  navIndicator: "pill" | "line" | "tint";
  shuffleDefault: boolean;
  repeatDefault: RepeatMode;
  resumeOnLaunch: boolean;
  speed: number;
  pauseWhenHidden: boolean;
  reduceMotion: boolean;
  disableEffects: boolean;
  lightweightArt: boolean;
  minDuration: number;
  hiddenFolders: string[];
  sort: SortKey;
  sortDir: "asc" | "desc";
};

export type Playback = {
  trackId: string | null;
  queueIds: string[];
  index: number;
  shuffle: boolean;
  repeat: RepeatMode;
  speed: number;
  playing: boolean;
  error: string | null;
};

export type Session = {
  queueIds: string[];
  index: number;
  position: number;
  shuffle: boolean;
  repeat: RepeatMode;
  speed: number;
  wasPlaying: boolean;
};

export const SPEEDS = [0.75, 1, 1.25, 1.5, 2] as const;

export const NAV_CATALOG: { id: NavId; label: string }[] = [
  { id: "home", label: "Home" },
  { id: "songs", label: "Songs" },
  { id: "albums", label: "Albums" },
  { id: "artists", label: "Artists" },
  { id: "folders", label: "Folders" },
  { id: "playlists", label: "Playlists" },
  { id: "favorites", label: "Favorites" },
  { id: "search", label: "Search" },
];

export const HOME_CATALOG: { id: HomeSection; label: string }[] = [
  { id: "continue", label: "Continue listening" },
  { id: "recent", label: "Recently played" },
  { id: "added", label: "Recently added" },
  { id: "most", label: "Most played" },
  { id: "favorites", label: "Favorites" },
  { id: "playlists", label: "Playlists" },
  { id: "albums", label: "Albums" },
  { id: "artists", label: "Artists" },
];

export const DEFAULT_SETTINGS: Settings = {
  panel: 0.82,
  surfaceStyle: "translucent",
  accent: "brass",
  dynamicColor: true,
  cardRadius: 20,
  artRadius: 18,
  density: "comfortable",
  textScale: "default",
  homeSections: ["continue", "recent", "albums", "artists", "playlists"],
  viewMode: "list",
  gridColumns: 2,
  thumbSize: "md",
  playerStyle: "immersive",
  artworkSize: "lg",
  showShuffle: true,
  showRepeat: true,
  showFavorite: true,
  progressStyle: "thin",
  transportStyle: "filled",
  gradientAnim: true,
  ambient: true,
  playerBg: "ambient",
  miniStyle: "glass",
  miniOpacity: 0.78,
  miniNext: true,
  miniProgress: true,
  miniGradient: true,
  miniCompact: false,
  navItems: ["home", "songs", "albums", "playlists", "search"],
  navLabels: true,
  navStyle: "glass",
  navIndicator: "pill",
  shuffleDefault: false,
  repeatDefault: "off",
  resumeOnLaunch: false,
  speed: 1,
  pauseWhenHidden: false,
  reduceMotion: false,
  disableEffects: false,
  lightweightArt: false,
  minDuration: 0,
  hiddenFolders: [],
  sort: "title",
  sortDir: "asc",
};
