# Changelog

## [Unreleased]

## [1.0.1] - 2026-12-28

- Undo also works after completing and postponing. The note goes back to exactly how it was, even if the task repeats and the next one had already been created.
- Notifications, their buttons and the widget use the language picked in Doable, even if the phone uses another.
- `@note` now picks the destination note in quick capture, as the help said; before, only `>note` worked.
- With a physical keyboard, Enter saves the task instead of splitting it into two lines.
- Rows show how often a task repeats (“Every 3 days”).
- The calendar starts the week according to your language and region.
- The + button no longer covers the board, the search field or the Browse menu.
- Settings shows how long the last vault read took and warns if battery saving delayed a reminder.

## [1.0.0] - 2026-12-16

- Connect your Obsidian vault: Doable reads every checkbox (except excluded folders) and writes changes back to the same line, in the Tasks plugin format, so your computer sees the same thing.
- Today (overdue, today and done today) and Upcoming (a day-by-day agenda); swipe right to complete and left to postpone.
- Natural-language quick capture in English and Spanish: “buy bread tomorrow 10am !high #home”, repeats like “every monday” and an @note destination; what is understood shows as chips you can dismiss. New tasks go to 00_Inbox/Tareas.md.
- Detail sheet to edit title, status, priority, dates, reminder, repeat and subtasks, move to another note, delete with undo and open the note in Obsidian.
- Repeating tasks create the next one on the line above when completed, just like Tasks.
- Reminders with ⏰ in the line, at the exact time, with Done, Snooze and Tomorrow in the notification; optional daily summary.
- Browse: search, Someday, month calendar, board by status, priority, tag or note, Eisenhower matrix, notes, tags, habits with streaks and completed.
- Pomodoro on a task, with a countdown in the notification.
- A notice for changes not uploaded yet with a button to open Obsidian, and conflict protection: if the note changed elsewhere, nothing is overwritten.
- Today widget with checkboxes, Quick Settings tile, app icon shortcut and “Share” from other apps to capture anytime.
- Settings for the vault (inbox note, excluded folders, ignored notes), tasks, reminders, appearance, language, dominant hand and start tab.

