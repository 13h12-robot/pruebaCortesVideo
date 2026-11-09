// Geometría de las piezas que cambian de forma en cada fotograma (bielas, brazos del
// cigüeñal, levas, balancines y muelles). Se usa igual en Node, para la primera
// imagen, y en la página, para animar: recibe el kit por parámetro.
export function makeDyn({ G, k, M, P, D }) {
  const TAU = Math.PI * 2;
  const FX = (x0) => G.frameOf([x0, 0, 0], [1, 0, 0], [0, 1, 0], [0, 0, 1]);
  const at = (p) => k.iso(p, P);
  const circle = (cy, cz, r, n = 28) => Array.from({ length: n }, (_, i) => [cy + r * Math.cos((i / n) * TAU), cz + r * Math.sin((i / n) * TAU)]);
  const rot = ([y, z], [py, pz], a) => {
    const c = Math.cos(a);
    const s = Math.sin(a);
    return [py + (y - py) * c + (z - pz) * s, pz - (y - py) * s + (z - pz) * c];
  };
  const onCap = (x, pts, closed = false) => k.pathOf(pts.map(([y, z]) => at([x, y, z])), closed);
  const inset = (poly, by) => {
    const cy = poly.reduce((s, p) => s + p[0], 0) / poly.length;
    const cz = poly.reduce((s, p) => s + p[1], 0) / poly.length;
    return poly.map(([y, z]) => {
      const dy = y - cy;
      const dz = z - cz;
      const l = Math.hypot(dy, dz) || 1;
      return [y - (dy / l) * by, z - (dz / l) * by];
    });
  };

  // Brazo del cigüeñal con su contrapeso: envolvente convexa del apoyo, la posMunequilla
  // y un arco de contrapeso opuesto a la posMunequilla.
  function web(xa, xb, pinAngle, c) {
    const [py, pz] = M.posMunequilla(pinAngle, c);
    const a = (pinAngle * Math.PI) / 180;
    const arc = [];
    for (let i = 0; i <= 16; i++) {
      const t = a + Math.PI + ((i / 16 - 0.5) * 2 * D.cw.spread * Math.PI) / 180;
      arc.push([D.cw.r * Math.sin(t), D.cw.r * Math.cos(t)]);
    }
    const poly = G.hullOf([...circle(0, 0, D.cw.hub), ...circle(py, pz, D.cw.pin), ...arc]);
    const paths = G.prismOf(FX(xa), poly, 0, xb - xa, P);
    const face = xb;
    const holeA = [D.cw.r * 0.66 * Math.sin(a + Math.PI - 0.42), D.cw.r * 0.66 * Math.cos(a + Math.PI - 0.42)];
    const holeB = [D.cw.r * 0.66 * Math.sin(a + Math.PI + 0.42), D.cw.r * 0.66 * Math.cos(a + Math.PI + 0.42)];
    const inner = [onCap(face, circle(holeA[0], holeA[1], 2.2, 14), true), onCap(face, circle(holeB[0], holeB[1], 2.2, 14), true), onCap(face, circle(py, pz, 3.2, 14), true)].join("");
    return { ...paths, inner };
  }

  // Biela: envolvente de la cabeza (en la posMunequilla) y el pie (en el bulón), con el
  // alma en I marcada en la cara visible y la línea de la tapa de biela.
  function rod(x, pinAngle, c) {
    const [py, pz] = M.posMunequilla(pinAngle, c);
    const top = M.bulon(pinAngle, c);
    const big = circle(py, pz, D.rod.big, 36);
    const small = circle(0, top, D.rod.small, 24);
    const poly = G.hullOf([...big, ...small]);
    const x0 = x - D.rod.half;
    const x1 = x + D.rod.half;
    const paths = G.prismOf(FX(x0), poly, 0, x1 - x0, P);
    const dir = [0 - py, top - pz];
    const len = Math.hypot(dir[0], dir[1]);
    const u = [dir[0] / len, dir[1] / len];
    const n = [-u[1], u[0]];
    const web0 = [py + u[0] * (D.rod.big + 1.5), pz + u[1] * (D.rod.big + 1.5)];
    const web1 = [-u[0] * (D.rod.small + 1.2), top - u[1] * (D.rod.small + 1.2)];
    const w0 = D.rod.big * 0.42;
    const w1 = D.rod.small * 0.5;
    const channel = [
      [web0[0] + n[0] * w0, web0[1] + n[1] * w0],
      [web1[0] + n[0] * w1, web1[1] + n[1] * w1],
      [web1[0] - n[0] * w1, web1[1] - n[1] * w1],
      [web0[0] - n[0] * w0, web0[1] - n[1] * w0],
    ];
    const capA = [py + n[0] * D.rod.big, pz + n[1] * D.rod.big];
    const capB = [py - n[0] * D.rod.big, pz - n[1] * D.rod.big];
    const inner = [onCap(x1, channel, true), onCap(x1, [capA, capB]), onCap(x1, circle(py, pz, D.rod.big - 3.4, 32), true), onCap(x1, circle(0, top, D.rod.small - 2.4, 20), true)].join("");
    return { ...paths, inner };
  }

  // Leva de admisión: perfil real del modelo (círculo base + alzada), girado.
  function lobe(xv, nose) {
    const a0 = (nose * Math.PI) / 180;
    const poly = [];
    for (let i = 0; i < 72; i++) {
      const psi = (i / 72) * 360;
      const r = M.radioLeva(psi);
      const t = a0 + (psi * Math.PI) / 180;
      poly.push([D.cam.y + r * Math.sin(t), D.cam.z + r * Math.cos(t)]);
    }
    const x0 = xv - D.cam.half;
    const paths = G.prismOf(FX(x0), poly, 0, D.cam.half * 2, P);
    const ny = D.cam.y + (M.LEVA_BASE - 2.6) * Math.sin(a0);
    const nz = D.cam.z + (M.LEVA_BASE - 2.6) * Math.cos(a0);
    const inner = onCap(xv + D.cam.half, [[D.cam.y, D.cam.z], [ny, nz]]);
    return { ...paths, inner };
  }

  // Balancín de rodillo: gira sobre el taqué hidráulico; el rodillo va con él.
  function rocker(xv, delta) {
    const pv = D.rk.pivot;
    const shape = G.hullOf([...circle(pv[0], pv[1], D.rk.pivotR, 20), ...circle(D.rk.pad[0], D.rk.pad[1], D.rk.padR, 18), ...D.rk.belly]);
    const poly = shape.map((p) => rot(p, pv, delta));
    const x0 = xv - D.rk.half;
    const paths = G.prismOf(FX(x0), poly, 0, D.rk.half * 2, P);
    const axle = rot(D.rk.roller, pv, delta);
    const inner = [onCap(xv + D.rk.half, circle(axle[0], axle[1], 1.1, 12), true), onCap(xv + D.rk.half, circle(pv[0], pv[1], 1.4, 12), true)].join("");
    return { ...paths, inner, roller: [axle[0] - D.rk.roller[0], axle[1] - D.rk.roller[1]] };
  }

  // Muelle de válvula: hélice sobre el eje inclinado de la válvula, partida en mitad
  // trasera y delantera para pintarla alrededor del vástago.
  function spring(xv, s0, s1) {
    const a = D.valve.axis;
    const o = [xv, D.valve.head[0], D.valve.head[1]];
    const u = [1, 0, 0];
    const v = [0, a[2], -a[1]];
    const V = G.viewOf(P);
    const turns = D.spring.turns;
    const steps = turns * 28;
    const back = [];
    const front = [];
    let run = null;
    let runFront = null;
    for (let i = 0; i <= steps; i++) {
      const t = i / steps;
      const ang = t * turns * TAU + 0.6;
      const s = s0 + (s1 - s0) * t;
      const rad = [u[0] * Math.cos(ang) + v[0] * Math.sin(ang), u[1] * Math.cos(ang) + v[1] * Math.sin(ang), u[2] * Math.cos(ang) + v[2] * Math.sin(ang)];
      const p = [o[0] + a[0] * s + rad[0] * D.spring.r, o[1] + a[1] * s + rad[1] * D.spring.r, o[2] + a[2] * s + rad[2] * D.spring.r];
      const isFront = rad[0] * V[0] + rad[1] * V[1] + rad[2] * V[2] >= 0;
      if (run === null || isFront !== runFront) {
        if (run && run.length > 1) (runFront ? front : back).push(k.pathOf(run.map(at)));
        run = run ? [run[run.length - 1]] : [];
        runFront = isFront;
      }
      run.push(p);
    }
    if (run && run.length > 1) (runFront ? front : back).push(k.pathOf(run.map(at)));
    return { back: back.join(""), front: front.join("") };
  }

  return { web, rod, lobe, rocker, spring };
}
