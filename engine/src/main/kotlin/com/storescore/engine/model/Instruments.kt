package com.storescore.engine.model

enum class InstrumentCategory(val title: L10n) {
    PIANO_KEYS(L10n("Piano and Keys", "פסנתר וקלידים")),
    STRINGS(L10n("Strings", "כלי קשת")),
    EASTERN_STRINGS(L10n("Eastern Strings", "מיתרים מזרחיים")),
    WINDS(L10n("Winds", "כלי נשיפה מעץ")),
    BRASS(L10n("Brass", "כלי נשיפה ממתכת")),
    GUITAR_PLUCKED(L10n("Guitar and Plucked", "גיטרות וכלי פריטה")),
    BASS(L10n("Bass", "בס")),
    DRUMS(L10n("Drums and Percussion", "תופים וכלי הקשה")),
    EASTERN_PERCUSSION(L10n("Eastern Percussion", "כלי הקשה מזרחיים")),
    SYNTH_PADS(L10n("Synth and Pads", "סינתיסייזרים ופדים")),
    CHOIR(L10n("Choir and Voice-like", "מקהלה וצלילי קול")),
    BELLS_MALLETS(L10n("Bells and Mallets", "פעמונים ומקושיות")),
    WORLD(L10n("World", "כלי עולם")),
}

/**
 * Metadata only; the sound itself lives in the synth package.
 * [low]..[high] is the musically good MIDI range. [kit] instruments play [DrumSound]s instead of pitches.
 */
data class InstrumentInfo(
    val id: String,
    val category: InstrumentCategory,
    val name: L10n,
    val low: Int,
    val high: Int,
    val sustained: Boolean,
    val kit: Boolean = false,
    /** How the sound is made, in one honest line. Goes to docs/SOUNDS.md. */
    val source: String,
)

interface InstrumentBank {
    val all: List<InstrumentInfo>
    fun info(id: String): InstrumentInfo
    fun has(id: String): Boolean
}

/**
 * Sounds a kit can play. A NoteEvent for a kit instrument carries the ordinal in [NoteEvent.pitch].
 * Every kit must answer every sound (mapping to its closest relative), so any rhythm works with any kit.
 */
enum class DrumSound {
    KICK, KICK_SOFT, SNARE, SNARE_GHOST, RIM, CLAP, BRUSH_TAP, BRUSH_SWEEP,
    HAT_CLOSED, HAT_OPEN, HAT_PEDAL, RIDE, RIDE_BELL, CRASH, TOM_LOW, TOM_MID, TOM_HIGH,
    SHAKER, TAMBOURINE, COWBELL, CLAVE, WOODBLOCK, TRIANGLE, CONGA_LOW, CONGA_HIGH, CONGA_SLAP,
    BONGO_LOW, BONGO_HIGH, GUIRO, CAJON_BASS, CAJON_SLAP, SLEIGH_BELLS,
    /** Darbuka and frame drum vocabulary: low centre stroke, sharp rim stroke, weak-hand rim, slap, finger roll, jingle. */
    DUM, TEK, KA, SAK, ROLL, RIQ_JINGLE, DAF_DUM, DAF_RING, BENDIR_DUM, BENDIR_TAK, SAGAT, DAVUL_DUM, DAVUL_TEK,
}

/** Ids every bank must provide; styles and the composer may rely on these without looking. The bank adds hundreds more. */
object Core {
    // Piano and keys
    const val GRAND_PIANO = "grand_piano"; const val FELT_PIANO = "felt_piano"; const val UPRIGHT_PIANO = "upright_piano"
    const val RHODES = "rhodes"; const val WURLI = "wurli"; const val HARPSICHORD = "harpsichord"; const val ORGAN_JAZZ = "organ_jazz"
    const val ORGAN_CHURCH = "organ_church"; const val ACCORDION = "accordion"; const val CELESTA = "celesta"; const val CLAVINET = "clavinet"
    // Strings
    const val VIOLIN = "violin"; const val VIOLA = "viola"; const val CELLO = "cello"; const val STRING_ENSEMBLE = "string_ensemble"
    const val STRINGS_PIZZ = "strings_pizz"; const val HARP = "harp"
    // Eastern strings
    const val OUD = "oud"; const val QANUN = "qanun"; const val EASTERN_VIOLIN = "eastern_violin"; const val BUZUQ = "buzuq"
    const val SAZ = "saz"; const val SANTUR = "santur"; const val KEMENCHE = "kemenche"; const val EASTERN_STRINGS = "eastern_strings"
    // Winds
    const val FLUTE = "flute"; const val CLARINET = "clarinet"; const val KLEZMER_CLARINET = "klezmer_clarinet"; const val OBOE = "oboe"
    const val BASSOON = "bassoon"; const val NEY = "ney"; const val SOPRANO_SAX = "soprano_sax"; const val TENOR_SAX = "tenor_sax"
    const val ALTO_SAX = "alto_sax"; const val RECORDER = "recorder"; const val WHISTLE = "whistle"
    // Brass
    const val TRUMPET = "trumpet"; const val TRUMPET_MUTED = "trumpet_muted"; const val FLUGELHORN = "flugelhorn"
    const val FRENCH_HORN = "french_horn"; const val TROMBONE = "trombone"; const val BRASS_SECTION = "brass_section"
    // Guitar and plucked
    const val NYLON_GUITAR = "nylon_guitar"; const val STEEL_GUITAR = "steel_guitar"; const val JAZZ_GUITAR = "jazz_guitar"
    const val CLEAN_ELECTRIC = "clean_electric"; const val MANDOLIN = "mandolin"; const val BANJO = "banjo"; const val UKULELE = "ukulele"
    const val BOUZOUKI = "bouzouki"
    // Bass
    const val UPRIGHT_BASS = "upright_bass"; const val FINGER_BASS = "finger_bass"; const val FRETLESS_BASS = "fretless_bass"
    const val SYNTH_BASS = "synth_bass"; const val SUB_BASS = "sub_bass"; const val ACOUSTIC_BASS = "acoustic_bass"; const val TUBA = "tuba"
    // Kits
    const val KIT_ACOUSTIC = "kit_acoustic"; const val KIT_BRUSH = "kit_brush"; const val KIT_LOFI = "kit_lofi"; const val KIT_ELECTRONIC = "kit_electronic"
    const val KIT_HOUSE = "kit_house"; const val KIT_LATIN = "kit_latin"; const val KIT_CAJON = "kit_cajon"; const val KIT_SOFT_PERC = "kit_soft_perc"
    const val KIT_DARBUKA = "kit_darbuka"; const val KIT_FRAME_DRUMS = "kit_frame_drums"; const val KIT_RIQ = "kit_riq"; const val KIT_DAVUL = "kit_davul"
    // Synth and pads
    const val WARM_PAD = "warm_pad"; const val GLASS_PAD = "glass_pad"; const val AIR_PAD = "air_pad"; const val ANALOG_PAD = "analog_pad"
    const val SYNTH_PLUCK = "synth_pluck"; const val SYNTH_LEAD = "synth_lead"; const val SOFT_LEAD = "soft_lead"; const val DRONE = "drone"
    // Choir
    const val CHOIR_AH = "choir_ah"; const val CHOIR_OO = "choir_oo"; const val MENS_CHOIR = "mens_choir"; const val VOICE_LEAD = "voice_lead"
    // Bells and mallets
    const val VIBRAPHONE = "vibraphone"; const val MARIMBA = "marimba"; const val GLOCKENSPIEL = "glockenspiel"; const val MUSIC_BOX = "music_box"
    const val KALIMBA = "kalimba"; const val TUBULAR_BELLS = "tubular_bells"; const val XYLOPHONE = "xylophone"; const val SINGING_BOWL = "singing_bowl"
    // World
    const val KOTO = "koto"; const val SITAR = "sitar"; const val SHAKUHACHI = "shakuhachi"; const val PAN_FLUTE = "pan_flute"
    const val STEEL_PAN = "steel_pan"; const val DUDUK = "duduk"; const val KORA = "kora"; const val HANDPAN = "handpan"; const val ERHU = "erhu"
    // Recorded instruments that styles use where the ones above are only computer-made.
    const val ALTO_FLUTE = "alto_flute"; const val OCARINA = "ocarina"; const val CELTIC_HARP = "celtic_harp"; const val VIBRAPHONE_BOWED = "vibraphone_bowed"

    val ids: List<String> = listOf(
        GRAND_PIANO, FELT_PIANO, UPRIGHT_PIANO, RHODES, WURLI, HARPSICHORD, ORGAN_JAZZ, ORGAN_CHURCH, ACCORDION, CELESTA, CLAVINET,
        VIOLIN, VIOLA, CELLO, STRING_ENSEMBLE, STRINGS_PIZZ, HARP, OUD, QANUN, EASTERN_VIOLIN, BUZUQ, SAZ, SANTUR, KEMENCHE, EASTERN_STRINGS,
        FLUTE, CLARINET, KLEZMER_CLARINET, OBOE, BASSOON, NEY, SOPRANO_SAX, TENOR_SAX, ALTO_SAX, RECORDER, WHISTLE,
        TRUMPET, TRUMPET_MUTED, FLUGELHORN, FRENCH_HORN, TROMBONE, BRASS_SECTION,
        NYLON_GUITAR, STEEL_GUITAR, JAZZ_GUITAR, CLEAN_ELECTRIC, MANDOLIN, BANJO, UKULELE, BOUZOUKI,
        UPRIGHT_BASS, FINGER_BASS, FRETLESS_BASS, SYNTH_BASS, SUB_BASS, ACOUSTIC_BASS, TUBA,
        KIT_ACOUSTIC, KIT_BRUSH, KIT_LOFI, KIT_ELECTRONIC, KIT_HOUSE, KIT_LATIN, KIT_CAJON, KIT_SOFT_PERC, KIT_DARBUKA, KIT_FRAME_DRUMS, KIT_RIQ, KIT_DAVUL,
        WARM_PAD, GLASS_PAD, AIR_PAD, ANALOG_PAD, SYNTH_PLUCK, SYNTH_LEAD, SOFT_LEAD, DRONE,
        CHOIR_AH, CHOIR_OO, MENS_CHOIR, VOICE_LEAD,
        VIBRAPHONE, MARIMBA, GLOCKENSPIEL, MUSIC_BOX, KALIMBA, TUBULAR_BELLS, XYLOPHONE, SINGING_BOWL,
        KOTO, SITAR, SHAKUHACHI, PAN_FLUTE, STEEL_PAN, DUDUK, KORA, HANDPAN, ERHU,
        ALTO_FLUTE, OCARINA, CELTIC_HARP, VIBRAPHONE_BOWED,
    )
}
