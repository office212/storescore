# StoreScore design

## Concept: Inlay

**StoreScore looks like a piece of furniture that plays music.** Every picture is marquetry: flat pieces of veneer, each with its own
grain, cut to fit and joined by a fine seam. Every control is a part of a well-made audio device: a cap in an engraved bezel, a brass
fader on a ruled groove, a needle on a tape scale.

Why this fits: inlay belongs equally to an oud, a hotel lobby, a hi-fi cabinet and a cafe table. It is warm without being cute, and it is still.

What follows from it:

- **Pictures carry colour, the interface stays quiet.** Seventeen veneers appear only in covers and the flow field. The interface has one
  strong colour per theme.
- **By day stone, by night metal.** The main control is malachite in the light theme and brass in the dark one. Brass is the constant: it marks what is
  playing, what is now, and what a finger can move.
- **Pieces, not panels of glass.** No blur, no gradients behind text, no glow. Depth is a change of tone. Only things that float over scrolling content have a shadow.
- **Nothing follows the beat.** See Motion.

The logo is a striped shop awning whose stripes hang like a level meter: shop and sound in one shape.

## Colour

Code: `ui/theme/Color.kt`. Components read `StoreTheme.colors`, never a hex value. `ThemeTest` checks every text pair below for at least 4.5:1 and
control edges for at least 3:1.

| Token | Use | Light | Dark | Counter |
|---|---|---|---|---|
| background | the room | #E9EDE9 | #111513 | #000000 |
| surface | cards, rows | #F7F9F6 | #1C2320 | #000000 |
| raised | sheets, dialogs, mini player | #FFFFFF | #262E2A | #0E0D0B |
| recessed | search field, unselected chip, groove | #DCE2DD | #2B332F | #1A1814 |
| ink | text | #16211D | #EDEFEA | #B5A78B |
| inkMuted | secondary text | #4C5A54 | #AAB5AF | #8F846E |
| seam | decorative hairline | #CAD3CD | #313A35 | #231F19 |
| edge | outline of a control | #76857E | #75827B | #6E6553 |
| primary / onPrimary | the thing to do | #14574A / #FFFFFF | #E0B665 / #221704 | #9C7D47 / #000000 |
| primarySoft / onPrimarySoft | selected, live | #C9DED5 / #0B3B32 | #423822 / #F2D9A4 | #241D11 / #BBA06C |
| accent | brass as text or icon | #835400 | #E0B665 | #A98A50 |
| metal | brass as an object, never text | #B98A33 | #D0A550 | #8A6E3D |
| warningSoft / onWarningSoft | reliability warning | #F5E2BC / #4A2A00 | #41301A / #F8DFB4 | #241A0C / #C0A06A |
| danger, success | delete, done | #9E2B25, #1C6A45 | #F19A8E, #85CBA4 | #B87067, #6E9A7F |

Colour is never the only signal: a muted channel changes its icon, a live block has a border and the time line, a selected chip is announced.
Text never sits directly on a cover or on the flow field; put it on a surface.

## Covers

`CoverArt(CoverKey(category, id))`. The category decides the pattern, so a category is recognised before it is read; the id decides the cut, the scale and one of four sets of
five woods. The same id gives the same picture on every phone.

Cafe: saucers from above. Retail: herringbone. Spa: ripples. Hotel: arches. Office: desks. Kids: blocks. Middle Eastern: star and cross, the lattice of Damascene
inlay. Hasidic: flames. Mediterranean: sun over waves. Jazz: shifted slabs through a circle. Classical: sunburst. Lo-fi: sliced sun. Electronic: circuit arcs. Acoustic: a guitar
top. World: woven bands. Seasonal: a six-fold star.

`renderCover()` gives the same picture as a bitmap for the widget and the notification.

## Type

One family, **Heebo** (SIL OFL 1.1, text in `docs/licenses/Heebo-OFL.txt`), one variable file. Hebrew and Latin were drawn together, so mixed lines keep one colour. Its
digits all have the same width, so times do not jitter.

| Style | Size / line | Weight | Use |
|---|---|---|---|
| display | 40 / 46 | 600 | clock in counter mode, one figure per screen |
| headline | 28 / 34 | 600 | screen title at the top level |
| title | 20 / 26 | 600 | section, dialog, inner screen |
| titleSmall | 16 / 22 | 600 | names in rows and cards, buttons |
| body | 16 / 24 | 400 | reading |
| bodySmall | 14 / 20 | 400 | second line |
| label | 14 / 18 | 500 | chips, small facts |
| caption | 12 / 16 | 500 | rulers, navigation labels. Nothing is smaller |

Counter mode multiplies the scale by 1.2. Hierarchy is size and weight only: Hebrew has no capitals, so there is no all-caps text and no letter-spacing in either language.
Text boxes grow; no text has a fixed height. Everything is checked at 1.5 text size on a 360 dp phone.

## Space, shape, depth

- `Space`: 2, 4, 8, 12, 16, 24, 32, 48. Inside a component up to 12, between components 12 to 16, between sections 24. Screen margin 16.
- `Shape`: 6 for small covers and time blocks, 10 for cards, fields and buttons, 16 for dialogs, fully round only for chips and play buttons.
- `Elevation`: 0, 6 floating, 16 dialog.
- Touch targets are at least 48 dp. One exception: on a 360 dp phone the seven days share the width, about 47 dp each.
- From 600 dp use `StoreNavRail` instead of `StoreNavBar`, and more columns rather than wider cards.

## Icons

`StoreIcons`, our own set: 24 grid, 3 margin, one 1.75 stroke, round ends, like a line engraved in metal. Transport is solid because it is the one thing found by feel. Never mix in another set.
`StoreIcons.of(category)` and `StoreIcons.forBusiness(key)` return category icons.

## Motion

Damped, like a good knob: starts at once, settles softly, never bounces. Code: `Motion`.

| Token | ms | Use |
|---|---|---|
| QUICK | 120 | press, toggle, chip |
| STANDARD | 260 | play to pause, rows changing place |
| SLOW | 480 | sheets, screens, bezel lighting up |
| AMBIENT | 2400 | colours drifting when the music changes character |

Easing: `Settle` for arriving, `Leave` for going, `Drift` for ambient. Use `Motion.spec(...)`; it jumps to the end when animations are off in Android settings.

**Flow field.** Six strata of grain, one per frequency band. Rise takes about 1.6 s and release 4.5 s, so a single beat cannot be seen (tested). No zoom, no pulse, no flashing. At most 30 frames a
second, 10 in counter mode; it stops when the screen is off, the app is in the background, or it is scrolled away. With reduced motion it is a finished still picture.

## Hebrew and right to left

- Layout uses start and end only. Lists, navigation, volume faders, the length ruler and the day strip mirror: more is further along the reading direction, and morning is where reading starts.
- **Tape direction does not mirror**: previous, play, next and track position run left to right in both languages (`TapeDirection`). The play triangle never flips.
- Back, chevron and speaker icons mirror. Nothing else does.
- Times and numbers are left-to-right runs. Always build them with `TimeText` or wrap them in `ltr()`, otherwise "09:00–12:00" is shown backwards.
- The week starts on Sunday in Hebrew, and follows the region elsewhere.
- Hebrew day names are single letters with a geresh.

## Counter mode

For a phone that stays on the counter all day.

- Background is exactly #000000: those pixels are off.
- Everything lit is dim and warm. No white, no blue, no large filled area except the play cap.
- Wrap content in `BurnInShift`: it moves up to 14 dp once a minute through twelve places. Leave 16 dp free around it. The flow field drifts by itself.
- No fixed bars. Show the clock, the name of the music, the next change and one play button.
- The screen lowers the window brightness itself; the theme cannot.

## Voice

Speak like a good shop assistant: short, calm, concrete. Say what happens to the music.

- Use the owner's words: "music", "day", "closing time". Not "session", "render", "seed", "LUFS".
- A button says what it does: "Let it keep playing", not "OK".
- A problem names the consequence and the fix: "The phone may stop the music. Battery saving can close StoreScore while the screen is off."
- No exclamation marks, no praise, no jokes in errors. No claim that a test does not prove.
- English: sentence case. Hebrew: plain modern Hebrew, action nouns or infinitives on buttons ("להשאיר", "מחיקה"), so nobody is addressed as male or female. Numbers in digits.

## Checking

`capture(name, matrix) { ... }` in `app/src/test/.../testing/Screenshots.kt` writes `app/build/outputs/screenshots/<name>_<en|iw>_<light|dark|counter>_<small|normal|tablet>.png`.
`Matrix.Full` is the design gate: two languages, two themes, three sizes. `Gallery.kt` shows every component.
