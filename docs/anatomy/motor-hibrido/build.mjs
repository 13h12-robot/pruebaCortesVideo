// Motor híbrido de 4 cilindros (1.8 Hybrid 2ZR-FXE / 2.0 Hybrid Dynamic Force M20A-FXS)
// cortado por el plano de los cilindros, en un banco de pruebas.
//   node build.mjs           → motor-hibrido.html (claro)
//   node build.mjs --dark    → motor-hibrido-oscuro.html
// Necesita la skill anatomy (kit/ y scripts/); por defecto en ~/.claude/skills/anatomy,
// o en la ruta de ANATOMY_DIR.
import { readFileSync, writeFileSync } from "node:fs";
import { homedir } from "node:os";
import { dirname, join } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import * as M from "./model.mjs";
import { makeDyn } from "./dyn.mjs";

const HERE = dirname(fileURLToPath(import.meta.url));
const ANATOMY = process.env.ANATOMY_DIR || join(homedir(), ".claude/skills/anatomy");
const load = (file) => import(pathToFileURL(join(ANATOMY, file)).href);
const k = await load("kit/iso-kit.mjs");
const G = await load("kit/lathe.mjs");
const TB = await load("kit/tube.mjs");
const GL = await load("kit/gl.mjs");
const { kitScript, glScript } = await load("scripts/inline-kit.mjs");

const theme = process.argv.includes("--dark") ? "dark" : "light";
const W = 640;
const H = 500;
const { DECK, R, CILINDROS } = M;
const BETA = Math.atan2(8, R);
const sinB = Math.sin(BETA);
const cosB = Math.cos(BETA);

// ---------- medidas (unidades del dibujo: 0,5 por mm) ----------
const X_END = 94;
const BLOCK = { y: -50, z0: -40 };
const BAY = { half: 16, back: -44, top: 30 };
const PAN = { x: 92, y: -46, z0: -86, z1: -40, wall: 2.5, oil: -66 };
const HEAD = { y: -58, top: 173.5, floor: DECK + 30, wall: 3 };
const COVER = { top: 197.5, plate: 3, cut: -24 };
const ROOF = 8;
const JOURNALS = [-88, -44, 0, 44, 88];
const BASE = { x: -134, y: -104, w: 268, d: 146, r: 6, z: -104, h: 10 };
const CAM = { y: -40, z: 177.5, shaft: 7, journal: 11 };
const VALVE_HEAD = [-10, DECK + 4];
const VALVE_AXIS = [0, -sinB, cosB];
const S_FLOOR = (HEAD.floor - VALVE_HEAD[1]) / cosB;
const S_SEAT = S_FLOOR + 1.6;
const S_RET = 44;
const S_TIP = 48;
const tipY = VALVE_HEAD[0] - sinB * S_TIP;
const tipZ = VALVE_HEAD[1] + cosB * S_TIP;

const D = {
  cw: { r: 31, spread: 62, hub: 14, pin: 13 },
  rod: { big: 15, small: 7, half: 5.5 },
  cam: { y: CAM.y, z: CAM.z, half: 3 },
  rk: { pivot: [-53, 164], pivotR: 3, pad: [tipY - 0.3, tipZ + 2.55], padR: 2.5, roller: [CAM.y, CAM.z - M.LEVA_BASE - 3.5], belly: [[-45.5, 159.6], [-34.5, 159.6]], half: 2.5 },
  valve: { axis: VALVE_AXIS, head: VALVE_HEAD },
  spring: { turns: 6, r: 5.2 },
};
const D_VALVE = Math.hypot(D.rk.pad[0] - D.rk.pivot[0], tipZ - D.rk.pivot[1]);

const fitPoints = [
  ...k.boxCorners(BASE, BASE.z - BASE.h - 6, BASE.z),
  [-80, -106, 222], [118, -106, 222], [118, -92, 200], [-80, -130, 222], [118, -130, 222],
  [-X_END, -24, COVER.top + 56], [X_END, -24, COVER.top + 56], [X_END + 4, -14, 248],
  [X_END + 20, 0, 0], [X_END + 26, -40, 177.5],
  [-X_END, 0, COVER.top + 9], [X_END, 0, COVER.top + 9], [X_END + 4, -14, 214],
];
const P = k.fitProjection(fitPoints, W, H, { pad: 22, azimuth: 55, elevation: 27 });
const V = G.viewOf(P);
const KS = G.scaleOf(P);
const at = (p) => k.iso(p, P);
const pth = (pts, closed = true) => k.pathOf(pts.map(at), closed);
const S = (paths, style) => k.solidSvg(paths, style);
const Ln = (d, style) => k.lineSvg(d, style);
const Dots = (pts, style) => k.dotsSvg(pts.map(at), style);
const FX = (x0) => G.frameOf([x0, 0, 0], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cut = (xz) => xz.map(([x, z]) => [x, 0, z]);
const rect = (x0, x1, z0, z1) => [[x0, z0], [x1, z0], [x1, z1], [x0, z1]];
const TAU = Math.PI * 2;
const circle2 = (cy, cz, r, n = 32) => Array.from({ length: n }, (_, i) => [cy + r * Math.cos((i / n) * TAU), cz + r * Math.sin((i / n) * TAU)]);
const DYN = makeDyn({ G, k, M, P, D });

// Cara plana con huecos, sombreada por su orientación como las caras del kit.
function newell(poly) {
  const n = [0, 0, 0];
  for (let i = 0; i < poly.length; i++) {
    const a = poly[i];
    const b = poly[(i + 1) % poly.length];
    n[0] += (a[1] - b[1]) * (a[2] + b[2]);
    n[1] += (a[2] - b[2]) * (a[0] + b[0]);
    n[2] += (a[0] - b[0]) * (a[1] + b[1]);
  }
  const l = Math.hypot(...n) || 1;
  return n.map((v) => v / l);
}
function face(outer, { holes = [], normal, tone = "mid", cls = "", inner = "", edge = true, lit = false } = {}) {
  let n = normal ?? newell(outer);
  if (dot(n, V) < 0) n = n.map((v) => -v);
  const d = [outer, ...holes].map((ring) => pth(ring)).join("");
  const shade = n[2] > 0.92 ? `<path class="iso-top" d="${d}" fill-rule="evenodd"/>` : `<path class="iso-shade" data-shade="${G.toneOf(n, P)}" d="${d}" fill-rule="evenodd"/>`;
  return `<g class="iso-solid${cls ? ` ${cls}` : ""}"${lit ? " data-lit" : ""}><path class="iso-fill" d="${d}" fill-rule="evenodd"/>${shade}${inner}${edge ? `<path class="iso-line iso-edge" data-tone="${tone}" d="${d}"/>` : ""}</g>`;
}
const cutFace = (xz, opts = {}) => face(cut(xz), { normal: [0, 1, 0], ...opts, holes: (opts.holes ?? []).map(cut) });
const xFace = (yz, x, opts = {}) => face(yz.map(([y, z]) => [x, y, z]), { normal: [1, 0, 0], ...opts });
const topFace = (xy, z, opts = {}) => face(xy.map(([x, y]) => [x, y, z]), { normal: [0, 0, 1], ...opts });

// Superficie cóncava de un taladro vertical (mitad trasera), vista desde dentro.
function bore(xc, yc, r, z0, zTop, { n = 56, from = Math.PI, to = TAU } = {}) {
  const buckets = [[], [], [], [], []];
  for (let i = 0; i < n; i++) {
    const a = from + ((to - from) * i) / n;
    const b = from + ((to - from) * (i + 1)) / n;
    const m = (a + b) / 2;
    const normal = [-Math.cos(m), -Math.sin(m), 0];
    if (dot(normal, V) <= 1e-6) continue;
    const pa = [xc + r * Math.cos(a), yc + r * Math.sin(a)];
    const pb = [xc + r * Math.cos(b), yc + r * Math.sin(b)];
    const quad = [[pa[0], pa[1], z0], [pb[0], pb[1], z0], [pb[0], pb[1], zTop(b)], [pa[0], pa[1], zTop(a)]];
    buckets[G.toneOf(normal, P)].push(pth(quad));
  }
  return buckets.map((list, tone) => (list.length ? `<path class="iso-shade" data-shade="${tone}" d="${list.join("")}"/>` : "")).join("");
}

// Prisma a lo largo de x con un contorno en el plano y-z.
const prismX = (poly, x0, x1) => G.prismOf(FX(x0), poly, 0, x1 - x0, P);
const half = (poly) => clipHalf(poly);
function clipHalf(poly, keep = (p) => p[0] <= 0) {
  const out = [];
  for (let i = 0; i < poly.length; i++) {
    const a = poly[i];
    const b = poly[(i + 1) % poly.length];
    const ia = keep(a);
    const ib = keep(b);
    if (ia) out.push(a);
    if (ia !== ib) {
      const t = (0 - a[0]) / (b[0] - a[0]);
      out.push([0, a[1] + (b[1] - a[1]) * t]);
    }
  }
  return out;
}
const cylX = (cy, cz, r, x0, x1) => G.disc(0, x1 - x0, r, G.frameOf([x0, cy, cz], [1, 0, 0], [0, 1, 0], [0, 0, 1]), P);
const halfCylX = (r, x0, x1, n = 40) => prismX(Array.from({ length: n + 1 }, (_, i) => {
  const a = -Math.PI / 2 + (Math.PI * i) / n;
  return [r * Math.cos(a), r * Math.sin(a)];
}), x0, x1);
// Medio cilindro vertical (y <= 0), para lo que el corte parte por la mitad.
const halfRing = (xc, r, n = 28) => Array.from({ length: n + 1 }, (_, i) => {
  const a = Math.PI + (Math.PI * i) / n;
  return [xc + r * Math.cos(a), r * Math.sin(a)];
});
const halfCylZ = (xc, r, z, h) => k.extrude(halfRing(xc, r), z, h, P, { convex: true });

// Despiece: cada conjunto sale en su dirección real de desmontaje. La tapa va dentro de
// la culata, así que su desplazamiento se suma al de ella.
const PIEZAS = {
  tapa: { move: [0, 0, 22], label: "tapa de balancines" },
  colector: { move: [0, -24, 0], label: "colector de admisión" },
  culata: { move: [0, 0, 34], label: "culata con la distribución" },
  carter: { move: [0, 0, -12], label: "cárter de aceite" },
};
const ORDEN_DESPIECE = ["tapa", "colector", "culata", "carter"];
const ride = (name, svg) => `<g data-ride="${name}">${svg}</g>`;
const BACK = [];
const FRONT = [];
const DEFS = [];
const put = (s) => BACK.push(s);

// ---------- banco de pruebas ----------
function stand() {
  const out = [`<path class="iso-halo" d="${k.haloOf(BASE, BASE.z - BASE.h - 6, BASE.h + 6, P)}"/>`];
  const feet = k.corners(BASE, 16).sort((a, b) => k.depthOf([a[0], a[1], 0], P) - k.depthOf([b[0], b[1], 0], P));
  for (const [x, y] of feet) {
    out.push(S(k.cylinder(x, y, 8, BASE.z - BASE.h - 6, 2, P, 32), { tone: "lo" }));
    out.push(S(k.cylinder(x, y, 6, BASE.z - BASE.h - 4, 4, P, 28), { tone: "mid" }));
  }
  out.push(S(k.slabOf(BASE, BASE.z - BASE.h, BASE.h, P, 6, 1.4), { tone: "mid" }));
  out.push(Ln(k.planOutline(k.insetPlan(BASE, 5), BASE.z, P, 6), { tone: "lo" }));
  const screws = k.corners(BASE, 10);
  out.push(Ln(screws.map(([x, y]) => k.ring(x, y, 2.2, BASE.z, P, 16)).join(""), { tone: "lo" }));
  out.push(Dots(screws.map(([x, y]) => [x, y, BASE.z]), { size: 0.5 }));
  // ranuras en T a lo largo de la bancada
  for (const y of [-78, -18]) out.push(Ln(k.planOutline({ x: -112, y, w: 224, d: 4, r: 2 }, BASE.z, P, 4), { tone: "faint" }));
  // regla con la carrera en mm (marcas cada 5 mm, mayores cada 25 mm)
  const strip = { x: -118, y: BASE.y + BASE.d - 13, w: 150, d: 7, r: 1 };
  out.push(S(k.slabOf(strip, BASE.z, 0.6, P, 3), { tone: "lo", crease: "none" }));
  const ticks = k.topTicks(strip.x + 3, strip.x + strip.w - 3, 2.5, 5, strip.y + 0.8, BASE.z + 0.6, [2, 3.8], P);
  out.push(Ln(ticks.minor, { tone: "lo" }), Ln(ticks.major, { tone: "mid" }));
  out.push(Dots([[strip.x + 1.6, strip.y + 3.5, BASE.z + 0.6], [strip.x + strip.w - 1.6, strip.y + 3.5, BASE.z + 0.6]], { size: 0.45 }));
  // placa de características con el código del motor grabado
  const plate = { x: 52, y: BASE.y + BASE.d - 26, w: 56, d: 18, r: 1.5 };
  out.push(S(k.slabOf(plate, BASE.z, 0.8, P, 4), { tone: "lo", crease: "none" }));
  out.push(Ln(k.planOutline(k.insetPlan(plate, 1.6), BASE.z + 0.8, P, 4), { tone: "faint" }));
  out.push(Dots([[plate.x + 3, plate.y + 3, BASE.z + 0.8], [plate.x + plate.w - 3, plate.y + 3, BASE.z + 0.8], [plate.x + 3, plate.y + plate.d - 3, BASE.z + 0.8], [plate.x + plate.w - 3, plate.y + plate.d - 3, BASE.z + 0.8]], { size: 0.45 }));
  out.push(`<text class="iso-face-text" data-tone="mid" data-code transform="${k.topMatrix([plate.x + 6, plate.y + 8.4], BASE.z + 0.8, P, "x")}" font-size="5.2">M20A-FXS</text>`);
  out.push(Ln(k.lineOnTop([plate.x + 6, plate.y + 12.4], [plate.x + 40, plate.y + 12.4], BASE.z + 0.8, P), { tone: "lo", free: true }));
  out.push(Ln(k.lineOnTop([plate.x + 6, plate.y + 14.8], [plate.x + 30, plate.y + 14.8], BASE.z + 0.8, P), { tone: "lo", free: true }));
  return out.join("");
}

// Pedestal con brazo y silentblock que sujeta el motor por un extremo.
function pedestal(side) {
  const sx = side < 0 ? -1 : 1;
  const xCol = sx * 120;
  const col = { x: xCol - 8, y: -42, w: 16, d: 20, r: 2 };
  const out = [];
  out.push(S(k.slabOf({ x: col.x - 5, y: col.y - 5, w: col.w + 10, d: col.d + 10, r: 2 }, BASE.z, 3, P, 3, 0.5), { tone: "mid" }));
  out.push(Dots(k.corners({ x: col.x - 5, y: col.y - 5, w: col.w + 10, d: col.d + 10 }, 2.4).map(([x, y]) => [x, y, BASE.z + 3]), { size: 0.45 }));
  const top = -2;
  out.push(S(k.slabOf(col, BASE.z + 3, top - BASE.z - 3, P, 3, 0.5), { tone: "mid", inner: Ln(k.sideSeam(col, -60, P, 3), { tone: "faint" }) }));
  out.push(S(k.slabOf({ x: col.x - 1.5, y: col.y - 1.5, w: col.w + 3, d: col.d + 3, r: 2.5 }, top, 3, P, 3, 0.5), { tone: "mid" }));
  const face0 = side < 0 ? -X_END - 2 : X_END + 6;
  // brazo hasta la brida atornillada al motor
  const arm = side < 0 ? { x: col.x + col.w, y: -40, w: face0 - col.x - col.w, d: 16, r: 1.5 } : { x: face0, y: -40, w: col.x - face0, d: 16, r: 1.5 };
  out.push(S(k.slabOf(arm, -22, 12, P, 3, 0.5), { tone: "mid", inner: Ln(k.sideSeam(arm, -16, P, 3), { tone: "faint" }) }));
  out.push(Dots([[arm.x + 3, -36, -10], [arm.x + 3, -28, -10], [arm.x + arm.w - 3, -36, -10], [arm.x + arm.w - 3, -28, -10]], { size: 0.45 }));
  // brida atornillada al motor
  const fx = side < 0 ? -X_END - 2 : X_END + 4;
  out.push(S(prismX([[-44, -26], [-20, -26], [-20, -2], [-44, -2]], fx, fx + 2), { tone: "mid" }));
  if (side > 0) out.push(Dots([[fx + 2, -41, -23], [fx + 2, -23, -23], [fx + 2, -41, -5], [fx + 2, -23, -5]], { size: 0.5 }));
  return out.join("");
}

// ---------- colector de admisión (detrás de la culata) ----------
function intake() {
  const out = [];
  const PL = { y: -94, z: 210, r: 12 };
  const runners = CILINDROS.map((c) => {
    const pts = G.fillet([[c.x, HEAD.y - 0.2, DECK + 24], [c.x, -78, DECK + 26], [c.x, PL.y, DECK + 52], [c.x, PL.y, PL.z - PL.r + 0.4]], 14, 7);
    return { c, pts };
  });
  // los conductos van por detrás; se pintan primero
  for (const { pts } of runners) {
    for (const piece of TB.tubePieces(pts, 8, P, { maxLength: 200, caps: [false, false] })) out.push(TB.tubeSvg(piece, { tone: "mid" }));
  }
  const F = G.frameOf([-96, PL.y, PL.z], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  const prof = [[0, 0], [0, 9], [1.2, 11, 1], [3.5, PL.r, 1], [190, PL.r, 1], [193, 11, 1], [194.5, 9.5]];
  out.push(S(G.solidOf(prof, F, P), { tone: "mid", inner: Ln(G.arcOf(F, 3.5, PL.r, P) + G.arcOf(F, 190, PL.r, P), { tone: "faint" }) }));
  for (const s0 of [44, 132]) out.push(S(G.ringBand(s0, s0 + 2.4, PL.r - 0.5, PL.r + 1.4, F, P), { tone: "mid" }));
  out.push(S(k.slabOf({ x: 10, y: PL.y - 5, w: 12, d: 10, r: 1.5 }, PL.z + PL.r - 1, 5, P, 3, 0.4), { tone: "mid" }));
  out.push(S(k.slabOf({ x: 13, y: PL.y - 2, w: 6, d: 4, r: 1 }, PL.z + PL.r + 4, 3, P, 2), { tone: "lo" }));
  out.push(Dots([[12, PL.y - 3, PL.z + PL.r + 4], [20, PL.y + 3, PL.z + PL.r + 4]], { size: 0.45 }));
  // cuerpo de mariposa motorizado en el extremo de la distribución
  const TBF = G.frameOf([98.5, PL.y, PL.z], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  out.push(S(G.disc(0, 2, 13, TBF, P), { tone: "mid" }));
  out.push(k.dotsSvg(G.dotsOf(TBF, 2, 10.5, 4, P, { all: true, phase: 0.4 }), { size: 0.5 }));
  out.push(S(G.solidOf([[2, 10], [16, 10], [16, 8], [18, 8]], TBF, P), { tone: "mid", inner: Ln(G.arcOf(TBF, 9, 10, P), { tone: "faint" }) }));
  out.push(S(prismX([[PL.y - 7, PL.z + 8], [PL.y + 7, PL.z + 8], [PL.y + 7, PL.z + 18], [PL.y - 7, PL.z + 18]], 103, 114), { tone: "mid" }));
  out.push(S(prismX([[PL.y - 3, PL.z + 18], [PL.y + 3, PL.z + 18], [PL.y + 3, PL.z + 22], [PL.y - 3, PL.z + 22]], 106, 111), { tone: "lo" }));
  // soportes del colector a la tapa
  for (const x of [-44, 44]) {
    out.push(S(prismX([[-90, 196], [-82, 196], [-60, 186], [-58, 186], [-58, 190], [-80, 200], [-90, 200]], x - 2, x + 2), { tone: "mid" }));
  }
  return out.join("");
}

// ---------- cárter de aceite ----------
function pan() {
  const out = [];
  const ix = PAN.x - PAN.wall;
  const iy = PAN.y + PAN.wall;
  const iz = PAN.z0 + PAN.wall;
  // fondo y paredes interiores
  out.push(face([[-ix, iy, iz], [ix, iy, iz], [ix, iy, PAN.z1], [-ix, iy, PAN.z1]], { normal: [0, 1, 0], tone: "faint", cls: "mh-pan-in" }));
  out.push(face([[-ix, iy, iz], [-ix, 0, iz], [-ix, 0, PAN.z1], [-ix, iy, PAN.z1]], { normal: [1, 0, 0], tone: "faint", cls: "mh-pan-in" }));
  out.push(topFace([[-ix, iy], [ix, iy], [ix, 0], [-ix, 0]], iz, { tone: "faint", cls: "mh-pan-in" }));
  // deflector y chupador de aceite
  const strainer = { x: -30, y: -34, w: 34, d: 22, r: 3 };
  out.push(S(k.slabOf(strainer, iz + 3, 4, P, 4, 0.4), { tone: "mid" }));
  out.push(Ln(k.planOutline(k.insetPlan(strainer, 3), iz + 7, P, 4), { tone: "faint" }));
  out.push(S(k.cylinder(-13, -23, 3, iz + 1, 2, P, 16), { tone: "lo" }));
  const pick = G.fillet([[-13, -23, iz + 7], [-13, -23, -70], [8, -23, -58], [8, -23, BLOCK.z0 - 0.1]], 6, 7);
  for (const piece of TB.tubePieces(pick, 2.6, P, { maxLength: 200 })) out.push(TB.tubeSvg(piece, { tone: "mid" }));
  out.push(S(G.disc(-1.6, 0, 5.2, G.frameOf([8, -23, BLOCK.z0], [0, 0, 1], [1, 0, 0], [0, 1, 0]), P), { tone: "mid" }));
  // aceite: tinte translúcido, superficie y sección
  out.push(`<g class="mh-oil">${topFace([[-ix, iy], [ix, iy], [ix, 0], [-ix, 0]], PAN.oil, { tone: "lo", edge: false })}${cutFace(rect(-ix, ix, iz, PAN.oil), { tone: "lo", edge: false })}${Ln(pth(cut([[-ix, PAN.oil], [ix, PAN.oil]]), false), { tone: "lo" })}${Ln(pth([[-ix, iy, PAN.oil], [ix, iy, PAN.oil]], false), { tone: "faint" })}</g>`);
  // pared cortada en U
  const U = [[-PAN.x, PAN.z1], [-PAN.x, PAN.z0 + 4], [-PAN.x + 4, PAN.z0], [PAN.x - 4, PAN.z0], [PAN.x, PAN.z0 + 4], [PAN.x, PAN.z1], [ix, PAN.z1], [ix, iz], [-ix, iz], [-ix, PAN.z1]];
  out.push(cutFace(U, { tone: "mid" }));
  // pestaña de unión con el bloque
  out.push(cutFace(rect(-PAN.x - 1.5, PAN.x + 1.5, PAN.z1 - 2.5, PAN.z1), { tone: "mid" }));
  // cara del extremo con el tapón de vaciado
  out.push(xFace([[PAN.y, PAN.z1], [0, PAN.z1], [0, PAN.z0 + 4], [-4, PAN.z0], [PAN.y, PAN.z0]], PAN.x, { tone: "mid", inner: Ln(pth([[PAN.x, PAN.y, PAN.z1 - 2.5], [PAN.x, 0, PAN.z1 - 2.5]], false), { tone: "faint" }) }));
  const plug = G.frameOf([PAN.x, -22, PAN.z0 + 9], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  out.push(S(G.disc(0, 2, 5, plug, P), { tone: "mid" }));
  out.push(S(prismX(Array.from({ length: 6 }, (_, i) => [-22 + 3.4 * Math.cos((i * TAU) / 6), PAN.z0 + 9 + 3.4 * Math.sin((i * TAU) / 6)]), PAN.x + 2, PAN.x + 4.5), { tone: "mid" }));
  return out.join("");
}

// ---------- bloque ----------
const openBlock = (xc) => [[xc - R, DECK], [xc - R, BAY.top], [xc - BAY.half, BAY.top], [xc - BAY.half, BLOCK.z0], [xc + BAY.half, BLOCK.z0], [xc + BAY.half, BAY.top], [xc + R, BAY.top], [xc + R, DECK]];

function cavity(c) {
  const xc = c.x;
  const id = `mh-open-${c.n}`;
  DEFS.push(`<clipPath id="${id}"><path d="${pth(cut(openBlock(xc)))}"/></clipPath>`);
  const out = [];
  // fondo del cárter: pared trasera y costado izquierdo de la bancada
  out.push(face([[xc - BAY.half, BAY.back, BLOCK.z0], [xc + BAY.half, BAY.back, BLOCK.z0], [xc + BAY.half, BAY.back, BAY.top], [xc - BAY.half, BAY.back, BAY.top]], { normal: [0, 1, 0], tone: "faint", edge: false }));
  out.push(face([[xc - BAY.half, BAY.back, BLOCK.z0], [xc - BAY.half, 0, BLOCK.z0], [xc - BAY.half, 0, BAY.top], [xc - BAY.half, BAY.back, BAY.top]], { normal: [1, 0, 0], tone: "faint", edge: false }));
  out.push(Ln(pth([[xc - BAY.half, BAY.back, BAY.top], [xc + BAY.half, BAY.back, BAY.top]], false), { tone: "faint" }));
  out.push(Ln(pth([[xc - BAY.half, BAY.back, BLOCK.z0], [xc - BAY.half, BAY.back, BAY.top]], false), { tone: "faint" }));
  // repisas donde el cilindro se abre al cárter
  const shelf = (x0, x1) => {
    const pts = [];
    for (let i = 0; i <= 6; i++) {
      const x = x0 + ((x1 - x0) * i) / 6;
      pts.push([x, -Math.sqrt(Math.max(0, R * R - (x - xc) ** 2))]);
    }
    return [...pts, [x1, 0], [x0, 0]];
  };
  out.push(topFace(shelf(xc - R, xc - BAY.half), BAY.top, { tone: "faint" }));
  // cilindro (mitad trasera) y cámara de combustión hasta el techo en caballete
  out.push(`<g class="iso-solid mh-bore" data-seamless><path class="iso-fill" d="${pth(cut(openBlock(xc)))}"/>${bore(xc, 0, R, BAY.top, () => DECK)}</g>`);
  return `<g clip-path="url(#${id})" class="mh-cav" data-cav="${c.n}">${out.join("")}</g>`;
}

const piston = (c) => {
  const z0 = DECK - M.ALTO_PISTON;
  const r = R - 0.25;
  const grooves = [1.6, 3.2, 5.2].map((d) => k.sideArc(c.x, 0, r, DECK - d, P, 40)).join("");
  const skirt = k.sideArc(c.x, 0, r, DECK - 9.5, P, 40);
  const paths = k.cylinder(c.x, 0, r, z0, M.ALTO_PISTON, P, 72, 0.6);
  return S(paths, { tone: "hi", crease: "lo", inner: Ln(grooves, { tone: "lo" }) + Ln(skirt, { tone: "faint" }) });
};

function valveHead(xv) {
  const F = G.frameOf([xv, VALVE_HEAD[0], VALVE_HEAD[1]], VALVE_AXIS, [1, 0, 0], [0, cosB, sinB]);
  const prof = [[-0.7, 0], [-0.7, 7.4], [-0.2, 8], [0.6, 8], [1.2, 6.6, 1], [2.4, 4.2, 1], [4, 2.4, 1], [6, 1.5], [14, 1.4]];
  return S(G.solidOf(prof, F, P), { tone: "mid" });
}


function dynSolid(name, paths, { tone = "mid", crease = "faint", innerTone = "lo", lit = false } = {}) {
  const s = paths.shades;
  return `<g class="iso-solid" data-dyn="${name}"${lit ? " data-lit" : ""}><path class="iso-fill" d="${paths.fill}"/>${s.map((d, i) => `<path class="iso-shade" data-shade="${i}" d="${d}"/>`).join("")}<path class="iso-top" d="${paths.top}"/><path class="iso-line iso-crease" data-tone="${crease}" d="${paths.crease}"/><path class="iso-line" data-tone="${innerTone}" data-inner d="${paths.inner ?? ""}"/><path class="iso-line iso-edge" data-tone="${tone}" d="${paths.outline}"/></g>`;
}

const C0 = M.manivela("2.0");
const CYCLE0 = 30;
const pinAngle = (ciclo, c) => ((ciclo - c.fuego) % 360 + 360) % 360;

function partition(xa, xb, extra = {}) {
  // pieza de la cara de corte entre dos cilindros (o en un extremo)
  const left = xa === null ? [[-X_END, DECK], [-X_END, BLOCK.z0]] : [[xa + R, DECK], [xa + R, BAY.top], [xa + BAY.half, BAY.top], [xa + BAY.half, BLOCK.z0]];
  const right = xb === null ? [[X_END, BLOCK.z0], [X_END, DECK]] : [[xb - BAY.half, BLOCK.z0], [xb - BAY.half, BAY.top], [xb - R, BAY.top], [xb - R, DECK]];
  return cutFace([...left, ...right], { tone: "mid", ...extra });
}

function block() {
  const out = [];
  for (const c of [...CILINDROS].sort((a, b) => a.x - b.x)) out.push(cavity(c));
  const sorted = [...CILINDROS].sort((a, b) => a.x - b.x);
  const jacket = (x0, x1) => [rect(x0, x1, 58, DECK - 5)];
  const journal = (xj) => S(halfCylX(13, xj - 6, xj + 6), { tone: "mid", inner: Ln(pth([[xj - 6, 13, 0], [xj - 6, 13 * Math.cos(0.3), 13 * Math.sin(0.3)]], false), { tone: "faint" }) });
  // extremo izquierdo (lado del transeje)
  out.push(partition(null, sorted[0].x, { holes: jacket(-X_END + 3, -X_END + 5.4) }));
  out.push(`<g class="mh-cav">${cutFace(rect(-X_END + 3, -X_END + 5.4, 58, DECK - 5), { tone: "faint" })}</g>`);
  out.push(journal(-88));
  sorted.forEach((c, i) => {
    const xc = c.x;
    const pa = pinAngle(CYCLE0, c);
    out.push(dynSolid(`webA-${c.n}`, DYN.web(xc - 16, xc - 6, pa, C0)));
    out.push(dynSolid(`rod-${c.n}`, DYN.rod(xc, pa, C0)));
    out.push(dynSolid(`webB-${c.n}`, DYN.web(xc + 6, xc + 16, pa, C0)));
    const crown = M.corona(pa, C0);
    out.push(`<g data-piston="${c.n}" transform="${k.translateAlong(P, [0, 0, crown - DECK])}">${piston(c)}</g>`);
    out.push(`<path class="mh-gas" data-gas="${c.n}" d=""/>`);
    const next = sorted[i + 1];
    if (next) {
      out.push(partition(xc, next.x));
      out.push(journal((xc + next.x) / 2));
    }
  });
  out.push(partition(sorted[3].x, null, { holes: [rect(X_END - 5.4, X_END - 3, 58, DECK - 5)] }));
  out.push(`<g class="mh-cav">${cutFace(rect(X_END - 5.4, X_END - 3, 58, DECK - 5), { tone: "faint" })}</g>`);
  out.push(journal(88));
  // junta de culata
  const gx = [-X_END, ...sorted.flatMap((c) => [c.x - R, c.x + R]), X_END];
  for (let i = 0; i < gx.length; i += 2) out.push(cutFace(rect(gx[i], gx[i + 1], DECK, DECK + 0.8), { tone: "lo" }));
  // cara superior del bloque (se ve al levantar la culata): junta con los taladros de los cilindros
  const deck = [[-X_END, BLOCK.y], [X_END, BLOCK.y], [X_END, 0]];
  for (const c of [...sorted].reverse()) for (let i = 0; i <= 24; i++) {
    const a = (Math.PI * i) / 24;
    deck.push([c.x + R * Math.cos(a), -R * Math.sin(a)]);
  }
  deck.push([-X_END, 0]);
  const boltRings = [];
  for (const x of JOURNALS) boltRings.push(Array.from({ length: 12 }, (_, i) => [x + 2.2 * Math.cos((i / 12) * TAU), -34 + 2.2 * Math.sin((i / 12) * TAU), DECK + 0.8]));
  out.push(face(deck.map(([x, y]) => [x, y, DECK + 0.8]), { normal: [0, 0, 1], tone: "mid", holes: boltRings, inner: Ln(sorted.map((c) => pth(Array.from({ length: 25 }, (_, i) => {
    const a = Math.PI + (Math.PI * i) / 24;
    return [c.x + (R + 2.4) * Math.cos(a), (R + 2.4) * Math.sin(a), DECK + 0.8];
  }), false)).join(""), { tone: "faint" }) }));
  return out.join("");
}

// ---------- culata ----------
function chambers() {
  // fondo de la cámara (cilindro hasta el techo en caballete) y cabezas de válvula: van con la culata
  const out = [];
  const roofTop = (a) => DECK + ROOF * (1 + Math.sin(a));
  for (const c of [...CILINDROS].sort((a, b) => a.x - b.x)) {
    const xc = c.x;
    const id = `mh-cam-${c.n}`;
    DEFS.push(`<clipPath id="${id}"><path d="${pth(cut(rect(xc - R, xc + R, DECK, DECK + ROOF)))}"/></clipPath>`);
    out.push(`<g clip-path="url(#${id})" class="mh-cav"><g class="iso-solid mh-bore" data-seamless><path class="iso-fill" d="${pth(cut(rect(xc - R, xc + R, DECK, DECK + ROOF)))}"/>${bore(xc, 0, R, DECK, roofTop)}</g>${Ln(pth(Array.from({ length: 41 }, (_, i) => {
      const a = Math.PI + (Math.PI * i) / 40;
      return [xc + R * Math.cos(a), R * Math.sin(a), roofTop(a)];
    }), false), { tone: "faint" })}</g>`);
    for (const dx of [-9.5, 9.5]) out.push(`<g data-valve="${c.n}" data-x="${xc + dx}">${valveHead(xc + dx)}</g>`);
  }
  return out.join("");
}

const headNotch = (xc) => [[xc - R, DECK], [xc - R, DECK + ROOF], [xc - 3.5, DECK + ROOF], [xc - 3.5, DECK + 21], [xc - 7, DECK + 21], [xc - 7, HEAD.floor], [xc + 7, HEAD.floor], [xc + 7, DECK + 21], [xc + 3.5, DECK + 21], [xc + 3.5, DECK + ROOF], [xc + R, DECK + ROOF], [xc + R, DECK]];

function headLower() {
  const out = [];
  const xs = [...CILINDROS].sort((a, b) => a.x - b.x).map((c) => c.x);
  const z0 = DECK + 0.8;
  const leftOf = (xb) => [[xb - R, DECK + ROOF], [xb - 3.5, DECK + ROOF], [xb - 3.5, DECK + 21], [xb - 7, DECK + 21], [xb - 7, HEAD.floor]];
  const rightOf = (xa) => [[xa + 7, HEAD.floor], [xa + 7, DECK + 21], [xa + 3.5, DECK + 21], [xa + 3.5, DECK + ROOF], [xa + R, DECK + ROOF]];
  const bounds = [null, ...xs, null];
  for (let i = 0; i < bounds.length - 1; i++) {
    const xa = bounds[i];
    const xb = bounds[i + 1];
    const piece = [];
    piece.push(xa === null ? [-X_END, z0] : [xa + R, z0]);
    piece.push(xb === null ? [X_END, z0] : [xb - R, z0]);
    if (xb === null) piece.push([X_END, HEAD.floor]);
    else piece.push(...leftOf(xb));
    if (xa === null) piece.push([-X_END, HEAD.floor]);
    else piece.push(...rightOf(xa));
    const holes = [];
    if (xa !== null) holes.push(rect(xa + 10, xa + 17.5, DECK + 12, DECK + 24));
    if (xb !== null) holes.push(rect(xb - 17.5, xb - 10, DECK + 12, DECK + 24));
    out.push(cutFace(piece, { tone: "mid", holes }));
    for (const j of holes) out.push(`<g class="mh-cav">${cutFace(j, { tone: "lo", edge: false })}${Ln(pth(cut([[j[0][0], j[0][1] + 2], [j[1][0], j[0][1] + 2]]), false), { tone: "faint" })}</g>`);
  }
  return out.join("");
}

// ---------- valle de la distribución ----------
const VALLEY = { x0: -X_END + HEAD.wall, x1: X_END - HEAD.wall, back: HEAD.y + HEAD.wall };

function valleyBack() {
  const out = [];
  out.push(ride("tapa", face([[VALLEY.x0, VALLEY.back, HEAD.top], [VALLEY.x1, VALLEY.back, HEAD.top], [VALLEY.x1, VALLEY.back, COVER.top - COVER.plate], [VALLEY.x0, VALLEY.back, COVER.top - COVER.plate]], { normal: [0, 1, 0], tone: "faint" })));
  out.push(topFace([[-X_END, HEAD.y], [X_END, HEAD.y], [X_END, VALLEY.back], [-X_END, VALLEY.back]], HEAD.top, { tone: "mid" }));
  out.push(face([[VALLEY.x0, VALLEY.back, HEAD.floor], [VALLEY.x1, VALLEY.back, HEAD.floor], [VALLEY.x1, VALLEY.back, HEAD.top], [VALLEY.x0, VALLEY.back, HEAD.top]], { normal: [0, 1, 0], tone: "faint" }));
  out.push(face([[VALLEY.x0, VALLEY.back, HEAD.floor], [VALLEY.x0, 0, HEAD.floor], [VALLEY.x0, 0, HEAD.top], [VALLEY.x0, VALLEY.back, HEAD.top]], { normal: [1, 0, 0], tone: "faint" }));
  const floorHoles = [];
  for (const c of CILINDROS) for (const dx of [-15, 15]) floorHoles.push(Array.from({ length: 14 }, (_, i) => [c.x + dx + 1.8 * Math.cos((i / 14) * TAU), -48 + 1.8 * Math.sin((i / 14) * TAU)]));
  out.push(topFace([[VALLEY.x0, VALLEY.back], [VALLEY.x1, VALLEY.back], [VALLEY.x1, 0], [VALLEY.x0, 0]], HEAD.floor, { tone: "lo", holes: floorHoles.map((h) => h.map(([x, y]) => [x, y, HEAD.floor])) }));
  return out.join("");
}

function tower(xj, end = false) {
  const out = [];
  const x0 = end ? (xj < 0 ? VALLEY.x0 : xj - 6) : xj - 5;
  const x1 = end ? (xj < 0 ? xj + 6 : VALLEY.x1) : xj + 5;
  const body = [[CAM.y - 13, HEAD.floor], [CAM.y + 13, HEAD.floor], [CAM.y + 13, CAM.z], [CAM.y - 13, CAM.z]];
  out.push(S(prismX(body, x0, x1), { tone: "mid" }));
  const cap = [[CAM.y - 13, CAM.z], [CAM.y + 13, CAM.z], ...Array.from({ length: 17 }, (_, i) => {
    const a = (Math.PI * i) / 16;
    return [CAM.y + 13 * Math.cos(a), CAM.z + 12.5 * Math.sin(a)];
  })];
  const F = G.frameOf([x1, CAM.y, CAM.z], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  out.push(S(prismX(G.hullOf(cap), x0, x1), { tone: "mid", inner: Ln(G.circleOf(F, 0, CAM.journal, P) + pth([[x1, CAM.y - 13, CAM.z], [x1, CAM.y - CAM.journal, CAM.z]], false) + pth([[x1, CAM.y + CAM.journal, CAM.z], [x1, CAM.y + 13, CAM.z]], false), { tone: "lo" }) }));
  for (const dy of [-10, 10]) {
    const zTop = CAM.z + 12.5 * Math.sqrt(1 - (dy / 13) ** 2);
    out.push(S(k.cylinder((x0 + x1) / 2, CAM.y + dy, 1.9, zTop - 0.6, 1.8, P, 14), { tone: "mid" }));
  }
  return out.join("");
}

const shaft = (x0, x1) => S(cylX(CAM.y, CAM.z, CAM.shaft, x0, x1), { tone: "mid", crease: "none" });

function valveSlot(c, xv) {
  const out = [];
  // taqué hidráulico con su rótula
  out.push(S(k.cylinder(xv, D.rk.pivot[0], 3.6, HEAD.floor, D.rk.pivot[1] - D.rk.pivotR - HEAD.floor + 0.6, P, 20), { tone: "mid", inner: Ln(k.sideArc(xv, D.rk.pivot[0], 3.6, HEAD.floor + 4, P, 16), { tone: "faint" }) }));
  // guía de válvula / asiento del muelle
  const Fs = G.frameOf([xv, VALVE_HEAD[0], VALVE_HEAD[1]], VALVE_AXIS, [1, 0, 0], [0, cosB, sinB]);
  out.push(S(G.disc(S_FLOOR - 1, S_SEAT, 6.4, Fs, P), { tone: "mid" }));
  const sp = DYN.spring(xv, S_SEAT, S_RET);
  out.push(`<path class="iso-line mh-spring" data-tone="lo" data-spring-back="${c.n}" data-x="${xv}" d="${sp.back}"/>`);
  // vástago, cazoleta y chavetas: se mueven con la válvula
  out.push(`<g data-stem="${c.n}" data-x="${xv}">${S(G.disc(S_SEAT, S_TIP, 1.4, Fs, P), { tone: "mid", crease: "none" })}${S(G.solidOf([[S_RET, 4.8], [S_RET + 1.6, 4.8], [S_RET + 1.6, 2.4], [S_RET + 2.6, 2.1]], Fs, P), { tone: "mid" })}</g>`);
  out.push(`<path class="iso-line mh-spring" data-tone="mid" data-spring-front="${c.n}" data-x="${xv}" d="${sp.front}"/>`);
  // rodillo (sube y baja con el balancín), balancín y leva
  const rollerF = G.frameOf([xv - 2, D.rk.roller[0], D.rk.roller[1]], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  out.push(`<g data-roller="${c.n}" data-x="${xv}">${S(G.disc(0, 4, 3.5, rollerF, P), { tone: "mid", inner: Ln(G.circleOf(rollerF, 4, 1.2, P), { tone: "lo" }) })}</g>`);
  out.push(dynSolid(`rk-${c.n}-${xv}`, DYN.rocker(xv, 0)));
  out.push(dynSolid(`lobe-${c.n}-${xv}`, DYN.lobe(xv, M.narizLeva(CYCLE0, c)), { tone: "mid" }));
  return out.join("");
}

function plugTube(c) {
  // pozo de la bujía: tubo partido por el corte, con la bujía y la bobina dentro
  const xc = c.x;
  const out = [];
  out.push(S(halfCylZ(xc, 9, HEAD.floor, COVER.top - HEAD.floor), { tone: "mid", inner: Ln(pth(cut([[xc - 9, HEAD.top], [xc - 7, HEAD.top]]), false) + pth(cut([[xc + 7, HEAD.top], [xc + 9, HEAD.top]]), false), { tone: "lo" }) }));
  const id = `mh-well-${c.n}`;
  DEFS.push(`<clipPath id="${id}"><path d="${pth(cut([[xc - 3.5, DECK + ROOF - 2.6], [xc - 3.5, DECK + 21], [xc - 7, DECK + 21], [xc - 7, COVER.top], [xc + 7, COVER.top], [xc + 7, DECK + 21], [xc + 3.5, DECK + 21], [xc + 3.5, DECK + ROOF - 2.6]]))}"/></clipPath>`);
  const well = [];
  well.push(`<g class="iso-solid mh-well" data-seamless><path class="iso-fill" d="${pth(cut(rect(xc - 7, xc + 7, DECK + 21, COVER.top)))}"/>${bore(xc, 0, 7, DECK + 21, () => COVER.top, { n: 28 })}</g>`);
  // bujía partida: rosca, hexágono, aislante; electrodos asomando a la cámara
  const plug = [];
  plug.push(S(halfCylZ(xc, 3.5, DECK + ROOF - 0.2, 21 - ROOF + 0.2), { tone: "mid" }));
  plug.push(S(halfCylZ(xc, 1.2, DECK + ROOF - 2, 2), { tone: "hi" }));
  plug.push(S(halfCylZ(xc, 5.4, DECK + 21, 5, 6), { tone: "mid" }));
  plug.push(S(halfCylZ(xc, 3.4, DECK + 26, 14), { tone: "hi", crease: "lo" }));
  plug.push(Ln(pth(cut([[xc, DECK + ROOF - 2], [xc, DECK + 40]]), false), { tone: "lo" }));
  plug.push(Ln(pth(cut([[xc - 3.5, DECK + 12], [xc + 3.5, DECK + 12]]), false) + pth(cut([[xc - 3.5, DECK + 15], [xc + 3.5, DECK + 15]]), false) + pth(cut([[xc - 3.5, DECK + 18], [xc + 3.5, DECK + 18]]), false), { tone: "faint" }));
  // bobina: cuerpo hasta la tapa
  plug.push(S(halfCylZ(xc, 5.6, DECK + 38, COVER.top - DECK - 38), { tone: "mid", inner: Ln(pth(cut([[xc - 5.6, DECK + 44], [xc + 5.6, DECK + 44]]), false), { tone: "faint" }) }));
  plug.push(Ln(pth(cut([[xc - 2.2, DECK + 44], [xc - 2.2, COVER.top]]), false) + pth(cut([[xc + 2.2, DECK + 44], [xc + 2.2, COVER.top]]), false), { tone: "faint" }));
  out.push(`<g clip-path="url(#${id})">${well.join("")}${plug.join("")}</g>`);
  return out.join("");
}

function valley() {
  const out = [valleyBack()];
  const sorted = [...CILINDROS].sort((a, b) => a.x - b.x);
  out.push(tower(-88, true));
  let x = -82;
  sorted.forEach((c, i) => {
    const xc = c.x;
    for (const dx of [-9.5, 9.5]) {
      const xv = xc + dx;
      out.push(shaft(x, xv - D.cam.half));
      out.push(valveSlot(c, xv));
      x = xv + D.cam.half;
    }
    out.push(plugTube(c));
    const xj = i < 3 ? (xc + sorted[i + 1].x) / 2 : 88;
    out.push(shaft(x, i < 3 ? xj - 5 : xj - 6));
    out.push(tower(xj, i === 3));
    x = xj + 5;
  });
  // paredes de los extremos (cortadas)
  for (const [x0, x1] of [[-X_END, VALLEY.x0], [VALLEY.x1, X_END]]) {
    out.push(cutFace(rect(x0, x1, HEAD.floor, HEAD.top), { tone: "mid" }));
    out.push(topFace([[x0, VALLEY.back], [x1, VALLEY.back], [x1, 0], [x0, 0]], HEAD.top, { tone: "mid" }));
    out.push(ride("tapa", face([[x0, COVER.cut, HEAD.top], [x1, COVER.cut, HEAD.top], [x1, COVER.cut, COVER.top], [x0, COVER.cut, COVER.top]], { normal: [0, 1, 0], tone: "mid" })));
  }
  return out.join("");
}

// ---------- tapa de balancines ----------
function cover() {
  const out = [];
  const notches = [...CILINDROS].sort((a, b) => a.x - b.x).map((c) => c.x);
  const topPts = [[-X_END, HEAD.y + 2], [X_END, HEAD.y + 2], [X_END, COVER.cut], [-X_END, COVER.cut]].map(([x, y]) => [x, y, COVER.top]);
  // nervios de la tapa: de canto a canto
  const ribs = [-34, -46].map((y) => pth([[-X_END, y, COVER.top], [X_END, y, COVER.top]], false)).join("");
  const bolts = [];
  for (const x of [-84, -44, 0, 44, 84]) bolts.push([x, HEAD.y + 6, COVER.top]);
  const plate = [];
  plate.push(face(topPts, { normal: [0, 0, 1], tone: "mid", inner: Ln(ribs, { tone: "faint" }) }));
  plate.push(Dots(bolts, { size: 0.55 }));
  // tapón de llenado de aceite
  plate.push(S(k.cylinder(-44, -40, 7, COVER.top, 3, P, 32, 0.4), { tone: "mid", inner: Ln(k.knurl(-44, -40, 7, COVER.top, COVER.top + 3, 40, P), { tone: "lo" }) }));
  plate.push(Ln(k.lineOnTop([-48, -40], [-40, -40], COVER.top + 3, P), { tone: "mid" }));
  // sección de la chapa superior, recortada más atrás para ver el árbol de levas
  plate.push(face([[-X_END, COVER.cut, COVER.top - COVER.plate], [X_END, COVER.cut, COVER.top - COVER.plate], [X_END, COVER.cut, COVER.top], [-X_END, COVER.cut, COVER.top]], { normal: [0, 1, 0], tone: "mid" }));
  out.push(ride("tapa", plate.join("")));
  // cabezas de bobina (partidas) con su conector detrás
  for (const xc of notches) {
    const ring = [[xc - 8.5, 0], [xc - 8.5, -8], [xc - 6.5, -10], [xc + 6.5, -10], [xc + 8.5, -8], [xc + 8.5, 0]];
    out.push(S(k.extrude(ring, COVER.top, 8, P, { convex: true, bevel: 0.5 }), { tone: "mid", inner: Ln(pth(cut([[xc - 5.6, COVER.top + 2], [xc + 5.6, COVER.top + 2]]), false), { tone: "faint" }) }));
    out.push(S(k.slabOf({ x: xc - 4, y: -15.5, w: 8, d: 6, r: 1 }, COVER.top + 2, 5, P, 2, 0.3), { tone: "mid" }));
    out.push(Dots([[xc + 5, -6, COVER.top + 8]], { size: 0.55 }));
  }
  return out.join("");
}

// ---------- extremo de la distribución (+x) ----------
function endFaces() {
  const out = [];
  out.push(xFace([[BLOCK.y, BLOCK.z0], [0, BLOCK.z0], [0, DECK], [BLOCK.y, DECK]], X_END, { tone: "mid" }));
  out.push(ride("culata", xFace([[HEAD.y, DECK], [0, DECK], [0, HEAD.top], [HEAD.y, HEAD.top]], X_END, { tone: "mid" }) + ride("tapa", xFace([[HEAD.y, HEAD.top], [COVER.cut, HEAD.top], [COVER.cut, COVER.top], [HEAD.y + 2, COVER.top]], X_END, { tone: "mid" }))));
  // tapa de la cadena de distribución
  const poly = clipHalf(G.hullOf([...circle2(0, 0, 25, 40), ...circle2(CAM.y, CAM.z, 24, 40), ...circle2(-34, 60, 18, 24)]));
  const tc = prismX(poly, X_END, X_END + 4);
  const rim = poly.map(([y, z]) => [y, z]);
  const bolts = [];
  const n = rim.length;
  for (let i = 0; i < n; i += Math.max(1, Math.floor(n / 14))) {
    const [y, z] = rim[i];
    if (y > -3) continue;
    const cy = -18;
    const cz = 88;
    const l = Math.hypot(y - cy, z - cz) || 1;
    bolts.push([X_END + 4, y - ((y - cy) / l) * 3.2, z - ((z - cz) / l) * 3.2]);
  }
  out.push(S(tc, { tone: "mid" }));
  out.push(Dots(bolts, { size: 0.55 }));
  return out.join("");
}

function timingFront() {
  const out = [];
  const Fc = (x0) => G.frameOf([x0, 0, 0], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  // retén y punta del cigüeñal
  out.push(S(G.disc(0, 2, 11, Fc(X_END + 4), P), { tone: "mid" }));
  out.push(S(G.disc(0, 3, 8.5, Fc(X_END + 6), P), { tone: "mid" }));
  // amortiguador torsional: llanta de inercia, goma y cubo
  const Fd = Fc(X_END + 9);
  out.push(S(G.ringBand(0, 7, 12.4, 17, Fd, P), { tone: "mid", inner: Ln(G.arcOf(Fd, 3.5, 17, P), { tone: "faint" }) }));
  out.push(S(G.disc(0.6, 6.4, 12.4, Fd, P), { tone: "mid" }));
  out.push(S(G.disc(0, 8.2, 7.2, Fd, P), { tone: "mid" }));
  out.push(S(prismX(Array.from({ length: 6 }, (_, i) => [3.6 * Math.cos((i * TAU) / 6 + 0.3), 3.6 * Math.sin((i * TAU) / 6 + 0.3)]), X_END + 17.2, X_END + 19.4), { tone: "mid" }));
  // marcas del amortiguador en su plano: giran con el cigüeñal
  const m = k.sideMatrix([X_END + 16, 0], 0, P, "right");
  const marks = [
    `<circle cx="0" cy="0" r="14.6" class="iso-line" data-tone="lo"/>`,
    `<circle cx="0" cy="0" r="10.4" class="iso-line" data-tone="faint"/>`,
    ...[0, 1, 2].map((i) => {
      const a = (i * TAU) / 3 + 0.5;
      return `<circle cx="${(9.6 * Math.cos(a)).toFixed(2)}" cy="${(9.6 * Math.sin(a)).toFixed(2)}" r="1.5" class="iso-line" data-tone="lo"/>`;
    }),
    `<path class="iso-line" data-tone="lit" d="M0 -12.4L0 -17" style="stroke-width:1.1"/>`,
  ];
  out.push(`<g transform="${m}"><g data-damper transform="rotate(0)">${marks.join("")}</g></g>`);
  // marca fija de puesta a punto en la tapa
  out.push(Ln(pth([[X_END + 4, 0, 19], [X_END + 4, 0, 24]], false), { tone: "mid" }));
  const head = [];
  const outFront = out;
  // VVT: alojamiento del variador de admisión; el 2.0 lleva motor eléctrico (VVT-iE)
  const Fv = G.frameOf([X_END + 4, CAM.y, CAM.z], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  head.push(S(G.solidOf([[0, 15], [3, 15], [4.5, 13, 1], [5.5, 10, 1]], Fv, P), { tone: "mid" }));
  head.push(k.dotsSvg(G.dotsOf(Fv, 3, 13.2, 4, P, { all: true, phase: 0.3 }), { size: 0.5 }));
  const motor = [];
  motor.push(S(G.disc(5.5, 8, 11.5, Fv, P), { tone: "mid" }));
  motor.push(S(G.disc(8, 21, 10, Fv, P), { tone: "hi", crease: "lo", inner: k.fadedSvg(G.ribsOf(Fv, 9.5, 19.5, 10, 28, P, { fade: [0.1, 0.55] }), { tone: "faint" }) + Ln(G.arcOf(Fv, 9.5, 10, P) + G.arcOf(Fv, 19.5, 10, P), { tone: "faint" }) }));
  motor.push(S(G.disc(21, 22.2, 7, Fv, P), { tone: "mid" }));
  motor.push(S(prismX([[CAM.y - 4, CAM.z + 9.6], [CAM.y + 4, CAM.z + 9.6], [CAM.y + 4, CAM.z + 15], [CAM.y - 4, CAM.z + 15]], X_END + 13, X_END + 21), { tone: "mid" }));
  head.push(`<g data-vvt-motor>${motor.join("")}</g>`);
  // nervio de la tapa de distribución, de la punta del cigüeñal al variador
  out.push(S(prismX([[-21.5, 27], [-17.5, 27], [-17.5, 152], [-21.5, 152]], X_END + 4, X_END + 5.4), { tone: "mid" }));
  out.push(S(prismX([[-44, 70], [-40.5, 70], [-36, 150], [-39.5, 150]], X_END + 4, X_END + 5.4), { tone: "mid" }));
  // sensor de posición del cigüeñal junto a la rueda fónica
  const Fk = G.frameOf([X_END + 4, -27, -14], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  out.push(S(G.disc(0, 1.6, 5.4, Fk, P), { tone: "mid" }));
  out.push(S(G.solidOf([[1.6, 3.6], [8, 3.6], [8, 2.6], [9, 2.6]], Fk, P), { tone: "mid" }));
  out.push(S(prismX([[-32, -11], [-24, -11], [-24, -6], [-32, -6]], X_END + 5.6, X_END + 11), { tone: "mid" }));
  outFront.push(ride("culata", head.join("")));
  // electroválvula de aceite del variador de escape (OCV) y sensor del árbol de levas
  const parts = [];
  const Fo = G.frameOf([X_END + 4, -30, 140], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  parts.push(S(G.disc(0, 1.8, 7, Fo, P), { tone: "mid" }));
  parts.push(k.dotsSvg([at([X_END + 5.8, -36, 140]), at([X_END + 5.8, -24, 140])], { size: 0.5 }));
  parts.push(S(G.solidOf([[1.8, 4.6], [11, 4.6], [11, 3.4], [12.5, 3.4]], Fo, P), { tone: "mid", inner: Ln(G.arcOf(Fo, 6, 4.6, P), { tone: "faint" }) }));
  parts.push(S(prismX([[-34, 144.6], [-26, 144.6], [-26, 150], [-34, 150]], X_END + 7, X_END + 13), { tone: "mid" }));
  const Fs = G.frameOf([X_END, -52, 158], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  parts.push(S(G.disc(0, 1.6, 4.6, Fs, P), { tone: "mid" }));
  parts.push(S(G.solidOf([[1.6, 3], [7, 3], [7, 2.2], [8, 2.2]], Fs, P), { tone: "mid" }));
  parts.push(S(prismX([[-56, 161], [-48, 161], [-48, 166], [-56, 166]], X_END + 2, X_END + 7), { tone: "mid" }));
  // orejeta de izado
  parts.push(S(prismX([[-26, 186], [-10, 186], [-12, 212], [-24, 212]], X_END + 4, X_END + 6), { tone: "mid", inner: Ln(G.circleOf(G.frameOf([X_END + 6, -18, 204], [1, 0, 0], [0, 1, 0], [0, 0, 1]), 0, 3.4, P), { tone: "mid" }) }));
  parts.push(Dots([[X_END + 6, -22, 191], [X_END + 6, -14, 191]], { size: 0.55 }));
  out.push(ride("culata", parts.join("")));
  return out.join("");
}

// ---------- escena ----------
put(stand());
put(pedestal(-1));
put(ride("colector", intake()));
put(ride("carter", pan()));
put(block());
put(ride("culata", chambers() + headLower() + valley() + cover()));
put(endFaces());
FRONT.push(timingFront());
FRONT.push(pedestal(1));

const LABEL = "Motor de gasolina de cuatro cilindros en línea de un híbrido, montado en un banco de pruebas y cortado por el plano de los cilindros. Se ven los pistones, las bielas y el cigüeñal girando, el árbol de levas de admisión con sus balancines, muelles y válvulas, las bujías y la combustión en el cilindro que está en expansión. Se puede cambiar entre el 1.8 (2ZR-FXE) y el 2.0 Dynamic Force (M20A-FXS): mismo diámetro, más carrera en el 2.0.";

const backSvg = k.figureSvg({ width: W, height: H, label: LABEL, className: "mh-back", body: [`<defs>${DEFS.join("")}</defs>`, ...BACK] });
const frontSvg = `<svg xmlns="http://www.w3.org/2000/svg" class="iso-svg mh-layer mh-front" viewBox="0 0 ${W} ${H}" aria-hidden="true">${FRONT.join("")}</svg>`;

const CSS = `
.mh-stage{position:relative;touch-action:pan-y;outline:none;cursor:grab}
.mh-stage:focus-visible{outline:1px solid var(--anatomy-muted);outline-offset:6px}
.mh-stage[data-drag]{cursor:grabbing}
.mh-stage>svg,.mh-stage>canvas{display:block;width:100%;height:auto}
.mh-stage>.mh-layer{position:absolute;inset:0;height:100%!important;pointer-events:none}
.mh-cav{--mh-hot:#c9602a;--mh-t:0%;--anatomy-paper:color-mix(in srgb,#8f8b86,var(--mh-hot) var(--mh-t));--anatomy-face:#9a9590;--anatomy-top:color-mix(in srgb,#a6a19b,var(--mh-hot) var(--mh-t));--anatomy-shade-0:color-mix(in srgb,#7d7975,var(--mh-hot) var(--mh-t));--anatomy-shade-1:color-mix(in srgb,#86827d,var(--mh-hot) var(--mh-t));--anatomy-shade-2:color-mix(in srgb,#8f8b86,var(--mh-hot) var(--mh-t));--anatomy-shade-3:color-mix(in srgb,#98938e,var(--mh-hot) var(--mh-t));--anatomy-faint:#a7a29c;--anatomy-lo:#b6b1aa;--anatomy-mid:#c9c4bd}
.mh-well{--anatomy-shade-0:#c9c7c3;--anatomy-shade-1:#d1cfcb;--anatomy-shade-2:#d9d7d3;--anatomy-shade-3:#e1dfdb;--anatomy-paper:#d4d2ce}
.mh-pan-in{--anatomy-shade-0:#d6d6d3;--anatomy-shade-1:#dddddb;--anatomy-shade-2:#e4e4e1;--anatomy-shade-3:#ebebe8;--anatomy-top:#ececea}
.mh-oil{--anatomy-shade-0:#c99a3a;--anatomy-shade-1:#c99a3a;--anatomy-shade-2:#c99a3a;--anatomy-shade-3:#c99a3a;--anatomy-top:#d9ad52;--anatomy-paper:#d9ad52;--anatomy-lo:#a8792a;--anatomy-faint:#c19449;opacity:.42;mix-blend-mode:multiply}
.mh-spring{stroke-width:1.15}
.mh-gas{fill:var(--mh-gas-ink,#e8742a);opacity:0;mix-blend-mode:multiply;pointer-events:none}
.mh-stage[data-gl] .mh-gas{display:none}
.iso[data-theme="dark"] .mh-cav{--mh-hot:#5a2a10;--anatomy-paper:color-mix(in srgb,#101010,var(--mh-hot) var(--mh-t));--anatomy-shade-0:color-mix(in srgb,#0b0b0b,var(--mh-hot) var(--mh-t));--anatomy-shade-1:color-mix(in srgb,#0d0d0d,var(--mh-hot) var(--mh-t));--anatomy-shade-2:color-mix(in srgb,#101010,var(--mh-hot) var(--mh-t));--anatomy-shade-3:color-mix(in srgb,#121212,var(--mh-hot) var(--mh-t));--anatomy-top:color-mix(in srgb,#141414,var(--mh-hot) var(--mh-t));--anatomy-faint:#242424;--anatomy-lo:#333;--anatomy-mid:#555}
.iso[data-theme="dark"] .mh-well,.iso[data-theme="dark"] .mh-pan-in{--anatomy-paper:inherit;--anatomy-face:inherit;--anatomy-top:inherit;--anatomy-shade-0:#0b0b0b;--anatomy-shade-1:#0d0d0d;--anatomy-shade-2:#101010;--anatomy-shade-3:#121212;--anatomy-faint:#242424;--anatomy-lo:#333;--anatomy-mid:#555}
.iso[data-theme="dark"] .mh-oil{--anatomy-shade-0:#5a4210;--anatomy-shade-1:#5a4210;--anatomy-shade-2:#5a4210;--anatomy-shade-3:#5a4210;--anatomy-top:#6b5016;--anatomy-paper:#6b5016;--anatomy-lo:#8a6a24;--anatomy-faint:#6b5016;opacity:.55;mix-blend-mode:screen}
.iso[data-theme="dark"] .mh-gas{mix-blend-mode:screen;--mh-gas-ink:#ff8a3a}
.iso[data-theme="dark"] .mh-gl{mix-blend-mode:screen}
[data-vvt-motor]{transition:opacity .6s var(--anatomy-ease)}
.mh-switch{display:flex;gap:8px;justify-content:center;margin:18px auto 0;flex-wrap:wrap}
.mh-switch button{font:inherit;font-family:var(--anatomy-mono);font-size:11px;letter-spacing:.04em;color:var(--anatomy-text);background:var(--anatomy-card);border:0;border-radius:0;box-shadow:0 0 0 1px var(--anatomy-lo);padding:10px 14px;min-height:44px;cursor:pointer}
.mh-switch button[aria-pressed="true"]{color:var(--anatomy-strong);box-shadow:0 0 0 1px var(--anatomy-hi)}
.mh-switch button:focus-visible{outline:1px solid var(--anatomy-muted);outline-offset:4px}
.mh-specs{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px 18px;margin:18px 4px 0;font-family:var(--anatomy-mono);font-size:10px;color:var(--anatomy-muted);letter-spacing:.03em;line-height:1.35}
.mh-specs b{display:block;font-weight:400;color:var(--anatomy-strong);font-size:11px;margin-top:3px;font-variant-numeric:tabular-nums}
@media (max-width:560px){.mh-specs{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media (max-width:560px){.iso-plate{overflow:hidden}.mh-stage{margin:0 -9%}}
.mh-sr{position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0 0 0 0);white-space:nowrap}
`;

const DATA = {
  W,
  H,
  P,
  D,
  camera: GL.glCamera(P),
  cyl: CILINDROS,
  deck: DECK,
  roof: ROOF,
  R,
  sinB,
  cosB,
  sRet: S_RET,
  sSeat: S_SEAT,
  dValve: D_VALVE,
  motores: M.MOTORES,
  cycle0: CYCLE0,
  piezas: PIEZAS,
  ordenDespiece: ORDEN_DESPIECE,
};

const strip = (src) => src.replace(/^import .*$/gm, "").replace(/^export /gm, "");
const namesOf = (src) => [...src.matchAll(/^export (?:const|function|let) (\w+)/gm)].map((m) => m[1]);
const latheSrc = readFileSync(join(ANATOMY, "kit/lathe.mjs"), "utf8");
const modelSrc = readFileSync(join(HERE, "model.mjs"), "utf8");
const dynSrc = readFileSync(join(HERE, "dyn.mjs"), "utf8");
const LIVE = readFileSync(join(HERE, "live.js"), "utf8").replace("__DATA__", JSON.stringify(DATA));
const script = [
  kitScript(),
  glScript(),
  `const G = (() => {${strip(latheSrc)}\nreturn { ${namesOf(latheSrc).join(", ")} };})();`,
  `const M = (() => {${strip(modelSrc)}\nreturn { ${namesOf(modelSrc).join(", ")} };})();`,
  `const makeDyn = (() => {${strip(dynSrc)}\nreturn makeDyn;})();`,
  LIVE,
].join("\n");

const specs = `<div class="mh-specs" aria-live="off">${[
  ["Cilindrada", "data-spec=\"cilindrada\""],
  ["Diámetro × carrera", "data-spec=\"medidas\""],
  ["Compresión", "data-spec=\"compresion\""],
  ["Inyección", "data-spec=\"inyeccion\""],
  ["Potencia (motor térmico)", "data-spec=\"potencia\""],
  ["Par", "data-spec=\"par\""],
].map(([label, attr]) => `<span>${label}<b ${attr}></b></span>`).join("")}</div>`;

const body = k.plateHtml({
  fig: "Fig 1",
  title: "Motor híbrido de 4 cilindros",
  hint: "Arrastra para girar · 1 / 2 motor · D despiece",
  readout: "",
  keys: [
    { mark: "lit", label: "Pistón del cilindro que está en expansión" },
    { mark: "raised", label: "Pistones, bielas y cigüeñal (orden de encendido 1-3-4-2)" },
    { mark: "flat", label: "Árbol de levas de admisión: media vuelta por cada vuelta del cigüeñal" },
  ],
  caption: "",
  body: `<div class="mh-stage" tabindex="0" role="group" aria-roledescription="figura interactiva" aria-label="Motor híbrido de 4 cilindros. Flechas: girar el cigüeñal. Espacio: pausa. 1 y 2: cambiar entre el 1.8 y el 2.0. D: desmontar y montar.">${backSvg}<canvas class="mh-layer mh-gl" aria-hidden="true"></canvas>${frontSvg}</div><div class="mh-switch" role="group" aria-label="Motor"><button type="button" data-motor="1.8" aria-pressed="false">1.8 Hybrid · 2ZR-FXE</button><button type="button" data-motor="2.0" aria-pressed="true">2.0 Hybrid Dynamic Force · M20A-FXS</button><button type="button" data-apart aria-pressed="false">Despiece</button></div>${specs}<p class="mh-sr" aria-live="polite" data-live></p>`,
});

const CAPTION = `Los dos motores tienen el mismo diámetro, 80,5 mm; el 2.0 alarga la carrera de 88,3 a 97,6 mm (manivela más larga y biela más corta), sube la compresión de 13,0:1 a 14,0:1 y añade inyección directa D-4S, que se ve como un chorro en el cilindro durante la admisión. Los dos funcionan en ciclo Atkinson: la válvula de admisión cierra ${M.ATKINSON_DPMI}° después del punto muerto inferior y devuelve parte de la mezcla, así que el motor expande más de lo que comprime. El corte quita la mitad delantera del motor (con el lado de escape); las piezas que se mueven se dejan enteras. Animación a cámara lenta: un ciclo completo (dos vueltas) en 6 s; a 2.000 rpm el motor lo hace en 0,06 s. Datos del motor térmico (el 2.0 en el Corolla europeo; otras versiones dan 107 kW): 1.8, 72 kW (98 CV) a 5.200 rpm y 142 Nm; 2.0, 112 kW (152 CV) a 6.000 rpm y 190 Nm; rendimiento térmico máximo según Toyota del 40 % y el 41 %. Pulsa Despiece (o D) para separar la tapa, el colector, la culata y el cárter.`;

const html = k.pageHtml({ title: "Motor híbrido de 4 cilindros", theme, width: 720, body: `<style>${CSS}</style>${body.replace('<figcaption class="iso-legend">', '<figcaption class="iso-legend">').replace("</figcaption>", `<span class="iso-caption">${CAPTION}</span></figcaption>`)}`, script }).replace('<html lang="en">', '<html lang="es">');

const out = theme === "dark" ? "motor-hibrido-oscuro.html" : "motor-hibrido.html";
writeFileSync(join(HERE, out), html);
console.log("wrote", out, (html.length / 1024).toFixed(0) + " KB");
