# Checklist Soporte IT

App Android nativa (Kotlin + Jetpack Compose + Material 3) para seguir, paso a paso y desde el
móvil, un árbol de descarte al atender incidencias informáticas (Windows en dominio AD,
Google Workspace, Chrome, Office). 100 % offline: no declara ningún permiso, tampoco INTERNET.

- Diseño de referencia: `docs/diseno/*.html` (Stitch). Paleta oscura copiada en `ui/tema/Color.kt`.
- Fuentes incluidas en `res/font`: Geist y Geist Mono (OFL, `docs/licencias/OFL-Geist.txt`). El diseño usa
  JetBrains Mono, pero solo se distribuye en TTF desde GitHub; Geist Mono es su sustituta.
- Contenido: `app/src/main/assets/manuales.json`. **Ahora mismo es provisional** (`"provisional": true`);
  la fuente de verdad será `docs/manuales.md` cuando esté disponible.

## Arquitectura

Un solo módulo `app`, MVVM con `ViewModel` + `StateFlow`, Navigation Compose con rutas tipadas
y dependencias inyectadas a mano (`ContenedorApp` en `ChecklistApp.kt`).

```
com.soporteit.checklist
├── contenido/   Kotlin puro: modelo del JSON, parser, validador y reglas de "paso siguiente"
├── dominio/     Kotlin puro: MotorRecorrido (navegación), GeneradorResumen (texto a compartir)
├── datos/       ManualRepository (lee assets), IncidenciaRepository (Room), PreferenciasRepository (DataStore)
│   └── db/      Entidades, DAO y base de datos Room
└── ui/          Pantallas Compose + ViewModels
    ├── inicio/      Incidencia en curso, manuales, registro reciente, selector de tema
    ├── incidencia/  Modo incidencia: un paso por pantalla
    ├── indice/      Todos los pasos con su estado; saltar a cualquiera
    ├── resumen/     Resumen final, cierre (resuelta/escalada) y Compartir
    ├── historial/   Incidencias cerradas, búsqueda y filtros
    ├── navegacion/  Rutas, NavHost y barra inferior
    ├── componentes/ Piezas reutilizables (chips, barra de progreso, tarjeta de comando…)
    └── tema/        Colores, tipografía y tema claro/oscuro
```

Ideas clave:

- **La base de datos es la única fuente de verdad del progreso.** Cada acción del técnico pasa por
  `IncidenciaRepository.aplicar(id) { estado, ahora -> MotorRecorrido.xxx(...) }`, que lee el estado,
  aplica la función pura y guarda solo lo que cambió, en una transacción. Las pantallas observan
  `observarSesion(id)`. Por eso, si se cierra la app, se retoma en el mismo paso.
- `MotorRecorrido` no tiene efectos: recibe un `EstadoRecorrido` (paso actual, pila para volver atrás,
  registros por paso) y devuelve otro. Es lo que cubren los tests de navegación.
- Las notas se editan en local y se guardan con un retardo de 600 ms; antes de cualquier movimiento
  y en `onCleared()` se guarda lo pendiente (en `ContenedorApp.ambitoApp`).
- Cada registro guarda una copia del título del paso, y cada incidencia el título del manual, para que
  el historial siga siendo legible aunque se edite el JSON.
- Solo hay una incidencia en curso a la vez; crear otra descarta la anterior (con confirmación).
- Todos los textos de interfaz están en `res/values/strings.xml` (también los del texto compartido,
  que se pasan a `GeneradorResumen` mediante `EtiquetasResumen`).

## Cómo añadir o editar pasos (`assets/manuales.json`)

```jsonc
{
  "version": 1,
  "provisional": false,                // true muestra un aviso en Inicio
  "manuales": [{
    "id": "detectar-errores",          // estable: lo usan las incidencias guardadas
    "titulo": "Detectar errores",
    "descripcion": "…",
    "icono": "terminal",               // "terminal" | "speed" | otro (icono genérico)
    "duracionEstimada": "~15 min",
    "pasos": [
      {
        "id": "varios-usuarios",       // único dentro del manual; "fin" está reservado
        "tipo": "decision",            // "accion" o "decision"
        "titulo": "¿Afecta a varios usuarios?",
        "categoria": "Alcance",        // opcional
        "detalle": ["Viñeta 1", "Viñeta 2"],
        "comandos": [{ "etiqueta": "Configuración IP", "texto": "ipconfig /all" }],   // opcional
        "opciones": [                  // solo en decisiones (mínimo 2)
          { "texto": "Sí", "siguientePasoId": "incidencia-general" },
          { "texto": "No", "siguientePasoId": "reiniciar-equipo" }
        ]
      },
      {
        "id": "incidencia-general",
        "tipo": "accion",              // se marca Descartado / Problema / Saltar
        "titulo": "Comprobar si es una incidencia general",
        "siguientePasoId": "fin"       // opcional; "fin" lleva al resumen
      }
    ]
  }]
}
```

Reglas de navegación:

- Acción sin `siguientePasoId` → siguiente paso de la lista; si es el último → resumen.
- `siguientePasoId: "fin"` (en acciones u opciones) → resumen.
- "Problema encontrado" pregunta si seguir o ir al resumen.
- Volver atrás deshace movimientos (pila); saltar desde el índice también se puede deshacer.

No cambies el `id` de un paso ya usado: las incidencias en curso guardan el id del paso actual
(si desaparece, la app lo detecta y ofrece abrir el índice).

**Validación:** cualquier compilación ejecuta antes la tarea `validarManuales` (en
`app/build.gradle.kts`), que falla si hay ids repetidos, `siguientePasoId` que apuntan a pasos
inexistentes, decisiones con menos de 2 opciones o acciones con opciones. El test
`ManualesJsonValidacionTest` hace lo mismo con el parser real y además comprueba que no haya pasos
inalcanzables. Para validar solo el JSON:

```bash
./gradlew validarManuales
```

## Compilar, probar e instalar

Requisitos: JDK 17 y Android SDK 35 (Android Studio los trae). La primera vez Gradle descarga las
dependencias de `google()` y `mavenCentral()`.

```bash
./gradlew testDebugUnitTest          # tests unitarios (parser, validación, navegación, resumen)
./gradlew assembleDebug              # APK en app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug               # instala en el móvil conectado por USB
```

Instalar en el móvil:

1. En el móvil: Ajustes → Información del teléfono → pulsar 7 veces "Número de compilación";
   después Ajustes → Opciones de desarrollador → activar "Depuración USB".
2. Conectar por USB y aceptar la huella del ordenador.
3. `./gradlew installDebug`, o en Android Studio pulsar ▶ Run con el dispositivo seleccionado.

Sin cable: copiar `app-debug.apk` al móvil y abrirlo (pedirá permitir instalar apps de origen
desconocido). El workflow `.github/workflows/android.yml` compila en cada push y deja el APK como
artefacto descargable en la pestaña Actions de GitHub.

APK de release (minificado, firmado con la clave de debug para instalar directamente):

```bash
./gradlew assembleRelease
```

## Tests

- `app/src/test/.../contenido/ManualParserTest.kt` — parseo del JSON y valores por defecto.
- `app/src/test/.../contenido/ValidadorManualTest.kt` — detección de errores del contenido.
- `app/src/test/.../contenido/ManualesJsonValidacionTest.kt` — valida el `manuales.json` real.
- `app/src/test/.../dominio/MotorRecorridoTest.kt` — bifurcaciones, fin, volver atrás, saltar, notas, progreso.
- `app/src/test/.../dominio/GeneradorResumenTest.kt` — texto plano compartido y formato de duración.

Las capas `contenido/` y `dominio/` no dependen de Android: sus tests son JUnit puro.

## Convenciones

- Código, nombres y comentarios en español, como el dominio.
- Nada de red: no añadir dependencias que requieran Internet ni el permiso INTERNET.
- Botones de al menos 48 dp (los de resultado, 56–60 dp) y acciones principales abajo, al alcance del pulgar.
- Si cambia el esquema de Room, sube `version` en `BaseDatos` y añade una migración (el esquema se
  exporta a `app/schemas/`).
