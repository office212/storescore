# Sounds

3 of 343 instruments are played from recordings of real instruments, 340 are synthesised by the code in `engine/src/main/kotlin/com/storescore/engine/synth`. The last column of the tables says which, and for a recording what was recorded: an instrument that borrows the recording of a relative says so. Trade names are not used to claim any origin.

Every recording is free for commercial use and redistribution: CC0, public domain, Creative Commons Attribution, or equally free terms, named below. Texts and proofs are in [licenses](licenses). The scripts that turn the recordings into the packs of `sounds/packs` are in `sounds/build`.

This file is generated from `SynthBank` and the pack descriptions; `SynthBankTest` fails when it is out of date. Regenerate it with `SynthTool docs`.

## Recordings

| Pack | Played by | Source | Author | Licence | Changes |
|---|---|---|---|---|---|
| `grand_steinway` | `grand_piano` | [Versilian Community Sample Library](https://github.com/sgossner/VCSL) | Versilian Studios (Sam Gossner) and contributors | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | selected, trimmed, tuned by measurement, levelled, looped where held, re-encoded |
| `upright_bass` | `upright_bass` | [Meatbass](https://github.com/sfzinstruments/karoryfer.meatbass) | Karoryfer Samples | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | selected, trimmed, tuned by measurement, levelled, looped where held, re-encoded |
| `violin` | `violin` | [VSCO 2: Community Edition](https://github.com/sgossner/VSCO-2-CE) | Versilian Studios (Sam Gossner); upright piano: Ivy Audio (Simon Dalzell) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | selected, trimmed, tuned by measurement, levelled, looped where held, re-encoded |

## Instruments

343 instruments in 13 categories. Ranges are MIDI note numbers.

### Piano and Keys (37)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `grand_piano` | Grand Piano | פסנתר כנף | 24-103 | Recorded: Steinway B grand piano, 43 notes in three dynamics with key releases |
| `concert_grand` | Concert Grand | פסנתר כנף קונצרטי | 21-106 | Modal piano model: long strings, open lid, slow decay |
| `bright_piano` | Bright Pop Piano | פסנתר פופ בהיר | 24-103 | Modal piano model: hard hammers and forward top end |
| `soft_piano` | Soft Piano | פסנתר רך | 28-96 | Modal piano model: gentle touch with the soft pedal |
| `felt_piano` | Felt Piano | פסנתר לבד | 28-91 | Modal piano model: strings muted by a strip of felt, close and dark, audible action |
| `upright_piano` | Upright Piano | פסנתר עומד | 26-100 | Modal piano model: short strings and a boxy case |
| `honky_tonk` | Honky-tonk Piano | פסנתר הונקי טונק | 33-96 | Modal piano model: saloon upright with strings drifting apart |
| `tack_piano` | Tack Piano | פסנתר נעצים | 33-96 | Modal piano model: metal tacks in the hammers |
| `parlour_piano` | Old Parlour Piano | פסנתר סלון ישן | 31-93 | Modal piano model: worn felt, slightly loose tuning, wooden room tone |
| `lofi_piano` | Lo-fi Tape Piano | פסנתר לו-פיי | 31-93 | Modal piano model: piano through a worn tape: wobble, saturation, rolled-off top |
| `muted_piano` | Palm-muted Piano | פסנתר עם מיתרים עמומים | 28-88 | Modal piano model: strings damped by hand, short and woody |
| `prepared_piano` | Prepared Piano | פסנתר מוכן | 33-90 | Modal piano model: stylised: bolts and paper on the strings buzz lightly |
| `electric_grand` | Electric Grand | פסנתר כנף חשמלי | 28-100 | Modal piano model: piano strings heard by pickups, no soundboard |
| `toy_piano` | Toy Piano | פסנתר צעצוע | 53-96 | Modal percussion model: small steel rods hit by plastic hammers |
| `rhodes` | Tine Electric Piano | פסנתר חשמלי רודס | 28-96 | Electromechanical model: struck tine through a magnetic pickup, stereo tremolo |
| `rhodes_bright` | Bright Stage Electric Piano | פסנתר חשמלי בהיר | 28-98 | Electromechanical model: tine close to the pickup, strong bell |
| `rhodes_mellow` | Mellow Suitcase Piano | פסנתר חשמלי עמום | 28-90 | Electromechanical model: tine far from the pickup, round and dark |
| `wurli` | Reed Electric Piano | פסנתר חשמלי וורליצר | 33-96 | Electromechanical model: steel reed with electrostatic pickup, mono tremolo |
| `wurli_dirty` | Driven Reed Piano | וורליצר מלוכלך | 33-91 | Electromechanical model: the reed piano pushed into its small amplifier |
| `fm_piano` | Digital Electric Piano | פסנתר דיגיטלי FM | 33-100 | Two-operator FM, in the manner of 1980s digital pianos |
| `clavinet` | Clavinet | קלווינט | 33-88 | Modal string model: strings struck by rubber tangents, two pickups, tight damping |
| `harpsichord` | Harpsichord | צ'מבלו | 29-88 | Modal string model: quill plectra, no touch dynamics, jack noise |
| `harpsichord_octave` | Harpsichord with Octave Stop | צ'מבלו עם אוקטבה | 29-84 | Modal string model: 8' and 4' strings together |
| `harpsichord_lute` | Harpsichord, Lute Stop | צ'מבלו עמום | 29-84 | Modal string model: strings touched by buff leather |
| `clavichord` | Clavichord | קלוויקורד | 36-86 | Modal string model: brass tangents, tiny soundboard, hand vibrato |
| `organ_jazz` | Jazz Organ | אורגן ג'אז | 36-96 | Synthesised tone: drawbars 888, key click, fast rotary speaker |
| `organ_ballad` | Ballad Organ, Slow Rotor | אורגן בלדה | 36-96 | Synthesised tone: soft drawbars, slow rotary speaker |
| `organ_gospel` | Gospel Organ | אורגן גוספל | 36-96 | Synthesised tone: all drawbars out, light overdrive |
| `organ_percussive` | Percussive Organ | אורגן פרקוסיבי | 36-96 | Synthesised tone: third-harmonic percussion over two drawbars |
| `organ_church` | Church Organ | אורגן כנסייה | 36-96 | Synthesised tone: principal chorus with pipe chiff and wind |
| `organ_flute` | Organ, Flute Stops | אורגן, קול חליל | 36-96 | Synthesised tone: stopped wooden pipes |
| `organ_reed` | Full Organ with Reeds | אורגן מלא | 36-91 | Synthesised tone: principals, mixtures and trumpet stop |
| `harmonium` | Harmonium | הרמוניום | 41-84 | Synthesised tone: free reeds on hand-pumped wind |
| `accordion` | Accordion | אקורדיון | 48-93 | Synthesised tone: three reeds per note in musette tuning, bellows |
| `accordion_dry` | Tango Bandoneon | בנדונאון | 43-91 | Synthesised tone: two reeds in octaves, dry tuning, dark box |
| `melodica` | Melodica | מלודיקה | 53-89 | Synthesised tone: single blown free reeds |
| `celesta` | Celesta | צ'לסטה | 60-108 | Modal percussion model: felt hammers on steel plates over wooden resonators |

### Strings (26)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `violin` | Violin | כינור | 55-100 | Recorded: solo violin with the player's own vibrato, short bows and tremolo |
| `violin_mute` | Violin con sordino | כינור עם עמעם | 55-96 | Synthesised tone: practice mute on the bridge: veiled and soft |
| `violin_ponticello` | Violin sul ponticello | כינור ליד הגשר | 55-96 | Synthesised tone: bowed at the bridge: glassy upper partials |
| `violin_harmonics` | Violin Harmonics | פלז'ולטים בכינור | 72-108 | Synthesised tone: flageolet notes: almost pure, with bow air |
| `violin_romantic` | Romantic Solo Violin | כינור סולו רומנטי | 55-100 | Synthesised tone: wide vibrato and generous slides |
| `fiddle` | Folk Fiddle | כינור עממי | 55-96 | Synthesised tone: little vibrato, strong bow, open strings ringing |
| `viola` | Viola | ויולה | 48-88 | Synthesised tone: larger, darker body and nasal middle |
| `cello` | Cello | צ'לו | 36-79 | Synthesised tone: warm body, slow vibrato |
| `cello_soft` | Cello con sordino | צ'לו עם עמעם | 36-74 | Synthesised tone: muted, breathy bow |
| `contrabass_arco` | Double Bass, Bowed | קונטרבס בקשת | 28-60 | Synthesised tone: slow speaking, deep body |
| `viola_da_gamba` | Viola da Gamba | ויולה דה גמבה | 38-79 | Synthesised tone: gut strings, frets, straight tone |
| `nyckelharpa` | Nyckelharpa | ניקלהרפה | 48-88 | Synthesised tone: keyed fiddle with sympathetic strings |
| `string_ensemble` | String Orchestra | תזמורת מיתרים | 36-96 | Synthesised tone: many players as narrow noise bands around each harmonic |
| `strings_chamber` | Chamber Strings | הרכב כלי קשת קאמרי | 36-96 | Synthesised tone: four players, each with own bow and vibrato |
| `strings_soft` | Strings con sordini | מיתרים עם עמעמים | 40-91 | Synthesised tone: muted section, slow bows |
| `strings_tremolo` | Tremolo Strings | מיתרים בטרמולו | 43-91 | Synthesised tone: section with fast unsynchronised bows |
| `strings_low` | Cellos and Basses | צ'לואים וקונטרבסים | 28-67 | Synthesised tone: low section |
| `strings_high` | High Violins | כינורות גבוהים | 60-103 | Synthesised tone: airy first-violin section |
| `strings_vintage` | 70s String Machine | מכונת מיתרים משנות ה-70 | 40-96 | Synthesised tone: sawtooth organ through a chorus |
| `strings_marcato` | Marcato Strings | מיתרים מרקטו | 40-93 | Synthesised tone: short firm bows of a small section |
| `strings_pizz` | Pizzicato Strings | פיציקטו | 36-91 | Modal string model: section plucked with the finger, short and round |
| `violin_pizz` | Solo Violin Pizzicato | פיציקטו כינור | 55-91 | Modal string model: one plucked violin |
| `cello_pizz` | Cello Pizzicato | פיציקטו צ'לו | 36-72 | Modal string model: warm plucked cello with singing tail |
| `strings_col_legno` | Col legno Strings | קול לניו | 40-84 | Modal string model: wood of the bow tapping the strings |
| `harp` | Concert Harp | נבל | 28-100 | Modal string model: gut and nylon strings, plucked in the middle, let ring |
| `harp_near_board` | Harp près de la table | נבל ליד התיבה | 31-96 | Modal string model: plucked near the soundboard: guitar-like bite |

### Eastern Strings (27)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `oud` | Oud | עוד | 40-81 | Modal string model: double gut courses, risha plectrum, deep bowl, short woody decay |
| `oud_soft` | Oud, Fingertips | עוד רך | 40-79 | Modal string model: played with the flesh of the thumb |
| `oud_turkish` | Turkish Oud | עוד טורקי | 43-86 | Modal string model: smaller bowl, higher tuning, brighter plectrum |
| `oud_bass` | Bass Oud | עוד בס | 28-62 | Modal string model: octave-low oud for bass lines |
| `qanun` | Qanun | קאנון | 45-96 | Modal string model: triple courses over a fish-skin bridge, tortoise-shell picks, long shimmer |
| `qanun_muted` | Qanun, Muted | קאנון עמום | 45-88 | Modal string model: left palm resting on the courses |
| `eastern_violin` | Eastern Violin (Kamanja) | כינור מזרחי | 53-93 | Synthesised tone: violin in Arabic tuning: long slides, slow wide vibrato, reedy middle |
| `kemenche` | Classical Kemenche | קמנצ'ה | 55-88 | Synthesised tone: small pear-shaped fiddle stopped by the nails, nasal and pleading |
| `kemenche_black_sea` | Black Sea Kemenche | קמנצ'ה של הים השחור | 57-91 | Synthesised tone: narrow box fiddle, fast hard bow |
| `kamancheh` | Persian Kamancheh | כמאנצ'ה פרסית | 55-91 | Synthesised tone: spike fiddle with a skin-covered gourd, breathy |
| `rebab` | Bedouin Rababa | רבאבה | 50-74 | Synthesised tone: one horsehair string over a skin box, raw |
| `joza` | Iraqi Joza | ג'וזה עיראקית | 55-86 | Synthesised tone: coconut-shell fiddle of the maqam ensemble |
| `yayli_tanbur` | Bowed Tanbur | טנבור בקשת | 38-74 | Synthesised tone: long-necked lute with a bow, dark and metallic |
| `eastern_strings` | Eastern String Section | מיתרים מזרחיים | 43-93 | Synthesised tone: Cairo-style unison violins with slides |
| `buzuq` | Buzuq | בוזוק | 48-86 | Modal string model: long neck, metal double courses, bright and quick |
| `saz` | Baglama (Saz) | סאז | 45-86 | Modal string model: three metal courses with an octave string, small bowl |
| `saz_electric` | Electric Saz | סאז חשמלי | 45-86 | Modal string model: pickup and warm overdrive |
| `cura` | Cura (Small Saz) | צ'ורה | 57-93 | Modal string model: smallest and brightest of the family |
| `cumbus` | Cumbus | ג'ומבוש | 43-81 | Modal string model: metal bowl and skin top: banjo with an oud's neck |
| `tar_lute` | Persian Tar | טאר פרסי | 48-86 | Modal string model: double-bowl lute with a lambskin top, brass plectrum |
| `setar` | Persian Setar | סטאר פרסי | 48-88 | Modal string model: tiny bowl played with the fingernail, intimate |
| `tanbur` | Turkish Tanbur | טנבור טורקי | 38-76 | Modal string model: very long neck, seven strings, dark ring |
| `santur` | Santur | סנטור | 45-93 | Modal percussion model: four strings per note struck by light wooden hammers |
| `santur_soft` | Santur, Felt Hammers | סנטור רך | 45-88 | Modal percussion model: hammers wrapped in felt |
| `rubab` | Afghan Rubab | רובאב אפגני | 43-79 | Modal string model: goat-skin top with a halo of sympathetic strings |
| `yemeni_oud` | Yemenite Qanbus | קנבוס תימני | 45-76 | Modal string model: small skin-topped lute of Sana'a, dry and earthy |
| `oriental_synth_strings` | Oriental Stage Strings | מיתרים מזרחיים של קלידן | 43-93 | Synthesised tone: stylised: the arranger-keyboard strings of modern Mizrahi pop |

### Winds (30)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `flute` | Flute | חליל צד | 60-98 | Synthesised tone: few harmonics, breath noise, gentle amplitude vibrato |
| `alto_flute` | Alto Flute | חליל אלט | 55-89 | Synthesised tone: wider bore, smoky low register |
| `bass_flute` | Bass Flute | חליל בס | 48-79 | Synthesised tone: more air than tone |
| `piccolo` | Piccolo | פיקולו | 74-108 | Synthesised tone: small and bright, for sparkle |
| `flute_wood` | Irish Wooden Flute | חליל עץ אירי | 60-91 | Synthesised tone: conical wooden bore, reedy low notes, finger ornaments |
| `clarinet` | Clarinet | קלרינט | 50-91 | Synthesised tone: closed cylindrical bore: odd harmonics in the low register |
| `bass_clarinet` | Bass Clarinet | קלרינט בס | 34-74 | Synthesised tone: deep, hollow and woody |
| `klezmer_clarinet` | Klezmer Clarinet | קלרינט כליזמרי | 52-93 | Synthesised tone: bright reed, scoops, quick laughing vibrato |
| `turkish_clarinet` | Turkish G Clarinet | קלרינט טורקי | 48-86 | Synthesised tone: low G clarinet with wide glides |
| `oboe` | Oboe | אבוב | 58-91 | Synthesised tone: double reed with strong resonances near 1 and 3 kHz |
| `english_horn` | English Horn | קרן אנגלית | 52-84 | Synthesised tone: alto oboe, rounder and sadder |
| `bassoon` | Bassoon | בסון | 34-72 | Synthesised tone: long double-reed bore with a 500 Hz resonance |
| `ney` | Arabic Ney | ניי | 55-91 | Synthesised tone: end-blown reed pipe: half breath, half tone, sliding attacks |
| `ney_turkish` | Turkish Sufi Ney | ניי סופי | 50-86 | Synthesised tone: lower, with a horn mouthpiece: dark and hollow |
| `kaval` | Kaval | קאוול | 57-88 | Synthesised tone: Balkan shepherd's flute, rich in overtones |
| `shepherd_flute` | Shepherd's Halil | חליל רועים | 62-93 | Synthesised tone: short cane flute, simple and airy |
| `soprano_sax` | Soprano Saxophone | סקסופון סופרן | 56-88 | Synthesised tone: conical bore, sweet and slightly nasal |
| `alto_sax` | Alto Saxophone | סקסופון אלט | 49-85 | Synthesised tone: singing middle register with breath |
| `tenor_sax` | Tenor Saxophone | סקסופון טנור | 44-79 | Synthesised tone: breathy ballad tenor |
| `baritone_sax` | Baritone Saxophone | סקסופון בריטון | 36-69 | Synthesised tone: gruff low reed |
| `sax_section` | Saxophone Section | סקציית סקסופונים | 44-84 | Synthesised tone: four players in close blend |
| `recorder` | Recorder | חלילית | 60-98 | Synthesised tone: fipple flute: plain, sweet, no vibrato |
| `bass_recorder` | Bass Recorder | חלילית בס | 53-77 | Synthesised tone: large wooden recorder, soft and hooty |
| `whistle` | Tin Whistle | חליל פח אירי | 67-100 | Synthesised tone: bright pipe with quick finger cuts |
| `low_whistle` | Low Whistle | חליל פח נמוך | 57-88 | Synthesised tone: wide aluminium tube, haunting |
| `ocarina` | Ocarina | אוקרינה | 65-93 | Synthesised tone: closed clay vessel: nearly a pure tone |
| `whistling` | Human Whistling | שריקה | 67-98 | Synthesised tone: lips and breath, stylised |
| `harmonica` | Harmonica | מפוחית פה | 60-93 | Synthesised tone: blown free reeds with hand vibrato |
| `chromatic_harmonica` | Chromatic Harmonica | מפוחית כרומטית | 60-96 | Synthesised tone: smooth jazz-style mouth organ |
| `woodwind_ensemble` | Woodwind Ensemble | הרכב כלי נשיפה מעץ | 48-88 | Synthesised tone: flutes, oboe and clarinets blended |

### Brass (19)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `trumpet` | Trumpet | חצוצרה | 54-86 | Synthesised tone: brightness grows with loudness, bell resonance near 1.4 kHz |
| `trumpet_soft` | Soft Ballad Trumpet | חצוצרה רכה | 54-82 | Synthesised tone: played into the stand, breathy |
| `trumpet_muted` | Muted Trumpet (Harmon) | חצוצרה עם עמעם | 55-84 | Synthesised tone: Harmon mute without stem: thin fundamental, buzzing 2 kHz band |
| `trumpet_cup` | Cup-muted Trumpet | חצוצרה עם עמעם כוס | 55-82 | Synthesised tone: cup mute: dark, covered, vintage |
| `flugelhorn` | Flugelhorn | פליגלהורן | 52-82 | Synthesised tone: conical bore: warm, round, no edge |
| `cornet` | Cornet | קורנית | 54-84 | Synthesised tone: between trumpet and flugelhorn |
| `french_horn` | French Horn | קרן יער | 41-77 | Synthesised tone: hand in the bell, dark and noble |
| `horn_section` | Horn Section, Orchestral | קרנות יער | 41-77 | Synthesised tone: four horns in unison |
| `horn_stopped` | Stopped Horn | קרן יער חסומה | 45-77 | Synthesised tone: hand closing the bell: thin and metallic |
| `trombone` | Trombone | טרומבון | 40-74 | Synthesised tone: slide glissandi, broad tone |
| `trombone_plunger` | Trombone, Plunger Mute | טרומבון עם פלנג'ר | 43-72 | Synthesised tone: the wah of a rubber plunger |
| `trombones` | Trombone Choir | מקהלת טרומבונים | 36-72 | Synthesised tone: soft chorale of three |
| `euphonium` | Euphonium | אופוניום | 36-70 | Synthesised tone: velvety tenor tuba |
| `brass_section` | Brass Section | סקציית כלי נשיפה | 43-84 | Synthesised tone: trumpets, trombones and sax, tight and bright |
| `brass_soft` | Soft Brass Pad | כלי נשיפה רכים | 41-79 | Synthesised tone: flugelhorns and horns, hushed |
| `brass_mizrahi` | Balkan Brass | כלי נשיפה בלקניים | 48-84 | Synthesised tone: wedding-band horns: wide vibrato, hard attack |
| `shofar` | Shofar-like Horn | שופר | 55-76 | Synthesised tone: stylised ram's horn: narrow, raw, few notes |
| `alphorn` | Alphorn | קרן אלפים | 36-67 | Synthesised tone: long wooden horn in open air |
| `synth_brass` | Vintage Synth Brass | נשיפה סינתטית וינטג' | 41-86 | Synthesised tone: two detuned oscillators with an opening filter |

### Guitar and Plucked (30)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `nylon_guitar` | Nylon Guitar | גיטרה קלאסית | 40-83 | Modal string model: nylon strings, fingertip, cedar body |
| `nylon_bright` | Flamenco Guitar | גיטרת פלמנקו | 40-84 | Modal string model: cypress body, nails near the bridge, percussive |
| `nylon_soft` | Bossa Nylon Guitar | גיטרת בוסה | 40-81 | Modal string model: plucked over the soundhole with the thumb |
| `steel_guitar` | Steel-string Acoustic | גיטרה אקוסטית | 40-86 | Modal string model: phosphor-bronze strings, plectrum, dreadnought body |
| `steel_fingers` | Fingerstyle Acoustic | גיטרה אקוסטית בפריטה | 40-84 | Modal string model: steel strings with bare fingers, close and warm |
| `twelve_string` | 12-string Guitar | גיטרה 12 מיתרים | 40-81 | Modal string model: octave and unison pairs |
| `steel_muted` | Palm-muted Acoustic | גיטרה אקוסטית עמומה | 40-79 | Modal string model: palm on the bridge |
| `resonator_guitar` | Resonator Guitar | גיטרת רזונטור | 40-84 | Modal string model: metal cone, slide player |
| `parlor_guitar` | Parlor Guitar | גיטרת פרלור | 40-82 | Modal string model: small old body, honest midrange |
| `jazz_guitar` | Jazz Guitar | גיטרת ג'אז | 40-84 | Modal string model: hollow body, flat-wound strings, neck pickup, tone rolled off |
| `clean_electric` | Clean Electric Guitar | גיטרה חשמלית נקייה | 40-88 | Modal string model: single coils, light chorus of the amplifier |
| `tremolo_guitar` | Tremolo Electric Guitar | גיטרה חשמלית עם טרמולו | 40-84 | Modal string model: amplifier tremolo and dark tube tone |
| `ambient_guitar` | Ambient Guitar Swells | גיטרת אמביינט | 45-88 | Modal string model: volume-pedal swells, no pick |
| `lead_guitar` | Warm Overdriven Guitar | גיטרת סולו חמה | 45-88 | Modal string model: singing tube overdrive, soft top |
| `surf_guitar` | Twang Guitar | גיטרת טוונג | 40-84 | Modal string model: bridge pickup, springy and bright |
| `lofi_guitar` | Lo-fi Guitar | גיטרת לו-פיי | 40-81 | Modal string model: clean guitar on worn tape |
| `funk_guitar` | Muted Funk Guitar | גיטרת פאנק | 45-88 | Modal string model: short choked notes from two pickups |
| `pedal_steel` | Pedal Steel | גיטרת פדאל סטיל | 45-91 | Modal string model: long sustain and gliding chords |
| `hawaiian_guitar` | Hawaiian Slack Guitar | גיטרה הוואית | 45-88 | Modal string model: lap steel with a warm body |
| `mandolin` | Mandolin | מנדולינה | 55-93 | Modal string model: steel double courses, quick decay, tremolo |
| `mandola` | Octave Mandolin | מנדולה | 43-81 | Modal string model: deeper mandolin family member |
| `banjo` | Banjo | בנג'ו | 48-86 | Modal string model: skin head and steel strings, fingerpicks |
| `banjo_open` | Open-back Banjo | בנג'ו עממי | 48-82 | Modal string model: old-time clawhammer tone |
| `ukulele` | Ukulele | יוקללי | 60-88 | Modal string model: small koa body, short sweet notes |
| `ukulele_baritone` | Baritone Ukulele | יוקללי בריטון | 50-79 | Modal string model: bigger and mellower |
| `bouzouki` | Greek Bouzouki | בוזוקי | 48-88 | Modal string model: octave-paired steel courses, long scale |
| `baglamas` | Greek Baglamas | בגלמדאקי | 62-96 | Modal string model: tiny high bouzouki |
| `lute` | Renaissance Lute | לאוטה | 40-79 | Modal string model: gut courses, light body, flesh of the fingers |
| `zither` | Alpine Zither | ציתר | 48-91 | Modal string model: plucked zither on a table |
| `celtic_harp` | Celtic Lever Harp | נבל קלטי | 43-91 | Modal string model: lighter strings than a concert harp |

### Bass (23)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `upright_bass` | Upright Bass | קונטרבס | 28-60 | Recorded: 1958 double bass, plucked, four dynamics with four takes each |
| `upright_bass_slap` | Slap Upright Bass | קונטרבס סלאפ | 28-58 | Modal string model: string snapping back on the fingerboard |
| `jazz_bass_soft` | Ballad Upright Bass | קונטרבס בלדה | 28-58 | Modal string model: deep, rounded, long notes |
| `acoustic_bass` | Acoustic Bass Guitar | גיטרת בס אקוסטית | 28-62 | Modal string model: bronze strings on a big guitar body |
| `finger_bass` | Fingered Electric Bass | בס חשמלי | 28-64 | Modal string model: round-wound strings, split-coil pickup |
| `vintage_bass` | Vintage Flat-wound Bass | בס וינטג' | 28-62 | Modal string model: flat-wounds and foam mute: soft thump |
| `pick_bass` | Picked Bass | בס עם מפרט | 28-64 | Modal string model: plectrum near the bridge |
| `slap_bass` | Slap Bass | בס סלאפ | 28-64 | Modal string model: thumb on the string, scooped tone |
| `muted_bass` | Palm-muted Bass | בס עמום | 28-60 | Modal string model: short dub-friendly notes |
| `fretless_bass` | Fretless Bass | בס ללא סריגים | 28-67 | Modal string model: singing mwah of the string on bare wood |
| `guitarron` | Guitarron | גיטרון | 33-62 | Modal string model: deep Mexican bass guitar, octave pairs |
| `gimbri` | Gimbri (Gnawa Bass) | גימברי | 28-55 | Modal string model: skin-topped Moroccan bass lute with a buzz |
| `piano_bass` | Electric Piano Bass | בס קלידים | 28-60 | Modal string model: tine keyboard bass of the 1960s |
| `synth_bass` | Analog Synth Bass | בס סינתיסייזר | 28-60 | Synthesised tone: sawtooth through a plucky low-pass filter |
| `square_bass` | Square Synth Bass | בס גל מרובע | 28-60 | Synthesised tone: hollow square wave |
| `house_bass` | House Organ Bass | בס האוס | 28-60 | Synthesised tone: short organ-like FM bass |
| `sub_bass` | Sub Bass | סאב בס | 24-52 | Synthesised tone: almost a pure sine, with a touch of second and third harmonic so small speakers hear it |
| `deep_808` | Long Drum-machine Bass | בס 808 | 24-52 | Synthesised tone: decaying sine with a knock |
| `dub_bass` | Dub Bass | בס דאב | 26-55 | Synthesised tone: heavy, round, filtered triangle |
| `reese_bass` | Detuned Pad Bass | בס עמוק רוחש | 28-55 | Synthesised tone: slowly beating sawtooths, filtered dark |
| `wah_bass` | Rubber Synth Bass | בס גומי | 28-60 | Synthesised tone: resonant filter talking on every note |
| `moog_bass` | Fat Transistor Bass | בס אנלוגי שמן | 26-58 | Synthesised tone: three oscillators, ladder-style filter |
| `tuba` | Tuba | טובה | 28-60 | Synthesised tone: wide conical bore, soft tongue |

### Drums and Percussion (24)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `kit_acoustic` | Acoustic Drum Kit | מערכת תופים אקוסטית | kit | Synthesised strokes: warm studio kit, 22-inch kick |
| `kit_jazz` | Jazz Drum Kit | מערכת ג'אז | kit | Synthesised strokes: small open drums tuned high, dark ride |
| `kit_brush` | Brush Kit | תופי מברשות | kit | Synthesised strokes: wire brushes on a coated head |
| `kit_rods` | Hot Rods Kit | מערכת רודס | kit | Synthesised strokes: bundled sticks: between brushes and sticks |
| `kit_vintage` | Vintage Dry Kit | מערכת וינטג' יבשה | kit | Synthesised strokes: tea towels on the drums, 1970s |
| `kit_studio_big` | Big Room Kit | מערכת תופים גדולה | kit | Synthesised strokes: deep shells in a live room |
| `kit_soft_perc` | Soft Percussion | כלי הקשה רכים | kit | Synthesised strokes: fingers, egg shaker and small drums |
| `kit_cajon` | Cajon Set | קחון | kit | Synthesised strokes: plywood box with snares, shaker on the side |
| `kit_latin` | Latin Percussion | כלי הקשה לטיניים | kit | Synthesised strokes: congas, bongos, shaker, clave, guiro |
| `kit_bossa` | Bossa Kit | מערכת בוסה נובה | kit | Synthesised strokes: cross-stick, soft kick, light shaker |
| `kit_afro` | Afro Percussion | כלי הקשה אפריקאיים | kit | Synthesised strokes: djembe and shekere |
| `kit_lofi` | Lo-fi Kit | תופי לו-פיי | kit | Synthesised strokes: dusty sampled-sounding drums, rolled-off top |
| `kit_electronic` | Electronic Kit | תופים אלקטרוניים | kit | Synthesised strokes: analog-style kick, snare and metal hats |
| `kit_house` | House Kit | תופי האוס | kit | Synthesised strokes: round four-on-the-floor kick, clap, crisp hats |
| `kit_808` | Boom Kit | תופי 808 | kit | Synthesised strokes: long sine kick and ticking hats |
| `kit_synthwave` | Synthwave Kit | תופי סינת'ווייב | kit | Synthesised strokes: gated snare and big toms |
| `kit_minimal` | Minimal Clicks Kit | תופים מינימליים | kit | Synthesised strokes: tiny ticks and a soft pulse |
| `kit_orchestral` | Orchestral Percussion | כלי הקשה תזמורתיים | kit | Synthesised strokes: concert bass drum, field snare, triangle and cymbals |
| `kit_march` | Marching Drums | תופי מצעד | kit | Synthesised strokes: tight field snare and bass drum |
| `kit_folk` | Folk Stomp Kit | תופי פולק | kit | Synthesised strokes: foot stomps, hand claps and tambourine |
| `kit_kids` | Toy Percussion | כלי הקשה לילדים | kit | Synthesised strokes: small drum, woodblocks and bells |
| `kit_sleigh` | Winter Bells Kit | תופי חורף | kit | Synthesised strokes: sleigh bells, brushes and a soft kick |
| `timpani` | Timpani | טימפני | 36-57 | Modal percussion model: kettledrum with near-harmonic preferred modes |
| `rototoms` | Tuned Toms | טמטומים מכוונים | 41-72 | Modal percussion model: single-headed drums tuned to notes |

### Eastern Percussion (19)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `kit_darbuka` | Darbuka | דרבוקה | kit | Synthesised strokes: clay goblet drum: pitch-dropping dum, ringing tek, softer ka |
| `kit_darbuka_metal` | Metal Darbuka | דרבוקה מתכת | kit | Synthesised strokes: cast aluminium shell with a plastic head: louder ring |
| `kit_doholla` | Doholla | דוהולה | kit | Synthesised strokes: big bass darbuka |
| `kit_riq` | Riq | ריק | kit | Synthesised strokes: small fish-skin tambourine: jingles answer every stroke |
| `kit_riq_soft` | Riq, Cabaret Style | ריק רך | kit | Synthesised strokes: skin only, jingles held by the fingers |
| `kit_frame_drums` | Frame Drums | תופי מסגרת | kit | Synthesised strokes: large goat-skin frames played softly with the fingers |
| `kit_bendir` | Bendir | בנדיר | kit | Synthesised strokes: North African frame drum with gut snares buzzing under the skin |
| `kit_daf` | Daf | דאף | kit | Synthesised strokes: Persian frame drum lined with metal rings |
| `kit_tar_frame` | Tar Frame Drum | תוף טאר | kit | Synthesised strokes: wide thin frame, long soft boom |
| `kit_mazhar` | Mazhar | מזהר | kit | Synthesised strokes: large deep tambourine with heavy brass discs |
| `kit_davul` | Davul | דאוול | kit | Synthesised strokes: two-headed drum: heavy mallet and thin switch |
| `kit_dohol` | Persian Dohol | דוהול | kit | Synthesised strokes: barrel drum with a deeper, drier boom |
| `kit_tombak` | Tombak (Zarb) | טומבק | kit | Synthesised strokes: Persian wooden goblet drum: fine finger rolls, warm wood |
| `kit_kudum` | Kudum | קודום | kit | Synthesised strokes: pair of small copper kettledrums of Sufi music |
| `kit_sagat` | Sagat and Riq | מצילתיים וריק | kit | Synthesised strokes: finger cymbals leading, light skin underneath |
| `kit_khaliji` | Khaliji Drums | תופים חליג'יים | kit | Synthesised strokes: Gulf mirwas and tar: tight double-headed drums |
| `kit_yemenite` | Yemenite Tin and Tray | פח ומגש תימני | kit | Synthesised strokes: wedding percussion on a tin can and copper tray, stylised |
| `kit_takht` | Takht Percussion | הרכב הקשה ערבי | kit | Synthesised strokes: darbuka, riq and frame drum as one ensemble |
| `kit_mizrahi_stage` | Mizrahi Stage Kit | תופים מזרחיים מודרניים | kit | Synthesised strokes: darbuka on top of an electronic kick and clap |

### Synth and Pads (31)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `warm_pad` | Warm Pad | פד חם | 36-88 | Synthesised tone: soft filtered sawtooth cloud |
| `glass_pad` | Glass Pad | פד זכוכית | 48-96 | Synthesised tone: sparse high partials, slowly glinting |
| `air_pad` | Air Pad | פד אוויר | 48-91 | Synthesised tone: breath and voice-like shimmer |
| `analog_pad` | Analog Pad | פד אנלוגי | 36-88 | Synthesised tone: detuned sawtooths with a slow filter |
| `dark_pad` | Deep Dark Pad | פד אפל | 28-76 | Synthesised tone: only the lowest harmonics move |
| `bright_pad` | Morning Light Pad | פד אור בוקר | 45-96 | Synthesised tone: open and optimistic |
| `choir_pad` | Vowel Pad | פד קולי | 43-88 | Synthesised tone: synthetic vowels between ah and oo |
| `strings_pad` | Silk String Pad | פד מיתרים משי | 40-93 | Synthesised tone: smoothed string machine |
| `organ_pad` | Halo Organ Pad | פד אורגן | 40-88 | Synthesised tone: drawbar tones smeared into a halo |
| `fifth_pad` | Open Fifth Pad | פד קווינטות | 36-81 | Synthesised tone: a fifth sounds inside every note |
| `ocean_pad` | Ocean Pad | פד אוקיינוס | 40-84 | Synthesised tone: tone rising and falling in filtered surf |
| `shimmer_pad` | Shimmer Pad | פד נצנוץ | 48-91 | Synthesised tone: octave halo above each note |
| `tape_pad` | Worn Tape Pad | פד טייפ | 40-84 | Synthesised tone: unstable pitch and narrow band, lo-fi |
| `sweep_pad` | Slow Sweep Pad | פד גלישה | 36-84 | Synthesised tone: resonant filter opening over seconds |
| `drone` | Deep Drone | דרון | 28-67 | Synthesised tone: root, fifth and octave partials breathing slowly |
| `drone_strings` | Bowed Drone | דרון מיתרים | 28-67 | Synthesised tone: low strings held forever |
| `synth_pluck` | Synth Pluck | פריטה סינתטית | 48-96 | Synthesised tone: short filtered sawtooth |
| `soft_pluck` | Soft Round Pluck | פריטה רכה | 48-93 | Synthesised tone: triangle-like drop, tropical house colour |
| `marimba_pluck` | Hollow Pluck | פריטה חלולה | 48-93 | Synthesised tone: square pulse with woody click |
| `poly_keys` | Poly Synth Keys | קלידי סינתיסייזר | 40-93 | Synthesised tone: warm analog polyphony for chords |
| `house_stab` | House Chord Stab | סטאב האוס | 45-88 | Synthesised tone: short bright chord hit |
| `synth_lead` | Synth Lead | סינת' מוביל | 50-93 | Synthesised tone: two sawtooths, glide and vibrato |
| `soft_lead` | Soft Lead | סינת' מוביל רך | 52-96 | Synthesised tone: rounded triangle with slow vibrato |
| `whistle_lead` | Sine Whistle Lead | לייד שריקה | 60-98 | Synthesised tone: single pure oscillator with portamento |
| `square_lead` | Chiptune Square Lead | לייד גל מרובע | 52-93 | Synthesised tone: gentle game-console square |
| `synthwave_lead` | Neon Lead | לייד ניאון | 50-91 | Synthesised tone: wide detuned saws, 1980s |
| `theremin` | Theremin | תרמין | 52-91 | Synthesised tone: continuous glide and deep vibrato |
| `synth_voice` | Vocal Synth Lead | לייד קולי | 50-86 | Synthesised tone: formant filter speaking ah |
| `sync_keys` | Digital Bell Keys | קלידים דיגיטליים | 48-96 | Synthesised tone: bright wavetable falling to a sine |
| `pulse_seq` | Pulse Sequence | פולס סיקוונסר | 40-84 | Synthesised tone: narrow pulse for repeating figures |
| `granular_cloud` | Granular Cloud | ענן צלילים | 48-91 | Synthesised tone: grainy flickering texture |

### Choir and Voice-like (18)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `choir_ah` | Choir Aah | מקהלה, אה | 43-84 | Synthesised tone: mixed choir on an open vowel |
| `choir_oo` | Choir Ooh | מקהלה, או | 43-84 | Synthesised tone: mixed choir, lips rounded |
| `choir_mm` | Humming Choir | מקהלה בזמזום | 41-77 | Synthesised tone: mouths closed |
| `choir_oh` | Choir Oh | מקהלה, הו | 41-81 | Synthesised tone: round chant vowel |
| `mens_choir` | Men's Choir | מקהלת גברים | 36-69 | Synthesised tone: tenors and basses, Hasidic table-song warmth |
| `mens_choir_oy` | Men's Choir, Oy | מקהלת גברים, אוי | 38-69 | Synthesised tone: closed dark vowel, unison singing |
| `womens_choir` | Women's Choir | מקהלת נשים | 55-88 | Synthesised tone: sopranos and altos, bright ah |
| `boys_choir` | Children's Choir | מקהלת ילדים | 57-86 | Synthesised tone: clear, straight, few overtones |
| `choir_whisper` | Whispered Choir | מקהלה לוחשת | 48-84 | Synthesised tone: mostly breath, a shadow of pitch |
| `chamber_voices` | Chamber Voices | קולות קאמריים | 43-81 | Synthesised tone: five singers standing close |
| `doo_choir` | Doo-wop Voices | קולות דו-וופ | 43-81 | Synthesised tone: short rounded syllables |
| `voice_lead` | Solo Voice | קול סולו | 52-84 | Synthesised tone: wordless female voice |
| `voice_tenor` | Tenor Voice | קול טנור | 45-74 | Synthesised tone: wordless male voice with a singer's formant |
| `voice_cantor` | Cantorial Voice | קול חזן | 45-76 | Synthesised tone: ornate liturgical style: fast vibrato, deep slides |
| `voice_hum` | Soft Humming | זמזום רך | 48-79 | Synthesised tone: one closed-mouth voice, very near |
| `voice_eastern` | Eastern Vocalise | סלסול מזרחי | 50-81 | Synthesised tone: nasal ay vowel with quarter-tone slides |
| `voice_ee` | Angelic Ee Voices | קולות מלאכים | 55-88 | Synthesised tone: thin bright vowel, long tails |
| `throat_singing` | Overtone Singing | שירת גרון | 36-57 | Synthesised tone: stylised: a whistling overtone moves above the drone |

### Bells and Mallets (27)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `vibraphone` | Vibraphone | ויברפון | 53-89 | Modal percussion model: aluminium bars tuned 1:4:10, soft mallets, slow motor |
| `vibraphone_dry` | Vibraphone, Motor Off | ויברפון ללא מנוע | 53-89 | Modal percussion model: harder mallets, straight tone |
| `vibraphone_bowed` | Bowed Vibraphone | ויברפון בקשת | 53-86 | Modal percussion model: bars set singing by a bow: slow swell |
| `marimba` | Marimba | מרימבה | 45-96 | Modal percussion model: rosewood bars with tube resonators, yarn mallets |
| `marimba_bass` | Bass Marimba | מרימבה בס | 33-72 | Modal percussion model: large bars and soft mallets |
| `balafon` | Balafon | בלאפון | 48-84 | Modal percussion model: West African gourds with buzzing membranes |
| `xylophone` | Xylophone | קסילופון | 65-108 | Modal percussion model: hard mallets, second mode tuned to a twelfth |
| `wood_xylophone` | Wooden Toy Xylophone | קסילופון עץ | 60-93 | Modal percussion model: small bars, short plock |
| `glockenspiel` | Glockenspiel | פעמוניה | 72-108 | Modal percussion model: steel bars, brass-tipped mallets |
| `glockenspiel_soft` | Glockenspiel, Rubber Mallets | פעמוניה רכה | 67-103 | Modal percussion model: rounded nursery tone |
| `music_box` | Music Box | תיבת נגינה | 60-100 | Modal percussion model: plucked steel comb: one tuned tooth and a bright clamped-bar overtone |
| `music_box_old` | Antique Music Box | תיבת נגינה עתיקה | 60-96 | Modal percussion model: worn mechanism, uneven tuning |
| `kalimba` | Kalimba | קלימבה | 53-88 | Modal percussion model: steel tongues on a hollow box, thumb-plucked |
| `mbira` | Mbira with Buzzers | מבירה | 45-81 | Modal percussion model: older thumb piano with bottle caps |
| `tubular_bells` | Tubular Bells | פעמוני צינור | 53-79 | Modal percussion model: brass tubes; the ear builds the strike note from partials 2:3:4 |
| `church_bell` | Distant Church Bell | פעמון כנסייה | 48-76 | Modal percussion model: cast bell: hum, prime, tierce, quint, nominal |
| `hand_bells` | Hand Bells | פעמוני יד | 60-96 | Modal percussion model: English handbells tuned to a twelfth |
| `fm_bells` | FM Bells | פעמוני FM | 55-98 | Two-operator FM with an inharmonic 1:3.5 ratio |
| `crystal_bells` | Crystal Bells | פעמוני קריסטל | 60-98 | FM and glassy partials, soft attack |
| `singing_bowl` | Singing Bowl | קערה טיבטית | 41-76 | Modal percussion model: hammered bronze, slow beating, very long ring |
| `crystal_bowl` | Crystal Bowl | קערת קריסטל | 45-79 | Modal percussion model: quartz bowl rubbed at the rim: slow swell |
| `gong` | Soft Gong | גונג | 36-64 | Modal percussion model: large gong touched with felt: colour blooms after the stroke |
| `gamelan` | Gamelan Metallophone | גמלאן | 50-86 | Modal percussion model: paired bronze keys tuned to beat |
| `wind_chimes` | Tuned Wind Chimes | פעמוני רוח | 67-100 | Modal percussion model: thin tubes, light and random colours |
| `glass_harp` | Glass Harp | כוסות מזמרות | 60-93 | Modal percussion model: wet fingers on wine glasses |
| `temple_blocks` | Tuned Temple Blocks | קוביות מקדש | 57-86 | Modal percussion model: hollow wood, almost no ring |
| `cowbells_tuned` | Tuned Alpine Bells | פעמוני אלפים | 60-91 | Modal percussion model: small forged bells |

### World (32)

| Id | Name | שם | Range | How it is made |
|---|---|---|---|---|
| `koto` | Koto | קוטו | 45-88 | Modal string model: silk-like strings over movable bridges, ivory picks |
| `shamisen` | Shamisen | שאמיסן | 48-84 | Modal string model: skin body struck by a wide plectrum, slight sawari buzz |
| `guzheng` | Guzheng | גוז'נג | 43-91 | Modal string model: steel strings with deep left-hand bends |
| `pipa` | Pipa | פיפה | 45-86 | Modal string model: pear-shaped lute, nail picks, rolling tremolo |
| `sitar` | Sitar | סיטאר | 45-86 | Modal string model: buzzing jawari bridge, sympathetic strings, long bends |
| `tanpura` | Tanpura | טנפורה | 33-64 | Modal string model: four slow strings blooming into overtones |
| `sarod` | Sarod | סארוד | 41-81 | Modal string model: fretless steel fingerboard and skin top |
| `kora` | Kora | קורה | 41-84 | Modal string model: 21-string West African harp-lute on a calabash |
| `ngoni` | Ngoni | נגוני | 43-76 | Modal string model: small skin lute of the griots, dry |
| `charango` | Charango | צ'ארנגו | 57-91 | Modal string model: ten nylon strings in five courses, Andean |
| `cuatro` | Cuatro | קואטרו | 50-86 | Modal string model: Caribbean ten-string guitar |
| `balalaika` | Balalaika | בללייקה | 52-88 | Modal string model: triangular body, unison strings, tremolo |
| `cimbalom` | Cimbalom (Tsimbl) | צימבלום | 40-88 | Modal percussion model: large hammered dulcimer of Eastern Europe, cotton-wound beaters |
| `shakuhachi` | Shakuhachi | שאקוהאצ'י | 55-86 | Synthesised tone: bamboo flute: explosive breath, bends, still tone |
| `pan_flute` | Pan Flute | חליל פאן | 55-91 | Synthesised tone: stopped reeds: odd harmonics, breathy chiff |
| `quena` | Quena | קנה | 55-91 | Synthesised tone: Andean notch flute, bright and urgent |
| `bansuri` | Bansuri | בנסורי | 52-88 | Synthesised tone: bamboo flute of India, silky slides |
| `dizi` | Dizi | דידזי | 60-95 | Synthesised tone: Chinese flute with a buzzing membrane |
| `duduk` | Duduk | דודוק | 52-79 | Synthesised tone: apricot-wood double reed: velvet, vocal, sorrowful |
| `zurna` | Zurna, Softened | זורנה | 58-86 | Synthesised tone: loud village shawm, tamed for indoor listening |
| `bagpipes` | Small Pipes | חמת חלילים | 57-82 | Synthesised tone: indoor bellows pipe: steady reed, no dynamics |
| `mijwiz` | Mijwiz Double Pipe | מג'וויז | 57-79 | Synthesised tone: two cane pipes beating against each other |
| `erhu` | Erhu | ארהו | 50-88 | Synthesised tone: two-string fiddle with a python-skin sound box, deep portamento |
| `sarangi` | Sarangi | סאראנגי | 48-82 | Synthesised tone: bowed gut with dozens of sympathetic strings, close to the voice |
| `didgeridoo` | Didgeridoo | דידג'רידו | 28-50 | Synthesised tone: drone tube with moving mouth resonances |
| `steel_pan` | Steel Pan | תוף פלדה | 55-88 | Modal percussion model: hammered steel notes; the octave blooms after the stroke |
| `handpan` | Handpan | האנדפאן | 45-81 | Modal percussion model: steel shell with tuned octave and twelfth, played by fingertips |
| `handpan_low` | Hang, Low Tuning | האנג נמוך | 38-72 | Modal percussion model: older softer steel, strong air resonance |
| `tongue_drum` | Steel Tongue Drum | תוף לשונות | 48-81 | Modal percussion model: welded tank with cut tongues, purer than a handpan |
| `kit_taiko` | Taiko | טאיקו | kit | Synthesised strokes: large Japanese drums, played with restraint |
| `kit_tabla` | Tabla | טאבלה | kit | Synthesised strokes: Indian pair: gliding bass drum and ringing tuned treble |
| `kit_djembe` | Djembe Circle | מעגל ג'מבה | kit | Synthesised strokes: goblet drums and shakers from West Africa |
