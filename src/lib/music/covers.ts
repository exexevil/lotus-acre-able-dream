type Look = { a: string; b: string; c: string; motif: "ring" | "bars" | "horizon" | "lantern" };

const NAMED: Record<string, Look> = {
  "sketch-brass": { a: "#140e0b", b: "#6a3d1c", c: "#e0a15c", motif: "ring" },
  "sketch-night": { a: "#0b1016", b: "#1c3d57", c: "#d5c6ae", motif: "bars" },
  "sketch-tide": { a: "#0e1211", b: "#1a3330", c: "#e4d2b0", motif: "horizon" },
  "sketch-lantern": { a: "#120c0a", b: "#6a341c", c: "#f0c27a", motif: "lantern" },
};

const FALLBACK: Look[] = [
  { a: "#12110f", b: "#3d3428", c: "#e0a15c", motif: "ring" },
  { a: "#101216", b: "#243044", c: "#97c0d4", motif: "bars" },
  { a: "#101311", b: "#24302a", c: "#9cba90", motif: "horizon" },
  { a: "#161110", b: "#4a2c28", c: "#e0a09a", motif: "lantern" },
];

function hash(s: string) {
  let h = 2166136261;
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return h >>> 0;
}

export function lookFor(id: string, title: string): Look {
  return NAMED[id] ?? FALLBACK[hash(title + id) % FALLBACK.length]!;
}

export function paintCover(id: string, title: string, size = 480): Promise<Blob> {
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

  g.globalAlpha = 0.9;
  if (look.motif === "ring") {
    g.strokeStyle = look.c;
    g.lineWidth = size * 0.012;
    g.beginPath();
    g.arc(size * 0.62, size * 0.4, size * 0.28, 0, Math.PI * 2);
    g.stroke();
    g.globalAlpha = 0.35;
    g.beginPath();
    g.arc(size * 0.34, size * 0.68, size * 0.16, 0, Math.PI * 2);
    g.stroke();
  } else if (look.motif === "bars") {
    g.fillStyle = look.c;
    g.globalAlpha = 0.8;
    for (let i = 0; i < 5; i++) {
      const h = size * (0.18 + ((hash(id) >> i) % 40) / 100);
      g.fillRect(size * (0.18 + i * 0.13), size * 0.72 - h, size * 0.07, h);
    }
  } else if (look.motif === "horizon") {
    g.strokeStyle = look.c;
    g.lineWidth = size * 0.008;
    g.beginPath();
    g.moveTo(0, size * 0.62);
    g.lineTo(size, size * 0.62);
    g.stroke();
    g.globalAlpha = 0.25;
    g.fillStyle = look.c;
    g.fillRect(0, size * 0.62, size, size * 0.38);
  } else {
    const glow = g.createRadialGradient(size * 0.5, size * 0.46, size * 0.02, size * 0.5, size * 0.48, size * 0.34);
    glow.addColorStop(0, look.c);
    glow.addColorStop(1, "transparent");
    g.fillStyle = glow;
    g.beginPath();
    g.arc(size * 0.5, size * 0.46, size * 0.22, 0, Math.PI * 2);
    g.fill();
    g.globalAlpha = 1;
    g.strokeStyle = look.c;
    g.lineWidth = size * 0.01;
    g.stroke();
  }

  g.globalAlpha = 0.18;
  g.fillStyle = "#f4f0e6";
  const n = 70;
  let seed = hash(id + title);
  for (let i = 0; i < n; i++) {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    const x = (seed % 1000) / 1000 * size;
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    const y = (seed % 1000) / 1000 * size;
    g.fillRect(x, y, 1.4, 1.4);
  }
  g.globalAlpha = 1;

  return new Promise((resolve) => {
    c.toBlob((b) => resolve(b ?? new Blob()), "image/jpeg", 0.78);
  });
}

export async function downscaleImage(blob: Blob, max: number): Promise<Blob | null> {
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
    return await new Promise((resolve) => c.toBlob((b) => resolve(b), "image/jpeg", 0.76));
  } catch {
    return null;
  }
}

export function sampleColors(url: string): Promise<[string, string]> {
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
      let best = { s: -1, hex: "#e0a15c" };
      let second = { s: -1, hex: "#3a2a1c" };
      for (let i = 0; i < data.length; i += 4) {
        const r = data[i] ?? 0;
        const gv = data[i + 1] ?? 0;
        const b = data[i + 2] ?? 0;
        const max = Math.max(r, gv, b);
        const min = Math.min(r, gv, b);
        const sat = max === 0 ? 0 : (max - min) / max;
        const hex = `#${[r, gv, b].map((n) => n.toString(16).padStart(2, "0")).join("")}`;
        if (sat > best.s && max > 40) {
          second = best;
          best = { s: sat, hex };
        } else if (sat > second.s) {
          second = { s: sat, hex };
        }
      }
      resolve([best.hex, second.s > 0 ? second.hex : best.hex]);
    };
    img.onerror = () => resolve(["#e0a15c", "#3a2a1c"]);
    img.src = url;
  });
}
