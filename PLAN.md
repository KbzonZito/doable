# Doable: hoja de ruta

> Estado: **1.0 publicada** (2026-12-16); lo que sigue está en "Después de la 1.0" y "Rediseño: Talonario" · Creado: 2026-12-15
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

## Después de la 1.0

Lo que salió de usar la 1.0 y de mirar tu bóveda el 2026-12-16:

- Fuera de las listas de lectura tienes **unas 50 tareas abiertas, todas sin fecha**. Son listas de pasos dentro de notas de proyecto, muchas escritas como `**Paso.** explicación` y con viñetas de detalle debajo.
- Por eso hoy Hoy y Próximos salen vacíos, todo cae en Algún día, y los títulos muestran los `**` tal cual.
- **Conclusión:** antes que funciones nuevas, la app tiene que ser buena con **proyectos y listas de pasos**, y ayudarte a **elegir qué hacer hoy** entre tareas sin fecha.

Las fases siguen la numeración del plan. La 10 (Pro) y la 11 (Play) siguen pendientes y se reubican al final.

### Fases

| Fase | Contenido | Nivel | Estado |
| --- | --- | --- | --- |
| 12 | **Uso real y arreglos de la 1.0**: probar en el S24 con tu bóveda; medir el escaneo y si One UI retrasa alarmas (plan B: excluir de la optimización de batería); textos de la notificación en el idioma de la app; el + no debe tapar la última tarea; repetición visible en la fila ("cada día", no solo el ícono); deshacer también al completar y al posponer; primer día de la semana según el idioma | 🟡 | |
| 13 | **Markdown en las tareas**: negrita, cursiva, `código`, enlaces y `[[wikilinks]]` dibujados en la fila y el detalle (el texto del archivo no cambia); el detalle muestra las viñetas y párrafos que cuelgan de la tarea como "notas" de solo lectura; tocar un wikilink abre esa nota en Obsidian o en Markdown Visor (elegible) | 🟠 | |
| 14 | **Proyectos**: vista que agrupa por carpeta de proyecto (`10_Projects/NN_…`, `20_Areas/…`) con barra de progreso hechas/total y la próxima tarea pendiente; cada nota es una lista ordenada como en el archivo, con sus secciones (`##`) como encabezados; agregar una tarea al final de una sección; reordenar arrastrando (mueve la línea dentro de la nota) | 🟠 | |
| 15 | **Planificar el día**: botón "Planificar hoy" que muestra atrasadas, lo que vence pronto y sugerencias de Algún día/proyectos, y con un toque les pone ⏳ hoy (programada, no vencida); "Mi día" se vacía solo al día siguiente; revisión semanal guiada (proyectos sin próxima tarea, tareas viejas sin tocar, atrasadas); 🛫 fecha de inicio que oculta la tarea hasta ese día | 🟠 | |
| 16 | **Nota diaria**: opción para que la captura vaya a la nota diaria (`00_Inbox/DD-MMM-YYYY.md`, tu formato de Daily notes) en vez del Inbox, creándola con tu plantilla de Templater si no existe (solo variables simples de fecha); vista "Hoy en tu nota diaria" | 🟡 | |
| 17 | **Vistas guardadas con la sintaxis de Tasks**: leer los bloques de consulta `tasks` de tus notas y mostrarlos como vistas (subconjunto: `not done`, `due/scheduled before/after/on`, `tag includes`, `path includes`, `priority is`, `sort by`, `group by`, `limit`); crear vistas desde la app que también funcionen en Obsidian (la app escribe el bloque en una nota "Vistas"); filtros rápidos en búsqueda (etiqueta, nota, prioridad, con o sin fecha) | 🟠 | |
| 18 | **Más formas de capturar**: dictado por voz en la hoja de captura (`RecognizerIntent`, sin permiso `INTERNET` en la app); autocompletar `#etiqueta` y `@nota` mientras escribes; "Compartir" de un enlace guarda el título y la URL; plantillas de listas (p. ej. "Viaje", "Compras") que insertan varias tareas o una nota nueva; desmarcar todas las casillas de una lista reutilizable (maleta, compras) | 🟡 | |
| 19 | **Dependencias y recordatorios avanzados**: elegir "bloqueada por…" desde el detalle (escribe 🆔/⛔ como Tasks) y ocultar las bloqueadas de Hoy; varios recordatorios por tarea (p. ej. el día antes); recordatorio que insiste cada X minutos hasta marcarla; recordatorio relativo a la fecha ("1 h antes") | 🟠 | |
| 20 | **Tablet, widgets y reloj**: diseño de dos paneles en la Tab S9 (lista + detalle) y atajos de teclado; widget Próximos, widget de una nota o etiqueta, widget de hábitos y botón 1×1 de captura, con configuración al agregarlos; notificaciones y acciones en el Galaxy Watch (ya llegan; revisar que Hecha funcione) | 🟡 | |
| 21 | **Seguridad e historia**: registro local de cada escritura (nota, línea antes/después, hora) con una pantalla "Historial" para revertir; respaldo/exportación de ajustes; leer los ajustes del plugin Tasks (`data.json`: filtro global, estados personalizados, fecha de hecho) para comportarse igual que en el PC | 🟠 | |
| 22 | **Personalización pendiente del plan original**: qué hace cada deslizamiento, pestañas y orden de la barra, formato 12/24 h, opciones de posponer, selección múltiple con acciones de lote en la barra inferior, arrastrar en tablero y matriz | 🟡 | |
| 23 | **Estadísticas**: completadas por día/semana (con el historial de ✅), rachas, proyectos que avanzan o están quietos; todo calculado de los archivos, sin guardar datos aparte | 🟢 | |
| 10 | **Pro y propinas** (ver candidatas abajo) | 🟠 | Más adelante |
| 11 | **Publicación en Play** | 🟡 | Más adelante |

El orden entre estas fases y las del rediseño (24–30) está en "Rediseño: Talonario → Orden y versiones".

### 🔬 Por verificar

- **Fase 12**: si `lastModified` de SAF cambia de forma fiable cuando Obsidian Sync escribe en el S24; cuánto tarda el escaneo con la bóveda real.
- **Fase 13**: que dibujar Markdown no confunda la búsqueda ni el parser (se busca en el texto limpio).
- **Fase 16**: qué variables usa tu plantilla de Templater; si usa código de Templater más allá de fechas, la app crea la nota diaria vacía en vez de imitar la plantilla.
- **Fase 17**: qué parte de la sintaxis de consultas de Tasks se usa en la práctica; lo no soportado se muestra como "esta vista solo funciona en Obsidian" en vez de inventar un resultado.
- **Fase 18**: que el dictado funcione sin conexión en el S24 (reconocimiento en el dispositivo de Samsung o Google).
- **Fase 21**: si el historial de escrituras crece demasiado; se limitaría a 30 días o a N entradas.

### Candidatas a Pro (Fase 10)

La base (leer, capturar, completar, recordatorios, Hoy/Próximos) queda siempre gratis. Candidatas: vistas guardadas (17), estadísticas (23), widgets extra (20), recordatorios avanzados (19), temas adicionales.

### Ideas sueltas (sin fase aún)

- Recordatorios por lugar ("al llegar a casa"): necesita permiso de ubicación en segundo plano; choca con la idea de una app mínima.
- Bloques de tiempo en el calendario del teléfono (leer `CalendarContract` para ver huecos libres al planificar el día).
- Importación única desde Google Tasks o Todoist (ya estaba en "Pendiente de decidir").
- Panel lateral Edge de Samsung (su SDK está abandonado; probablemente no vale la pena).

## Rediseño: Talonario (Fases 24–30)

Planeado el 2026-12-28. Bookloft es una biblioteca con su cinta de marcapáginas; Inkvault es papel y tinta. Doable todavía no es nada en particular: usa el tema de fábrica de Material. Dirección propuesta, **por confirmar con las maquetas de la Fase 24**: **Talonario**.

**La idea**: cada tarea es un ticket con su talón, como las comandas de una cocina o los números de una fila. El talón es de color y lleva la casilla; una línea perforada lo separa del resto. **Completar es cortar el ticket.** Los tickets de un mismo proyecto vienen pegados en una tira, y cada proyecto es un talonario de otro color.

**Por qué calza con esta app**

- El gesto ya existe: deslizar a la derecha completa. Con el corte, el gesto y el dibujo dicen lo mismo.
- Tus tareas son listas de pasos dentro de proyectos. La tira muestra que van juntas y el color dice de qué proyecto son, sin leer el nombre de la nota en cada fila.
- No se confunde con las otras dos: nada de papel crema, letra con serifa, tinta ni trazos a mano. Es una herramienta de mostrador: colores planos, números grandes y movimientos secos.

### Qué se ve genérico hoy

| Hoy | Problema |
| --- | --- |
| Colores del fondo de pantalla, activados de fábrica | La app no tiene color propio: cambia con el fondo y se ve igual que cualquier otra |
| Letra y formas de fábrica de Material | Nada la distingue de Capturas ni de las pantallas del sistema |
| Todas las filas son la misma tarjeta gris redondeada | Un paso de proyecto, un hábito y algo atrasado pesan lo mismo |
| Prioridad solo por el color del borde de la casilla | No se entiende sin ver colores, y sobre fondo claro la media queda en 1.8:1 y la alta en 2.4:1 (el mínimo es 3:1) |
| Completar no tiene un momento propio | La fila vuelve a su lugar y la lista se actualiza. El tachado que se desliza, el + que se vuelve hoja y la transición al detalle estaban en el plan original y no se hicieron |
| Explorar es un menú de 9 entradas iguales | Lo que más usarías (proyectos) queda al mismo nivel que Completadas |

### Reglas que no cambian

- **El rediseño no toca tus notas.** Colores, talones y números son solo de la app; en el `.md` no se escribe nada nuevo.
- **No se pierde ninguna función** de la 1.0. "Dónde queda cada cosa" es la lista de control.
- Inglés y español, claro, oscuro y sistema, colores del fondo de pantalla como opción, una mano, y sin permisos nuevos.
- Material 3 sigue debajo (diálogos, campos, accesibilidad), con los colores, formas y letra de Talonario.
- **Una sola cosa llamativa: el corte.** Todo lo demás es plano y callado. Sin sombras de papel, texturas ni manchas.

### Sistema visual

| Pieza | Día: mostrador | Noche: turno de noche |
| --- | --- | --- |
| Fondo | `#DCE5EE` | `#0E1626` |
| Ticket | `#FFFFFF` | `#1A2438` |
| Texto | `#14213A` | `#E8EDF7` |
| Texto secundario | `#4C5B75` | `#A3B0C8` |
| Marca (botones, pestaña activa) | `#1F6B4A` | `#7FD3A8` |
| Sello (atrasada, borrar) | `#B3261E` | `#FF9C8F` |

Talones, uno por proyecto:

| Talón | Día | Noche |
| --- | --- | --- |
| Amarillo | `#F5C93A` | `#C79A14` |
| Rosa | `#F29AB0` | `#C96A84` |
| Celeste | `#86BFEA` | `#5090C0` |
| Verde | `#8CCB9B` | `#4F9C68` |
| Naranja | `#F5A05C` | `#C9742F` |
| Lila | `#BBA5EA` | `#8D74C4` |

- **Contraste** (calculado): textos, marca y sello dan 5.1:1 o más sobre el fondo y sobre el ticket. Lo que va encima del talón (casilla, números) es siempre oscuro: 7.4:1 o más de día y 4.7:1 o más de noche. El color del talón es una ayuda: el nombre del proyecto siempre está también escrito.
- **Letra: Archivo** (OFL-1.1). Es variable en peso y en **ancho**, así que una sola familia da toda la voz: ancha y pesada en títulos y números grandes, normal en las tareas, angosta en fechas y datos. Pesa 659 KB completa; el APK de hoy, 5.4 MB, así que se recorta a latín.
- **Forma**: esquinas de 6 dp, línea perforada entre talón y ticket, y una muesca en cada extremo de la perforación. Las tareas seguidas de una misma nota se pegan en una tira, sin espacio entre ellas.
- **Prioridad por marcas, no por color**: una, dos o tres barras cortas en el talón (media, alta, máxima); baja y mínima, un punto. Se entiende sin ver colores.
- **Atrasada**: la fecha va en rojo sello, con la palabra. No se tiñe toda la fila.
- **Íconos propios** para la barra y las acciones, de trazo recto y del mismo peso.

### Los momentos

| Momento | Cómo se ve |
| --- | --- |
| Completar (deslizando) | La perforación se abre siguiendo el dedo y el ticket se suelta con un "tac" de vibración. La tira se cierra |
| Completar (tocando la casilla) | El talón se marca y el corte corre solo, en menos de 350 ms |
| Capturar | El + se abre como un ticket en blanco. Fecha, hora, prioridad y proyecto se imprimen en él mientras escribes, y el talón toma el color del proyecto. Al guardar, el ticket va a su día |
| Posponer | Un fechador, como los sellos de oficina: los números del día giran hasta la fecha nueva |
| Hechas hoy | Un montón de talones de colores al final de Hoy. Tocarlo muestra la lista |
| Terminar todo lo de hoy | "Cierre del día": un recibo corto con lo que hiciste, por proyecto. Se puede compartir como imagen |
| Pomodoro | Una tira que se consume minuto a minuto, en vez del anillo |

Con las animaciones del sistema apagadas, todo cambia sin movimiento. Deshacer vuelve a pegar el ticket.

### Voz

Frases cortas, de alguien que trabaja al lado tuyo. Sin signos de exclamación ni felicitaciones por cada tarea. Los botones dicen lo que hacen, y se llaman igual en todas partes. "Ticket" y "talonario" son la forma, no vocabulario: en la app se sigue diciendo **tarea** y **proyecto**.

| Lugar | Hoy | Propuesto (ES) | Propuesto (EN) |
| --- | --- | --- | --- |
| Hoy, sin nada con fecha | "Nada atrasado y nada para hoy." | "Nada con fecha para hoy. Tienes 12 pasos esperando en 4 proyectos." + **Planificar hoy** | "Nothing dated for today. 12 steps are waiting in 4 projects." + **Plan today** |
| Todo hecho | "Todo listo por hoy" | "Listo por hoy. 7 tareas hechas." + **Ver el cierre** | "Done for today. 7 tasks finished." + **See the recap** |
| Conflicto | "La nota cambió" | "Esta tarea cambió en otro lado. No se tocó nada." | "This task changed somewhere else. Nothing was touched." |

### Dónde queda cada cosa

| Hoy | En Talonario |
| --- | --- |
| Pestañas Hoy · Próximos · Explorar · Ajustes | **Hoy · Próximos · Proyectos · Explorar**. Proyectos es la vista de la Fase 14 |
| Ajustes | Última fila de Explorar. Dentro, la bóveda pasa a tener pantalla propia: hoy queda arriba del todo, lejos del pulgar |
| Buscar (entrada de Explorar) | Campo fijo abajo en Explorar, con las vistas encima |
| Tablero, matriz, calendario | Explorar → Vistas, con una miniatura de cada una en vez de ícono y descripción |
| Notas, Etiquetas, Algún día, Hábitos, Completadas | Explorar → Listas, con su cantidad |
| Botón + de 96 dp | Uno más chico, unido a la barra del lado de tu mano, que no tapa la lista |
| Color de acento (6) y colores del fondo | Conjuntos de color; "Del sistema" es uno más |

### Fases

| Fase | Contenido | Nivel | Estado |
| --- | --- | --- | --- |
| 24 | **Maquetas**: Hoy, Proyectos, captura y detalle, de día y de noche, con tareas parecidas a las tuyas. Incluye una prueba en movimiento del corte | 🟠 | |
| 25 | **Base**: colores, letra, formas, íconos y resortes en el tema; ajustes nuevos y paso desde los actuales | 🟠 | |
| 26 | **El ticket**: fila nueva, tiras, corte, prioridad por marcas y el montón de hechas | 🟠 | |
| 27 | **Barra y pantallas**: pestañas nuevas, Explorar, Hoy y Próximos | 🟠 | |
| 28 | **Captura, detalle y fechador** | 🟠 | |
| 29 | **Estilo y bienvenida**: conjuntos de color, color por proyecto, primera apertura guiada | 🟡 | |
| 30 | **Fuera de la app y cierre**: ícono, arranque, widget, Pomodoro, cierre del día, accesibilidad, fluidez y documentación | 🟠 | |

**Fase 24 — Maquetas (🟠)**
- Se comparan con la app de hoy lado a lado, y con una alternativa por si Talonario no convence (ver "Pendiente de decidir").
- Hay que resolver ahí: si el talón va a la izquierda, donde se espera una casilla, o del lado de tu pulgar; y si una lista de 50 tareas se ve ordenada o recargada.
- **Hechas el 2026-12-28**, en el lienzo privado "Doable: maquetas de Talonario" (claude.ai): Hoy, Hoy sin fechas, Proyectos, captura y detalle, con el corte funcionando; noche; talón a la derecha; 50 tareas en compacta; la 1.0 y las dos alternativas. Falta elegir.
- Lo que mostraron:
  - Con el talón a la derecha el corte sale hacia la izquierda, que hoy es el gesto de posponer: habría que invertir los dos gestos. Con el talón a la izquierda quedan como están.
  - En compacta el talón necesita 56 dp; con 48 las marcas de prioridad pisan la casilla.
  - En Proyectos, el grosor del talonario indica cuántas tareas quedan: una hoja por cada tres, hasta cuatro.
  - El detalle se ajusta a su contenido y se apoya abajo, para que los pasos queden cerca del pulgar.
- **Listo cuando**: elegiste dirección y las maquetas quedan como referencia.

**Fase 25 — Base (🟠)**
- `ui/theme/`: `Palette.kt`, `Type.kt`, `Shapes.kt`, `Motion.kt` e `Icons.kt`. El esquema de Material se arma con estos colores; MaterialKolor sale del proyecto.
- Paso desde la 1.0: el acento elegido va al conjunto más cercano. Quien nunca tocó el color empieza en Talonario; quien activó a mano los colores del fondo los conserva.
- **Listo cuando**: un test comprueba el contraste de todas las combinaciones y otro que los ajustes de la 1.0 pasan bien.

**Fase 26 — El ticket (🟠)**
- `TaskRow` se rehace. El corte se dibuja en la fase de dibujo, sin volver a medir la lista en cada cuadro.
- El corte sigue al dedo y se puede arrepentir a mitad de camino. La línea se escribe al soltar, no antes.
- Si la escritura falla o hay conflicto, el ticket vuelve a su lugar.
- **Listo cuando**: funciona con 1, 50 y 600 tareas, en densidad cómoda y compacta, y con letra al 200 %.

**Fase 27 — Barra y pantallas (🟠)**
- Encabezado de Hoy con el número del día en grande y los talones que faltan. Al desplazar se achica, para no gastar un quinto de la pantalla.
- Próximos con el día en el margen y sus tickets al lado.
- **Listo cuando**: está todo lo de "Dónde queda cada cosa" y se llega con los mismos toques o menos.

**Fase 28 — Captura, detalle y fechador (🟠)**
- Accesos a fecha, prioridad, etiqueta y proyecto en la hoja de captura (estaban en el plan original y faltan).
- El detalle es el mismo ticket, agrandado con transición compartida. Primero lo que más se cambia (fecha, prioridad); inicio, programada y repetición, plegadas si están vacías.
- **Listo cuando**: cada campo de hoy sigue ahí y editar una fecha toma los mismos toques o menos.

**Fase 29 — Estilo y bienvenida (🟡)**
- Conjuntos: Mostrador (de fábrica), Copia carbón (blanco, amarillo y rosa), Una tinta (un solo color para todos los talones) y Del sistema.
- El color de cada proyecto se asigna solo y se cambia manteniéndolo pulsado. Se guarda en la app.
- Bienvenida en 3 pasos: qué hace, elegir la bóveda, y qué carpetas leer mostrando cuántas tareas trae cada una (así las listas de lectura no aparecen de sorpresa).

**Fase 30 — Fuera de la app y cierre (🟠)**
- Ícono: un ticket verde con el check recortado, y versión monocromática. El verde de hoy se mantiene para que lo reconozcas.
- Widget con los mismos tickets, arranque, atajo y mosaico.
- TalkBack: completar, posponer y abrir como acciones de cada fila; contraste y letra al 200 % en todos los conjuntos.
- Fluidez en el S24 y la Tab S9: menos del 1 % de cuadros tarde a 120 Hz al desplazar y al cortar.
- README con capturas y CHANGELOG en inglés y español.

### Orden y versiones

Las pantallas nuevas (13, 14 y 15) conviene hacerlas ya con el diseño definitivo, para no pintarlas dos veces.

| Versión | Fases | Qué trae |
| --- | --- | --- |
| 1.0.1 | 12 | Arreglos de la 1.0 y prueba en el S24 |
| 1.1.0 | 24, 25, 26, 13, 27, 14 | Aspecto nuevo, Markdown en las tareas y Proyectos |
| 1.2.0 | 28, 29, 15, 30 | Captura y detalle nuevos, estilo, planificar el día y cierre |
| 1.3.0 en adelante | 17, 21 y el resto | Vistas guardadas, historial y lo demás |

El trabajo va en la rama `talonario`. "Doable Dev" se instala junto a la 1.0, conectada a una carpeta de prueba. Cada fase termina con un APK de prueba.

## Riesgos

| Riesgo | Mitigación |
| --- | --- |
| La app rompe o desordena una nota | Solo se edita la línea tocada y verificada; tests de ida y vuelta byte a byte; nunca se reescribe un archivo entero; borrar una tarea tiene deshacer |
| Conflictos al editar la misma tarea en el PC y el teléfono antes de sincronizar | Verificación de la línea antes de escribir; hoja de conflicto; nunca sobrescribir a ciegas |
| El teléfono y el PC calculan distinta la próxima repetición | Pruebas de paridad contra el plugin Tasks en Node |
| Recordatorios que no llegan (batería de One UI, tareas del PC sin sincronizar) | Alarmas exactas, plan B de batería, aviso de "Obsidian sin abrir hace X horas" si lo pides |
| Ruido de checkboxes que no son tareas | Carpetas excluidas por defecto (listas de libros), ignorar nota desde la app |
| Tareas duplicadas | Detectar copias en conflicto de Obsidian Sync |
| El rediseño recarga la lista o cansa con el uso | Maquetas con listas largas antes de programar; una sola animación llamativa y de menos de 350 ms; conjunto "Una tinta" y densidad compacta |
| Cambios del formato del plugin Tasks | Lector tolerante; lo desconocido se conserva; tests con archivos reales |

## Pendiente de decidir

- **Importar desde otra app**: si hoy tienes tareas en Google Tasks, Todoist u otra, una importación única a `00_Inbox/Tareas.md` (se agregaría como fase opcional).
- **Qué es Pro** (Fase 10): ver candidatas en "Después de la 1.0".
- **Visor para los wikilinks** (Fase 13): abrir en Obsidian, en Markdown Visor, o dejarlo elegible en Ajustes.
- **Planificar hoy** (Fase 15): ¿usa ⏳ programada (se ve en el PC) o una marca solo de la app? Recomendado ⏳, para que el PC muestre lo mismo.
- **Dirección del rediseño** (Fase 24). Recomendado: Talonario. Alternativas:
  - **Tablero de salidas**: Próximos como los paneles de un aeropuerto, con fechas que giran. Muy llamativo, pero depende de que las tareas tengan fecha, y las tuyas no tienen.
  - **Resaltador**: solo texto grande, y completar pasa un marcador encima. Es la más limpia, pero queda cerca de Inkvault.
- **Lado del talón** (Fase 24): a la izquierda o del lado de tu mano dominante. Recomendado: izquierda, porque conserva los gestos de la 1.0.
- **Nombre del conjunto de fábrica y de los demás** (Fase 29).
