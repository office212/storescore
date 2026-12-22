package com.storescore.engine.model

import kotlinx.serialization.Serializable

@Serializable
enum class StyleCategory(val title: L10n) {
    CAFE(L10n("Cafe and Restaurant", "קפה ומסעדה")),
    RETAIL(L10n("Retail and Fashion", "חנויות ואופנה")),
    SPA(L10n("Spa and Wellness", "ספא ורוגע")),
    HOTEL(L10n("Hotel and Lobby", "מלון ולובי")),
    OFFICE(L10n("Office and Focus", "משרד וריכוז")),
    KIDS(L10n("Kids and Family", "ילדים ומשפחה")),
    MIDDLE_EASTERN(L10n("Middle Eastern", "מזרחי")),
    HASIDIC(L10n("Hasidic and Jewish", "חסידי ויהודי")),
    MEDITERRANEAN(L10n("Mediterranean", "ים תיכוני")),
    JAZZ(L10n("Jazz", "ג'אז")),
    CLASSICAL(L10n("Classical", "קלאסי")),
    LOFI(L10n("Lo-fi", "לו-פיי")),
    ELECTRONIC(L10n("Electronic", "אלקטרוני")),
    ACOUSTIC(L10n("Acoustic", "אקוסטי")),
    WORLD(L10n("World", "מוזיקת עולם")),
    SEASONAL(L10n("Seasonal and Holiday", "עונות וחגים")),
}

/**
 * Pitch material in cents above the tonic. Quarter tones are real: Rast has 350 and 1050.
 * [descending] differs from [cents] where tradition says so. [dominant] is the scale-degree index of the
 * secondary centre (ghammaz in maqam, usually the fifth elsewhere).
 */
enum class ScaleId(val cents: IntArray, val dominant: Int, val maqam: Boolean = false, descending: IntArray? = null) {
    MAJOR(intArrayOf(0, 200, 400, 500, 700, 900, 1100), 4),
    MINOR(intArrayOf(0, 200, 300, 500, 700, 800, 1000), 4),
    HARMONIC_MINOR(intArrayOf(0, 200, 300, 500, 700, 800, 1100), 4),
    MELODIC_MINOR(intArrayOf(0, 200, 300, 500, 700, 900, 1100), 4, descending = intArrayOf(0, 200, 300, 500, 700, 800, 1000)),
    DORIAN(intArrayOf(0, 200, 300, 500, 700, 900, 1000), 4),
    PHRYGIAN(intArrayOf(0, 100, 300, 500, 700, 800, 1000), 4),
    LYDIAN(intArrayOf(0, 200, 400, 600, 700, 900, 1100), 4),
    MIXOLYDIAN(intArrayOf(0, 200, 400, 500, 700, 900, 1000), 4),
    MAJOR_PENTATONIC(intArrayOf(0, 200, 400, 700, 900), 3),
    MINOR_PENTATONIC(intArrayOf(0, 300, 500, 700, 1000), 3),
    BLUES(intArrayOf(0, 300, 500, 600, 700, 1000), 4),
    PHRYGIAN_DOMINANT(intArrayOf(0, 100, 400, 500, 700, 800, 1000), 3),
    DOUBLE_HARMONIC(intArrayOf(0, 100, 400, 500, 700, 800, 1100), 4),
    HIRAJOSHI(intArrayOf(0, 200, 300, 700, 800), 3),
    IN_SCALE(intArrayOf(0, 100, 500, 700, 800), 3),
    PELOG_LIKE(intArrayOf(0, 120, 270, 540, 670, 790, 950), 4),
    WHOLE_TONE(intArrayOf(0, 200, 400, 600, 800, 1000), 4),
    // Jewish modes
    AHAVA_RABA(intArrayOf(0, 100, 400, 500, 700, 800, 1000), 3),
    MI_SHEBERACH(intArrayOf(0, 200, 300, 600, 700, 900, 1000), 4),
    ADONAI_MALACH(intArrayOf(0, 200, 400, 500, 700, 900, 1000), 4),
    MAGEN_AVOT(intArrayOf(0, 200, 300, 500, 700, 800, 1000), 3),
    // Maqamat, common Egyptian/Levantine practice quantized to 24-EDO with small performed offsets left to the composer
    RAST(intArrayOf(0, 200, 350, 500, 700, 900, 1050), 4, true, intArrayOf(0, 200, 350, 500, 700, 900, 1000)),
    SUZNAK(intArrayOf(0, 200, 350, 500, 700, 800, 1100), 4, true),
    BAYATI(intArrayOf(0, 150, 300, 500, 700, 800, 1000), 3, true),
    HUSAYNI(intArrayOf(0, 150, 300, 500, 700, 850, 1000), 4, true, intArrayOf(0, 150, 300, 500, 700, 800, 1000)),
    SABA(intArrayOf(0, 150, 300, 400, 700, 800, 1000), 2, true),
    HIJAZ(intArrayOf(0, 100, 400, 500, 700, 850, 1000), 3, true, intArrayOf(0, 100, 400, 500, 700, 800, 1000)),
    HIJAZ_KAR(intArrayOf(0, 100, 400, 500, 700, 800, 1100), 4, true),
    NAHAWAND(intArrayOf(0, 200, 300, 500, 700, 800, 1100), 4, true, intArrayOf(0, 200, 300, 500, 700, 800, 1000)),
    KURD(intArrayOf(0, 100, 300, 500, 700, 800, 1000), 3, true),
    AJAM(intArrayOf(0, 200, 400, 500, 700, 900, 1100), 4, true),
    SIKAH(intArrayOf(0, 150, 350, 550, 700, 850, 1050), 2, true),
    HUZAM(intArrayOf(0, 150, 350, 450, 750, 850, 1050), 2, true),
    IRAQ(intArrayOf(0, 150, 350, 500, 650, 850, 1050), 2, true),
    NIKRIZ(intArrayOf(0, 200, 300, 600, 700, 900, 1000), 4, true),
    ;
    val descending: IntArray = descending ?: cents
}

/** Harmony families. In [MODAL_DRONE] and [MAQAM] the lead carries the music and "chords" are drones, fifths and heterophony, never Western triads on quarter tones. */
enum class HarmonyId {
    POP_DIATONIC, POP_MINOR, SOUL_7THS, JAZZ_FUNCTIONAL, JAZZ_MODAL, BLUES_12, BOSSA, LOFI_LOOP, CLASSICAL_FUNCTIONAL,
    BAROQUE_SEQUENCE, ROMANTIC, IMPRESSIONIST, AMBIENT_FLOAT, MINIMALIST, FOLK_SIMPLE, CELTIC, COUNTRY, ANDALUSIAN, GREEK, ITALIAN,
    HASIDIC_MINOR, HASIDIC_FREYGISH, HASIDIC_MAJOR, KLEZMER, MODAL_DRONE, MAQAM, HOUSE_VAMP, SYNTHWAVE, REGGAE, LATIN_MONTUNO, FUNK_VAMP, CINEMATIC, HOLIDAY, GOSPEL,
}

/** Rhythm families. Meter is given as beats per bar and the note value of the beat; a composer turns each into real patterns with fills and variation. */
enum class RhythmId(val beats: Int, val unit: Int) {
    NONE(4, 4), NONE_3(3, 4), RUBATO(4, 4), POP_STRAIGHT(4, 4), POP_HALFTIME(4, 4), SOFT_BACKBEAT(4, 4), SHUFFLE(4, 4), SWING(4, 4), SWING_BALLAD(4, 4),
    JAZZ_WALTZ(3, 4), WALTZ(3, 4), BOSSA(4, 4), SAMBA(4, 4), SON_CLAVE(4, 4), CHA_CHA(4, 4), RUMBA_BOLERO(4, 4), REGGAE_ONE_DROP(4, 4), SKA(4, 4),
    LOFI_SWUNG(4, 4), HIPHOP_CHILL(4, 4), TRIPHOP(4, 4), HOUSE(4, 4), DEEP_HOUSE(4, 4), DOWNTEMPO(4, 4), DISCO(4, 4), SYNTHWAVE(4, 4), BREAKBEAT_SOFT(4, 4),
    FUNK(4, 4), SOUL(4, 4), MARCH(4, 4), POLKA(2, 4), FOLK_STOMP(4, 4), TRAIN(4, 4), JIG(6, 8), REEL(4, 4), SLOW_6_8(6, 8), AFRO_6_8(12, 8), AFROBEAT(4, 4),
    TARANTELLA(6, 8), RUMBA_FLAMENCA(4, 4), BULERIA(12, 8), TANGO(4, 4), HASAPIKO(4, 4), SYRTOS(4, 4), ZEIBEKIKO(9, 4), KALAMATIANO(7, 8),
    MAQSUM(4, 4), BALADI(4, 4), SAIDI(4, 4), WAHDA(4, 4), MALFUF(2, 4), AYOUB(2, 4), KHALIJI(2, 4), SAMAI_THAQIL(10, 8), CHIFTETELLI(8, 4), MASMOUDI(8, 4), KARSILAMA(9, 8), CURCUNA(10, 8), DABKE(4, 4), FRAME_DRUM_SLOW(4, 4),
    HASIDIC_DANCE(2, 4), HORA(4, 4), HASIDIC_WALTZ(3, 4), NIGUN_WALK(4, 4), BULGAR(8, 8), KLEZMER_SHER(2, 4), YEMENITE_STEP(4, 4),
    TAIKO_SLOW(4, 4), INDIAN_KEHERWA(4, 4), KIDS_BOUNCE(4, 4), SLEIGH(4, 4),
}

enum class MelodyId { LYRICAL, SPARSE, RIFF, HOOK, BEBOP, BLUES_LICKS, ARPEGGIO_TUNE, CLASSICAL_PERIOD, BAROQUE_SPIN, MINIMAL_CELLS, ORNAMENTED, TAQSIM, NIGUN, KLEZMER, FOLK_DANCE, CHANT, PLAYFUL, CALL_RESPONSE, AMBIENT_TONES }

enum class AccompId { NONE, SUSTAINED, BLOCK_SOFT, BLOCK_RHYTHMIC, ARP_UP, ARP_WAVE, ALBERTI, BROKEN_TENTHS, STRUM_FOLK, STRUM_POP, FINGERPICK, JAZZ_COMP, STRIDE, BOSSA_GUITAR, SKANK, MONTUNO, FUNK_STABS, OOM_PAH, HOUSE_STABS, RASGUEADO, OSTINATO, HETEROPHONY, DRONE, TREMOLO_BED, MUSIC_BOX_FIGURE }

enum class BassId { NONE, ROOTS_LONG, ROOT_FIFTH, WALKING, BOSSA, TUMBAO, POP_EIGHTHS, SYNCOPATED, OCTAVES, HOUSE_OFFBEAT, REGGAE, FUNK, PEDAL, OOM, SUB_SPARSE, EASTERN_OSTINATO, ARCO_LINE, BAROQUE_WALK }

enum class FormId { SONG_AABA, VERSE_CHORUS, STROPHIC_VARIATIONS, TERNARY, RONDO, THROUGH_COMPOSED, JAZZ_HEAD_SOLOS, NIGUN_PARTS, TAQSIM_THEN_TUNE, GROOVE_LAYERS, AMBIENT_ARC }

enum class EnergyCurve { STEADY, GENTLE_ARCH, SLOW_BUILD, WAVES, DESCENDING, SPARSE_TO_FULL }

/** A full musical recipe. A composer must honour every field; two specs that differ must sound different. */
data class StyleSpec(
    val id: String,
    val category: StyleCategory,
    val name: L10n,
    val description: L10n,
    val scale: ScaleId,
    val harmony: HarmonyId,
    val rhythm: RhythmId,
    /** Quarter notes per minute in every meter, so an eighth lasts 30/bpm seconds in 6/8, 7/8 or 10/8 too. */
    val bpmLow: Int,
    val bpmHigh: Int,
    /** 0 straight .. 1 full triplet swing */
    val swing: Float,
    val melody: MelodyId,
    val accomp: AccompId,
    val bass: BassId,
    val form: FormId,
    val curve: EnergyCurve,
    /** 0 very calm .. 1 lively */
    val energy: Float,
    /** Note density of the lead, 0..1 */
    val density: Float,
    /** Ornamentation 0..1 */
    val ornament: Float,
    /** Harmonic colour: 0 plain triads .. 1 rich extensions and reharmonization */
    val color: Float,
    /** Reverb and ambience 0..1 */
    val space: Float,
    /** Default instrument per role; a role missing here is not played. */
    val instruments: Map<Role, String>,
    /** Preferred tonic pitch classes (0=C); empty means any that suits the lead's range. */
    val tonics: List<Int> = emptyList(),
    val tags: List<String> = emptyList(),
)

interface StyleCatalog {
    val all: List<StyleSpec>
    fun get(id: String): StyleSpec
    fun find(id: String): StyleSpec?
}
