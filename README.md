# Brain Dump Planner

An Android app for emptying your head before bed.

I built this for myself and I'm sharing it in case it helps you too.

## Why I made it

When I get into bed, my brain starts listing tomorrow's tasks: what to send, who to call, what not to forget. I keep going over the list because I'm afraid I'll lose it, and that keeps me awake.

My idea is simple. If I take five minutes before bed and write everything down, my brain no longer has to hold on to it, and I can fall asleep more easily. I can't promise it works for everyone. It's what I think will help, so I built an app around it. If you also lie awake thinking about tomorrow, you might like it.

This is how the app supports that habit:

1. At a time you choose (10 PM by default) it nudges you with **Plan tomorrow**.
2. You look at what is still open from today and decide, task by task, whether to move it to tomorrow, pick another date, or cancel it. Nothing moves unless you say so.
3. You write down everything for tomorrow. There is an optional five-minute timer if you want one.
4. The app says goodnight and counts the night toward your planning streak.

During the day it works as a normal planner, so everything lives in one place.

## Features

- **Calendar:** month, week and day views. Long-press an item in the month view and drag it to another day.
- **Tasks and reminders:** tasks are green, reminders are light blue. Add notes, a category, a priority and an alert time. Tap the circle to mark an item done.
- **Repeats:** daily, weekly (choose weekdays) or monthly, ending never, on a date, or after a number of times. Editing a repeating item asks whether the change applies to this one, this and following, or all.
- **Cancel or delete:** cancelling keeps an item in your history and can be undone. Deleting removes it for good.
- **Quick add:** type `call dentist tomorrow 10am` and the date and time fill in.
- **Notifications:** a nightly prompt plus alerts for timed items, with Mark done and Snooze buttons. They work with the app closed and with no network.
- **Search:** find items by title or note across all days.
- **History:** tasks finished per week, completion rate and your planning streak.
- **Categories:** create your own and pick their colors.
- **Themes:** ten color themes.
- **Backup:** export everything to a file and restore it later.
- **Private:** no account, no ads, no internet access. See [Privacy](#privacy).

## Install

1. Open the [Releases](../../releases) page and download `brain-dump-planner-v0.1.0.apk` (or the newest version) from the latest release.
2. Open the file on your phone. Android will ask you to allow installing apps from that source. Allow it for the app you opened the file from.
3. On first launch, allow notifications. Without that permission reminders and the nightly prompt cannot appear.

Requires Android 8.0 (API 26) or newer.

Because the app is not on the Play Store, Android may show a warning about an unknown app. The full source is in this repository, and you can build the APK yourself (below).

## Privacy

Everything you enter is stored on your phone, in the app's private storage. The app does not request internet permission, so it cannot send your data anywhere. The cost of that is that data is lost if you uninstall the app or clear its storage. Use **Settings, then Export backup** to keep a copy, and keep the file somewhere safe.

## Build from source

You need JDK 17 or newer and the Android SDK (installed with Android Studio).

```
cd android
gradlew.bat :domain:test          # business-rule tests, no SDK needed (use ./gradlew on macOS or Linux)
gradlew.bat :app:assembleDebug    # builds android/app/build/outputs/apk/debug/app-debug.apk
```

Or open the `android` folder in Android Studio and press Run. Create a file `android/local.properties` containing `sdk.dir=<path to your Android SDK>` if Android Studio does not do it for you.

## Project layout

```
android/
  domain/   Plain Kotlin rules and models. No Android dependency. Unit tested.
  app/      Android app: Compose screens, Room database, alarms, notifications.
design/     HTML mock-ups of the screens
docs/       Design document
```

Technology: Kotlin, Jetpack Compose (Material 3), Room, DataStore, AlarmManager. The design document in [docs/DESIGN.md](docs/DESIGN.md) explains the decisions, such as how repeating items are stored.

## Status

This is an early version that I built for my own use, so it has only the features I wanted. Ideas and bug reports are welcome.

- The business rules (repeats, carry-over, quick-add parsing, alerts, statistics, streaks, calendar math) have 63 unit tests.
- The screens, database, alarms, drag and drop, and backup compile and pass lint, but have not yet been tested on a real device. Expect rough edges and please [open an issue](../../issues) if you hit one.
- Not built: cloud sync, an iPhone version, home-screen widgets.

## License

[MIT](LICENSE)
