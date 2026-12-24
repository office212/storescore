# StoreScore in a browser

`:web` is StoreScore as a page: nothing to install, on a computer or a phone. The engine, the recorded instruments and the screens are those of the app, compiled from the same files, to WebAssembly instead of for Android.

It is there for trying StoreScore and for making files. **For a shop's day the app or the program for computers is the better choice**, because a browser keeps some things to itself:

| The app and the program | A page in a browser |
|---|---|
| Start in the morning by themselves | A browser wants a touch before the first sound. A day program that was started waits for its hour, as long as the page stays open |
| All recordings are on the device from the beginning | They are fetched when they are needed and kept on the device. A browser may throw them away; Safari does after a week without a visit |
| Play without the internet, always | The page opens without the internet from the second visit on. It then plays what has been played before; for anything else it says that the connection is missing |
| A service or a program of its own | A tab. Browsers slow down tabs in the background and may close them when memory is short. While music plays they usually let them be |
| Any letters | Latin and Hebrew; other letters in names appear as boxes |

Two tabs never play at once: the second one asks whether to go on there. Everything a person sets up stays in this browser. StoreScore has no server that could see it; the page and the recordings come from GitHub Pages.

## Building and testing

Needs JDK 21, the Android SDK (because the project also holds the Android app), and for the tests Node with Playwright and its Chromium.

```bash
sh web/test/build.sh                    # the page, in web/ui/build/site; quick, but the program is larger
sh web/test/build.sh full               # as it is published; takes several minutes
S=web/ui/build/site
node web/test/journey.js $S <folder> en # a visit from the first click to a saved file, with pictures; "he phone": in Hebrew, on a phone
node web/test/life.js $S <folder>       # what can happen to an open page: a second tab, no internet, a new version
node web/test/changes.js $S             # every way in which one music turns into another: no silence, no recording that comes too late
node web/test/player.js $S bossa-cafe   # the player without the screens
node web/test/notes.js $S <style>...    # the same notes as on the JVM
node web/test/same.js $S <style>...     # the same sound as on the JVM
```

`BROWSER=firefox` or `webkit` runs them in another browser that Playwright has installed. `.github/workflows/web.yml` runs them after every change.

## How it is made

- **`web/core`** compiles the sources of `:engine` for the browser. What they take from Java (`java.time`, `java.nio`, a few collections) stands in `web/core/src/java`, written again as far as the engine needs it.
- **`web/player`** makes the music, in a worker, so that the screens never wait for it. An `AudioWorklet` plays what is finished. Files are made in a second worker while the music goes on.
- **`web/ui`** compiles the screens of `:app`, the way `:desktop` does. What is different in a browser stands in `Web*.kt`; what the browser itself has to do, in `resources/*.mjs`.
- **Recordings.** All of them are 622 MB, one style needs a small part. `Scouts` in the engine walks through a piece ahead of the music and names the bytes it is going to read; the page fetches those in pieces of 64 KB, ahead of time, and keeps them on the device. `SessionEngine.ifPlayed` and its neighbours and `coming()` say which piece comes next, before it is made. If a recording is missed all the same, the player fetches it on the spot; the tests count how often, and expect zero.
- **Versions.** Everything except `index.html`, `app.webmanifest` and `sw.js` lies in a folder named after its content, so a new version never mixes with an old one. An open page looks for a new version every three hours and offers it.

## What was checked, and what was not

Checked in Chromium, by the tests above: the same notes and the same sound as the program, music without gaps through every kind of change with a slow server, files with certificates in both languages, writing Hebrew, a second tab, the internet going away and coming back, opening without it, a new version.

Not checked: a real phone, Safari on an iPhone or a Mac, a whole day in a shop, loudspeakers.

Known: after a dialog on the page has closed, screen readers are told nothing more until the page is opened again. That is a fault of Compose 1.9.3, which newer versions have mended; the program for computers uses the same version, so the step to a newer one has to be tested for both.
