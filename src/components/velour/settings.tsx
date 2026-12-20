import type { ReactNode } from "react";
import { HOME_CATALOG, NAV_CATALOG, SPEEDS } from "@/lib/music/types";
import type { HomeSection, NavId, Settings, SettingsPage } from "@/lib/music/types";
import { useMusic } from "@/lib/music/store";
import { pickFiles, pickFolder } from "@/components/velour/pickers";
import { groupFolders } from "@/lib/music/logic";

const PAGES: { id: SettingsPage; label: string; detail: string }[] = [
  { id: "appearance", label: "Appearance", detail: "Glass, accent, type, density" },
  { id: "home", label: "Home", detail: "Sections, order, artwork size" },
  { id: "player", label: "Player", detail: "Layout, motion, controls" },
  { id: "mini", label: "Mini player", detail: "Style and what stays visible" },
  { id: "navigation", label: "Navigation", detail: "Bar items, labels, indicator" },
  { id: "playback", label: "Playback", detail: "Resume, speed, shuffle, repeat" },
  { id: "library", label: "Library", detail: "Files, folders, sorting" },
  { id: "performance", label: "Performance", detail: "Motion, artwork, cache" },
];

function Row({ label, detail, children }: { label: string; detail?: string; children: ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-4 border-b border-line py-3">
      <span>
        <span className="block text-fg">{label}</span>
        {detail ? <span className="block text-sm text-muted">{detail}</span> : null}
      </span>
      {children}
    </div>
  );
}

function Toggle({ on, label, onChange }: { on: boolean; label: string; onChange: (value: boolean) => void }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={on}
      aria-label={label}
      onClick={() => onChange(!on)}
      className={`relative h-7 w-12 shrink-0 rounded-full ${on ? "bg-accent" : "bg-surface-2"}`}
    >
      <span className={`absolute top-1 size-5 rounded-full bg-fg transition-transform ${on ? "translate-x-6" : "translate-x-1"}`} />
    </button>
  );
}

function Choice<T extends string | number>({
  value,
  options,
  onChange,
}: {
  value: T;
  options: { id: T; label: string }[];
  onChange: (id: T) => void;
}) {
  return (
    <div className="flex flex-wrap justify-end gap-1">
      {options.map((option) => (
        <button
          key={String(option.id)}
          type="button"
          onClick={() => onChange(option.id)}
          className={`rounded-full px-3 py-1 text-sm ${value === option.id ? "bg-accent text-accent-ink" : "bg-surface-2 text-muted"}`}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}

function move<T>(list: T[], index: number, dir: -1 | 1) {
  const next = index + dir;
  if (next < 0 || next >= list.length) return list;
  const copy = [...list];
  const item = copy[index]!;
  copy[index] = copy[next]!;
  copy[next] = item;
  return copy;
}

export function SettingsHome() {
  const open = useMusic((s) => s.open);
  const back = useMusic((s) => s.back);
  return (
    <section className="page-x pb-10 pt-6">
      <button type="button" onClick={back} className="text-sm text-accent">Back</button>
      <h1 className="mt-2 font-display text-4xl">Settings</h1>
      <p className="mt-2 mb-4 text-sm text-muted">Every control here changes how Velour looks or plays. Music stays in this browser.</p>
      <div>
        {PAGES.map((page) => (
          <button key={page.id} type="button" onClick={() => open({ kind: "settings-page", page: page.id })} className="flex w-full items-center justify-between border-b border-line py-4 text-left">
            <span>
              <span className="block">{page.label}</span>
              <span className="text-sm text-muted">{page.detail}</span>
            </span>
            <span className="text-muted">›</span>
          </button>
        ))}
      </div>
    </section>
  );
}

export function SettingsDetail({ page }: { page: SettingsPage }) {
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

  const setNav = (id: NavId, on: boolean) => {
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

  const setHome = (id: HomeSection, on: boolean) => {
    if (on) {
      if (!settings.homeSections.includes(id)) patch({ homeSections: [...settings.homeSections, id] });
      return;
    }
    patch({ homeSections: settings.homeSections.filter((item) => item !== id) });
  };

  return (
    <section className="page-x pb-10 pt-6">
      <button type="button" onClick={back} className="text-sm text-accent">Back</button>
      <h1 className="mt-2 mb-2 font-display text-4xl">{title}</h1>
      {page === "appearance" ? (
        <div>
          <Row label="Surface" detail="Solid keeps more contrast. Translucent is the glass look.">
            <Choice value={settings.surfaceStyle} onChange={(surfaceStyle) => patch({ surfaceStyle })} options={[{ id: "translucent", label: "Glass" }, { id: "solid", label: "Solid" }]} />
          </Row>
          <Row label="Glass strength" detail={`${Math.round(settings.panel * 100)}%`}>
            <input className="w-32" aria-label="Glass strength" type="range" min={0.45} max={0.95} step={0.01} value={settings.panel} style={{ ["--pct" as string]: `${((settings.panel - 0.45) / 0.5) * 100}%` }} onChange={(event) => patch({ panel: Number(event.target.value) })} />
          </Row>
          <Row label="Accent">
            <Choice<Settings["accent"]> value={settings.accent} onChange={(accent) => patch({ accent })} options={[{ id: "brass", label: "Brass" }, { id: "sage", label: "Sage" }, { id: "ice", label: "Ice" }, { id: "rose", label: "Rose" }]} />
          </Row>
          <Row label="Colors from artwork"><Toggle label="Colors from artwork" on={settings.dynamicColor} onChange={(dynamicColor) => patch({ dynamicColor })} /></Row>
          <Row label="Card corners" detail={`${settings.cardRadius}px`}>
            <input className="w-32" aria-label="Card corners" type="range" min={8} max={28} step={1} value={settings.cardRadius} style={{ ["--pct" as string]: `${((settings.cardRadius - 8) / 20) * 100}%` }} onChange={(e) => patch({ cardRadius: Number(e.target.value) })} />
          </Row>
          <Row label="Artwork corners" detail={`${settings.artRadius}px`}>
            <input className="w-32" aria-label="Artwork corners" type="range" min={0} max={28} step={1} value={settings.artRadius} style={{ ["--pct" as string]: `${(settings.artRadius / 28) * 100}%` }} onChange={(e) => patch({ artRadius: Number(e.target.value) })} />
          </Row>
          <Row label="Text size">
            <Choice value={settings.textScale} onChange={(textScale) => patch({ textScale })} options={[{ id: "compact", label: "Compact" }, { id: "default", label: "Default" }, { id: "large", label: "Large" }]} />
          </Row>
          <Row label="Spacing">
            <Choice value={settings.density} onChange={(density) => patch({ density })} options={[{ id: "compact", label: "Compact" }, { id: "comfortable", label: "Comfortable" }]} />
          </Row>
        </div>
      ) : null}
      {page === "home" ? (
        <div>
          <p className="mb-2 text-sm text-muted">Show, hide, and reorder home sections.</p>
          {HOME_CATALOG.map((item) => {
            const on = settings.homeSections.includes(item.id);
            const index = settings.homeSections.indexOf(item.id);
            return (
              <div key={item.id} className="flex items-center gap-2 border-b border-line py-2">
                <span className="flex-1">{item.label}</span>
                {on ? (
                  <span className="flex gap-1 text-sm">
                    <button type="button" aria-label={`Move ${item.label} up`} onClick={() => patch({ homeSections: move(settings.homeSections, index, -1) })}>Up</button>
                    <button type="button" aria-label={`Move ${item.label} down`} onClick={() => patch({ homeSections: move(settings.homeSections, index, 1) })}>Down</button>
                  </span>
                ) : null}
                <Toggle label={item.label} on={on} onChange={(value) => setHome(item.id, value)} />
              </div>
            );
          })}
          <Row label="Default library view">
            <Choice value={settings.viewMode} onChange={(viewMode) => patch({ viewMode })} options={[{ id: "list", label: "List" }, { id: "card", label: "Cards" }]} />
          </Row>
          <Row label="Grid columns">
            <Choice value={settings.gridColumns} onChange={(gridColumns) => patch({ gridColumns })} options={[{ id: 2, label: "2" }, { id: 3, label: "3" }]} />
          </Row>
          <Row label="Thumbnail size">
            <Choice value={settings.thumbSize} onChange={(thumbSize) => patch({ thumbSize })} options={[{ id: "sm", label: "S" }, { id: "md", label: "M" }, { id: "lg", label: "L" }]} />
          </Row>
        </div>
      ) : null}
      {page === "player" ? (
        <div>
          <Row label="Style">
            <Choice value={settings.playerStyle} onChange={(playerStyle) => patch({ playerStyle })} options={[{ id: "immersive", label: "Immersive" }, { id: "stacked", label: "Stacked" }, { id: "edge", label: "Edge" }, { id: "compact", label: "Compact" }]} />
          </Row>
          <Row label="Artwork size">
            <Choice value={settings.artworkSize} onChange={(artworkSize) => patch({ artworkSize })} options={[{ id: "md", label: "Medium" }, { id: "lg", label: "Large" }]} />
          </Row>
          <Row label="Background">
            <Choice value={settings.playerBg} onChange={(playerBg) => patch({ playerBg })} options={[{ id: "ambient", label: "Ambient" }, { id: "translucent", label: "Translucent" }, { id: "solid", label: "Solid" }]} />
          </Row>
          <Row label="Progress">
            <Choice value={settings.progressStyle} onChange={(progressStyle) => patch({ progressStyle })} options={[{ id: "thin", label: "Line" }, { id: "thick", label: "Bar" }]} />
          </Row>
          <Row label="Buttons">
            <Choice value={settings.transportStyle} onChange={(transportStyle) => patch({ transportStyle })} options={[{ id: "filled", label: "Filled" }, { id: "plain", label: "Plain" }]} />
          </Row>
          <Row label="Shuffle button"><Toggle label="Shuffle button" on={settings.showShuffle} onChange={(showShuffle) => patch({ showShuffle })} /></Row>
          <Row label="Repeat button"><Toggle label="Repeat button" on={settings.showRepeat} onChange={(showRepeat) => patch({ showRepeat })} /></Row>
          <Row label="Favorite button"><Toggle label="Favorite button" on={settings.showFavorite} onChange={(showFavorite) => patch({ showFavorite })} /></Row>
          <Row label="Gradient motion" detail="Pauses when the player is closed or motion is reduced."><Toggle label="Gradient motion" on={settings.gradientAnim} onChange={(gradientAnim) => patch({ gradientAnim })} /></Row>
          <Row label="Ambient artwork tint"><Toggle label="Ambient artwork tint" on={settings.ambient} onChange={(ambient) => patch({ ambient })} /></Row>
        </div>
      ) : null}
      {page === "mini" ? (
        <div>
          <Row label="Style">
            <Choice value={settings.miniStyle} onChange={(miniStyle) => patch({ miniStyle })} options={[{ id: "glass", label: "Glass" }, { id: "gradient", label: "Gradient" }, { id: "ambient", label: "Ambient" }, { id: "minimal", label: "Minimal" }]} />
          </Row>
          <Row label="Transparency" detail={`${Math.round(settings.miniOpacity * 100)}%`}>
            <input className="w-32" aria-label="Mini player transparency" type="range" min={0.45} max={0.96} step={0.01} value={settings.miniOpacity} style={{ ["--pct" as string]: `${((settings.miniOpacity - 0.45) / 0.51) * 100}%` }} onChange={(e) => patch({ miniOpacity: Number(e.target.value) })} />
          </Row>
          <Row label="Next button"><Toggle label="Next button" on={settings.miniNext} onChange={(miniNext) => patch({ miniNext })} /></Row>
          <Row label="Progress line"><Toggle label="Progress line" on={settings.miniProgress} onChange={(miniProgress) => patch({ miniProgress })} /></Row>
          <Row label="Gradient motion"><Toggle label="Gradient motion" on={settings.miniGradient} onChange={(miniGradient) => patch({ miniGradient })} /></Row>
          <Row label="Compact height"><Toggle label="Compact height" on={settings.miniCompact} onChange={(miniCompact) => patch({ miniCompact })} /></Row>
        </div>
      ) : null}
      {page === "navigation" ? (
        <div>
          <p className="mb-2 text-sm text-muted">Up to five destinations. Home stays if you hide everything else.</p>
          {NAV_CATALOG.map((item) => {
            const on = settings.navItems.includes(item.id);
            const index = settings.navItems.indexOf(item.id);
            return (
              <div key={item.id} className="flex items-center gap-2 border-b border-line py-2">
                <span className="flex-1">{item.label}</span>
                {on ? (
                  <span className="flex gap-1 text-sm">
                    <button type="button" aria-label={`Move ${item.label} up`} onClick={() => patch({ navItems: move(settings.navItems, index, -1) })}>Up</button>
                    <button type="button" aria-label={`Move ${item.label} down`} onClick={() => patch({ navItems: move(settings.navItems, index, 1) })}>Down</button>
                  </span>
                ) : null}
                <Toggle label={item.label} on={on} onChange={(value) => setNav(item.id, value)} />
              </div>
            );
          })}
          <Row label="Labels"><Toggle label="Show labels" on={settings.navLabels} onChange={(navLabels) => patch({ navLabels })} /></Row>
          <Row label="Bar style">
            <Choice value={settings.navStyle} onChange={(navStyle) => patch({ navStyle })} options={[{ id: "glass", label: "Glass" }, { id: "translucent", label: "Translucent" }, { id: "solid", label: "Solid" }]} />
          </Row>
          <Row label="Active indicator">
            <Choice value={settings.navIndicator} onChange={(navIndicator) => patch({ navIndicator })} options={[{ id: "pill", label: "Pill" }, { id: "line", label: "Line" }, { id: "tint", label: "Tint" }]} />
          </Row>
        </div>
      ) : null}
      {page === "playback" ? (
        <div>
          <Row label="Shuffle new sessions"><Toggle label="Shuffle new sessions" on={settings.shuffleDefault} onChange={(shuffleDefault) => patch({ shuffleDefault })} /></Row>
          <Row label="Repeat">
            <Choice value={settings.repeatDefault} onChange={(repeatDefault) => patch({ repeatDefault })} options={[{ id: "off", label: "Off" }, { id: "all", label: "All" }, { id: "one", label: "One" }]} />
          </Row>
          <Row label="Resume on return" detail="Off restores the last song paused. On continues only if it was playing.">
            <Toggle label="Resume on return" on={settings.resumeOnLaunch} onChange={(resumeOnLaunch) => patch({ resumeOnLaunch })} />
          </Row>
          <Row label="Pause when you leave this tab"><Toggle label="Pause when hidden" on={settings.pauseWhenHidden} onChange={(pauseWhenHidden) => patch({ pauseWhenHidden })} /></Row>
          <Row label="Speed" detail="Pitch stays natural. System lock-screen controls are used when the browser provides them.">
            <Choice value={settings.speed} onChange={(speed) => patch({ speed })} options={SPEEDS.map((speed) => ({ id: speed, label: `${speed}×` }))} />
          </Row>
        </div>
      ) : null}
      {page === "library" ? (
        <div>
          <div className="flex flex-wrap gap-2 py-3">
            <button type="button" className="rounded-full bg-accent px-4 py-2 text-sm text-accent-ink" onClick={() => pickFiles()}>Add audio files</button>
            <button type="button" className="rounded-full bg-surface-2 px-4 py-2 text-sm" onClick={() => pickFolder()}>Add a folder</button>
            <button type="button" className="rounded-full bg-surface-2 px-4 py-2 text-sm" onClick={() => void restore()}>Restore sketches</button>
          </div>
          <Row label="Hide songs shorter than">
            <Choice value={settings.minDuration} onChange={(minDuration) => patch({ minDuration })} options={[{ id: 0, label: "Off" }, { id: 15, label: "15s" }, { id: 30, label: "30s" }, { id: 60, label: "60s" }]} />
          </Row>
          <Row label="Sort">
            <Choice value={settings.sort} onChange={(sort) => patch({ sort })} options={[{ id: "title", label: "Title" }, { id: "artist", label: "Artist" }, { id: "added", label: "Added" }, { id: "plays", label: "Plays" }]} />
          </Row>
          <Row label="Direction">
            <Choice value={settings.sortDir} onChange={(sortDir) => patch({ sortDir })} options={[{ id: "asc", label: "Asc" }, { id: "desc", label: "Desc" }]} />
          </Row>
          <h2 className="mt-4 mb-1 text-sm text-muted">Folders</h2>
          {folders.length === 0 ? <p className="text-sm text-muted">No folders yet.</p> : folders.map((folder) => {
            const hidden = settings.hiddenFolders.includes(folder.folder);
            return (
              <Row key={folder.folder} label={folder.folder} detail={hidden ? "Hidden" : `${folder.tracks.length} songs`}>
                <Toggle
                  label={`Hide ${folder.folder}`}
                  on={hidden}
                  onChange={(on) =>
                    patch({
                      hiddenFolders: on
                        ? [...settings.hiddenFolders, folder.folder]
                        : settings.hiddenFolders.filter((name) => name !== folder.folder),
                    })
                  }
                />
              </Row>
            );
          })}
          <button
            type="button"
            className="mt-4 text-sm text-danger"
            onClick={() =>
              ask({
                title: "Clear the whole library?",
                body: "Songs, sketches, and stored audio in this browser will be removed. Playlists remain, but empty of missing songs.",
                confirm: "Clear library",
                danger: true,
                run: () => clearLibrary(),
              })
            }
          >
            Clear library
          </button>
        </div>
      ) : null}
      {page === "performance" ? (
        <div>
          <Row label="Reduce animations" detail="Also follows the system reduced-motion setting on launch.">
            <Toggle label="Reduce animations" on={settings.reduceMotion} onChange={(reduceMotion) => patch({ reduceMotion })} />
          </Row>
          <Row label="Disable ambient effects"><Toggle label="Disable ambient effects" on={settings.disableEffects} onChange={(disableEffects) => patch({ disableEffects })} /></Row>
          <Row label="Lightweight artwork" detail="New imports and sketches use smaller covers.">
            <Toggle label="Lightweight artwork" on={settings.lightweightArt} onChange={(lightweightArt) => patch({ lightweightArt })} />
          </Row>
          <button type="button" className="mt-4 rounded-full bg-surface-2 px-4 py-2 text-sm" onClick={() => void reloadArt()}>
            Reload artwork
          </button>
        </div>
      ) : null}
    </section>
  );
}
