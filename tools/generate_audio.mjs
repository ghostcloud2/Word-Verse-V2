import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const out = new URL('../app/src/main/res/raw/', import.meta.url);
mkdirSync(out, { recursive: true });
const sampleRate = 22050;

function write(name, seconds, sample) {
  const frames = Math.round(sampleRate * seconds);
  const wave = Buffer.alloc(44 + frames * 2);
  wave.write('RIFF', 0);
  wave.writeUInt32LE(wave.length - 8, 4);
  wave.write('WAVEfmt ', 8);
  wave.writeUInt32LE(16, 16);
  wave.writeUInt16LE(1, 20);
  wave.writeUInt16LE(1, 22);
  wave.writeUInt32LE(sampleRate, 24);
  wave.writeUInt32LE(sampleRate * 2, 28);
  wave.writeUInt16LE(2, 32);
  wave.writeUInt16LE(16, 34);
  wave.write('data', 36);
  wave.writeUInt32LE(frames * 2, 40);
  for (let frame = 0; frame < frames; frame++) {
    const amplitude = sample(frame / sampleRate);
    if (Math.abs(amplitude) > 1) throw new Error('Clipped signal');
    wave.writeInt16LE(Math.round(amplitude * 32767), 44 + 2 * frame);
  }
  writeFileSync(fileURLToPath(new URL(name + '.wav', out)), wave);
}

const cues = {
  accepted: [440, 660], bonus: [523, 659, 785], hint: [588, 784],
  incorrect: [302, 247], completed: [523, 659, 784, 1047]
};
for (const [name, notes] of Object.entries(cues)) {
  const duration = name === 'completed' ? 0.60 : 0.11 * notes.length + 0.06;
  const spacing = name === 'completed' ? 0.105 : 0.09;
  write(name, duration, time => notes.reduce((mix, tone, index) => {
    const local = time - index * spacing;
    const length = name === 'completed' ? 0.28 : 0.15;
    if (local < 0 || local >= length) return mix;
    const volume = Math.min(local / 0.009, 1) * Math.pow(1 - local / length, 2);
    return mix + 0.24 * volume * (Math.sin(2 * Math.PI * tone * local) +
      0.17 * Math.sin(4 * Math.PI * tone * local));
  }, 0));
}
write('ambience', 12, time => [131, 196, 262, 329].reduce((mix, tone, index) => {
  const pulse = 0.60 + 0.40 * Math.cos(2 * Math.PI * time * (index + 1) / 12);
  return mix + 0.048 * pulse * Math.sin(2 * Math.PI * tone * time);
}, 0));
