import { r as __toESM } from "../_runtime.mjs";
import { Wt as require_react, y as require_jsx_runtime } from "../_libs/@tanstack/react-router+[...].mjs";
import { C as Check, S as ChevronDown, T as ArrowDown, _ as House, a as SkipForward, b as Ellipsis, c as Settings, d as Repeat1, f as Plus, g as ListMusic, h as Music2, i as SlidersHorizontal, l as Search, m as Pause, o as SkipBack, p as Play, r as Square, s as Shuffle, t as Users, u as Repeat, v as Heart, w as ArrowUp, x as Disc3, y as Folder } from "../_libs/lucide-react.mjs";
import { t as create } from "../_libs/zustand.mjs";
import { t as clsx } from "../_libs/clsx.mjs";
import { t as twMerge } from "../_libs/tailwind-merge.mjs";
// node_modules/.nitro/vite/services/ssr/assets/routes-DtO1yB6Y.js
var import_react = /* @__PURE__ */ __toESM(require_react());
var import_jsx_runtime = require_jsx_runtime();
var SPEEDS = [
	.75,
	1,
	1.25,
	1.5,
	2
];
var NAV_CATALOG = [
	{
		id: "home",
		label: "Home"
	},
	{
		id: "songs",
		label: "Songs"
	},
	{
		id: "albums",
		label: "Albums"
	},
	{
		id: "artists",
		label: "Artists"
	},
	{
		id: "folders",
		label: "Folders"
	},
	{
		id: "playlists",
		label: "Playlists"
	},
	{
		id: "favorites",
		label: "Favorites"
	},
	{
		id: "search",
		label: "Search"
	}
];
var HOME_CATALOG = [
	{
		id: "continue",
		label: "Continue listening"
	},
	{
		id: "recent",
		label: "Recently played"
	},
	{
		id: "added",
		label: "Recently added"
	},
	{
		id: "most",
		label: "Most played"
	},
	{
		id: "favorites",
		label: "Favorites"
	},
	{
		id: "playlists",
		label: "Playlists"
	},
	{
		id: "albums",
		label: "Albums"
	},
	{
		id: "artists",
		label: "Artists"
	}
];
var DEFAULT_SETTINGS = {
	panel: .82,
	surfaceStyle: "translucent",
	accent: "brass",
	dynamicColor: true,
	cardRadius: 20,
	artRadius: 18,
	density: "comfortable",
	textScale: "default",
	homeSections: [
		"continue",
		"recent",
		"albums",
		"artists",
		"playlists"
	],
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
	miniOpacity: .78,
	miniNext: true,
	miniProgress: true,
	miniGradient: true,
	miniCompact: false,
	navItems: [
		"home",
		"songs",
		"albums",
		"playlists",
		"search"
	],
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
	sortDir: "asc"
};
var DB_NAME = "velour";
var DB_VERSION = 1;
var SETTINGS_KEY = "velour-settings";
var SESSION_KEY = "velour-session";
var SEARCH_KEY = "velour-search";
function openDb() {
	return new Promise((resolve, reject) => {
		const req = indexedDB.open(DB_NAME, DB_VERSION);
		req.onupgradeneeded = () => {
			const db = req.result;
			if (!db.objectStoreNames.contains("tracks")) db.createObjectStore("tracks", { keyPath: "id" });
			if (!db.objectStoreNames.contains("audio")) db.createObjectStore("audio");
			if (!db.objectStoreNames.contains("playlists")) db.createObjectStore("playlists", { keyPath: "id" });
		};
		req.onsuccess = () => resolve(req.result);
		req.onerror = () => reject(req.error ?? /* @__PURE__ */ new Error("Could not open the library."));
	});
}
function txDone(tx) {
	return new Promise((resolve, reject) => {
		tx.oncomplete = () => resolve();
		tx.onerror = () => reject(tx.error ?? /* @__PURE__ */ new Error("Library write failed."));
		tx.onabort = () => reject(tx.error ?? /* @__PURE__ */ new Error("Library write aborted."));
	});
}
async function dbAllTracks() {
	const db = await openDb();
	const rows = await new Promise((resolve, reject) => {
		const req = db.transaction("tracks", "readonly").objectStore("tracks").getAll();
		req.onsuccess = () => resolve(req.result ?? []);
		req.onerror = () => reject(req.error);
	});
	db.close();
	return rows.map((row) => {
		const { art, ...meta } = row;
		return {
			...meta,
			artUrl: art ? URL.createObjectURL(art) : null
		};
	});
}
async function dbGetAudio(id) {
	const db = await openDb();
	const blob = await new Promise((resolve, reject) => {
		const req = db.transaction("audio", "readonly").objectStore("audio").get(id);
		req.onsuccess = () => resolve(req.result ?? null);
		req.onerror = () => reject(req.error);
	});
	db.close();
	return blob;
}
async function dbPutTrack(track, audio, art) {
	const db = await openDb();
	const tx = db.transaction(["tracks", "audio"], "readwrite");
	tx.objectStore("tracks").put({
		...track,
		art
	});
	tx.objectStore("audio").put(audio, track.id);
	await txDone(tx);
	db.close();
}
async function dbPatchTrack(id, patch) {
	const db = await openDb();
	const tx = db.transaction("tracks", "readwrite");
	const store = tx.objectStore("tracks");
	const current = await new Promise((resolve, reject) => {
		const req = store.get(id);
		req.onsuccess = () => resolve(req.result);
		req.onerror = () => reject(req.error);
	});
	if (!current) {
		db.close();
		return;
	}
	store.put({
		...current,
		...patch,
		id
	});
	await txDone(tx);
	db.close();
}
async function dbDeleteTrack(id) {
	const db = await openDb();
	const tx = db.transaction(["tracks", "audio"], "readwrite");
	tx.objectStore("tracks").delete(id);
	tx.objectStore("audio").delete(id);
	await txDone(tx);
	db.close();
}
async function dbClearTracks() {
	const db = await openDb();
	const tx = db.transaction(["tracks", "audio"], "readwrite");
	tx.objectStore("tracks").clear();
	tx.objectStore("audio").clear();
	await txDone(tx);
	db.close();
}
async function dbAllPlaylists() {
	const db = await openDb();
	const rows = await new Promise((resolve, reject) => {
		const req = db.transaction("playlists", "readonly").objectStore("playlists").getAll();
		req.onsuccess = () => resolve(req.result ?? []);
		req.onerror = () => reject(req.error);
	});
	db.close();
	return rows.sort((a, b) => a.createdAt - b.createdAt);
}
async function dbPutPlaylist(playlist) {
	const db = await openDb();
	const tx = db.transaction("playlists", "readwrite");
	tx.objectStore("playlists").put(playlist);
	await txDone(tx);
	db.close();
}
async function dbDeletePlaylist(id) {
	const db = await openDb();
	const tx = db.transaction("playlists", "readwrite");
	tx.objectStore("playlists").delete(id);
	await txDone(tx);
	db.close();
}
function loadSettings() {
	try {
		const raw = localStorage.getItem(SETTINGS_KEY);
		if (!raw) return { ...DEFAULT_SETTINGS };
		const parsed = JSON.parse(raw);
		return {
			...DEFAULT_SETTINGS,
			...parsed,
			homeSections: parsed.homeSections ?? DEFAULT_SETTINGS.homeSections,
			navItems: parsed.navItems?.length ? parsed.navItems : DEFAULT_SETTINGS.navItems
		};
	} catch {
		return { ...DEFAULT_SETTINGS };
	}
}
function saveSettings(settings) {
	localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
}
function loadSession() {
	try {
		const raw = localStorage.getItem(SESSION_KEY);
		if (!raw) return null;
		return JSON.parse(raw);
	} catch {
		return null;
	}
}
function saveSession(session) {
	localStorage.setItem(SESSION_KEY, JSON.stringify(session));
}
function loadSearchHistory() {
	try {
		const raw = localStorage.getItem(SEARCH_KEY);
		const list = raw ? JSON.parse(raw) : [];
		return Array.isArray(list) ? list.slice(0, 8) : [];
	} catch {
		return [];
	}
}
function saveSearchHistory(items) {
	localStorage.setItem(SEARCH_KEY, JSON.stringify(items.slice(0, 8)));
}
function formatClock(sec) {
	if (!Number.isFinite(sec) || sec < 0) sec = 0;
	const s = Math.floor(sec);
	const m = Math.floor(s / 60);
	const h = Math.floor(m / 60);
	const rs = s % 60;
	if (h > 0) return `${h}:${String(m % 60).padStart(2, "0")}:${String(rs).padStart(2, "0")}`;
	return `${m}:${String(rs).padStart(2, "0")}`;
}
function albumKey(album, artist) {
	return `${album}\u0000${artist}`;
}
function filterTracks(tracks, minDuration, hidden) {
	return tracks.filter((t) => {
		if (hidden.includes(t.folder)) return false;
		if (minDuration > 0 && t.duration > 0 && t.duration < minDuration) return false;
		return true;
	});
}
function sortTracks(tracks, sort, dir) {
	const m = dir === "asc" ? 1 : -1;
	const text = (a, b) => a.localeCompare(b, void 0, { sensitivity: "base" }) * m;
	return [...tracks].sort((a, b) => {
		switch (sort) {
			case "artist": return text(a.artist, b.artist) || text(a.title, b.title);
			case "album": return text(a.album, b.album) || (a.trackNo ?? 999) - (b.trackNo ?? 999) || text(a.title, b.title);
			case "added": return (a.addedAt - b.addedAt) * m || text(a.title, b.title);
			case "duration": return (a.duration - b.duration) * m;
			case "plays": return (a.playCount - b.playCount) * m || text(a.title, b.title);
			default: return text(a.title, b.title);
		}
	});
}
function shuffleAfter(ids, index) {
	const head = ids.slice(0, index + 1);
	const rest = ids.slice(index + 1);
	for (let i = rest.length - 1; i > 0; i--) {
		const j = Math.floor(Math.random() * (i + 1));
		const tmp = rest[i];
		rest[i] = rest[j];
		rest[j] = tmp;
	}
	return [...head, ...rest];
}
function groupAlbums(tracks) {
	const map = /* @__PURE__ */ new Map();
	for (const t of tracks) {
		const key = albumKey(t.album, t.artist);
		const found = map.get(key);
		if (found) found.tracks.push(t);
		else map.set(key, {
			album: t.album,
			artist: t.artist,
			tracks: [t]
		});
	}
	return [...map.values()].sort((a, b) => a.album.localeCompare(b.album, void 0, { sensitivity: "base" }));
}
function groupArtists(tracks) {
	const map = /* @__PURE__ */ new Map();
	for (const t of tracks) {
		const list = map.get(t.artist);
		if (list) list.push(t);
		else map.set(t.artist, [t]);
	}
	return [...map.entries()].map(([artist, list]) => ({
		artist,
		tracks: list,
		albums: new Set(list.map((t) => t.album)).size
	})).sort((a, b) => a.artist.localeCompare(b.artist, void 0, { sensitivity: "base" }));
}
function groupFolders(tracks) {
	const map = /* @__PURE__ */ new Map();
	for (const t of tracks) {
		const list = map.get(t.folder);
		if (list) list.push(t);
		else map.set(t.folder, [t]);
	}
	return [...map.entries()].map(([folder, list]) => ({
		folder,
		tracks: list
	})).sort((a, b) => a.folder.localeCompare(b.folder, void 0, { sensitivity: "base" }));
}
function inProgress(t) {
	return t.lastPosition > 5 && t.duration > 0 && t.duration - t.lastPosition > 8;
}
function continueTracks(tracks) {
	return tracks.filter(inProgress).sort((a, b) => b.lastPlayed - a.lastPlayed);
}
function recentTracks(tracks) {
	return tracks.filter((t) => t.lastPlayed > 0).sort((a, b) => b.lastPlayed - a.lastPlayed);
}
function addedTracks(tracks) {
	return [...tracks].sort((a, b) => b.addedAt - a.addedAt);
}
function mostTracks(tracks) {
	return [...tracks].sort((a, b) => b.playCount - a.playCount || b.lastPlayed - a.lastPlayed);
}
function searchLibrary(query, tracks, playlists) {
	const q = query.trim().toLowerCase();
	if (!q) return {
		tracks: [],
		albums: [],
		artists: [],
		playlists: [],
		folders: []
	};
	const hit = (s) => s.toLowerCase().includes(q);
	return {
		tracks: tracks.filter((t) => hit(t.title) || hit(t.artist) || hit(t.album)).slice(0, 8),
		albums: groupAlbums(tracks.filter((t) => hit(t.album) || hit(t.artist))).slice(0, 6),
		artists: [...new Set(tracks.filter((t) => hit(t.artist)).map((t) => t.artist))].slice(0, 6),
		playlists: playlists.filter((p) => hit(p.name)).slice(0, 6),
		folders: [...new Set(tracks.filter((t) => hit(t.folder)).map((t) => t.folder))].slice(0, 6)
	};
}
function greeting(now = /* @__PURE__ */ new Date()) {
	const h = now.getHours();
	if (h < 5) return "Still listening";
	if (h < 12) return "Good morning";
	if (h < 17) return "Good afternoon";
	return "Good evening";
}
var audio = null;
var queueIds = [];
var index = 0;
var shuffle = false;
var repeat = "off";
var speed = 1;
var playing = false;
var error = null;
var objectUrl = null;
var handlers = null;
var progress = 0;
var progressListeners = /* @__PURE__ */ new Set();
var lastSavedAt = 0;
var loadToken = 0;
var pendingSeek = null;
var countedId = null;
function emitProgress(value) {
	if (value !== 0 && Math.abs(value - progress) < .05) return;
	progress = value;
	progressListeners.forEach((listener) => listener());
}
function playback() {
	return {
		trackId: queueIds[index] ?? null,
		queueIds: [...queueIds],
		index,
		shuffle,
		repeat,
		speed,
		playing,
		error
	};
}
function persist() {
	handlers?.onSession({
		queueIds: [...queueIds],
		index,
		position: audio?.currentTime || progress || 0,
		shuffle,
		repeat,
		speed,
		wasPlaying: playing
	});
}
function emit() {
	handlers?.onPlayback(playback());
	persist();
	syncSession();
}
function syncSession() {
	if (!("mediaSession" in navigator)) return;
	const id = queueIds[index];
	const meta = id ? handlers?.resolveTrack(id) : null;
	if (!meta) {
		navigator.mediaSession.playbackState = "none";
		return;
	}
	const artwork = meta.artUrl ? [{
		src: meta.artUrl,
		sizes: "480x480",
		type: "image/jpeg"
	}] : [];
	navigator.mediaSession.metadata = new MediaMetadata({
		title: meta.title,
		artist: meta.artist,
		album: meta.album,
		artwork
	});
	navigator.mediaSession.playbackState = playing ? "playing" : "paused";
}
function bindSessionActions() {
	if (!("mediaSession" in navigator)) return;
	const set = (action, fn) => {
		try {
			navigator.mediaSession.setActionHandler(action, fn);
		} catch {}
	};
	set("play", () => void engine.toggle());
	set("pause", () => engine.pause());
	set("previoustrack", () => void engine.previous());
	set("nexttrack", () => void engine.next());
	set("seekto", (details) => {
		if (details.seekTime != null) engine.seek(details.seekTime);
	});
}
function ensureAudio() {
	if (audio) return audio;
	const el = new Audio();
	el.preload = "auto";
	el.setAttribute("playsinline", "true");
	el.preservesPitch = true;
	el.style.cssText = "position:fixed;width:0;height:0;opacity:0;pointer-events:none";
	document.body.appendChild(el);
	el.ontimeupdate = () => {
		const t = el.currentTime || 0;
		emitProgress(t);
		const id = queueIds[index];
		if (!id) return;
		const now = Date.now();
		if (now - lastSavedAt > 5e3) {
			lastSavedAt = now;
			handlers?.onProgressSave(id, t);
			persist();
		}
	};
	el.onseeked = () => emitProgress(el.currentTime || 0);
	el.onplay = () => {
		playing = true;
		error = null;
		emit();
	};
	el.onpause = () => {
		if (el.ended) return;
		playing = false;
		const id = queueIds[index];
		if (id) handlers?.onProgressSave(id, el.currentTime || 0);
		emit();
	};
	el.onended = () => {
		const id = queueIds[index];
		if (id) handlers?.onProgressSave(id, 0);
		if (repeat === "one" && queueIds.length) {
			el.currentTime = 0;
			el.play().catch(() => {
				playing = false;
				emit();
			});
			return;
		}
		if (index < queueIds.length - 1) {
			index += 1;
			loadCurrent(true);
			return;
		}
		if (repeat === "all" && queueIds.length) {
			index = 0;
			loadCurrent(true);
			return;
		}
		playing = false;
		emit();
	};
	el.onerror = () => {
		error = "This audio couldn't be played.";
		playing = false;
		emit();
	};
	audio = el;
	return el;
}
async function loadCurrent(autoplay) {
	const el = ensureAudio();
	const id = queueIds[index];
	const token = ++loadToken;
	if (!id) {
		el.pause();
		playing = false;
		emit();
		return;
	}
	const blob = await dbGetAudio(id);
	if (token !== loadToken) return;
	if (!blob) {
		error = "This audio is no longer available.";
		playing = false;
		emit();
		if (autoplay && index < queueIds.length - 1) {
			index += 1;
			await loadCurrent(true);
		}
		return;
	}
	if (objectUrl) URL.revokeObjectURL(objectUrl);
	objectUrl = URL.createObjectURL(blob);
	error = null;
	el.src = objectUrl;
	el.playbackRate = speed;
	emitProgress(0);
	if (countedId !== id) {
		countedId = id;
		handlers?.onPlayed(id);
	}
	const seekTo = pendingSeek;
	pendingSeek = null;
	if (seekTo != null && seekTo > 0) {
		const apply = () => {
			try {
				el.currentTime = Math.min(seekTo, Number.isFinite(el.duration) ? Math.max(0, el.duration - .25) : seekTo);
			} catch {}
			el.removeEventListener("loadedmetadata", apply);
		};
		el.addEventListener("loadedmetadata", apply);
	}
	emit();
	if (!autoplay) return;
	try {
		await el.play();
		playing = true;
	} catch {
		playing = false;
		error = null;
	}
	emit();
}
var engine = {
	attach(next) {
		handlers = next;
		bindSessionActions();
	},
	getProgress() {
		return progress;
	},
	subscribeProgress(listener) {
		progressListeners.add(listener);
		return () => progressListeners.delete(listener);
	},
	playback,
	async playQueue(ids, startIndex, nextShuffle) {
		queueIds = ids.filter(Boolean);
		if (!queueIds.length) return;
		index = Math.max(0, Math.min(startIndex, queueIds.length - 1));
		shuffle = nextShuffle;
		countedId = null;
		pendingSeek = null;
		await loadCurrent(true);
	},
	async restore(session, autoplay) {
		queueIds = session.queueIds.filter(Boolean);
		if (!queueIds.length) return;
		index = Math.max(0, Math.min(session.index, queueIds.length - 1));
		shuffle = session.shuffle;
		repeat = session.repeat;
		speed = session.speed;
		pendingSeek = session.position;
		countedId = queueIds[index] ?? null;
		await loadCurrent(autoplay);
	},
	async toggle() {
		const el = ensureAudio();
		if (!queueIds.length) return;
		if (!el.src) {
			await loadCurrent(true);
			return;
		}
		if (el.paused) try {
			await el.play();
			playing = true;
			error = null;
		} catch {
			playing = false;
			error = "Playback was blocked. Tap play again.";
		}
		else {
			el.pause();
			playing = false;
		}
		emit();
	},
	pause() {
		audio?.pause();
		playing = false;
		emit();
	},
	async next() {
		if (!queueIds.length) return;
		if (index < queueIds.length - 1) index += 1;
		else if (repeat === "all") index = 0;
		else return;
		countedId = null;
		await loadCurrent(true);
	},
	async previous() {
		const el = ensureAudio();
		if ((el.currentTime || 0) > 3) {
			el.currentTime = 0;
			emitProgress(0);
			const id = queueIds[index];
			if (id) handlers?.onProgressSave(id, 0);
			return;
		}
		if (index > 0) {
			index -= 1;
			countedId = null;
			await loadCurrent(true);
			return;
		}
		el.currentTime = 0;
		emitProgress(0);
	},
	seek(time) {
		const el = ensureAudio();
		if (!Number.isFinite(time)) return;
		const next = Math.max(0, time);
		try {
			el.currentTime = next;
		} catch {
			pendingSeek = next;
		}
		emitProgress(next);
		const id = queueIds[index];
		if (id) handlers?.onProgressSave(id, next);
	},
	setSpeed(value) {
		speed = value;
		if (audio) audio.playbackRate = value;
		emit();
	},
	setRepeat(mode) {
		repeat = mode;
		emit();
	},
	setShuffle(on) {
		shuffle = on;
		if (on && queueIds.length > 1) {
			const current = queueIds[index];
			queueIds = shuffleAfter(queueIds, index);
			index = Math.max(0, queueIds.indexOf(current ?? ""));
		}
		emit();
	},
	playNext(id) {
		if (!queueIds.length) {
			queueIds = [id];
			index = 0;
			countedId = null;
			loadCurrent(true);
			return;
		}
		const without = queueIds.filter((item) => item !== id);
		const at = Math.min(without.length, index + 1);
		without.splice(at, 0, id);
		queueIds = without;
		if (index >= queueIds.length) index = queueIds.length - 1;
		emit();
	},
	enqueue(id) {
		if (!queueIds.length) {
			queueIds = [id];
			index = 0;
			countedId = null;
			loadCurrent(false);
			return true;
		}
		if (queueIds.includes(id)) return false;
		queueIds = [...queueIds, id];
		emit();
		return true;
	},
	removeAt(position) {
		if (position < 0 || position >= queueIds.length) return;
		const current = position === index;
		queueIds = queueIds.filter((_, i) => i !== position);
		if (!queueIds.length) {
			this.clear();
			return;
		}
		if (position < index) index -= 1;
		if (current) {
			index = Math.min(position, queueIds.length - 1);
			countedId = null;
			loadCurrent(playing);
			return;
		}
		emit();
	},
	move(from, to) {
		if (from === to || from < 0 || to < 0 || from >= queueIds.length || to >= queueIds.length) return;
		const current = queueIds[index];
		const next = [...queueIds];
		const [item] = next.splice(from, 1);
		next.splice(to, 0, item);
		queueIds = next;
		index = Math.max(0, queueIds.indexOf(current ?? ""));
		emit();
	},
	clear() {
		queueIds = [];
		index = 0;
		playing = false;
		error = null;
		loadToken += 1;
		audio?.pause();
		if (audio) {
			audio.removeAttribute("src");
			audio.load();
		}
		if (objectUrl) URL.revokeObjectURL(objectUrl);
		objectUrl = null;
		emitProgress(0);
		emit();
	}
};
var NAMED = {
	"sketch-brass": {
		a: "#140e0b",
		b: "#6a3d1c",
		c: "#e0a15c",
		motif: "ring"
	},
	"sketch-night": {
		a: "#0b1016",
		b: "#1c3d57",
		c: "#d5c6ae",
		motif: "bars"
	},
	"sketch-tide": {
		a: "#0e1211",
		b: "#1a3330",
		c: "#e4d2b0",
		motif: "horizon"
	},
	"sketch-lantern": {
		a: "#120c0a",
		b: "#6a341c",
		c: "#f0c27a",
		motif: "lantern"
	}
};
var FALLBACK = [
	{
		a: "#12110f",
		b: "#3d3428",
		c: "#e0a15c",
		motif: "ring"
	},
	{
		a: "#101216",
		b: "#243044",
		c: "#97c0d4",
		motif: "bars"
	},
	{
		a: "#101311",
		b: "#24302a",
		c: "#9cba90",
		motif: "horizon"
	},
	{
		a: "#161110",
		b: "#4a2c28",
		c: "#e0a09a",
		motif: "lantern"
	}
];
function hash(s) {
	let h = 0x811c9dc5;
	for (let i = 0; i < s.length; i++) {
		h ^= s.charCodeAt(i);
		h = Math.imul(h, 16777619);
	}
	return h >>> 0;
}
function lookFor(id, title) {
	return NAMED[id] ?? FALLBACK[hash(title + id) % FALLBACK.length];
}
function paintCover(id, title, size = 480) {
	const look = lookFor(id, title);
	const c = document.createElement("canvas");
	c.width = size;
	c.height = size;
	const g = c.getContext("2d");
	if (!g) return Promise.resolve(new Blob());
	const grd = g.createLinearGradient(0, 0, size, size);
	grd.addColorStop(0, look.a);
	grd.addColorStop(1, look.b);
	g.fillStyle = grd;
	g.fillRect(0, 0, size, size);
	g.globalAlpha = .9;
	if (look.motif === "ring") {
		g.strokeStyle = look.c;
		g.lineWidth = size * .012;
		g.beginPath();
		g.arc(size * .62, size * .4, size * .28, 0, Math.PI * 2);
		g.stroke();
		g.globalAlpha = .35;
		g.beginPath();
		g.arc(size * .34, size * .68, size * .16, 0, Math.PI * 2);
		g.stroke();
	} else if (look.motif === "bars") {
		g.fillStyle = look.c;
		g.globalAlpha = .8;
		for (let i = 0; i < 5; i++) {
			const h = size * (.18 + (hash(id) >> i) % 40 / 100);
			g.fillRect(size * (.18 + i * .13), size * .72 - h, size * .07, h);
		}
	} else if (look.motif === "horizon") {
		g.strokeStyle = look.c;
		g.lineWidth = size * .008;
		g.beginPath();
		g.moveTo(0, size * .62);
		g.lineTo(size, size * .62);
		g.stroke();
		g.globalAlpha = .25;
		g.fillStyle = look.c;
		g.fillRect(0, size * .62, size, size * .38);
	} else {
		const glow = g.createRadialGradient(size * .5, size * .46, size * .02, size * .5, size * .48, size * .34);
		glow.addColorStop(0, look.c);
		glow.addColorStop(1, "transparent");
		g.fillStyle = glow;
		g.beginPath();
		g.arc(size * .5, size * .46, size * .22, 0, Math.PI * 2);
		g.fill();
		g.globalAlpha = 1;
		g.strokeStyle = look.c;
		g.lineWidth = size * .01;
		g.stroke();
	}
	g.globalAlpha = .18;
	g.fillStyle = "#f4f0e6";
	const n = 70;
	let seed = hash(id + title);
	for (let i = 0; i < n; i++) {
		seed = Math.imul(seed, 1664525) + 0x3c6ef35f >>> 0;
		const x = seed % 1e3 / 1e3 * size;
		seed = Math.imul(seed, 1664525) + 0x3c6ef35f >>> 0;
		const y = seed % 1e3 / 1e3 * size;
		g.fillRect(x, y, 1.4, 1.4);
	}
	g.globalAlpha = 1;
	return new Promise((resolve) => {
		c.toBlob((b) => resolve(b ?? new Blob()), "image/jpeg", .78);
	});
}
async function downscaleImage(blob, max) {
	try {
		const bmp = await createImageBitmap(blob);
		const scale = Math.min(1, max / Math.max(bmp.width, bmp.height));
		const w = Math.max(1, Math.round(bmp.width * scale));
		const h = Math.max(1, Math.round(bmp.height * scale));
		const c = document.createElement("canvas");
		c.width = w;
		c.height = h;
		const g = c.getContext("2d");
		if (!g) return null;
		g.drawImage(bmp, 0, 0, w, h);
		bmp.close();
		return await new Promise((resolve) => c.toBlob((b) => resolve(b), "image/jpeg", .76));
	} catch {
		return null;
	}
}
function sampleColors(url) {
	return new Promise((resolve) => {
		const img = new Image();
		img.onload = () => {
			const c = document.createElement("canvas");
			c.width = 8;
			c.height = 8;
			const g = c.getContext("2d", { willReadFrequently: true });
			if (!g) {
				resolve(["#e0a15c", "#3a2a1c"]);
				return;
			}
			g.drawImage(img, 0, 0, 8, 8);
			const data = g.getImageData(0, 0, 8, 8).data;
			let best = {
				s: -1,
				hex: "#e0a15c"
			};
			let second = {
				s: -1,
				hex: "#3a2a1c"
			};
			for (let i = 0; i < data.length; i += 4) {
				const r = data[i] ?? 0;
				const gv = data[i + 1] ?? 0;
				const b = data[i + 2] ?? 0;
				const max = Math.max(r, gv, b);
				const sat = max === 0 ? 0 : (max - Math.min(r, gv, b)) / max;
				const hex = `#${[
					r,
					gv,
					b
				].map((n) => n.toString(16).padStart(2, "0")).join("")}`;
				if (sat > best.s && max > 40) {
					second = best;
					best = {
						s: sat,
						hex
					};
				} else if (sat > second.s) second = {
					s: sat,
					hex
				};
			}
			resolve([best.hex, second.s > 0 ? second.hex : best.hex]);
		};
		img.onerror = () => resolve(["#e0a15c", "#3a2a1c"]);
		img.src = url;
	});
}
function synchsafe(view, offset) {
	return (view.getUint8(offset) & 127) << 21 | (view.getUint8(offset + 1) & 127) << 14 | (view.getUint8(offset + 2) & 127) << 7 | view.getUint8(offset + 3) & 127;
}
function decodeText(enc, bytes) {
	try {
		if (enc === 0) return new TextDecoder("iso-8859-1").decode(bytes);
		if (enc === 3) return new TextDecoder("utf-8").decode(bytes);
		if (enc === 2) return new TextDecoder("utf-16be").decode(bytes);
		const le = bytes[0] === 255 && bytes[1] === 254;
		const be = bytes[0] === 254 && bytes[1] === 255;
		const body = le || be ? bytes.subarray(2) : bytes;
		return new TextDecoder(be ? "utf-16be" : "utf-16le").decode(body);
	} catch {
		return "";
	}
}
function textFrame(frame) {
	if (frame.length < 2) return "";
	return decodeText(frame[0] ?? 0, frame.subarray(1)).replace(/\0/g, "").trim();
}
function apic(frame) {
	if (frame.length < 8) return;
	let i = 1;
	let mime = "";
	while (i < frame.length && frame[i] !== 0) mime += String.fromCharCode(frame[i++] ?? 0);
	i += 1;
	i += 1;
	const enc = frame[0] ?? 0;
	if (enc === 1 || enc === 2) {
		while (i + 1 < frame.length && !(frame[i] === 0 && frame[i + 1] === 0)) i++;
		i += 2;
	} else {
		while (i < frame.length && frame[i] !== 0) i++;
		i += 1;
	}
	if (i >= frame.length) return;
	const img = frame.subarray(i);
	if (img.length < 32) return;
	const copy = new Uint8Array(img.byteLength);
	copy.set(img);
	return new Blob([copy], { type: mime || "image/jpeg" });
}
async function readId3(file) {
	const out = {};
	try {
		const headBuf = await file.slice(0, 10).arrayBuffer();
		if (headBuf.byteLength < 10) return out;
		const head = new Uint8Array(headBuf);
		if (head[0] !== 73 || head[1] !== 68 || head[2] !== 51) return readId3v1(file);
		const ver = head[3] ?? 3;
		const flags = head[5] ?? 0;
		const size = synchsafe(new DataView(headBuf), 6);
		if (size <= 0 || size > 8e6) return out;
		const tagBuf = await file.slice(10, 10 + size).arrayBuffer();
		let bytes = new Uint8Array(tagBuf);
		const view = new DataView(tagBuf);
		if (flags & 64 && bytes.length >= 4) {
			const ext = ver >= 4 ? synchsafe(view, 0) : view.getUint32(0);
			if (ext > 0 && ext < bytes.length) bytes = bytes.subarray(ext);
		}
		const v = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
		let offset = 0;
		while (offset + 10 <= bytes.length) {
			const id = String.fromCharCode(bytes[offset] ?? 0, bytes[offset + 1] ?? 0, bytes[offset + 2] ?? 0, bytes[offset + 3] ?? 0);
			if (!/^[A-Z0-9]{4}$/.test(id)) break;
			const frameSize = ver >= 4 ? synchsafe(v, offset + 4) : v.getUint32(offset + 4);
			const start = offset + 10;
			if (frameSize <= 0 || start + frameSize > bytes.length) break;
			const frame = bytes.subarray(start, start + frameSize);
			if (id === "TIT2") out.title = textFrame(frame);
			else if (id === "TPE1") out.artist = textFrame(frame);
			else if (id === "TALB") out.album = textFrame(frame);
			else if (id === "TRCK") {
				const n = Number.parseInt(textFrame(frame), 10);
				if (Number.isFinite(n)) out.trackNo = n;
			} else if (id === "APIC" && !out.art) out.art = apic(frame);
			offset = start + frameSize;
		}
	} catch {
		return out;
	}
	return out;
}
async function readId3v1(file) {
	if (file.size < 128) return {};
	try {
		const buf = await file.slice(file.size - 128).arrayBuffer();
		const b = new Uint8Array(buf);
		if (b[0] !== 84 || b[1] !== 65 || b[2] !== 71) return {};
		const latin = (start, len) => new TextDecoder("iso-8859-1").decode(b.subarray(start, start + len)).replace(/\0/g, "").trim();
		const title = latin(3, 30);
		const artist = latin(33, 30);
		const album = latin(63, 30);
		return {
			title: title || void 0,
			artist: artist || void 0,
			album: album || void 0
		};
	} catch {
		return {};
	}
}
function titleFromName(name) {
	const base = name.replace(/\.[^.]+$/, "").replace(/[_]+/g, " ").trim();
	const parts = base.split(/\s+-\s+/);
	if (parts.length >= 2) return {
		artist: parts[0].trim(),
		title: parts.slice(1).join(" - ").trim()
	};
	return {
		artist: "",
		title: base || "Unknown title"
	};
}
function durationOf(file) {
	return new Promise((resolve) => {
		const audio = document.createElement("audio");
		const url = URL.createObjectURL(file);
		const done = (n) => {
			URL.revokeObjectURL(url);
			resolve(n);
		};
		audio.preload = "metadata";
		audio.onloadedmetadata = () => done(Number.isFinite(audio.duration) ? audio.duration : 0);
		audio.onerror = () => done(0);
		audio.src = url;
	});
}
function midi(m) {
	return 440 * 2 ** ((m - 69) / 12);
}
function envGain(ctx, dest, time, dur, peak) {
	const g = ctx.createGain();
	g.gain.setValueAtTime(1e-4, time);
	g.gain.exponentialRampToValueAtTime(Math.max(2e-4, peak), time + .03);
	g.gain.exponentialRampToValueAtTime(1e-4, time + dur);
	g.connect(dest);
	return g;
}
function note(ctx, dest, freq, time, dur, peak, type) {
	const osc = ctx.createOscillator();
	const filter = ctx.createBiquadFilter();
	filter.type = "lowpass";
	filter.frequency.setValueAtTime(2200, time);
	filter.frequency.exponentialRampToValueAtTime(480, time + dur);
	osc.type = type;
	osc.frequency.setValueAtTime(freq, time);
	const g = envGain(ctx, dest, time, dur, peak);
	osc.connect(filter).connect(g);
	osc.start(time);
	osc.stop(time + dur + .05);
}
function bed(ctx, dest, seconds) {
	const len = ctx.sampleRate * 2;
	const buf = ctx.createBuffer(1, len, ctx.sampleRate);
	const data = buf.getChannelData(0);
	for (let i = 0; i < len; i++) data[i] = Math.random() * 2 - 1;
	const src = ctx.createBufferSource();
	src.buffer = buf;
	src.loop = true;
	const filter = ctx.createBiquadFilter();
	filter.type = "lowpass";
	filter.frequency.value = 420;
	const g = ctx.createGain();
	g.gain.value = .015;
	src.connect(filter).connect(g).connect(dest);
	src.start(0);
	src.stop(seconds);
}
function renderChords(ctx, dest, chords, beat, hold) {
	chords.forEach((chord, i) => {
		const t = i * beat;
		chord.forEach((m, n) => {
			note(ctx, dest, midi(m), t, hold, n === 0 ? .09 : .045, n === 0 ? "sine" : "triangle");
		});
		note(ctx, dest, midi(chord[0] - 12), t, hold, .07, "sine");
	});
}
var SKETCHES = [
	{
		id: "sketch-brass",
		title: "Brass Hour",
		artist: "Velour Ensemble",
		album: "Brass Hour",
		bpm: 72,
		chords: [
			[
				62,
				66,
				69,
				73
			],
			[
				59,
				62,
				66,
				69
			],
			[
				55,
				59,
				62,
				66
			],
			[
				57,
				61,
				64,
				69
			],
			[
				62,
				66,
				69,
				73
			],
			[
				54,
				57,
				61,
				64
			],
			[
				59,
				62,
				66,
				71
			],
			[
				57,
				61,
				64,
				69
			]
		]
	},
	{
		id: "sketch-night",
		title: "Night Window",
		artist: "Velour Ensemble",
		album: "Night Window",
		bpm: 66,
		chords: [
			[
				57,
				60,
				64,
				67
			],
			[
				53,
				57,
				60,
				64
			],
			[
				48,
				52,
				55,
				60
			],
			[
				52,
				55,
				59,
				62
			],
			[
				57,
				60,
				64,
				69
			],
			[
				55,
				59,
				62,
				67
			],
			[
				53,
				57,
				60,
				65
			],
			[
				48,
				52,
				55,
				60
			]
		]
	},
	{
		id: "sketch-tide",
		title: "Low Tide",
		artist: "Low Room",
		album: "Low Tide",
		bpm: 58,
		chords: [
			[
				50,
				57,
				62
			],
			[
				55,
				59,
				62
			],
			[
				50,
				57,
				62
			],
			[
				45,
				52,
				57
			],
			[
				50,
				57,
				64
			],
			[
				47,
				54,
				59
			],
			[
				48,
				55,
				60
			],
			[
				50,
				57,
				62
			]
		]
	},
	{
		id: "sketch-lantern",
		title: "Paper Lantern",
		artist: "Low Room",
		album: "Paper Lantern",
		bpm: 84,
		chords: [
			[
				60,
				64,
				67
			],
			[
				60,
				65,
				69
			],
			[
				62,
				65,
				69
			],
			[
				59,
				62,
				67
			],
			[
				60,
				64,
				67
			],
			[
				57,
				60,
				64
			],
			[
				55,
				60,
				64
			],
			[
				59,
				62,
				67
			]
		]
	}
];
function wavBlob(buffer) {
	const channels = buffer.numberOfChannels;
	const sr = buffer.sampleRate;
	const frames = buffer.length;
	const block = channels * 2;
	const dataSize = frames * block;
	const ab = new ArrayBuffer(44 + dataSize);
	const view = new DataView(ab);
	const str = (o, s) => {
		for (let i = 0; i < s.length; i++) view.setUint8(o + i, s.charCodeAt(i));
	};
	str(0, "RIFF");
	view.setUint32(4, 36 + dataSize, true);
	str(8, "WAVE");
	str(12, "fmt ");
	view.setUint32(16, 16, true);
	view.setUint16(20, 1, true);
	view.setUint16(22, channels, true);
	view.setUint32(24, sr, true);
	view.setUint32(28, sr * block, true);
	view.setUint16(32, block, true);
	view.setUint16(34, 16, true);
	str(36, "data");
	view.setUint32(40, dataSize, true);
	const chans = Array.from({ length: channels }, (_, i) => buffer.getChannelData(i));
	let o = 44;
	for (let i = 0; i < frames; i++) for (let c = 0; c < channels; c++) {
		const s = Math.max(-1, Math.min(1, chans[c][i] ?? 0));
		view.setInt16(o, s < 0 ? s * 32768 : s * 32767, true);
		o += 2;
	}
	return new Blob([ab], { type: "audio/wav" });
}
async function renderSketch(def) {
	const seconds = 28;
	const sr = 22050;
	const ctx = new OfflineAudioContext(1, Math.floor(sr * seconds), sr);
	const master = ctx.createGain();
	master.gain.value = .9;
	master.connect(ctx.destination);
	bed(ctx, master, seconds);
	const beat = 60 / def.bpm * 2;
	const cycles = Math.ceil(seconds / (beat * def.chords.length));
	const seq = [];
	for (let i = 0; i < cycles; i++) seq.push(...def.chords);
	renderChords(ctx, master, seq, beat, beat * .92);
	def.chords.map((c) => c[c.length - 1] + 12).forEach((m, i) => {
		if (i % 2 === 0) note(ctx, master, midi(m), i * beat, beat * .45, .05, "triangle");
	});
	return wavBlob(await ctx.startRendering());
}
var EMPTY_PLAYBACK = {
	trackId: null,
	queueIds: [],
	index: 0,
	shuffle: false,
	repeat: "off",
	speed: 1,
	playing: false,
	error: null
};
var bootPromise = null;
var sleepTimer = 0;
var toastTimer = 0;
function uid(prefix) {
	return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`;
}
async function writeSketch(def, size) {
	const [blob, art] = await Promise.all([renderSketch(def), paintCover(def.id, def.title, size)]);
	await dbPutTrack({
		id: def.id,
		title: def.title,
		artist: def.artist,
		album: def.album,
		folder: "Sketches",
		duration: 28,
		trackNo: null,
		mime: "audio/wav",
		addedAt: Date.now(),
		playCount: 0,
		lastPlayed: 0,
		lastPosition: 0,
		favorite: false,
		origin: "sketch"
	}, blob, art);
}
var useMusic = create((set, get) => ({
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
		const settings = {
			...get().settings,
			...patch
		};
		if (!settings.navItems.length) settings.navItems = ["home"];
		if (settings.navItems.length > 5) settings.navItems = settings.navItems.slice(0, 5);
		set({ settings });
		saveSettings(settings);
		if (patch.speed != null) engine.setSpeed(patch.speed);
		if (patch.repeatDefault && get().playback.queueIds.length === 0) engine.setRepeat(patch.repeatDefault);
		if (patch.reduceMotion != null) document.documentElement.dataset.motion = patch.reduceMotion ? "off" : "on";
	},
	open: (screen) => set((s) => ({
		stack: [...s.stack, s.screen],
		screen,
		selecting: false,
		selected: []
	})),
	back: () => set((s) => {
		const stack = [...s.stack];
		return {
			stack,
			screen: stack.pop() ?? { kind: "home" },
			selecting: false,
			selected: []
		};
	}),
	tab: (screen) => set({
		screen,
		stack: [],
		selecting: false,
		selected: []
	}),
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
		engine.playQueue(queue, at, useShuffle);
	},
	toggleFavorite: async (id) => {
		const current = get().tracks.find((t) => t.id === id);
		if (!current) return;
		const favorite = !current.favorite;
		set({ tracks: get().tracks.map((t) => t.id === id ? {
			...t,
			favorite
		} : t) });
		try {
			await dbPatchTrack(id, { favorite });
		} catch {
			set({ tracks: get().tracks.map((t) => t.id === id ? {
				...t,
				favorite: current.favorite
			} : t) });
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
			const file = list[i];
			set({ importing: {
				done: i,
				total: list.length
			} });
			try {
				const id = `file-${file.size}-${file.lastModified}-${file.name}`;
				const tags = await readId3(file);
				const named = titleFromName(file.name);
				const title = tags.title || named.title || "Unknown title";
				const artist = tags.artist || named.artist || "Unknown artist";
				const album = tags.album || "Unknown album";
				const relative = file.webkitRelativePath;
				const folder = relative.includes("/") ? relative.split("/").slice(-2, -1)[0] || "Imported" : "Imported";
				let art = null;
				if (tags.art) art = await downscaleImage(tags.art, size);
				if (!art) art = await paintCover(id, title, size);
				const duration = await durationOf(file);
				const existing = get().tracks.find((t) => t.id === id);
				const track = {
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
					origin: "file"
				};
				await dbPutTrack(track, file, art);
				if (existing?.artUrl) URL.revokeObjectURL(existing.artUrl);
				const artUrl = art ? URL.createObjectURL(art) : null;
				const nextTrack = {
					...track,
					artUrl
				};
				set({ tracks: existing ? get().tracks.map((t) => t.id === id ? nextTrack : t) : [...get().tracks, nextTrack] });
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
				await writeSketch(def, size);
			} catch {
				get().notify(`Couldn't prepare ${def.title}.`);
			}
		}
		await replaceTracks(set);
		set({ preparing: null });
	},
	removeTrack: async (id) => {
		const track = get().tracks.find((t) => t.id === id);
		try {
			await dbDeleteTrack(id);
			if (track?.artUrl) URL.revokeObjectURL(track.artUrl);
			const playlists = get().playlists.map((p) => ({
				...p,
				trackIds: p.trackIds.filter((x) => x !== id)
			}));
			for (const playlist of playlists) if (get().playlists.find((p) => p.id === playlist.id)?.trackIds.includes(id)) await dbPutPlaylist(playlist);
			set({
				tracks: get().tracks.filter((t) => t.id !== id),
				playlists,
				selected: get().selected.filter((x) => x !== id)
			});
			if (get().playback.queueIds.includes(id)) {
				const positions = get().playback.queueIds.map((qid, index) => qid === id ? index : -1).filter((index) => index >= 0).reverse();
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
			set({
				tracks: [],
				playback: {
					...EMPTY_PLAYBACK,
					speed: get().settings.speed,
					repeat: get().settings.repeatDefault
				},
				playerOpen: false
			});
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
		const playlist = {
			id: uid("pl"),
			name: trimmed,
			createdAt: Date.now(),
			trackIds: [...new Set(trackIds)]
		};
		try {
			await dbPutPlaylist(playlist);
			set({
				playlists: [...get().playlists, playlist],
				sheet: null
			});
			get().notify(`Saved “${trimmed}”.`);
		} catch {
			get().notify("Couldn't save the playlist.");
		}
	},
	renamePlaylist: async (id, name) => {
		const trimmed = name.trim();
		const current = get().playlists.find((p) => p.id === id);
		if (!current || !trimmed) return;
		const next = {
			...current,
			name: trimmed
		};
		try {
			await dbPutPlaylist(next);
			set({ playlists: get().playlists.map((p) => p.id === id ? next : p) });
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
		const next = {
			...current,
			trackIds: [...trackIdSet]
		};
		try {
			await dbPutPlaylist(next);
			set({
				playlists: get().playlists.map((p) => p.id === playlistId ? next : p),
				sheet: null,
				selecting: false,
				selected: []
			});
			get().notify(`Added to ${next.name}.`);
		} catch {
			get().notify("Couldn't update the playlist.");
		}
	},
	removeFromPlaylist: async (playlistId, trackId) => {
		const current = get().playlists.find((p) => p.id === playlistId);
		if (!current) return;
		const next = {
			...current,
			trackIds: current.trackIds.filter((id) => id !== trackId)
		};
		try {
			await dbPutPlaylist(next);
			set({ playlists: get().playlists.map((p) => p.id === playlistId ? next : p) });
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
		trackIds.splice(to, 0, item);
		const next = {
			...current,
			trackIds
		};
		set({ playlists: get().playlists.map((p) => p.id === playlistId ? next : p) });
		try {
			await dbPutPlaylist(next);
		} catch {
			set({ playlists: get().playlists.map((p) => p.id === playlistId ? current : p) });
			get().notify("Couldn't reorder the playlist.");
		}
	},
	toggleSelect: (id) => {
		set({
			selected: get().selected.includes(id) ? get().selected.filter((x) => x !== id) : [...get().selected, id],
			selecting: true
		});
	},
	clearSelection: () => set({
		selected: [],
		selecting: false
	}),
	setSelecting: (selecting) => set({
		selecting,
		selected: selecting ? get().selected : []
	}),
	setSleep: (minutes) => {
		window.clearTimeout(sleepTimer);
		if (!minutes) {
			set({ sleepUntil: null });
			return;
		}
		set({
			sleepUntil: Date.now() + minutes * 6e4,
			sheet: null
		});
		sleepTimer = window.setTimeout(() => {
			engine.pause();
			set({ sleepUntil: null });
			get().notify("Sleep timer paused playback.");
		}, minutes * 6e4);
	},
	reloadArt: async () => {
		for (const track of get().tracks) if (track.artUrl) URL.revokeObjectURL(track.artUrl);
		await replaceTracks(set);
		get().notify("Artwork reloaded.");
	}
}));
async function replaceTracks(set) {
	set({ tracks: await dbAllTracks() });
}
async function bootInner(set, get) {
	const settings = loadSettings();
	set({
		settings,
		searchHistory: loadSearchHistory()
	});
	document.documentElement.dataset.motion = settings.reduceMotion || window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "off" : "on";
	engine.attach({
		onPlayback: (playback) => set({ playback }),
		onSession: (session) => saveSession(session),
		onProgressSave: (id, position) => {
			set((s) => ({ tracks: s.tracks.map((t) => t.id === id ? {
				...t,
				lastPosition: position
			} : t) }));
			dbPatchTrack(id, { lastPosition: position }).catch(() => void 0);
		},
		onPlayed: (id) => {
			const now = Date.now();
			let playCount = 0;
			set((s) => ({ tracks: s.tracks.map((t) => {
				if (t.id !== id) return t;
				playCount = t.playCount + 1;
				return {
					...t,
					playCount,
					lastPlayed: now,
					lastPosition: 0
				};
			}) }));
			dbPatchTrack(id, {
				playCount,
				lastPlayed: now,
				lastPosition: 0
			}).catch(() => void 0);
		},
		resolveTrack: (id) => {
			const track = get().tracks.find((t) => t.id === id);
			if (!track) return null;
			return {
				title: track.title,
				artist: track.artist,
				album: track.album,
				artUrl: track.artUrl
			};
		}
	});
	let tracks = [];
	let playlists = [];
	try {
		[tracks, playlists] = await Promise.all([dbAllTracks(), dbAllPlaylists()]);
	} catch {
		set({
			ready: true,
			toast: "Couldn't open the saved library."
		});
		return;
	}
	set({
		tracks,
		playlists,
		ready: true
	});
	if (tracks.length === 0) {
		const size = settings.lightweightArt ? 280 : 480;
		for (const def of SKETCHES) {
			set({ preparing: def.title });
			try {
				await writeSketch(def, size);
			} catch {
				set({ toast: `Couldn't prepare ${def.title}.` });
			}
		}
		try {
			tracks = await dbAllTracks();
			set({
				tracks,
				preparing: null
			});
		} catch {
			set({ preparing: null });
		}
	}
	const session = loadSession();
	const known = new Set(get().tracks.map((t) => t.id));
	if (session && session.queueIds.some((id) => known.has(id))) {
		const queueIds = session.queueIds.filter((id) => known.has(id));
		const index = Math.max(0, Math.min(session.index, queueIds.length - 1));
		const autoplay = settings.resumeOnLaunch && session.wasPlaying;
		await engine.restore({
			...session,
			queueIds,
			index
		}, autoplay);
	} else {
		engine.setRepeat(settings.repeatDefault);
		engine.setSpeed(settings.speed);
	}
	document.addEventListener("visibilitychange", () => {
		if (document.hidden && get().settings.pauseWhenHidden) engine.pause();
	});
}
function cn(...inputs) {
	return twMerge(clsx(inputs));
}
var openAudio = null;
var openFolder = null;
function bindPickers(audio, folder) {
	openAudio = audio;
	openFolder = folder;
}
function pickFiles() {
	openAudio?.();
}
function pickFolder() {
	openFolder?.();
}
function Art({ url, title, className }) {
	const [failed, setFailed] = (0, import_react.useState)(false);
	const letter = (title || "?").slice(0, 1).toUpperCase();
	if (!url || failed) return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
		className: cn("art grid place-items-center bg-surface-2 font-display text-2xl text-accent", className),
		"aria-hidden": "true",
		children: letter
	});
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("img", {
		src: url,
		alt: "",
		className: cn("art object-cover", className),
		onError: () => setFailed(true)
	});
}
function IconBtn({ label, onClick, children, active, className }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
		type: "button",
		"aria-label": label,
		"aria-pressed": active,
		onClick,
		className: cn("grid size-11 place-items-center rounded-full text-fg transition-opacity hover:opacity-80", active && "text-accent", className),
		children
	});
}
function useLongPress(onLong) {
	const timer = (0, import_react.useRef)(0);
	const fired = (0, import_react.useRef)(false);
	const start = () => {
		fired.current = false;
		timer.current = window.setTimeout(() => {
			fired.current = true;
			onLong();
		}, 420);
	};
	const clear = () => window.clearTimeout(timer.current);
	return {
		onPointerDown: start,
		onPointerUp: clear,
		onPointerLeave: clear,
		onPointerCancel: clear,
		onContextMenu: (event) => {
			event.preventDefault();
			fired.current = true;
			onLong();
		},
		consumeClick: () => fired.current
	};
}
function TrackRow({ track, subtitle, onPlay, showMove, onUp, onDown }) {
	const selecting = useMusic((s) => s.selecting);
	const selected = useMusic((s) => s.selected.includes(track.id));
	const toggleSelect = useMusic((s) => s.toggleSelect);
	const currentId = useMusic((s) => s.playback.trackId);
	const playing = useMusic((s) => s.playback.playing);
	const press = useLongPress(() => toggleSelect(track.id));
	const active = currentId === track.id;
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: cn("flex items-center gap-3 px-1", selected && "rounded-2xl bg-surface-2"),
		style: { minHeight: "var(--row-h)" },
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
				type: "button",
				className: "flex min-w-0 flex-1 items-center gap-3 text-left",
				onClick: () => {
					if (press.consumeClick() || selecting) {
						toggleSelect(track.id);
						return;
					}
					onPlay();
				},
				...press,
				children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
						url: track.artUrl,
						title: track.title,
						className: "thumb shrink-0"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
						className: "min-w-0 flex-1",
						children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
							className: cn("block truncate text-fg", active && "text-accent"),
							children: track.title
						}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
							className: "block truncate text-sm text-muted",
							children: subtitle ?? track.artist
						})]
					}),
					active && playing ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Pause, {
						className: "size-4 shrink-0 text-accent",
						"aria-hidden": "true"
					}) : null,
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
						className: "shrink-0 text-sm text-faint tabular-nums",
						children: formatClock(track.duration)
					})
				]
			}),
			showMove ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
				className: "flex",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
					label: "Move up",
					onClick: () => onUp?.(),
					className: "size-9",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(ArrowUp, { className: "size-4" })
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
					label: "Move down",
					onClick: () => onDown?.(),
					className: "size-9",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(ArrowDown, { className: "size-4" })
				})]
			}) : null,
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
				label: `Actions for ${track.title}`,
				onClick: () => useMusic.getState().setSheet({
					kind: "track-menu",
					trackId: track.id
				}),
				className: "size-9",
				children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Ellipsis, { className: "size-4" })
			}),
			selecting ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
				className: cn("grid size-5 place-items-center rounded-full border border-line text-xs", selected && "border-accent bg-accent text-accent-ink"),
				"aria-hidden": "true",
				children: selected ? "✓" : ""
			}) : null
		]
	});
}
function SongCard({ track, onPlay }) {
	const toggleSelect = useMusic((s) => s.toggleSelect);
	const selected = useMusic((s) => s.selected.includes(track.id));
	const selecting = useMusic((s) => s.selecting);
	const press = useLongPress(() => toggleSelect(track.id));
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
		type: "button",
		onClick: () => {
			if (press.consumeClick() || selecting) {
				toggleSelect(track.id);
				return;
			}
			onPlay();
		},
		...press,
		className: cn("card panel overflow-hidden text-left", selected && "ring-2 ring-accent"),
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
			url: track.artUrl,
			title: track.title,
			className: "aspect-square w-full rounded-none"
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
			className: "block px-3 py-2.5",
			children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
				className: "block truncate text-sm text-fg",
				children: track.title
			}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
				className: "block truncate text-xs text-muted",
				children: track.artist
			})]
		})]
	});
}
function CollectionCard({ title, subtitle, artUrl, onClick }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
		type: "button",
		onClick,
		className: "w-36 shrink-0 snap-start text-left",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
				url: artUrl,
				title,
				className: "aspect-square w-full"
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
				className: "mt-2 block truncate text-sm text-fg",
				children: title
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
				className: "block truncate text-xs text-muted",
				children: subtitle
			})
		]
	});
}
function SectionTitle({ title, action, onAction }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "mb-3 flex items-end justify-between gap-3",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
			className: "font-display text-2xl text-fg",
			children: title
		}), action && onAction ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
			type: "button",
			onClick: onAction,
			className: "text-sm text-accent",
			children: action
		}) : null]
	});
}
function EmptyLine({ children }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
		className: "text-sm text-muted",
		children
	});
}
function FavIcon({ on }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Heart, { className: cn("size-5", on && "fill-accent text-accent") });
}
function SheetFrame({ title, onClose, children }) {
	(0, import_react.useEffect)(() => {
		const onKey = (event) => {
			if (event.key === "Escape") onClose();
		};
		window.addEventListener("keydown", onKey);
		return () => window.removeEventListener("keydown", onKey);
	}, [onClose]);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
		className: "fixed inset-0 z-50 flex items-end justify-center bg-bg/70 sm:items-center",
		role: "presentation",
		onClick: onClose,
		children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			role: "dialog",
			"aria-modal": "true",
			"aria-label": title,
			className: "panel max-h-[80dvh] w-full max-w-lg overflow-y-auto rounded-t-3xl p-5 sm:rounded-3xl",
			onClick: (event) => event.stopPropagation(),
			children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "mb-4 flex items-center justify-between gap-3",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
					className: "font-display text-2xl",
					children: title
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					onClick: onClose,
					className: "text-sm text-muted",
					children: "Close"
				})]
			}), children]
		})
	});
}
function Field({ label, value, onChange, placeholder }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("label", {
		className: "block",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
			className: "mb-1 block text-sm text-muted",
			children: label
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
			value,
			placeholder,
			onChange: (event) => onChange(event.target.value),
			className: "w-full rounded-2xl border border-line bg-bg px-3 py-3 text-fg outline-none"
		})]
	});
}
function useNow(active) {
	const [now, setNow] = (0, import_react.useState)(() => Date.now());
	(0, import_react.useEffect)(() => {
		if (!active) return;
		const id = window.setInterval(() => setNow(Date.now()), 1e3);
		return () => window.clearInterval(id);
	}, [active]);
	return now;
}
function useProgress() {
	return (0, import_react.useSyncExternalStore)(engine.subscribeProgress, engine.getProgress, engine.getProgress);
}
function useTrack(id) {
	return useMusic((s) => s.tracks.find((t) => t.id === id) ?? null);
}
function ProgressBar({ thick }) {
	const position = useProgress();
	const duration = useMusic((s) => {
		const id = s.playback.trackId;
		return s.tracks.find((t) => t.id === id)?.duration ?? 0;
	});
	const [drag, setDrag] = (0, import_react.useState)(null);
	const shown = drag ?? position;
	const pct = duration > 0 ? Math.min(100, shown / duration * 100) : 0;
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
		type: "range",
		min: 0,
		max: duration || 0,
		step: .1,
		value: Number.isFinite(shown) ? shown : 0,
		"aria-label": "Seek",
		"data-thick": thick ? "true" : "false",
		style: { ["--pct"]: `${pct}%` },
		onPointerDown: () => setDrag(position),
		onInput: (event) => setDrag(Number(event.currentTarget.value)),
		onChange: (event) => {
			engine.seek(Number(event.currentTarget.value));
			setDrag(null);
		},
		onPointerUp: () => setDrag(null)
	}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "mt-1 flex justify-between text-xs text-muted tabular-nums",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { children: formatClock(shown) }), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { children: formatClock(duration) })]
	})] });
}
function MiniPlayer() {
	const playback = useMusic((s) => s.playback);
	const track = useTrack(playback.trackId);
	const settings = useMusic((s) => s.settings);
	const open = useMusic((s) => s.setPlayerOpen);
	const position = useProgress();
	if (!track) return null;
	const effects = !settings.disableEffects && !settings.reduceMotion;
	const showNext = settings.miniStyle !== "minimal" && settings.miniNext;
	const showProgress = settings.miniStyle !== "minimal" && settings.miniProgress;
	const pct = track.duration > 0 ? Math.min(1, position / track.duration) : 0;
	const ambient = settings.miniStyle === "ambient";
	const gradient = settings.miniStyle === "gradient" && settings.miniGradient && effects;
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
		className: "page-x pb-1",
		children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			className: cn("relative overflow-hidden border border-line", settings.miniCompact || settings.miniStyle === "minimal" ? "rounded-2xl" : "rounded-3xl", settings.surfaceStyle === "solid" ? "bg-surface" : "backdrop-blur-md", gradient && "accent-edge"),
			style: {
				backgroundColor: ambient ? "color-mix(in oklab, var(--amb1, var(--color-accent)) 28%, var(--color-surface))" : `color-mix(in oklab, var(--color-surface) ${Math.round(settings.miniOpacity * 100)}%, transparent)`,
				backgroundImage: gradient ? "linear-gradient(90deg, transparent, color-mix(in oklab, var(--color-accent) 55%, transparent), transparent)" : void 0
			},
			children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "flex items-center gap-3 px-2 py-1.5",
				children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
						type: "button",
						className: "flex min-w-0 flex-1 items-center gap-3 text-left",
						onClick: () => open(true),
						children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
							url: track.artUrl,
							title: track.title,
							className: "size-11"
						}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
							className: "min-w-0",
							children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
								className: "block truncate text-sm text-fg",
								children: track.title
							}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
								className: "block truncate text-xs text-muted",
								children: track.artist
							})]
						})]
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
						label: playback.playing ? "Pause" : "Play",
						onClick: () => void engine.toggle(),
						children: playback.playing ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Pause, { className: "size-5" }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Play, {
							className: "size-5",
							fill: "currentColor"
						})
					}),
					showNext ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
						label: "Next",
						onClick: () => void engine.next(),
						children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SkipForward, { className: "size-5" })
					}) : null
				]
			}), showProgress ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
				className: "h-0.5 bg-line",
				children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
					className: "mini-progress h-full w-full bg-accent",
					style: { transform: `scaleX(${pct})` }
				})
			}) : null]
		})
	});
}
function PlayerOverlay() {
	const open = useMusic((s) => s.playerOpen);
	const setOpen = useMusic((s) => s.setPlayerOpen);
	const playback = useMusic((s) => s.playback);
	const track = useTrack(playback.trackId);
	const settings = useMusic((s) => s.settings);
	const ambient = useMusic((s) => s.ambient);
	const setAmbient = useMusic((s) => s.setAmbient);
	const toggleFavorite = useMusic((s) => s.toggleFavorite);
	const setSheet = useMusic((s) => s.setSheet);
	const openScreen = useMusic((s) => s.open);
	(0, import_react.useEffect)(() => {
		if (!track?.artUrl || !settings.dynamicColor) {
			setAmbient(null);
			return;
		}
		let cancel = false;
		sampleColors(track.artUrl).then((colors) => {
			if (!cancel) setAmbient(colors);
		});
		return () => {
			cancel = true;
		};
	}, [
		track?.id,
		track?.artUrl,
		settings.dynamicColor,
		setAmbient
	]);
	(0, import_react.useEffect)(() => {
		if (!open) return;
		const onKey = (event) => {
			if (event.key === "Escape") setOpen(false);
		};
		window.addEventListener("keydown", onKey);
		return () => window.removeEventListener("keydown", onKey);
	}, [open, setOpen]);
	if (!open || !track) return null;
	const effects = settings.ambient && !settings.disableEffects;
	const live = effects && settings.gradientAnim && !settings.reduceMotion && settings.playerBg === "ambient";
	const artClass = settings.playerStyle === "edge" ? "player-art-edge aspect-square" : settings.artworkSize === "lg" && settings.playerStyle !== "compact" ? "player-art-lg aspect-square" : "player-art-md aspect-square";
	const wash = /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
		className: cn("ambient-wash pointer-events-none absolute inset-0", live && "is-live"),
		style: {
			["--amb1"]: effects ? ambient?.[0] ?? "var(--color-accent)" : "transparent",
			["--amb2"]: effects ? ambient?.[1] ?? "var(--color-accent)" : "transparent"
		}
	});
	const controls = /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "mt-6",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(ProgressBar, { thick: settings.progressStyle === "thick" }),
			/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "mt-4 flex items-center justify-between",
				children: [
					settings.showShuffle ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
						label: "Shuffle",
						active: playback.shuffle,
						onClick: () => engine.setShuffle(!playback.shuffle),
						children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Shuffle, { className: "size-5" })
					}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { className: "size-11" }),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
						label: "Previous",
						onClick: () => void engine.previous(),
						children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SkipBack, { className: "size-6" })
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						"aria-label": playback.playing ? "Pause" : "Play",
						onClick: () => void engine.toggle(),
						className: cn("grid size-16 place-items-center rounded-full", settings.transportStyle === "filled" ? "bg-accent text-accent-ink" : "text-fg"),
						children: playback.playing ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Pause, { className: "size-7" }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Play, {
							className: "size-7",
							fill: "currentColor"
						})
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
						label: "Next",
						onClick: () => void engine.next(),
						children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SkipForward, { className: "size-6" })
					}),
					settings.showRepeat ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
						label: "Repeat",
						active: playback.repeat !== "off",
						onClick: () => engine.setRepeat(playback.repeat === "off" ? "all" : playback.repeat === "all" ? "one" : "off"),
						children: playback.repeat === "one" ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Repeat1, { className: "size-5" }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Repeat, { className: "size-5" })
					}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { className: "size-11" })
				]
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "mt-2 flex items-center justify-center gap-2 text-sm text-muted",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
					type: "button",
					className: "rounded-full px-3 py-2",
					onClick: () => setSheet({ kind: "speed" }),
					children: [playback.speed, "× speed"]
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "rounded-full px-3 py-2",
					onClick: () => setSheet({ kind: "sleep" }),
					children: "Sleep"
				})]
			}),
			playback.error ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "mt-3 text-center text-sm text-danger",
				children: playback.error
			}) : null
		]
	});
	const meta = /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "mt-5 flex items-start gap-3",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			className: "min-w-0 flex-1",
			children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
					className: "truncate font-display text-3xl text-fg",
					children: track.title
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "truncate text-left text-muted",
					onClick: () => {
						setOpen(false);
						openScreen({
							kind: "artist",
							artist: track.artist
						});
					},
					children: track.artist
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "block truncate text-left text-sm text-faint",
					onClick: () => {
						setOpen(false);
						openScreen({
							kind: "album",
							album: track.album,
							artist: track.artist
						});
					},
					children: track.album
				})
			]
		}), settings.showFavorite ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
			label: track.favorite ? "Remove from favorites" : "Add to favorites",
			onClick: () => void toggleFavorite(track.id),
			children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(FavIcon, { on: track.favorite })
		}) : null]
	});
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
		className: cn("fixed inset-0 z-40 overflow-y-auto", settings.playerBg === "solid" ? "bg-bg" : "bg-bg/95"),
		role: "dialog",
		"aria-label": "Now playing",
		style: {
			["--amb1"]: ambient?.[0] ?? "var(--color-accent)",
			["--amb2"]: ambient?.[1] ?? "var(--color-accent)"
		},
		children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			className: "relative mx-auto flex min-h-dvh w-full max-w-lg flex-col px-6 pb-8 pt-4",
			children: [
				settings.playerBg !== "solid" ? wash : null,
				/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
					className: "relative z-10 mb-4 flex items-center justify-between",
					children: [
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
							label: "Close player",
							onClick: () => setOpen(false),
							children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(ChevronDown, { className: "size-6" })
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
							className: "text-xs tracking-brand text-muted uppercase",
							children: "Now playing"
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
							label: "Queue",
							onClick: () => setSheet({ kind: "queue" }),
							children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(ListMusic, { className: "size-5" })
						})
					]
				}),
				settings.playerStyle === "edge" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
					className: "relative z-10 -mx-6",
					children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
						url: track.artUrl,
						title: `${track.title} artwork`,
						className: cn(artClass, "rounded-none")
					}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
						className: "panel-solid relative z-10 -mt-8 rounded-t-3xl px-6 pb-2 pt-6",
						children: [meta, controls]
					})]
				}) : settings.playerStyle === "compact" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
					className: "relative z-10 flex flex-1 flex-col justify-end",
					children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
						className: "flex items-center gap-4",
						children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
							url: track.artUrl,
							title: `${track.title} artwork`,
							className: "size-28 shrink-0"
						}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
							className: "min-w-0 flex-1",
							children: meta
						})]
					}), controls]
				}) : /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
					className: cn("relative z-10 flex flex-1 flex-col", settings.playerStyle === "stacked" ? "justify-center" : "justify-end"),
					children: [
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
							url: track.artUrl,
							title: `${track.title} artwork`,
							className: cn(artClass, "mx-auto shadow-none")
						}),
						meta,
						controls
					]
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
					type: "button",
					className: "relative z-10 mx-auto mt-4 flex items-center gap-2 text-sm text-faint",
					onClick: () => engine.clear(),
					children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Square, { className: "size-3.5" }), "Stop"]
				})
			]
		})
	});
}
function QueueList() {
	const queueIds = useMusic((s) => s.playback.queueIds);
	const index = useMusic((s) => s.playback.index);
	const tracks = useMusic((s) => s.tracks);
	const playIds = useMusic((s) => s.playIds);
	const ask = useMusic((s) => s.ask);
	const setSheet = useMusic((s) => s.setSheet);
	const [drag, setDrag] = (0, import_react.useState)(null);
	if (!queueIds.length) return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
		className: "text-sm text-muted",
		children: "The queue is empty. Play a song and upcoming tracks will wait here."
	});
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("ul", {
		className: "space-y-1",
		children: queueIds.map((id, i) => {
			const track = tracks.find((t) => t.id === id);
			if (!track) return null;
			return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("li", {
				draggable: true,
				onDragStart: () => setDrag(i),
				onDragOver: (event) => event.preventDefault(),
				onDrop: () => {
					if (drag != null) engine.move(drag, i);
					setDrag(null);
				},
				className: cn("flex items-center gap-2 rounded-2xl px-1 py-1", i === index && "bg-surface-2"),
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
					type: "button",
					className: "flex min-w-0 flex-1 items-center gap-3 text-left",
					onClick: () => playIds(queueIds, id),
					children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
						url: track.artUrl,
						title: track.title,
						className: "size-10"
					}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
						className: "min-w-0",
						children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
							className: cn("block truncate text-sm", i === index && "text-accent"),
							children: track.title
						}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
							className: "block truncate text-xs text-muted",
							children: i === index ? "Playing" : track.artist
						})]
					})]
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "px-2 text-sm text-muted",
					onClick: () => engine.removeAt(i),
					"aria-label": `Remove ${track.title}`,
					children: "Remove"
				})]
			}, `${id}-${i}`);
		})
	}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "mt-4 flex gap-2",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
			type: "button",
			className: "rounded-full bg-accent px-4 py-2 text-sm text-accent-ink",
			onClick: () => setSheet({
				kind: "new-playlist",
				trackIds: queueIds
			}),
			children: "Save as playlist"
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
			type: "button",
			className: "rounded-full border border-line px-4 py-2 text-sm",
			onClick: () => ask({
				title: "Clear queue?",
				body: "Playback will stop.",
				confirm: "Clear",
				danger: true,
				run: () => engine.clear()
			}),
			children: "Clear"
		})]
	})] });
}
var PAGES = [
	{
		id: "appearance",
		label: "Appearance",
		detail: "Glass, accent, type, density"
	},
	{
		id: "home",
		label: "Home",
		detail: "Sections, order, artwork size"
	},
	{
		id: "player",
		label: "Player",
		detail: "Layout, motion, controls"
	},
	{
		id: "mini",
		label: "Mini player",
		detail: "Style and what stays visible"
	},
	{
		id: "navigation",
		label: "Navigation",
		detail: "Bar items, labels, indicator"
	},
	{
		id: "playback",
		label: "Playback",
		detail: "Resume, speed, shuffle, repeat"
	},
	{
		id: "library",
		label: "Library",
		detail: "Files, folders, sorting"
	},
	{
		id: "performance",
		label: "Performance",
		detail: "Motion, artwork, cache"
	}
];
function Row({ label, detail, children }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "flex items-center justify-between gap-4 border-b border-line py-3",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
			className: "block text-fg",
			children: label
		}), detail ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
			className: "block text-sm text-muted",
			children: detail
		}) : null] }), children]
	});
}
function Toggle({ on, label, onChange }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
		type: "button",
		role: "switch",
		"aria-checked": on,
		"aria-label": label,
		onClick: () => onChange(!on),
		className: `relative h-7 w-12 shrink-0 rounded-full ${on ? "bg-accent" : "bg-surface-2"}`,
		children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { className: `absolute top-1 size-5 rounded-full bg-fg transition-transform ${on ? "translate-x-6" : "translate-x-1"}` })
	});
}
function Choice({ value, options, onChange }) {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
		className: "flex flex-wrap justify-end gap-1",
		children: options.map((option) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
			type: "button",
			onClick: () => onChange(option.id),
			className: `rounded-full px-3 py-1 text-sm ${value === option.id ? "bg-accent text-accent-ink" : "bg-surface-2 text-muted"}`,
			children: option.label
		}, String(option.id)))
	});
}
function move(list, index, dir) {
	const next = index + dir;
	if (next < 0 || next >= list.length) return list;
	const copy = [...list];
	const item = copy[index];
	copy[index] = copy[next];
	copy[next] = item;
	return copy;
}
function SettingsHome() {
	const open = useMusic((s) => s.open);
	const back = useMusic((s) => s.back);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "page-x pb-10 pt-6",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
				type: "button",
				onClick: back,
				className: "text-sm text-accent",
				children: "Back"
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h1", {
				className: "mt-2 font-display text-4xl",
				children: "Settings"
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "mt-2 mb-4 text-sm text-muted",
				children: "Every control here changes how Velour looks or plays. Music stays in this browser."
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", { children: PAGES.map((page) => /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
				type: "button",
				onClick: () => open({
					kind: "settings-page",
					page: page.id
				}),
				className: "flex w-full items-center justify-between border-b border-line py-4 text-left",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
					className: "block",
					children: page.label
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
					className: "text-sm text-muted",
					children: page.detail
				})] }), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
					className: "text-muted",
					children: "›"
				})]
			}, page.id)) })
		]
	});
}
function SettingsDetail({ page }) {
	const settings = useMusic((s) => s.settings);
	const patch = useMusic((s) => s.patchSettings);
	const back = useMusic((s) => s.back);
	const tracks = useMusic((s) => s.tracks);
	const ask = useMusic((s) => s.ask);
	const restore = useMusic((s) => s.restoreSketches);
	const clearLibrary = useMusic((s) => s.clearLibrary);
	const reloadArt = useMusic((s) => s.reloadArt);
	const notify = useMusic((s) => s.notify);
	const title = PAGES.find((item) => item.id === page)?.label ?? "Settings";
	const folders = groupFolders(tracks);
	const setNav = (id, on) => {
		if (on) {
			if (settings.navItems.includes(id)) return;
			if (settings.navItems.length >= 5) {
				notify("Five items fit the bar. Hide one first.");
				return;
			}
			patch({ navItems: [...settings.navItems, id] });
			return;
		}
		const navItems = settings.navItems.filter((item) => item !== id);
		patch({ navItems: navItems.length ? navItems : ["home"] });
	};
	const setHome = (id, on) => {
		if (on) {
			if (!settings.homeSections.includes(id)) patch({ homeSections: [...settings.homeSections, id] });
			return;
		}
		patch({ homeSections: settings.homeSections.filter((item) => item !== id) });
	};
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "page-x pb-10 pt-6",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
				type: "button",
				onClick: back,
				className: "text-sm text-accent",
				children: "Back"
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h1", {
				className: "mt-2 mb-2 font-display text-4xl",
				children: title
			}),
			page === "appearance" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Surface",
					detail: "Solid keeps more contrast. Translucent is the glass look.",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.surfaceStyle,
						onChange: (surfaceStyle) => patch({ surfaceStyle }),
						options: [{
							id: "translucent",
							label: "Glass"
						}, {
							id: "solid",
							label: "Solid"
						}]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Glass strength",
					detail: `${Math.round(settings.panel * 100)}%`,
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
						className: "w-32",
						"aria-label": "Glass strength",
						type: "range",
						min: .45,
						max: .95,
						step: .01,
						value: settings.panel,
						style: { ["--pct"]: `${(settings.panel - .45) / .5 * 100}%` },
						onChange: (event) => patch({ panel: Number(event.target.value) })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Accent",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.accent,
						onChange: (accent) => patch({ accent }),
						options: [
							{
								id: "brass",
								label: "Brass"
							},
							{
								id: "sage",
								label: "Sage"
							},
							{
								id: "ice",
								label: "Ice"
							},
							{
								id: "rose",
								label: "Rose"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Colors from artwork",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Colors from artwork",
						on: settings.dynamicColor,
						onChange: (dynamicColor) => patch({ dynamicColor })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Card corners",
					detail: `${settings.cardRadius}px`,
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
						className: "w-32",
						"aria-label": "Card corners",
						type: "range",
						min: 8,
						max: 28,
						step: 1,
						value: settings.cardRadius,
						style: { ["--pct"]: `${(settings.cardRadius - 8) / 20 * 100}%` },
						onChange: (e) => patch({ cardRadius: Number(e.target.value) })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Artwork corners",
					detail: `${settings.artRadius}px`,
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
						className: "w-32",
						"aria-label": "Artwork corners",
						type: "range",
						min: 0,
						max: 28,
						step: 1,
						value: settings.artRadius,
						style: { ["--pct"]: `${settings.artRadius / 28 * 100}%` },
						onChange: (e) => patch({ artRadius: Number(e.target.value) })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Text size",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.textScale,
						onChange: (textScale) => patch({ textScale }),
						options: [
							{
								id: "compact",
								label: "Compact"
							},
							{
								id: "default",
								label: "Default"
							},
							{
								id: "large",
								label: "Large"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Spacing",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.density,
						onChange: (density) => patch({ density }),
						options: [{
							id: "compact",
							label: "Compact"
						}, {
							id: "comfortable",
							label: "Comfortable"
						}]
					})
				})
			] }) : null,
			page === "home" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
					className: "mb-2 text-sm text-muted",
					children: "Show, hide, and reorder home sections."
				}),
				HOME_CATALOG.map((item) => {
					const on = settings.homeSections.includes(item.id);
					const index = settings.homeSections.indexOf(item.id);
					return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
						className: "flex items-center gap-2 border-b border-line py-2",
						children: [
							/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
								className: "flex-1",
								children: item.label
							}),
							on ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
								className: "flex gap-1 text-sm",
								children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
									type: "button",
									"aria-label": `Move ${item.label} up`,
									onClick: () => patch({ homeSections: move(settings.homeSections, index, -1) }),
									children: "Up"
								}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
									type: "button",
									"aria-label": `Move ${item.label} down`,
									onClick: () => patch({ homeSections: move(settings.homeSections, index, 1) }),
									children: "Down"
								})]
							}) : null,
							/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
								label: item.label,
								on,
								onChange: (value) => setHome(item.id, value)
							})
						]
					}, item.id);
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Default library view",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.viewMode,
						onChange: (viewMode) => patch({ viewMode }),
						options: [{
							id: "list",
							label: "List"
						}, {
							id: "card",
							label: "Cards"
						}]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Grid columns",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.gridColumns,
						onChange: (gridColumns) => patch({ gridColumns }),
						options: [{
							id: 2,
							label: "2"
						}, {
							id: 3,
							label: "3"
						}]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Thumbnail size",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.thumbSize,
						onChange: (thumbSize) => patch({ thumbSize }),
						options: [
							{
								id: "sm",
								label: "S"
							},
							{
								id: "md",
								label: "M"
							},
							{
								id: "lg",
								label: "L"
							}
						]
					})
				})
			] }) : null,
			page === "player" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Style",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.playerStyle,
						onChange: (playerStyle) => patch({ playerStyle }),
						options: [
							{
								id: "immersive",
								label: "Immersive"
							},
							{
								id: "stacked",
								label: "Stacked"
							},
							{
								id: "edge",
								label: "Edge"
							},
							{
								id: "compact",
								label: "Compact"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Artwork size",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.artworkSize,
						onChange: (artworkSize) => patch({ artworkSize }),
						options: [{
							id: "md",
							label: "Medium"
						}, {
							id: "lg",
							label: "Large"
						}]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Background",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.playerBg,
						onChange: (playerBg) => patch({ playerBg }),
						options: [
							{
								id: "ambient",
								label: "Ambient"
							},
							{
								id: "translucent",
								label: "Translucent"
							},
							{
								id: "solid",
								label: "Solid"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Progress",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.progressStyle,
						onChange: (progressStyle) => patch({ progressStyle }),
						options: [{
							id: "thin",
							label: "Line"
						}, {
							id: "thick",
							label: "Bar"
						}]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Buttons",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.transportStyle,
						onChange: (transportStyle) => patch({ transportStyle }),
						options: [{
							id: "filled",
							label: "Filled"
						}, {
							id: "plain",
							label: "Plain"
						}]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Shuffle button",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Shuffle button",
						on: settings.showShuffle,
						onChange: (showShuffle) => patch({ showShuffle })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Repeat button",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Repeat button",
						on: settings.showRepeat,
						onChange: (showRepeat) => patch({ showRepeat })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Favorite button",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Favorite button",
						on: settings.showFavorite,
						onChange: (showFavorite) => patch({ showFavorite })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Gradient motion",
					detail: "Pauses when the player is closed or motion is reduced.",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Gradient motion",
						on: settings.gradientAnim,
						onChange: (gradientAnim) => patch({ gradientAnim })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Ambient artwork tint",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Ambient artwork tint",
						on: settings.ambient,
						onChange: (ambient) => patch({ ambient })
					})
				})
			] }) : null,
			page === "mini" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Style",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.miniStyle,
						onChange: (miniStyle) => patch({ miniStyle }),
						options: [
							{
								id: "glass",
								label: "Glass"
							},
							{
								id: "gradient",
								label: "Gradient"
							},
							{
								id: "ambient",
								label: "Ambient"
							},
							{
								id: "minimal",
								label: "Minimal"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Transparency",
					detail: `${Math.round(settings.miniOpacity * 100)}%`,
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
						className: "w-32",
						"aria-label": "Mini player transparency",
						type: "range",
						min: .45,
						max: .96,
						step: .01,
						value: settings.miniOpacity,
						style: { ["--pct"]: `${(settings.miniOpacity - .45) / .51 * 100}%` },
						onChange: (e) => patch({ miniOpacity: Number(e.target.value) })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Next button",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Next button",
						on: settings.miniNext,
						onChange: (miniNext) => patch({ miniNext })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Progress line",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Progress line",
						on: settings.miniProgress,
						onChange: (miniProgress) => patch({ miniProgress })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Gradient motion",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Gradient motion",
						on: settings.miniGradient,
						onChange: (miniGradient) => patch({ miniGradient })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Compact height",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Compact height",
						on: settings.miniCompact,
						onChange: (miniCompact) => patch({ miniCompact })
					})
				})
			] }) : null,
			page === "navigation" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
					className: "mb-2 text-sm text-muted",
					children: "Up to five destinations. Home stays if you hide everything else."
				}),
				NAV_CATALOG.map((item) => {
					const on = settings.navItems.includes(item.id);
					const index = settings.navItems.indexOf(item.id);
					return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
						className: "flex items-center gap-2 border-b border-line py-2",
						children: [
							/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
								className: "flex-1",
								children: item.label
							}),
							on ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
								className: "flex gap-1 text-sm",
								children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
									type: "button",
									"aria-label": `Move ${item.label} up`,
									onClick: () => patch({ navItems: move(settings.navItems, index, -1) }),
									children: "Up"
								}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
									type: "button",
									"aria-label": `Move ${item.label} down`,
									onClick: () => patch({ navItems: move(settings.navItems, index, 1) }),
									children: "Down"
								})]
							}) : null,
							/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
								label: item.label,
								on,
								onChange: (value) => setNav(item.id, value)
							})
						]
					}, item.id);
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Labels",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Show labels",
						on: settings.navLabels,
						onChange: (navLabels) => patch({ navLabels })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Bar style",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.navStyle,
						onChange: (navStyle) => patch({ navStyle }),
						options: [
							{
								id: "glass",
								label: "Glass"
							},
							{
								id: "translucent",
								label: "Translucent"
							},
							{
								id: "solid",
								label: "Solid"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Active indicator",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.navIndicator,
						onChange: (navIndicator) => patch({ navIndicator }),
						options: [
							{
								id: "pill",
								label: "Pill"
							},
							{
								id: "line",
								label: "Line"
							},
							{
								id: "tint",
								label: "Tint"
							}
						]
					})
				})
			] }) : null,
			page === "playback" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Shuffle new sessions",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Shuffle new sessions",
						on: settings.shuffleDefault,
						onChange: (shuffleDefault) => patch({ shuffleDefault })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Repeat",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.repeatDefault,
						onChange: (repeatDefault) => patch({ repeatDefault }),
						options: [
							{
								id: "off",
								label: "Off"
							},
							{
								id: "all",
								label: "All"
							},
							{
								id: "one",
								label: "One"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Resume on return",
					detail: "Off restores the last song paused. On continues only if it was playing.",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Resume on return",
						on: settings.resumeOnLaunch,
						onChange: (resumeOnLaunch) => patch({ resumeOnLaunch })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Pause when you leave this tab",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Pause when hidden",
						on: settings.pauseWhenHidden,
						onChange: (pauseWhenHidden) => patch({ pauseWhenHidden })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Speed",
					detail: "Pitch stays natural. System lock-screen controls are used when the browser provides them.",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.speed,
						onChange: (speed) => patch({ speed }),
						options: SPEEDS.map((speed) => ({
							id: speed,
							label: `${speed}×`
						}))
					})
				})
			] }) : null,
			page === "library" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
					className: "flex flex-wrap gap-2 py-3",
					children: [
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
							type: "button",
							className: "rounded-full bg-accent px-4 py-2 text-sm text-accent-ink",
							onClick: () => pickFiles(),
							children: "Add audio files"
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
							type: "button",
							className: "rounded-full bg-surface-2 px-4 py-2 text-sm",
							onClick: () => pickFolder(),
							children: "Add a folder"
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
							type: "button",
							className: "rounded-full bg-surface-2 px-4 py-2 text-sm",
							onClick: () => void restore(),
							children: "Restore sketches"
						})
					]
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Hide songs shorter than",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.minDuration,
						onChange: (minDuration) => patch({ minDuration }),
						options: [
							{
								id: 0,
								label: "Off"
							},
							{
								id: 15,
								label: "15s"
							},
							{
								id: 30,
								label: "30s"
							},
							{
								id: 60,
								label: "60s"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Sort",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.sort,
						onChange: (sort) => patch({ sort }),
						options: [
							{
								id: "title",
								label: "Title"
							},
							{
								id: "artist",
								label: "Artist"
							},
							{
								id: "added",
								label: "Added"
							},
							{
								id: "plays",
								label: "Plays"
							}
						]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Direction",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Choice, {
						value: settings.sortDir,
						onChange: (sortDir) => patch({ sortDir }),
						options: [{
							id: "asc",
							label: "Asc"
						}, {
							id: "desc",
							label: "Desc"
						}]
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
					className: "mt-4 mb-1 text-sm text-muted",
					children: "Folders"
				}),
				folders.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
					className: "text-sm text-muted",
					children: "No folders yet."
				}) : folders.map((folder) => {
					const hidden = settings.hiddenFolders.includes(folder.folder);
					return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
						label: folder.folder,
						detail: hidden ? "Hidden" : `${folder.tracks.length} songs`,
						children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
							label: `Hide ${folder.folder}`,
							on: hidden,
							onChange: (on) => patch({ hiddenFolders: on ? [...settings.hiddenFolders, folder.folder] : settings.hiddenFolders.filter((name) => name !== folder.folder) })
						})
					}, folder.folder);
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "mt-4 text-sm text-danger",
					onClick: () => ask({
						title: "Clear the whole library?",
						body: "Songs, sketches, and stored audio in this browser will be removed. Playlists remain, but empty of missing songs.",
						confirm: "Clear library",
						danger: true,
						run: () => clearLibrary()
					}),
					children: "Clear library"
				})
			] }) : null,
			page === "performance" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Reduce animations",
					detail: "Also follows the system reduced-motion setting on launch.",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Reduce animations",
						on: settings.reduceMotion,
						onChange: (reduceMotion) => patch({ reduceMotion })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Disable ambient effects",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Disable ambient effects",
						on: settings.disableEffects,
						onChange: (disableEffects) => patch({ disableEffects })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Row, {
					label: "Lightweight artwork",
					detail: "New imports and sketches use smaller covers.",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Toggle, {
						label: "Lightweight artwork",
						on: settings.lightweightArt,
						onChange: (lightweightArt) => patch({ lightweightArt })
					})
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "mt-4 rounded-full bg-surface-2 px-4 py-2 text-sm",
					onClick: () => void reloadArt(),
					children: "Reload artwork"
				})
			] }) : null
		]
	});
}
function useVisible() {
	const tracks = useMusic((s) => s.tracks);
	const minDuration = useMusic((s) => s.settings.minDuration);
	const hidden = useMusic((s) => s.settings.hiddenFolders);
	return (0, import_react.useMemo)(() => filterTracks(tracks, minDuration, hidden), [
		tracks,
		minDuration,
		hidden
	]);
}
function Header({ title, back }) {
	const goBack = useMusic((s) => s.back);
	const open = useMusic((s) => s.open);
	const setSheet = useMusic((s) => s.setSheet);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("header", {
		className: "page-x mb-4 flex items-center justify-between gap-3 pt-5",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			className: "min-w-0",
			children: [back ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
				type: "button",
				onClick: goBack,
				className: "mb-1 text-sm text-accent",
				children: "Back"
			}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "text-xs tracking-brand text-muted uppercase",
				children: "Velour"
			}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("h1", {
				className: "truncate font-display text-4xl text-fg",
				children: title
			})]
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			className: "flex",
			children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
					label: "Add music",
					onClick: () => pickFiles(),
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Plus, { className: "size-5" })
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
					label: "Sort",
					onClick: () => setSheet({ kind: "sort" }),
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SlidersHorizontal, { className: "size-5" })
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
					label: "Settings",
					onClick: () => open({ kind: "settings" }),
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Settings, { className: "size-5" })
				})
			]
		})]
	});
}
function TrackBrowser({ title, tracks, back }) {
	const viewMode = useMusic((s) => s.settings.viewMode);
	const patch = useMusic((s) => s.patchSettings);
	const playIds = useMusic((s) => s.playIds);
	const selecting = useMusic((s) => s.selecting);
	const setSelecting = useMusic((s) => s.setSelecting);
	const ids = tracks.map((t) => t.id);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "pb-8",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Header, {
				title,
				back
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "page-x mb-3 flex items-center justify-between text-sm",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "text-muted",
					onClick: () => setSelecting(!selecting),
					children: selecting ? "Done" : "Select"
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
					className: "flex rounded-full bg-surface p-1",
					children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: `rounded-full px-3 py-1 ${viewMode === "list" ? "bg-surface-2 text-fg" : "text-muted"}`,
						onClick: () => patch({ viewMode: "list" }),
						children: "List"
					}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: `rounded-full px-3 py-1 ${viewMode === "card" ? "bg-surface-2 text-fg" : "text-muted"}`,
						onClick: () => patch({ viewMode: "card" }),
						children: "Cards"
					})]
				})]
			}),
			tracks.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "page-x text-sm text-muted",
				children: "Nothing here yet."
			}) : viewMode === "card" ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
				className: "card-grid page-x grid gap-3",
				children: tracks.map((track) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SongCard, {
					track,
					onPlay: () => playIds(ids, track.id)
				}, track.id))
			}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
				className: "page-x",
				children: tracks.map((track) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackRow, {
					track,
					onPlay: () => playIds(ids, track.id)
				}, track.id))
			})
		]
	});
}
function HomeView() {
	const tracks = useVisible();
	const all = useMusic((s) => s.tracks);
	const playlists = useMusic((s) => s.playlists);
	const sections = useMusic((s) => s.settings.homeSections);
	const open = useMusic((s) => s.open);
	const playIds = useMusic((s) => s.playIds);
	const preparing = useMusic((s) => s.preparing);
	const albums = (0, import_react.useMemo)(() => groupAlbums(tracks).slice(0, 12), [tracks]);
	const artists = (0, import_react.useMemo)(() => groupArtists(tracks).slice(0, 12), [tracks]);
	const cont = continueTracks(tracks);
	const recent = recentTracks(tracks).slice(0, 8);
	const added = addedTracks(tracks).slice(0, 8);
	const most = mostTracks(tracks).filter((t) => t.playCount > 0).slice(0, 8);
	const favorites = tracks.filter((t) => t.favorite).slice(0, 8);
	const block = (id) => {
		if (id === "continue") return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Continue listening",
			action: "See all",
			onAction: () => open({
				kind: "mix",
				mix: "continue"
			})
		}), cont[0] ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
			type: "button",
			onClick: () => playIds(cont.map((t) => t.id), cont[0].id),
			className: "card panel flex w-full items-center gap-3 p-3 text-left",
			children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
				url: cont[0].artUrl,
				title: cont[0].title,
				className: "size-16"
			}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
				className: "min-w-0",
				children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
						className: "block truncate text-fg",
						children: cont[0].title
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
						className: "block truncate text-sm text-muted",
						children: cont[0].artist
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
						className: "text-xs text-faint tabular-nums",
						children: [formatClock(cont[0].lastPosition), " in"]
					})
				]
			})]
		}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Nothing in progress yet." })] }, id);
		if (id === "recent") return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Recently played",
			action: "See all",
			onAction: () => open({
				kind: "mix",
				mix: "recent"
			})
		}), recent.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Songs you play will gather here." }) : recent.map((t) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackRow, {
			track: t,
			onPlay: () => playIds(recent.map((x) => x.id), t.id)
		}, t.id))] }, id);
		if (id === "added") return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Recently added",
			action: "See all",
			onAction: () => open({
				kind: "mix",
				mix: "added"
			})
		}), added.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Add music and it will show up here." }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x",
			children: added.map((t) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(CollectionCard, {
				title: t.title,
				subtitle: t.artist,
				artUrl: t.artUrl,
				onClick: () => playIds(added.map((x) => x.id), t.id)
			}, t.id))
		})] }, id);
		if (id === "most") return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Most played",
			action: "See all",
			onAction: () => open({
				kind: "mix",
				mix: "most"
			})
		}), most.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Play counts will appear after you listen." }) : most.map((t) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackRow, {
			track: t,
			subtitle: `${t.playCount} plays`,
			onPlay: () => playIds(most.map((x) => x.id), t.id)
		}, t.id))] }, id);
		if (id === "favorites") return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Favorites",
			action: "See all",
			onAction: () => open({ kind: "favorites" })
		}), favorites.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Heart a song and it stays here." }) : favorites.map((t) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackRow, {
			track: t,
			onPlay: () => playIds(favorites.map((x) => x.id), t.id)
		}, t.id))] }, id);
		if (id === "playlists") return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Playlists",
			action: "See all",
			onAction: () => open({ kind: "playlists" })
		}), playlists.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "No playlists yet." }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x",
			children: playlists.map((p) => {
				const first = all.find((t) => t.id === p.trackIds[0]);
				return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(CollectionCard, {
					title: p.name,
					subtitle: `${p.trackIds.length} songs`,
					artUrl: first?.artUrl ?? null,
					onClick: () => open({
						kind: "playlist",
						id: p.id
					})
				}, p.id);
			})
		})] }, id);
		if (id === "albums") return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Albums",
			action: "See all",
			onAction: () => open({ kind: "albums" })
		}), albums.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Albums appear after you add music." }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x",
			children: albums.map((album) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(CollectionCard, {
				title: album.album,
				subtitle: album.artist,
				artUrl: album.tracks[0]?.artUrl ?? null,
				onClick: () => open({
					kind: "album",
					album: album.album,
					artist: album.artist
				})
			}, `${album.album}-${album.artist}`))
		})] }, id);
		return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SectionTitle, {
			title: "Artists",
			action: "See all",
			onAction: () => open({ kind: "artists" })
		}), artists.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Artists appear after you add music." }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x",
			children: artists.map((artist) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(CollectionCard, {
				title: artist.artist,
				subtitle: `${artist.albums} albums`,
				artUrl: artist.tracks[0]?.artUrl ?? null,
				onClick: () => open({
					kind: "artist",
					artist: artist.artist
				})
			}, artist.artist))
		})] }, id);
	};
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "page-x stack-gap flex flex-col pb-8 pt-6",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "flex items-start justify-between",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
						className: "text-xs tracking-brand text-muted uppercase",
						children: "Listening room"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h1", {
						className: "font-display text-5xl italic text-fg",
						children: "Velour"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
						className: "mt-1 text-muted",
						children: greeting()
					})
				] }), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
					className: "flex",
					children: [
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
							label: "Add music",
							onClick: () => pickFiles(),
							children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Plus, { className: "size-5" })
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
							label: "Search",
							onClick: () => open({ kind: "search" }),
							children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Search, { className: "size-5" })
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)(IconBtn, {
							label: "Settings",
							onClick: () => open({ kind: "settings" }),
							children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Settings, { className: "size-5" })
						})
					]
				})]
			}),
			preparing ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("p", {
				className: "text-sm text-accent",
				children: [
					"Preparing ",
					preparing,
					"…"
				]
			}) : null,
			tracks.length === 0 && !preparing ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "card panel p-5",
				children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
						className: "font-display text-3xl",
						children: "The room is quiet"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
						className: "mt-2 text-sm text-muted",
						children: "Add songs from this device. They stay in this browser and are never uploaded."
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						onClick: () => pickFiles(),
						className: "mt-4 rounded-full bg-accent px-4 py-2 text-sm text-accent-ink",
						children: "Add music"
					})
				]
			}) : null,
			sections.map(block)
		]
	});
}
function SongsView() {
	const tracks = useVisible();
	const sort = useMusic((s) => s.settings.sort);
	const dir = useMusic((s) => s.settings.sortDir);
	const sorted = (0, import_react.useMemo)(() => sortTracks(tracks, sort, dir), [
		tracks,
		sort,
		dir
	]);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackBrowser, {
		title: "Songs",
		tracks: sorted
	});
}
function MixView({ mix }) {
	const tracks = useVisible();
	const list = mix === "recent" ? recentTracks(tracks) : mix === "added" ? addedTracks(tracks) : mix === "most" ? mostTracks(tracks) : continueTracks(tracks);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackBrowser, {
		title: mix === "recent" ? "Recently played" : mix === "added" ? "Recently added" : mix === "most" ? "Most played" : "Continue listening",
		tracks: list,
		back: true
	});
}
function FavoritesView() {
	const tracks = useVisible().filter((t) => t.favorite);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackBrowser, {
		title: "Favorites",
		tracks,
		back: true
	});
}
function AlbumsView() {
	const tracks = useVisible();
	const albums = (0, import_react.useMemo)(() => groupAlbums(tracks), [tracks]);
	const open = useMusic((s) => s.open);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "pb-8",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Header, {
			title: "Albums",
			back: true
		}), albums.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
			className: "page-x text-sm text-muted",
			children: "No albums yet."
		}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "card-grid page-x grid gap-3",
			children: albums.map((album) => /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
				type: "button",
				className: "text-left",
				onClick: () => open({
					kind: "album",
					album: album.album,
					artist: album.artist
				}),
				children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
						url: album.tracks[0]?.artUrl,
						title: album.album,
						className: "aspect-square w-full"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
						className: "mt-2 block truncate text-sm",
						children: album.album
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
						className: "block truncate text-xs text-muted",
						children: album.artist
					})
				]
			}, `${album.album}-${album.artist}`))
		})]
	});
}
function AlbumView({ album, artist }) {
	const ordered = [...useVisible().filter((t) => t.album === album && t.artist === artist)].sort((a, b) => (a.trackNo ?? 999) - (b.trackNo ?? 999) || a.title.localeCompare(b.title));
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackBrowser, {
		title: album,
		tracks: ordered,
		back: true
	});
}
function ArtistsView() {
	const tracks = useVisible();
	const artists = (0, import_react.useMemo)(() => groupArtists(tracks), [tracks]);
	const open = useMusic((s) => s.open);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "pb-8",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Header, {
			title: "Artists",
			back: true
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "page-x",
			children: artists.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "No artists yet." }) : artists.map((item) => /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
				type: "button",
				onClick: () => open({
					kind: "artist",
					artist: item.artist
				}),
				className: "flex w-full items-center gap-3 py-2 text-left",
				style: { minHeight: "var(--row-h)" },
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
					url: item.tracks[0]?.artUrl,
					title: item.artist,
					className: "size-12"
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
					className: "block text-fg",
					children: item.artist
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
					className: "text-sm text-muted",
					children: [item.tracks.length, " songs"]
				})] })]
			}, item.artist))
		})]
	});
}
function ArtistView({ artist }) {
	const tracks = sortTracks(useVisible().filter((t) => t.artist === artist), "album", "asc");
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackBrowser, {
		title: artist,
		tracks,
		back: true
	});
}
function FoldersView() {
	const tracks = useMusic((s) => s.tracks);
	const hidden = useMusic((s) => s.settings.hiddenFolders);
	const folders = (0, import_react.useMemo)(() => groupFolders(tracks).filter((f) => !hidden.includes(f.folder)), [tracks, hidden]);
	const open = useMusic((s) => s.open);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "pb-8",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Header, {
			title: "Folders",
			back: true
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "page-x",
			children: folders.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "No folders yet." }) : folders.map((folder) => /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
				type: "button",
				className: "flex w-full items-center justify-between py-3 text-left",
				onClick: () => open({
					kind: "folder",
					folder: folder.folder
				}),
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { children: folder.folder }), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
					className: "text-sm text-muted",
					children: folder.tracks.length
				})]
			}, folder.folder))
		})]
	});
}
function FolderView({ folder }) {
	const tracks = useVisible().filter((t) => t.folder === folder);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackBrowser, {
		title: folder,
		tracks,
		back: true
	});
}
function PlaylistsView() {
	const playlists = useMusic((s) => s.playlists);
	const tracks = useMusic((s) => s.tracks);
	const open = useMusic((s) => s.open);
	const setSheet = useMusic((s) => s.setSheet);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "pb-8",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Header, {
			title: "Playlists",
			back: true
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			className: "page-x",
			children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
				type: "button",
				className: "mb-4 text-sm text-accent",
				onClick: () => setSheet({
					kind: "new-playlist",
					trackIds: []
				}),
				children: "New playlist"
			}), playlists.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Create one from the queue, or start empty." }) : playlists.map((p) => {
				const first = tracks.find((t) => t.id === p.trackIds[0]);
				return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
					type: "button",
					className: "flex w-full items-center gap-3 py-2 text-left",
					onClick: () => open({
						kind: "playlist",
						id: p.id
					}),
					children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Art, {
						url: first?.artUrl,
						title: p.name,
						className: "size-12"
					}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
						className: "block",
						children: p.name
					}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
						className: "text-sm text-muted",
						children: [p.trackIds.length, " songs"]
					})] })]
				}, p.id);
			})]
		})]
	});
}
function PlaylistView({ id }) {
	const playlist = useMusic((s) => s.playlists.find((p) => p.id === id));
	const tracks = useMusic((s) => s.tracks);
	const playIds = useMusic((s) => s.playIds);
	const move = useMusic((s) => s.moveInPlaylist);
	const rename = useMusic((s) => s.renamePlaylist);
	const ask = useMusic((s) => s.ask);
	const removePlaylist = useMusic((s) => s.deletePlaylist);
	const back = useMusic((s) => s.back);
	const [name, setName] = (0, import_react.useState)(playlist?.name ?? "");
	if (!playlist) return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "page-x pt-8",
		children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
			className: "text-muted",
			children: "That playlist is gone."
		}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
			type: "button",
			className: "mt-3 text-accent",
			onClick: back,
			children: "Back"
		})]
	});
	const rows = playlist.trackIds.map((tid) => tracks.find((t) => t.id === tid)).filter((t) => Boolean(t));
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "pb-8",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Header, {
				title: playlist.name,
				back: true
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("form", {
				className: "page-x mb-3 flex gap-2",
				onSubmit: (event) => {
					event.preventDefault();
					rename(playlist.id, name);
				},
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
					value: name,
					onChange: (event) => setName(event.target.value),
					"aria-label": "Playlist name",
					className: "min-w-0 flex-1 rounded-2xl border border-line bg-surface px-3 py-2"
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "submit",
					className: "rounded-full bg-surface-2 px-3 text-sm",
					children: "Rename"
				})]
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "page-x mb-3 flex gap-3 text-sm",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "text-accent",
					disabled: !rows.length,
					onClick: () => playIds(rows.map((t) => t.id), rows[0].id),
					children: "Play"
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "text-danger",
					onClick: () => ask({
						title: `Delete ${playlist.name}?`,
						body: "Songs stay in your library.",
						confirm: "Delete",
						danger: true,
						run: () => removePlaylist(playlist.id)
					}),
					children: "Delete"
				})]
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
				className: "page-x",
				children: rows.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "This playlist is empty." }) : rows.map((track, index) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackRow, {
					track,
					onPlay: () => playIds(rows.map((t) => t.id), track.id),
					showMove: true,
					onUp: () => void move(playlist.id, index, index - 1),
					onDown: () => void move(playlist.id, index, index + 1)
				}, track.id))
			})
		]
	});
}
function SearchView() {
	const query = useMusic((s) => s.query);
	const setQuery = useMusic((s) => s.setQuery);
	const history = useMusic((s) => s.searchHistory);
	const remember = useMusic((s) => s.rememberSearch);
	const clearHistory = useMusic((s) => s.clearSearchHistory);
	const tracks = useVisible();
	const playlists = useMusic((s) => s.playlists);
	const playIds = useMusic((s) => s.playIds);
	const open = useMusic((s) => s.open);
	const results = (0, import_react.useMemo)(() => searchLibrary(query, tracks, playlists), [
		query,
		tracks,
		playlists
	]);
	const empty = query.trim() && !results.tracks.length && !results.albums.length && !results.artists.length && !results.playlists.length && !results.folders.length;
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("section", {
		className: "page-x pb-8 pt-6",
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "text-xs tracking-brand text-muted uppercase",
				children: "Search"
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h1", {
				className: "mb-4 font-display text-4xl",
				children: "Find"
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
				value: query,
				autoFocus: true,
				placeholder: "Songs, artists, albums, playlists",
				"aria-label": "Search library",
				onChange: (event) => setQuery(event.target.value),
				onKeyDown: (event) => {
					if (event.key === "Enter") remember(query);
				},
				className: "mb-4 w-full rounded-2xl border border-line bg-surface px-4 py-3 outline-none"
			}),
			!query.trim() ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "mb-2 flex items-center justify-between",
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
					className: "text-sm text-muted",
					children: "Recent"
				}), history.length ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "text-sm text-accent",
					onClick: clearHistory,
					children: "Clear"
				}) : null]
			}), history.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(EmptyLine, { children: "Searches you run will be remembered on this device." }) : history.map((item) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
				type: "button",
				className: "block py-2 text-left",
				onClick: () => setQuery(item),
				children: item
			}, item))] }) : empty ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)(EmptyLine, { children: [
				"No matches for “",
				query.trim(),
				"”."
			] }) : /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "stack-gap flex flex-col",
				children: [
					results.tracks.length ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
						className: "mb-2 text-sm text-muted",
						children: "Songs"
					}), results.tracks.map((t) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)(TrackRow, {
						track: t,
						onPlay: () => {
							remember(query);
							playIds(results.tracks.map((x) => x.id), t.id);
						}
					}, t.id))] }) : null,
					results.albums.length ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
						className: "mb-2 text-sm text-muted",
						children: "Albums"
					}), results.albums.map((a) => /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
						type: "button",
						className: "block py-2 text-left",
						onClick: () => {
							remember(query);
							open({
								kind: "album",
								album: a.album,
								artist: a.artist
							});
						},
						children: [
							a.album,
							" ",
							/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", {
								className: "text-muted",
								children: ["· ", a.artist]
							})
						]
					}, `${a.album}-${a.artist}`))] }) : null,
					results.artists.length ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
						className: "mb-2 text-sm text-muted",
						children: "Artists"
					}), results.artists.map((name) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "block py-2 text-left",
						onClick: () => {
							remember(query);
							open({
								kind: "artist",
								artist: name
							});
						},
						children: name
					}, name))] }) : null,
					results.playlists.length ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
						className: "mb-2 text-sm text-muted",
						children: "Playlists"
					}), results.playlists.map((p) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "block py-2 text-left",
						onClick: () => {
							remember(query);
							open({
								kind: "playlist",
								id: p.id
							});
						},
						children: p.name
					}, p.id))] }) : null,
					results.folders.length ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
						className: "mb-2 text-sm text-muted",
						children: "Folders"
					}), results.folders.map((name) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "block py-2 text-left",
						onClick: () => {
							remember(query);
							open({
								kind: "folder",
								folder: name
							});
						},
						children: name
					}, name))] }) : null
				]
			})
		]
	});
}
function SelectBar() {
	const selected = useMusic((s) => s.selected);
	const clear = useMusic((s) => s.clearSelection);
	const playIds = useMusic((s) => s.playIds);
	const toggleFavorite = useMusic((s) => s.toggleFavorite);
	const setSheet = useMusic((s) => s.setSheet);
	const notify = useMusic((s) => s.notify);
	if (!selected.length) return null;
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
		className: "page-x pb-2",
		children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
			className: "panel flex items-center justify-between gap-2 rounded-2xl px-3 py-2 text-sm",
			children: [
				/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("span", { children: [selected.length, " selected"] }),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					onClick: () => playIds(selected, selected[0]),
					children: "Play"
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					onClick: () => setSheet({
						kind: "pick-playlist",
						trackIds: selected
					}),
					children: "Playlist"
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					onClick: () => {
						for (const id of selected) toggleFavorite(id);
						notify("Updated favorites.");
					},
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Check, { className: "size-4" })
				}),
				/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					onClick: clear,
					children: "Cancel"
				})
			]
		})
	});
}
var SORTS = [
	{
		id: "title",
		label: "Title"
	},
	{
		id: "artist",
		label: "Artist"
	},
	{
		id: "album",
		label: "Album"
	},
	{
		id: "added",
		label: "Date added"
	},
	{
		id: "duration",
		label: "Duration"
	},
	{
		id: "plays",
		label: "Play count"
	}
];
function SortSheet() {
	const sort = useMusic((s) => s.settings.sort);
	const dir = useMusic((s) => s.settings.sortDir);
	const patch = useMusic((s) => s.patchSettings);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		className: "space-y-2",
		children: [SORTS.map((item) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
			type: "button",
			className: `block w-full rounded-2xl px-3 py-3 text-left ${sort === item.id ? "bg-surface-2 text-accent" : ""}`,
			onClick: () => patch({ sort: item.id }),
			children: item.label
		}, item.id)), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
			type: "button",
			className: "text-sm text-accent",
			onClick: () => patch({ sortDir: dir === "asc" ? "desc" : "asc" }),
			children: dir === "asc" ? "Ascending" : "Descending"
		})]
	});
}
function Sheets() {
	const sheet = useMusic((s) => s.sheet);
	const setSheet = useMusic((s) => s.setSheet);
	const dialog = useMusic((s) => s.dialog);
	const setDialog = useMusic((s) => s.setDialog);
	const playlists = useMusic((s) => s.playlists);
	const tracks = useMusic((s) => s.tracks);
	const addToPlaylist = useMusic((s) => s.addToPlaylist);
	const createPlaylist = useMusic((s) => s.createPlaylist);
	const playback = useMusic((s) => s.playback);
	const notify = useMusic((s) => s.notify);
	const toggleFavorite = useMusic((s) => s.toggleFavorite);
	const open = useMusic((s) => s.open);
	const setPlayerOpen = useMusic((s) => s.setPlayerOpen);
	const playIds = useMusic((s) => s.playIds);
	const removeTrack = useMusic((s) => s.removeTrack);
	const removeFromPlaylist = useMusic((s) => s.removeFromPlaylist);
	const screen = useMusic((s) => s.screen);
	const sleepUntil = useMusic((s) => s.sleepUntil);
	const setSleep = useMusic((s) => s.setSleep);
	const now = useNow(sleepUntil != null);
	const [name, setName] = (0, import_react.useState)("");
	const menuTrack = sheet?.kind === "track-menu" ? tracks.find((t) => t.id === sheet.trackId) : null;
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)(import_jsx_runtime.Fragment, { children: [
		sheet?.kind === "queue" ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SheetFrame, {
			title: "Queue",
			onClose: () => setSheet(null),
			children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(QueueList, {})
		}) : null,
		sheet?.kind === "sort" ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SheetFrame, {
			title: "Sort",
			onClose: () => setSheet(null),
			children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SortSheet, {})
		}) : null,
		sheet?.kind === "speed" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)(SheetFrame, {
			title: "Speed",
			onClose: () => setSheet(null),
			children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
				className: "flex flex-wrap gap-2",
				children: SPEEDS.map((speed) => /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
					type: "button",
					className: `rounded-full px-4 py-2 ${playback.speed === speed ? "bg-accent text-accent-ink" : "bg-surface-2"}`,
					onClick: () => {
						engine.setSpeed(speed);
						useMusic.getState().patchSettings({ speed });
						setSheet(null);
					},
					children: [speed, "×"]
				}, speed))
			}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "mt-3 text-sm text-muted",
				children: "Pitch is preserved by the browser."
			})]
		}) : null,
		sheet?.kind === "sleep" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)(SheetFrame, {
			title: "Sleep",
			onClose: () => setSheet(null),
			children: [sleepUntil ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("p", {
				className: "mb-3 text-sm text-muted",
				children: [
					"Pauses in ",
					formatClock(Math.max(0, (sleepUntil - now) / 1e3)),
					"."
				]
			}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "mb-3 text-sm text-muted",
				children: "Playback pauses when the timer ends."
			}), /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "flex flex-wrap gap-2",
				children: [[
					5,
					15,
					30,
					45,
					60
				].map((min) => /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
					type: "button",
					className: "rounded-full bg-surface-2 px-4 py-2",
					onClick: () => setSleep(min),
					children: [min, " min"]
				}, min)), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "button",
					className: "rounded-full border border-line px-4 py-2",
					onClick: () => setSleep(null),
					children: "Cancel timer"
				})]
			})]
		}) : null,
		sheet?.kind === "details" || sheet?.kind === "track-menu" && menuTrack ? null : null,
		sheet?.kind === "track-menu" && menuTrack ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SheetFrame, {
			title: menuTrack.title,
			onClose: () => setSheet(null),
			children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				className: "flex flex-col",
				children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => {
							playIds([menuTrack.id], menuTrack.id);
							setSheet(null);
						},
						children: "Play"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => {
							engine.playNext(menuTrack.id);
							notify("Will play next.");
							setSheet(null);
						},
						children: "Play next"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => {
							const added = engine.enqueue(menuTrack.id);
							notify(added ? "Added to queue." : "Already in the queue.");
							setSheet(null);
						},
						children: "Add to queue"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => setSheet({
							kind: "pick-playlist",
							trackIds: [menuTrack.id]
						}),
						children: "Add to playlist"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => {
							toggleFavorite(menuTrack.id);
							setSheet(null);
						},
						children: menuTrack.favorite ? "Remove from favorites" : "Add to favorites"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => {
							setPlayerOpen(false);
							setSheet(null);
							open({
								kind: "album",
								album: menuTrack.album,
								artist: menuTrack.artist
							});
						},
						children: "Go to album"
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => {
							setPlayerOpen(false);
							setSheet(null);
							open({
								kind: "artist",
								artist: menuTrack.artist
							});
						},
						children: "Go to artist"
					}),
					screen.kind === "playlist" ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left",
						onClick: () => {
							removeFromPlaylist(screen.id, menuTrack.id);
							setSheet(null);
						},
						children: "Remove from playlist"
					}) : null,
					/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("p", {
						className: "py-3 text-sm text-muted",
						children: [
							menuTrack.mime || "Audio",
							" · ",
							formatClock(menuTrack.duration),
							" · ",
							menuTrack.folder
						]
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
						type: "button",
						className: "py-3 text-left text-danger",
						onClick: () => useMusic.getState().ask({
							title: `Remove ${menuTrack.title}?`,
							body: "It will leave this browser's library.",
							confirm: "Remove",
							danger: true,
							run: () => removeTrack(menuTrack.id)
						}),
						children: "Remove from library"
					})
				]
			})
		}) : null,
		sheet?.kind === "pick-playlist" ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)(SheetFrame, {
			title: "Add to playlist",
			onClose: () => setSheet(null),
			children: [playlists.length === 0 ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
				className: "mb-3 text-sm text-muted",
				children: "No playlists yet."
			}) : playlists.map((playlist) => /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
				type: "button",
				className: "block w-full py-3 text-left",
				onClick: () => void addToPlaylist(playlist.id, sheet.trackIds),
				children: playlist.name
			}, playlist.id)), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
				type: "button",
				className: "mt-2 text-accent",
				onClick: () => setSheet({
					kind: "new-playlist",
					trackIds: sheet.trackIds
				}),
				children: "New playlist"
			})]
		}) : null,
		sheet?.kind === "new-playlist" ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SheetFrame, {
			title: "New playlist",
			onClose: () => setSheet(null),
			children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("form", {
				className: "space-y-3",
				onSubmit: (event) => {
					event.preventDefault();
					createPlaylist(name, sheet.trackIds);
					setName("");
				},
				children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Field, {
					label: "Name",
					value: name,
					onChange: setName,
					placeholder: "Late hours"
				}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
					type: "submit",
					className: "rounded-full bg-accent px-4 py-2 text-sm text-accent-ink",
					children: "Save"
				})]
			})
		}) : null,
		dialog ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: "fixed inset-0 z-[60] grid place-items-center bg-bg/75 px-6",
			role: "presentation",
			children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
				role: "dialog",
				"aria-modal": "true",
				"aria-label": dialog.title,
				className: "panel w-full max-w-sm rounded-3xl p-5",
				children: [
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h2", {
						className: "font-display text-2xl",
						children: dialog.title
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
						className: "mt-2 text-sm text-muted",
						children: dialog.body
					}),
					/* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
						className: "mt-5 flex justify-end gap-2",
						children: [/* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
							type: "button",
							className: "rounded-full px-4 py-2 text-sm",
							onClick: () => setDialog(null),
							children: "Cancel"
						}), /* @__PURE__ */ (0, import_jsx_runtime.jsx)("button", {
							type: "button",
							className: `rounded-full px-4 py-2 text-sm ${dialog.danger ? "bg-danger text-bg" : "bg-accent text-accent-ink"}`,
							onClick: () => {
								const run = dialog.run;
								setDialog(null);
								run();
							},
							children: dialog.confirm
						})]
					})
				]
			})
		}) : null
	] });
}
var ICONS = {
	home: House,
	songs: Music2,
	albums: Disc3,
	artists: Users,
	folders: Folder,
	playlists: ListMusic,
	favorites: Heart,
	search: Search
};
function screenFor(id) {
	if (id === "home") return { kind: "home" };
	if (id === "songs") return { kind: "songs" };
	if (id === "albums") return { kind: "albums" };
	if (id === "artists") return { kind: "artists" };
	if (id === "folders") return { kind: "folders" };
	if (id === "playlists") return { kind: "playlists" };
	if (id === "favorites") return { kind: "favorites" };
	return { kind: "search" };
}
function isTab(screen, id) {
	return screen.kind === id || id === "search" && screen.kind === "search";
}
function Body() {
	const screen = useMusic((s) => s.screen);
	switch (screen.kind) {
		case "home": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(HomeView, {});
		case "songs": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SongsView, {});
		case "albums": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(AlbumsView, {});
		case "album": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(AlbumView, {
			album: screen.album,
			artist: screen.artist
		});
		case "artists": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(ArtistsView, {});
		case "artist": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(ArtistView, { artist: screen.artist });
		case "folders": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(FoldersView, {});
		case "folder": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(FolderView, { folder: screen.folder });
		case "playlists": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(PlaylistsView, {});
		case "playlist": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(PlaylistView, { id: screen.id });
		case "favorites": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(FavoritesView, {});
		case "mix": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(MixView, { mix: screen.mix });
		case "search": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SearchView, {});
		case "settings": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SettingsHome, {});
		case "settings-page": return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(SettingsDetail, { page: screen.page });
		default: return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(HomeView, {});
	}
}
function Dock() {
	const items = useMusic((s) => s.settings.navItems);
	const labels = useMusic((s) => s.settings.navLabels);
	const style = useMusic((s) => s.settings.navStyle);
	const indicator = useMusic((s) => s.settings.navIndicator);
	const screen = useMusic((s) => s.screen);
	const tab = useMusic((s) => s.tab);
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)("nav", {
		className: "dock page-x pt-1",
		"aria-label": "Library",
		children: /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
			className: cn("flex items-stretch justify-around rounded-3xl border border-line px-1 py-1", style === "solid" ? "bg-surface" : "backdrop-blur-md"),
			style: { background: style === "solid" ? void 0 : "color-mix(in oklab, var(--color-surface) 78%, transparent)" },
			children: items.map((id) => {
				const Icon = ICONS[id];
				const active = isTab(screen, id);
				const catalog = id === "home" ? "Home" : id[0].toUpperCase() + id.slice(1);
				return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("button", {
					type: "button",
					"aria-current": active ? "page" : void 0,
					onClick: () => tab(screenFor(id)),
					className: cn("relative flex min-h-11 min-w-11 flex-1 flex-col items-center justify-center gap-0.5 rounded-2xl px-1 text-xs", active ? "text-accent" : "text-muted", active && indicator === "pill" && "bg-surface-2"),
					children: [
						active && indicator === "line" ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { className: "absolute top-1 h-0.5 w-4 rounded-full bg-accent" }) : null,
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Icon, {
							className: "size-5",
							"aria-hidden": "true"
						}),
						labels ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", { children: catalog }) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("span", {
							className: "sr-only",
							children: catalog
						})
					]
				}, id);
			})
		})
	});
}
function AppShell() {
	const boot = useMusic((s) => s.boot);
	const ready = useMusic((s) => s.ready);
	const preparing = useMusic((s) => s.preparing);
	const settings = useMusic((s) => s.settings);
	const toast = useMusic((s) => s.toast);
	const importing = useMusic((s) => s.importing);
	const ambient = useMusic((s) => s.ambient);
	const importFiles = useMusic((s) => s.importFiles);
	const fileRef = (0, import_react.useRef)(null);
	const folderRef = (0, import_react.useRef)(null);
	(0, import_react.useEffect)(() => {
		boot();
	}, [boot]);
	(0, import_react.useEffect)(() => {
		bindPickers(() => fileRef.current?.click(), () => folderRef.current?.click());
	}, []);
	(0, import_react.useEffect)(() => {
		const onKey = (event) => {
			const target = event.target;
			if (target && (target.tagName === "INPUT" || target.tagName === "TEXTAREA" || target.isContentEditable)) return;
			if (event.key === " ") {
				event.preventDefault();
				engine.toggle();
			} else if (event.key === "ArrowRight") engine.seek(engine.getProgress() + 5);
			else if (event.key === "ArrowLeft") engine.seek(Math.max(0, engine.getProgress() - 5));
		};
		window.addEventListener("keydown", onKey);
		return () => window.removeEventListener("keydown", onKey);
	}, []);
	const motion = settings.reduceMotion ? "off" : "on";
	return /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", {
		"data-accent": settings.accent,
		"data-motion": motion,
		"data-text": settings.textScale,
		"data-density": settings.density,
		"data-cols": String(settings.gridColumns),
		"data-thumb": settings.thumbSize,
		className: "mx-auto flex h-dvh w-full max-w-lg flex-col bg-bg text-fg md:max-w-3xl",
		style: {
			"--panel": String(settings.surfaceStyle === "solid" ? 1 : settings.panel),
			"--radius-card": `${settings.cardRadius}px`,
			"--art-radius": `${settings.artRadius}px`,
			"--amb1": ambient?.[0] ?? "var(--color-accent)",
			"--amb2": ambient?.[1] ?? "var(--color-accent)"
		},
		children: [
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
				className: "min-h-0 min-w-0 flex-1 overflow-x-hidden overflow-y-auto",
				children: ready ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)(Body, {}) : /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
					className: "grid h-full place-items-center px-8 text-center",
					children: /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("div", { children: [
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
							className: "text-xs tracking-brand text-muted uppercase",
							children: "Listening room"
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)("h1", {
							className: "font-display text-5xl italic",
							children: "Velour"
						}),
						/* @__PURE__ */ (0, import_jsx_runtime.jsx)("p", {
							className: "mt-3 text-sm text-muted",
							children: preparing ? `Preparing ${preparing}` : "Opening your library"
						})
					] })
				})
			}),
			importing ? /* @__PURE__ */ (0, import_jsx_runtime.jsxs)("p", {
				className: "page-x pb-1 text-xs text-muted",
				children: [
					"Adding ",
					importing.done + 1,
					" of ",
					importing.total
				]
			}) : null,
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(SelectBar, {}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(MiniPlayer, {}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Dock, {}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(PlayerOverlay, {}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)(Sheets, {}),
			toast ? /* @__PURE__ */ (0, import_jsx_runtime.jsx)("div", {
				className: "pointer-events-none fixed bottom-28 left-1/2 z-[70] -translate-x-1/2 rounded-full bg-fg px-4 py-2 text-sm text-bg",
				role: "status",
				children: toast
			}) : null,
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
				ref: fileRef,
				type: "file",
				accept: "audio/*,.mp3,.flac,.wav,.aac,.m4a,.ogg,.opus",
				multiple: true,
				className: "hidden",
				onChange: (event) => {
					const files = [...event.target.files ?? []];
					event.target.value = "";
					if (files.length) importFiles(files);
				}
			}),
			/* @__PURE__ */ (0, import_jsx_runtime.jsx)("input", {
				ref: folderRef,
				type: "file",
				multiple: true,
				className: "hidden",
				webkitdirectory: "",
				directory: "",
				onChange: (event) => {
					const files = [...event.target.files ?? []];
					event.target.value = "";
					if (files.length) importFiles(files);
				}
			})
		]
	});
}
function Home() {
	return /* @__PURE__ */ (0, import_jsx_runtime.jsx)(AppShell, {});
}
export { Home as component };
