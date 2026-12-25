package com.storescore.engine.catalog

import com.storescore.engine.model.Core
import com.storescore.engine.model.L10n
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.StyleSpec

/** Mood filters. [key] is what appears in [StyleSpec.tags]. */
enum class Mood(val key: String, val title: L10n, internal val synonyms: String = "") {
    CALM("calm", L10n("Calm", "רגוע"), "relaxing peaceful soft quiet שקט נעים שלווה"),
    BRIGHT("bright", L10n("Bright", "מואר"), "light happy fresh שמח קליל רענן"),
    WARM("warm", L10n("Warm", "חמים"), "cozy cosy friendly ביתי נעים"),
    ROMANTIC("romantic", L10n("Romantic", "רומנטי"), "love tender אהבה זוגי עדין"),
    FESTIVE("festive", L10n("Festive", "חגיגי"), "celebration party happy חגיגה שמחה מסיבה"),
    FOCUS("focus", L10n("Focus", "ריכוז"), "work study concentration עבודה לימודים"),
    ELEGANT("elegant", L10n("Elegant", "אלגנטי"), "luxury classy refined יוקרתי מהודר"),
    PLAYFUL("playful", L10n("Playful", "שובב"), "fun cute כיפי חמוד"),
    ENERGETIC("energetic", L10n("Energetic", "אנרגטי"), "upbeat active lively קצבי תוסס"),
    GROOVY("groovy", L10n("Groovy", "מתגלגל"), "groove funky גרוב מקפיץ"),
    DREAMY("dreamy", L10n("Dreamy", "חלומי"), "floating ambient מרחף"),
    WISTFUL("wistful", L10n("Wistful", "נוגה"), "sad melancholic longing עצוב מלנכולי געגוע"),
    SPIRITUAL("spiritual", L10n("Soulful prayer", "רוחני"), "prayer meditation devotion תפילה דבקות נשמה"),
    MYSTERIOUS("mysterious", L10n("Mysterious", "מסתורי"), "dark noir אפל"),
    NOSTALGIC("nostalgic", L10n("Nostalgic", "נוסטלגי"), "retro vintage old רטרו וינטג' פעם"),
    ;
    companion object {
        private val byKey = entries.associateBy { it.key }
        fun of(key: String): Mood? = byKey[key]
    }
}

/** Tempo as a listener feels it, see [pulseBpm]. */
enum class TempoClass(val title: L10n) {
    SLOW(L10n("Slow", "איטי")), MEDIUM(L10n("Medium", "בינוני")), LIVELY(L10n("Lively", "קצבי")), FAST(L10n("Fast", "מהיר"));

    companion object {
        fun of(style: StyleSpec): TempoClass {
            val p = style.pulseBpm
            return when { p < 80 -> SLOW; p < 108 -> MEDIUM; p < 136 -> LIVELY; else -> FAST }
        }
    }
}

/**
 * Catalog tempo convention: bpm always counts quarter notes, whatever the meter, so an eighth lasts 30/bpm seconds.
 * In 6/8 and 12/8 the felt pulse is the dotted quarter, hence the correction.
 */
val StyleSpec.pulseBpm: Float
    get() {
        val mid = (bpmLow + bpmHigh) / 2f
        return if (rhythm.unit == 8 && rhythm.beats % 3 == 0 && rhythm != RhythmId.KARSILAMA) mid * 2f / 3f else mid
    }

/** How the catalog talks about instruments: a short form for style names, a full form for sentences. */
internal class Voice(val shortEn: String, val shortHe: String, val en: String, val he: String)

internal object Voices {
    private val table = HashMap<String, Voice>()
    private fun a(id: String, shortEn: String, shortHe: String, en: String = shortEn, he: String = shortHe) { table[id] = Voice(shortEn, shortHe, en, he) }
    fun of(id: String): Voice = table[id] ?: error("No catalog name for instrument $id")
    fun known(id: String): Voice? = table[id]

    init {
        a(Core.GRAND_PIANO, "piano", "פסנתר", "grand piano", "פסנתר כנף"); a(Core.FELT_PIANO, "felt piano", "פסנתר רך")
        a(Core.UPRIGHT_PIANO, "old piano", "פסנתר ישן", "upright piano", "פסנתר עומד"); a(Core.RHODES, "e-piano", "פסנתר חשמלי", "electric piano", "פסנתר חשמלי")
        a(Core.WURLI, "wurli", "וורלי", "reed electric piano", "פסנתר חשמלי וינטג'"); a(Core.HARPSICHORD, "harpsichord", "צ'מבלו")
        a(Core.ORGAN_JAZZ, "organ", "אורגן", "jazz organ", "אורגן ג'אז"); a(Core.ORGAN_CHURCH, "pipe organ", "עוגב"); a(Core.ACCORDION, "accordion", "אקורדיון")
        a(Core.CELESTA, "celesta", "צ'לסטה"); a(Core.CLAVINET, "clavinet", "קלווינט")
        a(Core.VIOLIN, "violin", "כינור"); a(Core.VIOLA, "viola", "ויולה"); a(Core.CELLO, "cello", "צ'לו"); a(Core.STRING_ENSEMBLE, "strings", "כלי קשת", "string ensemble", "תזמורת כלי קשת")
        a(Core.STRINGS_PIZZ, "pizzicato", "פיציקטו", "pizzicato strings", "כלי קשת בפריטה"); a(Core.HARP, "harp", "נבל")
        a(Core.OUD, "oud", "עוּד"); a(Core.QANUN, "qanun", "קאנון"); a(Core.EASTERN_VIOLIN, "violin", "כינור", "eastern violin", "כינור מזרחי")
        a(Core.BUZUQ, "buzuq", "בוזוק"); a(Core.SAZ, "saz", "סאז"); a(Core.SANTUR, "santur", "סנטור"); a(Core.KEMENCHE, "kemenche", "קמנצ'ה")
        a(Core.EASTERN_STRINGS, "takht strings", "כלי קשת", "eastern string section", "כלי קשת מזרחיים")
        a(Core.FLUTE, "flute", "חליל", "flute", "חליל צד"); a(Core.CLARINET, "clarinet", "קלרינט"); a(Core.KLEZMER_CLARINET, "clarinet", "קלרינט", "klezmer clarinet", "קלרינט כליזמרי")
        a(Core.OBOE, "oboe", "אבוב"); a(Core.BASSOON, "bassoon", "בסון"); a(Core.NEY, "ney", "ניי"); a(Core.SOPRANO_SAX, "soprano sax", "סקסופון סופרן")
        a(Core.TENOR_SAX, "tenor sax", "סקסופון", "tenor sax", "סקסופון טנור"); a(Core.ALTO_SAX, "alto sax", "סקסופון", "alto sax", "סקסופון אלט"); a(Core.RECORDER, "recorder", "חלילית"); a(Core.WHISTLE, "whistle", "חליל אירי", "tin whistle", "חליל אירי")
        a(Core.TRUMPET, "trumpet", "חצוצרה"); a(Core.TRUMPET_MUTED, "muted trumpet", "חצוצרה", "muted trumpet", "חצוצרה מעומעמת"); a(Core.FLUGELHORN, "flugelhorn", "פליגלהורן")
        a(Core.FRENCH_HORN, "horn", "קרן יער", "French horn", "קרן יער"); a(Core.TROMBONE, "trombone", "טרומבון"); a(Core.BRASS_SECTION, "brass", "כלי נשיפה", "brass section", "חטיבת כלי נשיפה")
        a(Core.NYLON_GUITAR, "guitar", "גיטרה", "nylon guitar", "גיטרה קלאסית"); a(Core.STEEL_GUITAR, "steel guitar", "גיטרה אקוסטית", "steel-string guitar", "גיטרה אקוסטית")
        a(Core.JAZZ_GUITAR, "jazz guitar", "גיטרת ג'אז"); a(Core.CLEAN_ELECTRIC, "e-guitar", "גיטרה חשמלית", "clean electric guitar", "גיטרה חשמלית נקייה")
        a(Core.MANDOLIN, "mandolin", "מנדולינה"); a(Core.BANJO, "banjo", "בנג'ו"); a(Core.UKULELE, "ukulele", "יוקללי"); a(Core.BOUZOUKI, "bouzouki", "בוזוקי")
        a(Core.UPRIGHT_BASS, "double bass", "קונטרבס"); a(Core.FINGER_BASS, "bass", "בס", "electric bass", "גיטרה בס"); a(Core.FRETLESS_BASS, "fretless bass", "בס ללא סריגים")
        a(Core.SYNTH_BASS, "synth bass", "בס סינתטי"); a(Core.SUB_BASS, "sub bass", "סאב בס"); a(Core.ACOUSTIC_BASS, "acoustic bass", "בס אקוסטי"); a(Core.TUBA, "tuba", "טובה")
        a(Core.KIT_ACOUSTIC, "drums", "תופים", "drum kit", "מערכת תופים"); a(Core.KIT_BRUSH, "brushes", "מברשות", "brushed drums", "תופים במברשות"); a(Core.KIT_LOFI, "lo-fi beat", "ביט לו-פיי", "dusty lo-fi beat", "ביט לו-פיי מאובק")
        a(Core.KIT_ELECTRONIC, "electronic beat", "ביט אלקטרוני"); a(Core.KIT_HOUSE, "house beat", "ביט האוס"); a(Core.KIT_LATIN, "latin percussion", "כלי הקשה לטיניים")
        a(Core.KIT_CAJON, "cajon", "קחון"); a(Core.KIT_SOFT_PERC, "soft percussion", "הקשה עדינה", "soft percussion", "כלי הקשה עדינים"); a(Core.KIT_DARBUKA, "darbuka", "דרבוקה"); a(Core.KIT_FRAME_DRUMS, "frame drums", "תופי מסגרת")
        a(Core.KIT_RIQ, "riq", "תוף מרים", "riq", "תוף מרים מזרחי"); a(Core.KIT_DAVUL, "davul", "דאבול")
        a(Core.WARM_PAD, "warm pad", "פד חם"); a(Core.GLASS_PAD, "glass pad", "פד זכוכית"); a(Core.AIR_PAD, "airy pad", "פד אוורירי"); a(Core.ANALOG_PAD, "analog pad", "פד אנלוגי")
        a(Core.SYNTH_PLUCK, "synth pluck", "פריטת סינת'", "plucked synth", "סינתיסייזר בפריטה"); a(Core.SYNTH_LEAD, "synth", "סינתיסייזר", "lead synth", "סינתיסייזר"); a(Core.SOFT_LEAD, "soft synth", "סינת' רך", "soft synth", "סינתיסייזר רך")
        a(Core.DRONE, "drone", "צליל עוגן", "low drone", "צליל עוגן נמוך")
        a(Core.CHOIR_AH, "choir", "מקהלה"); a(Core.CHOIR_OO, "soft choir", "מקהלה רכה", "soft choir", "מקהלה רכה"); a(Core.MENS_CHOIR, "choir", "מקהלה", "men's choir", "מקהלת גברים"); a(Core.VOICE_LEAD, "voice", "קול", "wordless voice", "קול ללא מילים")
        a(Core.VIBRAPHONE, "vibraphone", "ויברפון"); a(Core.MARIMBA, "marimba", "מרימבה"); a(Core.GLOCKENSPIEL, "glockenspiel", "פעמוניה"); a(Core.MUSIC_BOX, "music box", "תיבת נגינה")
        a(Core.KALIMBA, "kalimba", "קלימבה"); a(Core.TUBULAR_BELLS, "bells", "פעמונים", "tubular bells", "פעמונים צינוריים"); a(Core.XYLOPHONE, "xylophone", "קסילופון"); a(Core.SINGING_BOWL, "singing bowl", "קערה טיבטית", "singing bowls", "קערות טיבטיות")
        a(Core.KOTO, "koto", "קוטו"); a(Core.SITAR, "sitar", "סיטאר"); a(Core.SHAKUHACHI, "shakuhachi", "שקוהאצ'י"); a(Core.PAN_FLUTE, "pan flute", "חליל פאן")
        a(Core.STEEL_PAN, "steel pan", "תוף פלדה"); a(Core.DUDUK, "duduk", "דודוק"); a(Core.KORA, "kora", "קורה", "kora", "קורה אפריקאית"); a(Core.HANDPAN, "handpan", "האנדפאן"); a(Core.ERHU, "erhu", "ארהו")
        a(Core.ALTO_FLUTE, "alto flute", "חליל אלט"); a(Core.OCARINA, "ocarina", "אוקרינה"); a(Core.CELTIC_HARP, "small harp", "נבל קטן"); a(Core.VIBRAPHONE_BOWED, "bowed vibraphone", "ויברפון בקשת")
    }
}

/** Names of scales and rhythms, used by search and available to the UI. */
object MusicTerms {
    fun scale(id: ScaleId): L10n = when (id) {
        ScaleId.MAJOR -> L10n("Major", "מז'ור")
        ScaleId.MINOR -> L10n("Minor", "מינור")
        ScaleId.HARMONIC_MINOR -> L10n("Harmonic minor", "מינור הרמוני")
        ScaleId.MELODIC_MINOR -> L10n("Melodic minor", "מינור מלודי")
        ScaleId.DORIAN -> L10n("Dorian", "דורי")
        ScaleId.PHRYGIAN -> L10n("Phrygian", "פריגי")
        ScaleId.LYDIAN -> L10n("Lydian", "לידי")
        ScaleId.MIXOLYDIAN -> L10n("Mixolydian", "מיקסולידי")
        ScaleId.MAJOR_PENTATONIC -> L10n("Major pentatonic", "פנטטוני מז'ורי")
        ScaleId.MINOR_PENTATONIC -> L10n("Minor pentatonic", "פנטטוני מינורי")
        ScaleId.BLUES -> L10n("Blues scale", "סולם בלוז")
        ScaleId.PHRYGIAN_DOMINANT -> L10n("Phrygian dominant", "פריגי דומיננטי")
        ScaleId.DOUBLE_HARMONIC -> L10n("Double harmonic", "הרמוני כפול")
        ScaleId.HIRAJOSHI -> L10n("Hirajoshi", "היראג'ושי")
        ScaleId.IN_SCALE -> L10n("Japanese In scale", "סולם אין יפני")
        ScaleId.PELOG_LIKE -> L10n("Pelog-like", "דמוי פלוג")
        ScaleId.WHOLE_TONE -> L10n("Whole tone", "טונים שלמים")
        ScaleId.AHAVA_RABA -> L10n("Ahava Raba (Freygish)", "אהבה רבה (פרייגיש)")
        ScaleId.MI_SHEBERACH -> L10n("Mi Sheberach", "מי שברך")
        ScaleId.ADONAI_MALACH -> L10n("Hashem Malach", "ה' מלך")
        ScaleId.MAGEN_AVOT -> L10n("Magen Avot", "מגן אבות")
        ScaleId.RAST -> L10n("Maqam Rast", "מקאם ראסט")
        ScaleId.SUZNAK -> L10n("Maqam Suznak", "מקאם סוזנאק")
        ScaleId.BAYATI -> L10n("Maqam Bayati", "מקאם ביאת")
        ScaleId.HUSAYNI -> L10n("Maqam Husayni", "מקאם חוסייני")
        ScaleId.SABA -> L10n("Maqam Saba", "מקאם סבא")
        ScaleId.HIJAZ -> L10n("Maqam Hijaz", "מקאם חיג'אז")
        ScaleId.HIJAZ_KAR -> L10n("Maqam Hijaz Kar", "מקאם חיג'אז כאר")
        ScaleId.NAHAWAND -> L10n("Maqam Nahawand", "מקאם נהוואנד")
        ScaleId.KURD -> L10n("Maqam Kurd", "מקאם כורד")
        ScaleId.AJAM -> L10n("Maqam Ajam", "מקאם עג'ם")
        ScaleId.SIKAH -> L10n("Maqam Sikah", "מקאם סיגה")
        ScaleId.HUZAM -> L10n("Maqam Huzam", "מקאם הוזאם")
        ScaleId.IRAQ -> L10n("Maqam Iraq", "מקאם עיראק")
        ScaleId.NIKRIZ -> L10n("Maqam Nikriz", "מקאם ניקריז")
    }

    fun rhythm(id: RhythmId): L10n = when (id) {
        RhythmId.NONE, RhythmId.NONE_3 -> L10n("No drums", "ללא תופים")
        RhythmId.RUBATO -> L10n("Free time", "מקצב חופשי")
        RhythmId.POP_STRAIGHT -> L10n("Pop", "פופ")
        RhythmId.POP_HALFTIME -> L10n("Half-time pop", "פופ בחצי קצב")
        RhythmId.SOFT_BACKBEAT -> L10n("Soft backbeat", "ביט רך")
        RhythmId.SHUFFLE -> L10n("Shuffle", "שאפל")
        RhythmId.SWING -> L10n("Swing", "סווינג")
        RhythmId.SWING_BALLAD -> L10n("Swing ballad", "בלדת סווינג")
        RhythmId.JAZZ_WALTZ -> L10n("Jazz waltz", "ואלס ג'אז")
        RhythmId.WALTZ -> L10n("Waltz", "ואלס")
        RhythmId.BOSSA -> L10n("Bossa nova", "בוסה נובה")
        RhythmId.SAMBA -> L10n("Samba", "סמבה")
        RhythmId.SON_CLAVE -> L10n("Son clave", "סון קובני")
        RhythmId.CHA_CHA -> L10n("Cha-cha", "צ'ה צ'ה")
        RhythmId.RUMBA_BOLERO -> L10n("Bolero", "בולרו")
        RhythmId.REGGAE_ONE_DROP -> L10n("Reggae one drop", "רגאיי")
        RhythmId.SKA -> L10n("Ska", "סקא")
        RhythmId.LOFI_SWUNG -> L10n("Lo-fi", "לו-פיי")
        RhythmId.HIPHOP_CHILL -> L10n("Chill hip-hop", "היפ הופ רגוע")
        RhythmId.TRIPHOP -> L10n("Trip-hop", "טריפ הופ")
        RhythmId.HOUSE -> L10n("House", "האוס")
        RhythmId.DEEP_HOUSE -> L10n("Deep house", "דיפ האוס")
        RhythmId.DOWNTEMPO -> L10n("Downtempo", "דאונטמפו")
        RhythmId.DISCO -> L10n("Disco", "דיסקו")
        RhythmId.SYNTHWAVE -> L10n("Synthwave", "סינת'וייב")
        RhythmId.BREAKBEAT_SOFT -> L10n("Soft breakbeat", "ברייקביט רך")
        RhythmId.FUNK -> L10n("Funk", "פאנק")
        RhythmId.SOUL -> L10n("Soul", "סול")
        RhythmId.MARCH -> L10n("March", "מרש")
        RhythmId.POLKA -> L10n("Polka", "פולקה")
        RhythmId.FOLK_STOMP -> L10n("Folk stomp", "פולק רוקע")
        RhythmId.TRAIN -> L10n("Train beat", "מקצב רכבת")
        RhythmId.JIG -> L10n("Jig", "ג'יג")
        RhythmId.REEL -> L10n("Reel", "ריל")
        RhythmId.SLOW_6_8 -> L10n("Slow 6/8", "שש שמיניות איטי")
        RhythmId.AFRO_6_8 -> L10n("African 12/8", "אפריקאי 12/8")
        RhythmId.AFROBEAT -> L10n("Afrobeat", "אפרוביט")
        RhythmId.TARANTELLA -> L10n("Tarantella", "טרנטלה")
        RhythmId.RUMBA_FLAMENCA -> L10n("Flamenco rumba", "רומבה פלמנקו")
        RhythmId.BULERIA -> L10n("Buleria", "בולריה")
        RhythmId.TANGO -> L10n("Tango", "טנגו")
        RhythmId.HASAPIKO -> L10n("Hasapiko", "חסאפיקו")
        RhythmId.SYRTOS -> L10n("Syrtos", "סירטוס")
        RhythmId.ZEIBEKIKO -> L10n("Zeibekiko", "זייבקיקו")
        RhythmId.KALAMATIANO -> L10n("Kalamatianos", "קלמטיאנוס")
        RhythmId.MAQSUM -> L10n("Maqsum", "מקסום")
        RhythmId.BALADI -> L10n("Baladi", "בלאדי")
        RhythmId.SAIDI -> L10n("Saidi", "סעידי")
        RhythmId.WAHDA -> L10n("Wahda", "וואחדה")
        RhythmId.MALFUF -> L10n("Malfuf", "מלפוף")
        RhythmId.AYOUB -> L10n("Ayoub", "איוב")
        RhythmId.KHALIJI -> L10n("Khaliji", "חליג'י")
        RhythmId.SAMAI_THAQIL -> L10n("Samai thaqil", "סמאעי ת'קיל")
        RhythmId.CHIFTETELLI -> L10n("Chiftetelli", "צ'יפטטלי")
        RhythmId.MASMOUDI -> L10n("Masmoudi", "מסמודי")
        RhythmId.KARSILAMA -> L10n("Karsilama", "קרשילמה")
        RhythmId.CURCUNA -> L10n("Curcuna", "ג'ורג'ונה")
        RhythmId.DABKE -> L10n("Dabke", "דבקה")
        RhythmId.FRAME_DRUM_SLOW -> L10n("Slow frame drum", "תוף מסגרת איטי")
        RhythmId.HASIDIC_DANCE -> L10n("Hasidic dance", "ריקוד חסידי")
        RhythmId.HORA -> L10n("Hora", "הורה")
        RhythmId.HASIDIC_WALTZ -> L10n("Hasidic waltz", "ואלס חסידי")
        RhythmId.NIGUN_WALK -> L10n("Nigun walk", "ניגון בהליכה")
        RhythmId.BULGAR -> L10n("Bulgar", "בולגר")
        RhythmId.KLEZMER_SHER -> L10n("Sher", "שר")
        RhythmId.YEMENITE_STEP -> L10n("Yemenite step", "צעד תימני")
        RhythmId.TAIKO_SLOW -> L10n("Slow taiko", "טאיקו איטי")
        RhythmId.INDIAN_KEHERWA -> L10n("Keherwa", "קהרווה")
        RhythmId.KIDS_BOUNCE -> L10n("Bouncy", "מקפץ")
        RhythmId.SLEIGH -> L10n("Sleigh ride", "מזחלת שלג")
    }
}
