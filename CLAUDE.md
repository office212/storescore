# Working on StoreScore

Read PROGRAM.md first. Contracts live in `engine/.../model`; change them only for a real need and mention it.

- `export ANDROID_HOME=/opt/android-sdk` locally (or set `sdk.dir` in `local.properties`).
- Fast loop: `./gradlew :engine:test`. Heavy audio proofs (`*Heavy*` classes): `./gradlew :engine:heavyTest`.
- App: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Desktop: `./gradlew :desktop:test`. It compiles the screens of `:app`; what only Android has goes into `Android*.kt` with a counterpart `Desktop*.kt` (docs/DESKTOP.md) and `Web*.kt`.
- Browser: `sh web/test/build.sh`, then the tests in `web/test` (docs/WEB.md). It compiles `:engine` and the screens for Kotlin/Wasm: no Java there except what `web/core/src/java` writes again.
- Randomness only through `Rng`. No wall clock in the engine; pass time in.
- The render loop must be cheap enough for a weak ARM phone: no allocation per sample or per block, no `sin()` per sample, float arrays.
- Every user-visible string exists in English and Hebrew. Layouts use start/end, never left/right.
- Comments explain why, briefly. No marketing claims that a test does not prove.
