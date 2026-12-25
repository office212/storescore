# StoreScore program

The plan, the standards, and the running log. Newest log entries are at the bottom. If work stops, the last
"Stopped at" line says where to resume.

## Architecture

```
:engine  pure Kotlin/JVM, no Android. Testable and renderable on any computer.
  model    contracts: Rng, StyleSpec, Piece, NoteEvent, Mixer
  catalog  styles, presets, business types, proof file
  compose  StyleSpec + seed + length  ->  Piece (outline at once, notes per section on demand)
  synth    instruments, kits, reverb   ->  Piece to dry audio, startable at any frame
  master   loudness, true-peak limiting, crossfades, render-ahead buffer
  session  endless store mode, playlists, day and week programs, snapshots, certificate content
  export   WAV and MP3
:app     Compose UI, playback service, widget, notification, storage, certificate PDF
:desktop the same screens as a program for Windows, macOS and Linux; compiled from the sources of :app (docs/DESKTOP.md)
:web     the same engine and screens as a page in a browser, compiled from the sources of :engine and :app (docs/WEB.md)
```

Rules that keep the promises true:
1. All randomness goes through `Rng`. Same request, same samples.
2. `Piece.events(i)` is a pure function. Any section can be composed without the ones before it. Resume after process
   death, seek and live instrument swap all rest on this.
3. Playback only reads a buffer. A producer thread renders ahead. A mixer change re-renders from just ahead of the playhead and crossfades in.
4. No INTERNET permission. The page in a browser fetches itself and its recordings from where it is published, and sends nothing that a person makes or sets.

## Waves

| Wave | Content | Gate |
|---|---|---|
| 0 | Scaffold, contracts, CI, release workflow | CI green |
| 1 | Synth and instruments; composer; mastering, buffer, MP3; sessions and scheduling; design system | unit tests, first renders |
| 2 | Catalog and presets with proof; playback service; screens; certificate and export | catalog proof, screenshots, renders per category |
| 3 | **Reliability**: foreground service, OEM guidance, crash/process-death/boot recovery, watchdog, emulator tests in CI | kill tests on emulator; OEM matrix documented |
| 4 | Widget, media notification, counter mode, visual polish | **design QA gate** |
| 5 | Listening tuning, README, sound licences, release | definition of done |

## Round two: v0.9.0 was judged on a real phone and failed

The owner's verdict (2026-12-22): the design does not excite; most melodies are unpleasant, Middle Eastern ones disconnected; some instruments sound fake;
and it feels like ready-made melodies, not an engine that composes from my choice. All of it is accepted. Green tests had not shown any of it.

| Wave | Content | Gate |
|---|---|---|
| 6 **Ears** | Listening models trained on human judgement by others, real recordings as reference, A/B set against v0.9.0 for every category | the tool ranks real music over v0.9.0 |
| 7 **Sound** | Recorded instruments (CC0 / public domain / CC BY) with velocity layers, round robin, releases, legato. Synthesis only where no clean recording exists. Every source and licence documented | A/B per instrument; no instrument that sounds fake stays in the picker as if it were real |
| 8 **Music quality** | Three composers: Western, maqam, Jewish. Themes, phrases, cadences, groove, form. Mixing per style | A/B per category against v0.9.0, inspected as scores and spectrograms, scored by the listening models, then **heard by the owner** |
| 9 **Engine as asked** | Recipe = my instruments + my style. A stream of distinct proposals, each playable in seconds: favourite, save, export, more like this. Change one thing and the stream is new | every chosen instrument is heard; proposals proven distinct; first sound < 2 s |
| 10 **Design** | One new system: font, icons, motion, light. Hero with reactive gradient and particles, never a beat pulse. Every screen, counter mode, widget, notification | screenshot set per batch, inspected; an ordinary screen is redone |
| 11 **Shop window** | README, mix and master pass, emulator rounds, signed release | acceptance below |

Acceptance: oud, qanun and darbuka with a Middle Eastern style give many proposals at once, with real quarter tones and real instruments; piano and strings with a cafe style give
composed cafe music; nothing fake, nothing random. Only the owner's ear and phone can say so, so this round ends in a release for judging, and 1.0 follows the owner's yes.

Rules of the round: recipe contracts in `model/Recipe.kt`; each tradition composes through `Tradition` in its own package; sampled instruments come from packs in `sounds/packs`,
built by `sounds/build` from documented sources. Saved v0.9.0 pieces keep their recipe but are played by the new composers, so they sound different; the release notes say so.
This replaces the decision "no samples are shipped".

**Design QA gate (every batch):** screenshots in Hebrew and English, dark and light, three sizes, looked at one by one, verdict logged below.

**Listening gate (every batch):** two real renders, inspected, verdict logged below.

### What "listen" means here, honestly

The coding agent has no ears. It inspects renders through spectrograms, pitch tracks, onset timing, loudness curves and
score review. That finds wrong notes, wrong tuning, clicks, mud, level jumps and mechanical repetition. It does **not** establish that the music is
beautiful. Every log entry says "inspected", never "listened", and human listening by the owner stays an open gate until a person has done it.

The same applies to phones: this environment has no Samsung or Xiaomi hardware. Emulator results are reported as emulator results.

### Screens inspected before 0.10.0 (rendered pictures, not a real phone)

Hebrew and English, light and dark each: home, create, choosing players, styles, category, style, player (day, one piece, closed, error), instruments, counter mode, day, ready days, day parts, playlists, add music, new piece, favourites, export in three states, settings, business kind, reliability, about, onboarding, dialogs, certificate, notification covers. Also 360 dp phones, landscape, tablets and text at 200 %.
- Consistent and strong: everything that stands in the light of its window. Nothing cut or overlapping at 200 %.
- Redone after inspection: the instruments page on tablets was more than half empty; it now stands under the light of the music that plays.
- Plain on purpose: dialogs.
- Not inspected: how the light moves on a real screen, and real launchers' versions of widget and notification.

### The remaining screens, inspected after 0.10.0 (23 December 2026)

Mixer, fine tuning, filters, closing music, about a sound, certificates, empty pages, first day, widget in four states; again settings and export. Hebrew and English, light and dark.
- Looked ordinary and redone: the mixer on phones was half empty, empty pages held a small picture over a dark page, settings and saving a file were bare lists. The mixer, empty pages and settings now stand under the window's light (`LightHeader`), settings carry the shop's own name, and saving a file shows the piece's picture and title.
- Checked at 200 % text, landscape and on tablets: the light gives way where the controls need the room.
- Good as they were: the rest. Tuning, filters and closing music stay plain sheets of controls.

## Numbers enforced by tests

-14 LUFS +-0.5, true peak <= -1 dBTP, crossfade 4 to 8 s, exact duration to the frame, first audio < 2 s, no recognisable repeat in 4 h,
an hour of music holds no more memory than its beginning,
UI style count == proven count.

## Decisions

- (Until v0.9.0, replaced in round two) Synthesis is our own code; no samples are shipped.
- MP3: our own encoder, with tables taken from CC0 minimp3, instead of LGPL LAME.
- UI font: IBM Plex Sans Hebrew (SIL OFL 1.1), bundled.
- Android 15+ forbids starting media playback services from BOOT_COMPLETED directly; autostart goes through an alarm. See wave 3.
- Work lands on `main` without pull requests, as the owner asked, after CI is green on the branch.

## Platform rules that shape wave 3 (checked against developer.android.com, 2026-12-22)

- targetSdk 35+: a BOOT_COMPLETED receiver may not start a `mediaPlayback` foreground service. The boot receiver therefore only
  schedules an exact alarm; the alarm starts the service. The docs do not state outright that this is exempt, so an emulator test must prove it.
- Background starts are allowed from exact alarms for user-requested actions and when the user has exempted the app from battery optimisation. We ask for the exemption, with a plain explanation.
- Android 17: background audio is silent without a visible activity or a running foreground service (all apps). With targetSdk 37 the service also
  needs while-in-use capability, which alarm starts usually lack. So we target 36, and moving to 37 needs a redesign of autostart.
- If the system refuses a start anyway, the app posts a "Tap to start the music" notification. It never fails silently.
- No documented time limit for `mediaPlayback` services.

## Log

### Batch 1, 2026-12-22: engine modules and design system

Merged: 343 synthesised instruments, procedural composer, mastering and render-ahead buffer, MP3/WAV encoders, sessions and schedules,
3,584-style catalog with 63 presets and 44 day templates, the "Inlay" design system.

Real-music measurements (`RealMusicHeavyTest`): 113 of 113 pieces, 60 s to 1 h, within -14 LUFS +-0.5 and under -1 dBTP, exact length.

Track inspection (spectrogram, level curve, score; not heard by a person):
- `bossa-cafe`, seed 7, 180 s: clean harmonics, guitar tune over syncopated bass, even level, natural ending. Pass.
- `cairo-cafe`, seed 7, 180 s: heterophonic oud and violin with quarter tones visible, but **more than 1 s of complete silence at 1:32**. Fail, sent back.

Repeat test: 11 of 12 beginner presets share almost no 10-note phrases in 4 h; Quiet Focus shared 9% between broken-chord tunes. Fail, sent back.

Catalog proof: the first threshold for "audibly distinct" was a guess. Calibration showed that trivial changes score up to 1.19, so it was raised
from 1.0 to 1.5, and the one pair below it (Wedding Joy and its major version) was rewritten. Known limit: siblings of one recipe rendered from the same seed are variations
of the same tune. Two tracks of one style with different seeds differ about as much (median 4.9) as neighbouring styles do (median 4.4).

Design screenshots (component gallery, Hebrew/English, light/dark): distinctive, correct RTL. Pass for components; screens follow in batch 2.

### Batch 2a, 2026-12-22: screens

Every screen of the brief, built against the player contract. Screenshot set: 240+ images. The integrator inspected 16 at full size (welcome, home, styles, now playing, mixer, day,
counter, new piece, style detail; Hebrew and English, light and dark). Verdict: pass. One visual language, correct RTL, clear hierarchy, true-black counter mode.
Open points: uneven English category tiles; Day is cramped in phone landscape; dialogs have no screenshots; nothing has run on a device yet; the phone makers'
battery-setting steps were written from memory and need checking on real phones.

### Batch 3, 2026-12-22: playback on Android, export, widget, long form

Merged into the integration branch: playback service, recovery layers, media notification, widget, certificates, MP3 export, a second music pass, long pieces with movements.

What the first emulator runs found, none of which the simulated-Android tests had shown:
- **Every fresh install would have crashed about five seconds after the first sound**: no notification channel existed before the service went to the foreground. Fixed, tested.
- "Play" right after "stop" was paused again by the service that was still closing. Fixed, tested.
- After a slow boot the service left after five seconds although the session was still loading. Fixed.
- A start that Android refuses is now tried again up to five times, next to the "Tap to start the music" notification.

Seen working on Android 14 and 16 emulators: return after `kill -9` (5 s) and after a crash (8 to 9 s) with the same track and place, stopped music staying stopped,
45 s with the screen off, opening by exact alarm within 2 s, MP3 and both certificates. On Android 14: the shrunk release build plays and returns after `kill -9`.

Track inspection (spectrogram and level, not heard by a person):
- `grand-lobby`, seed 11, 1 h: clearly different movements, still centre at 33 to 37 min, summit after it, even level. Pass, after a fix:
  the last chord was held at full level and then cut; endings now sink away.
- `dub-lounge`, seed 7, 180 s: same fault in the ending, fixed; no gaps. Pass.
- `cairo-cafe`, `wedding-joy`, `desk-guitar`, seed 7, 180 s: no silence, on target. Pass.
- Repeats in 4 h, all 63 presets: at most 2.8 % shared 10-note phrases.

Screenshots: category tiles now have one height; checked in English, Hebrew, dark and large type. On the emulator the welcome screen, media notification,
fallback notification and Hebrew certificate look as designed.

Emulator jobs green on Android 14 and 16 (run 51011990071), merged into `main`. Figures in docs/RELIABILITY.md. The release build gives sound 0.12 s and 1.03 s after the first tap in a cold app.
The same logs showed that export ran without foreground protection on Android 15 and later, because a library dropped the new service type; fixed, now asserted on the device.

**Correction:** the green run was partly luck; the next two runs failed. Causes: (1) Android's own System UI sends a "stop" when it tidies up its media card, and the app obeyed: now ignored while music plays.
(2) The restart test had rebooted before Android had saved the exact alarm permission, so it passed only when the boot was quick; the script now saves it, and Android 14 and older no longer need it at boot.
(3) The emulator's own "System UI isn't responding" window covered the first screen: the test now closes it. Branches that touch playback now have to pass three rounds per Android version.

First three-round run (51026508668): Android 16 3/3, Android 14 2/3. The lost round was a "not responding" verdict: the main thread was alive, the two processors were not enough for the debug build.
Changed: (1) the render thread has raised priority only below 8 s of buffered music (until 20 s are in hand) or while a change waits, before that always;
(2) the build under test on the emulator is no longer debuggable, because Android runs debuggable apps several times slower than what a customer gets.

Result (run 51033913335): six of six emulator rounds, build and audio proof green; merged into `main`. Known limits, for the next wave: a style that was not prepared took up to 2.6 s on the emulator, over the two-second target;
music can stutter once or twice in the first seconds after a restart of the phone. Next: these two, then what listening and real phones bring up.

Stutter after a restart: six seconds of buffered music cured Android 14 (0 of 3 rounds within the first 25 s), not Android 16 (3 of 3, run 51041853497). There Android's memory management had stopped all threads of the app for 232 ms
while the output held 250 ms. The output now holds a second unless the app itself is on screen.

**Second correction** (run 51048780832, 5 of 6): the unwanted "stop" was not fixed by the first attempt, which is in `main` since cbbffaf. Media3 replaces the name of System UI by our own, so the filter never matched. Now both names are kept out
unless music is paused, and the stop key is handled apart. The single "ran dry" after a restart on Android 16 was mostly a false alarm: the output was started before there was music, and Android counted the silence. It now starts with the first music.
One round on an overloaded emulator had real gaps (music was made slower than it was played); a start after boot now gathers 15 s instead of 6.

**Stopped at (2026-12-22, 12:22 UTC): GitHub starts no CI jobs any more**, because of the account's payments or spending limit (run 51056174630, no job ran). That is the owner's decision. The project had used about 2,000 minutes, 1,130 of them on emulators.
Waiting on `claude/optimistic-euler-hen3e8`, not in `main`: the working fix for the unwanted "stop" with its device test, the start after boot, the output that starts with the music. Unit tests, lint and all heavy audio tests (7 of 7) pass locally; **never run on an emulator**.
To go on once CI works: re-run the failed jobs of run 51056174630 (same code, 3 rounds per Android version); if green and without gaps after the restart, fast-forward `main`.
From now on the audio proof and the emulators run only on `main` and when started by hand.

Resumed the same day: the repository is public now, so CI runs again. Run 51056174630: six of six emulator rounds, build and audio proof green, no gaps after a restart, the unwanted "stop" kept out in the test that sends it. Merged into `main`.

### Batch 4, 2026-12-22: waves 4 and 5

- Dialogs photographed for the first time (`DialogShots`, Hebrew and English, light and dark, small phone and landscape). Found and fixed: the sleep timer's button was cut off in landscape, dialogs touched the edges of the screen, the date had no room above it. Verdict now: pass.
- Day in phone landscape scrolls as one page. Accepted.
- The widget speaks the language of the app, but its direction follows the phone. Android draws it; accepted and listed under known limits.
- Opening the page of a style makes its music ready before the tap; a start-up profile lets Android compile the engine ahead of time. The effect of both is not measured yet.
- The release workflow would have failed on its first run (it ran the screen tests in the release variant). Fixed and rehearsed with a throwaway key; it refuses a build that is debug-signed, debuggable or allowed to use the internet.

Open: no person has listened yet; no real Samsung or Xiaomi phone; certificate wording needs a native reader and a lawyer.

### Round two, 2026-12-22

Planned as above. Work starts with waves 6, 7, 8 and 10 side by side.

### Round two, batch 1 (22 December 2026)

Merged into the working branch: recipes and the proposal feed, the sampler with its pack tools, and three new composers (western, maqam, Jewish). Not merged yet: the recorded packs, the new screens, the listening tools. Nothing here has been heard by a person. The verdicts come from reading printed scores and pictures of the sound.

| Area | Verdict | Why |
|---|---|---|
| Middle Eastern | writing accepted, sound not | Four pieces read. Bayati, Hijaz and Saba dwell and modulate as they should, with three-quarter tones. The compass is too small, the drum solos too loud, and verses return unchanged too often. |
| Western | not accepted | Ten themes and one bossa read. Themes repeat and answer now, but too many never come home, some open far from the key, and the tune lies inside the chords. |
| Hasidic, klezmer, Jewish | not accepted | Nine tunes read. Real parts, sequences and returns, but nearly one cadence for all, and one rhythm cell through whole parts. |
| Cafe bossa against v0.9.0 | writing better, sound not | The tune states, answers and returns, where the old one wandered. The outside model still hears synthesis in both. |
| Oud, qanun, darbuka in Cairo Cafe | partly | 12 of 12 proposals use exactly the chosen instruments, but all 12 are in Bayati. |
| Screens | direction accepted | Phone, wide, Hebrew, English, light, dark and counter mode inspected. Resting instruments in the picker are too dark, small labels too small. |

General composer checks, run on all three composers together: 9 of 28 failed. Silences of 0.8 to 2.1 seconds (73 pieces), tunes that start late (5), Hasidic endings whose last note is the fifth (3 tests), chords below the range of celesta and music box, wide steps in the Japanese style, a repetition limit under review, and a speed check on a loaded machine. They were sent back to the composers.

The model that rates enjoyment does not notice wrong notes, so it is used for sound only, never for melody.

### Round two, first A/B with recorded instruments (22 December 2026)

36 pieces against v0.9.0, one seed each for the new version, with the first 21 recorded packs. Nobody has listened to them: these are outside models plus spectrum measurements, two to four pieces per category. Differences are quoted only where they exceed the seed noise. No model here hears wrong notes.

| Category | Against v0.9.0 | Verdict |
|---|---|---|
| Classical | closer to real recordings, more human, more pleasant | better, passes this check only |
| Hotel | closer to real recordings, more human | better, not shown to be more pleasant |
| Jazz | closer to real recordings, "pleasant" slightly down | mixed; blue-ballad is weak |
| Cafe | more human, slightly more pleasant | better |
| Middle Eastern | closer to real recordings, more human, not more pleasant | not accepted; dusk-taqsim and village-dabke are weak |
| Hasidic | less synthetic, more human, not more pleasant | not accepted; dveykus-nigun is weak |
| Office | more human | better in one respect |
| World | slightly closer to real recordings | no clear gain otherwise |
| Mediterranean | clearly more synthetic | worse than v0.9.0; taverna's bouzouki was still synthetic |
| Kids, acoustic, seasonal | no gain shown | not accepted; music-box-nap is weak |
| Spa, lo-fi, retail, electronic | the sound models do not cover them | open |

Causes found: composed velocities almost never reached the loud recorded layers, the felt piano played one dark layer only, the harp likewise. Fixed in the sampler, not in these renders.

### Round two, second A/B: all 96 recorded packs (22 December 2026)

72 pieces, two seeds per style, against v0.9.0. Outside models and measurements; nobody has listened. "More human", "more pleasant" and "closer to recordings" are quoted only beyond the seed noise.

| Category | Against v0.9.0 | Verdict |
|---|---|---|
| Middle Eastern | closer to recordings, more human, more pleasant (6.3 to 7.2) | first clear gain; owner's ear decides |
| Cafe, classical, hotel | closer to recordings, more human, more pleasant | better |
| Jazz | closer to recordings, much less synthetic, more human | better, not shown to be more pleasant |
| Hasidic | more human, less synthetic, better melody scores | better; dveykus-nigun still weak |
| Office, world, seasonal | closer to recordings, more human | better in part |
| Kids | closer to recordings, nothing else | not accepted; the music box is synthetic |
| Mediterranean | more human, but more synthetic; melody score worse | not accepted; writing redone since |
| Acoustic | more human, but more synthetic; both melody scores worse | not accepted; themes too wide, being rewritten |
| Spa, lo-fi, retail, electronic | sound not covered by the models; melody scores unchanged, electronic slightly better | open |

Found on the owner's own case (oud, qanun, darbuka): ten seconds of near silence. In a dialogue the partner rested all its parts, also the one that held the tune. 11 such holes in 594 made-to-order pieces before the fix, none after; `RecipeTest` checks it on what the app really plays.

### Round two, last A/B before 0.10.0 (23 December 2026)

72 pieces, two seeds per style, against v0.9.0, on the final sound and composers. Outside models and score measurements; nobody has listened. Only differences beyond the seed noise are named. "Aimless" is how surprising the notes are to an outside model: lower is not proof of a better tune.

| Category | Against v0.9.0 | Verdict |
|---|---|---|
| Cafe, hotel, office, classical, world | closer to recordings, more human, more pleasant | better |
| Middle Eastern | closer to recordings, more human, more pleasant (6.3 to 7.0) | better; the models know this music poorly, the owner's ear decides |
| Hasidic | more human, less synthetic, more pleasant, tunes less aimless | better |
| Jazz | closer to recordings, far less synthetic, more pleasant | better; the ballad had fallen to 5.3 because brush sweeps hissed on every beat, now 6.6 against 6.9 before |
| Kids | more human, less synthetic, tunes less aimless | better; the music box itself still sounds synthetic |
| Seasonal | more human | better in part |
| Mediterranean | more human; tunes more aimless | sound accepted, tunes open. The bouzouki had no recording behind it and was a bug; it plays a real strumstick now |
| Acoustic | more human; lead more aimless | accepted in part; the steel guitar is an archtop recording and scores low by itself, a flat-top recording is wanted |
| Spa | no sound score; lead scores within noise of v0.9.0 | open: floating-harp and still-piano are the weakest pieces of the set |
| Retail, lo-fi, electronic | no sound score; electronic tunes less aimless | open |

Found on the way: the upright bass had been filed, and so sounded, an octave too low; 243 of 13,410 struck and plucked notes died early. Both fixed and held by `OctaveHeavyTest` and `RingHeavyTest`.

Still weak: mandolin, cura, setar and tar alone sound synthetic to the models; oud, qanun and ney are played by relatives, not by recordings of themselves; one Hanukkah variant on glockenspiel has its tune under the band.

### The owner listened (23 December 2026)

The first human verdict of round two, on the landing page's pieces before and after: the new melodies sound excellent; Middle Eastern music sounds like correct, connected music; the instruments sound real. "This is the level." 1.0 is judged after installing and listening on the owner's phone. This covers the 14 published pieces, not every style; the weak spots listed above stay open.

### 1.0 (23 December 2026)

The owner installed 0.10.0 on their phone, listened in the app and said yes: "This is the level I asked for", keep the quality exactly here, prepare 1.0. StoreScore is a community open-source project for free use, not a product.
- **The music is frozen.** Engine and sounds are those of 0.10.0; `MusicStaysTest` holds the notes of 203 styles.
- **New:** the remaining screens, a guide for helpers, forms for problems, music and recordings, wording as a community project.
- **Open, and said in the release notes:** recordings of oud, qanun and ney; a whole day on a real phone; musicians of each tradition; a lawyer's look at the certificate.

### README as a landing page (asked by the owner, 23 December 2026)

The owner asked for a stunning README, judged by eye. Pictures are painted by `docs/readme/make.js` from the app's light and screens, wide and for a phone; the technical part moved to `docs/HOW_IT_WORKS.md`. There is no web version of the app, so "web" means the listening page and the README says so.

### README: audio proof (asked by the owner, 22 December 2026)

The README gets a listening table: one MP3 per kind of music, v0.9.0 against the new version, plus the owner's cases (oud, qanun and darbuka; cafe with piano and strings). Files live in `site/audio/` and play from the landing page, rendered from the released code, each with style, seed and instruments, so that anybody can make them again. GitHub shows no player inside a README, so they are links. Built and computer-made instruments are named as such beside the track.

### Landing page (asked by the owner, 22 December 2026)

`site/`: hero with the app's own light program running in the browser and moved by the music, proposals for the owner's two bands, v0.9.0 against new, sixteen rooms, screens, instruments, rights. Hebrew and English. Published by `.github/workflows/pages.yml` from `main`; the owner has to switch Pages on once (Settings, Pages, Source: GitHub Actions). Looked at on 1440x900 in both languages and 390x844 in Hebrew: no sideways scroll, no script errors, playing, next proposal and seeking work. The audio is rendered again from the released code and only then committed.

### StoreScore on a computer (asked by the owner, 23 December 2026)

`:desktop`, a program for Windows, macOS and Linux with the same engine, sounds and screens; how, what differs and how to build it stand in `docs/DESKTOP.md`.
- **The phone app did not change.** What only Android has moved into `Android*.kt`; all 469 screenshots are the same to the pixel as before, and its tests pass.
- **Inspected:** every page in both languages, the main ones also in a narrow, a low and a large window; certificates beside those of the phone, which they match; the real window on Linux with mouse, wheel and keys. Ten minutes recorded from the sound output while the computer was busy: no gap. The sound server was killed and came back, and so did the music.
- **Cost while the window shows moving light:** without a graphics chip up to about 70 % of one core on Linux and 16 % on Windows; with one 8 % on a Mac. With the window closed 1 to 4 %. About 400 MB of memory.
- **Open:** a real shop's computer over a day, real loudspeakers on Windows and Mac, Bluetooth, sleep. The installers are not signed, so Windows and macOS warn at the first start.

### Could it run in a browser? Measured, not built (asked by the owner, 23 December 2026)

Yes. The engine was compiled to WebAssembly with TeaVM as an experiment, unchanged except for how it opens the recordings, and run in Chromium on the build machine:
- 36 to 70 times faster than real time, as fast as on the Java machine; first sound 0.3 to 2 s after asking, with the recordings on the same computer.
- The same music: the largest difference to the program's own output is the rounding to 16 bits.
- The engine is a 1.7 MB download. The recordings of one style were 6 to 61 MB in the six tried; a browser can keep them.

What a browser cannot promise, and a shop needs: it starts nothing by itself in the morning, wants a click before the first sound, may slow down or drop a page in the background, and may throw stored recordings away. So the program is for the shop's day, and a web version would be for trying StoreScore without installing and for making files.
Still to do for it: the screens (Compose for the web, on the seams made for `:desktop`), storage, sound output, downloads of recordings, and a look at the traffic limits of GitHub Pages.

### 1.1.0 (23 December 2026)

The owner asked to merge the program for computers and to publish it as 1.1.0 with installers for Windows, Mac and Linux, unsigned, with the warning and the steps clear on the release page and on the landing page. Engine, sounds and the Android app are those of 1.0.0.
- **Order:** the release first, then the landing page and the README, so that no link leads to a file that is not there. `RELEASE` in `site/build.py` names the version that the page offers.
- **Next, as the owner decided:** the web version, after 1.1.0 is out.

### StoreScore in a browser (asked by the owner, 23 December 2026)

`:web`, a page with the same engine, sounds and screens, compiled to WebAssembly from the sources of `:engine` and `:app`; how, what differs and how to test it stand in `docs/WEB.md`.
- **App, program and music did not change.** What only they have moved into `Android*.kt` and `Desktop*.kt`. The engine can now say which piece comes next and which bytes of a recording it will read; seven pieces came out the same as before to the last bit.
- **Checked in Chromium,** by tests that run after every change: the same notes and the same sound as the program; every way in which one music turns into another, also with the player two to three times slower, without a gap and without a recording that comes too late; a visit in both languages from the first click to a saved file; and what can happen to an open page. Every page looked at, in English on a computer and in Hebrew on a phone.
- **Checked in the other browsers** by the same tests, except the comparison with the program: Firefox as people have it, Safari's engine on Linux, Safari 27.2 on a Mac (a visit, and the player through every change), and the iPhone that Apple's tools imitate (a visit). Each had its own surprise. Firefox breaks off whatever is loading when a new version takes over, so that now waits for a finished page. In Safari what one thread tells another waits for the thread that draws, and so does writing a file that has outgrown its room; both made gaps. And Safari 27.2 has a bug of its own that kept anything from being drawn while the music played. `docs/WEB.md` says what is done about each.
- **Cost:** about 9 MB for the page, then 5 to 13 MB until the first sound and 8 to 20 MB for three minutes, in the four styles measured. In Chromium 400 MB of memory, 500 to 600 MB while it plays.
- **Published** on 24 December 2026 beside the landing page, at `app/`, as the owner decided. They asked that the way to it be clear from the landing page: it is the first button there, stays in sight at the top, and comes first where the downloads are. The README does the same.
- **Open:** a real phone, a real screen reader, a day in a shop. A browser starts nothing in the morning by itself, so for a shop's day the app and the program stay the better choice, and the page says so.

### 1.1.1 (24 December 2026)

The owner asked to publish the repair of the next two sections as 1.1.1. The app and the program differ from 1.1.0 in nothing else that can be seen or heard: eleven styles, ninety seconds each, came out the same to the last bit. Published the same day; the six files were built by run 51581590148, and their sums are those that GitHub counted on its own.

### After 1.1.0: what has been heard is let go (24 December 2026)

Found while the page played for three quarters of an hour and its memory kept rising. Up to 1.1.0 every piece stays in memory after it was heard, with its whole orchestra, 7.7 MB each. That is about 108 MB for every hour in which nobody touches the music. The engine is the same everywhere, so the app and the program do it too.
- **What comes of it:** on the JVM with 200 MB, which is roughly what Android gives an app, the music of 1.1.0 stopped after an hour and 41 minutes. The engine tried five times to go on, had no room for it, and gave up. The program for computers has 1,200 MB and does not reach its end by playing.
- **Why, twice:** `CrossfadingSequence` kept up to 64 pieces for questions about the past that nobody asks; it now lets go of what was heard three minutes ago. And `OfflineSession` kept every piece of a file until the file was finished, 100 MB for an hour, so that a long day had no room on a phone; it now keeps only what the certificate states.
- **Measured on the JVM with the real sounds:** at the beginning of 14 pieces in a row 46, 53, 61, 68 and so on up to 146 MB before, 61 MB from the third piece on now. While a file of an hour is made 36 rising to 135 MB before, 45 MB now. `LongPlayHeavyTest` keeps both so. The music itself never looks at what was let go.
- **Measured on Android** (run 51545300332: emulator, Android 14, Pixel 6, which gives an app 192 MB; one style, 170 minutes without a touch). 1.1.0 as published: its Java heap grew from 58 to 189 MB, and the music ended after an hour and 36 minutes. The engine tried five times within two seconds, gave up, and the phone was silent for the 74 minutes that were left. Repaired: 56 MB in the beginning, 67 to 82 MB from then on, music to the end, no fault. A phone that gives an app 256 MB comes to the same end later.
- **Still open:** once the engine has given up, only a person starts the music again. The memory was free by the next measurement, two minutes later (38 MB), so another try by itself would most likely have brought the music back. The app now does so: see the end of this log.
- **Program and app get this with 1.1.1.** The page has it since the same day.

### After 1.1.0: music that plays is made anew only when it can be (24 December 2026)

Found in Safari, where one recording came too late, once, in a day program joined in the middle.
- **Why:** the page has to fetch recordings first, so a program is heard some seconds after the touch, while it was planned for the touch itself. The engine found it off the clock and made it anew, in one step that cannot wait for recordings. That fell into the first seconds, in which new music fades in over the old, and there the first piece started over.
- **The page** now plans a program for the moment at which it will be heard.
- **The engine** asks its owner before it makes playing music anew, for the clock or for another mixer (`mayRefresh` in `SessionEngine`). The page says no until the recordings are here; close to the end of a piece those of the next one belong to them, because that is begun in the same step. App and program have everything at hand and always say yes.
- **Measured in Chromium,** with a player two to three times slower than usual and a server that takes a quarter of a second for every answer: a program joined forty times over playing music, always with other music and a change of block close by, had two recordings too late before and none now. Another instrument in the last sixteen seconds of a piece had up to 17 too late, already on a fast machine, and none now.
- **What changed for app and program:** the clock is not looked at while new music fades in, six seconds, and a piece that starts over within them, because somebody moved a fader, stays the same piece. Before, the last one ahead of a change of block could become another. `ForetellingTest` has all of this.

### 1.2.0 (24 December 2026)

The dot on the melody, the new tries and the repairs of the next three sections, for phone and computer. The page had them an hour before, and the counter of the fourth is only there. The owner published it the same day; the six files were built by run 51670055160, and their sums are those that GitHub counted on its own.

### After 1.1.1: another place in the piece (asked by the owner, 24 December 2026)

The owner asked whether the dot on the melody can be dragged to get further on in a piece. It could not. Now it can, by finger, mouse, arrow keys and screen reader, and on the bar that a phone shows for whatever plays, and a computer for the page in the browser. In the browser first, on phone and computer with the next version, as the owner decided.
- **How it sounds:** the old place is heard until the new one is ready, then one passes into the other within a little more than a second, without a gap. What comes after the piece stays as planned. In a program the blocks still change on time, so the pieces after it may be others than announced; a list that the shop has put together itself goes on with its next piece. The length shown is that of the whole piece, also where its block will cut it short. Where a percentage stood while a piece was still being made, the line now says up to which place it is ready.
- **How far:** up to half a minute before the end. Measured with a simulated phone that needs as long for its work as a slow one: with ten seconds left, a phone four times faster than the music is silent for five seconds, because the next piece has to be made in the meantime; with thirty it is not. In the last half minute one only gets back; for what follows there is "next".
- **The dot belongs to whoever holds it.** The music goes on until it is let go, and a finger that moves up or down still scrolls the page. Time runs from left to right in Hebrew too.
- **While the music rests** the place is only remembered, saved, and used when it goes on; in a program as long as its block lasts. One case is left: if Android closes the app in such a pause and more than ten minutes pass, a program goes on by its clock and not at that place.
- **In a browser** the recordings of the new place come first, but never before those that the music lacks right now. Where the connection is gone and they are not on the device, the music stays where it is.
- **Contract:** none of `engine/.../model` changed. `SessionEngine.seek`, `unseek` and `isSeeking`, `placeFor`, `SEEK_LEFT_SEC` and `EngineStatus.shouldPlay` are new, and the player of the screens has `seek`.
- **Open:** no real phone was measured, nobody has used the line with a real screen reader, and the same bar on a watch or in a car was not tried. Moving a fader in the last twenty seconds of a piece can still silence a slow phone for some seconds, as before.

### After 1.1.1: music that could not be made is tried again (asked by the owner, 24 December 2026)

So that a fault does not leave a shop silent. Up to 1.1.1 the engine gave up for good after five failures in a row.
- **Now** it lets go of everything that is loaded, which alone may help where memory was short, and tries again after 5 seconds, 15 seconds, a minute, three minutes, and then every ten minutes. A program goes on where its day is by then, other music with the next piece. Mixer, volume and sleep timer stay.
- **An error that comes while another is dealt with,** as memory that is really full brings it, is not forgotten. The next beat deals with it, and in the meantime nothing counts as playing.
- **What ends it:** somebody presses stop or pause, the sleep timer runs out, another app takes the sound over, the shop closes, or two hours have passed for music without a program: nobody wants it to start at three in the morning. A call only holds it up. Whoever presses play has the try at once, and so has whoever presses the only key of a headset or a speaker, which believes that music plays.
- **The app stays alive for it.** Between two tries the service keeps its place in the foreground and the processor awake; the program for computers keeps the computer awake; the page goes on telling the system that it plays. Every page of the app, counter mode, the notification, the widget and the menu of the icon beside the clock say that it is being tried, and offer to stop.
- **Checked** by making music fail on purpose: in the engine (`TryAgainTest`), in the service (`PlaybackServiceTest`), in the program (`ProgramTest`, `PagesTest`), in the page (`place.js`, `hand.js`), and on the emulator with Android's limit for players that rest turned down to twenty seconds. Not on a real phone, and not with a page in the background between two tries that are ten minutes apart: a browser may let such a page sleep.

### Found on the way and repaired (24 December 2026)

Five independent reviews looked at the two changes above: engine, phone, screens and computer, browser, and whether the tests would notice a fault. Three of them then looked at the repairs as well. Most of what they found was older. The repairs have tests that failed with the old code; where one has none, it says so. After that the owner asked for fewer checks where nothing points to a fault, because StoreScore is not a product for sale, so there was no third round.

**A shop that stayed silent, up to 1.1.1:**
- **A sleep timer that had run out** silenced the program of the next day: the app opened the shop on time and stayed silent.
- **A pause of yesterday did the same.** Whoever paused a program in the evening, or let another app take over, had no music the next morning, nor on any morning after, as long as the app stayed in memory. A pause now ends when the shop closes.
- **The alarm of an opening** was used up where other music played at that hour, and no later opening came. It is now set again as soon as it goes off.
- **Other music that somebody had paused** kept the week's program silent, however long ago that was. By the next opening a pause of more than two hours is over.
- **An opening in the middle of a new try** began without asking the phone for the sound, so a call did not rest it.
- A program that was not to start by itself for a day stayed silent in the program for computers and in the browser after that was switched on again.

**A program as it was the evening before, up to 1.1.1:** whoever changed the week, closed a day or switched off starting by itself while the program was paused or closed found the old program the next morning, as long as the app stayed in memory. It now opens as it is by then, on the phone, on a computer and in the browser.

**Sound at the wrong place:**
- A program whose process was killed while its speaker was gone came back out of the phone. It now rests until a speaker is there.
- A speaker that came back during a call, or while another app had the sound, brought the music into it.

**The clock of a program:**
- Paused for more than ten minutes, with a fader moved meanwhile, it went on where it was instead of going by the clock. A piece that its block cuts short did not follow a corrected clock.
- After a crash right after "next" the old piece came back with the new plan. After a restart in the seconds in which a block had begun early, its first piece was cut off at the hour.
- In a pause the hour of the next block was told too late.
- Where the sound card runs a little faster than the clock, the last piece ended a second before closing time, and the program began once more for some seconds.

**A list of the shop's own inside a program:**
- "Next" always began it with its first piece again, and so did a pause of more than ten minutes and a restart of the phone. It now goes on behind the piece that is left; in a shuffled list with any other. A style that was given an hour of the list goes on after "next" as well, and its hour begins anew.
- A first piece that could not be made silenced the whole list. The list now goes on behind it.

**The rest of the player:**
- "Next" and then stop within three seconds, and "continue" brought the old piece back.
- "Pause" in the widget, pressed when Android had just ended the app, was forgotten, and the next start could bring the music back.
- Every change of a fader in a pause and every quick tap on "next" kept a whole piece in memory.
- "Next" right after other music was started led on from the old music. Music that ran out while other music was being made counted as over. A sleep timer that ran out in a pause ended the music that was started after it.
- Full memory while a sample or the next proposals were made ended the app, and on a computer the moving light and the pictures. There even the note in the log needs memory, so memory that was really full for some seconds could leave the program silent.
- A speaker that went away during a sample left the music of the computer program at rest.
- A heart and the word "Saved" stayed as they were for the first piece, and a second tap on the heart in "Create" deleted a favourite.

**On the screens:**
- **"Fine tuning" broke as soon as one recipe had been saved,** in 1.1.1 and before. On a computer the window did not react any more. That the app on the phone closes is known from reading its code.
- Whoever came back to "Create" while a later proposal played found the first one, and could not reach the one that was heard. A proposal that could not be made stayed an empty card.
- "Undo" put a whole list back as it had been, and so took back what had been changed since. It now brings back the one thing that it names, at its old place, also a day of the week, and a piece of a list in the day program that uses the list.
- With large letters on a small phone the page of the counter had no room left for "Play" where music could not be made.
- Of several moves in a list with a screen reader only the last was kept.
- A finger that held a fader and moved up a little let the list scroll away under it.

**In the browser:**
- A recording that the server refused again and again held up all others. Tried with the real code and a pretended server; no test of the project does so.
- The lock screen went on saying what was true when somebody last saw the page: the piece of that moment, and "playing" after a pause. In Firefox one key took a slider of the copy for screen readers to its very end.
- "Next" while other music was still loading threw that music away. A start that was called off could go ahead all the same.
- A line that swallows everything and never says so held up a start for as long as the browser waits, minutes. After ten seconds without a single byte it now counts as cut.
- What is under way shares the line with what is needed at once. On a slow line little of it is sent for ahead of time, about two seconds of what the line brings.

### How many come to the page? (asked by the owner, 24 December 2026)

GitHub Pages says nowhere how often a page is opened, and asks its projects to stay below 100 GB a month. A short visit takes about 20 MB and twenty minutes of listening about 100, so that is five thousand of the one or a thousand of the other. The owner wanted to hear of it when some thousands come, and said yes to a counter that sees nothing of the visitors and needs no service outside GitHub.

- **How:** for about every ten megabytes the page asks for a tiny file of the release `counter`, and GitHub counts how often that happens. Once a day a workflow writes the sum into the notes of that release, and opens an issue at 50 and at 80 GB, which reaches the owner by mail. More in [docs/WEB.md](docs/WEB.md#how-much-is-loaded).
- **Checked:** GitHub counts a file that a page asks for in this way, some minutes later. On the published page two visits, 57 MB together, asked eight times, and a quarter of an hour later GitHub showed ten. What the page asks for, and when, is tested by `web/test/count.js`, the workflow with a pretended GitHub.
- **Open:** it is an estimate. Whether Safari's requests are counted was not seen on a real one.

### AI assistants create with StoreScore (asked by the owner, 25 December 2026)

The owner wants somebody to be able to paste the address of the repository to Claude, and Claude to create with it; and all the rest that assistants need, with three guides that the README leads to.

- **A link holds the music.** `engine/share/Link.kt` reads wishes in words or ids out of an address and gives a feed of proposals; the same link gives the same piece in the page, the app and the program. An assistant that can only write text needs nothing else. A program for the day in a link is shown first and used after a yes.
- **What assistants read:** a section in the README, `AGENTS.md`, `docs/guides/AI_AGENT_GUIDE.md`, `llms.txt` on the page, and the catalog in `skills/storescore/catalog`. The catalog is written by `:engine:cli catalog`; a test compares it with the engine.
- **A tool for files:** `skills/storescore` is the engine for Node and fetches only the recordings that a piece needs. After a change of the sound or of the catalog run its `build.sh`, else a file from the tool differs from the page.
- **The program as a server of the Model Context Protocol,** off until the person allows it, without a network port and without anything that deletes. See [docs/DESKTOP.md](docs/DESKTOP.md#ai-assistants). The same tools stand on the page for browsers with an assistant (WebMCP).
- **Left out:** a server in the cloud. It would cost money every month, and somebody would have to look after it.
- **Checked:** the tools, with a stand-in for the assistant, against the program and the page. Not checked: Claude's and ChatGPT's own programs, which need an account and a real computer.
