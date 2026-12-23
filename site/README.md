# The landing page

`site/build.py` puts it together in `build/site`; the workflow `Pages` does the same on every change on `main` and publishes it. Light, colours, fonts, instrument drawings, sounds and counts are read from the app, never typed in here.

Downloads: `RELEASE` in `build.py` names the version that the links lead to. Change it after the files are published, not before. `img/computer-*.webp` are photographs that the installed program took of itself on a Mac (`--selftest`).

The music: `tracks.txt` names the pieces, `Tracks.java` renders them from the engine (`java -cp ENGINE site/Tracks.java site/tracks.txt OUT`, run in `engine/`), and the results stand in `audio/` as `ID.mp3` (160 kbit/s) with `ID.json`. `ID.old.mp3` is the same style and seed from v0.9.0. Render them again from the released code before each release.
