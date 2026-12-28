export interface SoilMarks {
  path: string;
  color: string;
  /** Traços usam contorno; os demais são preenchidos. */
  stroke?: number;
}

export interface Soil {
  base: string;
  marks: SoilMarks[];
}

/** Lado do bloco de textura que se repete dentro da camada. */
export const SOIL_TILE = 160;

type Random = () => number;
/** Desenha a forma centrada em (x, y). */
type Shape = (random: Random) => (x: number, y: number) => string;

/** Gerador com semente, para que a mesma camada tenha sempre o mesmo desenho. */
function seeded(seed: number): Random {
  let state = seed;
  return () => {
    state = (state + 0x6d2b79f5) | 0;
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const between = (random: Random, min: number, max: number) => min + random() * (max - min);
const n = (value: number) => value.toFixed(1);

/** Maior distância entre o centro de uma forma e sua borda. */
const REACH = 26;

function polygon(random: Random, points: number, min: number, max: number, flatten = 1) {
  const turn = between(random, 0, Math.PI);
  const vertices = Array.from({ length: points }, (_, i) => {
    const angle = turn + (i / points) * 2 * Math.PI;
    const radius = between(random, min, max);
    return [radius * Math.cos(angle), radius * flatten * Math.sin(angle)];
  });
  return (x: number, y: number) =>
    `M${vertices.map(([dx, dy]) => `${n(x + dx)} ${n(y + dy)}`).join('L')}Z`;
}

const speck: Shape = (random) => polygon(random, 5, 0.6, 1.8);
const pebble: Shape = (random) => polygon(random, 8, 3, 6, 0.7);
const rock: Shape = (random) => polygon(random, 6, 9, 20, 0.6);

const straw: Shape = (random) => {
  const line = `l${n(between(random, 10, 26))} ${n(between(random, -3, 3))}`;
  return (x, y) => `M${n(x)} ${n(y)}${line}`;
};

const grain: Shape = (random) => {
  const angle = n(between(random, 0, 180));
  return (x, y) => `M${n(x - 3)} ${n(y)}a3 2.2 ${angle} 1 0 6 0a3 2.2 ${angle} 1 0 -6 0Z`;
};

/** Espalha as formas pelo bloco. As que cruzam uma borda reaparecem na oposta, para a emenda não aparecer. */
function scatter(seed: number, count: number, shape: Shape): string {
  const random = seeded(seed);
  const copies = [-SOIL_TILE, 0, SOIL_TILE];
  const visible = (position: number) => position > -REACH && position < SOIL_TILE + REACH;
  return Array.from({ length: count }, () => {
    const x = between(random, 0, SOIL_TILE);
    const y = between(random, 0, SOIL_TILE);
    const draw = shape(random);
    return copies
      .flatMap((dx) => copies.map((dy) => [x + dx, y + dy]))
      .filter(([cx, cy]) => visible(cx) && visible(cy))
      .map(([cx, cy]) => draw(cx, cy))
      .join('');
  }).join('');
}

/** Veios horizontais que atravessam o bloco inteiro. */
function seams(seed: number, count: number): string {
  const random = seeded(seed);
  return Array.from({ length: count }, (_, i) => {
    const y = ((i + between(random, 0.2, 0.8)) / count) * SOIL_TILE;
    return `M0 ${n(y)}q40 ${n(-between(random, 2, 5))} 80 0t80 0`;
  }).join('');
}

/** Cada tipo de evento é um solo. As cores vão da rocha, onde o lote começa, até a superfície. */
const SOILS: Record<string, Soil> = {
  LotCreated: {
    base: '#4b4440',
    marks: [
      { path: scatter(1, 22, rock), color: '#5f5650' },
      { path: scatter(2, 12, rock), color: '#3b3532' },
      { path: scatter(3, 50, speck), color: '#8b8079' },
    ],
  },
  SoilManagementRecorded: {
    base: '#8a3a1e',
    marks: [
      { path: scatter(4, 90, speck), color: '#6b2a13' },
      { path: scatter(5, 70, speck), color: '#ecd9c9' },
    ],
  },
  ConservationPracticeRecorded: {
    base: '#6a4a2e',
    marks: [
      { path: scatter(6, 46, straw), color: '#c9a566', stroke: 1.4 },
      { path: scatter(7, 30, straw), color: '#93703f', stroke: 1.4 },
    ],
  },
  WasteDisposalRecorded: {
    base: '#a2705a',
    marks: [
      { path: scatter(8, 34, pebble), color: '#c39a86' },
      { path: scatter(9, 22, pebble), color: '#7f5341' },
    ],
  },
  LaborComplianceAttested: {
    base: '#b5562f',
    marks: [
      { path: seams(10, 13), color: '#cf7a50', stroke: 1.5 },
      { path: scatter(11, 60, speck), color: '#8e3f20' },
    ],
  },
  HarvestRecorded: {
    base: '#b98a2f',
    marks: [
      { path: scatter(12, 120, grain), color: '#dcb85f' },
      { path: scatter(13, 60, grain), color: '#94691c' },
    ],
  },
  FiscalInvoiceLinked: {
    base: '#33241c',
    marks: [
      { path: scatter(14, 80, speck), color: '#6d5140' },
      { path: scatter(15, 24, straw), color: '#54402f', stroke: 1.2 },
    ],
  },
};

const UNKNOWN: Soil = { base: '#746a64', marks: [] };

export function soilOf(eventType: string): Soil {
  return SOILS[eventType] ?? UNKNOWN;
}

/** Contorno ondulado do topo da camada, diferente para cada posição na trilha. */
export function surfaceLine(sequence: number, width: number): string {
  const points = [];
  for (let x = 0; x <= width; x += 8) {
    const y = 7 + 3.5 * Math.sin(x / 23 + sequence * 1.7) + 2 * Math.sin(x / 9 + sequence * 2.9);
    points.push(`${x} ${n(y)}`);
  }
  return `M${points.join('L')}V16H0Z`;
}
