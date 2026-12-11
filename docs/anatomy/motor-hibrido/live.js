const D = __DATA__;
const P = D.P;
const KIT = { iso, pathOf };
const DYN = makeDyn({ G, k: KIT, M, P, D: D.D });
const stage = document.querySelector(".mh-stage");
const back = stage.querySelector(".mh-back");
const front = stage.querySelector(".mh-front");
const canvas = stage.querySelector(".mh-gl");
const readout = document.querySelector("[data-readout]");
const live = document.querySelector("[data-live]");
const still = matchMedia("(prefers-reduced-motion: reduce)");
const LIGHT = (stage.closest("[data-theme]")?.getAttribute("data-theme") ?? "light") !== "dark" ? 1 : 0;
const q = (sel) => back.querySelector(sel);
const qa = (sel) => [...back.querySelectorAll(sel)];

const solids = new Map(qa("[data-dyn]").map((el) => [el.dataset.dyn, el.children]));
function setSolid(name, paths) {
  const c = solids.get(name);
  if (!c) return;
  c[0].setAttribute("d", paths.fill);
  for (let i = 0; i < 4; i++) c[1 + i].setAttribute("d", paths.shades[i]);
  c[5].setAttribute("d", paths.top);
  c[6].setAttribute("d", paths.crease);
  c[7].setAttribute("d", paths.inner ?? "");
  c[8].setAttribute("d", paths.outline);
}

const CYL = D.cyl.map((c) => ({
  ...c,
  piston: q(`[data-piston="${c.n}"]`),
  pistonSolid: q(`[data-piston="${c.n}"] .iso-solid`),
  valves: qa(`[data-valve="${c.n}"]`),
  stems: qa(`[data-stem="${c.n}"]`),
  rollers: qa(`[data-roller="${c.n}"]`),
  springBack: qa(`[data-spring-back="${c.n}"]`),
  springFront: qa(`[data-spring-front="${c.n}"]`),
  gas: q(`[data-gas="${c.n}"]`),
  cav: q(`[data-cav="${c.n}"]`),
  xs: [c.x - 9.5, c.x + 9.5],
}));
const damper = front.querySelector("[data-damper]");
const vvt = front.querySelector("[data-vvt-motor]");
const codeText = q("[data-code]");
const buttons = [...document.querySelectorAll("[data-motor]")];
const apartButton = document.querySelector("[data-apart]");
// ---------- despiece: un muelle por conjunto, escalonados ----------
const SPRING = { stagger: 0.07, stiffness: 64, damping: 14.2 };
const ASM = D.ordenDespiece.map((name) => ({
  name,
  move: D.piezas[name].move,
  els: [...stage.querySelectorAll(`[data-ride="${name}"]`)],
  x: 0,
  v: 0,
  target: 0,
  pending: null,
}));
let apart = false;
let asmClock = 0;
function setApart(next) {
  apart = next;
  if (apartButton) apartButton.setAttribute("aria-pressed", String(apart));
  const order = apart ? ASM : [...ASM].reverse();
  const changing = order.filter((a) => (a.pending ? a.pending.value : a.target) !== (apart ? 1 : 0));
  changing.forEach((a, i) => (a.pending = { value: apart ? 1 : 0, at: asmClock + i * SPRING.stagger }));
  if (live) live.textContent = apart ? "Desmontado: tapa, colector, culata y cárter separados." : "Montado.";
  kick();
}
function stepAssemblies(dt, calm) {
  asmClock += dt;
  let moving = false;
  for (const a of ASM) {
    if (a.pending && asmClock >= a.pending.at) {
      a.target = a.pending.value;
      a.pending = null;
    }
    if (a.pending) moving = true;
    if (calm) {
      a.x = a.target;
      a.v = 0;
    } else {
      for (let i = 0; i < 4; i++) {
        const h = dt / 4;
        a.v += (SPRING.stiffness * (a.target - a.x) - SPRING.damping * a.v) * h;
        a.x += a.v * h;
      }
      if (Math.abs(a.target - a.x) < 5e-4 && Math.abs(a.v) < 5e-4) {
        a.x = a.target;
        a.v = 0;
      } else moving = true;
    }
    const t = a.x ? translateAlong(P, a.move.map((m) => m * a.x)) : "";
    for (const el of a.els) t ? el.setAttribute("transform", t) : el.removeAttribute("transform");
  }
  return moving;
}
const apartShare = () => Math.max(...ASM.map((a) => Math.min(1, Math.abs(a.x))));
const specEls = Object.fromEntries([...document.querySelectorAll("[data-spec]")].map((el) => [el.dataset.spec, el]));

const fmt = (v, d = 1) => v.toLocaleString("es-ES", { minimumFractionDigits: d, maximumFractionDigits: d });
const pinAngle = (ciclo, c) => (((ciclo - c.fuego) % 360) + 360) % 360;
const along = (lift) => [0, D.sinB * lift, -D.cosB * lift];

// ---------- estado ----------
const SPEED = 120; // grados de cigüeñal por segundo: un ciclo de 720° en 6 s
let ciclo = D.cycle0;
let motor = "2.0";
const crank = { x: M.manivela("2.0"), v: 0 };
const vvtState = { x: 1, v: 0 };
let running = !still.matches;
let touring = !still.matches;
let tourClock = 0;
let frame = 0;
let last = 0;
let visible = false;
let resumeTimer = 0;
let drag = null;
let scrub = null;

function setMotor(next, { announce = true } = {}) {
  motor = next;
  const m = D.motores[motor];
  buttons.forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.motor === motor)));
  if (codeText) codeText.textContent = m.codigo;
  specEls.cilindrada && (specEls.cilindrada.textContent = `${m.cilindrada.toLocaleString("es-ES")} cm³`);
  specEls.medidas && (specEls.medidas.textContent = `${fmt(m.diametro)} × ${fmt(m.carrera)} mm`);
  specEls.compresion && (specEls.compresion.textContent = `${fmt(m.compresion)} : 1`);
  specEls.inyeccion && (specEls.inyeccion.textContent = m.inyeccion);
  specEls.potencia && (specEls.potencia.textContent = `${m.kw} kW (${m.cv} CV) a ${m.rpm} rpm`);
  specEls.par && (specEls.par.textContent = `${m.nm} Nm a ${m.nmRpm} rpm`);
  if (announce && live) live.textContent = `${m.nombre}, ${m.codigo}: carrera ${fmt(m.carrera)} mm, compresión ${fmt(m.compresion)} a 1.`;
  stage.setAttribute("aria-valuetext", `${m.nombre}`);
  kick();
}

// ---------- dibujo ----------
function draw() {
  const c = crank.x;
  const theta = ((ciclo % 360) + 360) % 360;
  let firing = null;
  for (const cyl of CYL) {
    const pa = pinAngle(ciclo, cyl);
    setSolid(`webA-${cyl.n}`, DYN.web(cyl.x - 16, cyl.x - 6, pa, c));
    setSolid(`rod-${cyl.n}`, DYN.rod(cyl.x, pa, c));
    setSolid(`webB-${cyl.n}`, DYN.web(cyl.x + 6, cyl.x + 16, pa, c));
    const crown = M.corona(pa, c);
    cyl.crown = crown;
    cyl.piston.setAttribute("transform", translateAlong(P, [0, 0, crown - D.deck]));
    const phi = M.fase(ciclo, cyl);
    cyl.phi = phi;
    const lit = phi < 180;
    if (lit) firing = cyl;
    if (cyl.pistonSolid) lit ? cyl.pistonSolid.setAttribute("data-lit", "") : cyl.pistonSolid.removeAttribute("data-lit");
    const lift = M.alzada(phi);
    const move = translateAlong(P, along(lift));
    cyl.valves.forEach((el) => el.setAttribute("transform", move));
    cyl.stems.forEach((el) => el.setAttribute("transform", move));
    const delta = lift / D.dValve;
    const nose = M.narizLeva(ciclo, cyl);
    cyl.xs.forEach((xv, i) => {
      const sp = DYN.spring(xv, D.sSeat, D.sRet - lift);
      cyl.springBack[i]?.setAttribute("d", sp.back);
      cyl.springFront[i]?.setAttribute("d", sp.front);
      const rk = DYN.rocker(xv, delta);
      setSolid(`rk-${cyl.n}-${xv}`, rk);
      cyl.rollers[i]?.setAttribute("transform", translateAlong(P, [0, rk.roller[0], rk.roller[1]]));
      setSolid(`lobe-${cyl.n}-${xv}`, DYN.lobe(xv, nose));
    });
    const burn = M.combustion(phi);
    const on = 1 - M.smooth(0, 0.25, apartShare());
    cyl.heat = burn.calor * on;
    cyl.front = burn.frente * on;
    cyl.burnt = burn.quemado;
    cyl.spray = (motor === "2.0" ? spray(phi) : 0) * on;
    cyl.mist = mist(phi) * on;
    if (cyl.gas) {
      const z0 = crown;
      const z1 = D.deck + D.roof;
      const pts = [[cyl.x - D.R, 0, z0], [cyl.x + D.R, 0, z0], [cyl.x + D.R, 0, z1], [cyl.x - D.R, 0, z1]];
      cyl.gas.setAttribute("d", pathOf(pts.map((p) => iso(p, P)), true));
      cyl.gas.style.opacity = (0.62 * cyl.heat).toFixed(3);
    }
    if (cyl.cav) cyl.cav.style.setProperty("--mh-heat", cyl.heat.toFixed(3));
  }
  if (damper) damper.setAttribute("transform", `rotate(${(-theta).toFixed(2)})`);
  if (vvt) {
    vvt.style.opacity = vvtState.x.toFixed(3);
    vvt.setAttribute("transform", translateAlong(P, [(1 - vvtState.x) * 10, 0, 0]));
  }
  const m = D.motores[motor];
  const busyParts = ASM.some((a) => a.pending || a.x !== a.target);
  const state = busyParts ? (apart ? "desmontando" : "montando") : apart ? "desmontado · 4 conjuntos" : `cil. ${firing ? firing.n : "–"} en expansión`;
  const text = `${m.clave} · cigüeñal ${String(Math.round(theta)).padStart(3, "\u2007")}° · ${state}`;
  if (readout && readout.textContent !== text) readout.textContent = text;
  drawGas();
}

// Inyección directa (2.0): un chorro corto al principio de la admisión y otro al final
// de la compresión (D-4S divide la inyección según la carga).
function spray(phi) {
  const a = M.smooth(372, 382, phi) * (1 - M.smooth(404, 430, phi));
  const b = 0.55 * M.smooth(600, 608, phi) * (1 - M.smooth(622, 640, phi));
  return Math.max(a, b);
}
// Inyección indirecta: la mezcla entra por la válvula de admisión mientras está abierta.
function mist(phi) {
  return M.smooth(370, 400, phi) * (1 - M.smooth(470, 560, phi));
}

// ---------- combustión en WebGL ----------
const FRAGMENT = `
uniform vec4 uCyl[4];
uniform vec4 uBurn[4];
uniform float uDeck;
uniform float uRoof;
uniform float uR;
uniform float uLight;
uniform float uDI;

float hitCyl(vec3 p0, vec3 V, float xc, out float ta, out float tb){
  // tramo del rayo dentro del cilindro (x-xc)^2 + y^2 < R^2
  float ox = p0.x - xc;
  float a = V.x*V.x + V.y*V.y;
  float b = 2.*(ox*V.x + p0.y*V.y);
  float c = ox*ox + p0.y*p0.y - uR*uR;
  float d = b*b - 4.*a*c;
  if (d <= 0.) { ta = 0.; tb = 0.; return 0.; }
  float s = sqrt(d);
  ta = (-b - s)/(2.*a);
  tb = (-b + s)/(2.*a);
  return 1.;
}

vec4 over(vec4 top, vec4 under){ return top + under*(1. - top.a); }

vec3 heatColour(float e){
  // rojo apagado → naranja → amarillo → casi blanco, en ese orden
  vec3 c = mix(vec3(.62,.16,.05), vec3(1.,.48,.12), smoothstep(.0,.42,e));
  c = mix(c, vec3(1.,.8,.3), smoothstep(.42,.78,e));
  return mix(c, vec3(1.,.96,.84), smoothstep(.8,1.,e));
}

vec4 inkFor(vec3 seen, float cover){
  vec3 absorbed = 1. - seen;
  float a = max(max(absorbed.r, max(absorbed.g, absorbed.b)), cover);
  return vec4(vec3(a) - absorbed, a);
}

void main(){
  vec2 vb = viewOf(gl_FragCoord.xy);
  vec3 V = towardViewer();
  vec3 p0 = rayOf(vb);
  float px = pixelOf();
  // punto donde el rayo atraviesa el plano de corte y = 0
  float t0 = -p0.y / V.y;
  vec3 q = p0 + t0*V;
  // las bocas de los cilindros no se solapan en el plano de corte: como mucho una por píxel
  vec4 cy = vec4(0.);
  vec4 bu = vec4(0.);
  float found = 0.;
  for (int i = 0; i < 4; i++) {
    if (abs(q.x - uCyl[i].x) < uR + 2.*px) { cy = uCyl[i]; bu = uBurn[i]; found = 1.; }
  }
  if (found < .5 || bu.x + bu.y + bu.z + bu.w < .002) { gl_FragColor = vec4(0.); return; }
  float xc = cy.x;
  float crown = cy.y;
  float inX = smoothstep(-.5*px, .6*px, uR - abs(q.x - xc) - .3);
  float inZ = smoothstep(-.5*px, .6*px, q.z - crown - .3) * smoothstep(-.5*px, .6*px, uDeck + uRoof - q.z - .15);
  float open = inX*inZ;
  float ta, tb;
  if (open < .001 || hitCyl(p0, V, xc, ta, tb) < .5) { gl_FragColor = vec4(0.); return; }
  // tramo dentro del gas: cilindro, por encima de la corona y por debajo del techo en caballete
  float tCrown = (crown - p0.z)/V.z;
  float kr = uRoof/uR;
  float tRoof = (uDeck + uRoof + kr*p0.y - p0.z)/(V.z - kr*V.y);
  float tStart = max(ta, tCrown);
  float tEnd = min(min(t0, tb), tRoof);
  float len = max(tEnd - tStart, 0.);
  if (len <= 0.) { gl_FragColor = vec4(0.); return; }
  const int N = 12;
  float dt = len/float(N);
  float jitter = hash12(gl_FragCoord.xy);
  vec3 S = vec3(xc, -1., uDeck + uRoof - 1.2);
  vec3 tip = vec3(xc, -uR + 1.5, uDeck + 1.5);
  vec3 dir = normalize(vec3(0., .55, -1.));
  float reach = mix(8., 34., bu.w);
  float acc = 0.;
  float acf = 0.;
  float acs = 0.;
  for (int j = 0; j < N; j++) {
    float t = tStart + (float(j) + jitter)*dt;
    vec3 p = p0 + t*V;
    float r = length(p - S);
    float rf = bu.x*46.;
    float n = noise3(vec3(p.xz*.2, uTime*1.1 + xc*.07)) + .5*noise3(vec3(p.zx*.43, uTime*1.7));
    float inside = 1. - smoothstep(rf - 3.2, rf + 3.2, r + 2.5*n);
    float wall = smoothstep(0., 3.5, uR - length(p.xy - vec2(xc, 0.)));
    acc += inside*(.7 + .45*n)*mix(.6, 1., wall);
    acf += exp(-pow((r + 2.5*n - rf)/2.2, 2.));
    if (bu.w > .002) {
      vec3 w = p - tip;
      float along = dot(w, dir);
      float rad = length(w - along*dir);
      float cone = smoothstep(0., 2., along)*(1. - smoothstep(reach*.7, reach, along))*(1. - smoothstep(.5 + along*.24, 1.2 + along*.34, rad));
      acs += cone*uDI*(.7 + .5*n) + smoothstep(uDeck - 26., uDeck + 4., p.z)*(1. - uDI)*.32*(.6 + .6*n);
    }
  }
  float norm = dt/30.;
  float glow = acc*norm*bu.z*open;
  float front = acf*norm*bu.y*open*1.6;
  float fuel = acs*norm*bu.w*open;
  vec3 col;
  vec4 ink = vec4(0.);
  float e = 1. - exp(-1.3*glow);
  float f = 1. - exp(-1.2*front);
  float m = 1. - exp(-1.4*fuel);
  if (uLight > .5) {
    vec4 fuelInk = vec4(vec3(.36,.46,.58)*m*.5, m*.5);
    float body = .9*smoothstep(.02, .8, e);
    vec3 seen = mix(vec3(1.), heatColour(e), body);
    vec4 heatInk = inkFor(seen, .85*smoothstep(.6, .95, e));
    heatInk *= smoothstep(0., .05, e);
    vec4 frontInk = vec4(vec3(.18,.4,1.)*f*.75, f*.75);
    ink = over(frontInk, over(heatInk, fuelInk));
  } else {
    col = heatColour(e)*e*1.15 + vec3(.3,.5,1.)*f*.9 + vec3(.55,.65,.78)*m*.3;
    col = tonemap(col, 1.25);
    float a = max(col.r, max(col.g, col.b));
    ink = vec4(col, a);
  }
  float nn = (hash12(gl_FragCoord.xy + fract(uTime*.61)*91.) + hash12(gl_FragCoord.yx*1.37 + fract(uTime*.37)*57.) - 1.)/255.;
  ink = max(ink + nn*smoothstep(0., 1.5/255., ink.a), 0.);
  ink.rgb = min(ink.rgb, vec3(ink.a));
  gl_FragColor = ink;
}`;

let layer = null;
try {
  layer = glLayer({
    canvas,
    fragment: FRAGMENT,
    view: [D.W, D.H],
    camera: D.camera,
    uniforms: ["uCyl", "uBurn", "uDI"],
    fixed: { uDeck: D.deck, uRoof: D.roof, uR: D.R, uLight: LIGHT },
  });
} catch (error) {
  console.error(error);
  layer = null;
}
if (layer) stage.setAttribute("data-gl", "");
const di = { x: 1, v: 0 };
let glClock = 0;
function drawGas() {
  if (!layer) return;
  const cyl = new Float32Array(16);
  const burn = new Float32Array(16);
  let any = 0;
  CYL.forEach((c, i) => {
    cyl.set([c.x, c.crown ?? 0, 0, 0], i * 4);
    burn.set([c.burnt ?? 0, c.front ?? 0, c.heat ?? 0, Math.max(c.spray ?? 0, c.mist ?? 0)], i * 4);
    any += (c.heat ?? 0) + (c.front ?? 0) + (c.spray ?? 0) + (c.mist ?? 0);
  });
  if (any < 0.002) return layer.clear();
  layer.draw({ uCyl: cyl, uBurn: burn, uDI: di.x }, still.matches ? 0.8 : glClock);
}

// ---------- bucle ----------
function tick(now) {
  const dt = last ? Math.min((now - last) / 1000, 1 / 30) : 1 / 60;
  last = now;
  const calm = still.matches;
  glClock += dt;
  if (touring) {
    tourClock += dt;
    const t = tourClock % 32;
    const want = t < 12 ? "2.0" : "1.8";
    if (want !== motor) setMotor(want, { announce: false });
    const wantApart = t >= 25 && t < 30.5;
    if (wantApart !== apart) setApart(wantApart);
  }
  if (scrub !== null) {
    const diff = scrub - ciclo;
    ciclo += calm ? diff : diff * (1 - Math.exp(-dt / 0.12));
    if (Math.abs(diff) < 0.05) ciclo = scrub;
  } else if (running) {
    ciclo += SPEED * dt;
  }
  ciclo = ((ciclo % 720) + 720) % 720;
  if (scrub !== null) scrub = ciclo + (((scrub - ciclo + 1080) % 720) - 360);
  const parts = stepAssemblies(dt, calm);
  const moving = parts | settle(crank, M.manivela(motor), dt, 0.45, calm) | settle(vvtState, motor === "2.0" ? 1 : 0, dt, 0.35, calm) | settle(di, motor === "2.0" ? 1 : 0, dt, 0.4, calm);
  draw();
  const busy = running || moving || (scrub !== null && Math.abs(scrub - ciclo) > 0.05);
  frame = visible && busy ? requestAnimationFrame(tick) : 0;
}
function kick() {
  if (!frame && visible) {
    last = 0;
    frame = requestAnimationFrame(tick);
  }
}
function holdTour() {
  touring = false;
  clearTimeout(resumeTimer);
  resumeTimer = setTimeout(() => {
    if (still.matches || drag) return;
    touring = true;
    running = true;
    scrub = null;
    kick();
  }, 6000);
}
new IntersectionObserver((entries) => {
  visible = entries[entries.length - 1].isIntersecting;
  if (visible) kick();
}, { rootMargin: "120px 0px" }).observe(stage);

// ---------- entrada ----------
apartButton?.addEventListener("click", () => {
  holdTour();
  setApart(!apart);
});
buttons.forEach((b) => b.addEventListener("click", () => {
  holdTour();
  setMotor(b.dataset.motor);
}));
stage.addEventListener("pointerdown", (event) => {
  drag = { x: event.clientX, from: ciclo };
  stage.setAttribute("data-drag", "");
  running = false;
  holdTour();
  try { stage.setPointerCapture(event.pointerId); } catch {}
});
stage.addEventListener("pointermove", (event) => {
  if (!drag) return;
  const box = stage.getBoundingClientRect();
  scrub = drag.from + ((event.clientX - drag.x) / box.width) * 720;
  kick();
});
const release = () => {
  if (!drag) return;
  drag = null;
  stage.removeAttribute("data-drag");
  holdTour();
};
stage.addEventListener("pointerup", release);
stage.addEventListener("pointercancel", release);
stage.addEventListener("keydown", (event) => {
  const step = event.shiftKey ? 90 : 10;
  if (event.key === "d" || event.key === "D") {
    holdTour();
    setApart(!apart);
  } else if (event.key === "1" || event.key === "2") {
    holdTour();
    setMotor(event.key === "1" ? "1.8" : "2.0");
  } else if (event.key === "ArrowRight" || event.key === "ArrowUp") {
    running = false;
    holdTour();
    scrub = (scrub ?? ciclo) + step;
    kick();
  } else if (event.key === "ArrowLeft" || event.key === "ArrowDown") {
    running = false;
    holdTour();
    scrub = (scrub ?? ciclo) - step;
    kick();
  } else if (event.key === " ") {
    running = !running;
    scrub = null;
    holdTour();
    if (live) live.textContent = running ? "En marcha" : "En pausa";
    kick();
  } else if (event.key === "Home") {
    running = false;
    holdTour();
    scrub = Math.round(ciclo / 720) * 720;
    kick();
  } else return;
  event.preventDefault();
});
stage.addEventListener("focus", () => {
  if (live && !live.textContent) live.textContent = `${D.motores[motor].nombre}.`;
});

if (still.matches) {
  ciclo = 20;
  running = false;
}
setMotor("2.0", { announce: false });
draw();
