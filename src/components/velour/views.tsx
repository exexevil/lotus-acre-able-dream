import { useMemo, useState } from "react";
import { Check, Plus, Search, Settings, SlidersHorizontal } from "lucide-react";
import {
  addedTracks,
  continueTracks,
  filterTracks,
  formatClock,
  greeting,
  groupAlbums,
  groupArtists,
  groupFolders,
  mostTracks,
  recentTracks,
  searchLibrary,
  sortTracks,
} from "@/lib/music/logic";
import { useMusic } from "@/lib/music/store";
import type { HomeSection, SortKey, Track } from "@/lib/music/types";
import { pickFiles } from "@/components/velour/pickers";
import {
  Art,
  CollectionCard,
  EmptyLine,
  IconBtn,
  SectionTitle,
  SongCard,
  TrackRow,
} from "@/components/velour/ui";

function useVisible() {
  const tracks = useMusic((s) => s.tracks);
  const minDuration = useMusic((s) => s.settings.minDuration);
  const hidden = useMusic((s) => s.settings.hiddenFolders);
  return useMemo(() => filterTracks(tracks, minDuration, hidden), [tracks, minDuration, hidden]);
}

function Header({ title, back }: { title: string; back?: boolean }) {
  const goBack = useMusic((s) => s.back);
  const open = useMusic((s) => s.open);
  const setSheet = useMusic((s) => s.setSheet);
  return (
    <header className="page-x mb-4 flex items-center justify-between gap-3 pt-5">
      <div className="min-w-0">
        {back ? (
          <button type="button" onClick={goBack} className="mb-1 text-sm text-accent">
            Back
          </button>
        ) : (
          <p className="text-xs tracking-brand text-muted uppercase">Velour</p>
        )}
        <h1 className="truncate font-display text-4xl text-fg">{title}</h1>
      </div>
      <div className="flex">
        <IconBtn label="Add music" onClick={() => pickFiles()}>
          <Plus className="size-5" />
        </IconBtn>
        <IconBtn label="Sort" onClick={() => setSheet({ kind: "sort" })}>
          <SlidersHorizontal className="size-5" />
        </IconBtn>
        <IconBtn label="Settings" onClick={() => open({ kind: "settings" })}>
          <Settings className="size-5" />
        </IconBtn>
      </div>
    </header>
  );
}

function TrackBrowser({
  title,
  tracks,
  back,
}: {
  title: string;
  tracks: Track[];
  back?: boolean;
}) {
  const viewMode = useMusic((s) => s.settings.viewMode);
  const patch = useMusic((s) => s.patchSettings);
  const playIds = useMusic((s) => s.playIds);
  const selecting = useMusic((s) => s.selecting);
  const setSelecting = useMusic((s) => s.setSelecting);
  const ids = tracks.map((t) => t.id);
  return (
    <section className="pb-8">
      <Header title={title} back={back} />
      <div className="page-x mb-3 flex items-center justify-between text-sm">
        <button type="button" className="text-muted" onClick={() => setSelecting(!selecting)}>
          {selecting ? "Done" : "Select"}
        </button>
        <div className="flex rounded-full bg-surface p-1">
          <button
            type="button"
            className={`rounded-full px-3 py-1 ${viewMode === "list" ? "bg-surface-2 text-fg" : "text-muted"}`}
            onClick={() => patch({ viewMode: "list" })}
          >
            List
          </button>
          <button
            type="button"
            className={`rounded-full px-3 py-1 ${viewMode === "card" ? "bg-surface-2 text-fg" : "text-muted"}`}
            onClick={() => patch({ viewMode: "card" })}
          >
            Cards
          </button>
        </div>
      </div>
      {tracks.length === 0 ? (
        <p className="page-x text-sm text-muted">Nothing here yet.</p>
      ) : viewMode === "card" ? (
        <div className="card-grid page-x grid gap-3">
          {tracks.map((track) => (
            <SongCard key={track.id} track={track} onPlay={() => playIds(ids, track.id)} />
          ))}
        </div>
      ) : (
        <div className="page-x">
          {tracks.map((track) => (
            <TrackRow key={track.id} track={track} onPlay={() => playIds(ids, track.id)} />
          ))}
        </div>
      )}
    </section>
  );
}

export function HomeView() {
  const tracks = useVisible();
  const all = useMusic((s) => s.tracks);
  const playlists = useMusic((s) => s.playlists);
  const sections = useMusic((s) => s.settings.homeSections);
  const open = useMusic((s) => s.open);
  const playIds = useMusic((s) => s.playIds);
  const preparing = useMusic((s) => s.preparing);
  const albums = useMemo(() => groupAlbums(tracks).slice(0, 12), [tracks]);
  const artists = useMemo(() => groupArtists(tracks).slice(0, 12), [tracks]);
  const cont = continueTracks(tracks);
  const recent = recentTracks(tracks).slice(0, 8);
  const added = addedTracks(tracks).slice(0, 8);
  const most = mostTracks(tracks).filter((t) => t.playCount > 0).slice(0, 8);
  const favorites = tracks.filter((t) => t.favorite).slice(0, 8);

  const block = (id: HomeSection) => {
    if (id === "continue") {
      return (
        <section key={id}>
          <SectionTitle title="Continue listening" action="See all" onAction={() => open({ kind: "mix", mix: "continue" })} />
          {cont[0] ? (
            <button
              type="button"
              onClick={() => playIds(cont.map((t) => t.id), cont[0]!.id)}
              className="card panel flex w-full items-center gap-3 p-3 text-left"
            >
              <Art url={cont[0].artUrl} title={cont[0].title} className="size-16" />
              <span className="min-w-0">
                <span className="block truncate text-fg">{cont[0].title}</span>
                <span className="block truncate text-sm text-muted">{cont[0].artist}</span>
                <span className="text-xs text-faint tabular-nums">{formatClock(cont[0].lastPosition)} in</span>
              </span>
            </button>
          ) : (
            <EmptyLine>Nothing in progress yet.</EmptyLine>
          )}
        </section>
      );
    }
    if (id === "recent") {
      return (
        <section key={id}>
          <SectionTitle title="Recently played" action="See all" onAction={() => open({ kind: "mix", mix: "recent" })} />
          {recent.length === 0 ? <EmptyLine>Songs you play will gather here.</EmptyLine> : recent.map((t) => (
            <TrackRow key={t.id} track={t} onPlay={() => playIds(recent.map((x) => x.id), t.id)} />
          ))}
        </section>
      );
    }
    if (id === "added") {
      return (
        <section key={id}>
          <SectionTitle title="Recently added" action="See all" onAction={() => open({ kind: "mix", mix: "added" })} />
          {added.length === 0 ? <EmptyLine>Add music and it will show up here.</EmptyLine> : (
            <div className="scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x">
              {added.map((t) => (
                <CollectionCard key={t.id} title={t.title} subtitle={t.artist} artUrl={t.artUrl} onClick={() => playIds(added.map((x) => x.id), t.id)} />
              ))}
            </div>
          )}
        </section>
      );
    }
    if (id === "most") {
      return (
        <section key={id}>
          <SectionTitle title="Most played" action="See all" onAction={() => open({ kind: "mix", mix: "most" })} />
          {most.length === 0 ? <EmptyLine>Play counts will appear after you listen.</EmptyLine> : most.map((t) => (
            <TrackRow key={t.id} track={t} subtitle={`${t.playCount} plays`} onPlay={() => playIds(most.map((x) => x.id), t.id)} />
          ))}
        </section>
      );
    }
    if (id === "favorites") {
      return (
        <section key={id}>
          <SectionTitle title="Favorites" action="See all" onAction={() => open({ kind: "favorites" })} />
          {favorites.length === 0 ? <EmptyLine>Heart a song and it stays here.</EmptyLine> : favorites.map((t) => (
            <TrackRow key={t.id} track={t} onPlay={() => playIds(favorites.map((x) => x.id), t.id)} />
          ))}
        </section>
      );
    }
    if (id === "playlists") {
      return (
        <section key={id}>
          <SectionTitle title="Playlists" action="See all" onAction={() => open({ kind: "playlists" })} />
          {playlists.length === 0 ? <EmptyLine>No playlists yet.</EmptyLine> : (
            <div className="scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x">
              {playlists.map((p) => {
                const first = all.find((t) => t.id === p.trackIds[0]);
                return (
                  <CollectionCard
                    key={p.id}
                    title={p.name}
                    subtitle={`${p.trackIds.length} songs`}
                    artUrl={first?.artUrl ?? null}
                    onClick={() => open({ kind: "playlist", id: p.id })}
                  />
                );
              })}
            </div>
          )}
        </section>
      );
    }
    if (id === "albums") {
      return (
        <section key={id}>
          <SectionTitle title="Albums" action="See all" onAction={() => open({ kind: "albums" })} />
          {albums.length === 0 ? <EmptyLine>Albums appear after you add music.</EmptyLine> : (
            <div className="scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x">
              {albums.map((album) => (
                <CollectionCard
                  key={`${album.album}-${album.artist}`}
                  title={album.album}
                  subtitle={album.artist}
                  artUrl={album.tracks[0]?.artUrl ?? null}
                  onClick={() => open({ kind: "album", album: album.album, artist: album.artist })}
                />
              ))}
            </div>
          )}
        </section>
      );
    }
    return (
      <section key={id}>
        <SectionTitle title="Artists" action="See all" onAction={() => open({ kind: "artists" })} />
        {artists.length === 0 ? <EmptyLine>Artists appear after you add music.</EmptyLine> : (
          <div className="scroll-rail -mx-1 flex gap-3 overflow-x-auto px-1 snap-x">
            {artists.map((artist) => (
              <CollectionCard
                key={artist.artist}
                title={artist.artist}
                subtitle={`${artist.albums} albums`}
                artUrl={artist.tracks[0]?.artUrl ?? null}
                onClick={() => open({ kind: "artist", artist: artist.artist })}
              />
            ))}
          </div>
        )}
      </section>
    );
  };

  return (
    <div className="page-x stack-gap flex flex-col pb-8 pt-6">
      <div className="flex items-start justify-between">
        <div>
          <p className="text-xs tracking-brand text-muted uppercase">Listening room</p>
          <h1 className="font-display text-5xl italic text-fg">Velour</h1>
          <p className="mt-1 text-muted">{greeting()}</p>
        </div>
        <div className="flex">
          <IconBtn label="Add music" onClick={() => pickFiles()}>
            <Plus className="size-5" />
          </IconBtn>
          <IconBtn label="Search" onClick={() => open({ kind: "search" })}>
            <Search className="size-5" />
          </IconBtn>
          <IconBtn label="Settings" onClick={() => open({ kind: "settings" })}>
            <Settings className="size-5" />
          </IconBtn>
        </div>
      </div>
      {preparing ? <p className="text-sm text-accent">Preparing {preparing}…</p> : null}
      {tracks.length === 0 && !preparing ? (
        <div className="card panel p-5">
          <h2 className="font-display text-3xl">The room is quiet</h2>
          <p className="mt-2 text-sm text-muted">Add songs from this device. They stay in this browser and are never uploaded.</p>
          <button type="button" onClick={() => pickFiles()} className="mt-4 rounded-full bg-accent px-4 py-2 text-sm text-accent-ink">
            Add music
          </button>
        </div>
      ) : null}
      {sections.map(block)}
    </div>
  );
}

export function SongsView() {
  const tracks = useVisible();
  const sort = useMusic((s) => s.settings.sort);
  const dir = useMusic((s) => s.settings.sortDir);
  const sorted = useMemo(() => sortTracks(tracks, sort, dir), [tracks, sort, dir]);
  return <TrackBrowser title="Songs" tracks={sorted} />;
}

export function MixView({ mix }: { mix: "recent" | "added" | "most" | "continue" }) {
  const tracks = useVisible();
  const list =
    mix === "recent" ? recentTracks(tracks) : mix === "added" ? addedTracks(tracks) : mix === "most" ? mostTracks(tracks) : continueTracks(tracks);
  const title = mix === "recent" ? "Recently played" : mix === "added" ? "Recently added" : mix === "most" ? "Most played" : "Continue listening";
  return <TrackBrowser title={title} tracks={list} back />;
}

export function FavoritesView() {
  const tracks = useVisible().filter((t) => t.favorite);
  return <TrackBrowser title="Favorites" tracks={tracks} back />;
}

export function AlbumsView() {
  const tracks = useVisible();
  const albums = useMemo(() => groupAlbums(tracks), [tracks]);
  const open = useMusic((s) => s.open);
  return (
    <section className="pb-8">
      <Header title="Albums" back />
      {albums.length === 0 ? <p className="page-x text-sm text-muted">No albums yet.</p> : (
        <div className="card-grid page-x grid gap-3">
          {albums.map((album) => (
            <button
              key={`${album.album}-${album.artist}`}
              type="button"
              className="text-left"
              onClick={() => open({ kind: "album", album: album.album, artist: album.artist })}
            >
              <Art url={album.tracks[0]?.artUrl} title={album.album} className="aspect-square w-full" />
              <span className="mt-2 block truncate text-sm">{album.album}</span>
              <span className="block truncate text-xs text-muted">{album.artist}</span>
            </button>
          ))}
        </div>
      )}
    </section>
  );
}

export function AlbumView({ album, artist }: { album: string; artist: string }) {
  const tracks = useVisible().filter((t) => t.album === album && t.artist === artist);
  const ordered = [...tracks].sort((a, b) => (a.trackNo ?? 999) - (b.trackNo ?? 999) || a.title.localeCompare(b.title));
  return <TrackBrowser title={album} tracks={ordered} back />;
}

export function ArtistsView() {
  const tracks = useVisible();
  const artists = useMemo(() => groupArtists(tracks), [tracks]);
  const open = useMusic((s) => s.open);
  return (
    <section className="pb-8">
      <Header title="Artists" back />
      <div className="page-x">
        {artists.length === 0 ? <EmptyLine>No artists yet.</EmptyLine> : artists.map((item) => (
          <button
            key={item.artist}
            type="button"
            onClick={() => open({ kind: "artist", artist: item.artist })}
            className="flex w-full items-center gap-3 py-2 text-left"
            style={{ minHeight: "var(--row-h)" }}
          >
            <Art url={item.tracks[0]?.artUrl} title={item.artist} className="size-12" />
            <span>
              <span className="block text-fg">{item.artist}</span>
              <span className="text-sm text-muted">{item.tracks.length} songs</span>
            </span>
          </button>
        ))}
      </div>
    </section>
  );
}

export function ArtistView({ artist }: { artist: string }) {
  const tracks = sortTracks(useVisible().filter((t) => t.artist === artist), "album", "asc");
  return <TrackBrowser title={artist} tracks={tracks} back />;
}

export function FoldersView() {
  const tracks = useMusic((s) => s.tracks);
  const hidden = useMusic((s) => s.settings.hiddenFolders);
  const folders = useMemo(() => groupFolders(tracks).filter((f) => !hidden.includes(f.folder)), [tracks, hidden]);
  const open = useMusic((s) => s.open);
  return (
    <section className="pb-8">
      <Header title="Folders" back />
      <div className="page-x">
        {folders.length === 0 ? <EmptyLine>No folders yet.</EmptyLine> : folders.map((folder) => (
          <button
            key={folder.folder}
            type="button"
            className="flex w-full items-center justify-between py-3 text-left"
            onClick={() => open({ kind: "folder", folder: folder.folder })}
          >
            <span>{folder.folder}</span>
            <span className="text-sm text-muted">{folder.tracks.length}</span>
          </button>
        ))}
      </div>
    </section>
  );
}

export function FolderView({ folder }: { folder: string }) {
  const tracks = useVisible().filter((t) => t.folder === folder);
  return <TrackBrowser title={folder} tracks={tracks} back />;
}

export function PlaylistsView() {
  const playlists = useMusic((s) => s.playlists);
  const tracks = useMusic((s) => s.tracks);
  const open = useMusic((s) => s.open);
  const setSheet = useMusic((s) => s.setSheet);
  return (
    <section className="pb-8">
      <Header title="Playlists" back />
      <div className="page-x">
        <button type="button" className="mb-4 text-sm text-accent" onClick={() => setSheet({ kind: "new-playlist", trackIds: [] })}>
          New playlist
        </button>
        {playlists.length === 0 ? <EmptyLine>Create one from the queue, or start empty.</EmptyLine> : playlists.map((p) => {
          const first = tracks.find((t) => t.id === p.trackIds[0]);
          return (
            <button key={p.id} type="button" className="flex w-full items-center gap-3 py-2 text-left" onClick={() => open({ kind: "playlist", id: p.id })}>
              <Art url={first?.artUrl} title={p.name} className="size-12" />
              <span>
                <span className="block">{p.name}</span>
                <span className="text-sm text-muted">{p.trackIds.length} songs</span>
              </span>
            </button>
          );
        })}
      </div>
    </section>
  );
}

export function PlaylistView({ id }: { id: string }) {
  const playlist = useMusic((s) => s.playlists.find((p) => p.id === id));
  const tracks = useMusic((s) => s.tracks);
  const playIds = useMusic((s) => s.playIds);
  const move = useMusic((s) => s.moveInPlaylist);
  const rename = useMusic((s) => s.renamePlaylist);
  const ask = useMusic((s) => s.ask);
  const removePlaylist = useMusic((s) => s.deletePlaylist);
  const back = useMusic((s) => s.back);
  const [name, setName] = useState(playlist?.name ?? "");
  if (!playlist) {
    return (
      <section className="page-x pt-8">
        <p className="text-muted">That playlist is gone.</p>
        <button type="button" className="mt-3 text-accent" onClick={back}>Back</button>
      </section>
    );
  }
  const rows = playlist.trackIds.map((tid) => tracks.find((t) => t.id === tid)).filter((t): t is Track => Boolean(t));
  return (
    <section className="pb-8">
      <Header title={playlist.name} back />
      <form
        className="page-x mb-3 flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          void rename(playlist.id, name);
        }}
      >
        <input value={name} onChange={(event) => setName(event.target.value)} aria-label="Playlist name" className="min-w-0 flex-1 rounded-2xl border border-line bg-surface px-3 py-2" />
        <button type="submit" className="rounded-full bg-surface-2 px-3 text-sm">Rename</button>
      </form>
      <div className="page-x mb-3 flex gap-3 text-sm">
        <button type="button" className="text-accent" disabled={!rows.length} onClick={() => playIds(rows.map((t) => t.id), rows[0]!.id)}>
          Play
        </button>
        <button
          type="button"
          className="text-danger"
          onClick={() =>
            ask({
              title: `Delete ${playlist.name}?`,
              body: "Songs stay in your library.",
              confirm: "Delete",
              danger: true,
              run: () => removePlaylist(playlist.id),
            })
          }
        >
          Delete
        </button>
      </div>
      <div className="page-x">
        {rows.length === 0 ? <EmptyLine>This playlist is empty.</EmptyLine> : rows.map((track, index) => (
          <TrackRow
            key={track.id}
            track={track}
            onPlay={() => playIds(rows.map((t) => t.id), track.id)}
            showMove
            onUp={() => void move(playlist.id, index, index - 1)}
            onDown={() => void move(playlist.id, index, index + 1)}
          />
        ))}
      </div>
    </section>
  );
}

export function SearchView() {
  const query = useMusic((s) => s.query);
  const setQuery = useMusic((s) => s.setQuery);
  const history = useMusic((s) => s.searchHistory);
  const remember = useMusic((s) => s.rememberSearch);
  const clearHistory = useMusic((s) => s.clearSearchHistory);
  const tracks = useVisible();
  const playlists = useMusic((s) => s.playlists);
  const playIds = useMusic((s) => s.playIds);
  const open = useMusic((s) => s.open);
  const results = useMemo(() => searchLibrary(query, tracks, playlists), [query, tracks, playlists]);
  const empty = query.trim() && !results.tracks.length && !results.albums.length && !results.artists.length && !results.playlists.length && !results.folders.length;
  return (
    <section className="page-x pb-8 pt-6">
      <p className="text-xs tracking-brand text-muted uppercase">Search</p>
      <h1 className="mb-4 font-display text-4xl">Find</h1>
      <input
        value={query}
        autoFocus
        placeholder="Songs, artists, albums, playlists"
        aria-label="Search library"
        onChange={(event) => setQuery(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === "Enter") remember(query);
        }}
        className="mb-4 w-full rounded-2xl border border-line bg-surface px-4 py-3 outline-none"
      />
      {!query.trim() ? (
        <div>
          <div className="mb-2 flex items-center justify-between">
            <h2 className="text-sm text-muted">Recent</h2>
            {history.length ? (
              <button type="button" className="text-sm text-accent" onClick={clearHistory}>Clear</button>
            ) : null}
          </div>
          {history.length === 0 ? <EmptyLine>Searches you run will be remembered on this device.</EmptyLine> : history.map((item) => (
            <button key={item} type="button" className="block py-2 text-left" onClick={() => setQuery(item)}>{item}</button>
          ))}
        </div>
      ) : empty ? (
        <EmptyLine>No matches for “{query.trim()}”.</EmptyLine>
      ) : (
        <div className="stack-gap flex flex-col">
          {results.tracks.length ? (
            <div>
              <h2 className="mb-2 text-sm text-muted">Songs</h2>
              {results.tracks.map((t) => (
                <TrackRow key={t.id} track={t} onPlay={() => { remember(query); playIds(results.tracks.map((x) => x.id), t.id); }} />
              ))}
            </div>
          ) : null}
          {results.albums.length ? (
            <div>
              <h2 className="mb-2 text-sm text-muted">Albums</h2>
              {results.albums.map((a) => (
                <button key={`${a.album}-${a.artist}`} type="button" className="block py-2 text-left" onClick={() => { remember(query); open({ kind: "album", album: a.album, artist: a.artist }); }}>
                  {a.album} <span className="text-muted">· {a.artist}</span>
                </button>
              ))}
            </div>
          ) : null}
          {results.artists.length ? (
            <div>
              <h2 className="mb-2 text-sm text-muted">Artists</h2>
              {results.artists.map((name) => (
                <button key={name} type="button" className="block py-2 text-left" onClick={() => { remember(query); open({ kind: "artist", artist: name }); }}>{name}</button>
              ))}
            </div>
          ) : null}
          {results.playlists.length ? (
            <div>
              <h2 className="mb-2 text-sm text-muted">Playlists</h2>
              {results.playlists.map((p) => (
                <button key={p.id} type="button" className="block py-2 text-left" onClick={() => { remember(query); open({ kind: "playlist", id: p.id }); }}>{p.name}</button>
              ))}
            </div>
          ) : null}
          {results.folders.length ? (
            <div>
              <h2 className="mb-2 text-sm text-muted">Folders</h2>
              {results.folders.map((name) => (
                <button key={name} type="button" className="block py-2 text-left" onClick={() => { remember(query); open({ kind: "folder", folder: name }); }}>{name}</button>
              ))}
            </div>
          ) : null}
        </div>
      )}
    </section>
  );
}

export function SelectBar() {
  const selected = useMusic((s) => s.selected);
  const clear = useMusic((s) => s.clearSelection);
  const playIds = useMusic((s) => s.playIds);
  const toggleFavorite = useMusic((s) => s.toggleFavorite);
  const setSheet = useMusic((s) => s.setSheet);
  const notify = useMusic((s) => s.notify);
  if (!selected.length) return null;
  return (
    <div className="page-x pb-2">
      <div className="panel flex items-center justify-between gap-2 rounded-2xl px-3 py-2 text-sm">
        <span>{selected.length} selected</span>
        <button type="button" onClick={() => playIds(selected, selected[0]!)}>Play</button>
        <button type="button" onClick={() => setSheet({ kind: "pick-playlist", trackIds: selected })}>Playlist</button>
        <button type="button" onClick={() => { for (const id of selected) void toggleFavorite(id); notify("Updated favorites."); }}>
          <Check className="size-4" />
        </button>
        <button type="button" onClick={clear}>Cancel</button>
      </div>
    </div>
  );
}

const SORTS: { id: SortKey; label: string }[] = [
  { id: "title", label: "Title" },
  { id: "artist", label: "Artist" },
  { id: "album", label: "Album" },
  { id: "added", label: "Date added" },
  { id: "duration", label: "Duration" },
  { id: "plays", label: "Play count" },
];

export function SortSheet() {
  const sort = useMusic((s) => s.settings.sort);
  const dir = useMusic((s) => s.settings.sortDir);
  const patch = useMusic((s) => s.patchSettings);
  return (
    <div className="space-y-2">
      {SORTS.map((item) => (
        <button key={item.id} type="button" className={`block w-full rounded-2xl px-3 py-3 text-left ${sort === item.id ? "bg-surface-2 text-accent" : ""}`} onClick={() => patch({ sort: item.id })}>
          {item.label}
        </button>
      ))}
      <button type="button" className="text-sm text-accent" onClick={() => patch({ sortDir: dir === "asc" ? "desc" : "asc" })}>
        {dir === "asc" ? "Ascending" : "Descending"}
      </button>
    </div>
  );
}
