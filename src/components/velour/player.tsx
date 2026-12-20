import { useEffect, useState } from "react";
import { useSyncExternalStore } from "react";
import {
  ChevronDown,
  ListMusic,
  Pause,
  Play,
  Repeat,
  Repeat1,
  Shuffle,
  SkipBack,
  SkipForward,
  Square,
} from "lucide-react";
import { sampleColors } from "@/lib/music/covers";
import { engine } from "@/lib/music/engine";
import { formatClock } from "@/lib/music/logic";
import { useMusic } from "@/lib/music/store";
import { cn } from "@/lib/utils";
import { Art, FavIcon, IconBtn } from "@/components/velour/ui";

function useProgress() {
  return useSyncExternalStore(engine.subscribeProgress, engine.getProgress, engine.getProgress);
}

function useTrack(id: string | null) {
  return useMusic((s) => s.tracks.find((t) => t.id === id) ?? null);
}

export function ProgressBar({ thick }: { thick?: boolean }) {
  const position = useProgress();
  const duration = useMusic((s) => {
    const id = s.playback.trackId;
    return s.tracks.find((t) => t.id === id)?.duration ?? 0;
  });
  const [drag, setDrag] = useState<number | null>(null);
  const shown = drag ?? position;
  const pct = duration > 0 ? Math.min(100, (shown / duration) * 100) : 0;
  return (
    <div>
      <input
        type="range"
        min={0}
        max={duration || 0}
        step={0.1}
        value={Number.isFinite(shown) ? shown : 0}
        aria-label="Seek"
        data-thick={thick ? "true" : "false"}
        style={{ ["--pct" as string]: `${pct}%` }}
        onPointerDown={() => setDrag(position)}
        onInput={(event) => setDrag(Number(event.currentTarget.value))}
        onChange={(event) => {
          engine.seek(Number(event.currentTarget.value));
          setDrag(null);
        }}
        onPointerUp={() => setDrag(null)}
      />
      <div className="mt-1 flex justify-between text-xs text-muted tabular-nums">
        <span>{formatClock(shown)}</span>
        <span>{formatClock(duration)}</span>
      </div>
    </div>
  );
}

export function MiniPlayer() {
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
  return (
    <div className="page-x pb-1">
      <div
        className={cn(
          "relative overflow-hidden border border-line",
          settings.miniCompact || settings.miniStyle === "minimal" ? "rounded-2xl" : "rounded-3xl",
          settings.surfaceStyle === "solid" ? "bg-surface" : "backdrop-blur-md",
          gradient && "accent-edge",
        )}
        style={{
          backgroundColor: ambient
            ? "color-mix(in oklab, var(--amb1, var(--color-accent)) 28%, var(--color-surface))"
            : `color-mix(in oklab, var(--color-surface) ${Math.round(settings.miniOpacity * 100)}%, transparent)`,
          backgroundImage: gradient
            ? "linear-gradient(90deg, transparent, color-mix(in oklab, var(--color-accent) 55%, transparent), transparent)"
            : undefined,
        }}
      >
        <div className="flex items-center gap-3 px-2 py-1.5">
          <button type="button" className="flex min-w-0 flex-1 items-center gap-3 text-left" onClick={() => open(true)}>
            <Art url={track.artUrl} title={track.title} className="size-11" />
            <span className="min-w-0">
              <span className="block truncate text-sm text-fg">{track.title}</span>
              <span className="block truncate text-xs text-muted">{track.artist}</span>
            </span>
          </button>
          <IconBtn label={playback.playing ? "Pause" : "Play"} onClick={() => void engine.toggle()}>
            {playback.playing ? <Pause className="size-5" /> : <Play className="size-5" fill="currentColor" />}
          </IconBtn>
          {showNext ? (
            <IconBtn label="Next" onClick={() => void engine.next()}>
              <SkipForward className="size-5" />
            </IconBtn>
          ) : null}
        </div>
        {showProgress ? (
          <div className="h-0.5 bg-line">
            <div className="mini-progress h-full w-full bg-accent" style={{ transform: `scaleX(${pct})` }} />
          </div>
        ) : null}
      </div>
    </div>
  );
}

export function PlayerOverlay() {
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

  useEffect(() => {
    if (!track?.artUrl || !settings.dynamicColor) {
      setAmbient(null);
      return;
    }
    let cancel = false;
    void sampleColors(track.artUrl).then((colors) => {
      if (!cancel) setAmbient(colors);
    });
    return () => {
      cancel = true;
    };
  }, [track?.id, track?.artUrl, settings.dynamicColor, setAmbient]);

  useEffect(() => {
    if (!open) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") setOpen(false);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, setOpen]);

  if (!open || !track) return null;
  const effects = settings.ambient && !settings.disableEffects;
  const live = effects && settings.gradientAnim && !settings.reduceMotion && settings.playerBg === "ambient";
  const artClass =
    settings.playerStyle === "edge"
      ? "player-art-edge aspect-square"
      : settings.artworkSize === "lg" && settings.playerStyle !== "compact"
        ? "player-art-lg aspect-square"
        : "player-art-md aspect-square";

  const wash = (
    <div
      className={cn("ambient-wash pointer-events-none absolute inset-0", live && "is-live")}
      style={{
        ["--amb1" as string]: effects ? (ambient?.[0] ?? "var(--color-accent)") : "transparent",
        ["--amb2" as string]: effects ? (ambient?.[1] ?? "var(--color-accent)") : "transparent",
      }}
    />
  );

  const controls = (
    <div className="mt-6">
      <ProgressBar thick={settings.progressStyle === "thick"} />
      <div className="mt-4 flex items-center justify-between">
        {settings.showShuffle ? (
          <IconBtn label="Shuffle" active={playback.shuffle} onClick={() => engine.setShuffle(!playback.shuffle)}>
            <Shuffle className="size-5" />
          </IconBtn>
        ) : (
          <span className="size-11" />
        )}
        <IconBtn label="Previous" onClick={() => void engine.previous()}>
          <SkipBack className="size-6" />
        </IconBtn>
        <button
          type="button"
          aria-label={playback.playing ? "Pause" : "Play"}
          onClick={() => void engine.toggle()}
          className={cn(
            "grid size-16 place-items-center rounded-full",
            settings.transportStyle === "filled" ? "bg-accent text-accent-ink" : "text-fg",
          )}
        >
          {playback.playing ? <Pause className="size-7" /> : <Play className="size-7" fill="currentColor" />}
        </button>
        <IconBtn label="Next" onClick={() => void engine.next()}>
          <SkipForward className="size-6" />
        </IconBtn>
        {settings.showRepeat ? (
          <IconBtn
            label="Repeat"
            active={playback.repeat !== "off"}
            onClick={() => engine.setRepeat(playback.repeat === "off" ? "all" : playback.repeat === "all" ? "one" : "off")}
          >
            {playback.repeat === "one" ? <Repeat1 className="size-5" /> : <Repeat className="size-5" />}
          </IconBtn>
        ) : (
          <span className="size-11" />
        )}
      </div>
      <div className="mt-2 flex items-center justify-center gap-2 text-sm text-muted">
        <button type="button" className="rounded-full px-3 py-2" onClick={() => setSheet({ kind: "speed" })}>
          {playback.speed}× speed
        </button>
        <button type="button" className="rounded-full px-3 py-2" onClick={() => setSheet({ kind: "sleep" })}>
          Sleep
        </button>
      </div>
      {playback.error ? <p className="mt-3 text-center text-sm text-danger">{playback.error}</p> : null}
    </div>
  );

  const meta = (
    <div className="mt-5 flex items-start gap-3">
      <div className="min-w-0 flex-1">
        <h2 className="truncate font-display text-3xl text-fg">{track.title}</h2>
        <button type="button" className="truncate text-left text-muted" onClick={() => { setOpen(false); openScreen({ kind: "artist", artist: track.artist }); }}>
          {track.artist}
        </button>
        <button
          type="button"
          className="block truncate text-left text-sm text-faint"
          onClick={() => {
            setOpen(false);
            openScreen({ kind: "album", album: track.album, artist: track.artist });
          }}
        >
          {track.album}
        </button>
      </div>
      {settings.showFavorite ? (
        <IconBtn label={track.favorite ? "Remove from favorites" : "Add to favorites"} onClick={() => void toggleFavorite(track.id)}>
          <FavIcon on={track.favorite} />
        </IconBtn>
      ) : null}
    </div>
  );

  return (
    <div
      className={cn(
        "fixed inset-0 z-40 overflow-y-auto",
        settings.playerBg === "solid" ? "bg-bg" : "bg-bg/95",
      )}
      role="dialog"
      aria-label="Now playing"
      style={{
        ["--amb1" as string]: ambient?.[0] ?? "var(--color-accent)",
        ["--amb2" as string]: ambient?.[1] ?? "var(--color-accent)",
      }}
    >
      <div className="relative mx-auto flex min-h-dvh w-full max-w-lg flex-col px-6 pb-8 pt-4">
        {settings.playerBg !== "solid" ? wash : null}
        <div className="relative z-10 mb-4 flex items-center justify-between">
          <IconBtn label="Close player" onClick={() => setOpen(false)}>
            <ChevronDown className="size-6" />
          </IconBtn>
          <p className="text-xs tracking-brand text-muted uppercase">Now playing</p>
          <IconBtn label="Queue" onClick={() => setSheet({ kind: "queue" })}>
            <ListMusic className="size-5" />
          </IconBtn>
        </div>
        {settings.playerStyle === "edge" ? (
          <div className="relative z-10 -mx-6">
            <Art url={track.artUrl} title={`${track.title} artwork`} className={cn(artClass, "rounded-none")} />
            <div className="panel-solid relative z-10 -mt-8 rounded-t-3xl px-6 pb-2 pt-6">
              {meta}
              {controls}
            </div>
          </div>
        ) : settings.playerStyle === "compact" ? (
          <div className="relative z-10 flex flex-1 flex-col justify-end">
            <div className="flex items-center gap-4">
              <Art url={track.artUrl} title={`${track.title} artwork`} className="size-28 shrink-0" />
              <div className="min-w-0 flex-1">{meta}</div>
            </div>
            {controls}
          </div>
        ) : (
          <div className={cn("relative z-10 flex flex-1 flex-col", settings.playerStyle === "stacked" ? "justify-center" : "justify-end")}>
            <Art url={track.artUrl} title={`${track.title} artwork`} className={cn(artClass, "mx-auto shadow-none")} />
            {meta}
            {controls}
          </div>
        )}
        <button
          type="button"
          className="relative z-10 mx-auto mt-4 flex items-center gap-2 text-sm text-faint"
          onClick={() => engine.clear()}
        >
          <Square className="size-3.5" />
          Stop
        </button>
      </div>
    </div>
  );
}

export function QueueList() {
  const queueIds = useMusic((s) => s.playback.queueIds);
  const index = useMusic((s) => s.playback.index);
  const tracks = useMusic((s) => s.tracks);
  const playIds = useMusic((s) => s.playIds);
  const ask = useMusic((s) => s.ask);
  const setSheet = useMusic((s) => s.setSheet);
  const [drag, setDrag] = useState<number | null>(null);
  if (!queueIds.length) return <p className="text-sm text-muted">The queue is empty. Play a song and upcoming tracks will wait here.</p>;
  return (
    <div>
      <ul className="space-y-1">
        {queueIds.map((id, i) => {
          const track = tracks.find((t) => t.id === id);
          if (!track) return null;
          return (
            <li
              key={`${id}-${i}`}
              draggable
              onDragStart={() => setDrag(i)}
              onDragOver={(event) => event.preventDefault()}
              onDrop={() => {
                if (drag != null) engine.move(drag, i);
                setDrag(null);
              }}
              className={cn("flex items-center gap-2 rounded-2xl px-1 py-1", i === index && "bg-surface-2")}
            >
              <button type="button" className="flex min-w-0 flex-1 items-center gap-3 text-left" onClick={() => playIds(queueIds, id)}>
                <Art url={track.artUrl} title={track.title} className="size-10" />
                <span className="min-w-0">
                  <span className={cn("block truncate text-sm", i === index && "text-accent")}>{track.title}</span>
                  <span className="block truncate text-xs text-muted">{i === index ? "Playing" : track.artist}</span>
                </span>
              </button>
              <button type="button" className="px-2 text-sm text-muted" onClick={() => engine.removeAt(i)} aria-label={`Remove ${track.title}`}>
                Remove
              </button>
            </li>
          );
        })}
      </ul>
      <div className="mt-4 flex gap-2">
        <button
          type="button"
          className="rounded-full bg-accent px-4 py-2 text-sm text-accent-ink"
          onClick={() => setSheet({ kind: "new-playlist", trackIds: queueIds })}
        >
          Save as playlist
        </button>
        <button
          type="button"
          className="rounded-full border border-line px-4 py-2 text-sm"
          onClick={() =>
            ask({
              title: "Clear queue?",
              body: "Playback will stop.",
              confirm: "Clear",
              danger: true,
              run: () => engine.clear(),
            })
          }
        >
          Clear
        </button>
      </div>
    </div>
  );
}
