/* ==========================================================================
   VELOUR — Modern Interactive Website Scripts
   Zero dependencies · Reduced-motion aware · Fast initial load
   ========================================================================== */
(function () {
  "use strict";

  const reducedMotion = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const cfg = window.VELOUR_CONFIG || {};

  // ---- Toast helper ----
  const toastEl = document.getElementById("toast");
  let toastTimer = null;
  function showToast(msg) {
    if (!toastEl) return;
    toastEl.textContent = msg;
    toastEl.classList.add("show");
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove("show"), 2600);
  }

  // ---- 1. Apply Configurable Release & Website Metadata ----
  function applyConfig() {
    const setText = (id, value) => {
      const el = document.getElementById(id);
      if (el && value) el.textContent = value;
    };
    const setHref = (id, value) => {
      const el = document.getElementById(id);
      if (el && value) el.setAttribute("href", value);
    };

    if (cfg.version) {
      const ver = cfg.version.startsWith("v") ? cfg.version : `v${cfg.version}`;
      setText("heroBadgeText", `Android Music Player · ${ver}`);
      setText("metaVersion", ver);
      setText("dlVersion", ver);
    }
    if (cfg.apkFileSize) setText("dlSize", cfg.apkFileSize);
    if (cfg.minAndroid) {
      setText("metaAndroid", cfg.minAndroid.replace(/\s*\(.*\)/, ""));
      setText("dlCompat", cfg.minAndroid);
    }
    if (cfg.packageId) setText("dlPackage", cfg.packageId);

    const repoUrl = cfg.githubRepoUrl || "https://github.com/exexevil/lotus-acre-able-dream";
    const releasesUrl = cfg.githubReleasesUrl || repoUrl;
    const actionsUrl = cfg.githubActionsUrl || repoUrl;
    const siteUrl = cfg.websiteUrl || window.location.href;
    setHref("repoLinkBtn", repoUrl);
    setHref("actionsDownloadBtn", actionsUrl);
    setHref("footerReleasesLink", releasesUrl);
    setHref("footerActionsLink", actionsUrl);
    setHref("footerWebsiteBtn", siteUrl);
    try {
      const u = new URL(siteUrl);
      setText("footerWebsiteBtn", (u.host + u.pathname).replace(/\/$/, ""));
    } catch (_) {}

    const primaryBtn = document.getElementById("primaryDownloadBtn");
    const primaryLabel = document.getElementById("primaryDownloadLabel");
    const releaseNote = document.getElementById("releaseNote");
    if (primaryBtn && primaryLabel) {
      const directUrl = (cfg.apkDownloadUrl || "").trim();
      if (directUrl) {
        primaryBtn.setAttribute("href", directUrl);
        primaryBtn.setAttribute("download", "");
        primaryLabel.textContent = `Download APK (${cfg.version ? "v" + cfg.version.replace(/^v/, "") : "Latest"})`;
        if (releaseNote) {
          releaseNote.innerHTML = `Direct release APK ready (${escapeHtml(cfg.releaseDate || "Latest")} · ${escapeHtml(cfg.apkFileSize || "Android APK")}). Browse all builds on <a href="${releasesUrl}" target="_blank" rel="noopener noreferrer">GitHub Releases</a>.`;
        }
      } else {
        primaryBtn.setAttribute("href", releasesUrl);
        primaryLabel.textContent = "Open GitHub Releases";
      }
    }

    const changelogEl = document.getElementById("changelogList");
    if (changelogEl && Array.isArray(cfg.changelog)) {
      changelogEl.innerHTML = cfg.changelog
        .map((entry) => {
          const items = (entry.highlights || []).map((h) => `<li>${escapeHtml(h)}</li>`).join("");
          return `
            <div class="changelog-item">
              <div class="changelog-head">
                <span class="changelog-ver">${escapeHtml(entry.version)}</span>
                ${entry.badge ? `<span class="changelog-badge">${escapeHtml(entry.badge)}</span>` : ""}
                <span class="changelog-date">${escapeHtml(entry.date || "")}</span>
              </div>
              <ul class="changelog-list">${items}</ul>
            </div>
          `;
        })
        .join("");
    }

    setText("currentYear", String(new Date().getFullYear()));
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  // ---- 2. Live Accent Theme Switcher (mirrors real Android app accents) ----
  function initAccentSwitcher() {
    const swatches = document.querySelectorAll("[data-accent-choice]");
    const applyAccent = (accent, announce = false) => {
      document.documentElement.setAttribute("data-accent", accent);
      swatches.forEach((btn) => {
        const active = btn.dataset.accentChoice === accent;
        btn.classList.toggle("active", active);
        btn.setAttribute("aria-pressed", String(active));
      });
      try { localStorage.setItem("velour-accent", accent); } catch (_) {}
      if (announce) showToast(`Theme switched to ${accent.charAt(0).toUpperCase() + accent.slice(1)}`);
    };

    try {
      const saved = localStorage.getItem("velour-accent");
      if (saved && ["brass", "sage", "ice", "rose"].includes(saved)) applyAccent(saved, false);
    } catch (_) {}

    swatches.forEach((btn) => {
      btn.addEventListener("click", () => applyAccent(btn.dataset.accentChoice, true));
    });
  }

  // ---- 3. Copy Official Website Link ----
  const copyWebsiteBtn = document.getElementById("copyWebsiteBtn");
  if (copyWebsiteBtn) {
    copyWebsiteBtn.addEventListener("click", async () => {
      const url = cfg.websiteUrl || window.location.href;
      try {
        await navigator.clipboard.writeText(url);
        showToast("Official website link copied");
      } catch (_) {
        showToast(url);
      }
    });
  }

  // ---- 4. Sticky Header, Scroll Progress Hairline & Mobile Drawer ----
  const header = document.getElementById("siteHeader");
  const scrollBar = document.getElementById("scrollProgressBar");
  const menuToggle = document.getElementById("menuToggle");
  const mobileNav = document.getElementById("mobileNav");

  function setMenuOpen(open) {
    if (!mobileNav || !menuToggle) return;
    mobileNav.classList.toggle("open", open);
    menuToggle.setAttribute("aria-expanded", String(open));
  }

  if (menuToggle && mobileNav) {
    menuToggle.addEventListener("click", () => setMenuOpen(!mobileNav.classList.contains("open")));
    mobileNav.querySelectorAll("a").forEach((link) => link.addEventListener("click", () => setMenuOpen(false)));
    document.addEventListener("keydown", (e) => { if (e.key === "Escape") setMenuOpen(false); });
    document.addEventListener("click", (e) => {
      if (mobileNav.classList.contains("open") && !mobileNav.contains(e.target) && !menuToggle.contains(e.target)) {
        setMenuOpen(false);
      }
    });
  }

  const navLinks = Array.from(document.querySelectorAll(".nav-links a"));
  const sections = navLinks.map((a) => document.querySelector(a.getAttribute("href"))).filter(Boolean);

  function updateScrollUI() {
    if (header) header.classList.toggle("scrolled", window.scrollY > 30);
    if (scrollBar) {
      const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
      scrollBar.style.width = `${Math.min(100, (window.scrollY / maxScroll) * 100)}%`;
    }
    const scrollPos = window.scrollY + 150;
    let currentId = sections[0]?.id;
    for (const sec of sections) {
      if (sec.offsetTop <= scrollPos) currentId = sec.id;
    }
    navLinks.forEach((a) => a.classList.toggle("active", a.getAttribute("href") === `#${currentId}`));
  }

  let ticking = false;
  window.addEventListener("scroll", () => {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(() => {
      updateScrollUI();
      ticking = false;
    });
  }, { passive: true });

  // ---- 5. Subtle 3D Tilt on Hero Phone Frame (desktop pointer only) ----
  const heroVisual = document.getElementById("heroVisual");
  const heroPhoneTilt = document.getElementById("heroPhoneTilt");
  if (heroVisual && heroPhoneTilt && !reducedMotion && window.matchMedia("(pointer: fine)").matches) {
    heroVisual.addEventListener("pointermove", (e) => {
      const r = heroVisual.getBoundingClientRect();
      const nx = (e.clientX - r.left) / r.width - 0.5;
      const ny = (e.clientY - r.top) / r.height - 0.5;
      heroPhoneTilt.style.transform = `rotateY(${(nx * 10).toFixed(2)}deg) rotateX(${(-ny * 8).toFixed(2)}deg)`;
    });
    heroVisual.addEventListener("pointerleave", () => {
      heroPhoneTilt.style.transform = "rotateY(0deg) rotateX(0deg)";
    });
  }

  // ---- 6. Scroll Reveal Animations ----
  const reveals = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window && !reducedMotion) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.1, rootMargin: "0px 0px -36px 0px" }
    );
    reveals.forEach((el) => observer.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add("visible"));
  }

  // ---- 7. Cursor Spotlight Rims on Glass Cards ----
  document.querySelectorAll(".spotlight").forEach((card) => {
    card.addEventListener("pointermove", (e) => {
      const r = card.getBoundingClientRect();
      card.style.setProperty("--mx", `${e.clientX - r.left}px`);
      card.style.setProperty("--my", `${e.clientY - r.top}px`);
    });
  });

  // ---- 8. Interactive 5-Band Equalizer Studio + Live Spectrum Meters ----
  const EQ_FREQS = ["60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz"];
  const EQ_PRESETS = [
    { key: "flat", label: "Flat", vals: [0, 0, 0, 0, 0] },
    { key: "natural", label: "Natural", vals: [1.5, 0.5, 0, 1, 1.5] },
    { key: "bass", label: "Bass Boost", vals: [6.5, 4, 0.5, 0, 0.5] },
    { key: "deep", label: "Deep Bass", vals: [8, 5, 0, -0.5, 1] },
    { key: "pop", label: "Pop", vals: [-1, 2.5, 4.5, 2, -1] },
    { key: "rock", label: "Rock", vals: [4.5, 2.5, -1, 3, 5] },
    { key: "classical", label: "Classical", vals: [3.5, 2, 0, 2.5, 4] },
    { key: "jazz", label: "Jazz", vals: [3, 1.5, 1, 2.5, 3.5] },
    { key: "vocal", label: "Vocal", vals: [-2, -0.5, 4.5, 3.5, 1] },
    { key: "treble", label: "Treble Boost", vals: [0, 0, 1, 4.5, 7] }
  ];
  let eqValues = [6.5, 4, 0.5, 0, 0.5];
  let activeEqPreset = "bass";

  const eqSlidersEl = document.getElementById("eqSliders");
  const eqPresetsEl = document.getElementById("eqPresets");
  const eqLinePath = document.getElementById("eqLinePath");
  const eqFillPath = document.getElementById("eqFillPath");
  const eqPoints = document.getElementById("eqPoints");
  const eqMeters = document.getElementById("eqMeters");
  const eqLabel = document.getElementById("eqActivePresetLabel");

  function formatDb(v) {
    if (Math.abs(v) < 0.05) return "0 dB";
    return `${v > 0 ? "+" : ""}${Number.isInteger(v) ? v : v.toFixed(1)} dB`;
  }

  function renderEqCurve() {
    if (!eqLinePath || !eqFillPath || !eqPoints) return;
    const w = 420;
    const h = 112;
    const padX = 28;
    const usableW = w - padX * 2;
    const pts = eqValues.map((db, idx) => {
      const x = padX + (usableW * idx) / (eqValues.length - 1);
      const norm = (db + 10) / 20;
      const y = 14 + (1 - Math.max(0, Math.min(1, norm))) * (h - 28);
      return { x, y };
    });

    let d = `M ${pts[0].x} ${pts[0].y}`;
    for (let i = 0; i < pts.length - 1; i++) {
      const cx = (pts[i].x + pts[i + 1].x) * 0.5;
      d += ` C ${cx} ${pts[i].y}, ${cx} ${pts[i + 1].y}, ${pts[i + 1].x} ${pts[i + 1].y}`;
    }
    eqLinePath.setAttribute("d", d);
    eqFillPath.setAttribute("d", `${d} L ${pts[pts.length - 1].x} ${h} L ${pts[0].x} ${h} Z`);
    eqPoints.innerHTML = pts
      .map(
        (p) =>
          `<circle cx="${p.x}" cy="${p.y}" r="8" style="fill:var(--accent);fill-opacity:0.28"/><circle cx="${p.x}" cy="${p.y}" r="3.6" fill="#FAF7F1"/>`
      )
      .join("");

    if (eqMeters) {
      const bars = eqMeters.children;
      for (let i = 0; i < bars.length; i++) {
        const pos = (i / (bars.length - 1)) * (eqValues.length - 1);
        const lo = Math.floor(pos);
        const hi = Math.min(eqValues.length - 1, lo + 1);
        const t = pos - lo;
        const val = eqValues[lo] * (1 - t) + eqValues[hi] * t;
        const pct = Math.max(16, Math.min(100, ((val + 10) / 20) * 100));
        bars[i].style.height = `${pct.toFixed(0)}%`;
      }
    }
  }

  function initEqualizerDemo() {
    if (!eqSlidersEl || !eqPresetsEl) return;

    if (eqMeters) {
      eqMeters.innerHTML = Array.from({ length: 16 }).map(() => "<span></span>").join("");
    }

    eqSlidersEl.innerHTML = EQ_FREQS.map(
      (freq, i) => `
      <div class="eq-band">
        <span class="eq-db" id="eqDb${i}">${formatDb(eqValues[i])}</span>
        <div class="eq-range-wrap">
          <input type="range" class="eq-range" min="-10" max="10" step="0.5" value="${eqValues[i]}" data-band="${i}" aria-label="${freq} band gain">
        </div>
        <span class="eq-freq">${freq}</span>
      </div>`
    ).join("");

    eqPresetsEl.innerHTML = EQ_PRESETS.map(
      (p) =>
        `<button type="button" class="preset-pill${p.key === activeEqPreset ? " active" : ""}" data-preset="${p.key}">${p.label}</button>`
    ).join("");

    eqSlidersEl.querySelectorAll(".eq-range").forEach((input) => {
      input.addEventListener("input", () => {
        const idx = Number(input.dataset.band);
        eqValues[idx] = parseFloat(input.value);
        activeEqPreset = "custom";
        const dbEl = document.getElementById(`eqDb${idx}`);
        if (dbEl) dbEl.textContent = formatDb(eqValues[idx]);
        if (eqLabel) eqLabel.textContent = "Custom";
        eqPresetsEl.querySelectorAll(".preset-pill").forEach((b) => b.classList.remove("active"));
        renderEqCurve();
      });
    });

    eqPresetsEl.querySelectorAll(".preset-pill").forEach((btn) => {
      btn.addEventListener("click", () => {
        const preset = EQ_PRESETS.find((p) => p.key === btn.dataset.preset);
        if (!preset) return;
        activeEqPreset = preset.key;
        eqValues = [...preset.vals];
        if (eqLabel) eqLabel.textContent = preset.label;
        eqPresetsEl.querySelectorAll(".preset-pill").forEach((b) => b.classList.toggle("active", b === btn));
        eqSlidersEl.querySelectorAll(".eq-range").forEach((input, i) => {
          input.value = eqValues[i];
          const dbEl = document.getElementById(`eqDb${i}`);
          if (dbEl) dbEl.textContent = formatDb(eqValues[i]);
        });
        renderEqCurve();
      });
    });

    renderEqCurve();
  }

  // ---- 9. Interactive Offline Synced Lyrics Demo ----
  const LYRIC_LINES = [
    { t: 0, text: "Midnight settles softly on the glass" },
    { t: 4, text: "Every quiet note begins to glow" },
    { t: 8, text: "Warm amber drifting through the dark" },
    { t: 12, text: "Feel every frequency unfold" },
    { t: 16, text: "No signal needed, just the sound" }
  ];
  const LYRICS_DURATION = 20;
  let lyricTime = 4;
  let lyricPlaying = false;
  let lyricTimer = null;

  const lyricsLinesEl = document.getElementById("lyricsLines");
  const lyricsPlayBtn = document.getElementById("lyricsPlayBtn");
  const lyricsPlayIcon = document.getElementById("lyricsPlayIcon");
  const lyricsPlayText = document.getElementById("lyricsPlayText");
  const lyricsProgressBar = document.getElementById("lyricsProgressBar");
  const lyricsClock = document.getElementById("lyricsClock");

  function fmtSec(sec) {
    const s = Math.floor(sec);
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
  }

  function renderLyricsState() {
    if (!lyricsLinesEl) return;
    let activeIdx = 0;
    for (let i = 0; i < LYRIC_LINES.length; i++) {
      if (LYRIC_LINES[i].t <= lyricTime) activeIdx = i;
    }
    lyricsLinesEl.querySelectorAll(".lyric-line").forEach((btn, idx) => {
      btn.classList.toggle("active", idx === activeIdx);
    });
    if (lyricsProgressBar) lyricsProgressBar.style.width = `${(lyricTime / LYRICS_DURATION) * 100}%`;
    if (lyricsClock) lyricsClock.textContent = fmtSec(lyricTime);
  }

  function toggleLyricsPlayback() {
    lyricPlaying = !lyricPlaying;
    if (lyricsPlayText) lyricsPlayText.textContent = lyricPlaying ? "Pause" : "Play";
    if (lyricsPlayIcon) {
      lyricsPlayIcon.innerHTML = lyricPlaying
        ? `<rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/>`
        : `<polygon points="6 4 20 12 6 20 6 4"/>`;
    }
    if (lyricPlaying) {
      lyricTimer = window.setInterval(() => {
        lyricTime = (lyricTime + 0.25) % LYRICS_DURATION;
        renderLyricsState();
      }, 250);
    } else if (lyricTimer) {
      window.clearInterval(lyricTimer);
      lyricTimer = null;
    }
  }

  function initLyricsDemo() {
    if (!lyricsLinesEl) return;
    lyricsLinesEl.innerHTML = LYRIC_LINES.map(
      (line, i) =>
        `<button type="button" class="lyric-line" data-idx="${i}"><span>${line.text}</span><span class="time">${fmtSec(line.t)}</span></button>`
    ).join("");
    lyricsLinesEl.querySelectorAll(".lyric-line").forEach((btn) => {
      btn.addEventListener("click", () => {
        lyricTime = LYRIC_LINES[Number(btn.dataset.idx)].t;
        renderLyricsState();
      });
    });
    if (lyricsPlayBtn) lyricsPlayBtn.addEventListener("click", toggleLyricsPlayback);
    renderLyricsState();
  }

  // ---- 10. Interactive Sync Engine Preview ----
  const syncDemoBtn = document.getElementById("syncDemoBtn");
  if (syncDemoBtn) {
    syncDemoBtn.addEventListener("click", () => {
      const stateEl = document.getElementById("syncDemoState");
      const foundEl = document.getElementById("syncFound");
      const addedEl = document.getElementById("syncAdded");
      const updatedEl = document.getElementById("syncUpdated");
      syncDemoBtn.disabled = true;
      syncDemoBtn.textContent = "Scanning…";
      if (stateEl) stateEl.textContent = "Scanning MediaStore…";
      setTimeout(() => {
        if (foundEl) foundEl.textContent = "251";
        if (addedEl) addedEl.textContent = "+3";
        if (updatedEl) updatedEl.textContent = "1";
        if (stateEl) stateEl.textContent = "Up to date · Just now";
        syncDemoBtn.textContent = "Run Sample Sync";
        syncDemoBtn.disabled = false;
      }, 850);
    });
  }

  // ---- 11. Interactive Finger-Following Glass Dock ----
  const DOCK_TABS = [
    { name: "Home", desc: "Continue listening, recently played, and curated shelves." },
    { name: "Songs", desc: "Every local track with fast sorting, multi-select, and artwork." },
    { name: "Albums", desc: "Grid view of your albums grouped automatically from metadata." },
    { name: "Files", desc: "Direct internal storage browser with copy, move, and rename." },
    { name: "Search", desc: "Instant offline search across songs, albums, artists, and playlists." }
  ];

  function initInteractiveDock() {
    const dock = document.getElementById("interactiveDock");
    const indicator = document.getElementById("dockIndicator");
    const kicker = document.getElementById("dockPreviewKicker");
    const title = document.getElementById("dockPreviewTitle");
    const desc = document.getElementById("dockPreviewDesc");
    if (!dock || !indicator) return;

    const items = Array.from(dock.querySelectorAll(".dock-item"));
    let activeIdx = 0;
    let dragging = false;

    function updatePosition(slotFloat) {
      const clamped = Math.max(0, Math.min(DOCK_TABS.length - 1, slotFloat));
      indicator.style.transform = `translate3d(${clamped * 100}%, 0, 0)`;
      const nearest = Math.round(clamped);
      if (nearest !== activeIdx) {
        activeIdx = nearest;
        items.forEach((btn, i) => {
          const isAct = i === activeIdx;
          btn.classList.toggle("active", isAct);
          btn.setAttribute("aria-selected", String(isAct));
        });
        if (kicker) kicker.textContent = `Destination · ${activeIdx + 1} / ${DOCK_TABS.length}`;
        if (title) title.textContent = DOCK_TABS[activeIdx].name;
        if (desc) desc.textContent = DOCK_TABS[activeIdx].desc;
      }
    }

    function slotFromClientX(clientX) {
      const rect = dock.getBoundingClientRect();
      const innerWidth = rect.width - 12;
      const rel = clientX - rect.left - 6;
      return (rel / innerWidth) * DOCK_TABS.length - 0.5;
    }

    dock.addEventListener("pointerdown", (e) => {
      dragging = true;
      dock.classList.add("dragging");
      dock.setPointerCapture(e.pointerId);
      updatePosition(slotFromClientX(e.clientX));
    });
    dock.addEventListener("pointermove", (e) => { if (dragging) updatePosition(slotFromClientX(e.clientX)); });
    const endDrag = () => {
      if (!dragging) return;
      dragging = false;
      dock.classList.remove("dragging");
      updatePosition(activeIdx);
    };
    dock.addEventListener("pointerup", endDrag);
    dock.addEventListener("pointercancel", endDrag);
    items.forEach((btn) => {
      btn.addEventListener("keydown", (e) => {
        if (e.key === "ArrowRight") updatePosition(activeIdx + 1);
        if (e.key === "ArrowLeft") updatePosition(activeIdx - 1);
      });
    });

    updatePosition(0);
  }

  // ---- 12. Keyboard-Navigable Screenshot Lightbox ----
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightboxImg");
  const lightboxCaption = document.getElementById("lightboxCaption");
  const lightboxCounter = document.getElementById("lightboxCounter");
  const lightboxClose = document.getElementById("lightboxClose");
  const lightboxPrev = document.getElementById("lightboxPrev");
  const lightboxNext = document.getElementById("lightboxNext");
  const shotButtons = Array.from(document.querySelectorAll(".shot-button"));
  let currentShot = 0;

  function showShot(index) {
    if (!shotButtons.length || !lightbox || !lightboxImg) return;
    currentShot = (index + shotButtons.length) % shotButtons.length;
    const btn = shotButtons[currentShot];
    lightboxImg.src = btn.dataset.shot || "";
    lightboxImg.alt = btn.dataset.caption || "VELOUR screenshot";
    if (lightboxCaption) lightboxCaption.textContent = btn.dataset.caption || "";
    if (lightboxCounter) lightboxCounter.textContent = `${currentShot + 1} / ${shotButtons.length}`;
    lightbox.classList.add("open");
  }

  function closeLightbox() {
    if (lightbox) lightbox.classList.remove("open");
  }

  shotButtons.forEach((btn, idx) => btn.addEventListener("click", () => showShot(idx)));
  if (lightboxClose) lightboxClose.addEventListener("click", closeLightbox);
  if (lightboxPrev) lightboxPrev.addEventListener("click", () => showShot(currentShot - 1));
  if (lightboxNext) lightboxNext.addEventListener("click", () => showShot(currentShot + 1));
  if (lightbox) {
    lightbox.addEventListener("click", (e) => { if (e.target === lightbox) closeLightbox(); });
  }
  document.addEventListener("keydown", (e) => {
    if (!lightbox || !lightbox.classList.contains("open")) return;
    if (e.key === "Escape") closeLightbox();
    if (e.key === "ArrowLeft") showShot(currentShot - 1);
    if (e.key === "ArrowRight") showShot(currentShot + 1);
  });

  // Boot
  applyConfig();
  initAccentSwitcher();
  updateScrollUI();
  initEqualizerDemo();
  initLyricsDemo();
  initInteractiveDock();

  // ---- Section tab transition: soft fade between in-page destinations ----
  // Only animates the destination section after an internal navigation link is used.
  // Existing navigation, scrolling, layout and interactive components remain unchanged.
  if (!reducedMotion) {
    let sectionFadeTimer = 0;
    document.addEventListener("click", (event) => {
      const link = event.target.closest('a[href^="#"]');
      if (!link) return;
      const id = decodeURIComponent(link.getAttribute("href").slice(1));
      if (!id) return;
      const destination = document.getElementById(id);
      if (!destination || !destination.matches("section")) return;

      destination.classList.remove("section-tab-fade");
      void destination.offsetWidth;
      destination.classList.add("section-tab-fade");
      window.clearTimeout(sectionFadeTimer);
      sectionFadeTimer = window.setTimeout(() => {
        destination.classList.remove("section-tab-fade");
      }, 760);
    });
  }

})();