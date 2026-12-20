import { create } from "zustand";
import { paintCover, downscaleImage } from "@/lib/music/covers";
import {
  dbAllPlaylists,
  dbAllTracks,
  dbClearTracks,
  dbDeletePlaylist,
  dbDeleteTrack,
  dbPatchTrack,
  dbPutPlaylist,
  dbPutTrack,
  loadSearchHistory,
  loadSession,
  loadSettings,
  saveSearchHistory,
  saveSession,
  saveSettings,
} from "@/lib/music/db";
import { engine } from "@/lib/music/engine";
import { durationOf, readId3, titleFromName } from "@/lib/music/id3";
import { shuffleAfter } from "@/lib/music/logic";
import { renderSketch, SKETCH_SECONDS, SKETCHES } from "@/lib/music/sketches";
import type { Playback, Playlist, Screen, Session, Settings, Track } from "@/lib/music/types";
import { DEFAULT_SETTINGS } from "@/lib/music/types";

type Dialog = {
  title: string;
  body: string;
  confirm: string;
  danger?: boolean;
  run: () => void | Promise<void>;
};

type Sheet =
  | { kind: "queue" }
  | { kind: "pick-playlist"; trackIds: string[] }
  | { kind: "new-playlist"; trackIds: string[] }
  | { kind: "speed" }
  | { kind: "details" }
  | { kind: "sort" }
  | { kind: "sleep" }
  | { kind: "track-menu"; trackId: string };

type MusicState = {
  ready: boolean;
  preparing: string | null;
  importing: { done: number; total: number } | null;
  tracks: Track[];
  playlists: Playlist[];
  settings: Settings;
  playback: Playback;
  screen: Screen;
  stack: Screen[];
  playerOpen: boolean;
  selected: string[];
  selecting: boolean;
  sheet: Sheet | null;
  dialog: Dialog | null;
  toast: string | null;
  query: string;
  searchHistory: string[];
  ambient: [string, string] | null;
  sleepUntil: number | null;
  boot: () => Promise<void>;
  patchSettings: (patch: Partial<Settings>) => void;
  open: (screen: Screen) => void;
  back: () => void;
  tab: (screen: Screen) => void;
  setPlayerOpen: (open: boolean) => void;
  setSheet: (sheet: Sheet | null) => void;
  setDialog: (dialog: Dialog | null) => void;
  ask: (dialog: Dialog) => void;
  notify: (message: string) => void;
  setQuery: (query: string) => void;
  rememberSearch: (query: string) => void;
  clearSearchHistory: () => void;
  setAmbient: (colors: [string, string] | null) => void;
  playIds: (ids: string[], startId: string) => void;
  toggleFavorite: (id: string) => Promise<void>;
  importFiles: (files: File[]) => Promise<void>;
  restoreSketches: () => Promise<void>;
  removeTrack: (id: string) => Promise<void>;
  clearLibrary: () => Promise<void>;
  createPlaylist: (name: string, trackIds: string[]) => Promise<void>;
  renamePlaylist: (id: string, name: string) => Promise<void>;
  deletePlaylist: (id: string) => Promise<void>;
  addToPlaylist: (playlistId: string, trackIds: string[]) => Promise<void>;
  removeFromPlaylist: (playlistId: string, trackId: string) => Promise<void>;
  moveInPlaylist: (playlistId: string, from: number, to: number) => Promise<void>;
  toggleSelect: (id: string) => void;
  clearSelection: () => void;
  setSelecting: (on: boolean) => void;
  setSleep: (minutes: number | null) => void;
  reloadArt: () => Promise<void>;
};

const EMPTY_PLAYBACK: Playback = {
  trackId: null,
  queueIds: [],
  index: 0,
  shuffle: false,
  repeat: "off",
  speed: 1,
  playing: false,
  error: null,
};

let bootPromise: Promise<void> | null = null;
let sleepTimer = 0;
let toastTimer = 0;
let visibilityBound = false;

function uid(prefix: string) {
  return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`;
}

async function writeSketch(def: (typeof SKETCHES)[number], size: number) {
  const blob = renderSketch(def);
  const art = await paintCover(def.id, def.title, size);
  const track: Omit<Track, "artUrl"> = {
    id: def.id,
    title: def.title,
    artist: def.artist,
    album: def.album,
    folder: "Sketches",
    duration: SKETCH_SECONDS,
    trackNo: null,
    mime: "audio/wav",
    addedAt: Date.now(),
    playCount: 0,
    lastPlayed: 0,
    lastPosition: 0,
    favorite: false,
    origin: "sketch",
  };
  await dbPutTrack(track, blob, art);
  return { ...track, artUrl: art ? URL.createObjectURL(art) : null } satisfies Track;
}

export const useMusic = create<MusicState>((set, get) => ({
  ready: false,
  preparing: null,
  importing: null,
  tracks: [],
  playlists: [],
  settings: DEFAULT_SETTINGS,
  playback: EMPTY_PLAYBACK,
  screen: { kind: "home" },
  stack: [],
  playerOpen: false,
  selected: [],
  selecting: false,
  sheet: null,
  dialog: null,
  toast: null,
  query: "",
  searchHistory: [],
  ambient: null,
  sleepUntil: null,

  boot: () => {
    if (!bootPromise) bootPromise = bootInner(set, get);
    return bootPromise;
  },

  patchSettings: (patch) => {
    const settings = { ...get().settings, ...patch };
    if (!settings.navItems.length) settings.navItems = ["home"];
    if (settings.navItems.length > 5) settings.navItems = settings.navItems.slice(0, 5);
    set({ settings });
    saveSettings(settings);
    if (patch.speed != null) engine.setSpeed(patch.speed);
    if (patch.repeatDefault && get().playback.queueIds.length === 0) engine.setRepeat(patch.repeatDefault);
    if (patch.reduceMotion != null) {
      document.documentElement.dataset.motion = patch.reduceMotion ? "off" : "on";
    }
  },

  open: (screen) => set((s) => ({ stack: [...s.stack, s.screen], screen, selecting: false, selected: [] })),
  back: () =>
    set((s) => {
      const stack = [...s.stack];
      const screen = stack.pop() ?? { kind: "home" as const };
      return { stack, screen, selecting: false, selected: [] };
    }),
  tab: (screen) => set({ screen, stack: [], selecting: false, selected: [] }),
  setPlayerOpen: (playerOpen) => set({ playerOpen }),
  setSheet: (sheet) => set({ sheet }),
  setDialog: (dialog) => set({ dialog }),
  ask: (dialog) => set({ dialog }),
  notify: (message) => {
    set({ toast: message });
    window.clearTimeout(toastTimer);
    toastTimer = window.setTimeout(() => {
      if (useMusic.getState().toast === message) set({ toast: null });
    }, 2600);
  },
  setQuery: (query) => set({ query }),
  rememberSearch: (query) => {
    const trimmed = query.trim();
    if (!trimmed) return;
    const searchHistory = [trimmed, ...get().searchHistory.filter((item) => item !== trimmed)].slice(0, 8);
    set({ searchHistory });
    saveSearchHistory(searchHistory);
  },
  clearSearchHistory: () => {
    set({ searchHistory: [] });
    saveSearchHistory([]);
  },
  setAmbient: (ambient) => set({ ambient }),

  playIds: (ids, startId) => {
    const { settings, playback, tracks } = get();
    const known = new Set(tracks.map((t) => t.id));
    let queue = ids.filter((id) => known.has(id));
    let at = queue.indexOf(startId);
    if (at < 0 || !queue.length) {
      get().notify("That song isn't in the library anymore.");
      return;
    }
    const fresh = playback.queueIds.length === 0;
    const useShuffle = fresh ? settings.shuffleDefault : playback.shuffle;
    if (useShuffle) {
      queue = shuffleAfter(queue, at);
      at = Math.max(0, queue.indexOf(startId));
    }
    if (fresh) {
      engine.setRepeat(settings.repeatDefault);
      engine.setSpeed(settings.speed);
    }
    void engine.playQueue(queue, at, useShuffle);
  },

  toggleFavorite: async (id) => {
    const current = get().tracks.find((t) => t.id === id);
    if (!current) return;
    const favorite = !current.favorite;
    set({ tracks: get().tracks.map((t) => (t.id === id ? { ...t, favorite } : t)) });
    try {
      await dbPatchTrack(id, { favorite });
    } catch {
      set({ tracks: get().tracks.map((t) => (t.id === id ? { ...t, favorite: current.favorite } : t)) });
      get().notify("Couldn't update favorites.");
    }
  },

  importFiles: async (files) => {
    const list = [...files].filter((file) => file.type.startsWith("audio/") || /\.(mp3|flac|wav|aac|m4a|ogg|opus)$/i.test(file.name));
    if (!list.length) {
      get().notify("No playable audio files in that selection.");
      return;
    }
    const size = get().settings.lightweightArt ? 280 : 480;
    let added = 0;
    let failed = 0;
    for (let i = 0; i < list.length; i++) {
      const file = list[i]!;
      set({ importing: { done: i, total: list.length } });
      try {
        const id = `file-${file.size}-${file.lastModified}-${file.name}`;
        const tags = await readId3(file);
        const named = titleFromName(file.name);
        const title = tags.title || named.title || "Unknown title";
        const artist = tags.artist || named.artist || "Unknown artist";
        const album = tags.album || "Unknown album";
        const relative = file.webkitRelativePath;
        const folder = relative.includes("/") ? relative.split("/").slice(-2, -1)[0] || "Imported" : "Imported";
        let art: Blob | null = null;
        if (tags.art) art = await downscaleImage(tags.art, size);
        if (!art) art = await paintCover(id, title, size);
        const duration = await durationOf(file);
        const existing = get().tracks.find((t) => t.id === id);
        const track: Omit<Track, "artUrl"> = {
          id,
          title,
          artist,
          album,
          folder,
          duration,
          trackNo: tags.trackNo ?? null,
          mime: file.type || "audio/*",
          addedAt: existing?.addedAt ?? Date.now(),
          playCount: existing?.playCount ?? 0,
          lastPlayed: existing?.lastPlayed ?? 0,
          lastPosition: existing?.lastPosition ?? 0,
          favorite: existing?.favorite ?? false,
          origin: "file",
        };
        await dbPutTrack(track, file, art);
        if (existing?.artUrl) URL.revokeObjectURL(existing.artUrl);
        const artUrl = art ? URL.createObjectURL(art) : null;
        const nextTrack: Track = { ...track, artUrl };
        set({
          tracks: existing ? get().tracks.map((t) => (t.id === id ? nextTrack : t)) : [...get().tracks, nextTrack],
        });
        added += 1;
      } catch {
        failed += 1;
      }
    }
    set({ importing: null });
    if (added && failed) get().notify(`Added ${added}. ${failed} could not be read.`);
    else if (added) get().notify(added === 1 ? "Added 1 song." : `Added ${added} songs.`);
    else get().notify("Couldn't read those files.");
  },

  restoreSketches: async () => {
    const size = get().settings.lightweightArt ? 280 : 480;
    const have = new Set(get().tracks.map((t) => t.id));
    for (const def of SKETCHES) {
      if (have.has(def.id)) continue;
      set({ preparing: def.title });
      try {
        const track = await writeSketch(def, size);
        set((s) => ({ tracks: [...s.tracks.filter((t) => t.id !== track.id), track] }));
      } catch {
        get().notify(`Couldn't prepare ${def.title}.`);
      }
    }
    set({ preparing: null });
  },

  removeTrack: async (id) => {
    const track = get().tracks.find((t) => t.id === id);
    try {
      await dbDeleteTrack(id);
      if (track?.artUrl) URL.revokeObjectURL(track.artUrl);
      const playlists = get().playlists.map((p) => ({ ...p, trackIds: p.trackIds.filter((x) => x !== id) }));
      for (const playlist of playlists) {
        if (get().playlists.find((p) => p.id === playlist.id)?.trackIds.includes(id)) await dbPutPlaylist(playlist);
      }
      set({
        tracks: get().tracks.filter((t) => t.id !== id),
        playlists,
        selected: get().selected.filter((x) => x !== id),
      });
      if (get().playback.queueIds.includes(id)) {
        const positions = get()
          .playback.queueIds.map((qid, index) => (qid === id ? index : -1))
          .filter((index) => index >= 0)
          .reverse();
        for (const position of positions) engine.removeAt(position);
      }
    } catch {
      get().notify("Couldn't remove that song.");
    }
  },

  clearLibrary: async () => {
    try {
      engine.clear();
      for (const track of get().tracks) if (track.artUrl) URL.revokeObjectURL(track.artUrl);
      await dbClearTracks();
      set({ tracks: [], playback: { ...EMPTY_PLAYBACK, speed: get().settings.speed, repeat: get().settings.repeatDefault }, playerOpen: false });
      get().notify("Library cleared.");
    } catch {
      get().notify("Couldn't clear the library.");
    }
  },

  createPlaylist: async (name, trackIds) => {
    const trimmed = name.trim();
    if (!trimmed) {
      get().notify("Name the playlist first.");
      return;
    }
    const playlist: Playlist = { id: uid("pl"), name: trimmed, createdAt: Date.now(), trackIds: [...new Set(trackIds)] };
    try {
      await dbPutPlaylist(playlist);
      set({ playlists: [...get().playlists, playlist], sheet: null });
      get().notify(`Saved “${trimmed}”.`);
    } catch {
      get().notify("Couldn't save the playlist.");
    }
  },

  renamePlaylist: async (id, name) => {
    const trimmed = name.trim();
    const current = get().playlists.find((p) => p.id === id);
    if (!current || !trimmed) return;
    const next = { ...current, name: trimmed };
    try {
      await dbPutPlaylist(next);
      set({ playlists: get().playlists.map((p) => (p.id === id ? next : p)) });
    } catch {
      get().notify("Couldn't rename the playlist.");
    }
  },

  deletePlaylist: async (id) => {
    try {
      await dbDeletePlaylist(id);
      set({ playlists: get().playlists.filter((p) => p.id !== id) });
      const screen = get().screen;
      if (screen.kind === "playlist" && screen.id === id) get().back();
      get().notify("Playlist deleted.");
    } catch {
      get().notify("Couldn't delete the playlist.");
    }
  },

  addToPlaylist: async (playlistId, trackIds) => {
    const current = get().playlists.find((p) => p.id === playlistId);
    if (!current) return;
    const trackIdSet = new Set(current.trackIds);
    for (const id of trackIds) trackIdSet.add(id);
    const next = { ...current, trackIds: [...trackIdSet] };
    try {
      await dbPutPlaylist(next);
      set({ playlists: get().playlists.map((p) => (p.id === playlistId ? next : p)), sheet: null, selecting: false, selected: [] });
      get().notify(`Added to ${next.name}.`);
    } catch {
      get().notify("Couldn't update the playlist.");
    }
  },

  removeFromPlaylist: async (playlistId, trackId) => {
    const current = get().playlists.find((p) => p.id === playlistId);
    if (!current) return;
    const next = { ...current, trackIds: current.trackIds.filter((id) => id !== trackId) };
    try {
      await dbPutPlaylist(next);
      set({ playlists: get().playlists.map((p) => (p.id === playlistId ? next : p)) });
    } catch {
      get().notify("Couldn't update the playlist.");
    }
  },

  moveInPlaylist: async (playlistId, from, to) => {
    const current = get().playlists.find((p) => p.id === playlistId);
    if (!current) return;
    if (from === to || from < 0 || to < 0 || from >= current.trackIds.length || to >= current.trackIds.length) return;
    const trackIds = [...current.trackIds];
    const [item] = trackIds.splice(from, 1);
    trackIds.splice(to, 0, item!);
    const next = { ...current, trackIds };
    set({ playlists: get().playlists.map((p) => (p.id === playlistId ? next : p)) });
    try {
      await dbPutPlaylist(next);
    } catch {
      set({ playlists: get().playlists.map((p) => (p.id === playlistId ? current : p)) });
      get().notify("Couldn't reorder the playlist.");
    }
  },

  toggleSelect: (id) => {
    const selected = get().selected.includes(id) ? get().selected.filter((x) => x !== id) : [...get().selected, id];
    set({ selected, selecting: true });
  },
  clearSelection: () => set({ selected: [], selecting: false }),
  setSelecting: (selecting) => set({ selecting, selected: selecting ? get().selected : [] }),

  setSleep: (minutes) => {
    window.clearTimeout(sleepTimer);
    if (!minutes) {
      set({ sleepUntil: null });
      return;
    }
    const sleepUntil = Date.now() + minutes * 60_000;
    set({ sleepUntil, sheet: null });
    sleepTimer = window.setTimeout(() => {
      engine.pause();
      set({ sleepUntil: null });
      get().notify("Sleep timer paused playback.");
    }, minutes * 60_000);
  },

  reloadArt: async () => {
    for (const track of get().tracks) if (track.artUrl) URL.revokeObjectURL(track.artUrl);
    await replaceTracks(set);
    get().notify("Artwork reloaded.");
  },
}));

async function replaceTracks(set: (partial: Partial<MusicState>) => void) {
  const tracks = await dbAllTracks();
  set({ tracks });
}

async function bootInner(set: (partial: Partial<MusicState> | ((s: MusicState) => Partial<MusicState>)) => void, get: () => MusicState) {
  const settings = loadSettings();
  const searchHistory = loadSearchHistory();
  set({ settings, searchHistory });
  document.documentElement.dataset.motion = settings.reduceMotion || window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "off" : "on";

  engine.attach({
    onPlayback: (playback) => set({ playback }),
    onSession: (session: Session) => saveSession(session),
    onProgressSave: (id, position) => {
      set((s) => ({
        tracks: s.tracks.map((t) => (t.id === id ? { ...t, lastPosition: position } : t)),
      }));
      void dbPatchTrack(id, { lastPosition: position }).catch(() => undefined);
    },
    onPlayed: (id) => {
      const now = Date.now();
      let playCount = 0;
      set((s) => ({
        tracks: s.tracks.map((t) => {
          if (t.id !== id) return t;
          playCount = t.playCount + 1;
          return { ...t, playCount, lastPlayed: now, lastPosition: 0 };
        }),
      }));
      void dbPatchTrack(id, { playCount, lastPlayed: now, lastPosition: 0 }).catch(() => undefined);
    },
    resolveTrack: (id) => {
      const track = get().tracks.find((t) => t.id === id);
      if (!track) return null;
      return { title: track.title, artist: track.artist, album: track.album, artUrl: track.artUrl };
    },
  });

  let tracks: Track[] = [];
  let playlists: Playlist[] = [];
  try {
    [tracks, playlists] = await Promise.all([dbAllTracks(), dbAllPlaylists()]);
  } catch {
    set({ ready: true, toast: "Couldn't open the saved library." });
    return;
  }
  set({ tracks, playlists, ready: true });

  if (tracks.length === 0) {
    const size = settings.lightweightArt ? 280 : 480;
    for (const def of SKETCHES) {
      set({ preparing: def.title, ready: true });
      try {
        const track = await writeSketch(def, size);
        set((s) => ({ tracks: [...s.tracks.filter((t) => t.id !== track.id), track], preparing: null }));
      } catch {
        set({ toast: `Couldn't prepare ${def.title}.`, preparing: null });
      }
    }
    set({ preparing: null, ready: true });
  }

  const session = loadSession();
  const known = new Set(get().tracks.map((t) => t.id));
  if (session && session.queueIds.some((id) => known.has(id))) {
    const queueIds = session.queueIds.filter((id) => known.has(id));
    const index = Math.max(0, Math.min(session.index, queueIds.length - 1));
    const autoplay = settings.resumeOnLaunch && session.wasPlaying;
    await engine.restore({ ...session, queueIds, index }, autoplay);
  } else {
    engine.setRepeat(settings.repeatDefault);
    engine.setSpeed(settings.speed);
  }

  if (!visibilityBound) {
    visibilityBound = true;
    document.addEventListener("visibilitychange", () => {
      if (document.hidden && get().settings.pauseWhenHidden) engine.pause();
    });
  }
}
