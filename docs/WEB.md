# StoreScore in a browser

`:web` is StoreScore as a page: nothing to install, on a computer or a phone. The engine, the recorded instruments and the screens are those of the app, compiled from the same files, to WebAssembly instead of for Android.

It is there for trying StoreScore and for making files. **For a shop's day the app or the program for computers is the better choice**, because a browser keeps some things to itself:

| The app and the program | A page in a browser |
|---|---|
| Start in the morning by themselves | A browser wants a touch before the first sound. A day program that was started waits for its hour, as long as the page stays open |
| All recordings are on the device from the beginning | They are fetched when they are needed and kept on the device. A browser may throw them away; Safari does after a week without a visit |
| Play without the internet, always | The page opens without the internet from the second visit on. It then plays what has been played before; for anything else it says that the connection is missing |
| A service or a program of its own | A tab. Browsers slow down tabs in the background and may close them when memory is short. While music plays they usually let them be. Music that could not be made is tried again by itself, but only while the page is open |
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
node web/test/changes.js $S             # every way in which one music turns into another: no silence, no recording that comes too late, no piece that starts over
node web/test/place.js $S               # another place in the piece, while music plays and while it rests, and music that gets stuck: the same demands
node web/test/line.js $S                # a line that is hardly faster than the music, on a device that has no recordings yet, and one that swallows everything without a word
node web/test/count.js                  # does the page ask for the counter's file as often as it should? Needs no browser
node web/test/hand.js $S <folder> en    # the same as people do it: mouse, finger, arrow keys, lock screen, the copy for screen readers; "he phone" as above
node web/test/player.js $S bossa-cafe   # the player without the screens
node web/test/notes.js $S <style>...    # the same notes as on the JVM
node web/test/same.js $S <style>...     # the same sound as on the JVM
```

`BROWSER` names another browser: `firefox` (with `FIREFOX=/path/to/firefox` the one that people have; it needs a screen, for example that of `xvfb-run`), `webkit` (Safari's engine, as Playwright builds it), `safari` (on a Mac, after `sudo safaridriver --enable`; only `journey.js`, `changes.js` and `place.js`), `iphone` (the simulator in Apple's Xcode, likewise; `IPHONE` names the device, and the test clicks with the mouse into its window, because Safari lets no sound out after the taps of its own driver) or `gtk` (WebKitGTK, likewise). `APART=1` lets the server of the tests send the headers for memory that threads share, see below. `SLOW=1` keeps Chromium from optimising the program while it runs, which makes the player two to three times slower. `.github/workflows/web.yml` runs the tests after every change.

## Links and assistants

The address can hold music: `?style=cairo-cafe&with=oud,ney`. `engine/share/Link.kt` reads and writes it, for the page, the app and the program alike; [the guide for AI agents](guides/AI_AGENT_GUIDE.md) describes it. A browser that has an AI assistant finds the page's tools through WebMCP (`WebTools.kt`, `page.mjs`). That is a draft which has changed its form more than once: the page knows both, and does nothing where neither is there. `web/test/link.js` and `web/test/tools.js` try them, the latter with a stand-in for the browser's part; no real assistant was tried.

## How it is made

- **`web/core`** compiles the sources of `:engine` for the browser. What they take from Java (`java.time`, `java.nio`, a few collections) stands in `web/core/src/java`, written again as far as the engine needs it.
- **`web/player`** makes the music, in a worker, so that the screens never wait for it. Files are made in a second worker while the music goes on.
- **The way to the speaker.** An `AudioWorklet` plays what is finished. It has half a second of music in stock while somebody looks at the page, a second in Safari, twice as much in the beginning, more on a device where single steps of the work take long, and four seconds while nobody looks. On the slowest Mac that GitHub lends, Safari's player stood still for up to a second now and then, while its disk and the rest of the machine did not. In Safari everything that one thread tells another passes through the thread that draws the page, and while a screen opens nothing gets through. There the music lies in memory that both ends see (`speaker.mjs`). A browser allows that only to a page that was sent with the headers `Cross-Origin-Opener-Policy` and `Cross-Origin-Embedder-Policy`. GitHub Pages cannot send them, so our service worker (`sw.js`) adds them, for Safari alone, and the very first visit there starts twice. Where that does not work, the speaker gets a second and a half in stock instead.
- **`web/ui`** compiles the screens of `:app`, the way `:desktop` does. What is different in a browser stands in `Web*.kt`; what the browser itself has to do, in `resources/*.mjs`. `web/both` is compiled into the page and into the player.
- **Recordings.** All of them are 622 MB, one style needs a small part: 5 to 13 MB until the first sound and 8 to 20 MB for the first three minutes, in the four styles measured. The page itself is about 9 MB, once. `Scouts` in the engine walks through a piece ahead of the music and names the bytes it is going to read; the page fetches those in pieces of 64 KB, ahead of time, and keeps them on the device, in one file in the order in which they came, with a map of places and checksums beside it. What was fetched a second before the page was closed is there the next time. When a file outgrows the room that Safari has given it, writing waits for the thread that draws the page, and the music with it; so there the file gets its room before any music (`roomy` in `glue.mjs`). `SessionEngine.ifPlayed` and its neighbours and `coming()` say which piece comes next, before it is made. Before it makes music anew that already plays, for another instrument, for another place in the piece or because a program has left the clock, and before it tries again after a failure, the engine asks (`mayRefresh`), and the player says no until the recordings are here; the old place is heard until then. On a slow line only as much is under way as comes in about two seconds, so that what the music lacks now does not stand behind what it needs later. An answer of which nothing has come for ten seconds is asked for again. If a recording is missed all the same, the player fetches it on the spot; the tests count how often, and expect zero.
- **Safari 27.2 needs help to draw.** Where the last thing that a function of JavaScript does is to call WebAssembly, it hands over "not a number" instead of 0 or 1 ([WebKit bug 329421](https://bugs.webkit.org/show_bug.cgi?id=329421)). Such a function stands before each one of Skia's, so the page stayed empty while the music played. `notLast` in `web/ui/build.gradle.kts` rewrites them, and stops the build if a new version of Skia is called in another way.
- **When the graphics fail.** A browser may take the graphics memory away from a page, and phones do that to pages in the background. The page draws anew when it gets the memory back. If it does not, or loses it again and again, it says so instead of staying empty (`mend` in `page.mjs`).
- **Versions.** Everything except `index.html`, `app.webmanifest` and `sw.js` lies in a folder named after its content, so a new version never mixes with an old one. An open page looks for a new version every three hours and offers it.

## Publishing

`.github/workflows/pages.yml` builds the landing page from `main`, and this page beside it under `app/` with the recordings under `app/packs/`. Before anything is published, a browser opens the finished page, plays, and saves a file. The landing page passes its language on: `app/?lang=he`.

GitHub Pages allows a site of 1 GB; this one has about 670 MB.

## How much is loaded

GitHub Pages asks its projects to stay below 100 GB a month, which is some thousand visits, and shows nowhere how much it was. So the page helps to count. For about every ten megabytes that it loads, it asks for a tiny file that has the name of the month and belongs to the release `counter`, and GitHub counts how often each file of a release is fetched (`player/count.mjs`; in Safari the service worker asks, because the page may not). The request says nothing about the visitor and carries no cookies, and nobody hears of it but GitHub, which sends the page as well.

Once a day `.github/workflows/counter.yml` writes the sums into [the notes of that release](https://github.com/office212/storescore/releases/tag/counter). When a month has passed 50 GB, and again at 80, it opens an issue for the owner, which GitHub sends by mail.

The sum is an estimate. What a browser takes out of its own store does not count, and anybody can fetch such a file by hand. A copy of this project counts for itself. In a repository where nothing has happened for sixty days GitHub stops whatever runs by the clock; the page goes on counting, and a start by hand under Actions reads what has come together.

If more people come than that, the recordings have to move elsewhere: `packs` in `resources/page.mjs` is the only place that knows where they are.

## What was checked, and what was not

By the tests above:

- **Chromium:** the same notes and the same sound as the program; music without gaps through every kind of change with a slow server, and once more with a player that is two to three times slower; another place in the piece by mouse, finger and arrow keys, from the lock screen's keys and through the copy for screen readers; music that gets stuck and comes back by itself; a change on a line of three megabits, and a line that is dead without saying so; a visit in both languages from the first click to a saved file with its certificates; writing Hebrew, a second tab, the internet going away and coming back, opening without it, a new version. The published page also played for three quarters of an hour by itself: eleven pieces, no gap, no recording too late.
- **Firefox 162 as people have it, and Safari's engine as Playwright builds it,** both on Linux: all of this except the comparison with the program, the slower player, the slow line and a finger on the melody.
- **Safari 27.2 on a Mac:** a visit in both languages from the first click to a saved file, and the player through every kind of change and to other places in the piece; the player also on the slowest Mac that GitHub lends. These Macs are virtual and show nothing on their screen of what Safari draws with WebGL, not even a single triangle. So the test reads the picture out of the drawing itself (`drawing.js`), and there every screen is right.
- **The iPhone that Apple's tools imitate, with iOS 26.2:** a visit in both languages from the first touch to the finished file, and the player through every kind of change.

How much memory it takes: in Chromium the page held 600 to 730 MB through three hours and a quarter of music, without a gap. What was left once the browser had cleaned up was 430 MB in the beginning, about 600 MB after an hour and 625 MB at the end. It keeps what it has fetched of the recordings at hand, at most 96 MB of them.

On a thin line the first minute can stumble: with three megabits a second, on a device that had no recordings yet, there was a gap of up to two seconds in the three styles measured, in 1.1.1 as well. Afterwards the recordings are on the device. And once in some twenty runs on GitHub's machines there was a tenth of a second of silence where an instrument was changed and the music sent to another place in the same moment.

Not checked: a real phone, a real screen reader, a whole day in a shop, loudspeakers. A file takes about four seconds for a minute of music in Chromium and six in Safari's engine.

Screen readers: the page is one drawing, so an unseen copy of it, made of plain elements, lies over it (`WebReader.kt`, `reader.mjs`). It says what is a button, a switch or a slider (the melody is one, in seconds), whether it is on, and announces a new screen by its heading; a list that holds only what is on the screen gets a button "Show more". The tests press and read this copy. Nobody has used it with a real screen reader yet. Compose has such a copy too, but in version 1.9.3 it falls silent once a dialog has closed. Version 1.13 has mended that and needs a newer Kotlin; when the project moves there, ours can go.
