// Modelo puro del motor: fichas técnicas, cinemática del cigüeñal y distribución.
// Lo usan el build (geometría en reposo) y la página (movimiento), así que los
// números que se ven y los que mueven las piezas son los mismos.

export const U = 0.5; // unidades del dibujo por milímetro

export const MOTORES = {
  "1.8": {
    clave: "1.8",
    nombre: "1.8 Hybrid",
    codigo: "2ZR-FXE",
    diametro: 80.5,
    carrera: 88.3,
    cilindrada: 1798,
    compresion: 13.0,
    inyeccion: "inyección indirecta",
    kw: 72,
    cv: 98,
    rpm: "5.200",
    nm: 142,
    nmRpm: "3.600",
    rendimiento: 40,
  },
  "2.0": {
    clave: "2.0",
    nombre: "2.0 Hybrid Dynamic Force",
    codigo: "M20A-FXS",
    diametro: 80.5,
    carrera: 97.6,
    cilindrada: 1987,
    compresion: 14.0,
    inyeccion: "D-4S, directa + indirecta",
    kw: 112,
    cv: 152,
    rpm: "6.000",
    nm: 190,
    nmRpm: "4.400–5.200",
    rendimiento: 41,
  },
};

export const R = (80.5 * U) / 2; // radio del cilindro
export const PITCH = 44; // distancia entre cilindros
export const CILINDROS = [
  { n: 1, x: 66, fuego: 0 },
  { n: 2, x: 22, fuego: 540 },
  { n: 3, x: -22, fuego: 180 },
  { n: 4, x: -66, fuego: 360 },
];
export const ORDEN = [1, 3, 4, 2];

export const DECK = 113.5;
export const PIN_CORONA = 15; // del bulón a la corona del pistón
export const ALTO_PISTON = 26;
export const PMS_BULON = 22.075 + 76; // altura del bulón en el punto muerto superior (igual en los dos)

export const manivela = (clave) => (MOTORES[clave].carrera * U) / 2;
export const biela = (c) => PMS_BULON - c;

// Ángulo de cigüeñal θ (grados): 0 = posMunequilla arriba; gira en sentido horario visto
// desde la distribución (+x), así que a 90° la posMunequilla está hacia el lector (+y).
export function posMunequilla(theta, c) {
  const a = (theta * Math.PI) / 180;
  return [c * Math.sin(a), c * Math.cos(a)];
}

export function bulon(theta, c) {
  const L = biela(c);
  const [y, z] = posMunequilla(theta, c);
  return z + Math.sqrt(L * L - y * y);
}

export const corona = (theta, c) => bulon(theta, c) + PIN_CORONA;

// Ciclo de un cilindro: φ = 0 es el PMS de encendido.
export const fase = (ciclo, cil) => (((ciclo - cil.fuego) % 720) + 720) % 720;
export const TIEMPOS = ["expansión", "escape", "admisión", "compresión"];
export const tiempoDe = (phi) => TIEMPOS[Math.floor(phi / 180) % 4];

// Admisión: abre 5° antes del PMS de admisión y cierra 65° después del PMI (ciclo Atkinson:
// la válvula sigue abierta al empezar la compresión y devuelve parte de la mezcla).
export const AAA = 355;
export const RCA = 605;
export const ALZADA = 9 * U;
export const RELACION_BALANCIN = 1.94;
export const ATKINSON_DPMI = RCA - 540;

export function alzada(phi) {
  if (phi <= AAA || phi >= RCA) return 0;
  const s = Math.sin((Math.PI * (phi - AAA)) / (RCA - AAA));
  return ALZADA * s * s;
}

// Perfil de la leva en coordenadas de la leva: radio en función del ángulo desde la nariz.
export const LEVA_BASE = 9;
export function radioLeva(psiGrados) {
  const mitad = (RCA - AAA) / 4;
  const p = Math.abs(((psiGrados + 540) % 360) - 180);
  if (p >= mitad) return LEVA_BASE;
  const c = Math.cos((Math.PI * p) / (2 * mitad));
  return LEVA_BASE + (ALZADA / RELACION_BALANCIN) * c * c;
}
// Dirección de la nariz de la leva del cilindro (grados, mismo convenio que el cigüeñal).
export const narizLeva = (ciclo, cil) => 180 + (ciclo - cil.fuego - (AAA + RCA) / 2) / 2;

// Encendido y combustión (grados de cigüeñal desde el PMS de encendido).
export const AVANCE = 12;
export function combustion(phi) {
  const p = phi > 540 ? phi - 720 : phi;
  const desde = -AVANCE;
  const quemado = smooth(desde, 34, p);
  const frente = quemado * (1 - smooth(18, 42, p));
  const calor = p < desde ? 0 : quemado * (0.32 + 0.68 * Math.exp(-Math.max(0, p - 14) / 70)) * (1 - smooth(128, 205, p));
  return { quemado, frente, calor };
}

export function smooth(a, b, x) {
  const t = Math.min(1, Math.max(0, (x - a) / (b - a)));
  return t * t * (3 - 2 * t);
}

export const volumenCamara = (clave) => {
  const m = MOTORES[clave];
  const unitaria = m.cilindrada / 4;
  return unitaria / (m.compresion - 1);
};
