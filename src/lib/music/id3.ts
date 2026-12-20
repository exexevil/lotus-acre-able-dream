export type Id3 = {
  title?: string;
  artist?: string;
  album?: string;
  trackNo?: number;
  art?: Blob;
};

function synchsafe(view: DataView, offset: number) {
  return (
    ((view.getUint8(offset) & 0x7f) << 21) |
    ((view.getUint8(offset + 1) & 0x7f) << 14) |
    ((view.getUint8(offset + 2) & 0x7f) << 7) |
    (view.getUint8(offset + 3) & 0x7f)
  );
}

function decodeText(enc: number, bytes: Uint8Array) {
  try {
    if (enc === 0) return new TextDecoder("iso-8859-1").decode(bytes);
    if (enc === 3) return new TextDecoder("utf-8").decode(bytes);
    if (enc === 2) return new TextDecoder("utf-16be").decode(bytes);
    const le = bytes[0] === 0xff && bytes[1] === 0xfe;
    const be = bytes[0] === 0xfe && bytes[1] === 0xff;
    const body = le || be ? bytes.subarray(2) : bytes;
    return new TextDecoder(be ? "utf-16be" : "utf-16le").decode(body);
  } catch {
    return "";
  }
}

function textFrame(frame: Uint8Array) {
  if (frame.length < 2) return "";
  return decodeText(frame[0] ?? 0, frame.subarray(1)).replace(/\0/g, "").trim();
}

function apic(frame: Uint8Array): Blob | undefined {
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

export async function readId3(file: Blob): Promise<Id3> {
  const out: Id3 = {};
  try {
    const headBuf = await file.slice(0, 10).arrayBuffer();
    if (headBuf.byteLength < 10) return out;
    const head = new Uint8Array(headBuf);
    if (head[0] !== 0x49 || head[1] !== 0x44 || head[2] !== 0x33) return readId3v1(file);
    const ver = head[3] ?? 3;
    const flags = head[5] ?? 0;
    const size = synchsafe(new DataView(headBuf), 6);
    if (size <= 0 || size > 8_000_000) return out;
    const tagBuf = await file.slice(10, 10 + size).arrayBuffer();
    let bytes = new Uint8Array(tagBuf);
    const view = new DataView(tagBuf);
    if (flags & 0x40 && bytes.length >= 4) {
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

async function readId3v1(file: Blob): Promise<Id3> {
  if (file.size < 128) return {};
  try {
    const buf = await file.slice(file.size - 128).arrayBuffer();
    const b = new Uint8Array(buf);
    if (b[0] !== 0x54 || b[1] !== 0x41 || b[2] !== 0x47) return {};
    const latin = (start: number, len: number) =>
      new TextDecoder("iso-8859-1").decode(b.subarray(start, start + len)).replace(/\0/g, "").trim();
    const title = latin(3, 30);
    const artist = latin(33, 30);
    const album = latin(63, 30);
    return {
      title: title || undefined,
      artist: artist || undefined,
      album: album || undefined,
    };
  } catch {
    return {};
  }
}

export function titleFromName(name: string) {
  const base = name.replace(/\.[^.]+$/, "").replace(/[_]+/g, " ").trim();
  const parts = base.split(/\s+-\s+/);
  if (parts.length >= 2) {
    return { artist: parts[0]!.trim(), title: parts.slice(1).join(" - ").trim() };
  }
  return { artist: "", title: base || "Unknown title" };
}

export function durationOf(file: Blob): Promise<number> {
  return new Promise((resolve) => {
    const audio = document.createElement("audio");
    const url = URL.createObjectURL(file);
    const done = (n: number) => {
      URL.revokeObjectURL(url);
      resolve(n);
    };
    audio.preload = "metadata";
    audio.onloadedmetadata = () => done(Number.isFinite(audio.duration) ? audio.duration : 0);
    audio.onerror = () => done(0);
    audio.src = url;
  });
}
