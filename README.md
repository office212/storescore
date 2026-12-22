# StoreScore

Background music for shops and businesses, composed on the phone itself. Pick your kind of business, and original music starts. It works offline, all day, with no subscription and no royalties to pay for it.

*מוזיקת רקע לעסקים, שמולחנת בתוך הטלפון. בלי מנוי, בלי אינטרנט ובלי תמלוגים.*

![Choosing a business, now playing, a day program, the style catalog](docs/screenshots/main.png)
![Hebrew: home, instruments, day program, counter mode](docs/screenshots/hebrew.png)

## Install

Download the APK from the [latest release](https://github.com/office212/storescore/releases/latest), open it on the phone and allow the installation. Android 8 or newer. Updates are installed the same way.

## What it does

- **Two taps to music.** Open, choose your business type, and it plays. No account, no tutorial.
- **Runs the day for you.** Calm in the morning, livelier at noon, softer in the evening, a gentle fade at closing. Different days, short Fridays, closed Saturdays and holidays are all supported.
- **3,584 styles in 16 categories**, each with a 15-second sample. Middle Eastern styles use real maqamat with quarter tones; Hasidic and Jewish music is a category of its own.
- **343 instruments** you can swap, mute, solo or balance while the music plays.
- **Pieces of exactly the length you want**, from 1 minute to 4 hours, composed as one work with a real ending.
- **MP3 or WAV export with a licence certificate** in Hebrew and English.
- **Counter mode** (true black, dimmed), home screen widget, sleep timer, and lowering the music for calls.

## Is the music really mine to use?

Yes, in your business: in the shop, in advertisements and in videos. StoreScore composes it on your device from a number (the *seed*) and the settings you chose. The maker of StoreScore claims no copyright in it and no royalties for it. The certificate says so in plain language and lists every track, seed and duration.

The certificate states where the music came from. It is not legal advice, and it does not cover other music you play, such as radio or streaming.

![Certificates in English and Hebrew](docs/screenshots/certificate.png)

## How the music is made

1. A **style** is a recipe: scale or maqam, harmony, rhythm, tempo range, melody type, form, energy and instruments.
2. The **composer** turns a recipe, a seed and a length into a score: motifs that develop, phrases with cadences, voice leading, sections and movements. The same seed gives the same piece.
3. The **synthesizer** plays the score. Every sound is calculated by code in this repository; there are no recordings.
4. **Mastering** holds the loudness steady and the peaks under control.
5. Audio is rendered ahead of time, up to 90 seconds, so a slow moment on the phone is not heard.

### What the tests prove

| Promise | Checked by |
|---|---|
| Every catalog style renders, is valid, and differs audibly from every other one. The app shows only this proven count | `CatalogProofHeavyTest`, threshold measured by `EarPrintHeavyTest` |
| -14 LUFS ±0.5, true peak at or below -1 dBTP, exact length to the sample | `RealMusicHeavyTest`, `MasteringTest` |
| Four hours of store mode with no shared tunes between tracks | `RealMusicHeavyTest` |
| Crossfades of 4 to 8 seconds without a level jump | `CrossfadingSequenceTest` |
| Same seed, same piece | composer and synth tests |
| No internet permission | `MergedManifestTest` |
| Start time, kill, crash and reboot recovery | CI job `emulator`, on Android 14 and 16 |

What tests cannot prove: that the music is beautiful, and that every phone maker leaves the app alone. See [RELIABILITY.md](docs/RELIABILITY.md) for what has and has not been tried on real phones.

"Audibly different" is measured by a model of colour, movement, pitch and pulse, with all styles rendered from one seed. Styles from the same recipe are variations and sound related.

## Privacy

No internet permission, no accounts, no ads, no analytics. Everything stays on the device. Each permission is explained in [PERMISSIONS.md](docs/PERMISSIONS.md).

## Building

Needs JDK 17 or newer and the Android SDK (platform 36).

```
./gradlew :app:assembleDebug                         # app/build/outputs/apk/debug
./gradlew :engine:test :app:testDebugUnitTest        # quick tests
./gradlew :engine:heavyTest                          # catalog proof and long audio tests, 10 to 20 minutes
./gradlew -q :engine:cli --args="list oud"           # find a style
./gradlew -q :engine:cli --args="render cairo-cafe 7 180 renders/cairo.mp3"
```

**Releases:** pushing a tag such as `v1.0.0` builds a signed APK and bundle. The workflow needs the repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. No signing files are kept in the repository.

## Sources and licences

- Code: [MIT](LICENSE). It covers the program; the music you make with it is yours to use as described above.
- Sounds: all synthesised here, listed one by one in [SOUNDS.md](docs/SOUNDS.md).
- MP3 encoder: our own, with tables from the CC0 project minimp3. See [MP3.md](docs/MP3.md).
- Font: IBM Plex Sans Hebrew, SIL Open Font License 1.1 ([text](docs/licenses/IBMPlexSansHebrew-OFL.txt)).
- Libraries: AndroidX, Jetpack Compose, Media3, Glance, WorkManager, Kotlin and kotlinx, all Apache License 2.0.

Plans, decisions and test verdicts are in [PROGRAM.md](PROGRAM.md); the visual language is in [DESIGN.md](docs/DESIGN.md).
