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

internal fun CategoryBook.cafe() {
    base("bossa-cafe", "Bossa Cafe", "בוסה בבית הקפה", "Soft bossa nova that rocks gently on its heels.", "בוסה נובה רכה שמתנדנדת בעדינות.",
        S.MAJOR, H.BOSSA, R.BOSSA, 116..130, M.LYRICAL, A.BOSSA_GUITAR, B.BOSSA, F.SONG_AABA, C.GENTLE_ARCH, x(38, 45, 20, 60, 28), "warm calm",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_LATIN),
        listOf(v(I.FLUTE), v(I.FLUGELHORN, ch = I.JAZZ_GUITAR), v(I.VIBRAPHONE, ch = I.RHODES)),
        listOf(q(T.EVENING, a = A.ARP_WAVE, b = B.ROOTS_LONG), q(T.SUNNY, r = R.SAMBA, m = M.HOOK), q(T.MINOR, s = S.MELODIC_MINOR, f = F.JAZZ_HEAD_SOLOS)))
    base("morning-guitar", "Morning Guitar", "גיטרה של בוקר", "Fingerpicked guitar and an easy tune to open the shutters with.", "פריטה עדינה ומנגינה קלה לפתיחת התריסים.",
        S.MAJOR, H.FOLK_SIMPLE, R.SOFT_BACKBEAT, 88..98, M.LYRICAL, A.FINGERPICK, B.ROOT_FIFTH, F.VERSE_CHORUS, C.GENTLE_ARCH, x(36, 42, 12, 25, 22), "warm bright",
        v(I.STEEL_GUITAR, ch = I.NYLON_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_SOFT_PERC),
        listOf(v(I.CLARINET), (v(I.CHOIR_OO, ch = I.STEEL_GUITAR) was "voice"), v(I.CELLO) no PERC),
        listOf(q(T.QUIET, r = R.NONE, b = B.ROOTS_LONG), q(T.SUNNY, a = A.STRUM_FOLK, r = R.FOLK_STOMP), q(T.SIX, r = R.SLOW_6_8, a = A.ARP_WAVE)))
    base("paris-swing", "Paris Swing", "סווינג פריזאי", "Acoustic string swing with a chugging rhythm guitar.", "סווינג אקוסטי של כלי מיתר, עם גיטרת קצב דוהרת.",
        S.HARMONIC_MINOR, H.JAZZ_FUNCTIONAL, R.SWING, 150..172, M.BEBOP, A.BLOCK_RHYTHMIC, B.WALKING, F.JAZZ_HEAD_SOLOS, C.WAVES, x(56, 62, 45, 55, 15), "playful groovy nostalgic",
        v(I.VIOLIN, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS),
        listOf(v(I.JAZZ_GUITAR), v(I.CLARINET, dr = I.KIT_BRUSH), v(I.ACCORDION)),
        listOf(q(T.CANDLE, r = R.SWING_BALLAD, a = A.JAZZ_COMP, m = M.LYRICAL), q(T.WALTZ, r = R.JAZZ_WALTZ, b = B.ROOTS_LONG), q(T.MAJOR, s = S.MAJOR, f = F.SONG_AABA)), sw = .8f)
    base("corner-piano", "Corner Piano", "פסנתר בפינה", "A quiet piano in the corner, playing to itself.", "פסנתר שקט בפינת החדר, מנגן לעצמו.",
        S.MAJOR, H.POP_DIATONIC, R.NONE, 72..84, M.LYRICAL, A.BROKEN_TENTHS, B.NONE, F.TERNARY, C.WAVES, x(24, 36, 12, 38, 35), "calm warm",
        v(I.UPRIGHT_PIANO, ch = I.UPRIGHT_PIANO),
        listOf(v(I.CELLO, bs = null), v(I.CLARINET, ch = I.FELT_PIANO), (v(I.CHOIR_OO, pad = I.WARM_PAD) was "voice")),
        listOf(q(T.RAINY, s = S.MINOR, h = H.POP_MINOR), q(T.WALTZ, r = R.NONE_3, a = A.OOM_PAH), q(T.RICH, h = H.SOUL_7THS, a = A.BLOCK_SOFT)))
    base("brunch-soul", "Brunch Soul", "סול של בראנץ'", "Warm chords, a round low end and a relaxed backbeat.", "אקורדים חמים, צליל עגול וביט משוחרר.",
        S.MIXOLYDIAN, H.SOUL_7THS, R.SOUL, 84..96, M.HOOK, A.BLOCK_RHYTHMIC, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(48, 46, 25, 58, 18), "warm groovy",
        v(I.WURLI, ch = I.RHODES, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.TENOR_SAX), v(I.CLEAN_ELECTRIC, ch = I.ORGAN_JAZZ), v(I.FLUTE)),
        listOf(q(T.QUIET, r = R.SOFT_BACKBEAT, b = B.ROOTS_LONG, dr = I.KIT_BRUSH), q(T.LIVELY, r = R.FUNK, a = A.FUNK_STABS), q(T.BLUESY, s = S.BLUES, h = H.GOSPEL, r = R.SLOW_6_8)))
    base("paris-bistro", "Paris Bistro", "ביסטרו פריזאי", "A waltz from a small street cafe.", "ואלס מבית קפה קטן ברחוב צדדי.",
        S.HARMONIC_MINOR, H.ROMANTIC, R.WALTZ, 132..150, M.CLASSICAL_PERIOD, A.OOM_PAH, B.OOM, F.RONDO, C.WAVES, x(44, 55, 42, 35, 22), "nostalgic romantic",
        v(I.ACCORDION, ch = I.NYLON_GUITAR, bs = I.UPRIGHT_BASS),
        listOf(v(I.VIOLIN, ch = I.ACCORDION), v(I.CLARINET, dr = I.KIT_BRUSH), v(I.MANDOLIN, co = I.ACCORDION)),
        listOf(q(T.CANDLE, a = A.BROKEN_TENTHS, b = B.ROOTS_LONG), q(T.SUNNY, s = S.MAJOR, h = H.CLASSICAL_FUNCTIONAL), q(T.SWING, r = R.JAZZ_WALTZ, b = B.WALKING, sw = .6f)))
    base("trattoria", "Trattoria", "טרטוריה", "Easy Italian melodies over red-checked tablecloths.", "מנגינות איטלקיות קלילות מעל מפות משובצות באדום.",
        S.MAJOR, H.ITALIAN, R.SLOW_6_8, 126..142, M.LYRICAL, A.BROKEN_TENTHS, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(42, 48, 40, 28, 20), "romantic warm",
        v(I.MANDOLIN, ch = I.NYLON_GUITAR, bs = I.ACOUSTIC_BASS),
        listOf(v(I.ACCORDION), v(I.VIOLIN, co = I.MANDOLIN), v(I.CLARINET)),
        listOf(q(T.EVENING, s = S.MINOR, a = A.TREMOLO_BED), q(T.LIVELY, r = R.TARANTELLA, m = M.FOLK_DANCE, pc = I.KIT_FRAME_DRUMS), q(T.WALTZ, r = R.WALTZ, a = A.OOM_PAH)))
    base("wine-bar", "Wine Bar", "בר יין", "Low lights, modal chords and an unhurried soloist.", "אור עמום, אקורדים מודאליים וסולן שלא ממהר.",
        S.DORIAN, H.JAZZ_MODAL, R.SWING_BALLAD, 66..78, M.SPARSE, A.JAZZ_COMP, B.ROOTS_LONG, F.JAZZ_HEAD_SOLOS, C.STEADY, x(28, 32, 25, 72, 32), "elegant calm mysterious",
        v(I.TENOR_SAX, ch = I.RHODES, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH),
        listOf(v(I.TRUMPET_MUTED), v(I.JAZZ_GUITAR), v(I.VIBRAPHONE, ch = I.GRAND_PIANO)),
        listOf(q(T.LATIN, r = R.RUMBA_BOLERO, a = A.BLOCK_RHYTHMIC, pc = I.KIT_LATIN, sw = 0f) no DRUMS, q(T.GROOVE, r = R.DOWNTEMPO, b = B.SUB_SPARSE), q(T.LIVELY, r = R.SWING, b = B.WALKING)), sw = .6f)
    base("havana-table", "Havana Table", "שולחן בהוואנה", "Relaxed cha-cha with a piano that answers the melody.", "צ'ה צ'ה נינוח, ופסנתר שעונה למנגינה.",
        S.DORIAN, H.LATIN_MONTUNO, R.CHA_CHA, 108..120, M.CALL_RESPONSE, A.MONTUNO, B.TUMBAO, F.VERSE_CHORUS, C.WAVES, x(54, 50, 28, 48, 18), "groovy warm",
        v(I.FLUTE, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, pc = I.KIT_LATIN),
        listOf(v(I.TRUMPET), v(I.VIOLIN), v(I.NYLON_GUITAR, ch = I.UPRIGHT_PIANO)),
        listOf(q(T.EVENING, r = R.RUMBA_BOLERO, a = A.BLOCK_SOFT), q(T.LIVELY, r = R.SON_CLAVE, m = M.HOOK), q(T.MAJOR, s = S.MAJOR, r = R.BOSSA)))
    base("dinner-jazz", "Dinner Jazz", "ג'אז לארוחת ערב", "Polite standards-style swing that leaves room for conversation.", "סווינג מנומס בסגנון קלאסי, שמשאיר מקום לשיחה.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.SWING, 104..120, M.LYRICAL, A.JAZZ_COMP, B.WALKING, F.SONG_AABA, C.GENTLE_ARCH, x(38, 44, 25, 68, 22), "elegant warm",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH),
        listOf(v(I.ALTO_SAX), v(I.JAZZ_GUITAR, ch = I.JAZZ_GUITAR) no DRUMS, v(I.CLARINET, co = I.VIBRAPHONE)),
        listOf(q(T.CANDLE, r = R.SWING_BALLAD, b = B.ROOTS_LONG), q(T.LATIN, r = R.BOSSA, a = A.BOSSA_GUITAR, sw = 0f), q(T.BLUESY, s = S.BLUES, h = H.BLUES_12)), sw = .7f)
    base("bakery-ukulele", "Bakery Ukulele", "יוקללי במאפייה", "Bouncy ukulele, whistled tunes and the smell of fresh bread.", "יוקללי מקפץ, מנגינות בשריקה וריח של לחם טרי.",
        S.MAJOR, H.POP_DIATONIC, R.POP_STRAIGHT, 104..116, M.HOOK, A.STRUM_POP, B.ROOT_FIFTH, F.VERSE_CHORUS, C.WAVES, x(54, 48, 10, 15, 14), "playful bright",
        v(I.WHISTLE, ch = I.UKULELE, bs = I.ACOUSTIC_BASS, pc = I.KIT_CAJON),
        listOf(v(I.GLOCKENSPIEL), v(I.UKULELE, ch = I.STEEL_GUITAR), v(I.CLARINET, co = I.STRINGS_PIZZ)),
        listOf(q(T.MORNING, a = A.FINGERPICK, r = R.SOFT_BACKBEAT), q(T.SWING, r = R.SHUFFLE, b = B.WALKING, sw = .7f), q(T.QUIET, r = R.NONE, a = A.FINGERPICK, b = B.ROOTS_LONG)))
    base("tapas-bar", "Tapas Bar", "בר טאפאס", "Flamenco-flavoured rumba carried by a cajon.", "רומבה בניחוח פלמנקו, עם קחון שמחזיק את הקצב.",
        S.PHRYGIAN_DOMINANT, H.ANDALUSIAN, R.RUMBA_FLAMENCA, 104..118, M.HOOK, A.RASGUEADO, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(60, 56, 40, 28, 16), "energetic warm",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR, bs = I.FRETLESS_BASS, pc = I.KIT_CAJON),
        listOf(v(I.FLUTE), v(I.TRUMPET, ch = I.STEEL_GUITAR), v(I.VIOLIN)),
        listOf(q(T.CANDLE, a = A.ARP_WAVE, b = B.ROOTS_LONG), q(T.MAJOR, s = S.MAJOR, h = H.POP_DIATONIC, a = A.STRUM_POP), q(T.BUILD, f = F.GROOVE_LAYERS, a = A.OSTINATO)))
    base("grill-blues", "Grill Blues", "בלוז על הגריל", "Easygoing shuffle for burgers, smoke and wooden tables.", "שאפל זורם להמבורגרים, עשן ושולחנות עץ.",
        S.BLUES, H.BLUES_12, R.SHUFFLE, 92..106, M.BLUES_LICKS, A.BLOCK_RHYTHMIC, B.WALKING, F.JAZZ_HEAD_SOLOS, C.WAVES, x(56, 50, 35, 35, 15), "groovy nostalgic",
        v(I.CLEAN_ELECTRIC, ch = I.ORGAN_JAZZ, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.UPRIGHT_PIANO, ch = I.CLEAN_ELECTRIC), v(I.TENOR_SAX), v(I.STEEL_GUITAR, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH)),
        listOf(q(T.SLOW, r = R.SLOW_6_8, b = B.ROOTS_LONG), q(T.LIVELY, r = R.TRAIN, b = B.ROOT_FIFTH, sw = 0f), q(T.GROOVE, r = R.FUNK, a = A.FUNK_STABS, b = B.FUNK, sw = 0f)), sw = .9f)
    base("sushi-counter", "Sushi Counter", "דלפק סושי", "Japanese phrases over a clean modern beat.", "מנגינות ברוח יפנית מעל ביט נקי ועכשווי.",
        S.HIRAJOSHI, H.AMBIENT_FLOAT, R.DOWNTEMPO, 84..94, M.SPARSE, A.OSTINATO, B.SUB_SPARSE, F.GROOVE_LAYERS, C.STEADY, x(34, 30, 28, 40, 36), "elegant calm",
        v(I.KOTO, ch = I.SYNTH_PLUCK, pad = I.AIR_PAD, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC),
        listOf((v(I.ALTO_FLUTE) was "shakuhachi"), v(I.MARIMBA, ch = I.KOTO), (v(I.EASTERN_VIOLIN, ch = I.RHODES) was "erhu")),
        listOf(q(T.QUIET, r = R.NONE, a = A.ARP_WAVE), q(T.LIVELY, r = R.DEEP_HOUSE, b = B.HOUSE_OFFBEAT), q(T.NIGHT, s = S.IN_SCALE, r = R.TRIPHOP)))
}

internal fun CategoryBook.retail() {
    base("nu-disco-floor", "Nu-Disco Floor", "דיסקו חדש", "Bright disco with a bass line that keeps shoppers moving.", "דיסקו מואר עם קו בס שמחזיק את הקונים בתנועה.",
        S.DORIAN, H.HOUSE_VAMP, R.DISCO, 112..120, M.HOOK, A.FUNK_STABS, B.OCTAVES, F.GROOVE_LAYERS, C.WAVES, x(68, 48, 10, 50, 18), "energetic groovy",
        v(I.STRING_ENSEMBLE, ch = I.CLEAN_ELECTRIC, pad = I.ANALOG_PAD, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.SYNTH_LEAD, bs = I.SYNTH_BASS), v(I.CLEAN_ELECTRIC, ch = I.RHODES), v(I.FLUTE, ch = I.WURLI)),
        listOf(q(T.EVENING, r = R.DEEP_HOUSE, a = A.HOUSE_STABS), q(T.MAJOR, s = S.MAJOR, h = H.SOUL_7THS), q(T.GROOVE, r = R.FUNK, b = B.FUNK)))
    base("window-house", "Window House", "האוס בחנות", "Smooth deep house for a well-lit shop window.", "דיפ האוס חלק לחלון ראווה מואר.",
        S.MINOR, H.HOUSE_VAMP, R.DEEP_HOUSE, 118..124, M.RIFF, A.HOUSE_STABS, B.HOUSE_OFFBEAT, F.GROOVE_LAYERS, C.SLOW_BUILD, x(58, 34, 6, 60, 28), "elegant groovy",
        v(I.RHODES, ch = I.ANALOG_PAD, bs = I.SYNTH_BASS, dr = I.KIT_HOUSE),
        listOf((v(I.CHOIR_OO, ch = I.RHODES) was "voice"), v(I.VIBRAPHONE), v(I.SOPRANO_SAX, ch = I.RHODES, pad = I.WARM_PAD)),
        listOf(q(T.QUIET, a = A.SUSTAINED, b = B.SUB_SPARSE), q(T.LATIN, r = R.CHA_CHA, a = A.MONTUNO, pc = I.KIT_LATIN), q(T.SUNNY, s = S.MAJOR, h = H.SOUL_7THS)))
    base("boutique-beat", "Boutique Beat", "ביט בבוטיק", "Slow trip-hop with vinyl warmth and a shadowy mood.", "טריפ הופ איטי, עם חום של תקליט ואווירה אפלולית.",
        S.MINOR, H.POP_MINOR, R.TRIPHOP, 78..88, M.SPARSE, A.OSTINATO, B.SUB_SPARSE, F.GROOVE_LAYERS, C.WAVES, x(38, 30, 12, 52, 34), "mysterious elegant",
        v(I.RHODES, ch = I.STRING_ENSEMBLE, bs = I.SUB_BASS, dr = I.KIT_LOFI),
        listOf((v(I.CHOIR_OO) was "voice"), v(I.TRUMPET_MUTED, ch = I.RHODES), v(I.CELLO, ch = I.FELT_PIANO)),
        listOf(q(T.LIVELY, r = R.BREAKBEAT_SOFT, a = A.ARP_UP), q(T.MODAL, s = S.PHRYGIAN, h = H.MODAL_DRONE), q(T.RICH, h = H.SOUL_7THS, m = M.HOOK, s = S.DORIAN)))
    base("catwalk", "Catwalk", "מסלול תצוגה", "Confident electronic pulse with a cool, clipped hook.", "דופק אלקטרוני בטוח בעצמו, עם הוק קצר ומדויק.",
        S.PHRYGIAN, H.HOUSE_VAMP, R.HOUSE, 120..126, M.RIFF, A.OSTINATO, B.POP_EIGHTHS, F.GROOVE_LAYERS, C.STEADY, x(74, 40, 4, 35, 16), "energetic elegant",
        v(I.SYNTH_LEAD, ch = I.SYNTH_PLUCK, bs = I.SYNTH_BASS, dr = I.KIT_HOUSE),
        listOf(v(I.CHOIR_AH), v(I.SYNTH_PLUCK, ch = I.ANALOG_PAD), v(I.STRINGS_PIZZ)),
        listOf(q(T.HALF, r = R.HIPHOP_CHILL, b = B.SUB_SPARSE), q(T.DEEP, r = R.DEEP_HOUSE, a = A.SUSTAINED), q(T.MODAL, s = S.DORIAN, h = H.SYNTHWAVE)))
    base("indie-rack", "Indie Rack", "אינדי על הקולב", "Jangly guitars and an easy indie-pop beat.", "גיטרות מצלצלות וביט אינדי פופ קליל.",
        S.MAJOR, H.POP_DIATONIC, R.POP_STRAIGHT, 116..128, M.HOOK, A.STRUM_POP, B.POP_EIGHTHS, F.VERSE_CHORUS, C.WAVES, x(62, 46, 6, 22, 22), "bright energetic",
        v(I.CLEAN_ELECTRIC, ch = I.STEEL_GUITAR, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.GLOCKENSPIEL, ch = I.CLEAN_ELECTRIC), v(I.SOFT_LEAD, pad = I.WARM_PAD), v(I.UPRIGHT_PIANO, ch = I.CLEAN_ELECTRIC)),
        listOf(q(T.HALF, r = R.POP_HALFTIME, b = B.ROOTS_LONG), q(T.MINOR, s = S.MINOR, h = H.POP_MINOR), q(T.DANCE, r = R.DISCO, b = B.OCTAVES)))
    base("denim-groove", "Denim Groove", "גרוב בג'ינס", "Dry drums and clipped chords with a street-level strut.", "תופים יבשים ואקורדים קצוצים בהליכה של רחוב.",
        S.MINOR_PENTATONIC, H.FUNK_VAMP, R.FUNK, 96..106, M.RIFF, A.FUNK_STABS, B.FUNK, F.GROOVE_LAYERS, C.STEADY, x(64, 46, 12, 32, 10), "groovy energetic",
        v(I.CLEAN_ELECTRIC, ch = I.JAZZ_GUITAR, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.ORGAN_JAZZ, ch = I.CLEAN_ELECTRIC), v(I.BRASS_SECTION), v(I.TENOR_SAX, ch = I.WURLI)),
        listOf(q(T.HALF, r = R.HIPHOP_CHILL, a = A.BLOCK_SOFT), q(T.BLUESY, s = S.BLUES, h = H.BLUES_12, r = R.SHUFFLE, sw = .8f), q(T.AFRO, r = R.AFROBEAT, a = A.SKANK, s = S.DORIAN)))
    base("luxury-strings", "Luxury Strings", "מיתרים יוקרתיים", "Silken strings over a slow, expensive-sounding beat.", "כלי קשת משיים מעל ביט איטי ויוקרתי.",
        S.MELODIC_MINOR, H.CINEMATIC, R.DOWNTEMPO, 74..84, M.LYRICAL, A.ARP_WAVE, B.ROOTS_LONG, F.TERNARY, C.SLOW_BUILD, x(38, 34, 16, 60, 42), "elegant dreamy",
        v(I.VIOLIN, ch = I.GRAND_PIANO, pad = I.STRING_ENSEMBLE, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC),
        listOf(v(I.CELLO), v(I.GRAND_PIANO, ch = I.HARP), (v(I.CHOIR_OO, ch = I.HARP) was "voice")),
        listOf(q(T.QUIET, r = R.NONE, b = B.PEDAL), q(T.MAJOR, s = S.LYDIAN, h = H.IMPRESSIONIST), q(T.LIVELY, r = R.DEEP_HOUSE, a = A.OSTINATO)))
    base("street-beats", "Street Beats", "ביטים של רחוב", "Laid-back hip-hop instrumental with a sticky loop.", "היפ הופ אינסטרומנטלי משוחרר, עם לופ שנדבק.",
        S.MINOR, H.LOFI_LOOP, R.HIPHOP_CHILL, 86..96, M.RIFF, A.BLOCK_RHYTHMIC, B.SYNCOPATED, F.GROOVE_LAYERS, C.STEADY, x(56, 36, 8, 48, 16), "groovy",
        v(I.SYNTH_PLUCK, ch = I.RHODES, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC),
        listOf(v(I.BRASS_SECTION, ch = I.WURLI), v(I.STRINGS_PIZZ), v(I.KALIMBA, ch = I.ANALOG_PAD)),
        listOf(q(T.NIGHT, r = R.TRIPHOP, b = B.SUB_SPARSE), q(T.LIVELY, r = R.BREAKBEAT_SOFT, a = A.FUNK_STABS), q(T.MODAL, s = S.PHRYGIAN_DOMINANT, h = H.MODAL_DRONE)), sw = .25f)
    base("summer-pop", "Summer Pop", "פופ של קיץ", "Sunlit synth-pop with an instantly friendly chorus.", "סינת' פופ שטוף שמש, עם פזמון שמתחבבים עליו מיד.",
        S.MAJOR, H.POP_DIATONIC, R.POP_STRAIGHT, 102..112, M.HOOK, A.ARP_UP, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(64, 46, 4, 26, 20), "bright energetic",
        v(I.SOFT_LEAD, ch = I.SYNTH_PLUCK, pad = I.WARM_PAD, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC),
        listOf(v(I.MARIMBA), v(I.CLEAN_ELECTRIC, ch = I.ANALOG_PAD), (v(I.HANDPAN, ch = I.UKULELE) was "steel pan")),
        listOf(q(T.LATIN, r = R.SON_CLAVE, b = B.TUMBAO, pc = I.KIT_LATIN) no DRUMS, q(T.HALF, r = R.POP_HALFTIME, a = A.SUSTAINED), q(T.DANCE, r = R.HOUSE, b = B.HOUSE_OFFBEAT)))
    base("funk-corner", "Funk Corner", "פינת פאנק", "Quick answers, biting chords and a rubbery bass line.", "תשובות מהירות, אקורדים נושכים ובס גמיש.",
        S.MIXOLYDIAN, H.FUNK_VAMP, R.FUNK, 100..112, M.CALL_RESPONSE, A.FUNK_STABS, B.FUNK, F.JAZZ_HEAD_SOLOS, C.WAVES, x(72, 54, 18, 45, 12), "groovy energetic playful",
        v(I.BRASS_SECTION, ch = I.CLEAN_ELECTRIC, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.ALTO_SAX, co = I.TROMBONE), v(I.WURLI, ch = I.CLEAN_ELECTRIC), v(I.FLUTE)),
        listOf(q(T.QUIET, r = R.SOUL, a = A.BLOCK_SOFT), q(T.LATIN, r = R.CHA_CHA, b = B.TUMBAO, pc = I.KIT_LATIN), q(T.DANCE, r = R.DISCO, b = B.OCTAVES)))
    base("concept-store", "Concept Store", "חנות קונספט", "Sparse, designed and modern, like the shelves.", "דליל, מעוצב ומודרני, כמו המדפים.",
        S.LYDIAN, H.MINIMALIST, R.DOWNTEMPO, 90..100, M.MINIMAL_CELLS, A.OSTINATO, B.SUB_SPARSE, F.GROOVE_LAYERS, C.SLOW_BUILD, x(34, 34, 0, 42, 32), "elegant focus",
        v(I.MARIMBA, ch = I.SYNTH_PLUCK, pad = I.GLASS_PAD, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC),
        listOf(v(I.FELT_PIANO), v(I.KALIMBA, ch = I.FELT_PIANO), v(I.STRINGS_PIZZ, ch = I.MARIMBA)),
        listOf(q(T.QUIET, r = R.NONE, m = M.AMBIENT_TONES), q(T.MINOR, s = S.DORIAN, h = H.CINEMATIC), q(T.LIVELY, r = R.DEEP_HOUSE, b = B.HOUSE_OFFBEAT)))
    base("beauty-counter", "Beauty Counter", "דלפק היופי", "Soft R&B colours, polished but never sugary.", "גוונים רכים של אר אנד בי, מלוטשים ולא מתקתקים.",
        S.DORIAN, H.SOUL_7THS, R.POP_HALFTIME, 72..82, M.HOOK, A.BLOCK_SOFT, B.SYNCOPATED, F.VERSE_CHORUS, C.GENTLE_ARCH, x(42, 38, 24, 66, 28), "elegant romantic",
        v(I.CHOIR_OO, ch = I.RHODES, pad = I.WARM_PAD, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC),
        listOf(v(I.SOFT_LEAD), v(I.HARP), v(I.SOPRANO_SAX, ch = I.WURLI)),
        listOf(q(T.SUNNY, r = R.SOFT_BACKBEAT, a = A.ARP_UP), q(T.CANDLE, r = R.SLOW_6_8, b = B.ROOTS_LONG), q(T.GROOVE, r = R.HIPHOP_CHILL, h = H.LOFI_LOOP)))
    base("weekend-basket", "Weekend Basket", "סל לסוף השבוע", "Friendly, familiar-feeling pop for a full trolley.", "פופ ידידותי ומוכר, לעגלה מלאה.",
        S.MAJOR, H.POP_DIATONIC, R.SOFT_BACKBEAT, 98..108, M.LYRICAL, A.STRUM_FOLK, B.ROOT_FIFTH, F.SONG_AABA, C.WAVES, x(48, 44, 10, 28, 16), "warm bright",
        v(I.CLEAN_ELECTRIC, ch = I.STEEL_GUITAR, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.ALTO_SAX, ch = I.RHODES), v(I.GRAND_PIANO, pad = I.STRING_ENSEMBLE), v(I.FLUTE)),
        listOf(q(T.QUIET, a = A.FINGERPICK, b = B.ROOTS_LONG), q(T.LATIN, r = R.BOSSA, b = B.BOSSA, h = H.BOSSA), q(T.LIVELY, r = R.POP_STRAIGHT, b = B.POP_EIGHTHS)))
    base("vintage-soul", "Vintage Soul", "סול של פעם", "Stomping soul with a melody from an old jukebox.", "סול רוקע עם מנגינה מג'וקבוקס ישן.",
        S.MAJOR, H.GOSPEL, R.SOUL, 106..118, M.CALL_RESPONSE, A.BLOCK_RHYTHMIC, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(62, 48, 20, 40, 18), "nostalgic groovy warm",
        v(I.BRASS_SECTION, ch = I.UPRIGHT_PIANO, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC),
        listOf(v(I.TENOR_SAX), v(I.ORGAN_JAZZ, co = I.BRASS_SECTION), v(I.STRING_ENSEMBLE, ch = I.CLEAN_ELECTRIC)),
        listOf(q(T.SLOW, r = R.SLOW_6_8, b = B.ROOTS_LONG), q(T.MINOR, s = S.DORIAN, h = H.SOUL_7THS), q(T.SWING, r = R.SHUFFLE, b = B.WALKING, sw = .8f)))
}

internal fun CategoryBook.spa() {
    base("singing-bowls", "Singing Metal", "מתכת שרה", "Long metal tones that ring into one another.", "צלילי מתכת ארוכים שנמסים זה לתוך זה.",
        S.MAJOR_PENTATONIC, H.AMBIENT_FLOAT, R.NONE, 48..56, M.AMBIENT_TONES, A.DRONE, B.NONE, F.AMBIENT_ARC, C.STEADY, x(8, 10, 5, 20, 80), "calm spiritual",
        v(I.VIBRAPHONE_BOWED, ch = I.DRONE, pad = I.AIR_PAD),
        listOf(v(I.CHOIR_OO, co = I.VIBRAPHONE_BOWED), v(I.FLUTE, co = I.VIBRAPHONE_BOWED), v(I.TUBULAR_BELLS, ch = I.GLASS_PAD, co = I.VIBRAPHONE_BOWED)),
        listOf(q(T.DEEP, s = S.MINOR_PENTATONIC, a = A.SUSTAINED), q(T.FLOWING, a = A.ARP_WAVE, c = C.WAVES, h = H.MINIMALIST), q(T.MODAL, s = S.LYDIAN, h = H.IMPRESSIONIST)))
    base("handpan-room", "Handpan Room", "חדר ההאנדפאן", "A handpan circling softly on itself.", "האנדפאן שמסתובב ברכות סביב עצמו.",
        S.DORIAN, H.MODAL_DRONE, R.FRAME_DRUM_SLOW, 72..82, M.ARPEGGIO_TUNE, A.OSTINATO, B.PEDAL, F.GROOVE_LAYERS, C.WAVES, x(24, 34, 10, 30, 60), "calm dreamy",
        v(I.HANDPAN, ch = I.HANDPAN, pad = I.WARM_PAD, bs = I.FRETLESS_BASS, pc = I.KIT_SOFT_PERC),
        listOf(v(I.NEY, ch = I.HANDPAN), v(I.CELLO), v(I.KALIMBA)),
        listOf(q(T.QUIET, r = R.NONE, m = M.SPARSE), q(T.MAJOR, s = S.MAJOR_PENTATONIC, h = H.AMBIENT_FLOAT), q(T.LIVELY, r = R.DOWNTEMPO, b = B.SUB_SPARSE, pc = I.KIT_FRAME_DRUMS)))
    base("zen-garden", "Zen Garden", "גן זן", "A few plucked notes, a long breath and plenty of silence.", "כמה צלילים, נשימה ארוכה והרבה שקט.",
        S.IN_SCALE, H.MODAL_DRONE, R.RUBATO, 52..62, M.SPARSE, A.ARP_WAVE, B.NONE, F.THROUGH_COMPOSED, C.WAVES, x(14, 18, 40, 15, 62), "calm spiritual",
        v(I.ALTO_FLUTE, ch = I.KOTO), listOf(v(I.KOTO, ch = I.KOTO), (v(I.EASTERN_VIOLIN, pad = I.AIR_PAD) was "erhu"), (v(I.VIBRAPHONE_BOWED, ch = I.HARP) was "singing bowl")),
        listOf(q(T.MODAL, s = S.HIRAJOSHI, h = H.AMBIENT_FLOAT), q(T.FLOWING, r = R.NONE, m = M.ARPEGGIO_TUNE, a = A.OSTINATO), q(T.DREAMY, a = A.TREMOLO_BED, pad = I.GLASS_PAD)))
    base("ocean-air", "Ocean Air", "אוויר ים", "Slow swells of pad, like breathing by the sea.", "גלים איטיים של פדים, כמו נשימה מול הים.",
        S.LYDIAN, H.AMBIENT_FLOAT, R.NONE, 50..60, M.AMBIENT_TONES, A.SUSTAINED, B.PEDAL, F.AMBIENT_ARC, C.WAVES, x(12, 12, 0, 45, 78), "calm dreamy",
        v(I.SOFT_LEAD, ch = I.WARM_PAD, pad = I.AIR_PAD, bs = I.SUB_BASS),
        listOf(v(I.CHOIR_OO), v(I.FELT_PIANO, ch = I.GLASS_PAD), v(I.HARP)),
        listOf(q(T.DEEP, s = S.DORIAN, a = A.DRONE), q(T.FLOWING, a = A.ARP_UP, h = H.MINIMALIST), q(T.MORNING, s = S.MAJOR, m = M.SPARSE)))
    base("warm-stones", "Warm Stones", "אבנים חמות", "Earthy downtempo with slow hand drums.", "דאונטמפו אדמתי, עם תופי יד איטיים.",
        S.MINOR_PENTATONIC, H.MODAL_DRONE, R.DOWNTEMPO, 80..90, M.SPARSE, A.DRONE, B.PEDAL, F.GROOVE_LAYERS, C.SLOW_BUILD, x(30, 24, 28, 18, 58), "calm mysterious",
        v(I.RECORDER, ch = I.DRONE, pad = I.WARM_PAD, bs = I.SUB_BASS, pc = I.KIT_FRAME_DRUMS),
        listOf((v(I.CLARINET) was "duduk"), v(I.KALIMBA), (v(I.CHOIR_OO, ch = I.HANDPAN) was "voice")),
        listOf(q(T.QUIET, r = R.FRAME_DRUM_SLOW, m = M.AMBIENT_TONES), q(T.AFRO, r = R.AFRO_6_8, m = M.CHANT), q(T.MODAL, s = S.PHRYGIAN, a = A.SUSTAINED)))
    base("floating-harp", "Floating Harp", "נבל מרחף", "Harp ripples over a bed of quiet strings.", "אדוות של נבל מעל מצע שקט של כלי קשת.",
        S.MAJOR, H.IMPRESSIONIST, R.NONE, 60..70, M.ARPEGGIO_TUNE, A.ARP_WAVE, B.NONE, F.TERNARY, C.WAVES, x(18, 34, 12, 48, 62), "calm dreamy elegant",
        v(I.HARP, ch = I.HARP, pad = I.STRING_ENSEMBLE), listOf(v(I.FLUTE), v(I.CELLO), v(I.CELESTA)),
        listOf(q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS), q(T.MODAL, s = S.WHOLE_TONE, m = M.AMBIENT_TONES), q(T.RAINY, s = S.MINOR, h = H.ROMANTIC)))
    base("still-piano", "Still Piano", "פסנתר ודממה", "Bare, slow piano where the pauses matter.", "פסנתר חשוף ואיטי, שגם ההפסקות בו מנגנות.",
        S.DORIAN, H.IMPRESSIONIST, R.NONE_3, 58..68, M.SPARSE, A.BLOCK_SOFT, B.NONE, F.TERNARY, C.STEADY, x(14, 20, 10, 48, 48), "calm wistful",
        v(I.FELT_PIANO, ch = I.FELT_PIANO), listOf(v(I.OBOE), v(I.VIOLA, pad = I.AIR_PAD), v(I.CHOIR_OO)),
        listOf(q(T.MAJOR, s = S.MAJOR, a = A.BROKEN_TENTHS), q(T.FREE, r = R.RUBATO, m = M.AMBIENT_TONES), q(T.MINIMAL, h = H.MINIMALIST, m = M.MINIMAL_CELLS, r = R.NONE)))
    base("mountain-mist", "Mountain Mist", "ערפל בהרים", "One breathing voice above a low drone.", "קול אחד נושם ושר מעל צליל נמוך וממושך.",
        S.PHRYGIAN_DOMINANT, H.MODAL_DRONE, R.RUBATO, 50..60, M.TAQSIM, A.DRONE, B.PEDAL, F.THROUGH_COMPOSED, C.WAVES, x(16, 22, 52, 10, 72), "calm mysterious spiritual",
        v(I.CLARINET, ch = I.DRONE, pad = I.AIR_PAD, bs = I.FRETLESS_BASS), listOf(v(I.CELLO), v(I.NEY), (v(I.CHOIR_OO) was "voice")),
        listOf(q(T.MODAL, s = S.MINOR, m = M.LYRICAL), q(T.drum(1.12f), r = R.FRAME_DRUM_SLOW, f = F.GROOVE_LAYERS, pc = I.KIT_FRAME_DRUMS), q(T.DEEP, s = S.PHRYGIAN, a = A.SUSTAINED, m = M.AMBIENT_TONES)))
    base("rain-forest", "Rain Forest", "יער אחרי גשם", "Soft wooden sounds dripping through the leaves.", "צלילי עץ רכים שמטפטפים בין העלים.",
        S.MAJOR_PENTATONIC, H.AMBIENT_FLOAT, R.FRAME_DRUM_SLOW, 70..80, M.CALL_RESPONSE, A.OSTINATO, B.PEDAL, F.GROOVE_LAYERS, C.WAVES, x(24, 30, 22, 14, 62), "calm dreamy",
        v(I.ALTO_FLUTE, ch = I.MARIMBA, pad = I.AIR_PAD, bs = I.SUB_BASS, pc = I.KIT_SOFT_PERC),
        listOf(v(I.RECORDER), v(I.KALIMBA, pad = I.WARM_PAD), (v(I.OCARINA, ch = I.HARP) was "shakuhachi")),
        listOf(q(T.QUIET, r = R.NONE, a = A.ARP_WAVE), q(T.MINOR, s = S.MINOR_PENTATONIC, h = H.MODAL_DRONE), q(T.LIVELY, r = R.DOWNTEMPO, m = M.ARPEGGIO_TUNE)))
    base("yoga-flow", "Yoga Flow", "זרימת יוגה", "A steady breath-paced pulse for long stretches.", "דופק יציב בקצב הנשימה, למתיחות ארוכות.",
        S.MIXOLYDIAN, H.MODAL_DRONE, R.INDIAN_KEHERWA, 68..78, M.CHANT, A.DRONE, B.PEDAL, F.GROOVE_LAYERS, C.GENTLE_ARCH, x(28, 28, 35, 12, 55), "calm spiritual focus",
        v(I.SAZ, ch = I.DRONE, pad = I.WARM_PAD, bs = I.SUB_BASS, pc = I.KIT_SOFT_PERC),
        listOf(v(I.FLUTE), (v(I.CHOIR_OO) was "voice"), v(I.SANTUR, ch = I.HARP)),
        listOf(q(T.QUIET, r = R.NONE, m = M.TAQSIM), q(T.MINOR, s = S.DORIAN, a = A.ARP_WAVE), q(T.ELECTRIC, r = R.DOWNTEMPO, b = B.SUB_SPARSE, a = A.SUSTAINED, dr = I.KIT_ELECTRONIC) no PERC))
    base("kalimba-bath", "Kalimba Bath", "אמבט קלימבה", "Small plucked metal tones in warm water.", "צלילי מתכת קטנים שצפים במים חמים.",
        S.MAJOR, H.MINIMALIST, R.NONE, 76..86, M.MINIMAL_CELLS, A.ARP_UP, B.NONE, F.GROOVE_LAYERS, C.WAVES, x(20, 40, 5, 20, 55), "calm dreamy",
        v(I.KALIMBA, ch = I.KALIMBA, pad = I.WARM_PAD), listOf(v(I.CELESTA), v(I.VIBRAPHONE, pad = I.GLASS_PAD), v(I.CLARINET)),
        listOf(q(T.SLOW, m = M.SPARSE, a = A.ARP_WAVE), q(T.WALTZ, r = R.NONE_3, a = A.MUSIC_BOX_FIGURE), q(T.MINOR, s = S.DORIAN, h = H.CINEMATIC)))
    base("breath-choir", "Breath Choir", "מקהלת נשימה", "Soft voices holding slow, open chords.", "קולות רכים שמחזיקים אקורדים איטיים ופתוחים.",
        S.LYDIAN, H.CINEMATIC, R.NONE, 46..56, M.CHANT, A.SUSTAINED, B.PEDAL, F.AMBIENT_ARC, C.GENTLE_ARCH, x(14, 14, 4, 48, 82), "calm spiritual dreamy",
        v(I.CHOIR_AH, ch = I.CHOIR_OO, pad = I.AIR_PAD, bs = I.SUB_BASS), listOf((v(I.CHOIR_OO, ch = I.CHOIR_AH) was "voice"), v(I.CELLO), (v(I.VIBRAPHONE_BOWED) was "singing bowl")),
        listOf(q(T.MINOR, s = S.MINOR, h = H.AMBIENT_FLOAT), q(T.FLOWING, a = A.ARP_WAVE, m = M.LYRICAL), q(T.MORNING, s = S.MAJOR, h = H.CLASSICAL_FUNCTIONAL)))
    base("bali-garden", "Bali Garden", "גן בבאלי", "Shimmering gongs and bars in a gamelan-like tuning.", "גונגים ולוחות מתכת נוצצים, בכיוון שמזכיר גמלאן.",
        S.PELOG_LIKE, H.MODAL_DRONE, R.FRAME_DRUM_SLOW, 66..76, M.MINIMAL_CELLS, A.OSTINATO, B.NONE, F.GROOVE_LAYERS, C.WAVES, x(26, 42, 8, 10, 62), "calm mysterious",
        v(I.VIBRAPHONE, ch = I.MARIMBA, pad = I.VIBRAPHONE_BOWED, pc = I.KIT_SOFT_PERC), listOf(v(I.GLOCKENSPIEL), (v(I.CHOIR_OO, ch = I.HANDPAN) was "voice"), v(I.KALIMBA)),
        listOf(q(T.QUIET, r = R.NONE, m = M.SPARSE), q(T.LIVELY, r = R.DOWNTEMPO, a = A.ARP_UP), q(T.FREE, r = R.RUBATO, a = A.DRONE)))
}

internal fun CategoryBook.hotel() {
    base("lobby-piano", "Lobby Piano", "פסנתר בלובי", "A gracious grand piano between the marble and the flowers.", "פסנתר כנף אצילי בין השיש לפרחים.",
        S.MAJOR, H.ROMANTIC, R.NONE, 78..90, M.LYRICAL, A.BROKEN_TENTHS, B.NONE, F.SONG_AABA, C.WAVES, x(32, 44, 24, 58, 38), "elegant romantic",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO), listOf(v(I.VIOLIN), v(I.CELLO), v(I.FLUTE, pad = I.STRING_ENSEMBLE)),
        listOf(q(T.WALTZ, r = R.NONE_3, h = H.CLASSICAL_FUNCTIONAL), q(T.RICH, h = H.JAZZ_FUNCTIONAL, a = A.STRIDE), q(T.NIGHT, s = S.MELODIC_MINOR, a = A.ARP_WAVE)))
    base("grand-lobby", "Grand Lobby", "לובי מפואר", "A small string group with impeccable manners.", "הרכב כלי קשת קטן עם נימוסים ללא דופי.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.NONE, 92..104, M.CLASSICAL_PERIOD, A.ALBERTI, B.ARCO_LINE, F.RONDO, C.WAVES, x(40, 50, 28, 32, 40), "elegant",
        v(I.VIOLIN, co = I.VIOLA, ch = I.STRING_ENSEMBLE, bs = I.CELLO),
        listOf(v(I.FLUTE, ch = I.HARP), v(I.GRAND_PIANO, ch = I.STRING_ENSEMBLE), v(I.OBOE, ch = I.HARPSICHORD)),
        listOf(q(T.WALTZ, r = R.NONE_3, a = A.OOM_PAH), q(T.CANDLE, h = H.ROMANTIC, a = A.SUSTAINED), q(T.PLUCKED, a = A.BLOCK_RHYTHMIC, m = M.PLAYFUL)))
    base("cocktail-lounge", "Cocktail Lounge", "לאונג' קוקטיילים", "Cool, clinking and effortless, like the hour itself.", "קריר, מצלצל וקליל, כמו שעת הקוקטיילים.",
        S.MAJOR, H.SOUL_7THS, R.BOSSA, 106..118, M.HOOK, A.JAZZ_COMP, B.BOSSA, F.SONG_AABA, C.STEADY, x(40, 42, 18, 66, 28), "elegant nostalgic",
        v(I.VIBRAPHONE, ch = I.RHODES, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.FLUTE), v(I.JAZZ_GUITAR), v(I.ALTO_SAX, ch = I.VIBRAPHONE)),
        listOf(q(T.SWING, r = R.SWING, b = B.WALKING, sw = .7f), q(T.NIGHT, r = R.DOWNTEMPO, b = B.ROOTS_LONG), q(T.MINOR, s = S.DORIAN, h = H.JAZZ_MODAL)))
    base("rooftop", "Rooftop", "גג במלון", "Warm electronic pulse with the city lights below.", "דופק אלקטרוני חם, ואורות העיר למטה.",
        S.DORIAN, H.SOUL_7THS, R.DOWNTEMPO, 94..104, M.SPARSE, A.HOUSE_STABS, B.SYNCOPATED, F.GROOVE_LAYERS, C.WAVES, x(46, 32, 14, 62, 34), "elegant groovy",
        v(I.SOPRANO_SAX, ch = I.RHODES, pad = I.WARM_PAD, bs = I.SYNTH_BASS, dr = I.KIT_ELECTRONIC),
        listOf(v(I.NYLON_GUITAR), (v(I.CHOIR_OO, ch = I.ANALOG_PAD) was "voice"), v(I.TRUMPET_MUTED)),
        listOf(q(T.LIVELY, r = R.DEEP_HOUSE, b = B.HOUSE_OFFBEAT), q(T.QUIET, r = R.TRIPHOP, a = A.SUSTAINED), q(T.LATIN, r = R.BOSSA, b = B.BOSSA, pc = I.KIT_LATIN)))
    base("golden-years", "Golden Years", "שנות הזהב", "Ballroom-era swing with a wink.", "סווינג מתקופת אולמות הנשפים, עם קריצה.",
        S.MAJOR, H.JAZZ_FUNCTIONAL, R.SWING, 124..138, M.CALL_RESPONSE, A.STRIDE, B.WALKING, F.SONG_AABA, C.WAVES, x(50, 50, 30, 50, 24), "nostalgic elegant playful",
        v(I.CLARINET, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.TRUMPET_MUTED, co = I.CLARINET), v(I.VIOLIN), v(I.BRASS_SECTION)),
        listOf(q(T.CANDLE, r = R.SWING_BALLAD, a = A.BLOCK_SOFT), q(T.WALTZ, r = R.JAZZ_WALTZ, b = B.ROOTS_LONG), q(T.LATIN, r = R.RUMBA_BOLERO, b = B.TUMBAO, sw = 0f)), sw = .8f)
    base("afternoon-tea", "Afternoon Tea", "תה של אחר הצהריים", "Harp and friends for silver spoons and small cakes.", "נבל וחברים, לכפיות כסף ועוגות קטנות.",
        S.MAJOR, H.CLASSICAL_FUNCTIONAL, R.NONE_3, 96..108, M.CLASSICAL_PERIOD, A.BROKEN_TENTHS, B.NONE, F.TERNARY, C.WAVES, x(30, 44, 26, 32, 40), "elegant warm",
        v(I.FLUTE, ch = I.HARP), listOf(v(I.HARP, ch = I.HARP), v(I.VIOLIN, co = I.CELLO), v(I.CLARINET, pad = I.STRING_ENSEMBLE)),
        listOf(q(T.SUNNY, r = R.NONE, a = A.ALBERTI), q(T.MODAL, s = S.LYDIAN, h = H.IMPRESSIONIST), q(T.VARIED, f = F.STROPHIC_VARIATIONS, m = M.BAROQUE_SPIN)))
    base("terrace-guitar", "Terrace Guitar", "גיטרה במרפסת", "Classical guitar on a terrace after sunset.", "גיטרה קלאסית על המרפסת, אחרי השקיעה.",
        S.HARMONIC_MINOR, H.ROMANTIC, R.NONE, 74..86, M.LYRICAL, A.ARP_WAVE, B.NONE, F.TERNARY, C.WAVES, x(28, 44, 34, 40, 36), "romantic calm",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR), listOf(v(I.CELLO), v(I.OBOE), v(I.ACCORDION, pad = I.STRING_ENSEMBLE)),
        listOf(q(T.LATIN, r = R.RUMBA_BOLERO, a = A.BLOCK_RHYTHMIC, pc = I.KIT_LATIN), q(T.SUNNY, s = S.MAJOR, h = H.ITALIAN), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS)))
    base("latin-lounge", "Latin Lounge", "לאונג' לטיני", "Slow-dancing latin romance with soft percussion.", "רומנטיקה לטינית לריקוד צמוד, עם הקשה רכה.",
        S.MINOR, H.LATIN_MONTUNO, R.RUMBA_BOLERO, 88..98, M.LYRICAL, A.ARP_WAVE, B.TUMBAO, F.SONG_AABA, C.WAVES, x(38, 40, 34, 52, 28), "romantic nostalgic",
        v(I.TRUMPET_MUTED, ch = I.NYLON_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_LATIN),
        listOf(v(I.VIOLIN, ch = I.GRAND_PIANO), v(I.NYLON_GUITAR, pad = I.STRING_ENSEMBLE), v(I.TENOR_SAX, ch = I.GRAND_PIANO)),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.BOSSA), q(T.LIVELY, r = R.CHA_CHA, a = A.MONTUNO), q(T.SLOW, a = A.BLOCK_SOFT, b = B.ROOTS_LONG)))
    base("after-midnight", "After Midnight", "אחרי חצות", "One soloist, a few chords and an empty bar.", "סולן אחד, כמה אקורדים ובר ריק.",
        S.MELODIC_MINOR, H.JAZZ_FUNCTIONAL, R.SWING_BALLAD, 58..68, M.BLUES_LICKS, A.BLOCK_SOFT, B.ROOTS_LONG, F.SONG_AABA, C.GENTLE_ARCH, x(26, 34, 42, 72, 40), "mysterious romantic",
        v(I.TENOR_SAX, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.ALTO_SAX, ch = I.JAZZ_GUITAR), v(I.SOPRANO_SAX, ch = I.RHODES, pad = I.WARM_PAD), v(I.FLUGELHORN)),
        listOf(q(T.GROOVE, r = R.TRIPHOP, b = B.SYNCOPATED, dr = I.KIT_ELECTRONIC), q(T.BLUESY, s = S.BLUES, h = H.BLUES_12), q(T.LIVELY, r = R.SWING, b = B.WALKING)), sw = .6f)
    base("check-in", "Check-In", "צ'ק-אין", "Light modern pop to welcome tired travellers.", "פופ קל ועכשווי שמקבל את פני המטיילים.",
        S.MAJOR, H.POP_DIATONIC, R.SOFT_BACKBEAT, 100..110, M.ARPEGGIO_TUNE, A.ARP_UP, B.POP_EIGHTHS, F.GROOVE_LAYERS, C.SLOW_BUILD, x(44, 40, 4, 30, 32), "bright warm",
        v(I.GRAND_PIANO, ch = I.SYNTH_PLUCK, pad = I.WARM_PAD, bs = I.FINGER_BASS, dr = I.KIT_ELECTRONIC), listOf(v(I.CLEAN_ELECTRIC), v(I.CELLO, ch = I.GRAND_PIANO), v(I.VIBRAPHONE)),
        listOf(q(T.QUIET, r = R.NONE, b = B.ROOTS_LONG), q(T.LIVELY, r = R.HOUSE, b = B.HOUSE_OFFBEAT), q(T.RICH, h = H.SOUL_7THS, a = A.BLOCK_SOFT)))
    base("orient-suite", "Orient Suite", "סוויטה מזרחית", "Lounge electronics with a perfumed eastern melody.", "אלקטרוניקה של לאונג' עם מנגינה מזרחית מבושמת.",
        S.DOUBLE_HARMONIC, H.MODAL_DRONE, R.DOWNTEMPO, 86..96, M.ORNAMENTED, A.SUSTAINED, B.SUB_SPARSE, F.GROOVE_LAYERS, C.WAVES, x(40, 38, 50, 22, 42), "mysterious elegant",
        v(I.EASTERN_VIOLIN, ch = I.ANALOG_PAD, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC, pc = I.KIT_DARBUKA), listOf(v(I.OUD), v(I.NEY), v(I.QANUN, ch = I.WARM_PAD)),
        listOf(q(T.LIVELY, r = R.DEEP_HOUSE, b = B.HOUSE_OFFBEAT), q(T.QUIET, r = R.NONE, m = M.TAQSIM), q(T.MODAL, s = S.PHRYGIAN_DOMINANT, a = A.OSTINATO)))
    base("night-trio", "Night Bar Trio", "טריו לילי בבר", "A small band past eleven o'clock.", "הרכב קטן, אחרי אחת עשרה בלילה.",
        S.MIXOLYDIAN, H.BLUES_12, R.SWING, 92..104, M.BLUES_LICKS, A.JAZZ_COMP, B.WALKING, F.JAZZ_HEAD_SOLOS, C.WAVES, x(40, 46, 36, 60, 24), "groovy elegant",
        v(I.GRAND_PIANO, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS, dr = I.KIT_BRUSH), listOf(v(I.ORGAN_JAZZ, ch = I.JAZZ_GUITAR), v(I.JAZZ_GUITAR), v(I.VIBRAPHONE)),
        listOf(q(T.SLOW, r = R.SWING_BALLAD, b = B.ROOTS_LONG), q(T.LATIN, r = R.SON_CLAVE, b = B.TUMBAO, sw = 0f), q(T.MODAL, s = S.DORIAN, h = H.JAZZ_MODAL)), sw = .75f)
    base("resort-pool", "Resort Pool", "בריכה בריזורט", "Lazy island grooves around the pool.", "מקצבי איים עצלים סביב הבריכה.",
        S.MAJOR, H.REGGAE, R.REGGAE_ONE_DROP, 74..84, M.HOOK, A.SKANK, B.REGGAE, F.VERSE_CHORUS, C.STEADY, x(46, 42, 12, 24, 26), "bright warm",
        v(I.HANDPAN, ch = I.CLEAN_ELECTRIC, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.MARIMBA, ch = I.ORGAN_JAZZ), v(I.NYLON_GUITAR), v(I.FLUTE, ch = I.UKULELE)),
        listOf(q(T.LATIN, r = R.BOSSA, a = A.BOSSA_GUITAR, b = B.BOSSA), q(T.DANCE, r = R.SAMBA, b = B.TUMBAO), q(T.MINOR, s = S.DORIAN, h = H.SOUL_7THS)))
}
