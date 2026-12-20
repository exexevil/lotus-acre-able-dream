import { useEffect, useRef, useState, type MouseEvent, type ReactNode } from "react";
import {
  ArrowDown,
  ArrowUp,
  Heart,
  MoreHorizontal,
  Pause,
  Play,
} from "lucide-react";
import { formatClock } from "@/lib/music/logic";
import { useMusic } from "@/lib/music/store";
import type { Track } from "@/lib/music/types";
import { cn } from "@/lib/utils";

export function Art({
  url,
  title,
  className,
}: {
  url: string | null | undefined;
  title: string;
  className?: string;
}) {
  const [failed, setFailed] = useState(false);
  const letter = (title || "?").slice(0, 1).toUpperCase();
  if (!url || failed) {
    return (
      <div
        className={cn("art grid place-items-center bg-surface-2 font-display text-2xl text-accent", className)}
        aria-hidden="true"
      >
        {letter}
      </div>
    );
  }
  return (
    <img
      src={url}
      alt=""
      className={cn("art object-cover", className)}
      onError={() => setFailed(true)}
    />
  );
}

export function IconBtn({
  label,
  onClick,
  children,
  active,
  className,
}: {
  label: string;
  onClick: () => void;
  children: ReactNode;
  active?: boolean;
  className?: string;
}) {
  return (
    <button
      type="button"
      aria-label={label}
      aria-pressed={active}
      onClick={onClick}
      className={cn(
        "grid size-11 place-items-center rounded-full text-fg transition-opacity hover:opacity-80",
        active && "text-accent",
        className,
      )}
    >
      {children}
    </button>
  );
}

export function useLongPress(onLong: () => void) {
  const timer = useRef(0);
  const fired = useRef(false);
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
    onContextMenu: (event: MouseEvent) => {
      event.preventDefault();
      fired.current = true;
      onLong();
    },
    consumeClick: () => fired.current,
  };
}

export function TrackRow({
  track,
  subtitle,
  onPlay,
  showMove,
  onUp,
  onDown,
}: {
  track: Track;
  subtitle?: string;
  onPlay: () => void;
  showMove?: boolean;
  onUp?: () => void;
  onDown?: () => void;
}) {
  const selecting = useMusic((s) => s.selecting);
  const selected = useMusic((s) => s.selected.includes(track.id));
  const toggleSelect = useMusic((s) => s.toggleSelect);
  const currentId = useMusic((s) => s.playback.trackId);
  const playing = useMusic((s) => s.playback.playing);
  const press = useLongPress(() => toggleSelect(track.id));
  const active = currentId === track.id;
  return (
    <div
      className={cn(
        "flex items-center gap-3 px-1",
        selected && "rounded-2xl bg-surface-2",
      )}
      style={{ minHeight: "var(--row-h)" }}
    >
      <button
        type="button"
        className="flex min-w-0 flex-1 items-center gap-3 text-left"
        onClick={() => {
          if (press.consumeClick() || selecting) {
            toggleSelect(track.id);
            return;
          }
          onPlay();
        }}
        {...press}
      >
        <Art url={track.artUrl} title={track.title} className="thumb shrink-0" />
        <span className="min-w-0 flex-1">
          <span className={cn("block truncate text-fg", active && "text-accent")}>{track.title}</span>
          <span className="block truncate text-sm text-muted">{subtitle ?? track.artist}</span>
        </span>
        {active && playing ? (
          <Pause className="size-4 shrink-0 text-accent" aria-hidden="true" />
        ) : null}
        <span className="shrink-0 text-sm text-faint tabular-nums">{formatClock(track.duration)}</span>
      </button>
      {showMove ? (
        <span className="flex">
          <IconBtn label="Move up" onClick={() => onUp?.()} className="size-9">
            <ArrowUp className="size-4" />
          </IconBtn>
          <IconBtn label="Move down" onClick={() => onDown?.()} className="size-9">
            <ArrowDown className="size-4" />
          </IconBtn>
        </span>
      ) : null}
      <IconBtn label={`Actions for ${track.title}`} onClick={() => useMusic.getState().setSheet({ kind: "track-menu", trackId: track.id })} className="size-9">
        <MoreHorizontal className="size-4" />
      </IconBtn>
      {selecting ? (
        <span
          className={cn(
            "grid size-5 place-items-center rounded-full border border-line text-xs",
            selected && "border-accent bg-accent text-accent-ink",
          )}
          aria-hidden="true"
        >
          {selected ? "✓" : ""}
        </span>
      ) : null}
    </div>
  );
}

export function SongCard({ track, onPlay }: { track: Track; onPlay: () => void }) {
  const toggleSelect = useMusic((s) => s.toggleSelect);
  const selected = useMusic((s) => s.selected.includes(track.id));
  const selecting = useMusic((s) => s.selecting);
  const press = useLongPress(() => toggleSelect(track.id));
  return (
    <button
      type="button"
      onClick={() => {
        if (press.consumeClick() || selecting) {
          toggleSelect(track.id);
          return;
        }
        onPlay();
      }}
      {...press}
      className={cn("card panel overflow-hidden text-left", selected && "ring-2 ring-accent")}
    >
      <Art url={track.artUrl} title={track.title} className="aspect-square w-full rounded-none" />
      <span className="block px-3 py-2.5">
        <span className="block truncate text-sm text-fg">{track.title}</span>
        <span className="block truncate text-xs text-muted">{track.artist}</span>
      </span>
    </button>
  );
}

export function CollectionCard({
  title,
  subtitle,
  artUrl,
  onClick,
}: {
  title: string;
  subtitle: string;
  artUrl: string | null;
  onClick: () => void;
}) {
  return (
    <button type="button" onClick={onClick} className="w-36 shrink-0 snap-start text-left">
      <Art url={artUrl} title={title} className="aspect-square w-full" />
      <span className="mt-2 block truncate text-sm text-fg">{title}</span>
      <span className="block truncate text-xs text-muted">{subtitle}</span>
    </button>
  );
}

export function SectionTitle({
  title,
  action,
  onAction,
}: {
  title: string;
  action?: string;
  onAction?: () => void;
}) {
  return (
    <div className="mb-3 flex items-end justify-between gap-3">
      <h2 className="font-display text-2xl text-fg">{title}</h2>
      {action && onAction ? (
        <button type="button" onClick={onAction} className="text-sm text-accent">
          {action}
        </button>
      ) : null}
    </div>
  );
}

export function EmptyLine({ children }: { children: ReactNode }) {
  return <p className="text-sm text-muted">{children}</p>;
}

export function PlayMark({ active }: { active?: boolean }) {
  return active ? <Pause className="size-4" /> : <Play className="size-4" fill="currentColor" />;
}

export function FavIcon({ on }: { on: boolean }) {
  return <Heart className={cn("size-5", on && "fill-accent text-accent")} />;
}

export function SheetFrame({
  title,
  onClose,
  children,
}: {
  title: string;
  onClose: () => void;
  children: ReactNode;
}) {
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);
  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-bg/70 sm:items-center" role="presentation" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className="panel max-h-[80dvh] w-full max-w-lg overflow-y-auto rounded-t-3xl p-5 sm:rounded-3xl"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="mb-4 flex items-center justify-between gap-3">
          <h2 className="font-display text-2xl">{title}</h2>
          <button type="button" onClick={onClose} className="text-sm text-muted">
            Close
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

export function Field({
  label,
  value,
  onChange,
  placeholder,
}: {
  label: string;
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
}) {
  return (
    <label className="block">
      <span className="mb-1 block text-sm text-muted">{label}</span>
      <input
        value={value}
        placeholder={placeholder}
        onChange={(event) => onChange(event.target.value)}
        className="w-full rounded-2xl border border-line bg-bg px-3 py-3 text-fg outline-none"
      />
    </label>
  );
}

export function useNow(active: boolean) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    if (!active) return;
    const id = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, [active]);
  return now;
}
