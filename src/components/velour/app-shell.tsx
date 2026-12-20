import { useEffect, useRef, type CSSProperties, type InputHTMLAttributes } from "react";
import {
  Disc3,
  Folder,
  Heart,
  House,
  ListMusic,
  Music2,
  Search,
  Users,
} from "lucide-react";
import { engine } from "@/lib/music/engine";
import { useMusic } from "@/lib/music/store";
import type { NavId, Screen } from "@/lib/music/types";
import { cn } from "@/lib/utils";
import { bindPickers } from "@/components/velour/pickers";
import { MiniPlayer, PlayerOverlay } from "@/components/velour/player";
import { SettingsDetail, SettingsHome } from "@/components/velour/settings";
import { Sheets } from "@/components/velour/sheets";
import {
  AlbumView,
  AlbumsView,
  ArtistView,
  ArtistsView,
  FavoritesView,
  FolderView,
  FoldersView,
  HomeView,
  MixView,
  PlaylistView,
  PlaylistsView,
  SearchView,
  SelectBar,
  SongsView,
} from "@/components/velour/views";

const ICONS: Record<NavId, typeof House> = {
  home: House,
  songs: Music2,
  albums: Disc3,
  artists: Users,
  folders: Folder,
  playlists: ListMusic,
  favorites: Heart,
  search: Search,
};

function screenFor(id: NavId): Screen {
  if (id === "home") return { kind: "home" };
  if (id === "songs") return { kind: "songs" };
  if (id === "albums") return { kind: "albums" };
  if (id === "artists") return { kind: "artists" };
  if (id === "folders") return { kind: "folders" };
  if (id === "playlists") return { kind: "playlists" };
  if (id === "favorites") return { kind: "favorites" };
  return { kind: "search" };
}

function isTab(screen: Screen, id: NavId) {
  return screen.kind === id || (id === "search" && screen.kind === "search");
}

function Body() {
  const screen = useMusic((s) => s.screen);
  switch (screen.kind) {
    case "home":
      return <HomeView />;
    case "songs":
      return <SongsView />;
    case "albums":
      return <AlbumsView />;
    case "album":
      return <AlbumView album={screen.album} artist={screen.artist} />;
    case "artists":
      return <ArtistsView />;
    case "artist":
      return <ArtistView artist={screen.artist} />;
    case "folders":
      return <FoldersView />;
    case "folder":
      return <FolderView folder={screen.folder} />;
    case "playlists":
      return <PlaylistsView />;
    case "playlist":
      return <PlaylistView id={screen.id} />;
    case "favorites":
      return <FavoritesView />;
    case "mix":
      return <MixView mix={screen.mix} />;
    case "search":
      return <SearchView />;
    case "settings":
      return <SettingsHome />;
    case "settings-page":
      return <SettingsDetail page={screen.page} />;
    default:
      return <HomeView />;
  }
}

function Dock() {
  const items = useMusic((s) => s.settings.navItems);
  const labels = useMusic((s) => s.settings.navLabels);
  const style = useMusic((s) => s.settings.navStyle);
  const indicator = useMusic((s) => s.settings.navIndicator);
  const screen = useMusic((s) => s.screen);
  const tab = useMusic((s) => s.tab);
  return (
    <nav className="dock page-x pt-1" aria-label="Library">
      <div
        className={cn(
          "flex items-stretch justify-around rounded-3xl border border-line px-1 py-1",
          style === "solid" ? "bg-surface" : "backdrop-blur-md",
        )}
        style={{
          background:
            style === "solid"
              ? undefined
              : "color-mix(in oklab, var(--color-surface) 78%, transparent)",
        }}
      >
        {items.map((id) => {
          const Icon = ICONS[id];
          const active = isTab(screen, id);
          const catalog = id === "home" ? "Home" : id[0]!.toUpperCase() + id.slice(1);
          return (
            <button
              key={id}
              type="button"
              aria-current={active ? "page" : undefined}
              onClick={() => tab(screenFor(id))}
              className={cn(
                "relative flex min-h-11 min-w-11 flex-1 flex-col items-center justify-center gap-0.5 rounded-2xl px-1 text-xs",
                active ? "text-accent" : "text-muted",
                active && indicator === "pill" && "bg-surface-2",
              )}
            >
              {active && indicator === "line" ? <span className="absolute top-1 h-0.5 w-4 rounded-full bg-accent" /> : null}
              <Icon className="size-5" aria-hidden="true" />
              {labels ? <span>{catalog}</span> : <span className="sr-only">{catalog}</span>}
            </button>
          );
        })}
      </div>
    </nav>
  );
}

export function AppShell() {
  const boot = useMusic((s) => s.boot);
  const ready = useMusic((s) => s.ready);
  const preparing = useMusic((s) => s.preparing);
  const settings = useMusic((s) => s.settings);
  const toast = useMusic((s) => s.toast);
  const importing = useMusic((s) => s.importing);
  const ambient = useMusic((s) => s.ambient);
  const importFiles = useMusic((s) => s.importFiles);
  const fileRef = useRef<HTMLInputElement>(null);
  const folderRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    void boot();
  }, [boot]);

  useEffect(() => {
    bindPickers(
      () => fileRef.current?.click(),
      () => folderRef.current?.click(),
    );
  }, []);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      if (target && (target.tagName === "INPUT" || target.tagName === "TEXTAREA" || target.isContentEditable)) return;
      if (event.key === " ") {
        event.preventDefault();
        void engine.toggle();
      } else if (event.key === "ArrowRight") {
        engine.seek(engine.getProgress() + 5);
      } else if (event.key === "ArrowLeft") {
        engine.seek(Math.max(0, engine.getProgress() - 5));
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);

  const motion = settings.reduceMotion ? "off" : "on";

  return (
    <div
      data-accent={settings.accent}
      data-motion={motion}
      data-text={settings.textScale}
      data-density={settings.density}
      data-cols={String(settings.gridColumns)}
      data-thumb={settings.thumbSize}
      className="mx-auto flex h-dvh w-full max-w-lg flex-col bg-bg text-fg md:max-w-3xl"
      style={
        {
          "--panel": String(settings.surfaceStyle === "solid" ? 1 : settings.panel),
          "--radius-card": `${settings.cardRadius}px`,
          "--art-radius": `${settings.artRadius}px`,
          "--amb1": ambient?.[0] ?? "var(--color-accent)",
          "--amb2": ambient?.[1] ?? "var(--color-accent)",
        } as CSSProperties
      }
    >
      <div className="min-h-0 min-w-0 flex-1 overflow-x-hidden overflow-y-auto">
        {ready ? (
          <Body />
        ) : (
          <div className="grid h-full place-items-center px-8 text-center">
            <div>
              <p className="text-xs tracking-brand text-muted uppercase">Listening room</p>
              <h1 className="font-display text-5xl italic">Velour</h1>
              <p className="mt-3 text-sm text-muted">{preparing ? `Preparing ${preparing}` : "Opening your library"}</p>
            </div>
          </div>
        )}
      </div>
      {importing ? (
        <p className="page-x pb-1 text-xs text-muted">
          Adding {importing.done + 1} of {importing.total}
        </p>
      ) : null}
      <SelectBar />
      <MiniPlayer />
      <Dock />
      <PlayerOverlay />
      <Sheets />
      {toast ? (
        <div className="pointer-events-none fixed bottom-28 left-1/2 z-[70] -translate-x-1/2 rounded-full bg-fg px-4 py-2 text-sm text-bg" role="status">
          {toast}
        </div>
      ) : null}
      <input
        ref={fileRef}
        type="file"
        accept="audio/*,.mp3,.flac,.wav,.aac,.m4a,.ogg,.opus"
        multiple
        className="hidden"
        onChange={(event) => {
          const files = [...(event.target.files ?? [])];
          event.target.value = "";
          if (files.length) void importFiles(files);
        }}
      />
      <input
        ref={folderRef}
        type="file"
        multiple
        className="hidden"
        {...({ webkitdirectory: "", directory: "" } as InputHTMLAttributes<HTMLInputElement>)}
        onChange={(event) => {
          const files = [...(event.target.files ?? [])];
          event.target.value = "";
          if (files.length) void importFiles(files);
        }}
      />
    </div>
  );
}
