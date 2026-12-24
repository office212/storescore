# How StoreScore works

The details behind the [README](../README.md): how a piece is made, what is tested, every sound example, how to build and where everything comes from.

## How the music is made

1. A **style** is a recipe: scale or maqam, harmony, rhythm, tempo, kind of melody, form, energy and players.
2. One of three **composers** (maqam, Jewish, western) turns recipe, seed and length into a score: motifs that return and develop, phrases that answer each other, cadences, sections and movements.
3. The **sampler** plays recorded instruments, with several takes and strengths where the recordings have them; the **synthesizer** plays the rest.
4. **Mastering** holds the loudness steady and the peaks under control. Audio is rendered up to 90 seconds ahead, so a slow moment on the phone is not heard.

### What the tests prove

| Promise | Checked by |
|---|---|
| Every catalog style renders, is valid, and differs audibly from every other one. The app shows only this proven count | `CatalogProofHeavyTest`, threshold measured by `EarPrintHeavyTest` |
| -14 LUFS ±0.5, true peak at or below -1 dBTP, exact length to the sample | `RealMusicHeavyTest`, `MasteringTest` |
| Four hours of store mode with no shared tunes between tracks | `RealMusicHeavyTest` |
| Crossfades of 4 to 8 seconds without a level jump | `CrossfadingSequenceTest` |
| Another place in the piece: no gap, no jump in loudness, and everything after it as planned | `SeekTest`, `HeardTest`; in the browser `place.js` and `hand.js` |
| Music that cannot be made is tried again until it comes, somebody stops it, or the shop closes | `TryAgainTest`, `PlaybackServiceTest`; in the browser `place.js` |
| Same seed, same piece; the notes stay those of 1.0 | composer and synth tests, `MusicStaysTest` |
| No near-silence inside a piece, and chosen players keep the tune | `DropoutHeavyTest`, `RecipeTest` |
| No internet permission | `MergedManifestTest` |
| Start time, kill, crash and reboot recovery | CI job `emulator`, on Android 14 and 16 |

What tests cannot prove: that the music is beautiful, and that every phone maker leaves the app alone. The music was listened to and approved by the project's owner, on a phone; musicians of each tradition are welcome to judge it. See [RELIABILITY.md](RELIABILITY.md) for what has and has not been tried on real phones.

"Audibly different" is measured by a model of colour, movement, pitch and pulse, with all styles rendered from one seed. Styles from the same recipe are variations and sound related.

## Every example

The [landing page](https://office212.github.io/storescore/) plays pieces straight from the app, and lets you switch between version 0.9.0 and the music of today. The same pieces as files:

**Pick the band, get proposals.** Two choices, the first four proposals of each, nothing left out:

| | Style | Players | Plays | |
|---|---|---|---|---|
| Evening in the Spice Market | Cairo Cafe | oud, qanun, darbuka | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/east-0.mp3) |
| An Hour in the Courtyard | Cairo Cafe | oud, qanun, darbuka | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/east-1.mp3) |
| Ripe Pomegranates in Autumn | Cairo Cafe | oud, qanun, darbuka | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/east-2.mp3) |
| Song for a Desert Night | Cairo Cafe | oud, qanun, darbuka | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/east-3.mp3) |
| Quiet Hours at the Window Table | Corner Piano | grand piano, violin, cello | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/cafe-0.mp3) |
| Morning by the Bakery | Corner Piano | grand piano, violin, cello | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/cafe-1.mp3) |
| Conversation at the Corner Café | Corner Piano | grand piano, violin, cello | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/cafe-2.mp3) |
| Easy Silence under the Awning | Corner Piano | grand piano, violin, cello | 0:50 | [▶ MP3](https://office212.github.io/storescore/audio/cafe-3.mp3) |

**The same style and seed, before and now.** Six examples, picked by hand:

| Style | Players | Now | 0.9.0 |
|---|---|---|---|
| Wedding Joy | brass section, clean electric guitar, string orchestra, fingered electric bass, acoustic drum kit | [▶ now](https://office212.github.io/storescore/audio/wedding.mp3) | [▶ before](https://office212.github.io/storescore/audio/wedding.old.mp3) |
| Dveykus Nigun | viola, string orchestra, cello | [▶ now](https://office212.github.io/storescore/audio/nigun.mp3) | [▶ before](https://office212.github.io/storescore/audio/nigun.old.mp3) |
| Taqsim at Dusk | arabic ney, cello, fretless bass | [▶ now](https://office212.github.io/storescore/audio/dusk.mp3) | [▶ before](https://office212.github.io/storescore/audio/dusk.old.mp3) |
| String Quartet | violin, viola, cello | [▶ now](https://office212.github.io/storescore/audio/quartet.mp3) | [▶ before](https://office212.github.io/storescore/audio/quartet.old.mp3) |
| Cocktail Lounge | vibraphone, tine electric piano, upright bass, brush kit | [▶ now](https://office212.github.io/storescore/audio/lounge.mp3) | [▶ before](https://office212.github.io/storescore/audio/lounge.old.mp3) |
| Blue Ballad | tenor saxophone, grand piano, upright bass, brush kit | [▶ now](https://office212.github.io/storescore/audio/ballad.mp3) | [▶ before](https://office212.github.io/storescore/audio/ballad.old.mp3) |

Everything there can be made again from this repository: same style, same players, same seed, same piece.

## Is the music really mine to use?

Yes, in your business: in the shop, in advertisements and in videos. The app composes it on your device from a number (the *seed*) and your choices. The maker of StoreScore claims no copyright in it and asks no royalties for it. The recordings of single notes that it plays with are under licences that allow business use.

The certificate says so in plain words, in Hebrew and English, and lists every piece. It states where the music came from. It is not legal advice, and it does not cover other music you play, such as radio or streaming.

## Permissions

No internet permission, no accounts, no ads, no analytics. Everything stays on the device. Each permission is explained in [PERMISSIONS.md](PERMISSIONS.md).

## Building

Needs JDK 17 or newer and the Android SDK (platform 36).

```
./gradlew :app:assembleDebug                         # app/build/outputs/apk/debug
./gradlew :engine:test :app:testDebugUnitTest        # quick tests
./gradlew :engine:heavyTest                          # catalog proof and long audio tests, 10 to 20 minutes
./gradlew -q :engine:cli --args="list oud"           # find a style
./gradlew -q :engine:cli --args="render cairo-cafe 7 180 renders/cairo.mp3"
```

The program for Windows, macOS and Linux and the page for browsers are built from the same sources: [StoreScore on a computer](DESKTOP.md), [StoreScore in a browser](WEB.md).

**Releases:** pushing a tag such as `v1.0.0`, or publishing a pre-release with such a tag on GitHub's release page, builds a signed APK and bundle, and the installers for computers. The workflow needs the repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. No signing files are kept in the repository.

## Sources and licences

- Code: [MIT](../LICENSE). It covers the program; the music you make with it is yours to use as described above.
- Sounds: recordings under CC0, public domain, CC BY 4.0 or equally free terms, and synthesis from this repository. Every source, author and licence is in [SOUNDS.md](SOUNDS.md).
- Drawings, light and icons: made for StoreScore, MIT.
- MP3 encoder: our own, with tables from the CC0 project minimp3. See [MP3.md](MP3.md).
- Font: IBM Plex Sans Hebrew, SIL Open Font License 1.1 ([text](licenses/IBMPlexSansHebrew-OFL.txt)).
- Libraries: AndroidX, Jetpack Compose, Media3, Glance, WorkManager, Kotlin and kotlinx, all Apache License 2.0.

Plans, decisions and test verdicts are in [PROGRAM.md](../PROGRAM.md); the visual language is in [DESIGN.md](DESIGN.md).

The pictures of the README are painted by [readme/make.js](readme/make.js) from the app's own light, drawings and screens.
