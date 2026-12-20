let openAudio: (() => void) | null = null;
let openFolder: (() => void) | null = null;

export function bindPickers(audio: () => void, folder: () => void) {
  openAudio = audio;
  openFolder = folder;
}

export function pickFiles() {
  openAudio?.();
}

export function pickFolder() {
  openFolder?.();
}
