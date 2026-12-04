# Scheduler - Design Document

Status: v2, native Android. Mock-ups: `design/all-screens.html` (open in a browser).

## 1. Purpose

A personal planner for one user. The core habit: spend five minutes each night writing tomorrow's tasks so the mind can rest. Everything else supports that habit.

## 2. Platform and storage (decided)

Native Android app in Kotlin with Jetpack Compose. No server and no hosting: all data lives on the phone.

| Concern | Choice | Why |
|---|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3 | Google's current standard for Android. |
| Entries, categories, repeat rules, planning nights | Room (SQLite) in the app's private storage | Needs queries for search, date ranges and stats. Survives restarts, reboots and updates. |
| Settings | Jetpack DataStore | Small key-value data. |
| Alerts | AlarmManager exact alarms, rebuilt after reboot | Fire with the app closed and no network. |
| Backup | JSON export and import through the system file picker | The only protection against uninstalling the app or losing the phone. |

In-memory storage was rejected because it loses all data when the app closes. Data is deleted only if the app is uninstalled or its storage is cleared, so export a backup before doing either.

An earlier React and Spring Boot prototype was removed. The Android app does not need a server.
## 3. Navigation

Phone: bottom bar with Calendar, Tonight, Search, Stats, Settings.
Wide screens (840 dp and up, such as tablets): left rail with the same five items and a two-pane calendar.

## 4. Screens

| # | Screen | Purpose | Notes |
|---|---|---|---|
| 1 | Month | Overview, chips per day | Drag a chip to another day. Search icon in the bar. |
| 2 | Week | Seven days in a list (phone) or columns (laptop) | Week strip on top. |
| 3 | Day | One day's entries with progress | Notes preview, category dot, repeat marker, completion circle. Cancelled items listed separately with Restore. |
| 4 | Add (quick add) | Create an entry | One text line parsed live into title, date and time. Manual fields below. |
| 5 | Edit entry | Change any field, delete | Same form as Add. |
| 6 | Repeat picker + scope dialog | Daily, weekly (weekdays), monthly. End: never, on date, after N. | Editing or deleting a repeating entry asks: this one, this and following, or all. |
| 7 | Tonight step 1 | Review today's unfinished tasks | Per task: move to tomorrow, pick date, or cancel. Bulk "move all to tomorrow". Nothing moves without the user's choice. |
| 8 | Tonight step 2 | Brain dump | Optional 5-minute timer and quick-add list defaulting to tomorrow. |
| 9 | Tonight step 3 | All set | Tomorrow summary, good-night message, streak. |
| 10 | Search | Find entries across all days | Matches title and notes. Filters: type, category, status. |
| 11 | History / stats | Weekly completions, completion rate, planning streak, per-category counts | Week, Month, Year ranges. |
| 12 | Settings | Week start, theme, nightly reminder, alerts, categories, export | |
| 13 | Themes | Pick one of 10 | See section 6. |
| 14 | Categories | Add, rename, delete, choose color | |
| 15 | Notifications | Nightly prompt and reminder alerts | Actions: Start planning, Snooze, Mark done. |

## 5. Behavior rules

- **Completion:** tapping the circle toggles done. Done items move to a Done section.
- **Cancel vs delete:** cancel marks a task as no longer needed. It stays in history and stats, and can be restored. Delete removes it permanently.
- **Carry over:** only on user action in Tonight step 1. The nightly notification can open this step but never moves anything itself.
- **Repeating entries:** stored as one rule plus per-occurrence overrides (completed, moved, cancelled), so completing today's gym does not complete every gym.
- **Reminder alerts:** reminders fire at their time. Default alert offset is set in Settings and can be changed per entry. Tasks with a time can also alert.
- **Quick-add parsing:** recognises today, tomorrow, weekday names, dates like "15 may", and times like "10am" or "18:30". The parsed result is always shown and editable before saving.
- **Drag and drop:** moves one entry to another day, keeping its time. Repeating entries ask for scope.
- **Planning streak:** a night counts when the user finishes Tonight step 3, or adds at least one entry for tomorrow after 6 PM.

## 6. Themes

Ten themes, each defining background, surface and accent: Charcoal (default), Midnight, Forest, Plum, Ocean, Sunset, Rose, Slate, Mocha, Paper (light).
Task green and reminder blue are fixed in every theme so their meaning never changes.

Open question: "10 images for themes" is read here as 10 color themes. If you meant photo or illustrated backgrounds, say so. Images need a licensing source and a readability overlay, and would change this design.

## 7. Data model (target)

```
Entry
  id, type (TASK | REMINDER), title, notes, date, time (optional)
  priority (LOW | NORMAL | HIGH), categoryId (optional)
  status (OPEN | DONE | CANCELLED), completedAt, cancelledAt
  alertOffsetMinutes (optional), recurrenceId (optional)
Recurrence
  id, frequency (DAILY | WEEKLY | MONTHLY), interval, weekdays, endDate | count
Occurrence override
  recurrenceId, originalDate, status | movedToDate | edited fields
Category
  id, name, color
Settings
  weekStart, themeId, nightlyReminderEnabled, nightlyReminderTime, defaultAlertOffset
PlanningNight
  date, completedAt     (drives the streak)
```

Migration from today's schema: add `notes`, `category_id`, `status` (replacing `completed`), `alert_offset_minutes`, `recurrence_id`, plus the new tables.

## 8. Technical approach

Modules (`android/`):
- `domain`: plain Kotlin with no Android dependency. Models, repository interfaces and all rules (repeat expansion, carry over, quick-add parsing, alert planning, stats, streak). Fully unit tested.
- `app`: Android code. Room database and repositories, DataStore settings, alarms and notifications, Compose screens.

Layers inside `app`: `ui` (screens and ViewModels), then `domain` use cases, then `data` (Room, DataStore). Dependencies are wired by hand in `AppContainer`.

Key decisions:
- **Repeating entries** are stored once as a template plus a rule. Per-day state (done, cancelled, skipped) is stored as an override, so completing today's Gym does not complete every Gym. Editing "this one" detaches that day into a normal entry. "This and following" ends the old series the day before and starts a new one.
- **Alerts:** `AlertPlanner` computes the next 30 days of alerts and the next nightly prompt. `AlarmScheduler` registers them, and re-registers whenever entries or settings change, and after reboot, app update or time change. Notification buttons: Mark done, Snooze, Start planning.
- **Permissions:** notifications (asked at first launch on Android 13+) and exact alarms (granted at install on Android 13+; on Android 12 the app falls back to inexact alarms if not allowed).
- **Cancel vs delete:** cancel keeps the entry in history and stats and can be restored. Delete is permanent.
- **Minimum Android version:** 8.0 (API 26).

## 9. Implementation status

| Feature | Status |
|---|---|
| Month, week and day views, add, edit, complete, cancel, delete | Built |
| Drag and drop between days | Built, needs on-device testing |
| Repeating entries with this / following / all scope | Built, unit tested |
| Notes, categories with colors, priority | Built |
| Tonight flow with explicit carry over, brain-dump timer, planning streak | Built |
| Nightly reminder and per-entry alerts | Built, needs on-device testing |
| Search with filters | Built |
| History and stats | Built |
| Settings: week start, theme (10), nightly time, alerts, categories | Built |
| Backup export and restore | Built, needs on-device testing |
| Quick-add text parsing | Built, unit tested |

Not built: login (not needed while data is only on the phone), cloud sync, iPhone version, home-screen widget.

## 10. Open questions

1. Themes are color themes. Say if you meant photo backgrounds.
2. The nightly reminder defaults to 10:00 PM. Change it in Settings.