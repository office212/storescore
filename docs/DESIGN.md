# StoreScore design

## Concept: Daylight

**Light falls into the shop through a window, and the music decides how.** Every genre has a window of its own: lattice for Middle Eastern music, a stage
curtain with a spotlight for classical, blinds for jazz, water for a spa, leaves for acoustic, a shop front with its lettering for retail. The app has no pictures
besides this light, and it needs no other: the light is hero, cover, widget and lock screen in one.

What follows from it:

- **The wall is the page.** Text stands on the wall itself, large and light. There are few cards, no glass, no outlines where space will do.
- **One light per moment.** The whole interface takes its colours from the light that is falling now. When the music changes genre, the room changes with it.
- **Lamplight first.** The app opens in the dark theme. The light theme is another time of day, not a paler copy: afternoon sun on clean plaster.
- **Ink for action.** What can be pressed is a pill or a disc in ink. Colour is left to the light, so nothing competes with it.
- **The line is the tune.** Where other players draw decoration, StoreScore draws the leading voice of the piece as it was composed, rests included. It can be taken hold of: a tap or a
  sideways drag leads to another place in the piece. The dot grows while it is held, and the time before the line is that of the finger; the music follows when it is let go.
- **Nothing follows the beat.** See Motion.

The mark is that window on the wall, with the shadow of a note in it.

## Light

Code: `ui/theme/LightWorlds.kt` (sixteen worlds, four colours by night and four by day), `ui/visual/LightField.kt` (living), `CoverArt.kt` (still), `CounterLight.kt`.

| Colour of a world | Night | Day |
|---|---|---|
| shade | the unlit wall | the colour of the shadow in the light |
| light | close to the window | the sun itself |
| glow | far away, warm edges | the reflected edge |
| bounce | wall next to the light | the plaster that text stands on |

How a picture is made: the window is a distance field (`res/drawable-nodpi/light_*.png`), so its edge can be sharp near the source and soft far away. A second channel
holds what stands in front of the window and sways. Added to it: a beam, a double reflection, plaster grain, dust.
`LightProgram` does this on the graphics chip (Android 13 and later); `LightPainter` is the same calculation in Kotlin, for covers, widget, notification and older phones, which paint a small
picture every second and a half and fade between them. `LightTest` compares both.

**What the music moves.** Six frequency bands from the player: low notes widen the glow, middle ones stir air and water, high ones make dust glitter. Rise takes about 1.6 s and release 4.5 s, so a
single beat cannot be seen (tested). No zoom, no pulse, no flash. The moving picture is computed at about half resolution, at most 30 times a second. It stops when the screen is off, the app is
in the background or the light is scrolled away, and comes to rest 24 s after the music stops. With animations turned off in Android it is one finished still picture.

**Text on light.** Never a box behind text. The light itself is dimmed where text stands: `calmTop` and `calmBottom` in `LightField`, a shade at the foot of `Poster`.

## Colour

Code: `ui/theme/Color.kt`. Components read `StoreTheme.colors`, never a hex value. Every token is derived from the light of the room, so 16 worlds x 2 themes follow one rule. `ThemeTest` checks all of
them for at least 4.5:1 for text and 3:1 for the edge of a control.

| Token | Use |
|---|---|
| background, surface, raised, recessed | the wall, panels on it, things above panels, things pressed into it |
| ink, inkMuted | text; second line |
| seam, edge | decorative hairline; outline of a control |
| primary, onPrimary | the thing to do: ink, with wall-coloured writing |
| primarySoft, onPrimarySoft | where the light falls: chosen, live |
| accent | the light as text or icon: "now", favourite |
| metal | the light as a line or mark, never text |
| warning, danger, success, scrim | as named |

`InLight(category)` gives a part of a page the light of another genre. `Lamplit` is for words on a cover, which is always a night picture.

## Type

One family, **IBM Plex Sans Hebrew** (SIL OFL 1.1, text in `docs/licenses/IBMPlexSansHebrew-OFL.txt`), five weights. Hebrew and Latin were drawn together. Digits have one width, so times do not jitter.
The widget and the media notification are drawn by Android with the phone's own font: neither `RemoteViews` nor the system's media controls take a font from the app.

| Style | Size / line | Weight | Use |
|---|---|---|---|
| hero | up to 58, fitted | 300 | the name of the music (`HeroTitle`: as large as the words allow, never breaking one) |
| display | 54 / 56 | 300 | clock, one figure per screen |
| headline | 32 / 38 | 300 | page titles and sections |
| title | 20 / 26 | 500 | dialog, inner page |
| titleSmall | 17 / 23 | 500 | names in rows, buttons |
| body | 16 / 24 | 400 | reading |
| bodySmall | 14 / 20 | 400 | second line |
| label | 14 / 18 | 600 | chips, small facts |
| caption | 13 / 17 | 500 | rulers, navigation. Nothing is smaller |

Large is light, small is firm. No all-caps, no letter-spacing: Hebrew has no capitals and both scripts lose by it. No text has a fixed height; screens are checked at 1.5 text size on a 360 dp phone.

## Space, shape, depth

- `Space`: 2, 4, 8, 12, 16, 24, 32, 48. Within a component up to 12, between components 12 to 16, between sections 24 and more.
- `Shape`: a thing is either a panel with a slightly softened corner (4, 8, 12) or a pill or disc a finger presses. Nothing in between.
- Depth is tone. Only what floats over scrolling content has a shadow.
- Touch targets are at least 48 dp. One exception: on a 360 dp phone the seven days share the width, about 47 dp each.
- From 600 dp a rail replaces the bottom bar, and there are more columns rather than wider cards.

## Icons and instruments

`StoreIcons`, our own set: 24 grid, one 1.5 stroke, round ends. Transport is solid, because it is found by feel. Never mix in another set.

`InstrumentArt` draws every instrument of the bank in one style: a silhouette with fittings, opening and strings, on a shelf. The chosen ones stand in the light; the others wait in the shade.

## Motion

Light when a door opens: at once, then ever slower until it rests. No bounce, no overshoot. Code: `Motion`.

| Token | ms | What moves and why |
|---|---|---|
| QUICK | 120 | answers to a finger: press, toggle, chip |
| STANDARD | 260 | one state into another: play to pause, rows changing place |
| SLOW | 480 | things arriving: sheets, pages, the tune drawing itself |
| AMBIENT | 2400 | one light giving way to another |

Easing: `Settle` for arriving, `Leave` for going, `Drift` for light. Use `Motion.spec(...)`; it jumps to the end when animations are off in Android settings.

## Hebrew and right to left

- Layout uses start and end only. Lists, navigation, volume faders, the length ruler and the day strip mirror: more is further along the reading direction, and morning is where reading starts.
- **Tape direction does not mirror**: previous, play, next and track position run left to right in both languages (`TapeDirection`), also under a finger and for the arrow keys. The play triangle never flips.
- Back, chevron and speaker icons mirror. Nothing else does.
- Times and numbers are left-to-right runs. Always build them with `TimeText` or wrap them in `ltr()`, otherwise "09:00–12:00" is shown backwards.
- The week starts on Sunday in Hebrew, and follows the region elsewhere.
- Hebrew day names are single letters with a geresh.

## Counter mode

For a phone that stays on the counter all day, read from the door.

- The background is exactly #000000: those pixels are off. Everything lit is dim and warm; no white, no blue.
- A clock as wide as the phone, the name of the music, the next change, one button.
- `CounterLight`: the light of the genre on a black wall, one picture a minute, wandering. Nothing is drawn between two pictures.
- `BurnInShift` moves words and button up to 14 dp once a minute through twelve places.
- The screen lowers the window brightness itself and raises it for eight seconds after a touch.

## Voice

Speak like a good shop assistant: short, calm, concrete. Say what happens to the music.

- Use the owner's words: "music", "day", "closing time". Not "session", "render", "seed", "LUFS".
- A button says what it does: "Let it keep playing", not "OK".
- A problem names the consequence and the fix: "The phone may stop the music. Battery saving can close StoreScore while the screen is off."
- No exclamation marks, no praise, no jokes in errors. No claim that a test does not prove.
- English: sentence case. Hebrew: plain modern Hebrew, action nouns or infinitives on buttons ("להשאיר", "מחיקה"), so nobody is addressed as male or female. Numbers in digits.

## Drawings

Windows and instruments are drawn by code, so they can be changed and are ours. In an empty folder, with the scripts of `docs/design` and `res/font/plex_bold.ttf` copied into it:

1. `instruments.py` writes `instr.json` and a page to look at.
2. `instruments_export.py <file>` writes `res/raw/instruments.txt`. It needs `ids.txt`: the lines of the instrument bank that name instruments.
3. `windows.py`, then `windows_bake.py` (needs numpy, Pillow, SciPy and Playwright) write the distance fields `light_*.png`.

## Checking

`capture(name, matrix) { ... }` in `app/src/test/.../testing/Screenshots.kt` writes `app/build/outputs/screenshots/<name>_<en|iw>_<light|dark|counter>_<small|normal|tablet>.png`.
`Matrix.Full` is the design gate: two languages, two themes, three sizes. `Gallery.kt` shows every component and all sixteen lights.

## How a sound is made

A small mark under every instrument on the shelves says it: full, played from recordings of the instrument; half, from recordings of a close relative; empty, computed. The marks differ in shape, not only in colour, a screen reader says the word, and a legend stands once above the shelves. Holding an instrument opens "About this sound". The kind is read from the beginning of `InstrumentInfo.source`, and `SoundKindTest` holds the two together.

## A phone on its side

Height is what is missing, so nothing is stacked that can stand side by side: light beside words, search beside its chips, the chosen band beside the shelves, the week beside its title. `SizesTest` opens every page on a small phone, a phone on its side and a tablet both ways.
