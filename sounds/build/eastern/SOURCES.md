# Eastern instruments: what each one is made of

Checked on 2026-12-22. Rule: the people who played or produced the recording released it themselves, under CC0 or CC BY.

## What each instrument is

| Id | What it is |
|---|---|
| kit_darbuka | **Real darbuka.** Two recorded strengths, two takes each; the middle layer and further takes are derived. The slap is layered with a second real darbuka. The roll is assembled from single strokes. |
| eastern_violin | **Real** solo violin, three strengths, low strings preferred. Slow tuning drift removed. |
| eastern_strings | **Real** violin and viola sections, two strengths, two keys' takes laid together, plus two solo violins. |
| klezmer_clarinet, accordion | **Real**, three strengths. |
| kit_riq | **Real relatives:** frame drum with jingles, raised 1-2 semitones, and headed classical tambourine. One recorded strength; softer layers are derived. |
| kit_frame_drums | **Real** hand drums. The daf's rings are real jingles layered on. The bendir's snare buzz is modelled. |
| kit_davul | **Built** from a real bass drum, small frame drum and stick. |
| kemenche | **Real violin, reshaped** with a small fiddle's nasal resonances (set by hand, not measured). |
| ney | **Real flute tone and breath, rebuilt** to the balance of an end-blown reed (set by hand, not measured). |
| oud_built | **Built** from real plucked strings of other instruments; level, ring, stiffness and pick noise per partial set to numbers measured on real oud notes. |
| qanun | **Built** from real plucked zither strings, three per note. Compared by measurement with a qanun recording that is not shipped. |
| saz, buzuq, bouzouki, santur | **Built** from real strings of related instruments, laid as that instrument's courses. |
| oud | Real, but **rights are weak. Not cleared, not for shipping** (see below). |

## Sources that are used

| Source | Who released it | Licence | Used in |
|---|---|---|---|
| [VCSL](https://github.com/sgossner/VCSL) (Darbuka, Frame Drum, Bass Drum 1, Rope Snare, Tambourines, Dan Tranh, Strumstick, Folk Harp) | Versilian Studios, the producer | CC0 1.0 | darbuka, riq, frame drums, davul, oud_built, qanun, saz, buzuq, bouzouki, santur |
| [VSCO 2 Community Edition](https://github.com/sgossner/VSCO-2-CE) (violin, sections, clarinet) | Versilian Studios, the producer | CC0 1.0 | violin, strings, clarinet |
| [TinySOL](https://zenodo.org/record/3685367) (violin, clarinet, accordion, flute) | Cella, Ghisi, Lostanlen, Lévy, Fineberg, Maresz (Ircam), the producers | CC BY 4.0 | violin, strings, clarinet, accordion, kemenche, ney |
| [TamTam44](https://archive.org/details/tamtam44old) (darbuka) | One Laptop per Child TamTam project, the producer | CC BY 3.0 | darbuka |
| [Open Path Music 44 V1](https://archive.org/details/OpenPathMusic44V1) (tambourines, finger cymbals) | Open Path Music for One Laptop per Child, the producer | CC BY 3.0 | riq, sagat in all four kits |
| [Boulanger TamTam replacements](https://archive.org/details/BoulangerTamTamReplacements) (hammered dulcimer) | Richard Boulanger and students, Berklee College of Music, the producers | CC BY 3.0 | santur |
| [Bęben obręczowy, uderzenia pojedyncze](https://commons.wikimedia.org/wiki/File:B%C4%99ben_obr%C4%99czowy_uderzenia_pojedyncze.flac) | Swietliste, own work, 2024 | CC0 1.0 | riq, frame drums |

CC BY requires the credit to be shown in the app: name, title, link, licence, and that the sounds were changed. The texts are in every `manifest.json`.

## Not shipped

- Radio Aporee field recordings of oud (Bahrain 55719, Bologna 59781) and santur (Berlin 66505, Tehran 53920): marked Public Domain by the person who recorded them, but the players' permission is not documented. The oud recordings served for measuring; the folder `oud` stays for comparison only.
- Noorits.mp3 (qanun, Wikimedia Commons, uploaded by a third party): measured, no sound used.
- Freesound: its robots.txt bars automated clients of this kind, so nothing was fetched. 160461 ("Oud", CC0) also does not say who played it; the uploader describes looped sampler material.
- Share-alike or non-commercial recordings, "royalty-free" packs and uploads without a named author: not used.

## Rebuilding

Environment: `CC0LIBS` (folder holding `vcsl` and `vsco-2-ce`), `RAW` (output folder). Run in a work folder with downloads under `dl/` and an `out/` folder, for example `python3 -I <here>/qanun.py`. Needs numpy, scipy, soundfile and gcc. `dt.py` lists the zither notes first. `mine.py`, `oudsel.py` and `oudmeas.py` measure the ouds. `finish.py <id>` is the last step for the built plucked instruments (pick level, takes that miss their key). `check.py <id>` prints how far every partial of every take is from its key. For a new recording by a player see `RECORDING.md`.
