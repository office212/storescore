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

internal fun CategoryBook.office() {
    base("clear-desk", "Clear Desk", "שולחן נקי", "Repeating piano figures that stay out of your way.", "תבניות פסנתר חוזרות שלא מפריעות לעבוד.",
        S.MAJOR, H.MINIMALIST, R.NONE, 88..98, M.MINIMAL_CELLS, A.OSTINATO, B.NONE, F.GROOVE_LAYERS, C.SLOW_BUILD, x(28, 42, 0, 26, 34), "focus calm",
        v(I.FELT_PIANO, ch = I.FELT_PIANO, pad = I.WARM_PAD), listOf(v(I.MARIMBA), v(I.CELLO), v(I.VIBRAPHONE, ch = I.GRAND_PIANO)),
        listOf(q(T.MINOR, s = S.DORIAN, h = H.CINEMATIC), q(T.SLOW, m = M.SPARSE, a = A.BLOCK_SOFT), q(T.WALTZ, r = R.NONE_3, a = A.ARP_WAVE)))
    base("deep-work", "Deep Work", "עבודה עמוקה", "An almost still field of sound for long concentration.", "מרחב צליל כמעט דומם, לריכוז ארוך.",
        S.DORIAN, H.AMBIENT_FLOAT, R.NONE, 56..66, M.AMBIENT_TONES, A.SUSTAINED, B.PEDAL, F.AMBIENT_ARC, C.STEADY, x(12, 10, 0, 40, 60), "focus calm dreamy",
        v(I.RHODES, ch = I.ANALOG_PAD, pad = I.AIR_PAD, bs = I.SUB_BASS), listOf(v(I.FELT_PIANO), v(I.SOFT_LEAD, ch = I.GLASS_PAD), v(I.CELLO, ch = I.WARM_PAD)),
        listOf(q(T.MAJOR, s = S.MAJOR_PENTATONIC, a = A.ARP_WAVE), q(T.MODAL, s = S.LYDIAN, h = H.IMPRESSIONIST), q(T.ELECTRIC, r = R.DOWNTEMPO, b = B.SUB_SPARSE, dr = I.KIT_ELECTRONIC, m = M.MINIMAL_CELLS)))
    base("marimba-loops", "Marimba Loops", "מעגלי מרימבה", "Interlocking wooden patterns with a steady inner clock.", "תבניות עץ משתלבות, עם שעון פנימי יציב.",
        S.MIXOLYDIAN, H.MINIMALIST, R.NONE, 112..124, M.MINIMAL_CELLS, A.ARP_UP, B.POP_EIGHTHS, F.GROOVE_LAYERS, C.WAVES, x(42, 60, 0, 16, 24), "focus bright",
        v(I.MARIMBA, ch = I.MARIMBA, bs = I.FINGER_BASS), listOf(v(I.CLARINET), v(I.VIBRAPHONE, co = I.FLUTE), v(I.STRINGS_PIZZ)),
        listOf(q(T.EVENING, a = A.OSTINATO, b = B.ROOTS_LONG), q(T.MINOR, s = S.DORIAN, h = H.AMBIENT_FLOAT), q(T.SIX, r = R.SLOW_6_8, m = M.ARPEGGIO_TUNE)))
    base("light-pulse", "Light Pulse", "דופק קל", "Soft electronic motion that keeps the afternoon moving.", "תנועה אלקטרונית רכה שמקדמת את אחר הצהריים.",
        S.MAJOR, H.HOUSE_VAMP, R.DOWNTEMPO, 98..108, M.ARPEGGIO_TUNE, A.ARP_UP, B.SUB_SPARSE, F.GROOVE_LAYERS, C.SLOW_BUILD, x(40, 40, 0, 36, 32), "focus bright",
        v(I.SYNTH_PLUCK, ch = I.ANALOG_PAD, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.FELT_PIANO), v(I.GLOCKENSPIEL, ch = I.WARM_PAD), v(I.CLEAN_ELECTRIC)),
        listOf(q(T.QUIET, r = R.NONE, a = A.SUSTAINED), q(T.MINOR, s = S.MINOR, h = H.SYNTHWAVE), q(T.LIVELY, r = R.HOUSE, b = B.HOUSE_OFFBEAT)))
    base("quiet-strings", "Quiet Strings", "מיתרים שקטים", "Slow strings, warm in the middle and never dramatic.", "כלי קשת איטיים וחמים, בלי דרמה.",
        S.MAJOR, H.CINEMATIC, R.NONE, 64..74, M.LYRICAL, A.SUSTAINED, B.ARCO_LINE, F.TERNARY, C.WAVES, x(22, 24, 10, 38, 46), "focus calm elegant",
        v(I.VIOLA, ch = I.STRING_ENSEMBLE, bs = I.CELLO), listOf(v(I.CLARINET), v(I.FRENCH_HORN), v(I.FELT_PIANO)),
        listOf(q(T.MINOR, s = S.MINOR, h = H.ROMANTIC), q(T.PLUCKED, a = A.OSTINATO, m = M.MINIMAL_CELLS, ch = I.STRINGS_PIZZ), q(T.WALTZ, r = R.NONE_3, m = M.CLASSICAL_PERIOD)))
    base("desk-guitar", "Desk Guitar", "גיטרה בעבודה", "Even fingerpicking, warm and unobtrusive.", "פריטה אחידה, חמה ולא מתבלטת.",
        S.MAJOR, H.FOLK_SIMPLE, R.NONE, 84..94, M.ARPEGGIO_TUNE, A.FINGERPICK, B.ROOTS_LONG, F.STROPHIC_VARIATIONS, C.STEADY, x(30, 42, 6, 24, 24), "focus warm",
        v(I.NYLON_GUITAR, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS), listOf(v(I.STEEL_GUITAR, ch = I.NYLON_GUITAR), v(I.CELLO), v(I.KALIMBA)),
        listOf(q(T.MINOR, s = S.DORIAN, h = H.CELTIC), q(T.GROOVE, r = R.SOFT_BACKBEAT, b = B.SYNCOPATED, pc = I.KIT_SOFT_PERC), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS)))
    base("baroque-focus", "Baroque Focus", "ריכוז בארוקי", "Orderly baroque lines, tidy as a good spreadsheet.", "קווים בארוקיים מסודרים, כמו טבלה טובה.",
        S.MAJOR, H.BAROQUE_SEQUENCE, R.NONE, 92..104, M.BAROQUE_SPIN, A.BROKEN_TENTHS, B.BAROQUE_WALK, F.RONDO, C.STEADY, x(38, 58, 24, 20, 30), "focus elegant",
        v(I.HARPSICHORD, ch = I.HARPSICHORD, bs = I.CELLO), listOf(v(I.FLUTE), v(I.OBOE, bs = I.BASSOON), v(I.FELT_PIANO, ch = I.FELT_PIANO)),
        listOf(q(T.SLOW, a = A.SUSTAINED, m = M.LYRICAL), q(T.MINOR, s = S.HARMONIC_MINOR, f = F.STROPHIC_VARIATIONS), q(T.WALTZ, r = R.NONE_3, a = A.ALBERTI)))
    base("soft-keys", "Soft Keys", "קלידים רכים", "Electric piano chords drifting past at walking pace.", "אקורדים של פסנתר חשמלי בקצב הליכה.",
        S.MAJOR, H.SOUL_7THS, R.SOFT_BACKBEAT, 78..88, M.SPARSE, A.BLOCK_SOFT, B.ROOTS_LONG, F.GROOVE_LAYERS, C.STEADY, x(30, 26, 8, 62, 26), "focus calm warm",
        v(I.RHODES, ch = I.RHODES, bs = I.FINGER_BASS, dr = I.KIT_BRUSH), listOf(v(I.VIBRAPHONE), v(I.JAZZ_GUITAR), v(I.CLARINET, ch = I.WURLI)),
        listOf(q(T.LATIN, r = R.BOSSA, b = B.BOSSA), q(T.MINOR, s = S.DORIAN, h = H.JAZZ_MODAL), q(T.LIVELY, r = R.LOFI_SWUNG, h = H.LOFI_LOOP, b = B.SYNCOPATED, sw = .4f)))
    base("calm-clinic", "Calm Clinic", "המתנה רגועה", "Reassuring and gentle, for waiting rooms.", "עדין ומרגיע, לחדרי המתנה.",
        S.LYDIAN, H.POP_DIATONIC, R.NONE, 66..76, M.LYRICAL, A.ARP_WAVE, B.ROOTS_LONG, F.TERNARY, C.STEADY, x(18, 26, 6, 34, 40), "calm focus warm",
        v(I.FELT_PIANO, ch = I.NYLON_GUITAR, pad = I.WARM_PAD, bs = I.ACOUSTIC_BASS), listOf(v(I.FLUTE), v(I.HARP, ch = I.FELT_PIANO), v(I.CLARINET)),
        listOf(q(T.SUNNY, s = S.MAJOR, a = A.FINGERPICK), q(T.SIX, r = R.SLOW_6_8, m = M.SPARSE), q(T.DREAMY, h = H.AMBIENT_FLOAT, a = A.SUSTAINED)))
    base("glass-morning", "Glass Morning", "בוקר שקוף", "Transparent bell tones over slow pads.", "צלילי פעמון שקופים מעל פדים איטיים.",
        S.MAJOR_PENTATONIC, H.AMBIENT_FLOAT, R.NONE, 72..82, M.ARPEGGIO_TUNE, A.ARP_WAVE, B.PEDAL, F.AMBIENT_ARC, C.WAVES, x(20, 34, 0, 22, 56), "focus dreamy",
        v(I.CELESTA, ch = I.GLASS_PAD, bs = I.SUB_BASS), listOf(v(I.VIBRAPHONE), v(I.HARP), (v(I.GLOCKENSPIEL, ch = I.AIR_PAD) was "music box")),
        listOf(q(T.MINOR, s = S.MINOR_PENTATONIC, h = H.CINEMATIC), q(T.SLOW, a = A.SUSTAINED, m = M.AMBIENT_TONES), q(T.BUILD, r = R.DOWNTEMPO, f = F.GROOVE_LAYERS, dr = I.KIT_ELECTRONIC)))
}

internal fun CategoryBook.kids() {
    base("ukulele-jump", "Ukulele Jump", "יוקללי קופץ", "A skipping ukulele song with a silly grin.", "שיר יוקללי מדלג, עם חיוך שטותי.",
        S.MAJOR, H.POP_DIATONIC, R.KIDS_BOUNCE, 112..124, M.PLAYFUL, A.STRUM_POP, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(66, 52, 8, 6, 14), "playful bright energetic",
        v(I.XYLOPHONE, ch = I.UKULELE, bs = I.TUBA, pc = I.KIT_SOFT_PERC), listOf(v(I.WHISTLE), v(I.RECORDER), v(I.CLARINET, co = I.GLOCKENSPIEL)),
        listOf(q(T.QUIET, a = A.FINGERPICK, m = M.LYRICAL), q(T.SWING, r = R.SHUFFLE, b = B.WALKING, sw = .8f), q(T.LATIN, r = R.CHA_CHA, m = M.CALL_RESPONSE)))
    base("toy-parade", "Toy Parade", "מצעד צעצועים", "Tin soldiers, tiny drums and a proud little tune.", "חיילי בדיל, תופים קטנים ומנגינה גאה.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.MARCH, 108..120, M.PLAYFUL, A.OOM_PAH, B.OOM, F.RONDO, C.WAVES, x(60, 50, 14, 8, 18), "playful festive",
        v(I.WHISTLE, co = I.TRUMPET_MUTED, ch = I.ACCORDION, bs = I.TUBA, dr = I.KIT_ACOUSTIC), listOf(v(I.TRUMPET), v(I.BASSOON, ch = I.STRINGS_PIZZ), v(I.GLOCKENSPIEL, ch = I.STRINGS_PIZZ)),
        listOf(q(T.WALTZ, r = R.WALTZ, m = M.CLASSICAL_PERIOD), q(T.MINOR, s = S.HARMONIC_MINOR, a = A.BLOCK_RHYTHMIC), q(T.LIVELY, r = R.POLKA, f = F.VERSE_CHORUS)))
    base("music-box-nap", "Little Bells Nap", "פעמונים לשינה", "A lullaby on small, bright bells.", "שיר ערש על פעמונים קטנים ובהירים.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.NONE_3, 76..86, M.LYRICAL, A.MUSIC_BOX_FIGURE, B.NONE, F.TERNARY, C.DESCENDING, x(14, 34, 6, 12, 40), "calm dreamy",
        v(I.GLOCKENSPIEL, ch = I.CELESTA), listOf(v(I.CELESTA), v(I.FLUTE), (v(I.CHOIR_OO) was "voice")),
        listOf(q(T.SIX, r = R.SLOW_6_8, a = A.ARP_WAVE), q(T.DREAMY, s = S.LYDIAN, h = H.AMBIENT_FLOAT), q(T.MORNING, r = R.NONE, m = M.MINIMAL_CELLS)))
    base("xylophone-safari", "Xylophone Safari", "קסילופון בספארי", "Every animal gets its own funny little phrase.", "לכל חיה משפט קטן ומצחיק משלה.",
        S.MAJOR_PENTATONIC, H.POP_DIATONIC, R.KIDS_BOUNCE, 104..116, M.CALL_RESPONSE, A.OSTINATO, B.OOM, F.RONDO, C.WAVES, x(58, 54, 12, 10, 14), "playful bright",
        v(I.XYLOPHONE, co = I.BASSOON, ch = I.STRINGS_PIZZ, bs = I.TUBA, pc = I.KIT_SOFT_PERC), listOf(v(I.BASSOON, co = I.XYLOPHONE), v(I.CLARINET, co = I.XYLOPHONE), v(I.RECORDER, co = I.XYLOPHONE)),
        listOf(q(T.AFRO, r = R.AFROBEAT, b = B.SYNCOPATED), q(T.MINOR, s = S.MINOR, h = H.KLEZMER), q(T.SWING, r = R.SWING, b = B.WALKING, sw = .8f)))
    base("cradle-song", "Cradle Song", "שיר ערש", "Soft and slow, for the stroller corner.", "רך ואיטי, לפינה של העגלות.",
        S.MAJOR, H.FOLK_SIMPLE, R.SLOW_6_8, 84..96, M.LYRICAL, A.ARP_WAVE, B.ROOTS_LONG, F.STROPHIC_VARIATIONS, C.DESCENDING, x(14, 28, 6, 16, 42), "calm dreamy warm",
        v(I.CHOIR_OO, ch = I.NYLON_GUITAR, bs = I.ACOUSTIC_BASS), listOf(v(I.FLUTE, ch = I.HARP), v(I.CELLO, ch = I.FELT_PIANO), v(I.CELESTA)),
        listOf(q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS), q(T.MINOR, s = S.DORIAN, h = H.CELTIC), q(T.MORNING, r = R.NONE, a = A.FINGERPICK)))
    base("tiny-circus", "Tiny Circus", "קרקס קטן", "A dizzy waltz under a striped tent.", "ואלס מסחרר מתחת לאוהל מפוספס.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.WALTZ, 160..178, M.PLAYFUL, A.OOM_PAH, B.OOM, F.RONDO, C.WAVES, x(66, 58, 22, 20, 18), "playful festive nostalgic",
        v(I.ACCORDION, ch = I.ORGAN_JAZZ, bs = I.TUBA, dr = I.KIT_ACOUSTIC), listOf(v(I.CLARINET, ch = I.ACCORDION), v(I.TROMBONE), v(I.XYLOPHONE)),
        listOf(q(T.MINOR, s = S.HARMONIC_MINOR, h = H.KLEZMER), q(T.STEPPING, r = R.POLKA, m = M.FOLK_DANCE), q(T.SLOW, a = A.BROKEN_TENTHS, b = B.ROOTS_LONG)))
    base("whistle-walk", "Whistle Walk", "טיול בשריקה", "Hands in pockets, whistling down the path.", "ידיים בכיסים ושריקה לאורך השביל.",
        S.MAJOR, H.COUNTRY, R.TRAIN, 100..112, M.HOOK, A.STRUM_FOLK, B.ROOT_FIFTH, F.VERSE_CHORUS, C.STEADY, x(52, 46, 14, 10, 14), "playful bright warm",
        v(I.WHISTLE, ch = I.BANJO, bs = I.UPRIGHT_BASS, pc = I.KIT_CAJON), listOf(v(I.UKULELE, co = I.WHISTLE, ch = I.STEEL_GUITAR), v(I.CLARINET, co = I.WHISTLE, ch = I.UKULELE), v(I.MANDOLIN, co = I.WHISTLE)),
        listOf(q(T.QUIET, r = R.NONE, a = A.FINGERPICK), q(T.LIVELY, r = R.POLKA, a = A.OOM_PAH), q(T.SIX, r = R.JIG, m = M.FOLK_DANCE)))
    base("space-toys", "Space Toys", "צעצועים בחלל", "Blinking synths for small astronauts.", "סינתיסייזרים מהבהבים לאסטרונאוטים קטנים.",
        S.LYDIAN, H.SYNTHWAVE, R.POP_STRAIGHT, 106..118, M.ARPEGGIO_TUNE, A.ARP_UP, B.POP_EIGHTHS, F.GROOVE_LAYERS, C.WAVES, x(58, 54, 0, 20, 30), "playful dreamy energetic",
        v(I.SYNTH_LEAD, ch = I.SYNTH_PLUCK, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.GLOCKENSPIEL, pad = I.GLASS_PAD), v(I.SOFT_LEAD, ch = I.CELESTA), v(I.SYNTH_PLUCK, ch = I.ANALOG_PAD)),
        listOf(q(T.QUIET, r = R.DOWNTEMPO, m = M.PLAYFUL, b = B.SUB_SPARSE), q(T.DANCE, r = R.DISCO, b = B.OCTAVES), q(T.MAJOR, s = S.MAJOR, h = H.POP_DIATONIC)))
    base("story-time", "Story Time", "שעת סיפור", "Once upon a time, played by a tiny orchestra.", "היה היה פעם, בביצוע תזמורת קטנטנה.",
        S.MAJOR, H.IMPRESSIONIST, R.NONE, 80..92, M.CLASSICAL_PERIOD, A.ARP_WAVE, B.ARCO_LINE, F.THROUGH_COMPOSED, C.WAVES, x(32, 42, 20, 32, 34), "dreamy warm playful",
        v(I.OBOE, ch = I.HARP, bs = I.CELLO), listOf(v(I.FLUTE, co = I.CLARINET), v(I.CLARINET, co = I.BASSOON), v(I.CELESTA, pad = I.STRING_ENSEMBLE)),
        listOf(q(T.PLUCKED, a = A.BLOCK_RHYTHMIC, m = M.PLAYFUL), q(T.MODAL, s = S.DORIAN, h = H.CINEMATIC), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS)))
    base("family-outing", "Family Outing", "יום כיף משפחתי", "Easy pop that suits both parents and toddlers.", "פופ קליל שמתאים גם להורים וגם לפעוטות.",
        S.MAJOR, H.POP_DIATONIC, R.POP_STRAIGHT, 96..106, M.HOOK, A.STRUM_POP, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(56, 44, 6, 14, 16), "bright warm playful",
        v(I.GLOCKENSPIEL, ch = I.STEEL_GUITAR, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.UPRIGHT_PIANO), v(I.MARIMBA, ch = I.UKULELE), v(I.TRUMPET, ch = I.UPRIGHT_PIANO)),
        listOf(q(T.QUIET, r = R.SOFT_BACKBEAT, a = A.FINGERPICK), q(T.GROOVE, r = R.SOUL, h = H.GOSPEL), q(T.LATIN, r = R.REGGAE_ONE_DROP, a = A.SKANK, b = B.REGGAE)))
}

internal fun CategoryBook.mediterranean() {
    base("greek-islands", "Greek Islands", "איי יוון", "Syrtos dance tunes with salt on their lips.", "ריקודי סירטוס עם טעם של מלח.",
        S.MAJOR, H.GREEK, R.SYRTOS, 112..126, M.FOLK_DANCE, A.STRUM_FOLK, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(64, 56, 36, 10, 16), "festive bright",
        v(I.BOUZOUKI, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.VIOLIN), v(I.CLARINET), v(I.ACCORDION, ch = I.BOUZOUKI)),
        listOf(q(T.SLOW, a = A.TREMOLO_BED, b = B.ROOTS_LONG), q(T.MINOR, s = S.HARMONIC_MINOR, h = H.POP_MINOR), q(T.on("seven-eight", "קלמטיאנוס", 1.1f), r = R.KALAMATIANO, m = M.CALL_RESPONSE)))
    base("taverna", "Taverna", "טברנה", "A measured hasapiko, arms on shoulders.", "חסאפיקו מדוד, יד על כתף.",
        S.HARMONIC_MINOR, H.GREEK, R.HASAPIKO, 92..104, M.ORNAMENTED, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.VERSE_CHORUS, C.SLOW_BUILD, x(50, 50, 44, 14, 18), "warm nostalgic",
        v(I.BOUZOUKI, co = I.ACCORDION, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS), listOf(v(I.ACCORDION, co = I.BOUZOUKI), v(I.VIOLIN), v(I.NYLON_GUITAR, ch = I.BOUZOUKI)),
        listOf(q(T.QUIET, r = R.NONE, a = A.ARP_WAVE), q(T.LIVELY, r = R.SYRTOS, m = M.FOLK_DANCE), q(T.mode("Hitzaz", "חיצאז"), s = S.PHRYGIAN_DOMINANT, h = H.ANDALUSIAN)))
    base("port-blues", "Port Blues", "בלוז של נמל", "Smoky harbour song in a heavy nine-beat step.", "שיר נמל מעושן, בצעד כבד של תשע פעימות.",
        S.PHRYGIAN_DOMINANT, H.GREEK, R.ZEIBEKIKO, 76..88, M.TAQSIM, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.TAQSIM_THEN_TUNE, C.WAVES, x(40, 44, 56, 12, 24), "wistful nostalgic mysterious",
        v(I.BOUZOUKI, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS), listOf(v(I.CLARINET), v(I.VIOLIN, ch = I.BOUZOUKI), v(I.ACCORDION)),
        listOf(q(T.MINOR, s = S.HARMONIC_MINOR, m = M.LYRICAL), q(T.LIVELY, r = R.HASAPIKO, m = M.ORNAMENTED), q(T.QUIET, a = A.TREMOLO_BED, b = B.ROOTS_LONG)))
    base("lisbon-longing", "Lisbon Longing", "געגוע לליסבון", "Saudade by the river: a sighing lead and rippling guitars.", "געגוע על שפת הנהר, עם גיטרות שמתגלגלות כמו מים.",
        S.HARMONIC_MINOR, H.ROMANTIC, R.NONE, 72..84, M.ORNAMENTED, A.FINGERPICK, B.ROOT_FIFTH, F.STROPHIC_VARIATIONS, C.WAVES, x(30, 40, 48, 26, 32), "wistful romantic",
        v(I.CHOIR_OO, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS), listOf(v(I.MANDOLIN, ch = I.NYLON_GUITAR), v(I.CELLO, ch = I.NYLON_GUITAR), v(I.ACCORDION)),
        listOf(q(T.MAJOR, s = S.MAJOR, a = A.STRUM_FOLK), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS), q(T.LATIN, r = R.RUMBA_BOLERO, b = B.TUMBAO, pc = I.KIT_CAJON)))
    base("tarantella", "Tarantella", "טרנטלה", "Breathless southern Italian whirl.", "סחרור דרום איטלקי עוצר נשימה.",
        S.HARMONIC_MINOR, H.ITALIAN, R.TARANTELLA, 176..198, M.FOLK_DANCE, A.STRUM_FOLK, B.ROOT_FIFTH, F.RONDO, C.SPARSE_TO_FULL, x(80, 70, 30, 10, 14), "festive energetic playful",
        v(I.MANDOLIN, ch = I.STEEL_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.ACCORDION), v(I.VIOLIN), v(I.CLARINET, ch = I.ACCORDION)),
        listOf(q(T.MAJOR, s = S.MAJOR, f = F.VERSE_CHORUS), q(T.SLOW, r = R.SLOW_6_8, a = A.TREMOLO_BED), q(T.VARIED, f = F.STROPHIC_VARIATIONS, a = A.OOM_PAH)))
    base("beach-rumba", "Beach Rumba", "רומבה על החוף", "Driving Spanish guitars with a sunny chorus.", "גיטרות ספרדיות דוהרות ופזמון שטוף שמש.",
        S.MINOR, H.ANDALUSIAN, R.RUMBA_FLAMENCA, 112..124, M.HOOK, A.RASGUEADO, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(70, 54, 28, 14, 14), "energetic festive bright",
        v(I.NYLON_GUITAR, ch = I.STEEL_GUITAR, bs = I.FINGER_BASS, pc = I.KIT_CAJON), listOf(v(I.VIOLIN), v(I.TRUMPET, ch = I.NYLON_GUITAR), v(I.ACCORDION)),
        listOf(q(T.EVENING, a = A.FINGERPICK, b = B.ROOTS_LONG), q(T.MAJOR, s = S.MAJOR, h = H.POP_DIATONIC), q(T.DANCE, r = R.HOUSE, b = B.HOUSE_OFFBEAT, dr = I.KIT_HOUSE)))
    base("buleria-night", "Buleria Night", "לילה של בולריה", "Twelve-beat flamenco with turns you do not see coming.", "פלמנקו בשתים עשרה פעימות, עם פניות מפתיעות.",
        S.PHRYGIAN, H.ANDALUSIAN, R.BULERIA, 176..198, M.ORNAMENTED, A.RASGUEADO, B.PEDAL, F.THROUGH_COMPOSED, C.WAVES, x(66, 62, 60, 12, 20), "energetic mysterious",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR, bs = I.FRETLESS_BASS, pc = I.KIT_CAJON), listOf(v(I.FLUTE), v(I.CELLO), (v(I.CHOIR_OO).named("choir", "מקהלה") was "voice")),
        listOf(q(T.mode("Spanish mode", "גוון ספרדי"), s = S.PHRYGIAN_DOMINANT, f = F.STROPHIC_VARIATIONS), q(T.FREE, r = R.RUBATO, a = A.ARP_WAVE), q(T.SLOW, m = M.TAQSIM, a = A.FINGERPICK)))
    base("andalusian-patio", "Andalusian Patio", "פטיו אנדלוסי", "Unhurried Spanish guitar among orange trees.", "גיטרה ספרדית בנחת בין עצי תפוז.",
        S.PHRYGIAN, H.ANDALUSIAN, R.NONE, 78..90, M.LYRICAL, A.ARP_UP, B.NONE, F.TERNARY, C.WAVES, x(32, 50, 44, 18, 34), "romantic warm calm",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR), listOf(v(I.FLUTE), v(I.VIOLIN), v(I.OBOE)),
        listOf(q(T.NIGHT, a = A.TREMOLO_BED, m = M.TAQSIM), q(T.MAJOR, s = S.MAJOR, h = H.ROMANTIC), q(T.on("rumba", "רומבה", 1.18f), r = R.RUMBA_FLAMENCA, a = A.RASGUEADO, pc = I.KIT_CAJON)))
    base("napoli-window", "Napoli Window", "חלון בנאפולי", "An old-fashioned serenade under the balcony.", "סרנדה מיושנת מתחת למרפסת.",
        S.MELODIC_MINOR, H.ITALIAN, R.RUMBA_BOLERO, 82..94, M.LYRICAL, A.TREMOLO_BED, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(36, 44, 42, 24, 26), "romantic nostalgic",
        v(I.MANDOLIN, co = I.MANDOLIN, ch = I.NYLON_GUITAR, bs = I.UPRIGHT_BASS), listOf(v(I.ACCORDION, ch = I.MANDOLIN), (v(I.CHOIR_OO) was "voice"), v(I.CLARINET)),
        listOf(q(T.MAJOR, s = S.MAJOR, a = A.STRUM_FOLK), q(T.WALTZ, r = R.WALTZ, a = A.OOM_PAH), q(T.SLOW, r = R.NONE, a = A.ARP_WAVE)))
    base("tel-aviv-shore", "Tel Aviv Shore", "חוף תל אביב", "Israeli seaside pop with a Mediterranean curl.", "פופ ישראלי של חוף, עם סלסול ים תיכוני.",
        S.MINOR, H.POP_MINOR, R.SOFT_BACKBEAT, 92..102, M.HOOK, A.STRUM_POP, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(52, 44, 28, 26, 22), "warm bright",
        v(I.NYLON_GUITAR, ch = I.STEEL_GUITAR, bs = I.FINGER_BASS, pc = I.KIT_DARBUKA), listOf(v(I.BOUZOUKI), v(I.ACCORDION, ch = I.GRAND_PIANO), v(I.FLUTE, ch = I.CLEAN_ELECTRIC)),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.POP_DIATONIC), q(T.DANCE, r = R.MALFUF, b = B.OCTAVES), q(T.EVENING, r = R.RUMBA_BOLERO, a = A.ARP_WAVE)))
    base("balkan-wind", "Balkan Wind", "רוח בלקנית", "Crooked seven-beat dance for brass and reeds.", "ריקוד עקום בשבע פעימות, לכלי נשיפה.",
        S.HARMONIC_MINOR, H.KLEZMER, R.KALAMATIANO, 126..142, M.FOLK_DANCE, A.OOM_PAH, B.OOM, F.STROPHIC_VARIATIONS, C.SPARSE_TO_FULL, x(74, 64, 48, 12, 16), "festive energetic",
        v(I.CLARINET, co = I.TRUMPET, ch = I.ACCORDION, bs = I.TUBA, pc = I.KIT_DAVUL), listOf(v(I.TRUMPET, co = I.TROMBONE), v(I.VIOLIN, bs = I.UPRIGHT_BASS), v(I.BRASS_SECTION)),
        listOf(q(T.SLOW, a = A.DRONE, m = M.ORNAMENTED), q(T.mode("double harmonic", "סולם הרמוני כפול"), s = S.DOUBLE_HARMONIC, m = M.RIFF), q(T.STEPPING, r = R.POLKA, f = F.RONDO)))
    base("olive-grove", "Olive Grove", "כרם זיתים", "Dusty calm: soft plucking, slow hands, long shade.", "רוגע מאובק: פריטה רכה וצל ארוך.",
        S.DORIAN, H.FOLK_SIMPLE, R.FRAME_DRUM_SLOW, 74..84, M.SPARSE, A.FINGERPICK, B.ROOTS_LONG, F.STROPHIC_VARIATIONS, C.GENTLE_ARCH, x(26, 34, 30, 18, 34), "calm warm",
        v(I.MANDOLIN, ch = I.NYLON_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.FLUTE), v(I.BOUZOUKI), v(I.CLARINET, ch = I.HARP)),
        listOf(q(T.SUNNY, s = S.MIXOLYDIAN, a = A.STRUM_FOLK), q(T.FREE, r = R.RUBATO, m = M.TAQSIM), q(T.SIX, r = R.SLOW_6_8, m = M.LYRICAL)))
}

internal fun CategoryBook.jazz() {
    base("cool-brushes", "Cool Brushes", "ג'אז במברשות", "Dry-martini swing at a conversational volume.", "סווינג יבש ואלגנטי, בעוצמה של שיחה.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.SWING, 116..132, M.LYRICAL, A.JAZZ_COMP, B.WALKING, F.JAZZ_HEAD_SOLOS, C.STEADY, x(42, 48, 26, 70, 20), "elegant groovy",
        v(I.ALTO_SAX, ch = I.JAZZ_GUITAR, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.TRUMPET_MUTED, ch = I.GRAND_PIANO), v(I.TENOR_SAX, ch = I.GRAND_PIANO), v(I.FLUGELHORN, ch = I.VIBRAPHONE)),
        listOf(q(T.CANDLE, r = R.SWING_BALLAD, b = B.ROOTS_LONG), q(T.MINOR, s = S.MELODIC_MINOR, m = M.BEBOP), q(T.LATIN, r = R.BOSSA, b = B.BOSSA, sw = 0f)), sw = .7f)
    base("vibes-quartet", "Vibes Quartet", "רביעיית ויברפון", "Vibraphone weaving through quick, swinging changes.", "ויברפון שנשזר בין אקורדים מהירים ומתנדנדים.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.SWING, 138..156, M.BEBOP, A.JAZZ_COMP, B.WALKING, F.JAZZ_HEAD_SOLOS, C.WAVES, x(52, 60, 24, 74, 22), "groovy bright",
        v(I.VIBRAPHONE, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.JAZZ_GUITAR, ch = I.VIBRAPHONE), v(I.CLARINET, ch = I.VIBRAPHONE), v(I.GRAND_PIANO, ch = I.VIBRAPHONE)),
        listOf(q(T.WALTZ, r = R.JAZZ_WALTZ, b = B.ROOTS_LONG), q(T.EVENING, m = M.LYRICAL, dr = I.KIT_BRUSH, a = A.BLOCK_SOFT), q(T.MINOR, s = S.DORIAN, h = H.JAZZ_MODAL)), sw = .75f)
    base("bebop-corner", "Bebop Corner", "פינת ביבופ", "Quick lines and quick wits.", "קווים מהירים וחשיבה מהירה.",
        S.MIXOLYDIAN, H.JAZZ_FUNCTIONAL, R.SWING, 184..208, M.BEBOP, A.JAZZ_COMP, B.WALKING, F.JAZZ_HEAD_SOLOS, C.WAVES, x(74, 76, 30, 78, 14), "energetic groovy",
        v(I.ALTO_SAX, co = I.TRUMPET, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.TRUMPET, co = I.TENOR_SAX), v(I.JAZZ_GUITAR) no COUNTER, v(I.GRAND_PIANO) no COUNTER),
        listOf(q(T.BLUESY, s = S.BLUES, h = H.BLUES_12), q(T.LATIN, r = R.SAMBA, b = B.TUMBAO, sw = 0f), q(T.EVENING, m = M.HOOK, a = A.BLOCK_RHYTHMIC)), sw = .6f)
    base("modal-blue", "Modal Blue", "כחול מודאלי", "Two scales, long notes and a great deal of air.", "שני סולמות, צלילים ארוכים והמון אוויר.",
        S.DORIAN, H.JAZZ_MODAL, R.SWING, 124..138, M.SPARSE, A.JAZZ_COMP, B.WALKING, F.SONG_AABA, C.WAVES, x(40, 34, 20, 72, 30), "mysterious elegant",
        v(I.TRUMPET_MUTED, co = I.TENOR_SAX, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.SOPRANO_SAX) no COUNTER, v(I.GRAND_PIANO) no COUNTER, v(I.FLUTE, ch = I.RHODES) no COUNTER),
        listOf(q(T.SIX, r = R.AFRO_6_8, b = B.PEDAL), q(T.NIGHT, r = R.SWING_BALLAD, m = M.LYRICAL), q(T.mode("Phrygian", "גוון פריגי"), s = S.PHRYGIAN, m = M.RIFF)), sw = .65f)
    base("blue-ballad", "Blue Ballad", "בלדה כחולה", "Close, slow and tender, lights almost out.", "קרוב, איטי ועדין, כשהאור כמעט כבוי.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.SWING_BALLAD, 56..66, M.LYRICAL, A.BLOCK_SOFT, B.ROOTS_LONG, F.SONG_AABA, C.GENTLE_ARCH, x(22, 32, 36, 78, 34), "romantic calm wistful",
        v(I.TENOR_SAX, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.FLUGELHORN), v(I.GRAND_PIANO, pad = I.STRING_ENSEMBLE), v(I.JAZZ_GUITAR, ch = I.VIBRAPHONE)),
        listOf(q(T.MINOR, s = S.MELODIC_MINOR, f = F.TERNARY), q(T.LATIN, r = R.RUMBA_BOLERO, b = B.TUMBAO, sw = 0f), q(T.FREE, r = R.RUBATO, a = A.BROKEN_TENTHS)), sw = .6f)
    base("stride-parlour", "Stride Parlour", "סטרייד בסלון", "Left hand leaping, right hand teasing.", "יד שמאל קופצת, יד ימין מתגרה.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.NONE, 132..150, M.PLAYFUL, A.STRIDE, B.NONE, F.RONDO, C.WAVES, x(60, 62, 34, 38, 16), "playful nostalgic",
        v(I.UPRIGHT_PIANO, ch = I.UPRIGHT_PIANO), listOf(v(I.CLARINET), v(I.BANJO), v(I.TRUMPET_MUTED)),
        listOf(q(T.SLOW, m = M.BLUES_LICKS, h = H.BLUES_12), q(T.WALTZ, r = R.NONE_3, a = A.OOM_PAH), q(T.MINOR, s = S.HARMONIC_MINOR, f = F.SONG_AABA)), sw = .4f)
    base("new-orleans", "New Orleans", "ניו אורלינס", "Early street-parade polyphony, everybody talking at once.", "פוליפוניה של תהלוכת רחוב, כולם מדברים בבת אחת.",
        S.MAJOR, H.GOSPEL, R.SHUFFLE, 118..134, M.CALL_RESPONSE, A.BLOCK_RHYTHMIC, B.OOM, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(70, 62, 34, 28, 16), "festive nostalgic playful",
        v(I.TRUMPET, co = I.CLARINET, ch = I.BANJO, bs = I.TUBA, dr = I.KIT_ACOUSTIC), listOf(v(I.CLARINET, co = I.TROMBONE), v(I.TROMBONE, ch = I.UPRIGHT_PIANO), v(I.SOPRANO_SAX)),
        listOf(q(T.SLOW, r = R.SLOW_6_8, h = H.BLUES_12, a = A.SUSTAINED), q(T.STEPPING, r = R.MARCH, a = A.OOM_PAH), q(T.MINOR, s = S.HARMONIC_MINOR, h = H.JAZZ_FUNCTIONAL)), sw = .75f)
    base("jazz-waltz", "Jazz Waltz", "ואלס ג'אז", "Three-four that floats rather than turns.", "שלושה רבעים שמרחפים במקום להסתובב.",
        S.LYDIAN, H.JAZZ_FUNCTIONAL, R.JAZZ_WALTZ, 138..156, M.LYRICAL, A.JAZZ_COMP, B.WALKING, F.SONG_AABA, C.WAVES, x(44, 48, 22, 74, 26), "elegant romantic",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.FLUTE), v(I.SOPRANO_SAX), v(I.VIBRAPHONE, ch = I.JAZZ_GUITAR)),
        listOf(q(T.SLOW, a = A.BLOCK_SOFT, b = B.ROOTS_LONG), q(T.MINOR, s = S.DORIAN, h = H.JAZZ_MODAL), q(T.LIVELY, m = M.BEBOP, f = F.JAZZ_HEAD_SOLOS)), sw = .6f)
    base("latin-quarter", "Latin Quarter", "הרובע הלטיני", "Jazz harmony on a clave engine.", "הרמוניה של ג'אז על מנוע של קלאבה.",
        S.MELODIC_MINOR, H.JAZZ_FUNCTIONAL, R.SON_CLAVE, 92..104, M.BEBOP, A.MONTUNO, B.TUMBAO, F.JAZZ_HEAD_SOLOS, C.WAVES, x(66, 60, 28, 62, 16), "groovy energetic",
        v(I.TRUMPET, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, pc = I.KIT_LATIN), listOf(v(I.FLUTE), v(I.TENOR_SAX), v(I.VIBRAPHONE)),
        listOf(q(T.QUIET, r = R.BOSSA, a = A.BLOCK_SOFT), q(T.MODAL, s = S.DORIAN, h = H.LATIN_MONTUNO), q(T.LIVELY, r = R.SAMBA, m = M.HOOK)))
    base("organ-trio", "Organ Trio", "טריו אורגן", "Greasy organ, clipped chords and a stubborn backbeat.", "אורגן שמנוני, אקורדים קצוצים וביט עקשן.",
        S.BLUES, H.BLUES_12, R.SHUFFLE, 108..122, M.BLUES_LICKS, A.JAZZ_COMP, B.WALKING, F.JAZZ_HEAD_SOLOS, C.SLOW_BUILD, x(62, 54, 34, 48, 14), "groovy energetic",
        v(I.ORGAN_JAZZ, ch = I.JAZZ_GUITAR, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.JAZZ_GUITAR, ch = I.ORGAN_JAZZ), v(I.TENOR_SAX, ch = I.ORGAN_JAZZ), v(I.FLUTE, ch = I.ORGAN_JAZZ)),
        listOf(q(T.GROOVE, r = R.FUNK, b = B.FUNK, sw = 0f), q(T.SLOW, r = R.SLOW_6_8, h = H.GOSPEL, b = B.ROOTS_LONG), q(T.MODAL, s = S.DORIAN, h = H.JAZZ_MODAL)), sw = .8f)
    base("ballroom-swing", "Ballroom Swing", "סווינג של נשפים", "Section riffs and a polished dance floor.", "ריפים של כלי נשיפה ורחבת ריקודים ממורקת.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.SWING, 146..162, M.RIFF, A.BLOCK_RHYTHMIC, B.WALKING, F.SONG_AABA, C.SPARSE_TO_FULL, x(72, 54, 20, 54, 20), "festive nostalgic energetic",
        v(I.BRASS_SECTION, co = I.CLARINET, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.CLARINET, co = I.BRASS_SECTION), v(I.TENOR_SAX, co = I.BRASS_SECTION), v(I.TROMBONE, ch = I.JAZZ_GUITAR)),
        listOf(q(T.EVENING, m = M.LYRICAL, a = A.JAZZ_COMP), q(T.BLUESY, s = S.BLUES, h = H.BLUES_12), q(T.LATIN, r = R.CHA_CHA, b = B.TUMBAO, sw = 0f)), sw = .75f)
    base("jazz-duo", "Jazz Duo", "ג'אז בשניים", "Two players finishing each other's sentences.", "שני נגנים שמשלימים זה את המשפטים של זה.",
        S.MAJOR, H.BOSSA, R.NONE, 98..112, M.CALL_RESPONSE, A.JAZZ_COMP, B.NONE, F.JAZZ_HEAD_SOLOS, C.STEADY, x(32, 46, 22, 70, 22), "calm elegant warm",
        v(I.JAZZ_GUITAR, ch = I.JAZZ_GUITAR), listOf(v(I.NYLON_GUITAR), v(I.CLARINET), v(I.FLUGELHORN)),
        listOf(q(T.SLOW, a = A.BLOCK_SOFT, m = M.LYRICAL), q(T.MINOR, s = S.MELODIC_MINOR, h = H.JAZZ_FUNCTIONAL), q(T.WALTZ, r = R.NONE_3, a = A.FINGERPICK)), sw = .4f)
    base("noir-alley", "Noir Alley", "סמטה אפלה", "Wet pavement, a slow shadow, a clue in every chord.", "מדרכה רטובה, צל איטי ורמז בכל אקורד.",
        S.HARMONIC_MINOR, H.JAZZ_MODAL, R.SWING_BALLAD, 70..80, M.SPARSE, A.TREMOLO_BED, B.WALKING, F.THROUGH_COMPOSED, C.WAVES, x(32, 32, 32, 66, 40), "mysterious nostalgic",
        v(I.TRUMPET_MUTED, ch = I.VIBRAPHONE, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.CLARINET, ch = I.GRAND_PIANO), v(I.TENOR_SAX), v(I.JAZZ_GUITAR)),
        listOf(q(T.LATIN, r = R.TANGO, a = A.BLOCK_RHYTHMIC, sw = 0f), q(T.GROOVE, r = R.TRIPHOP, b = B.SUB_SPARSE), q(T.MODAL, s = S.WHOLE_TONE, h = H.IMPRESSIONIST)), sw = .6f)
}

internal fun CategoryBook.classical() {
    base("three-still-pieces", "Three Still Pieces", "שלוש פיסות שקט", "Slow, floating music of rare plainness.", "מוזיקה איטית ומרחפת, פשוטה באופן נדיר.",
        S.LYDIAN, H.IMPRESSIONIST, R.NONE_3, 66..76, M.LYRICAL, A.BLOCK_SOFT, B.NONE, F.TERNARY, C.STEADY, x(16, 24, 8, 56, 40), "calm wistful elegant",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO), listOf(v(I.OBOE, ch = I.HARP), v(I.FLUTE), v(I.CELLO)),
        listOf(q(T.MINOR, s = S.DORIAN, m = M.SPARSE), q(T.FLOWING, r = R.NONE, a = A.ARP_WAVE), q(T.WALTZ, h = H.ROMANTIC, a = A.OOM_PAH)))
    base("string-quartet", "String Quartet", "רביעיית מיתרים", "Clear, courteous classical-era conversation.", "שיחה בהירה ומנומסת מן התקופה הקלאסית.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.NONE, 108..122, M.CLASSICAL_PERIOD, A.ALBERTI, B.ARCO_LINE, F.RONDO, C.WAVES, x(46, 56, 28, 22, 30), "elegant bright",
        v(I.VIOLIN, co = I.VIOLIN, ch = I.VIOLA, bs = I.CELLO), listOf(v(I.CLARINET), v(I.FLUTE), v(I.OBOE)),
        listOf(q(T.SLOW, a = A.SUSTAINED, f = F.TERNARY), q(T.MINOR, s = S.HARMONIC_MINOR, f = F.THROUGH_COMPOSED), q(T.PLUCKED, ch = I.STRINGS_PIZZ, a = A.BLOCK_RHYTHMIC, m = M.PLAYFUL)))
    base("harpsichord-suite", "Harpsichord Suite", "סוויטה לצ'מבלו", "Baroque dance sequences with crisp ornaments.", "ריקודים בארוקיים עם קישוטים חדים.",
        S.HARMONIC_MINOR, H.BAROQUE_SEQUENCE, R.NONE, 98..112, M.BAROQUE_SPIN, A.BROKEN_TENTHS, B.BAROQUE_WALK, F.TERNARY, C.STEADY, x(46, 66, 58, 18, 26), "elegant focus",
        v(I.HARPSICHORD, ch = I.HARPSICHORD, bs = I.CELLO), listOf(v(I.VIOLIN), v(I.RECORDER), v(I.OBOE, bs = I.BASSOON)),
        listOf(q(T.WALTZ, r = R.NONE_3, a = A.OSTINATO), q(T.MAJOR, s = S.MAJOR, h = H.CLASSICAL_FUNCTIONAL), q(T.SLOW, a = A.SUSTAINED, m = M.ORNAMENTED)))
    base("vienna-waltz", "Vienna Waltz", "ואלס וינאי", "Chandeliers, a lifted second beat and spinning gowns.", "נברשות, פעימה שנייה מורמת ושמלות מסתובבות.",
        S.MAJOR, H.ROMANTIC, R.WALTZ, 156..174, M.CLASSICAL_PERIOD, A.OOM_PAH, B.OOM, F.RONDO, C.WAVES, x(58, 52, 30, 30, 34), "elegant festive romantic",
        v(I.VIOLIN, co = I.FLUTE, ch = I.STRING_ENSEMBLE, bs = I.UPRIGHT_BASS), listOf(v(I.CLARINET, co = I.VIOLIN), v(I.GRAND_PIANO) no COUNTER, v(I.FRENCH_HORN, co = I.VIOLIN)),
        listOf(q(T.CANDLE, a = A.BROKEN_TENTHS, b = B.ROOTS_LONG), q(T.MINOR, s = S.HARMONIC_MINOR, f = F.TERNARY), q(T.PLUCKED, a = A.BLOCK_RHYTHMIC, ch = I.STRINGS_PIZZ, m = M.PLAYFUL)))
    base("nocturne", "Nocturne", "נוקטורן", "A singing night melody over wide left-hand arpeggios.", "מנגינת לילה שרה מעל ארפג'ים רחבים.",
        S.MAJOR, H.ROMANTIC, R.NONE, 58..68, M.ORNAMENTED, A.BROKEN_TENTHS, B.NONE, F.TERNARY, C.GENTLE_ARCH, x(24, 40, 48, 50, 42), "romantic dreamy elegant",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO), listOf(v(I.CELLO), v(I.VIOLIN), v(I.CLARINET)),
        listOf(q(T.MINOR, s = S.HARMONIC_MINOR, a = A.ARP_WAVE), q(T.SIX, r = R.SLOW_6_8, m = M.LYRICAL), q(T.VARIED, f = F.STROPHIC_VARIATIONS, m = M.ARPEGGIO_TUNE)))
    base("light-on-water", "Light on Water", "אור על המים", "Impressionist ripples, colour before outline.", "אדוות אימפרסיוניסטיות, צבע לפני קו.",
        S.WHOLE_TONE, H.IMPRESSIONIST, R.NONE, 70..82, M.ARPEGGIO_TUNE, A.ARP_WAVE, B.NONE, F.THROUGH_COMPOSED, C.WAVES, x(28, 50, 18, 72, 50), "dreamy elegant",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO), listOf(v(I.FLUTE, ch = I.HARP), v(I.HARP, pad = I.STRING_ENSEMBLE), v(I.VIOLA, ch = I.HARP)),
        listOf(q(T.MAJOR, s = S.MAJOR_PENTATONIC, m = M.SPARSE), q(T.MODAL, s = S.LYDIAN, a = A.TREMOLO_BED), q(T.SLOW, a = A.BLOCK_SOFT, m = M.AMBIENT_TONES)))
    base("baroque-sonata", "Baroque Sonata", "סונטה בארוקית", "Baroque melody spun like thread over a walking bass.", "מנגינה בארוקית שנטווית כחוט מעל בס מהלך.",
        S.MAJOR, H.BAROQUE_SEQUENCE, R.NONE, 80..92, M.BAROQUE_SPIN, A.SUSTAINED, B.BAROQUE_WALK, F.THROUGH_COMPOSED, C.WAVES, x(36, 56, 50, 16, 34), "elegant bright",
        v(I.FLUTE, ch = I.HARPSICHORD, bs = I.CELLO), listOf(v(I.OBOE), v(I.VIOLIN, ch = I.ORGAN_CHURCH), v(I.RECORDER)),
        listOf(q(T.LIVELY, m = M.CLASSICAL_PERIOD, f = F.TERNARY), q(T.MINOR, s = S.MELODIC_MINOR, m = M.ORNAMENTED), q(T.SIX, r = R.SLOW_6_8, m = M.LYRICAL)))
    base("solo-suite", "Solo Suite", "סוויטה לכלי יחיד", "One player, one line, a whole architecture.", "נגן אחד, קו אחד, מבנה שלם.",
        S.MAJOR, H.BAROQUE_SEQUENCE, R.NONE, 72..84, M.ARPEGGIO_TUNE, A.NONE, B.NONE, F.THROUGH_COMPOSED, C.WAVES, x(30, 60, 24, 22, 48), "calm elegant focus",
        v(I.CELLO), listOf(v(I.VIOLA), v(I.VIOLIN), v(I.CLARINET)),
        listOf(q(T.MINOR, s = S.HARMONIC_MINOR, f = F.STROPHIC_VARIATIONS), q(T.LIVELY, m = M.BAROQUE_SPIN, f = F.RONDO), q(T.SLOW, r = R.NONE_3, m = M.LYRICAL)))
    base("palace-minuet", "Palace Minuet", "מינואט בארמון", "A powdered-wig minuet, perfectly symmetrical.", "מינואט של פאות מפודרות, סימטרי לגמרי.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.NONE_3, 112..126, M.CLASSICAL_PERIOD, A.ALBERTI, B.BAROQUE_WALK, F.TERNARY, C.STEADY, x(42, 48, 36, 14, 28), "elegant playful",
        v(I.OBOE, co = I.VIOLIN, ch = I.HARPSICHORD, bs = I.BASSOON), listOf(v(I.VIOLIN, co = I.FLUTE, bs = I.CELLO), v(I.FLUTE), v(I.GRAND_PIANO, ch = I.GRAND_PIANO) no COUNTER),
        listOf(q(T.MINOR, s = S.HARMONIC_MINOR, a = A.SUSTAINED), q(T.QUIET, a = A.BLOCK_SOFT, b = B.ROOTS_LONG), q(T.VARIED, f = F.STROPHIC_VARIATIONS, m = M.BAROQUE_SPIN)))
    base("chapel-voices", "Chapel Voices", "קולות בקפלה", "Renaissance-like choir in a stone room.", "מקהלה ברוח הרנסנס, בתוך חלל אבן.",
        S.DORIAN, H.CLASSICAL_FUNCTIONAL, R.NONE, 60..70, M.CHANT, A.SUSTAINED, B.PEDAL, F.THROUGH_COMPOSED, C.WAVES, x(20, 24, 12, 20, 80), "spiritual calm",
        v(I.CHOIR_AH, ch = I.CHOIR_OO, bs = I.CELLO), listOf((v(I.CHOIR_OO, ch = I.CHOIR_AH) was "voice"), v(I.MENS_CHOIR), v(I.RECORDER)),
        listOf(q(T.MAJOR, s = S.MAJOR, m = M.CLASSICAL_PERIOD), q(T.MODAL, h = H.MODAL_DRONE, a = A.DRONE), q(T.FLOWING, m = M.BAROQUE_SPIN, h = H.BAROQUE_SEQUENCE)))
    base("guitar-study", "Guitar Study", "אטיוד לגיטרה", "A concert etude, all rippling right hand.", "אטיוד קונצרטי, כולו יד ימין מתגלגלת.",
        S.MINOR, H.ROMANTIC, R.NONE, 84..96, M.ARPEGGIO_TUNE, A.ARP_UP, B.NONE, F.TERNARY, C.WAVES, x(32, 58, 26, 30, 34), "romantic focus",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR), listOf(v(I.FLUTE), v(I.VIOLIN), (v(I.CHOIR_OO) was "voice")),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.CLASSICAL_FUNCTIONAL), q(T.QUIET, a = A.TREMOLO_BED, m = M.LYRICAL), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS)))
    base("wind-serenade", "Wind Serenade", "סרנדה לכלי נשיפה", "Garden music for reeds and horn.", "מוזיקת גן לכלי עץ וקרן יער.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.NONE, 98..110, M.CLASSICAL_PERIOD, A.BLOCK_RHYTHMIC, B.OOM, F.STROPHIC_VARIATIONS, C.WAVES, x(44, 50, 24, 18, 30), "bright elegant playful",
        v(I.CLARINET, co = I.OBOE, ch = I.FRENCH_HORN, bs = I.BASSOON), listOf(v(I.FLUTE), v(I.OBOE, co = I.CLARINET), v(I.FRENCH_HORN, ch = I.CLARINET)),
        listOf(q(T.WALTZ, r = R.NONE_3, a = A.OOM_PAH), q(T.SLOW, a = A.SUSTAINED, b = B.ROOTS_LONG), q(T.STEPPING, r = R.MARCH, f = F.RONDO)))
    base("chamber-pulse", "Chamber Pulse", "דופק קאמרי", "Modern minimalism for a small chamber group.", "מינימליזם מודרני להרכב קאמרי קטן.",
        S.MINOR, H.MINIMALIST, R.NONE, 118..130, M.MINIMAL_CELLS, A.OSTINATO, B.ROOTS_LONG, F.GROOVE_LAYERS, C.SLOW_BUILD, x(46, 58, 0, 28, 38), "focus dreamy",
        v(I.GRAND_PIANO, ch = I.STRING_ENSEMBLE, bs = I.CELLO), listOf(v(I.VIOLIN, ch = I.GRAND_PIANO), v(I.VIBRAPHONE, ch = I.STRINGS_PIZZ), v(I.CLARINET, ch = I.GRAND_PIANO)),
        listOf(q(T.MAJOR, s = S.LYDIAN, a = A.ARP_UP), q(T.SLOW, a = A.SUSTAINED, m = M.SPARSE), q(T.SIX, r = R.SLOW_6_8, h = H.CINEMATIC)))
}
