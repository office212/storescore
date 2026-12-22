# Listening tools

`tools/listen` gives an outside opinion on rendered music, from models other people trained. Development tool only: nothing of it is shipped.
**It cannot say that music is beautiful, or that a maqam is right.** It can say "closer to real recordings than before" and "these notes look aimless". The owner's ear decides.

## Use
```
tools/listen/setup                                      # once: environment and weights, about 5 GB, outside the repository
tools/listen/render_set <checkout or engine.jar> OUT    # fixed A/B set, set.txt; --only --styles --seeds --solo --break
tools/listen/judge A_DIR B_DIR [--only JAZZ]            # table per category, worst five
tools/listen/judge one.wav --pictures DIR               # scores and a one-page picture
LISTEN_RUN=validate.py tools/listen/judge A_DIR BROKEN_DIR   # repeat the validation below
```
Everything lives under `LISTEN_HOME`. Scores are cached by file content, so an interrupted run continues where it stopped. One model is in memory at a time (1 to 2 GB);
a run that is cut short prints an error and exits non-zero.

## What each column means
| Column | Validated for | Not for |
|---|---|---|
| **kinship**: closeness (CLAP embedding) to the nearest real recordings of the genre | sound, in eastern, jazz, classical, acoustic: real recordings by other artists beat v0.9.0 in 84 to 93% of pairs | notes: random pitches do not lower it. Klezmer, ambient, electronic: chance level, hidden |
| **real-synth**: "real instruments" against "cheap synthesizer" (CLAP) | sound: classical, acoustic, klezmer 88 to 92%; weak in jazz and eastern, 66 to 68% | notes; ambient and electronic, hidden. Reverb alone moves it by up to 6 |
| **human**: "expressive master" against "mechanical" (CLAP) | sound: eastern, classical, klezmer 93 to 94%; jazz, acoustic 70 to 76% | notes; ambient and electronic, hidden. Reverb alone moves it by up to 7 |
| **enjoy**: Audiobox Aesthetics, trained on human ratings | gross faults of sound: sine beeps and detuning found in 100%; real above ours in 68 to 93% | **notes: random pitches score the same as the original** |
| **tune bits**: surprise per lead note, lead alone (Anticipatory Music Transformer) | aimless melody: rises when the melody is shuffled (95% of pieces) or random (100%) | sound, rhythm, clash with the harmony, quarter tones, **and the owner's complaint about v0.9.0, see below** |
| **lead bits**: the same with the accompaniment known | tune against harmony: a tune a semitone off (95%), shuffled (86%), random (86%) | sound, rhythm, quarter tones |

Bits are an alarm for aimless notes, not a scale of beauty. A bare loop of 8 notes scores 1.97, so lower is not better without limit. Averages, tune bits / lead bits:
human folk tunes 3.54 / 3.54, quartets 4.29 / 4.36, piano pieces 4.66 / 4.95, v0.9.0 4.09 / 4.99.
**v0.9.0's Middle Eastern tunes score 3.53, the same as human tunes, although the owner heard them as disconnected. So good bits are no proof of good music; only bad bits mean something.**

One track is not evidence. Noise between seeds is 0.35 (tune bits) and 0.52 (lead bits); shuffling a whole melody costs about 0.6 and 0.7. Compare sets, not tracks.

`**` in the table counts seed noise only. With two styles in a category it speaks about those two styles, not about the category.
The first four columns mostly hear the instruments. When samples replace synthesis they leap, and that says nothing about composition; look at the bits and the pictures for that.

## Thrown out
- **"tune"** (CLAP, "beautiful memorable melody" against "random notes"). It notices damage (random notes 100%, timing 95%), but ranks real recordings *below* v0.9.0
  (jazz 19.1 against 26.9, klezmer 28.2 against 44.1), and added reverb alone lowers it by 3.4 on average. Brightness is not the cause: 6 dB of treble or midrange moved it by 1.6 at most. In `--json` only.
- Audiobox "production quality" and "usefulness": real recordings mostly score at or below our level. "Complexity" and CLAP "professional" separate real from ours, but prefer damaged pieces to whole ones.
- CLAP "in tune" and "pleasant" notice damage, but do not rank real recordings above ours in most genres. "Genre rank" notices nothing.
- `laion/larger_clap_music`: the published conversion is broken, all texts get one vector. `models.py` now refuses such a checkpoint.

## What nothing here hears
- **A wrong maqam.** With the lead's degrees moved into a wrong mode, no audio score reacts usefully; tune and lead bits rise in 70 and 82% of pieces, but that model knows only twelve notes.
  Quarter tones, ajnas, sayr, iqa' and nusach have to be checked in the score by someone who knows the tradition.
- **Groove.** Timing jitter of 90 ms raised "enjoy". The bits do not see it either.
- Form over minutes: scores look at 10 s windows, bits at about 340 notes.

## Validation, 2026-12-22, against v0.9.0
Left: chance that a real recording beats a v0.9.0 track of the matching categories (0.5 is a coin toss). Right: share of pieces where the original beats its damaged twin, and by how much in units of noise between seeds.
CE enjoy, CU usefulness, PC complexity, PQ production quality, melody "tune", kin kinship, notes_solo tune bits, notes_lead lead bits. "sine" has the same notes, so bits cannot differ.
```
score           noise | real beats A (new recordings)                                    | share of pieces where A beats the damage, (loss / noise)
                      |  acoustic  ambient classica  eastern electron     jazz  klezmer |           clash         detune         jitter         random        shuffle           sine      wrongmode
CE               0.19 |      0.81     0.38     0.82     0.82     0.23     0.68     0.93 |     0.73 ( 0.4)    1.00 ( 1.1)    0.23 (-0.6)    0.68 ( 0.0)    0.45 (-0.3)    1.00 (12.4)    0.86 ( 0.2)
CU               0.09 |      0.62     0.21     0.42     0.45     0.14     0.26     0.52 |     0.73 ( 0.4)    1.00 ( 0.9)    0.73 ( 0.3)    0.73 ( 0.3)    0.45 (-0.1)    1.00 (16.6)    0.77 ( 0.3)
PC               0.26 |      0.67     0.90     0.70     0.99     0.99     1.00     0.75 |     0.23 (-0.3)    0.05 (-0.5)    0.09 (-1.0)    0.14 (-0.9)    0.45 (-0.3)    0.82 ( 2.6)    0.41 (-0.1)
PQ               0.09 |      0.52     0.35     0.28     0.45     0.09     0.11     0.47 |     0.77 ( 0.6)    1.00 ( 1.4)    0.73 ( 0.8)    0.77 ( 0.8)    0.50 ( 0.0)    1.00 (13.8)    0.91 ( 0.5)
real_vs_synth    1.72 |      0.88     0.12     0.88     0.68     0.24     0.66     0.92 |     0.77 ( 0.6)    0.91 ( 1.4)    0.45 (-0.1)    0.73 ( 0.4)    0.55 ( 0.1)    0.91 ( 9.1)    0.64 ( 0.1)
tuned            1.79 |      0.40     0.29     0.59     0.87     0.03     0.05     0.35 |     0.86 ( 0.6)    1.00 ( 1.8)    0.82 ( 1.8)    0.95 ( 1.1)    0.59 ( 0.0)    1.00 ( 6.5)    0.77 ( 0.3)
melody           1.95 |      0.13     0.63     0.19     0.72     0.37     0.25     0.06 |     0.86 ( 0.6)    0.95 ( 1.3)    0.95 ( 2.1)    1.00 ( 1.6)    0.77 ( 0.3)    0.82 ( 5.1)    0.86 ( 0.3)
pleasant         2.88 |      0.48     0.21     0.56     0.75     0.45     0.63     0.42 |     0.73 ( 0.5)    1.00 ( 2.2)    0.86 ( 1.5)    0.91 ( 1.1)    0.68 ( 0.1)    0.86 ( 3.8)    0.68 ( 0.3)
human            2.09 |      0.76     0.27     0.94     0.94     0.48     0.70     0.93 |     0.68 ( 0.3)    0.95 ( 1.1)    0.73 ( 1.0)    0.64 ( 0.4)    0.59 ( 0.2)    1.00 ( 7.2)    0.73 ( 0.2)
pro              2.13 |      0.80     0.83     0.53     0.90     0.74     0.78     0.82 |     0.23 (-0.4)    0.18 (-0.6)    0.14 (-1.1)    0.18 (-0.6)    0.68 ( 0.1)    0.95 ( 6.9)    0.32 (-0.2)
kin              2.21 |      0.89     0.48     0.93     0.84     0.60     0.93     0.48 |     0.64 (-0.1)    0.59 ( 0.4)    0.45 ( 0.0)    0.55 (-0.1)    0.77 ( 0.2)    0.91 ( 6.8)    0.50 (-0.1)
genre_rank       1.18 |         -        -        -        -        -        -        - |     0.05 (-0.2)    0.23 (-0.0)    0.41 ( 0.2)    0.27 ( 0.2)    0.27 ( 0.2)    0.68 ( 2.7)    0.09 ( 0.0)
notes_solo       0.35 |         -        -        -        -        -        -        - |     0.50 (-0.2)    0.95 ( 1.1)    0.70 ( 0.7)    1.00 ( 3.7)    0.95 ( 1.8)    0.00 ( 0.0)    0.70 ( 0.4)
notes_lead       0.52 |         -        -        -        -        -        -        - |     0.95 ( 1.5)    0.73 ( 1.0)    0.68 ( 0.2)    0.86 ( 2.0)    0.86 ( 1.4)    0.00 ( 0.0)    0.82 ( 1.3)
notes_all        0.38 |         -        -        -        -        -        -        - |     0.82 ( 1.4)    1.00 ( 2.3)    0.73 ( 0.7)    1.00 ( 4.3)    0.68 ( 0.8)    0.00 ( 0.0)    0.77 ( 1.3)
```

## Sources
Models: Audiobox Aesthetics (Meta, CC BY 4.0); CLAP `larger_clap_music_and_speech` (LAION, Apache 2.0); Anticipatory Music Transformer `music-small-800k` (Stanford CRFM, Apache 2.0).
MERT, MuQ and the SymbTr makam scores were left out because their licences forbid commercial use.

Reference recordings: 112 excerpts of 30 s, listed with artist, licence and address in `tools/listen/references.tsv` (CC0, public domain, CC BY, CC BY-SA); mostly the Free Music Archive dataset, some archive.org.
Human scores: 98 from the music21 corpus. Neither is committed or shipped.
Weak spots: categories without references of their own borrow the nearest group (KIDS, OFFICE, WORLD acoustic; MEDITERRANEAN eastern; HOTEL, CAFE jazz; SEASONAL classical), so read their kinship loosely; 16 of the 21 eastern recordings are one Turkish folk ensemble, there is hardly any modern Arab takht and no hasidic singing; eleven klezmer and eastern ones are old 78s and count for kinship but not for the ranking.
Damaged versions cover 22 pieces, one seed each. "Ambient" and "electronic" references are human-made but themselves synthesised.
