# Doable: hoja de ruta

> Estado: **1.0 publicada** (2026-12-16) · Creado: 2026-12-15
> Gestor de tareas para Android con la simplicidad de Google Tasks y lo mejor de Todoist, TickTick y Things: captura rápida en lenguaje natural ("pagar luz mañana 9am !alta #casa"), vistas Hoy / Próximos / Algún día, calendario, Kanban y matriz de Eisenhower, y recordatorios con acciones en la notificación. **La fuente de verdad son los `.md` de tu bóveda de Obsidian**, en el formato del plugin Tasks, así que las tareas se ven y se editan igual en el PC.

Niveles de pensamiento (esfuerzo sugerido para Claude):
🟢 mecánico (bajo) · 🟡 decisiones locales (medio) · 🟠 diseño con consecuencias (alto) · 🔴 difícil de revertir (máximo + modo plan)

## Decisiones tomadas

| Tema | Decisión |
| --- | --- |
| Plataforma | Android nativo: Kotlin, Jetpack Compose y Material 3 (Expressive). Mismo catálogo de versiones que Pizarra. |
| Dispositivos objetivo | S24 Ultra (S Pen) como principal; diseño adaptable para la Tab S9. minSdk 31 (Android 12), target y compile 36. |
| Fuente de verdad | Los archivos `.md` de la bóveda. El índice vive **en memoria con una caché JSON** (`index.json`): se puede borrar y reconstruir leyendo la bóveda sin perder nada. Se descartó Room: con ~120 notas no hace falta una base de datos, y así no hay esquema que migrar. |
| Formato | El del plugin **Tasks** de Obsidian (`- [ ] Pagar luz 📅 2026-12-11 ⏫ 🔁 every month`). Lo que la app no entiende de una línea se conserva tal cual. |
| Qué es una tarea | Todo checkbox de la bóveda, **menos las carpetas excluidas** (configurable). Por defecto se excluyen `30_Resourses` (ahí están las ~590 casillas de las listas de libros), `40_Archive`, `Excalidraw`, `Extras`, `.obsidian` y `.trash`. Además, desde la app se puede ignorar una nota concreta. |
| Tareas nuevas | Van a **`00_Inbox/Tareas.md`** (se crea si no existe; la ruta se puede cambiar). Encaja con tu PARA: capturas en el Inbox y luego las mueves a un proyecto desde Obsidian o desde la app. |
| Hora del recordatorio | **En la línea**, con el formato del plugin Reminder: `⏰ 2026-12-16 09:00`. La hora viaja con la tarea, se ve en el PC y no se pierde al reinstalar. Tasks ignora ese emoji sin romper nada. |
| Núcleo compartido | Se crea **`obsidian-bridge`** extrayendo el módulo `core` de Markdown Visor (ya trae decodificación con BOM/CRLF, cambio de checkbox con verificación de la línea, rutas SAF y resolución de wikilinks, todo con tests). Aquí se le agrega el formato Tasks. Detalle en "Núcleo compartido". |
| Bóveda | La app pide la carpeta de la bóveda una vez (SAF, `ACTION_OPEN_DOCUMENT_TREE` + permiso persistente), igual que Markdown Visor, Pizarra y Capturas. |
| Modelo | Igual que Bookloft: repo público GPL-3.0 (cuenta KbzonZito), APK firmado en GitHub Releases por tags, gratis + Pro/propinas, Play más adelante. |
| Firma | La misma clave de Bookloft: `~/.config/biblioteca/release.p12`, alias `biblioteca`, contraseña en `signing.env`. Se reutiliza `setup-signing.sh` con el repo nuevo. Versión en `version.properties` y `versionCode = mayor·10000 + menor·100 + parche`, como Markdown Visor. |
| Nombre | **Doable**. Repo `KbzonZito/doable`. |
| appId | `dev.martinvergara.tareas`, fijo aunque cambie el nombre visible. |
| Idiomas | Inglés (por defecto) y español. Idioma por app (Android 13+) y selector en Ajustes. La captura rápida entiende ambos idiomas. |
| Tema | Claro, oscuro y "seguir al sistema". Color dinámico (Material You) o un color semilla a elección. |
| Pruebas | Emuladores del Mac ("Telefono" y "Tablet") con una bóveda de prueba cargada por `adb`, luego APK local en el S24. Commits locales → tú confirmas → push/release. |

## El formato en el archivo

Una tarea completa, tal como la escribe la app (y como la escribiría Tasks en el PC):

```markdown
- [ ] Pagar luz #casa ⏰ 2026-12-16 09:00 ⏫ 🔁 every month ➕ 2026-12-15 📅 2026-12-16
    - [ ] Revisar la boleta
    - [x] Descargar el PDF ✅ 2026-12-15
```

| Campo | Emoji | Notas |
| --- | --- | --- |
| Prioridad | 🔺 máxima · ⏫ alta · 🔼 media · 🔽 baja · ⏬ mínima | Sin emoji = normal. `!alta`, `!1` o `!high` en la captura rápida. |
| Vence | 📅 `YYYY-MM-DD` | |
| Programada (cuándo empezar a hacerla) | ⏳ | "Hoy" muestra también lo programado para hoy o antes. |
| Inicio (no mostrar antes de) | 🛫 | Oculta la tarea hasta esa fecha. |
| Creada / hecha / cancelada | ➕ / ✅ / ❌ | La app escribe ➕ al crear y ✅ al completar (opción en Ajustes, como en Tasks). |
| Repetición | 🔁 `every …` | **Siempre en inglés**, porque Tasks solo entiende inglés: "cada lunes" se escribe `every week on Monday`, "cada 3 días después de completarla" se escribe `every 3 days when done`. La app lo muestra traducido. |
| Recordatorio | ⏰ `YYYY-MM-DD HH:mm` | Formato del plugin Reminder. Va **justo después de la descripción**: Tasks lee sus campos desde el final de la línea y un ⏰ al final le ocultaría las fechas. |
| Dependencias | 🆔 / ⛔ | Se leen y se respetan ("bloqueada"); crearlas desde la app queda para más adelante. |
| Estado | `[ ]` `[x]` `[/]` `[-]` | En curso (`/`) y cancelada (`-`), como Tasks. Otros caracteres se muestran pero no se tocan. |
| Etiquetas | `#casa`, `#trabajo/proyecto` | En cualquier parte de la descripción. |
| Subtareas | checkboxes con sangría bajo otra | La madre muestra el progreso (2/5). |

Reglas de escritura:

1. **Solo se reescribe la línea tocada**, nunca el archivo entero. Antes de guardar, se vuelve a leer el archivo y se comprueba que la línea sigue igual (lo que ya hace `TaskToggle` en el Visor). Si se movió, se busca el texto exacto en el archivo: si aparece una sola vez se edita ahí; si no, hay conflicto (ver "Sincronización").
2. Al completar una tarea que se repite, se escribe la siguiente repetición **en la línea de arriba**, igual que Tasks por defecto, y la completada queda como historial con su ✅.
3. Los campos nuevos se agregan al final en el orden de Tasks. Un `^id-de-bloque` al final de la línea sigue al final. La sangría, el tipo de viñeta (`-`, `*`, `1.`), las tareas dentro de callouts (`> - [ ]`) y los finales de línea (CRLF) se conservan.
4. Si la línea no cambia de contenido, el archivo no se toca (prueba de ida y vuelta en los tests).

El plugin **Tasks** ya está instalado en el Obsidian del PC (2026-12-15). Opcional: **Reminder**, para ver los ⏰ también allí. La app no necesita ninguno.

## Núcleo compartido: `obsidian-bridge`

Markdown Visor ya tiene un módulo `core` en Kotlin puro (JVM, tests sin SDK de Android) con `TextDecoder`, `TaskToggle`, `StoragePaths` y `LinkResolver`. Es exactamente la base que pedía la idea original.

- **Repo propio** `KbzonZito/obsidian-bridge` (GPL-3.0), Kotlin/JVM puro, con su CI de tests.
- Cada app lo incluye como **submódulo de git + `includeBuild`** de Gradle: se puede cambiar el núcleo y la app en el mismo commit de trabajo, sin publicar versiones, y el CI hace `checkout` con `submodules: true`.
- Paquete nuevo `dev.martinvergara.obsidian`.
- Qué agrega esta app: modelo `Task`, lector y escritor del formato Tasks, cálculo de la próxima repetición (el subconjunto de `every …` que usa Tasks) y edición genérica de líneas con verificación.
- Markdown Visor, Pizarra y Capturas lo adoptan después (para el Visor es un cambio aparte, no bloquea esta app).

## Cómo funciona

```
Bóveda (SAF)
   │  escaneo incremental: lastModified por archivo
   │  (al abrir la app, al volver a ella, cada 15 min con WorkManager, antes de escribir)
   ▼
obsidian-bridge: decodificar → encontrar checkboxes → leer campos Tasks
   │
   ▼
Índice en memoria + caché JSON ── búsqueda sin tildes en memoria
   │
   ├──▶ Vistas (Hoy, Próximos, Algún día, calendario, Kanban, Eisenhower)
   ├──▶ Recordatorios: AlarmManager con cada ⏰ futuro (+ resumen diario)
   └──▶ Widget y mosaico de Ajustes rápidos

Cambio en la app ──▶ editar UNA línea (verificada) ──▶ archivo ──▶ Obsidian Sync la sube al abrir Obsidian
```

### Claves técnicas

1. **Escaneo con SAF.** Tu bóveda tiene 118 notas en 190 carpetas, así que un escaneo completo con `DocumentsContract` (una consulta por carpeta) debería tardar poco. Solo se vuelven a leer los archivos cuyo `lastModified` o tamaño cambió. `FileObserver` no sirve con URIs de SAF; por eso se usa el escaneo al abrir/volver y el periódico. 🔬 Medir en el S24. Plan B, solo en la versión de GitHub: el acceso "todos los archivos" (`MANAGE_EXTERNAL_STORAGE`) habilita `FileObserver` en tiempo real, pero Play lo restringe, igual que se anotó en el Visor.
2. **Identidad de una tarea.** Las tareas no llevan ID en el archivo (para no ensuciar las notas). En el índice se identifican por nota + número de línea + hash del texto, y al reescanear se reubican por texto cuando una línea se movió. Al editar manda la verificación de la línea, no el índice.
3. **Captura rápida en lenguaje natural**, con un parser propio en ES/EN y tests. Reconoce:
   - fechas: "hoy", "mañana", "pasado mañana", "el viernes", "15 dic", "en 3 días", "próxima semana", "tomorrow", "next fri";
   - horas: "9am", "a las 9", "21:30", "en la tarde" (hora configurable);
   - prioridad: `!alta`, `!1`, `!!`;
   - etiquetas: `#casa`;
   - repetición: "cada lunes", "cada 3 días después de completarla", "todos los meses el 15", "every weekday";
   - nota de destino: `>Proyecto` (opcional).

   Lo reconocido se resalta en vivo como chips mientras escribes (al estilo Todoist), y tocar un chip lo descarta si se equivocó. Si hay hora, se escribe 📅 con ese día y ⏰ con la hora.
4. **Recordatorios.** Los calcula la app, no Obsidian. `AlarmManager.setExactAndAllowWhileIdle` con el permiso `SCHEDULE_EXACT_ALARM` (en Android 14 hay que pedirlo; sin él se usa una alarma no exacta, con aviso). Se reprograman al arrancar el teléfono, al cambiar la hora o la zona horaria y tras cada escaneo que cambie algún ⏰. La notificación trae **✔️ Hecha** y **⏰ Posponer** (15 min / 1 h / mañana; las opciones se configuran). Ambas escriben en el archivo desde segundo plano: Posponer cambia el ⏰ de la línea, así el PC también lo ve. Opcional: un **resumen diario** a la hora que elijas ("Hoy: 5 tareas, 1 vencida") para las tareas con 📅 y sin ⏰.
5. **Repetición.** Se implementa el subconjunto de reglas `every …` que Tasks genera (días, semanas con días concretos, meses por día o por "segundo martes", años, `when done`). Se prueba contra el propio plugin Tasks ejecutado en Node, como Pizarra hace con rough.js, para que el PC y el teléfono calculen la misma próxima fecha.
6. **Matriz de Eisenhower.** Urgente = vence en ≤ N días (2 por defecto); importante = prioridad alta o máxima. Ambos umbrales se configuran. Arrastrar entre cuadrantes cambia la fecha o la prioridad en la línea.
7. **Kanban.** Columnas por estado (`[ ]` / `[/]` / `[x]`), por prioridad, por etiqueta o por nota. Arrastrar cambia el campo correspondiente en la línea.

## Sincronización con Obsidian

- ⚠️ **Obsidian Sync no tiene API pública** y en Android **solo sincroniza con Obsidian abierto**. La app escribe en la carpeta de la bóveda y los cambios suben cuando abres Obsidian. Lo mismo al revés: una tarea creada en el PC llega al teléfono (y su recordatorio se programa) solo después de abrir Obsidian en el teléfono.
- Mitigación: un aviso discreto abajo, "3 cambios sin subir", con un botón **Abrir Obsidian** (`obsidian://open?vault=…`) que sincroniza y vuelve. El aviso se apaga cuando el escaneo ve que Obsidian ya tocó los archivos. 🔬 Medir en la práctica cuánto molesta antes de buscar algo más complejo.
- **Conflictos**: si una línea cambió desde que la app la leyó (y su texto ya no aparece una sola vez en el archivo), no se escribe. Se muestra una hoja inferior con "en el archivo" vs. "tu cambio" para elegir una o reintentar. Nunca se sobrescribe a ciegas.
- Si Obsidian Sync crea una copia por conflicto (`Nota (conflicted copy).md`), sus tareas aparecerían duplicadas: el escaneo detecta esos nombres y avisa en vez de indexarlas.

### Permisos

| Permiso | Para qué | Si se niega |
| --- | --- | --- |
| SAF (carpeta de la bóveda) | Leer y escribir las tareas | La app no sirve. Pantalla de bienvenida que explica por qué y cómo elegir la bóveda de Obsidian. |
| `POST_NOTIFICATIONS` | Recordatorios con acciones | Las tareas siguen funcionando, sin avisos. |
| `SCHEDULE_EXACT_ALARM` | Avisar a la hora exacta | Avisos con unos minutos de retraso posible, con un aviso en Ajustes. |
| `RECEIVE_BOOT_COMPLETED` | Reprogramar al reiniciar | No se pide al usuario. |

Sin permiso `INTERNET`: nada sale del teléfono.

## Arquitectura

```
obsidian-bridge/   (submódulo, Kotlin puro) texto, rutas SAF, wikilinks, edición de líneas verificada,
                   formato Tasks (leer/escribir), repetición
core/              (Kotlin puro, de esta app) captura rápida ES/EN, reglas de vistas (Hoy, Eisenhower…), filtros
app/
  ui/              Compose: Hoy, Próximos, Algún día, calendario, Kanban, Eisenhower, detalle, captura, ajustes, tema, i18n
  vault/           SAF, escaneo incremental, índice en memoria + caché JSON, escritura verificada, conflictos, deshacer
  reminders/       AlarmManager, notificaciones y sus acciones, arranque y cambio de hora
  widget/          Glance (Hoy con casillas + agregar)
  quickadd/        mosaico de Ajustes rápidos, "Compartir" y atajo del ícono
  ui/focus/        Pomodoro
```

## Diseño (tus preferencias)

- **Una mano.** Barra de navegación inferior: **Hoy · Próximos · Explorar · Ajustes** ("Explorar" agrupa Algún día, calendario, Kanban, Eisenhower, notas y etiquetas; el orden y lo que va en la barra se personaliza). Botón **+** grande abajo, en el lado de tu mano dominante. Arriba solo el título.
- **Captura rápida.** El + abre una hoja inferior con el teclado: campo de texto con chips en vivo y, debajo, accesos a fecha, prioridad, etiqueta y nota. Enter guarda y deja la hoja abierta para la siguiente tarea; deslizar hacia abajo la cierra.
- **Lista.** Deslizar a la derecha completa (con vibración y una animación corta del check); a la izquierda pospone (hoja con "mañana", "fin de semana", "próxima semana", fecha). Mantener pulsado y arrastrar selecciona varias, y la barra inferior pasa a mostrar acciones de lote.
- **Detalle.** Hoja inferior expandible, no pantalla nueva: título, campos, subtareas, la nota de origen y un botón "Abrir en Obsidian" que salta a esa nota.
- **Animaciones con sentido.** La tarea completada se tacha y se desliza fuera; el + se transforma en la hoja de captura; transición compartida de la tarea a su detalle; resortes en hojas; "atrás predictivo"; cambios de vista con movimiento según la dirección de la barra.
- **Personalizable.** Tema y color, densidad de la lista (cómoda/compacta), mano dominante, pestañas de la barra, vista de inicio, qué hace cada deslizamiento, umbrales de Eisenhower, opciones de posponer, carpetas excluidas, ruta del Inbox, primer día de la semana, formato 12/24 h.

## Fases

| Fase | Contenido | Nivel | Estado |
| --- | --- | --- | --- |
| 0 | **Base**: proyecto Gradle (Kotlin, Compose, M3, catálogo de versiones de Pizarra), tema claro/oscuro/sistema + color dinámico, i18n EN/ES, navegación con barra inferior (pantallas vacías), firma con la clave de Bookloft, repo en GitHub, CI (tests + APK firmado + release por tags), scripts `apk` / `release`, CHANGELOG ES/EN, licencia | 🟡 | ✅ |
| 1 | ✅ **obsidian-bridge**: extraer `core` del Visor a su repo con historial, submódulo + `includeBuild`, modelo `Task`, lector/escritor del formato Tasks con tests de ida y vuelta (líneas no tocadas quedan idénticas byte a byte), edición de línea verificada, cálculo de repeticiones con pruebas de paridad contra el plugin Tasks en Node | 🔴 | ✅ (sin las pruebas en Node: el orden y la regla de la línea de arriba se verificaron contra Tasks 8.7.0 instalado) |
| 2 | **Índice y primera lista**: elegir bóveda, escaneo incremental con carpetas excluidas, índice en memoria + caché JSON (en vez de Room), lista Hoy + Todas, completar/descompletar escribiendo la línea (✅, repetición en la línea de arriba), abrir la nota en Obsidian | 🔴 | ✅ |
| 3 | **Captura y edición**: parser de lenguaje natural ES/EN con tests, hoja de captura con chips en vivo, tareas nuevas en `00_Inbox/Tareas.md`, hoja de detalle para editar todos los campos, subtareas, mover a otra nota, borrar (quita la línea, con deshacer) | 🟠 | ✅ |
| 4 | **Recordatorios**: ⏰ en la línea, `AlarmManager` y permisos, notificación con Hecha/Posponer escribiendo en el archivo, resumen diario, reprogramar al arrancar o cambiar la hora y tras cada escaneo | 🟠 | ✅ |
| 5 | **Vistas**: Próximos (agenda por día), Algún día, calendario mensual, Kanban, Eisenhower, por nota y por etiqueta, completadas, búsqueda (sin tildes) con filtros | 🟠 | ✅ (Kanban y matriz se cambian con pulsación larga, aún sin arrastrar) |
| 6 | **Sincronización y conflictos**: escaneo periódico, aviso "cambios sin subir" + Abrir Obsidian, hoja de conflicto, detección de copias en conflicto de Obsidian Sync; medir en el uso real | 🟠 | ✅ (falta medir en el uso real) |
| 7 | **Widget, mosaico y S Pen**: widget Glance (Hoy con checkboxes + agregar), mosaico de Ajustes rápidos que abre la captura encima de cualquier app, captura escrita a mano (ver 🔬) | 🟡 | ✅ widget, mosaico, Compartir y atajo; a mano usa el "S Pen a texto" de Samsung |
| 8 | **Pulido y personalización**: una mano y mano dominante, densidad, animaciones, atrás predictivo, vibración, estados vacíos, primera apertura guiada, diseño para la Tab S9, accesibilidad (TalkBack, contraste, tamaños de toque) | 🟡 | ✅ en parte (falta selección múltiple y revisión con TalkBack) |
| 9 | **Opcionales**: Pomodoro sobre una tarea (temporizador en notificación) y hábitos (tareas que se repiten con `#hábito`; la racha se calcula con el historial de ✅ que deja cada repetición) | 🟡 | ✅ |
| 10 | **Pro y propinas**: como Bookloft (Ko-fi en la versión de GitHub, Play Billing después); definir qué es Pro | 🟠 | Más adelante |
| 11 | **Publicación en Play**: ficha "sin recopilación de datos"; justificar `SCHEDULE_EXACT_ALARM` | 🟡 | Más adelante |

Cada fase termina con un APK de prueba instalable y una entrada en el CHANGELOG. Las fases 1 y 2 se hacen en modo plan: la 1 fija cómo se escriben tus notas y la 2 fija el esquema de datos y es la primera que escribe en la bóveda.

### 🔬 Por verificar al llegar a cada fase

- **Fase 1**: que la regla de Tasks "nueva repetición en la línea de arriba" siga siendo la opción por defecto en la versión actual del plugin, y el orden exacto en que escribe los campos.
- **Fase 2**: tiempo del escaneo completo por SAF en el S24 con tu bóveda real; si `lastModified` de SAF cambia de forma fiable cuando Obsidian Sync escribe.
- **Fase 4**: que One UI no retrase ni mate las alarmas exactas (Samsung es agresivo con la batería). Plan B: pedir excluir la app de la optimización de batería.
- **Fase 6**: cuánto molesta en la práctica que Obsidian solo sincronice abierto.
- **Fase 7**: el S24 Ultra ya convierte la escritura del S Pen en texto en cualquier campo ("S Pen a texto" del teclado Samsung). Si alcanza, la captura a mano es solo un botón que abre ese modo. Si no, ML Kit Digital Ink Recognition, que **descarga** sus modelos y chocaría con no tener `INTERNET`.

## Riesgos

| Riesgo | Mitigación |
| --- | --- |
| La app rompe o desordena una nota | Solo se edita la línea tocada y verificada; tests de ida y vuelta byte a byte; nunca se reescribe un archivo entero; borrar una tarea tiene deshacer |
| Conflictos al editar la misma tarea en el PC y el teléfono antes de sincronizar | Verificación de la línea antes de escribir; hoja de conflicto; nunca sobrescribir a ciegas |
| El teléfono y el PC calculan distinta la próxima repetición | Pruebas de paridad contra el plugin Tasks en Node |
| Recordatorios que no llegan (batería de One UI, tareas del PC sin sincronizar) | Alarmas exactas, plan B de batería, aviso de "Obsidian sin abrir hace X horas" si lo pides |
| Ruido de checkboxes que no son tareas | Carpetas excluidas por defecto (listas de libros), ignorar nota desde la app |
| Tareas duplicadas | Detectar copias en conflicto de Obsidian Sync |
| Cambios del formato del plugin Tasks | Lector tolerante; lo desconocido se conserva; tests con archivos reales |

## Pendiente de decidir

- **Importar desde otra app**: si hoy tienes tareas en Google Tasks, Todoist u otra, una importación única a `00_Inbox/Tareas.md` (se agregaría como fase opcional).
- **Qué es Pro** (Fase 10).
