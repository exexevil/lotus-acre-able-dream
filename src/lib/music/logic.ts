import type { Playlist, SortKey, Track } from "@/lib/music/types";

export function formatClock(sec: number) {
  if (!Number.isFinite(sec) || sec < 0) sec = 0;
  const s = Math.floor(sec);
  const m = Math.floor(s / 60);
  const h = Math.floor(m / 60);
  const rs = s % 60;
  if (h > 0) return `${h}:${String(m % 60).padStart(2, "0")}:${String(rs).padStart(2, "0")}`;
  return `${m}:${String(rs).padStart(2, "0")}`;
}

export function albumKey(album: string, artist: string) {
  return `${album}\u0000${artist}`;
}

export function filterTracks(tracks: Track[], minDuration: number, hidden: string[]) {
  return tracks.filter((t) => {
    if (hidden.includes(t.folder)) return false;
    if (minDuration > 0 && t.duration > 0 && t.duration < minDuration) return false;
    return true;
  });
}

export function sortTracks(tracks: Track[], sort: SortKey, dir: "asc" | "desc") {
  const m = dir === "asc" ? 1 : -1;
  const text = (a: string, b: string) => a.localeCompare(b, undefined, { sensitivity: "base" }) * m;
  return [...tracks].sort((a, b) => {
    switch (sort) {
      case "artist":
        return text(a.artist, b.artist) || text(a.title, b.title);
      case "album":
        return text(a.album, b.album) || (a.trackNo ?? 999) - (b.trackNo ?? 999) || text(a.title, b.title);
      case "added":
        return (a.addedAt - b.addedAt) * m || text(a.title, b.title);
      case "duration":
        return (a.duration - b.duration) * m;
      case "plays":
        return (a.playCount - b.playCount) * m || text(a.title, b.title);
      default:
        return text(a.title, b.title);
    }
  });
}

export function shuffleAfter(ids: string[], index: number) {
  const head = ids.slice(0, index + 1);
  const rest = ids.slice(index + 1);
  for (let i = rest.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    const tmp = rest[i];
    rest[i] = rest[j]!;
    rest[j] = tmp!;
  }
  return [...head, ...rest];
}

export function insertAfter(ids: string[], index: number, id: string) {
  const without = ids.filter((x) => x !== id);
  const at = Math.min(without.length, Math.max(0, index + 1));
  const current = without[index];
  const next = [...without];
  const insertAt = current ? without.indexOf(current) + 1 : at;
  next.splice(insertAt, 0, id);
  return next;
}

export function moveItem(ids: string[], from: number, to: number) {
  if (from === to || from < 0 || to < 0 || from >= ids.length || to >= ids.length) return ids;
  const next = [...ids];
  const [item] = next.splice(from, 1);
  next.splice(to, 0, item!);
  return next;
}

export type AlbumGroup = { album: string; artist: string; tracks: Track[] };
export type ArtistGroup = { artist: string; tracks: Track[]; albums: number };

export function groupAlbums(tracks: Track[]): AlbumGroup[] {
  const map = new Map<string, AlbumGroup>();
  for (const t of tracks) {
    const key = albumKey(t.album, t.artist);
    const found = map.get(key);
    if (found) found.tracks.push(t);
    else map.set(key, { album: t.album, artist: t.artist, tracks: [t] });
  }
  return [...map.values()].sort((a, b) => a.album.localeCompare(b.album, undefined, { sensitivity: "base" }));
}

export function groupArtists(tracks: Track[]): ArtistGroup[] {
  const map = new Map<string, Track[]>();
  for (const t of tracks) {
    const list = map.get(t.artist);
    if (list) list.push(t);
    else map.set(t.artist, [t]);
  }
  return [...map.entries()]
    .map(([artist, list]) => ({
      artist,
      tracks: list,
      albums: new Set(list.map((t) => t.album)).size,
    }))
    .sort((a, b) => a.artist.localeCompare(b.artist, undefined, { sensitivity: "base" }));
}

export function groupFolders(tracks: Track[]) {
  const map = new Map<string, Track[]>();
  for (const t of tracks) {
    const list = map.get(t.folder);
    if (list) list.push(t);
    else map.set(t.folder, [t]);
  }
  return [...map.entries()]
    .map(([folder, list]) => ({ folder, tracks: list }))
    .sort((a, b) => a.folder.localeCompare(b.folder, undefined, { sensitivity: "base" }));
}

export function inProgress(t: Track) {
  return t.lastPosition > 5 && t.duration > 0 && t.duration - t.lastPosition > 8;
}

export function continueTracks(tracks: Track[]) {
  return tracks.filter(inProgress).sort((a, b) => b.lastPlayed - a.lastPlayed);
}

export function recentTracks(tracks: Track[]) {
  return tracks.filter((t) => t.lastPlayed > 0).sort((a, b) => b.lastPlayed - a.lastPlayed);
}

export function addedTracks(tracks: Track[]) {
  return [...tracks].sort((a, b) => b.addedAt - a.addedAt);
}

export function mostTracks(tracks: Track[]) {
  return [...tracks].sort((a, b) => b.playCount - a.playCount || b.lastPlayed - a.lastPlayed);
}

export function searchLibrary(query: string, tracks: Track[], playlists: Playlist[]) {
  const q = query.trim().toLowerCase();
  if (!q) {
    return { tracks: [], albums: [] as AlbumGroup[], artists: [] as string[], playlists: [] as Playlist[], folders: [] as string[] };
  }
  const hit = (s: string) => s.toLowerCase().includes(q);
  const foundTracks = tracks.filter((t) => hit(t.title) || hit(t.artist) || hit(t.album)).slice(0, 8);
  const albums = groupAlbums(tracks.filter((t) => hit(t.album) || hit(t.artist))).slice(0, 6);
  const artists = [...new Set(tracks.filter((t) => hit(t.artist)).map((t) => t.artist))].slice(0, 6);
  const foundPlaylists = playlists.filter((p) => hit(p.name)).slice(0, 6);
  const folders = [...new Set(tracks.filter((t) => hit(t.folder)).map((t) => t.folder))].slice(0, 6);
  return { tracks: foundTracks, albums, artists, playlists: foundPlaylists, folders };
}

export function greeting(now = new Date()) {
  const h = now.getHours();
  if (h < 5) return "Still listening";
  if (h < 12) return "Good morning";
  if (h < 17) return "Good afternoon";
  return "Good evening";
}

export function speedLabel(speed: number) {
  return `${speed}×`.replace(".0×", "×").replace("1×", "1×");
}
