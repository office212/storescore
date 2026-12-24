# StoreScore on a computer

`:desktop` is StoreScore as an ordinary program for Windows, macOS and Linux: a window, an icon beside the clock, installers. It is the same StoreScore as on Android: the same engine, the same recorded instruments, and the same screens, compiled from the same files.

## What differs from the phone

| On a phone | On a computer |
|---|---|
| Foreground service, notification, widget | The icon beside the clock: play, next, open, quit, and "stop trying" while music cannot be made. Closing the window while music plays, while it is tried again after a failure, or while a day program waits for its hour, only hides it |
| Boot receiver and exact alarms | "Start together with the computer" in the settings; the program then waits without a window and opens the shop's day itself |
| Battery exemption | While music plays, or is tried again after a failure, the computer is asked not to fall asleep. A closed laptop does anyway |
| Audio focus and phone calls | None: programs on a computer do not tell each other when they speak |
| Headphones pulled out, speaker lost | It keeps trying until there is an output again, and says so in the window meanwhile |
| Share sheet | "Show in folder"; files are in `Music/StoreScore` |
| Swiping between proposals | The mouse wheel. Escape goes back, the space bar plays and pauses |
| A finger on the melody, for another place in the piece | The mouse, and the arrow keys once the line was clicked |

Two programs never run at once; starting it again shows the first one's window. After three crashes within five minutes it starts with other music and without the mixer settings, as on Android.

Data: `%APPDATA%\StoreScore`, `~/Library/Application Support/StoreScore` or `~/.local/share/storescore`. A small `log.txt` lies there too. StoreScore opens no network connection.

## Building

Needs JDK 21 and, because the project also holds the Android app, the Android SDK.

```bash
./gradlew :desktop:run                               # from the sources
./gradlew :desktop:test                              # tests; pictures of every page in desktop/build/screenshots
./gradlew :desktop:packageDistributionForCurrentOS   # installer for the computer it is built on, in desktop/build/compose/binaries
```

An installer can only be built on its own system, so `.github/workflows/desktop.yml` builds all four: Windows, Mac with Apple silicon, Mac with Intel, Linux (`.deb`). It then installs each one and starts it with `--selftest=<folder>`: the program opens its window, plays, exports, photographs itself, writes `report.txt` and ends. The build fails if any step does.

**The installers are not signed.** A certificate for Windows costs money every year, and so does Apple's membership. Windows therefore says "Windows protected your PC" (More info, Run anyway), and a Mac refuses the first start until it is allowed under System Settings, Privacy & Security, Open Anyway. Smart App Control in Windows 11, where it is on, blocks unsigned programs without an exception. The release notes explain every step to users; keep it that way as long as nothing is signed.

## How the code is shared

- `desktop/build.gradle.kts` adds `app/src/main/kotlin` to its own sources and leaves out what only Android has: files called `Android*.kt`, the service, the widget, the alarms.
- Each `Android*.kt` has a counterpart `Desktop*.kt` with the same names inside. Whoever adds a function to one adds it to the other; the compiler complains otherwise.
- Strings and pictures come from Android's `res`. The task `androidResources` turns them into an `R` class and tables. Words that differ on a computer stand in `desktop/src/main/words`, in both languages; a test looks for "tap", "phone" and the like in everything the desktop shows.

## What was checked, and what was not

Checked by tests and by the self-test on GitHub's machines: every page in both languages, the main ones also in a narrow, a low and a large window, music without gaps, pause and start without clicks, a speaker that disappears, exports and certificates, installing and starting.

Not checked: a real shop's computer over a whole day, real loudspeakers on Windows or a Mac (on GitHub's machines the music is measured on its way out, not heard), Bluetooth speakers, sleep and waking up on a real laptop.
