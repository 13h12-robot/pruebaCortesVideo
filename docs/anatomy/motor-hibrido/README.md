# Motor híbrido de 4 cilindros (figura Anatomy)

Figura interactiva en SVG isométrico + WebGL: un motor de gasolina de cuatro cilindros de
híbrido, cortado por el plano de los cilindros, en un banco de pruebas. Cambia entre el
**1.8 Hybrid (2ZR-FXE)** y el **2.0 Hybrid Dynamic Force (M20A-FXS)**.

- `motor-hibrido.html` (tema claro) y `motor-hibrido-oscuro.html`: páginas autónomas, se abren
  directamente en el navegador.
- `model.mjs`: fichas técnicas, cinemática del cigüeñal, distribución (Atkinson) y combustión.
- `dyn.mjs`: piezas que cambian de forma en cada fotograma (bielas, brazos, levas, balancines, muelles).
- `build.mjs`: geometría estática y montaje de la página. `live.js`: animación, interacción y shader.

Controles: arrastrar para girar el cigüeñal, flechas (Mayús = 90°), Espacio pausa, `1` / `2` cambia
de motor.

Regenerar (necesita la skill `anatomy`, por defecto en `~/.claude/skills/anatomy`, o `ANATOMY_DIR`):

```bash
node build.mjs          # claro
node build.mjs --dark   # oscuro
```
