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
```

Rules that keep the promises true:
1. All randomness goes through `Rng`. Same request, same samples.
2. `Piece.events(i)` is a pure function. Any section can be composed without the ones before it. Resume after process
   death, seek and live instrument swap all rest on this.
3. Playback only reads a buffer. A producer thread renders ahead. A mixer change re-renders from just ahead of the playhead and crossfades in.
4. No INTERNET permission.

## Waves

| Wave | Content | Gate |
|---|---|---|
| 0 | Scaffold, contracts, CI, release workflow | CI green |
| 1 | Synth and instruments; composer; mastering, buffer, MP3; sessions and scheduling; design system | unit tests, first renders |
| 2 | Catalog and presets with proof; playback service; screens; certificate and export | catalog proof, screenshots, renders per category |
| 3 | **Reliability**: foreground service, OEM guidance, crash/process-death/boot recovery, watchdog, emulator tests in CI | kill tests on emulator; OEM matrix documented |
| 4 | Widget, media notification, counter mode, visual polish | **design QA gate** |
| 5 | Listening tuning, README, sound licences, release | definition of done |

**Design QA gate (every batch):** screenshots in Hebrew and English, dark and light, three sizes, looked at one by one, verdict logged below.

**Listening gate (every batch):** two real renders, inspected, verdict logged below.

### What "listen" means here, honestly

The coding agent has no ears. It inspects renders through spectrograms, pitch tracks, onset timing, loudness curves and
score review. That finds wrong notes, wrong tuning, clicks, mud, level jumps and mechanical repetition. It does **not** establish that the music is
beautiful. Every log entry says "inspected", never "listened", and human listening by the owner stays an open gate until a person has done it.

The same applies to phones: this environment has no Samsung or Xiaomi hardware. Emulator results are reported as emulator results.

## Numbers enforced by tests

-14 LUFS +-0.5, true peak <= -1 dBTP, crossfade 4 to 8 s, exact duration to the frame, first audio < 2 s, no recognisable repeat in 4 h,
UI style count == proven count.

## Decisions

- Synthesis is our own code; no samples are shipped. That removes sound licensing risk entirely.
- MP3: our own encoder, with tables taken from CC0 minimp3, instead of LGPL LAME.
- UI font: Heebo (SIL OFL 1.1), bundled.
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
