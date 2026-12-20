import { useState } from "react";
import { engine } from "@/lib/music/engine";
import { formatClock } from "@/lib/music/logic";
import { useMusic } from "@/lib/music/store";
import { SPEEDS } from "@/lib/music/types";
import { QueueList } from "@/components/velour/player";
import { SortSheet } from "@/components/velour/views";
import { Field, SheetFrame, useNow } from "@/components/velour/ui";

export function Sheets() {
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
  const [name, setName] = useState("");

  const menuTrack = sheet?.kind === "track-menu" ? tracks.find((t) => t.id === sheet.trackId) : null;

  return (
    <>
      {sheet?.kind === "queue" ? (
        <SheetFrame title="Queue" onClose={() => setSheet(null)}>
          <QueueList />
        </SheetFrame>
      ) : null}
      {sheet?.kind === "sort" ? (
        <SheetFrame title="Sort" onClose={() => setSheet(null)}>
          <SortSheet />
        </SheetFrame>
      ) : null}
      {sheet?.kind === "speed" ? (
        <SheetFrame title="Speed" onClose={() => setSheet(null)}>
          <div className="flex flex-wrap gap-2">
            {SPEEDS.map((speed) => (
              <button
                key={speed}
                type="button"
                className={`rounded-full px-4 py-2 ${playback.speed === speed ? "bg-accent text-accent-ink" : "bg-surface-2"}`}
                onClick={() => {
                  engine.setSpeed(speed);
                  useMusic.getState().patchSettings({ speed });
                  setSheet(null);
                }}
              >
                {speed}×
              </button>
            ))}
          </div>
          <p className="mt-3 text-sm text-muted">Pitch is preserved by the browser.</p>
        </SheetFrame>
      ) : null}
      {sheet?.kind === "sleep" ? (
        <SheetFrame title="Sleep" onClose={() => setSheet(null)}>
          {sleepUntil ? (
            <p className="mb-3 text-sm text-muted">Pauses in {formatClock(Math.max(0, (sleepUntil - now) / 1000))}.</p>
          ) : (
            <p className="mb-3 text-sm text-muted">Playback pauses when the timer ends.</p>
          )}
          <div className="flex flex-wrap gap-2">
            {[5, 15, 30, 45, 60].map((min) => (
              <button key={min} type="button" className="rounded-full bg-surface-2 px-4 py-2" onClick={() => setSleep(min)}>
                {min} min
              </button>
            ))}
            <button type="button" className="rounded-full border border-line px-4 py-2" onClick={() => setSleep(null)}>
              Cancel timer
            </button>
          </div>
        </SheetFrame>
      ) : null}
      {sheet?.kind === "details" || (sheet?.kind === "track-menu" && menuTrack) ? null : null}
      {sheet?.kind === "track-menu" && menuTrack ? (
        <SheetFrame title={menuTrack.title} onClose={() => setSheet(null)}>
          <div className="flex flex-col">
            <button type="button" className="py-3 text-left" onClick={() => { playIds([menuTrack.id], menuTrack.id); setSheet(null); }}>Play</button>
            <button type="button" className="py-3 text-left" onClick={() => { engine.playNext(menuTrack.id); notify("Will play next."); setSheet(null); }}>Play next</button>
            <button
              type="button"
              className="py-3 text-left"
              onClick={() => {
                const added = engine.enqueue(menuTrack.id);
                notify(added ? "Added to queue." : "Already in the queue.");
                setSheet(null);
              }}
            >
              Add to queue
            </button>
            <button type="button" className="py-3 text-left" onClick={() => setSheet({ kind: "pick-playlist", trackIds: [menuTrack.id] })}>Add to playlist</button>
            <button type="button" className="py-3 text-left" onClick={() => { void toggleFavorite(menuTrack.id); setSheet(null); }}>
              {menuTrack.favorite ? "Remove from favorites" : "Add to favorites"}
            </button>
            <button type="button" className="py-3 text-left" onClick={() => { setPlayerOpen(false); setSheet(null); open({ kind: "album", album: menuTrack.album, artist: menuTrack.artist }); }}>Go to album</button>
            <button type="button" className="py-3 text-left" onClick={() => { setPlayerOpen(false); setSheet(null); open({ kind: "artist", artist: menuTrack.artist }); }}>Go to artist</button>
            {screen.kind === "playlist" ? (
              <button type="button" className="py-3 text-left" onClick={() => { void removeFromPlaylist(screen.id, menuTrack.id); setSheet(null); }}>Remove from playlist</button>
            ) : null}
            <p className="py-3 text-sm text-muted">
              {menuTrack.mime || "Audio"} · {formatClock(menuTrack.duration)} · {menuTrack.folder}
            </p>
            <button
              type="button"
              className="py-3 text-left text-danger"
              onClick={() =>
                useMusic.getState().ask({
                  title: `Remove ${menuTrack.title}?`,
                  body: "It will leave this browser's library.",
                  confirm: "Remove",
                  danger: true,
                  run: () => removeTrack(menuTrack.id),
                })
              }
            >
              Remove from library
            </button>
          </div>
        </SheetFrame>
      ) : null}
      {sheet?.kind === "pick-playlist" ? (
        <SheetFrame title="Add to playlist" onClose={() => setSheet(null)}>
          {playlists.length === 0 ? <p className="mb-3 text-sm text-muted">No playlists yet.</p> : playlists.map((playlist) => (
            <button key={playlist.id} type="button" className="block w-full py-3 text-left" onClick={() => void addToPlaylist(playlist.id, sheet.trackIds)}>
              {playlist.name}
            </button>
          ))}
          <button type="button" className="mt-2 text-accent" onClick={() => setSheet({ kind: "new-playlist", trackIds: sheet.trackIds })}>
            New playlist
          </button>
        </SheetFrame>
      ) : null}
      {sheet?.kind === "new-playlist" ? (
        <SheetFrame title="New playlist" onClose={() => setSheet(null)}>
          <form
            className="space-y-3"
            onSubmit={(event) => {
              event.preventDefault();
              void createPlaylist(name, sheet.trackIds);
              setName("");
            }}
          >
            <Field label="Name" value={name} onChange={setName} placeholder="Late hours" />
            <button type="submit" className="rounded-full bg-accent px-4 py-2 text-sm text-accent-ink">Save</button>
          </form>
        </SheetFrame>
      ) : null}
      {dialog ? (
        <div className="fixed inset-0 z-[60] grid place-items-center bg-bg/75 px-6" role="presentation">
          <div role="dialog" aria-modal="true" aria-label={dialog.title} className="panel w-full max-w-sm rounded-3xl p-5">
            <h2 className="font-display text-2xl">{dialog.title}</h2>
            <p className="mt-2 text-sm text-muted">{dialog.body}</p>
            <div className="mt-5 flex justify-end gap-2">
              <button type="button" className="rounded-full px-4 py-2 text-sm" onClick={() => setDialog(null)}>Cancel</button>
              <button
                type="button"
                className={`rounded-full px-4 py-2 text-sm ${dialog.danger ? "bg-danger text-bg" : "bg-accent text-accent-ink"}`}
                onClick={() => {
                  const run = dialog.run;
                  setDialog(null);
                  void run();
                }}
              >
                {dialog.confirm}
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </>
  );
}
