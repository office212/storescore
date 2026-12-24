# Helping StoreScore

StoreScore is a community project for free use. Nobody sells it. Everything helps, and most of it needs no programming. Write in English or Hebrew, and be kind.

## Without programming

- **Record an instrument.** Oud, qanun and ney are the most wanted: today they are played from recordings of close relatives. Next come bouzouki, saz, buzuq, setar, tar, a flat-top steel guitar and a solo singing voice. [How to record](sounds/build/eastern/RECORDING.md). The recording must be your own and given under CC0 or CC BY 4.0. Open an issue first, so that we can agree on notes and format.
- **Listen.** If a style sounds wrong to somebody who knows the tradition, tell us the style, the seed (tap the number of a proposal on the Create page; it is also on the certificate) and the moment.
- **Try it on your phone for a whole day** and report how it went. [The test plan](docs/RELIABILITY.md) says what to look at. No maker's phone has been through it yet.
- **Read the texts.** Corrections to the Hebrew and English are welcome. [Translate](#translate) if you speak another language.

## Translate

The app speaks English and Hebrew. The words of the screens are in three files, close to 500 short texts:

1. Copy `strings.xml`, `strings_components.xml` and `strings_playback.xml` from [`app/src/main/res/values`](app/src/main/res/values) to a new folder beside it, named for your language: `values-ar`, `values-es`, `values-fr`.
2. Translate what stands between the tags. Keep marks such as `%1$s` and `%d`. Write short and plain, as you would speak to a shop owner.
3. Send a pull request, even if you do not program. All texts have to be there, because the build refuses a half-translated language.

**Connecting a new language** is a small change that anybody who programs can add: `LanguageChoice` and `AppLanguage`, the list in `Settings.kt`, and `res/xml/locales_config.xml`.

**What stays English for now:** names of styles, instruments and pieces, and the certificate. They exist only in English and Hebrew (`L10n` in the engine), and a third language there is a bigger step. Open the subject in your pull request before you translate them.

## With programming

Read [PROGRAM.md](PROGRAM.md) for the plan and the decisions, and [CLAUDE.md](CLAUDE.md) for the short rules of the code. Then:

```
./gradlew :engine:test
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :desktop:test         # the same screens as a program for computers, see docs/DESKTOP.md
sh web/test/build.sh            # the same screens as a page in a browser, and how to test it: docs/WEB.md
./gradlew :engine:heavyTest     # catalog and long audio, when sound or composers change
```

- Every text exists in English and Hebrew, and layouts work in both directions.
- No internet permission, no accounts, no tracking. This does not change.
- The music of 1.0 was approved by ear. `MusicStaysTest` fails when the notes change. A change can be right: say why, add renders from before and after, and expect them to be listened to.
- New sounds need a source, an author and a licence that allows everybody to use and pass them on, business included. They are listed in [SOUNDS.md](docs/SOUNDS.md).

Code you send is published under the [MIT licence](LICENSE).
