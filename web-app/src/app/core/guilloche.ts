export const GUILLOCHE_WIDTH = 720;
export const GUILLOCHE_HEIGHT = 112;

const LINES = 26;
const STEP = 3;

/**
 * Trama como a do papel-moeda, com amplitudes, frequências e fases tiradas dos bytes do hash. Certificados com
 * hashes diferentes têm desenhos diferentes.
 */
export function guilloche(hash: string): string[] {
  const bytes = Array.from(
    { length: 8 },
    (_, i) => parseInt(hash.slice(i * 2, i * 2 + 2), 16) / 255,
  );
  const [f1, f2, f3, p1, p2, p3, a1, a2] = bytes;
  const middle = GUILLOCHE_HEIGHT / 2;
  return Array.from({ length: LINES }, (_, line) => {
    const shift = (line / LINES) * 2 * Math.PI;
    const points = [];
    for (let x = 0; x <= GUILLOCHE_WIDTH; x += STEP) {
      const t = (x / GUILLOCHE_WIDTH) * 2 * Math.PI;
      const envelope = 0.62 + 0.38 * Math.cos(t * (2 + Math.round(f3 * 3)) + p3 * 6.28);
      const wave =
        (0.48 + 0.2 * a1) * Math.sin(t * (3 + Math.round(f1 * 4)) + shift + p1 * 6.28) +
        (0.14 + 0.18 * a2) * Math.sin(t * (8 + Math.round(f2 * 6)) - shift + p2 * 6.28);
      points.push(`${x} ${(middle + wave * envelope * (middle - 2)).toFixed(1)}`);
    }
    return `M${points.join('L')}`;
  });
}
