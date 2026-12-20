import { dbGetAudio } from "@/lib/music/db";
import { shuffleAfter } from "@/lib/music/logic";
import type { Playback, RepeatMode, Session } from "@/lib/music/types";

export type TrackFace = {
  title: string;
  artist: string;
  album: string;
  artUrl: string | null;
};

type Handlers = {
  onPlayback: (playback: Playback) => void;
  onSession: (session: Session) => void;
  onProgressSave: (id: string, position: number) => void;
  onPlayed: (id: string) => void;
  resolveTrack: (id: string) => TrackFace | null;
};

let audio: HTMLAudioElement | null = null;
let queueIds: string[] = [];
let index = 0;
let shuffle = false;
let repeat: RepeatMode = "off";
let speed = 1;
let playing = false;
let error: string | null = null;
let objectUrl: string | null = null;
let handlers: Handlers | null = null;
let progress = 0;
const progressListeners = new Set<() => void>();
let lastSavedAt = 0;
let loadToken = 0;
let pendingSeek: number | null = null;
let countedId: string | null = null;

function emitProgress(value: number) {
  if (value !== 0 && Math.abs(value - progress) < 0.05) return;
  progress = value;
  progressListeners.forEach((listener) => listener());
}

function playback(): Playback {
  return {
    trackId: queueIds[index] ?? null,
    queueIds: [...queueIds],
    index,
    shuffle,
    repeat,
    speed,
    playing,
    error,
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
    wasPlaying: playing,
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
  const artwork: MediaImage[] = meta.artUrl
    ? [{ src: meta.artUrl, sizes: "480x480", type: "image/jpeg" }]
    : [];
  navigator.mediaSession.metadata = new MediaMetadata({
    title: meta.title,
    artist: meta.artist,
    album: meta.album,
    artwork,
  });
  navigator.mediaSession.playbackState = playing ? "playing" : "paused";
}

function bindSessionActions() {
  if (!("mediaSession" in navigator)) return;
  const set = (action: MediaSessionAction, fn: MediaSessionActionHandler) => {
    try {
      navigator.mediaSession.setActionHandler(action, fn);
    } catch {
      /* This browser does not expose that action. */
    }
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
    if (now - lastSavedAt > 5000) {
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
      void el.play().catch(() => {
        playing = false;
        emit();
      });
      return;
    }
    if (index < queueIds.length - 1) {
      index += 1;
      void loadCurrent(true);
      return;
    }
    if (repeat === "all" && queueIds.length) {
      index = 0;
      void loadCurrent(true);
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

async function loadCurrent(autoplay: boolean) {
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
        el.currentTime = Math.min(seekTo, Number.isFinite(el.duration) ? Math.max(0, el.duration - 0.25) : seekTo);
      } catch {
        /* Metadata not ready yet. */
      }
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

export const engine = {
  attach(next: Handlers) {
    handlers = next;
    bindSessionActions();
  },
  getProgress() {
    return progress;
  },
  subscribeProgress(listener: () => void) {
    progressListeners.add(listener);
    return () => progressListeners.delete(listener);
  },
  playback,
  async playQueue(ids: string[], startIndex: number, nextShuffle: boolean) {
    queueIds = ids.filter(Boolean);
    if (!queueIds.length) return;
    index = Math.max(0, Math.min(startIndex, queueIds.length - 1));
    shuffle = nextShuffle;
    countedId = null;
    pendingSeek = null;
    await loadCurrent(true);
  },
  async restore(session: Session, autoplay: boolean) {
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
    if (el.paused) {
      try {
        await el.play();
        playing = true;
        error = null;
      } catch {
        playing = false;
        error = "Playback was blocked. Tap play again.";
      }
    } else {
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
  seek(time: number) {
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
  setSpeed(value: number) {
    speed = value;
    if (audio) audio.playbackRate = value;
    emit();
  },
  setRepeat(mode: RepeatMode) {
    repeat = mode;
    emit();
  },
  setShuffle(on: boolean) {
    shuffle = on;
    if (on && queueIds.length > 1) {
      const current = queueIds[index];
      queueIds = shuffleAfter(queueIds, index);
      index = Math.max(0, queueIds.indexOf(current ?? ""));
    }
    emit();
  },
  playNext(id: string) {
    if (!queueIds.length) {
      queueIds = [id];
      index = 0;
      countedId = null;
      void loadCurrent(true);
      return;
    }
    const without = queueIds.filter((item) => item !== id);
    const at = Math.min(without.length, index + 1);
    without.splice(at, 0, id);
    queueIds = without;
    if (index >= queueIds.length) index = queueIds.length - 1;
    emit();
  },
  enqueue(id: string) {
    if (!queueIds.length) {
      queueIds = [id];
      index = 0;
      countedId = null;
      void loadCurrent(false);
      return true;
    }
    if (queueIds.includes(id)) return false;
    queueIds = [...queueIds, id];
    emit();
    return true;
  },
  removeAt(position: number) {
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
      void loadCurrent(playing);
      return;
    }
    emit();
  },
  move(from: number, to: number) {
    if (from === to || from < 0 || to < 0 || from >= queueIds.length || to >= queueIds.length) return;
    const current = queueIds[index];
    const next = [...queueIds];
    const [item] = next.splice(from, 1);
    next.splice(to, 0, item!);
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
  },
};
