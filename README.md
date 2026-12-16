# Doable

Task manager for Android with the simplicity of Google Tasks, built on top of your Obsidian vault. Your tasks live in plain `.md` files in the format of the [Obsidian Tasks plugin](https://github.com/obsidian-tasks-group/obsidian-tasks), so they look and work the same on your phone and in Obsidian on your computer.

> Roadmap and design notes: [PLAN.md](PLAN.md) (in Spanish).

- Quick add in natural language, in English and Spanish: "pay electricity tomorrow 9am !high #home"
- Today, Upcoming and Someday views, calendar, board and Eisenhower matrix
- Subtasks, repeats and reminders with actions in the notification
- Habits with streaks, Pomodoro focus timer, home screen widget, Quick Settings tile and Share target
- Reads tasks from the whole vault (daily notes, project notes) and writes only the line you change
- English and Spanish · light, dark and system theme · Material You · built for one-handed use

## Install

Download the latest APK from [Releases](../../releases). On first launch, pick your vault folder (the one Obsidian uses on your phone). Install the Tasks plugin in Obsidian to get the same dates, priorities and repeats on your computer.

Obsidian only syncs on Android while it is open: Doable shows how many changes are waiting and a button to open Obsidian.

## Develop

Requires JDK 21 and the Android SDK (Homebrew: `openjdk@21`, `android-commandlinetools`).

```bash
scripts/dev.sh          # debug build on the phone emulator or a connected device
scripts/dev.sh Tablet   # on the tablet emulator
scripts/build-apk.sh    # signed test APK in builds/
scripts/release.sh 0.1.0
```

---

## Español

Gestor de tareas para Android con la simplicidad de Google Tasks, sobre tu bóveda de Obsidian. Las tareas viven en archivos `.md` con el formato del plugin Tasks, así que se ven y se editan igual en el teléfono y en el PC. Captura rápida en lenguaje natural, vistas Hoy / Próximos / Algún día, calendario, tablero, matriz de Eisenhower y recordatorios. En inglés y español, con tema claro, oscuro o del sistema.

## License

GPL-3.0
