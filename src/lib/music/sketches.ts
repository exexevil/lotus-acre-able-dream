function midi(m: number) {
  return 440 * 2 ** ((m - 69) / 12);
}

export type SketchDef = {
  id: string;
  title: string;
  artist: string;
  album: string;
  chords: number[][];
  bpm: number;
};

export const SKETCH_SECONDS = 18;

export const SKETCHES: SketchDef[] = [
  {
    id: "sketch-brass",
    title: "Brass Hour",
    artist: "Velour Ensemble",
    album: "Brass Hour",
    bpm: 72,
    chords: [
      [62, 66, 69, 73],
      [59, 62, 66, 69],
      [55, 59, 62, 66],
      [57, 61, 64, 69],
      [62, 66, 69, 73],
      [54, 57, 61, 64],
      [59, 62, 66, 71],
      [57, 61, 64, 69],
    ],
  },
  {
    id: "sketch-night",
    title: "Night Window",
    artist: "Velour Ensemble",
    album: "Night Window",
    bpm: 66,
    chords: [
      [57, 60, 64, 67],
      [53, 57, 60, 64],
      [48, 52, 55, 60],
      [52, 55, 59, 62],
      [57, 60, 64, 69],
      [55, 59, 62, 67],
      [53, 57, 60, 65],
      [48, 52, 55, 60],
    ],
  },
  {
    id: "sketch-tide",
    title: "Low Tide",
    artist: "Low Room",
    album: "Low Tide",
    bpm: 58,
    chords: [
      [50, 57, 62],
      [55, 59, 62],
      [50, 57, 62],
      [45, 52, 57],
      [50, 57, 64],
      [47, 54, 59],
      [48, 55, 60],
      [50, 57, 62],
    ],
  },
  {
    id: "sketch-lantern",
    title: "Paper Lantern",
    artist: "Low Room",
    album: "Paper Lantern",
    bpm: 84,
    chords: [
      [60, 64, 67],
      [60, 65, 69],
      [62, 65, 69],
      [59, 62, 67],
      [60, 64, 67],
      [57, 60, 64],
      [55, 60, 64],
      [59, 62, 67],
    ],
  },
];

function addTone(data: Float32Array, sr: number, freq: number, start: number, dur: number, peak: number) {
  const from = Math.max(0, Math.floor(start * sr));
  const to = Math.min(data.length, Math.floor((start + dur) * sr));
  const step = (Math.PI * 2 * freq) / sr;
  for (let i = from; i < to; i++) {
    const t = (i - from) / sr;
    const env = Math.exp((-3.4 * t) / dur);
    data[i] = (data[i] ?? 0) + Math.sin(step * i) * peak * env;
  }
}

export function renderSketch(def: SketchDef): Blob {
  const sr = 22050;
  const frames = sr * SKETCH_SECONDS;
  const data = new Float32Array(frames);
  const beat = (60 / def.bpm) * 2;
  const cycle = beat * def.chords.length;
  const cycles = Math.ceil(SKETCH_SECONDS / cycle) + 1;
  for (let c = 0; c < cycles; c++) {
    def.chords.forEach((chord, i) => {
      const time = c * cycle + i * beat;
      if (time >= SKETCH_SECONDS) return;
      chord.forEach((note, n) => {
        addTone(data, sr, midi(note), time, beat * 0.95, n === 0 ? 0.22 : 0.1);
      });
      addTone(data, sr, midi((chord[0] ?? 60) - 12), time, beat * 0.95, 0.16);
      if (i % 2 === 0) addTone(data, sr, midi((chord[chord.length - 1] ?? 64) + 12), time, beat * 0.4, 0.08);
    });
  }
  let peak = 0.0001;
  for (let i = 0; i < data.length; i++) peak = Math.max(peak, Math.abs(data[i] ?? 0));
  const gain = 0.85 / peak;
  const block = 2;
  const dataSize = frames * block;
  const ab = new ArrayBuffer(44 + dataSize);
  const view = new DataView(ab);
  const str = (o: number, s: string) => {
    for (let i = 0; i < s.length; i++) view.setUint8(o + i, s.charCodeAt(i));
  };
  str(0, "RIFF");
  view.setUint32(4, 36 + dataSize, true);
  str(8, "WAVE");
  str(12, "fmt ");
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, 1, true);
  view.setUint32(24, sr, true);
  view.setUint32(28, sr * block, true);
  view.setUint16(32, block, true);
  view.setUint16(34, 16, true);
  str(36, "data");
  view.setUint32(40, dataSize, true);
  let o = 44;
  for (let i = 0; i < frames; i++) {
    const s = Math.max(-1, Math.min(1, (data[i] ?? 0) * gain));
    view.setInt16(o, s < 0 ? s * 0x8000 : s * 0x7fff, true);
    o += 2;
  }
  return new Blob([ab], { type: "audio/wav" });
}
