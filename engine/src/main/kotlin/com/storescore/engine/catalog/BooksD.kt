package com.storescore.engine.catalog

import com.storescore.engine.model.AccompId as A
import com.storescore.engine.model.BassId as B
import com.storescore.engine.model.Core as I
import com.storescore.engine.model.EnergyCurve as C
import com.storescore.engine.model.FormId as F
import com.storescore.engine.model.HarmonyId as H
import com.storescore.engine.model.MelodyId as M
import com.storescore.engine.model.RhythmId as R
import com.storescore.engine.model.Role.*
import com.storescore.engine.model.ScaleId as S

internal fun CategoryBook.lofi() {
    base("rainy-window", "Rainy Window", "חלון וגשם", "Dusty keys and a sleepy beat behind wet glass.", "קלידים מאובקים וביט מנומנם מאחורי זכוכית רטובה.",
        S.MAJOR, H.LOFI_LOOP, R.LOFI_SWUNG, 72..82, M.SPARSE, A.BLOCK_SOFT, B.ROOTS_LONG, F.GROOVE_LAYERS, C.STEADY, x(28, 28, 10, 68, 28), "calm focus nostalgic",
        v(I.FELT_PIANO, ch = I.RHODES, bs = I.FINGER_BASS, dr = I.KIT_LOFI), listOf(v(I.JAZZ_GUITAR), v(I.CLARINET), v(I.VIBRAPHONE)),
        listOf(q(T.MINOR, s = S.DORIAN, m = M.HOOK), q(T.QUIET, r = R.NONE, a = A.ARP_WAVE), q(T.LATIN, r = R.BOSSA, b = B.BOSSA)), sw = .5f)
    base("study-hall", "Study Hall", "ספרייה בלילה", "Even, warm loops for reading and thinking.", "לופים חמים ואחידים, לקריאה ולמחשבה.",
        S.DORIAN, H.LOFI_LOOP, R.HIPHOP_CHILL, 78..88, M.HOOK, A.JAZZ_COMP, B.SYNCOPATED, F.GROOVE_LAYERS, C.STEADY, x(34, 30, 10, 66, 22), "focus calm",
        v(I.RHODES, ch = I.JAZZ_GUITAR, bs = I.UPRIGHT_BASS, dr = I.KIT_LOFI), listOf(v(I.FLUTE, ch = I.RHODES), v(I.ALTO_SAX, ch = I.RHODES), v(I.FELT_PIANO)),
        listOf(q(T.MAJOR, s = S.MAJOR, a = A.BLOCK_SOFT), q(T.SLOW, r = R.TRIPHOP, b = B.ROOTS_LONG), q(T.SIX, r = R.SLOW_6_8, m = M.SPARSE)), sw = .45f)
    base("tape-jazz", "Tape Jazz", "ג'אז על קלטת", "A jazz session remembered by an old cassette.", "סשן ג'אז כמו שקלטת ישנה זוכרת אותו.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.LOFI_SWUNG, 80..90, M.BLUES_LICKS, A.JAZZ_COMP, B.WALKING, F.SONG_AABA, C.WAVES, x(36, 40, 26, 76, 24), "nostalgic warm",
        v(I.TRUMPET_MUTED, ch = I.UPRIGHT_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_LOFI), listOf(v(I.TENOR_SAX), v(I.VIBRAPHONE), v(I.JAZZ_GUITAR)),
        listOf(q(T.NIGHT, s = S.MELODIC_MINOR, b = B.ROOTS_LONG), q(T.WALTZ, r = R.JAZZ_WALTZ, a = A.BROKEN_TENTHS), q(T.BLUESY, s = S.BLUES, h = H.BLUES_12)), sw = .6f)
    base("bedroom-guitar", "Bedroom Guitar", "גיטרה בחדר", "Soft guitar loop, soft drums, soft blanket.", "לופ גיטרה רך, תופים רכים, שמיכה רכה.",
        S.MAJOR, H.POP_DIATONIC, R.LOFI_SWUNG, 74..84, M.LYRICAL, A.FINGERPICK, B.ROOTS_LONG, F.VERSE_CHORUS, C.STEADY, x(28, 34, 10, 36, 24), "calm warm dreamy",
        v(I.CLEAN_ELECTRIC, ch = I.NYLON_GUITAR, bs = I.FINGER_BASS, dr = I.KIT_LOFI), listOf((v(I.CHOIR_OO) was "voice"), v(I.GLOCKENSPIEL), v(I.RHODES)),
        listOf(q(T.MINOR, s = S.MINOR, h = H.LOFI_LOOP), q(T.QUIET, r = R.NONE, m = M.SPARSE), q(T.LIVELY, r = R.SOFT_BACKBEAT, a = A.STRUM_POP)), sw = .35f)
    base("vinyl-soul", "Vinyl Soul", "סול מתקליט", "Chopped soul chords, like a favourite old record.", "אקורדי סול חתוכים, כמו מתקליט ישן ואהוב.",
        S.MIXOLYDIAN, H.GOSPEL, R.HIPHOP_CHILL, 82..92, M.CALL_RESPONSE, A.BLOCK_RHYTHMIC, B.SYNCOPATED, F.GROOVE_LAYERS, C.WAVES, x(44, 36, 18, 58, 20), "groovy nostalgic warm",
        v(I.WURLI, ch = I.STRING_ENSEMBLE, bs = I.FINGER_BASS, dr = I.KIT_LOFI), listOf(v(I.BRASS_SECTION, ch = I.WURLI), v(I.ORGAN_JAZZ, ch = I.CLEAN_ELECTRIC), (v(I.CHOIR_OO, ch = I.RHODES) was "voice")),
        listOf(q(T.MINOR, s = S.DORIAN, h = H.SOUL_7THS), q(T.NIGHT, r = R.TRIPHOP, a = A.BLOCK_SOFT), q(T.LIVELY, r = R.SOUL, m = M.HOOK)), sw = .4f)
    base("tokyo-train", "Tokyo Night Train", "רכבת לילה בטוקיו", "Pentatonic keys watching neon slide by.", "קלידים פנטטוניים מול אורות ניאון חולפים.",
        S.MINOR_PENTATONIC, H.LOFI_LOOP, R.LOFI_SWUNG, 84..94, M.ARPEGGIO_TUNE, A.OSTINATO, B.SUB_SPARSE, F.GROOVE_LAYERS, C.WAVES, x(36, 40, 8, 48, 34), "dreamy nostalgic",
        v(I.KOTO, ch = I.RHODES, bs = I.SUB_BASS, dr = I.KIT_LOFI), listOf(v(I.SOFT_LEAD), (v(I.GLOCKENSPIEL).named("bells", "פעמונים") was "music box"), (v(I.ALTO_FLUTE, ch = I.FELT_PIANO) was "shakuhachi")),
        listOf(q(T.QUIET, r = R.NONE, a = A.SUSTAINED), q(T.MAJOR, s = S.MAJOR_PENTATONIC, h = H.POP_DIATONIC), q(T.LIVELY, r = R.BREAKBEAT_SOFT, b = B.POP_EIGHTHS)), sw = .4f)
    base("sunday-loop", "Sunday Loop", "לופ של שבת", "Late breakfast, slow kettle, no plans.", "ארוחת בוקר מאוחרת, קומקום איטי, בלי תוכניות.",
        S.LYDIAN, H.SOUL_7THS, R.LOFI_SWUNG, 68..78, M.HOOK, A.ARP_WAVE, B.SYNCOPATED, F.GROOVE_LAYERS, C.STEADY, x(26, 30, 8, 60, 26), "calm warm bright",
        v(I.VIBRAPHONE, ch = I.FELT_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_LOFI), listOf(v(I.KALIMBA, ch = I.RHODES), v(I.FLUGELHORN, ch = I.RHODES), v(I.NYLON_GUITAR)),
        listOf(q(T.RAINY, s = S.MINOR, a = A.BLOCK_SOFT), q(T.WALTZ, r = R.JAZZ_WALTZ, b = B.ROOTS_LONG), q(T.GROOVE, r = R.HIPHOP_CHILL, h = H.LOFI_LOOP)), sw = .5f)
    base("levant-lofi", "Levant Lo-fi", "לו-פיי מזרחי", "Real quarter tones over a dusty beat.", "רבעי טונים אמיתיים מעל ביט מאובק.",
        S.BAYATI, H.MODAL_DRONE, R.HIPHOP_CHILL, 76..86, M.ORNAMENTED, A.SUSTAINED, B.PEDAL, F.GROOVE_LAYERS, C.STEADY, x(36, 34, 46, 8, 28), "groovy mysterious nostalgic",
        v(I.OUD, ch = I.WARM_PAD, bs = I.SUB_BASS, dr = I.KIT_LOFI), listOf(v(I.NEY), v(I.QANUN), v(I.EASTERN_VIOLIN)),
        listOf(q(T.maqam("Hijaz", "חיג'אז"), s = S.HIJAZ, m = M.RIFF), q(T.maqam("Rast", "ראסט", 1.12f), s = S.RAST, m = M.CALL_RESPONSE), q(T.NIGHT, r = R.TRIPHOP, m = M.TAQSIM)), sw = .3f)
    base("cloud-beats", "Cloud Beats", "ביטים בעננים", "Half-asleep harmony on soft pads.", "הרמוניה חצי ישנה על פדים רכים.",
        S.LYDIAN, H.AMBIENT_FLOAT, R.TRIPHOP, 70..80, M.AMBIENT_TONES, A.SUSTAINED, B.SUB_SPARSE, F.AMBIENT_ARC, C.WAVES, x(22, 20, 0, 52, 48), "dreamy calm",
        v(I.SOFT_LEAD, ch = I.WARM_PAD, bs = I.SUB_BASS, dr = I.KIT_LOFI), listOf(v(I.HARP), v(I.CHOIR_OO), v(I.CELESTA)),
        listOf(q(T.MINOR, s = S.DORIAN, h = H.LOFI_LOOP), q(T.FLOWING, a = A.ARP_UP, m = M.ARPEGGIO_TUNE), q(T.LIVELY, r = R.LOFI_SWUNG, b = B.SYNCOPATED)), sw = .25f)
    base("corner-store", "Corner Store", "המכולת בשכונה", "Neighbourhood beat with a hum-along hook.", "ביט שכונתי עם הוק שמזמזמים בלי לשים לב.",
        S.MAJOR, H.LOFI_LOOP, R.HIPHOP_CHILL, 88..98, M.HOOK, A.ARP_UP, B.FUNK, F.VERSE_CHORUS, C.WAVES, x(44, 38, 6, 50, 18), "groovy playful warm",
        v(I.MARIMBA, ch = I.WURLI, bs = I.FINGER_BASS, dr = I.KIT_LOFI), listOf(v(I.WHISTLE, ch = I.UKULELE), v(I.CLEAN_ELECTRIC), v(I.STRINGS_PIZZ)),
        listOf(q(T.EVENING, a = A.BLOCK_SOFT, b = B.ROOTS_LONG), q(T.LATIN, r = R.CHA_CHA, b = B.TUMBAO), q(T.MINOR, s = S.MINOR, h = H.POP_MINOR)), sw = .35f)
}

internal fun CategoryBook.electronic() {
    base("soft-house", "Soft House", "האוס רך", "Rounded kick, warm chords, no sharp edges.", "קיק עגול ואקורדים חמים, בלי פינות חדות.",
        S.DORIAN, H.SOUL_7THS, R.DEEP_HOUSE, 116..122, M.HOOK, A.HOUSE_STABS, B.HOUSE_OFFBEAT, F.GROOVE_LAYERS, C.WAVES, x(56, 34, 6, 64, 28), "groovy warm",
        v(I.CHOIR_OO, ch = I.RHODES, pad = I.WARM_PAD, bs = I.SYNTH_BASS, dr = I.KIT_HOUSE), listOf(v(I.VIBRAPHONE), v(I.FLUTE), v(I.CLEAN_ELECTRIC, ch = I.ANALOG_PAD)),
        listOf(q(T.EVENING, b = B.SUB_SPARSE, a = A.SUSTAINED), q(T.LATIN, r = R.SON_CLAVE, b = B.TUMBAO, pc = I.KIT_LATIN), q(T.MAJOR, s = S.MAJOR, m = M.ARPEGGIO_TUNE)))
    base("night-drive", "Night Drive", "נסיעת לילה", "Retro synths, empty highway, pink horizon.", "סינתיסייזרים מהאייטיז, כביש ריק ואופק ורוד.",
        S.MINOR, H.SYNTHWAVE, R.SYNTHWAVE, 88..98, M.HOOK, A.ARP_UP, B.POP_EIGHTHS, F.VERSE_CHORUS, C.SLOW_BUILD, x(58, 42, 4, 26, 36), "nostalgic energetic",
        v(I.SYNTH_LEAD, ch = I.ANALOG_PAD, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.SOPRANO_SAX), v(I.CLEAN_ELECTRIC), v(I.SOFT_LEAD, ch = I.SYNTH_PLUCK)),
        listOf(q(T.LIVELY, r = R.DISCO, b = B.OCTAVES), q(T.DREAMY, r = R.POP_HALFTIME, a = A.SUSTAINED), q(T.MAJOR, s = S.MAJOR, h = H.POP_DIATONIC)))
    base("slow-circuit", "Slow Circuit", "מעגל איטי", "Unhurried electronic layers with a warm low end.", "שכבות אלקטרוניות בנחת, עם צלילי בס חמים.",
        S.MINOR, H.AMBIENT_FLOAT, R.DOWNTEMPO, 86..96, M.MINIMAL_CELLS, A.ARP_UP, B.SUB_SPARSE, F.GROOVE_LAYERS, C.SLOW_BUILD, x(38, 36, 0, 40, 42), "dreamy focus",
        v(I.SYNTH_PLUCK, ch = I.ANALOG_PAD, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.FELT_PIANO), v(I.CELLO), v(I.KALIMBA)),
        listOf(q(T.MAJOR, s = S.LYDIAN, h = H.MINIMALIST), q(T.QUIET, r = R.NONE, a = A.SUSTAINED), q(T.LIVELY, r = R.BREAKBEAT_SOFT, b = B.SYNCOPATED)))
    base("glow", "Glow", "זוהר", "Light without a source: soft pads and distance.", "אור בלי מקור: פדים רכים ומרחק.",
        S.MAJOR, H.AMBIENT_FLOAT, R.NONE, 58..68, M.AMBIENT_TONES, A.SUSTAINED, B.PEDAL, F.AMBIENT_ARC, C.GENTLE_ARCH, x(14, 14, 0, 44, 72), "dreamy calm",
        v(I.GLOCKENSPIEL, ch = I.ANALOG_PAD, pad = I.GLASS_PAD, bs = I.SUB_BASS), listOf((v(I.CHOIR_OO) was "voice"), v(I.CLEAN_ELECTRIC), v(I.RHODES)),
        listOf(q(T.MINOR, s = S.DORIAN, a = A.DRONE), q(T.FLOWING, a = A.ARP_UP, m = M.MINIMAL_CELLS), q(T.BUILD, r = R.DOWNTEMPO, f = F.GROOVE_LAYERS, dr = I.KIT_ELECTRONIC)))
    base("broken-beat", "Broken Beat", "ביט שבור", "Skipping drums under liquid jazz chords.", "תופים מדלגים מתחת לאקורדי ג'אז נוזליים.",
        S.DORIAN, H.JAZZ_MODAL, R.BREAKBEAT_SOFT, 112..124, M.SPARSE, A.JAZZ_COMP, B.SYNCOPATED, F.GROOVE_LAYERS, C.WAVES, x(58, 40, 14, 70, 26), "groovy energetic",
        v(I.RHODES, ch = I.ANALOG_PAD, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.FLUTE, ch = I.RHODES), v(I.TRUMPET, ch = I.RHODES), v(I.VIBRAPHONE)),
        listOf(q(T.HALF, r = R.TRIPHOP, b = B.SUB_SPARSE), q(T.LATIN, r = R.SAMBA, b = B.TUMBAO, pc = I.KIT_LATIN), q(T.MAJOR, s = S.LYDIAN, h = H.SOUL_7THS)))
    base("mirror-ball", "Mirror Ball", "כדור מראות", "Classic four-on-the-floor sparkle.", "ניצוץ של דיסקו קלאסי שמקים את כולם.",
        S.MINOR, H.POP_MINOR, R.DISCO, 116..124, M.HOOK, A.BLOCK_RHYTHMIC, B.OCTAVES, F.VERSE_CHORUS, C.WAVES, x(76, 48, 8, 34, 20), "festive energetic nostalgic",
        v(I.STRING_ENSEMBLE, ch = I.GRAND_PIANO, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.BRASS_SECTION, ch = I.CLEAN_ELECTRIC), v(I.SOFT_LEAD), v(I.FLUTE, pad = I.STRING_ENSEMBLE)),
        listOf(q(T.EVENING, r = R.DOWNTEMPO, b = B.SYNCOPATED), q(T.MAJOR, s = S.MAJOR, h = H.GOSPEL), q(T.GROOVE, r = R.FUNK, a = A.FUNK_STABS)))
    base("tribal-dusk", "Tribal Dusk", "תופים בשקיעה", "Hand drums and hypnotic motifs at sundown.", "תופי יד ומוטיבים מהפנטים עם רדת השמש.",
        S.PHRYGIAN, H.MODAL_DRONE, R.DEEP_HOUSE, 112..118, M.RIFF, A.OSTINATO, B.SUB_SPARSE, F.GROOVE_LAYERS, C.SLOW_BUILD, x(56, 34, 18, 12, 36), "mysterious groovy",
        v(I.KALIMBA, ch = I.DRONE, bs = I.SUB_BASS, dr = I.KIT_HOUSE, pc = I.KIT_FRAME_DRUMS), listOf((v(I.CLARINET) was "duduk"), (v(I.CHOIR_OO) was "voice"), v(I.HANDPAN)),
        listOf(q(T.EVENING, r = R.DOWNTEMPO, m = M.SPARSE), q(T.AFRO, r = R.AFROBEAT, b = B.SYNCOPATED, s = S.DORIAN), q(T.MINOR, s = S.MINOR_PENTATONIC, m = M.CHANT)))
    base("quiet-machine", "Quiet Machine", "מכונה שקטה", "Minimal pulse with tiny, precise changes.", "דופק מינימלי עם שינויים זעירים ומדויקים.",
        S.MINOR, H.MINIMALIST, R.HOUSE, 118..124, M.MINIMAL_CELLS, A.OSTINATO, B.SUB_SPARSE, F.GROOVE_LAYERS, C.STEADY, x(52, 40, 0, 18, 26), "focus mysterious",
        v(I.SYNTH_PLUCK, ch = I.GLASS_PAD, bs = I.SUB_BASS, dr = I.KIT_HOUSE), listOf(v(I.MARIMBA), v(I.SOFT_LEAD), v(I.VIBRAPHONE, ch = I.SYNTH_PLUCK)),
        listOf(q(T.DEEP, r = R.DEEP_HOUSE, a = A.SUSTAINED), q(T.MAJOR, s = S.LYDIAN, m = M.ARPEGGIO_TUNE), q(T.LIVELY, b = B.POP_EIGHTHS, a = A.ARP_UP)))
    base("tropical-air", "Tropical Air", "אוויר טרופי", "Short bright plucks and a beach-bar groove.", "פריטות קצרות ובהירות וגרוב של בר על החוף.",
        S.MAJOR, H.POP_DIATONIC, R.HOUSE, 104..112, M.HOOK, A.HOUSE_STABS, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(60, 44, 4, 26, 24), "bright energetic",
        v(I.MARIMBA, ch = I.SYNTH_PLUCK, pad = I.WARM_PAD, bs = I.SYNTH_BASS, dr = I.KIT_HOUSE), listOf((v(I.RECORDER) was "pan flute"), (v(I.HANDPAN) was "steel pan"), v(I.ALTO_SAX, ch = I.GRAND_PIANO)),
        listOf(q(T.EVENING, r = R.DOWNTEMPO, a = A.ARP_WAVE), q(T.LATIN, r = R.REGGAE_ONE_DROP, a = A.SKANK, b = B.REGGAE), q(T.MINOR, s = S.MINOR, h = H.POP_MINOR)))
    base("piano-lift", "Piano Lift", "פסנתר על הרחבה", "Bright piano chords with a gospel smile.", "אקורדי פסנתר בהירים, עם חיוך של גוספל.",
        S.MAJOR, H.GOSPEL, R.HOUSE, 118..126, M.CALL_RESPONSE, A.HOUSE_STABS, B.OCTAVES, F.VERSE_CHORUS, C.SLOW_BUILD, x(74, 44, 8, 40, 22), "energetic festive bright",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO, bs = I.SYNTH_BASS, dr = I.KIT_HOUSE), listOf(v(I.CHOIR_AH), v(I.ORGAN_JAZZ), v(I.BRASS_SECTION)),
        listOf(q(T.MINOR, s = S.DORIAN, h = H.HOUSE_VAMP), q(T.QUIET, r = R.DEEP_HOUSE, a = A.BLOCK_SOFT), q(T.GROOVE, r = R.BREAKBEAT_SOFT, b = B.SYNCOPATED)))
    base("dub-lounge", "Dub Lounge", "לאונג' דאב", "Heavy bass, off-beat chords and long echoes.", "בס כבד, אקורדים בין הפעימות והדים ארוכים.",
        S.MINOR, H.REGGAE, R.REGGAE_ONE_DROP, 70..80, M.SPARSE, A.SKANK, B.REGGAE, F.GROOVE_LAYERS, C.WAVES, x(40, 26, 8, 28, 56), "groovy calm",
        v(I.SOFT_LEAD, ch = I.ORGAN_JAZZ, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.TROMBONE), v(I.FLUTE, ch = I.CLEAN_ELECTRIC), v(I.TRUMPET, ch = I.RHODES)),
        listOf(q(T.LIVELY, r = R.DEEP_HOUSE, b = B.SUB_SPARSE), q(T.MAJOR, s = S.MAJOR, m = M.HOOK), q(T.DEEP, r = R.TRIPHOP, a = A.SUSTAINED)))
    base("orbit", "Orbit", "מסלול", "Cinematic arpeggios circling something large.", "ארפג'ים קולנועיים שמקיפים משהו גדול.",
        S.MINOR, H.CINEMATIC, R.POP_HALFTIME, 80..90, M.ARPEGGIO_TUNE, A.ARP_UP, B.ROOTS_LONG, F.AMBIENT_ARC, C.SPARSE_TO_FULL, x(46, 46, 0, 32, 54), "dreamy mysterious",
        v(I.SYNTH_LEAD, ch = I.SYNTH_PLUCK, pad = I.ANALOG_PAD, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.CELLO), v(I.CHOIR_AH), v(I.GRAND_PIANO)),
        listOf(q(T.MAJOR, s = S.LYDIAN, m = M.LYRICAL), q(T.QUIET, r = R.NONE, a = A.ARP_WAVE), q(T.LIVELY, r = R.SYNTHWAVE, b = B.POP_EIGHTHS)))
}

internal fun CategoryBook.acoustic() {
    base("back-porch", "Back Porch", "מרפסת אחורית", "Bluegrass picking with sleeves rolled up.", "בלוגראס בשרוולים מופשלים.",
        S.MAJOR, H.COUNTRY, R.TRAIN, 116..130, M.FOLK_DANCE, A.STRUM_FOLK, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(68, 66, 26, 10, 14), "energetic bright playful",
        v(I.BANJO, co = I.VIOLIN, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS), listOf(v(I.VIOLIN, co = I.MANDOLIN), v(I.MANDOLIN, co = I.BANJO), v(I.STEEL_GUITAR).named("guitar", "גיטרה") no COUNTER),
        listOf(q(T.EVENING, m = M.LYRICAL, a = A.FINGERPICK), q(T.WALTZ, r = R.WALTZ, a = A.OOM_PAH), q(T.MODAL, s = S.MIXOLYDIAN, h = H.CELTIC)))
    base("slow-river", "Slow River", "נהר איטי", "Fingerstyle folk that follows the water.", "פולק בפריטת אצבעות, בקצב המים.",
        S.MAJOR, H.FOLK_SIMPLE, R.SOFT_BACKBEAT, 72..82, M.LYRICAL, A.FINGERPICK, B.ROOTS_LONG, F.STROPHIC_VARIATIONS, C.WAVES, x(28, 40, 14, 20, 28), "calm warm wistful",
        v(I.STEEL_GUITAR, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_SOFT_PERC), listOf(v(I.CELLO), (v(I.CHOIR_OO) was "voice"), v(I.WHISTLE)),
        listOf(q(T.MINOR, s = S.DORIAN, h = H.CELTIC), q(T.SIX, r = R.SLOW_6_8, a = A.ARP_WAVE), q(T.SUNNY, r = R.FOLK_STOMP, a = A.STRUM_FOLK)))
    base("campfire", "Campfire", "מדורה", "Three chords, wool blankets and everybody humming.", "שלושה אקורדים, שמיכות צמר וכולם מזמזמים.",
        S.MAJOR, H.FOLK_SIMPLE, R.FOLK_STOMP, 92..104, M.HOOK, A.STRUM_FOLK, B.ROOT_FIFTH, F.VERSE_CHORUS, C.SPARSE_TO_FULL, x(48, 42, 8, 8, 18), "warm nostalgic",
        v(I.CHOIR_OO, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_CAJON), listOf(v(I.CLARINET), v(I.MANDOLIN), v(I.VIOLIN, ch = I.BANJO)),
        listOf(q(T.QUIET, r = R.NONE, a = A.FINGERPICK), q(T.MINOR, s = S.MINOR, h = H.POP_MINOR), q(T.LIVELY, r = R.TRAIN, m = M.FOLK_DANCE)))
    base("country-lane", "Country Lane", "דרך כפרית", "Easy two-beat country with a bright twang.", "קאנטרי נינוח בשתי פעימות, עם צליל מתכתי בהיר.",
        S.MAJOR, H.COUNTRY, R.SHUFFLE, 104..116, M.HOOK, A.STRUM_FOLK, B.ROOT_FIFTH, F.SONG_AABA, C.STEADY, x(52, 48, 22, 12, 16), "bright warm nostalgic",
        v(I.CLEAN_ELECTRIC, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.VIOLIN), v(I.UPRIGHT_PIANO), v(I.BANJO)),
        listOf(q(T.SLOW, r = R.SLOW_6_8, b = B.ROOTS_LONG), q(T.WALTZ, r = R.WALTZ, m = M.LYRICAL), q(T.BLUESY, s = S.BLUES, h = H.BLUES_12)), sw = .5f)
    base("wooden-table", "Wooden Table", "שולחן עץ", "Warm acoustic pop with a cajon heartbeat.", "פופ אקוסטי חם, עם פעימות לב של קחון.",
        S.MAJOR, H.POP_DIATONIC, R.POP_STRAIGHT, 90..100, M.HOOK, A.STRUM_POP, B.ROOTS_LONG, F.VERSE_CHORUS, C.SLOW_BUILD, x(46, 42, 6, 24, 18), "warm bright",
        v(I.STEEL_GUITAR, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_CAJON), listOf(v(I.GRAND_PIANO), v(I.CELLO, ch = I.NYLON_GUITAR), v(I.FLUTE)),
        listOf(q(T.EVENING, r = R.POP_HALFTIME, a = A.FINGERPICK), q(T.MINOR, s = S.MINOR, h = H.POP_MINOR), q(T.LATIN, r = R.BOSSA, b = B.BOSSA)))
    base("high-meadow", "High Meadow", "אחו גבוה", "Modal folk under a wide open sky.", "פולק מודאלי מתחת לשמיים פתוחים.",
        S.MIXOLYDIAN, H.CELTIC, R.SLOW_6_8, 126..140, M.FOLK_DANCE, A.ARP_UP, B.PEDAL, F.STROPHIC_VARIATIONS, C.WAVES, x(42, 52, 30, 14, 34), "bright dreamy",
        v(I.FLUTE, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.VIOLIN), v(I.MANDOLIN, ch = I.HARP), v(I.RECORDER)),
        listOf(q(T.QUIET, a = A.DRONE, m = M.LYRICAL), q(T.MINOR, s = S.DORIAN, m = M.CALL_RESPONSE), q(T.LIVELY, r = R.JIG, a = A.STRUM_FOLK)))
    base("front-room", "Front Room", "סלון ביתי", "A few friends playing at home.", "כמה חברים מנגנים בבית.",
        S.MAJOR, H.POP_DIATONIC, R.NONE, 70..80, M.LYRICAL, A.ARP_WAVE, B.ARCO_LINE, F.VERSE_CHORUS, C.GENTLE_ARCH, x(28, 36, 10, 30, 32), "warm calm romantic",
        v(I.GRAND_PIANO, ch = I.NYLON_GUITAR, bs = I.CELLO), listOf(v(I.VIOLIN, ch = I.GRAND_PIANO), v(I.NYLON_GUITAR, ch = I.FELT_PIANO), v(I.CLARINET, ch = I.GRAND_PIANO)),
        listOf(q(T.MINOR, s = S.MINOR, h = H.ROMANTIC), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS), q(T.BUILD, r = R.SOFT_BACKBEAT, f = F.GROOVE_LAYERS, pc = I.KIT_SOFT_PERC)))
    base("dust-road-blues", "Dust Road Blues", "בלוז בדרך עפר", "One guitar, one boot tapping.", "גיטרה אחת ומגף אחד שמתופף.",
        S.BLUES, H.BLUES_12, R.FOLK_STOMP, 82..94, M.BLUES_LICKS, A.OSTINATO, B.ROOT_FIFTH, F.JAZZ_HEAD_SOLOS, C.STEADY, x(46, 46, 40, 14, 16), "groovy nostalgic",
        v(I.STEEL_GUITAR, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_CAJON), listOf(v(I.UPRIGHT_PIANO), v(I.CLARINET), v(I.MANDOLIN)),
        listOf(q(T.SLOW, r = R.SLOW_6_8, a = A.FINGERPICK), q(T.SWING, r = R.SHUFFLE, b = B.WALKING, sw = .8f), q(T.MODAL, s = S.DORIAN, h = H.MODAL_DRONE)))
    base("quiet-harbour", "Quiet Harbour", "מפרץ שקט", "Still water and a tide that barely moves.", "מים שקטים וגאות שכמעט לא זזה.",
        S.DORIAN, H.CELTIC, R.NONE, 66..76, M.SPARSE, A.ARP_WAVE, B.PEDAL, F.TERNARY, C.WAVES, x(20, 30, 18, 24, 40), "calm wistful",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR, bs = I.FRETLESS_BASS), listOf(v(I.OBOE), v(I.CELLO), v(I.WHISTLE, ch = I.HARP)),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.FOLK_SIMPLE), q(T.SIX, r = R.SLOW_6_8, m = M.LYRICAL), q(T.SUNNY, a = A.FINGERPICK, m = M.ARPEGGIO_TUNE)))
    base("handmade", "Handmade", "עבודת יד", "Small plucked and wooden sounds, close and friendly.", "צלילים קטנים של פריטה ועץ, קרובים וחמים.",
        S.MAJOR_PENTATONIC, H.FOLK_SIMPLE, R.SOFT_BACKBEAT, 86..96, M.ARPEGGIO_TUNE, A.OSTINATO, B.ROOT_FIFTH, F.GROOVE_LAYERS, C.SLOW_BUILD, x(38, 48, 4, 10, 20), "warm playful bright",
        v(I.KALIMBA, ch = I.UKULELE, bs = I.ACOUSTIC_BASS, pc = I.KIT_SOFT_PERC), listOf(v(I.RECORDER), v(I.MARIMBA, ch = I.NYLON_GUITAR), v(I.CLARINET)),
        listOf(q(T.QUIET, r = R.NONE, a = A.FINGERPICK), q(T.AFRO, r = R.AFRO_6_8, m = M.CALL_RESPONSE), q(T.MINOR, s = S.MINOR_PENTATONIC, m = M.SPARSE)))
}

internal fun CategoryBook.world() {
    base("irish-session", "Irish Session", "סשן אירי", "Reels at full tilt in a corner of the pub.", "מנגינות ריל במלוא המהירות בפינת הפאב.",
        S.MAJOR, H.CELTIC, R.REEL, 104..116, M.FOLK_DANCE, A.STRUM_FOLK, B.ROOT_FIFTH, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(74, 78, 40, 8, 18), "energetic festive bright",
        v(I.WHISTLE, co = I.VIOLIN, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.VIOLIN, co = I.WHISTLE), v(I.ACCORDION, ch = I.BOUZOUKI), v(I.BANJO)),
        listOf(q(T.MODAL, s = S.DORIAN, m = M.ORNAMENTED), q(T.SIX, r = R.JIG, f = F.STROPHIC_VARIATIONS), q(T.EVENING, a = A.FINGERPICK, m = M.LYRICAL)))
    base("celtic-harp", "Celtic Harp", "נבל קלטי", "Slow air from a green coast.", "מנגינה איטית מחוף ירוק.",
        S.DORIAN, H.CELTIC, R.RUBATO, 60..70, M.ORNAMENTED, A.ARP_WAVE, B.NONE, F.STROPHIC_VARIATIONS, C.WAVES, x(20, 34, 42, 18, 48), "calm wistful dreamy",
        v(I.HARP, ch = I.HARP), listOf(v(I.WHISTLE), v(I.VIOLIN), (v(I.CHOIR_OO, pad = I.AIR_PAD) was "voice")),
        listOf(q(T.MAJOR, s = S.MAJOR, m = M.LYRICAL), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS), q(T.drum(1.15f), r = R.SLOW_6_8, m = M.FOLK_DANCE, pc = I.KIT_FRAME_DRUMS)))
    base("kora-river", "Harp River", "נהר אפריקאי", "West African plucked patterns on a small harp, endlessly cascading.", "תבניות פריטה מערב אפריקאיות על נבל קטן, בזרימה אינסופית.",
        S.LYDIAN, H.MODAL_DRONE, R.AFRO_6_8, 120..134, M.ARPEGGIO_TUNE, A.OSTINATO, B.PEDAL, F.STROPHIC_VARIATIONS, C.WAVES, x(40, 64, 30, 10, 30), "bright calm",
        v(I.CELTIC_HARP, ch = I.CELTIC_HARP, bs = I.ACOUSTIC_BASS, pc = I.KIT_SOFT_PERC), listOf((v(I.CHOIR_OO) was "voice"), v(I.FLUTE), v(I.MARIMBA)),
        listOf(q(T.QUIET, r = R.NONE, m = M.SPARSE), q(T.mode("Mixolydian", "גוון מיקסולידי"), s = S.MIXOLYDIAN, m = M.CALL_RESPONSE), q(T.GROOVE, r = R.AFROBEAT, b = B.SYNCOPATED)))
    base("lagos-groove", "Lagos Groove", "גרוב מלאגוס", "Sharp riffs over tireless interlocking drums.", "ריפים חדים מעל תופים משתלבים ובלתי נלאים.",
        S.DORIAN, H.FUNK_VAMP, R.AFROBEAT, 104..116, M.RIFF, A.SKANK, B.FUNK, F.GROOVE_LAYERS, C.SLOW_BUILD, x(74, 52, 14, 30, 14), "groovy energetic",
        v(I.BRASS_SECTION, ch = I.CLEAN_ELECTRIC, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC, pc = I.KIT_LATIN), listOf(v(I.TENOR_SAX, ch = I.ORGAN_JAZZ), v(I.ORGAN_JAZZ), v(I.CLEAN_ELECTRIC, ch = I.WURLI)),
        listOf(q(T.EVENING, m = M.SPARSE, a = A.BLOCK_SOFT), q(T.SIX, r = R.AFRO_6_8, b = B.PEDAL), q(T.MAJOR, s = S.MIXOLYDIAN, m = M.CALL_RESPONSE)))
    base("savanna-morning", "Savanna Morning", "בוקר בסוואנה", "Mallets, voices and a rolling twelve.", "מקושיות, קולות ומקצב מתגלגל של שתים עשרה.",
        S.MAJOR_PENTATONIC, H.FOLK_SIMPLE, R.AFRO_6_8, 132..148, M.CALL_RESPONSE, A.OSTINATO, B.ROOT_FIFTH, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(62, 54, 10, 6, 20), "bright festive warm",
        v(I.MARIMBA, co = I.CHOIR_AH, ch = I.KALIMBA, bs = I.FINGER_BASS, pc = I.KIT_LATIN), listOf(v(I.CHOIR_AH, co = I.MARIMBA), (v(I.RECORDER) was "pan flute"), v(I.CLEAN_ELECTRIC)),
        listOf(q(T.SLOW, m = M.LYRICAL, a = A.ARP_WAVE), q(T.DANCE, r = R.AFROBEAT, b = B.SYNCOPATED), q(T.MINOR, s = S.MINOR_PENTATONIC, m = M.CHANT)))
    base("kyoto-rain", "Kyoto Rain", "גשם בקיוטו", "Sparse Japanese phrases and a deep, patient pulse.", "צלילים יפניים דלילים ודופק עמוק וסבלני.",
        S.HIRAJOSHI, H.MODAL_DRONE, R.TAIKO_SLOW, 66..76, M.SPARSE, A.ARP_UP, B.PEDAL, F.THROUGH_COMPOSED, C.WAVES, x(30, 32, 38, 10, 46), "mysterious calm",
        v(I.KOTO, ch = I.KOTO, bs = I.CELLO, pc = I.KIT_FRAME_DRUMS), listOf((v(I.ALTO_FLUTE) was "shakuhachi"), (v(I.EASTERN_VIOLIN) was "erhu"), v(I.FLUTE, ch = I.HARP)),
        listOf(q(T.FREE, r = R.RUBATO, m = M.TAQSIM), q(T.MODAL, s = S.IN_SCALE, a = A.OSTINATO), q(T.ELECTRIC, r = R.DOWNTEMPO, b = B.SUB_SPARSE, bs = I.SUB_BASS, pad = I.AIR_PAD)))
    base("raga-evening", "Raga Evening", "ראגה לערב", "A melody unfolds slowly, then the pulse arrives.", "מנגינה שנפתחת לאט, ואז מגיע הדופק.",
        S.MIXOLYDIAN, H.MODAL_DRONE, R.INDIAN_KEHERWA, 84..96, M.TAQSIM, A.DRONE, B.PEDAL, F.TAQSIM_THEN_TUNE, C.SLOW_BUILD, x(42, 52, 66, 4, 34), "spiritual mysterious",
        v(I.SAZ, ch = I.DRONE, bs = I.FRETLESS_BASS, pc = I.KIT_SOFT_PERC), listOf(v(I.FLUTE), v(I.VIOLIN), v(I.SANTUR)),
        listOf(q(T.FREE, r = R.RUBATO, f = F.THROUGH_COMPOSED), q(T.mode("double harmonic", "סולם הרמוני כפול"), s = S.DOUBLE_HARMONIC, m = M.ORNAMENTED), q(T.LIVELY, s = S.DORIAN, m = M.FOLK_DANCE)))
    base("kingston-sun", "Kingston Sun", "שמש בקינגסטון", "Roots reggae with a patient bass.", "רגאיי שורשי עם בס סבלני.",
        S.MAJOR, H.REGGAE, R.REGGAE_ONE_DROP, 72..82, M.HOOK, A.SKANK, B.REGGAE, F.VERSE_CHORUS, C.STEADY, x(48, 40, 10, 18, 24), "warm groovy bright",
        v(I.ORGAN_JAZZ, ch = I.CLEAN_ELECTRIC, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.TROMBONE, ch = I.ORGAN_JAZZ), v(I.TENOR_SAX), v(I.CLEAN_ELECTRIC, ch = I.UPRIGHT_PIANO)),
        listOf(q(T.MINOR, s = S.MINOR, m = M.SPARSE), q(T.on("ska", "סקא", 1.8f, 14), r = R.SKA, b = B.WALKING), q(T.SLOW, a = A.BLOCK_SOFT, b = B.ROOTS_LONG)))
    base("rio-street", "Rio Street", "רחוב בריו", "Samba that smiles before it runs.", "סמבה שמחייכת לפני שהיא רצה.",
        S.MAJOR, H.BOSSA, R.SAMBA, 96..108, M.HOOK, A.BOSSA_GUITAR, B.TUMBAO, F.VERSE_CHORUS, C.SPARSE_TO_FULL, x(76, 58, 18, 46, 16), "festive energetic groovy",
        v(I.FLUTE, ch = I.NYLON_GUITAR, bs = I.FINGER_BASS, pc = I.KIT_LATIN), listOf(v(I.TROMBONE), (v(I.CHOIR_OO) was "voice"), v(I.ACCORDION, ch = I.UKULELE)),
        listOf(q(T.EVENING, r = R.BOSSA, m = M.LYRICAL), q(T.MINOR, s = S.MELODIC_MINOR, a = A.MONTUNO), q(T.LIVELY, b = B.OCTAVES, m = M.CALL_RESPONSE)))
    base("cuban-night", "Cuban Night", "לילה קובני", "Swaying montuno from an open doorway.", "מונטונו מתנדנד מפתח דלת פתוחה.",
        S.MAJOR, H.LATIN_MONTUNO, R.SON_CLAVE, 88..100, M.CALL_RESPONSE, A.MONTUNO, B.TUMBAO, F.VERSE_CHORUS, C.SPARSE_TO_FULL, x(62, 52, 26, 28, 16), "groovy warm festive",
        v(I.TRUMPET, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_LATIN), listOf(v(I.STEEL_GUITAR, ch = I.UPRIGHT_PIANO), v(I.FLUTE, ch = I.GRAND_PIANO), (v(I.CHOIR_OO) was "voice")),
        listOf(q(T.MINOR, s = S.HARMONIC_MINOR, m = M.HOOK), q(T.SLOW, r = R.RUMBA_BOLERO, a = A.ARP_WAVE), q(T.LIVELY, r = R.CHA_CHA, h = H.JAZZ_FUNCTIONAL)))
    base("andes-wind", "Andes Wind", "רוח מהאנדים", "Mountain tunes at high altitude.", "מנגינות הרים מגובה רב.",
        S.MINOR_PENTATONIC, H.FOLK_SIMPLE, R.FOLK_STOMP, 86..98, M.FOLK_DANCE, A.STRUM_FOLK, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(50, 48, 24, 8, 32), "wistful bright",
        v(I.OCARINA, ch = I.UKULELE, bs = I.ACOUSTIC_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.MANDOLIN), v(I.RECORDER, ch = I.STEEL_GUITAR), v(I.HARP)),
        listOf(q(T.SLOW, r = R.SLOW_6_8, m = M.LYRICAL), q(T.MAJOR, s = S.MAJOR, h = H.POP_DIATONIC), q(T.QUIET, r = R.NONE, a = A.ARP_WAVE)))
    base("tango-corner", "Tango Corner", "פינת טנגו", "Sharp steps, long looks.", "צעדים חדים ומבטים ארוכים.",
        S.HARMONIC_MINOR, H.ROMANTIC, R.TANGO, 118..130, M.CLASSICAL_PERIOD, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.TERNARY, C.WAVES, x(58, 52, 36, 38, 22), "romantic mysterious elegant",
        v(I.ACCORDION, co = I.VIOLIN, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS), listOf(v(I.VIOLIN, co = I.ACCORDION), v(I.CELLO, co = I.ACCORDION), v(I.NYLON_GUITAR) no COUNTER),
        listOf(q(T.SLOW, a = A.ARP_WAVE, m = M.LYRICAL), q(T.WALTZ, r = R.WALTZ, a = A.OOM_PAH), q(T.ELECTRIC, r = R.DOWNTEMPO, b = B.SUB_SPARSE, bs = I.SUB_BASS, m = M.SPARSE)))
    base("silk-lantern", "Silk Lantern", "פנס משי", "Graceful Chinese-style melody under paper lamps.", "מנגינה חיננית ברוח סינית, תחת פנסי נייר.",
        S.MAJOR_PENTATONIC, H.MODAL_DRONE, R.NONE, 64..76, M.ORNAMENTED, A.ARP_WAVE, B.PEDAL, F.STROPHIC_VARIATIONS, C.WAVES, x(30, 40, 50, 8, 40), "elegant wistful",
        v(I.EASTERN_VIOLIN, ch = I.KOTO, bs = I.CELLO), listOf(v(I.FLUTE), v(I.KOTO, ch = I.HARP), v(I.SANTUR, ch = I.KOTO)),
        listOf(q(T.MINOR, s = S.MINOR_PENTATONIC, m = M.LYRICAL), q(T.LIVELY, m = M.FOLK_DANCE, a = A.OSTINATO), q(T.drum(1.2f), r = R.TAIKO_SLOW, f = F.VERSE_CHORUS, pc = I.KIT_FRAME_DRUMS)))
    base("trinidad-pans", "Island Handpans", "האנדפאן באיים", "Handpans dancing in the shade.", "צלילי האנדפאן רוקדים בצל.",
        S.MAJOR, H.POP_DIATONIC, R.SAMBA, 88..98, M.PLAYFUL, A.TREMOLO_BED, B.TUMBAO, F.VERSE_CHORUS, C.WAVES, x(66, 58, 12, 14, 22), "festive bright playful",
        v(I.HANDPAN, ch = I.HANDPAN, bs = I.FINGER_BASS, pc = I.KIT_LATIN), listOf(v(I.TRUMPET), v(I.FLUTE), v(I.MARIMBA)),
        listOf(q(T.EVENING, r = R.REGGAE_ONE_DROP, a = A.SKANK, b = B.REGGAE), q(T.MINOR, s = S.MINOR, m = M.HOOK), q(T.LIVELY, r = R.SKA, b = B.WALKING)))
    base("caucasus-gate", "Caucasus Gate", "שער הקווקז", "Mountain melody and frame drum in a stately six.", "מנגינת הרים ותוף מסגרת במשקל שש חגיגי.",
        S.HARMONIC_MINOR, H.MODAL_DRONE, R.SLOW_6_8, 112..126, M.ORNAMENTED, A.DRONE, B.PEDAL, F.STROPHIC_VARIATIONS, C.SLOW_BUILD, x(40, 40, 50, 10, 38), "wistful mysterious",
        v(I.CELLO, ch = I.DRONE, bs = I.FRETLESS_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.CLARINET, ch = I.ACCORDION), v(I.KEMENCHE), v(I.SAZ)),
        listOf(q(T.FREE, r = R.RUBATO, m = M.TAQSIM), q(T.mode("eastern mode", "גוון מזרחי"), s = S.PHRYGIAN_DOMINANT, m = M.CHANT), q(T.LIVELY, m = M.FOLK_DANCE, a = A.OSTINATO)))
}

internal fun CategoryBook.seasonal() {
    base("snow-sleigh", "Snow Sleigh", "מזחלת בשלג", "A cheerful winter tune at a trotting pace.", "מנגינת חורף עליזה בקצב של דהירה קלה.",
        S.MAJOR, H.HOLIDAY, R.SLEIGH, 108..120, M.PLAYFUL, A.BLOCK_RHYTHMIC, B.OOM, F.SONG_AABA, C.WAVES, x(62, 52, 16, 28, 24), "festive bright playful",
        v(I.GLOCKENSPIEL, ch = I.STRINGS_PIZZ, pad = I.STRING_ENSEMBLE, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.FLUTE), v(I.TRUMPET, ch = I.GRAND_PIANO), v(I.CLARINET)),
        listOf(q(T.SWING, r = R.SWING, b = B.WALKING, sw = .7f), q(T.WALTZ, r = R.WALTZ, a = A.OOM_PAH), q(T.QUIET, r = R.NONE, a = A.ARP_WAVE, b = B.ROOTS_LONG)))
    base("christmas-eve", "Christmas Eve", "ערב חג המולד", "Hushed carol-like melody by candlelight.", "מנגינה שקטה ברוח מזמורי החג, לאור נרות.",
        S.MAJOR, H.HOLIDAY, R.NONE, 72..84, M.LYRICAL, A.BLOCK_SOFT, B.ROOTS_LONG, F.STROPHIC_VARIATIONS, C.GENTLE_ARCH, x(24, 32, 12, 34, 50), "warm calm festive",
        v(I.CHOIR_AH, ch = I.GRAND_PIANO, bs = I.CELLO), listOf(v(I.CELESTA, ch = I.HARP), v(I.FRENCH_HORN), v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR)),
        listOf(q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS), q(T.MINOR, s = S.DORIAN, h = H.CLASSICAL_FUNCTIONAL), q(T.RICH, h = H.JAZZ_FUNCTIONAL, a = A.JAZZ_COMP)))
    base("fireside-jazz", "Fireside Jazz", "ג'אז ליד האח", "Winter swing with a scarf on.", "סווינג חורפי עם צעיף.",
        S.MAJOR, H.HOLIDAY, R.SWING, 104..118, M.HOOK, A.JAZZ_COMP, B.WALKING, F.JAZZ_HEAD_SOLOS, C.WAVES, x(44, 46, 24, 66, 24), "warm festive nostalgic",
        v(I.VIBRAPHONE, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.TENOR_SAX), v(I.TRUMPET_MUTED), v(I.GRAND_PIANO, ch = I.JAZZ_GUITAR)),
        listOf(q(T.CANDLE, r = R.SWING_BALLAD, b = B.ROOTS_LONG), q(T.LATIN, r = R.BOSSA, b = B.BOSSA, sw = 0f), q(T.WALTZ, r = R.JAZZ_WALTZ, a = A.BLOCK_SOFT)), sw = .7f)
    base("winter-window", "Winter Window", "חלון חורפי", "Frost patterns drawn on cold glass.", "ציורי כפור על זכוכית קרה.",
        S.LYDIAN, H.IMPRESSIONIST, R.NONE, 66..78, M.ARPEGGIO_TUNE, A.ARP_WAVE, B.NONE, F.TERNARY, C.WAVES, x(20, 40, 8, 48, 56), "dreamy calm wistful",
        v(I.CELESTA, ch = I.HARP, pad = I.STRING_ENSEMBLE), listOf(v(I.FELT_PIANO), v(I.VIOLIN), v(I.CHOIR_OO)),
        listOf(q(T.MINOR, s = S.MINOR, h = H.CINEMATIC), q(T.WALTZ, r = R.NONE_3, a = A.MUSIC_BOX_FIGURE), q(T.SLOW, m = M.SPARSE, a = A.SUSTAINED)))
    base("spring-market", "Spring Market", "שוק אביבי", "Fresh melodies with the windows open.", "מנגינות רעננות, בחלונות פתוחים.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.SOFT_BACKBEAT, 104..116, M.CLASSICAL_PERIOD, A.ALBERTI, B.ROOT_FIFTH, F.RONDO, C.WAVES, x(48, 54, 20, 16, 24), "bright playful",
        v(I.FLUTE, ch = I.STRINGS_PIZZ, bs = I.UPRIGHT_BASS, pc = I.KIT_SOFT_PERC), listOf(v(I.VIOLIN), v(I.CLARINET, ch = I.UKULELE), v(I.MARIMBA)),
        listOf(q(T.QUIET, r = R.NONE, a = A.ARP_WAVE), q(T.MODAL, s = S.LYDIAN, h = H.IMPRESSIONIST), q(T.LATIN, r = R.BOSSA, b = B.BOSSA)))
    base("summer-terrace", "Summer Terrace", "מרפסת קיץ", "Iced drinks, bare feet, slow samba.", "משקאות קרים, רגליים יחפות וסמבה איטית.",
        S.MAJOR, H.SOUL_7THS, R.SAMBA, 78..88, M.HOOK, A.STRUM_POP, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(52, 44, 14, 44, 20), "bright warm groovy",
        v(I.NYLON_GUITAR, ch = I.UKULELE, bs = I.ACOUSTIC_BASS, pc = I.KIT_LATIN), listOf((v(I.HANDPAN, ch = I.NYLON_GUITAR) was "steel pan"), v(I.ALTO_SAX), v(I.WHISTLE)),
        listOf(q(T.EVENING, r = R.RUMBA_BOLERO, a = A.ARP_WAVE), q(T.DANCE, r = R.HOUSE, b = B.HOUSE_OFFBEAT), q(T.MINOR, s = S.DORIAN, h = H.BOSSA)))
    base("autumn-path", "Autumn Path", "שביל בסתיו", "Amber light, slow steps, wandering thoughts.", "אור ענבר, צעדים איטיים ומחשבות נודדות.",
        S.MELODIC_MINOR, H.ROMANTIC, R.NONE, 68..80, M.LYRICAL, A.ARP_WAVE, B.ROOTS_LONG, F.SONG_AABA, C.DESCENDING, x(26, 34, 22, 44, 36), "wistful warm nostalgic",
        v(I.CELLO, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS), listOf(v(I.CLARINET), v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR), v(I.FLUGELHORN)),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.POP_DIATONIC), q(T.SWING, r = R.SWING_BALLAD, h = H.JAZZ_FUNCTIONAL, sw = .6f), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS)))
    base("ramadan-evening", "Ramadan Evening", "ערב רמדאן", "Lantern-lit warmth after the fast is broken.", "חום של פנסים אחרי שבירת הצום.",
        S.RAST, H.MAQAM, R.WAHDA, 82..92, M.CHANT, A.HETEROPHONY, B.PEDAL, F.NIGUN_PARTS, C.GENTLE_ARCH, x(38, 42, 50, 6, 34), "spiritual warm festive",
        v(I.NEY, co = I.OUD, ch = I.QANUN, bs = I.UPRIGHT_BASS, pc = I.KIT_FRAME_DRUMS), listOf((v(I.MENS_CHOIR) was "voice"), v(I.QANUN, ch = I.OUD), v(I.EASTERN_VIOLIN)),
        listOf(q(T.QUIET, r = R.FRAME_DRUM_SLOW, m = M.TAQSIM), q(T.maqam("Huzam", "הוזאם"), s = S.HUZAM, m = M.ORNAMENTED), q(T.LIVELY, r = R.MAQSUM, m = M.CALL_RESPONSE)))
    base("eid-morning", "Eid Morning", "בוקר עיד", "New clothes, sweets and a festive rhythm.", "בגדים חדשים, ממתקים ומקצב חגיגי.",
        S.AJAM, H.MAQAM, R.MAQSUM, 106..118, M.FOLK_DANCE, A.HETEROPHONY, B.ROOT_FIFTH, F.VERSE_CHORUS, C.SPARSE_TO_FULL, x(70, 54, 42, 8, 18), "festive bright energetic",
        v(I.EASTERN_VIOLIN, co = I.QANUN, ch = I.OUD, bs = I.FRETLESS_BASS, pc = I.KIT_DARBUKA), listOf(v(I.QANUN, co = I.NEY), v(I.CLARINET), v(I.BUZUQ)),
        listOf(q(T.EVENING, r = R.WAHDA, m = M.ORNAMENTED), q(T.maqam("Rast", "ראסט"), s = S.RAST, m = M.CALL_RESPONSE), q(T.on("khaliji", "חליג'י", .9f), r = R.KHALIJI, b = B.EASTERN_OSTINATO)))
    base("hanukkah-lights", "Hanukkah Lights", "אורות חנוכה", "Spinning-top tunes and warm doughnuts.", "מנגינות של סביבונים וסופגניות חמות.",
        S.HARMONIC_MINOR, H.KLEZMER, R.KLEZMER_SHER, 100..112, M.PLAYFUL, A.OOM_PAH, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(60, 54, 30, 12, 18), "festive playful warm",
        v(I.KLEZMER_CLARINET, ch = I.ACCORDION, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.GLOCKENSPIEL, ch = I.STRINGS_PIZZ), v(I.VIOLIN), v(I.UPRIGHT_PIANO)),
        listOf(q(T.QUIET, r = R.NONE, a = A.FINGERPICK), q(T.MAJOR, s = S.MAJOR, h = H.HASIDIC_MAJOR), q(T.LIVELY, r = R.HORA, m = M.FOLK_DANCE)))
    base("purim-parade", "Purim Parade", "עדלאידע", "Masks, rattles and cheeky brass.", "תחפושות, רעשנים וכלי נשיפה חצופים.",
        S.AHAVA_RABA, H.HASIDIC_FREYGISH, R.POLKA, 120..134, M.PLAYFUL, A.OOM_PAH, B.OOM, F.RONDO, C.SPARSE_TO_FULL, x(82, 64, 36, 8, 14), "festive playful energetic",
        v(I.TRUMPET, co = I.KLEZMER_CLARINET, ch = I.ACCORDION, bs = I.TUBA, dr = I.KIT_ACOUSTIC), listOf(v(I.KLEZMER_CLARINET, co = I.TROMBONE), v(I.XYLOPHONE), v(I.VIOLIN)),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.HASIDIC_MAJOR), q(T.SLOW, r = R.HASIDIC_WALTZ, m = M.NIGUN), q(T.DANCE, r = R.HASIDIC_DANCE, m = M.NIGUN)))
    base("sukkah-guests", "Sukkah Guests", "אורחים בסוכה", "Holiday warmth beneath palm branches.", "חום של חג מתחת לסכך.",
        S.MAJOR, H.HASIDIC_MAJOR, R.HORA, 100..112, M.NIGUN, A.STRUM_FOLK, B.ROOT_FIFTH, F.NIGUN_PARTS, C.WAVES, x(54, 48, 24, 12, 20), "festive warm",
        v(I.MANDOLIN, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.KLEZMER_CLARINET), v(I.FLUTE), v(I.MENS_CHOIR, ch = I.ACCORDION)),
        listOf(q(T.QUIET, r = R.NONE, a = A.FINGERPICK, m = M.LYRICAL), q(T.MINOR, s = S.MINOR, h = H.HASIDIC_MINOR), q(T.LIVELY, r = R.HASIDIC_DANCE, b = B.OOM)))
    base("seder-night", "Seder Night", "ליל הסדר", "Old table songs, asked and answered.", "שירי שולחן עתיקים, בשאלה ובתשובה.",
        S.MINOR, H.HASIDIC_MINOR, R.NIGUN_WALK, 88..100, M.CALL_RESPONSE, A.BLOCK_SOFT, B.ROOT_FIFTH, F.STROPHIC_VARIATIONS, C.SPARSE_TO_FULL, x(42, 44, 24, 20, 28), "warm festive nostalgic",
        v(I.CLARINET, co = I.VIOLIN, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS), listOf(v(I.VIOLIN, co = I.CELLO), v(I.FLUTE, ch = I.NYLON_GUITAR), v(I.OUD, ch = I.NYLON_GUITAR) no COUNTER),
        listOf(q(T.QUIET, r = R.NONE, m = M.NIGUN), q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH), q(T.LIVELY, r = R.HORA, a = A.STRUM_FOLK)))
    base("honey-apple", "Honey and Apple", "תפוח בדבש", "Soft new-year hopes for the Jewish autumn holidays.", "תקוות רכות לשנה חדשה, לחגי תשרי.",
        S.ADONAI_MALACH, H.HASIDIC_MAJOR, R.NONE, 76..88, M.LYRICAL, A.ARP_WAVE, B.ROOTS_LONG, F.TERNARY, C.GENTLE_ARCH, x(28, 38, 24, 28, 36), "warm spiritual calm",
        v(I.CLARINET, ch = I.HARP, bs = I.CELLO), listOf(v(I.VIOLIN), (v(I.CHOIR_OO, ch = I.NYLON_GUITAR) was "voice"), v(I.FLUTE)),
        listOf(q(T.MINOR, s = S.MAGEN_AVOT, h = H.HASIDIC_MINOR), q(T.WALTZ, r = R.HASIDIC_WALTZ, m = M.NIGUN), q(T.SUNNY, r = R.NIGUN_WALK, a = A.FINGERPICK)))
    base("harvest-day", "Harvest Day", "חג הביכורים", "White clothes, baskets and country dances.", "בגדים לבנים, טנא וריקודי שדה.",
        S.DORIAN, H.FOLK_SIMPLE, R.HORA, 108..120, M.FOLK_DANCE, A.STRUM_FOLK, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(58, 54, 24, 8, 20), "festive bright nostalgic",
        v(I.FLUTE, ch = I.MANDOLIN, bs = I.ACOUSTIC_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.RECORDER), v(I.ACCORDION, ch = I.STEEL_GUITAR), v(I.VIOLIN)),
        listOf(q(T.SLOW, r = R.SLOW_6_8, m = M.LYRICAL), q(T.MAJOR, s = S.MAJOR, m = M.HOOK), q(T.on("dabke", "דבקה", 1.1f), r = R.DABKE, a = A.BLOCK_RHYTHMIC, pc = I.KIT_DARBUKA)))
    base("midnight-toast", "Midnight Toast", "כוסית בחצות", "Sparkling groove for counting down the year.", "גרוב נוצץ לספירה לאחור של השנה החדשה.",
        S.MAJOR, H.SOUL_7THS, R.DISCO, 114..122, M.HOOK, A.HOUSE_STABS, B.OCTAVES, F.VERSE_CHORUS, C.SLOW_BUILD, x(76, 48, 8, 50, 22), "festive energetic elegant",
        v(I.BRASS_SECTION, ch = I.GRAND_PIANO, pad = I.STRING_ENSEMBLE, bs = I.FINGER_BASS, dr = I.KIT_HOUSE), listOf(v(I.VIBRAPHONE), v(I.SYNTH_LEAD, ch = I.ANALOG_PAD), v(I.TENOR_SAX)),
        listOf(q(T.EVENING, r = R.DOWNTEMPO, b = B.SYNCOPATED), q(T.SWING, r = R.SWING, b = B.WALKING, sw = .7f, dr = I.KIT_BRUSH), q(T.MINOR, s = S.DORIAN, h = H.HOUSE_VAMP)))
    base("rose-petals", "Rose Petals", "עלי ורדים", "Love-day music that stays on the right side of sweet.", "מוזיקה ליום האהבה, מתוקה במידה.",
        S.MAJOR, H.ROMANTIC, R.SLOW_6_8, 90..104, M.LYRICAL, A.ARP_WAVE, B.ROOTS_LONG, F.SONG_AABA, C.GENTLE_ARCH, x(30, 34, 26, 48, 38), "romantic warm",
        v(I.VIOLIN, ch = I.GRAND_PIANO, pad = I.WARM_PAD, bs = I.UPRIGHT_BASS), listOf(v(I.SOPRANO_SAX, ch = I.RHODES), v(I.NYLON_GUITAR, ch = I.HARP), v(I.FLUGELHORN)),
        listOf(q(T.LATIN, r = R.RUMBA_BOLERO, b = B.TUMBAO, pc = I.KIT_LATIN), q(T.WALTZ, r = R.WALTZ, a = A.BROKEN_TENTHS), q(T.RICH, h = H.JAZZ_FUNCTIONAL, r = R.SWING_BALLAD, sw = .6f)))
}
