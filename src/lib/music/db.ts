import type { Playlist, Session, Settings, Track } from "@/lib/music/types";
import { DEFAULT_SETTINGS } from "@/lib/music/types";

const DB_NAME = "velour";
const DB_VERSION = 1;
const SETTINGS_KEY = "velour-settings";
const SESSION_KEY = "velour-session";
const SEARCH_KEY = "velour-search";

type Row = Omit<Track, "artUrl"> & { art: Blob | null };

function openDb() {
  return new Promise<IDBDatabase>((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains("tracks")) db.createObjectStore("tracks", { keyPath: "id" });
      if (!db.objectStoreNames.contains("audio")) db.createObjectStore("audio");
      if (!db.objectStoreNames.contains("playlists")) db.createObjectStore("playlists", { keyPath: "id" });
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error ?? new Error("Could not open the library."));
  });
}

function txDone(tx: IDBTransaction) {
  return new Promise<void>((resolve, reject) => {
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error ?? new Error("Library write failed."));
    tx.onabort = () => reject(tx.error ?? new Error("Library write aborted."));
  });
}

export async function dbAllTracks(): Promise<Track[]> {
  const db = await openDb();
  const rows = await new Promise<Row[]>((resolve, reject) => {
    const tx = db.transaction("tracks", "readonly");
    const req = tx.objectStore("tracks").getAll();
    req.onsuccess = () => resolve((req.result as Row[]) ?? []);
    req.onerror = () => reject(req.error);
  });
  db.close();
  return rows.map((row) => {
    const { art, ...meta } = row;
    return { ...meta, artUrl: art ? URL.createObjectURL(art) : null };
  });
}

export async function dbGetAudio(id: string): Promise<Blob | null> {
  const db = await openDb();
  const blob = await new Promise<Blob | null>((resolve, reject) => {
    const tx = db.transaction("audio", "readonly");
    const req = tx.objectStore("audio").get(id);
    req.onsuccess = () => resolve((req.result as Blob | undefined) ?? null);
    req.onerror = () => reject(req.error);
  });
  db.close();
  return blob;
}

export async function dbPutTrack(track: Omit<Track, "artUrl">, audio: Blob, art: Blob | null) {
  const db = await openDb();
  const tx = db.transaction(["tracks", "audio"], "readwrite");
  tx.objectStore("tracks").put({ ...track, art });
  tx.objectStore("audio").put(audio, track.id);
  await txDone(tx);
  db.close();
}

export async function dbPatchTrack(id: string, patch: Partial<Omit<Track, "artUrl" | "id">>) {
  const db = await openDb();
  const tx = db.transaction("tracks", "readwrite");
  const store = tx.objectStore("tracks");
  const current = await new Promise<Row | undefined>((resolve, reject) => {
    const req = store.get(id);
    req.onsuccess = () => resolve(req.result as Row | undefined);
    req.onerror = () => reject(req.error);
  });
  if (!current) {
    db.close();
    return;
  }
  store.put({ ...current, ...patch, id });
  await txDone(tx);
  db.close();
}

export async function dbDeleteTrack(id: string) {
  const db = await openDb();
  const tx = db.transaction(["tracks", "audio"], "readwrite");
  tx.objectStore("tracks").delete(id);
  tx.objectStore("audio").delete(id);
  await txDone(tx);
  db.close();
}

export async function dbClearTracks() {
  const db = await openDb();
  const tx = db.transaction(["tracks", "audio"], "readwrite");
  tx.objectStore("tracks").clear();
  tx.objectStore("audio").clear();
  await txDone(tx);
  db.close();
}

export async function dbAllPlaylists(): Promise<Playlist[]> {
  const db = await openDb();
  const rows = await new Promise<Playlist[]>((resolve, reject) => {
    const tx = db.transaction("playlists", "readonly");
    const req = tx.objectStore("playlists").getAll();
    req.onsuccess = () => resolve((req.result as Playlist[]) ?? []);
    req.onerror = () => reject(req.error);
  });
  db.close();
  return rows.sort((a, b) => a.createdAt - b.createdAt);
}

export async function dbPutPlaylist(playlist: Playlist) {
  const db = await openDb();
  const tx = db.transaction("playlists", "readwrite");
  tx.objectStore("playlists").put(playlist);
  await txDone(tx);
  db.close();
}

export async function dbDeletePlaylist(id: string) {
  const db = await openDb();
  const tx = db.transaction("playlists", "readwrite");
  tx.objectStore("playlists").delete(id);
  await txDone(tx);
  db.close();
}

export function loadSettings(): Settings {
  try {
    const raw = localStorage.getItem(SETTINGS_KEY);
    if (!raw) return { ...DEFAULT_SETTINGS };
    const parsed = JSON.parse(raw) as Partial<Settings>;
    return { ...DEFAULT_SETTINGS, ...parsed, homeSections: parsed.homeSections ?? DEFAULT_SETTINGS.homeSections, navItems: parsed.navItems?.length ? parsed.navItems : DEFAULT_SETTINGS.navItems };
  } catch {
    return { ...DEFAULT_SETTINGS };
  }
}

export function saveSettings(settings: Settings) {
  localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
}

export function loadSession(): Session | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY);
    if (!raw) return null;
    return JSON.parse(raw) as Session;
  } catch {
    return null;
  }
}

export function saveSession(session: Session) {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session));
}

export function loadSearchHistory(): string[] {
  try {
    const raw = localStorage.getItem(SEARCH_KEY);
    const list = raw ? (JSON.parse(raw) as string[]) : [];
    return Array.isArray(list) ? list.slice(0, 8) : [];
  } catch {
    return [];
  }
}

export function saveSearchHistory(items: string[]) {
  localStorage.setItem(SEARCH_KEY, JSON.stringify(items.slice(0, 8)));
}
