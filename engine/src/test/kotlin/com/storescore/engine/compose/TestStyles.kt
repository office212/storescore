package com.storescore.engine.compose

import com.storescore.engine.model.*

/** Hand-written recipes standing in for the real catalog, plus helpers shared by the composer tests. */
internal object TestStyles {
    fun style(
        id: String, cat: StyleCategory, scale: ScaleId, h: HarmonyId, r: RhythmId, bpm: IntRange, m: MelodyId, a: AccompId, b: BassId, f: FormId,
        ins: Map<Role, String>, swing: Double = 0.0, curve: EnergyCurve = EnergyCurve.GENTLE_ARCH, energy: Double = 0.4, density: Double = 0.45, orn: Double = 0.2, color: Double = 0.4, space: Double = 0.4, tonics: List<Int> = emptyList(),
    ) = StyleSpec(id, cat, L10n(id, id), L10n("", ""), scale, h, r, bpm.first, bpm.last, swing.toFloat(), m, a, b, f, curve, energy.toFloat(), density.toFloat(), orn.toFloat(), color.toFloat(), space.toFloat(), ins, tonics)

    private val band = mapOf(Role.LEAD to Core.FLUTE, Role.CHORDS to Core.NYLON_GUITAR, Role.BASS to Core.UPRIGHT_BASS, Role.DRUMS to Core.KIT_BRUSH, Role.PAD to Core.WARM_PAD)
    private val eastern = mapOf(Role.LEAD to Core.OUD, Role.COUNTER to Core.QANUN, Role.PAD to Core.EASTERN_STRINGS, Role.BASS to Core.ACOUSTIC_BASS, Role.DRUMS to Core.KIT_DARBUKA, Role.PERC to Core.KIT_RIQ)
    private val simcha = mapOf(Role.LEAD to Core.KLEZMER_CLARINET, Role.COUNTER to Core.VIOLIN, Role.CHORDS to Core.ACCORDION, Role.BASS to Core.FINGER_BASS, Role.DRUMS to Core.KIT_ACOUSTIC)

    val all: List<StyleSpec> = listOf(
        style("bossa", StyleCategory.CAFE, ScaleId.MAJOR, HarmonyId.BOSSA, RhythmId.BOSSA, 118..134, MelodyId.LYRICAL, AccompId.BOSSA_GUITAR, BassId.BOSSA, FormId.SONG_AABA, band, color = 0.6),
        style("jazzballad", StyleCategory.JAZZ, ScaleId.MAJOR, HarmonyId.JAZZ_FUNCTIONAL, RhythmId.SWING_BALLAD, 60..72, MelodyId.LYRICAL, AccompId.JAZZ_COMP, BassId.WALKING, FormId.SONG_AABA, mapOf(Role.LEAD to Core.TENOR_SAX, Role.CHORDS to Core.GRAND_PIANO, Role.BASS to Core.UPRIGHT_BASS, Role.DRUMS to Core.KIT_BRUSH), 0.7, color = 0.7),
        style("bebop", StyleCategory.JAZZ, ScaleId.MAJOR, HarmonyId.JAZZ_FUNCTIONAL, RhythmId.SWING, 130..160, MelodyId.BEBOP, AccompId.JAZZ_COMP, BassId.WALKING, FormId.JAZZ_HEAD_SOLOS, mapOf(Role.LEAD to Core.ALTO_SAX, Role.COUNTER to Core.TRUMPET_MUTED, Role.CHORDS to Core.UPRIGHT_PIANO, Role.BASS to Core.UPRIGHT_BASS, Role.DRUMS to Core.KIT_ACOUSTIC), 0.7, density = 0.6, color = 0.8, energy = 0.6),
        style("blues", StyleCategory.JAZZ, ScaleId.BLUES, HarmonyId.BLUES_12, RhythmId.SHUFFLE, 84..104, MelodyId.BLUES_LICKS, AccompId.BLOCK_RHYTHMIC, BassId.WALKING, FormId.JAZZ_HEAD_SOLOS, mapOf(Role.LEAD to Core.CLEAN_ELECTRIC, Role.CHORDS to Core.ORGAN_JAZZ, Role.BASS to Core.FINGER_BASS, Role.DRUMS to Core.KIT_ACOUSTIC), 0.8),
        style("lofi", StyleCategory.LOFI, ScaleId.MINOR, HarmonyId.LOFI_LOOP, RhythmId.LOFI_SWUNG, 72..84, MelodyId.SPARSE, AccompId.BLOCK_SOFT, BassId.SUB_SPARSE, FormId.GROOVE_LAYERS, mapOf(Role.LEAD to Core.VIBRAPHONE, Role.CHORDS to Core.RHODES, Role.PAD to Core.AIR_PAD, Role.BASS to Core.SUB_BASS, Role.DRUMS to Core.KIT_LOFI), 0.4, curve = EnergyCurve.STEADY, color = 0.6),
        style("baroque", StyleCategory.CLASSICAL, ScaleId.HARMONIC_MINOR, HarmonyId.BAROQUE_SEQUENCE, RhythmId.NONE, 76..92, MelodyId.BAROQUE_SPIN, AccompId.BLOCK_SOFT, BassId.BAROQUE_WALK, FormId.RONDO, mapOf(Role.LEAD to Core.VIOLIN, Role.COUNTER to Core.OBOE, Role.CHORDS to Core.HARPSICHORD, Role.BASS to Core.CELLO), density = 0.6, orn = 0.4),
        style("romantic", StyleCategory.CLASSICAL, ScaleId.MAJOR, HarmonyId.ROMANTIC, RhythmId.RUBATO, 62..76, MelodyId.LYRICAL, AccompId.BROKEN_TENTHS, BassId.NONE, FormId.TERNARY, mapOf(Role.LEAD to Core.GRAND_PIANO, Role.CHORDS to Core.GRAND_PIANO), color = 0.5),
        style("classical", StyleCategory.CLASSICAL, ScaleId.MAJOR, HarmonyId.CLASSICAL_FUNCTIONAL, RhythmId.NONE, 104..120, MelodyId.CLASSICAL_PERIOD, AccompId.ALBERTI, BassId.ARCO_LINE, FormId.RONDO, mapOf(Role.LEAD to Core.VIOLIN, Role.COUNTER to Core.FLUTE, Role.CHORDS to Core.GRAND_PIANO, Role.BASS to Core.CELLO)),
        style("spa", StyleCategory.SPA, ScaleId.LYDIAN, HarmonyId.AMBIENT_FLOAT, RhythmId.NONE, 56..64, MelodyId.AMBIENT_TONES, AccompId.SUSTAINED, BassId.PEDAL, FormId.AMBIENT_ARC, mapOf(Role.LEAD to Core.SINGING_BOWL, Role.CHORDS to Core.GLASS_PAD, Role.PAD to Core.WARM_PAD, Role.ARP to Core.HARP, Role.BASS to Core.DRONE), density = 0.3, energy = 0.1, space = 0.9),
        style("bayati", StyleCategory.MIDDLE_EASTERN, ScaleId.BAYATI, HarmonyId.MAQAM, RhythmId.MAQSUM, 92..108, MelodyId.ORNAMENTED, AccompId.HETEROPHONY, BassId.EASTERN_OSTINATO, FormId.TAQSIM_THEN_TUNE, eastern, orn = 0.6),
        style("rastsamai", StyleCategory.MIDDLE_EASTERN, ScaleId.RAST, HarmonyId.MAQAM, RhythmId.SAMAI_THAQIL, 72..88, MelodyId.ORNAMENTED, AccompId.HETEROPHONY, BassId.EASTERN_OSTINATO, FormId.RONDO, eastern + (Role.LEAD to Core.NEY), orn = 0.5),
        style("hijaz", StyleCategory.MIDDLE_EASTERN, ScaleId.HIJAZ, HarmonyId.MAQAM, RhythmId.AYOUB, 84..100, MelodyId.CALL_RESPONSE, AccompId.DRONE, BassId.EASTERN_OSTINATO, FormId.SONG_AABA, eastern + (Role.LEAD to Core.EASTERN_VIOLIN), orn = 0.5),
        style("sikahtaqsim", StyleCategory.MIDDLE_EASTERN, ScaleId.SIKAH, HarmonyId.MAQAM, RhythmId.WAHDA, 70..84, MelodyId.TAQSIM, AccompId.DRONE, BassId.PEDAL, FormId.TAQSIM_THEN_TUNE, eastern, orn = 0.5),
        style("hasidicdance", StyleCategory.HASIDIC, ScaleId.MINOR, HarmonyId.HASIDIC_MINOR, RhythmId.HASIDIC_DANCE, 126..142, MelodyId.NIGUN, AccompId.OOM_PAH, BassId.OOM, FormId.NIGUN_PARTS, simcha, energy = 0.85, density = 0.6),
        style("nigunslow", StyleCategory.HASIDIC, ScaleId.AHAVA_RABA, HarmonyId.HASIDIC_FREYGISH, RhythmId.NIGUN_WALK, 66..78, MelodyId.NIGUN, AccompId.SUSTAINED, BassId.ROOT_FIFTH, FormId.NIGUN_PARTS, simcha + (Role.LEAD to Core.VIOLIN) + (Role.COUNTER to Core.MENS_CHOIR), orn = 0.6),
        style("bulgar", StyleCategory.HASIDIC, ScaleId.MI_SHEBERACH, HarmonyId.KLEZMER, RhythmId.BULGAR, 130..150, MelodyId.KLEZMER, AccompId.BLOCK_RHYTHMIC, BassId.SYNCOPATED, FormId.NIGUN_PARTS, simcha, energy = 0.8, density = 0.6, orn = 0.6),
        style("celtic", StyleCategory.WORLD, ScaleId.DORIAN, HarmonyId.CELTIC, RhythmId.JIG, 150..171, MelodyId.FOLK_DANCE, AccompId.STRUM_FOLK, BassId.ROOTS_LONG, FormId.NIGUN_PARTS, mapOf(Role.LEAD to Core.WHISTLE, Role.COUNTER to Core.VIOLIN, Role.CHORDS to Core.STEEL_GUITAR, Role.BASS to Core.ACOUSTIC_BASS, Role.DRUMS to Core.KIT_FRAME_DRUMS), orn = 0.5, density = 0.6, energy = 0.6),
        style("flamenco", StyleCategory.MEDITERRANEAN, ScaleId.PHRYGIAN_DOMINANT, HarmonyId.ANDALUSIAN, RhythmId.BULERIA, 120..150, MelodyId.ORNAMENTED, AccompId.RASGUEADO, BassId.ROOTS_LONG, FormId.THROUGH_COMPOSED, mapOf(Role.LEAD to Core.NYLON_GUITAR, Role.CHORDS to Core.NYLON_GUITAR, Role.PERC to Core.KIT_CAJON), orn = 0.5, density = 0.6, energy = 0.6),
        style("house", StyleCategory.ELECTRONIC, ScaleId.MINOR, HarmonyId.HOUSE_VAMP, RhythmId.HOUSE, 118..124, MelodyId.RIFF, AccompId.HOUSE_STABS, BassId.HOUSE_OFFBEAT, FormId.GROOVE_LAYERS, mapOf(Role.LEAD to Core.SYNTH_PLUCK, Role.CHORDS to Core.RHODES, Role.PAD to Core.ANALOG_PAD, Role.BASS to Core.SYNTH_BASS, Role.DRUMS to Core.KIT_HOUSE, Role.PERC to Core.KIT_LATIN), curve = EnergyCurve.SPARSE_TO_FULL, energy = 0.7),
        style("kids", StyleCategory.KIDS, ScaleId.MAJOR, HarmonyId.FOLK_SIMPLE, RhythmId.KIDS_BOUNCE, 104..120, MelodyId.PLAYFUL, AccompId.OOM_PAH, BassId.OOM, FormId.RONDO, mapOf(Role.LEAD to Core.XYLOPHONE, Role.COUNTER to Core.CLARINET, Role.CHORDS to Core.UKULELE, Role.BASS to Core.TUBA, Role.DRUMS to Core.KIT_SOFT_PERC), energy = 0.6),
        style("seasonal", StyleCategory.SEASONAL, ScaleId.MAJOR, HarmonyId.HOLIDAY, RhythmId.SLEIGH, 104..120, MelodyId.LYRICAL, AccompId.MUSIC_BOX_FIGURE, BassId.ROOT_FIFTH, FormId.VERSE_CHORUS, mapOf(Role.LEAD to Core.CELESTA, Role.COUNTER to Core.FRENCH_HORN, Role.ARP to Core.MUSIC_BOX, Role.CHORDS to Core.STRING_ENSEMBLE, Role.BASS to Core.UPRIGHT_BASS, Role.DRUMS to Core.KIT_SOFT_PERC), color = 0.6),
        style("minimal", StyleCategory.OFFICE, ScaleId.DORIAN, HarmonyId.MINIMALIST, RhythmId.NONE, 96..112, MelodyId.MINIMAL_CELLS, AccompId.OSTINATO, BassId.ROOTS_LONG, FormId.GROOVE_LAYERS, mapOf(Role.LEAD to Core.MARIMBA, Role.ARP to Core.FELT_PIANO, Role.PAD to Core.STRING_ENSEMBLE, Role.BASS to Core.CELLO)),
        style("arptune", StyleCategory.OFFICE, ScaleId.MAJOR, HarmonyId.POP_DIATONIC, RhythmId.NONE_3, 84..96, MelodyId.ARPEGGIO_TUNE, AccompId.ARP_WAVE, BassId.NONE, FormId.STROPHIC_VARIATIONS, mapOf(Role.LEAD to Core.FELT_PIANO, Role.PAD to Core.STRING_ENSEMBLE)),
        style("salsa", StyleCategory.CAFE, ScaleId.MINOR, HarmonyId.LATIN_MONTUNO, RhythmId.SON_CLAVE, 88..100, MelodyId.HOOK, AccompId.MONTUNO, BassId.TUMBAO, FormId.VERSE_CHORUS, mapOf(Role.LEAD to Core.TRUMPET_MUTED, Role.CHORDS to Core.GRAND_PIANO, Role.BASS to Core.UPRIGHT_BASS, Role.DRUMS to Core.KIT_LATIN), energy = 0.6),
        style("japan", StyleCategory.SPA, ScaleId.HIRAJOSHI, HarmonyId.MODAL_DRONE, RhythmId.FRAME_DRUM_SLOW, 56..66, MelodyId.SPARSE, AccompId.DRONE, BassId.PEDAL, FormId.THROUGH_COMPOSED, mapOf(Role.LEAD to Core.SHAKUHACHI, Role.CHORDS to Core.KOTO, Role.PAD to Core.AIR_PAD), space = 0.8),
        style("soul", StyleCategory.RETAIL, ScaleId.MAJOR, HarmonyId.SOUL_7THS, RhythmId.SOUL, 80..94, MelodyId.HOOK, AccompId.FUNK_STABS, BassId.SYNCOPATED, FormId.VERSE_CHORUS, mapOf(Role.LEAD to Core.SOPRANO_SAX, Role.CHORDS to Core.WURLI, Role.BASS to Core.FINGER_BASS, Role.DRUMS to Core.KIT_ACOUSTIC, Role.PAD to Core.STRING_ENSEMBLE), 0.25, energy = 0.55),
    )

    fun get(id: String) = all.first { it.id == id }
    fun compose(s: StyleSpec, seed: Long = 1, sec: Int = 180): Piece = ProceduralComposer.compose(s, PieceRequest(s.id, seed, sec))

    /** The composer of the common forms leaves some styles to a [Tradition], which plans in its own way. Tests that read an [Outline] pass over those. */
    fun hasOutline(s: StyleSpec) = compose(s, 1, 15) is ComposedPiece
    fun outlined(s: StyleSpec, seed: Long = 1, sec: Int = 180): ComposedPiece = compose(s, seed, sec) as ComposedPiece

    /** Seconds for which a note carries the room, by the rules of [Continuity], from the event alone. */
    fun audible(s: StyleSpec, e: NoteEvent): Double {
        if (e.role == Role.PERC) return 0.0
        if (e.role == Role.DRUMS) return if (s.energy <= 0.5f && e.pitch.toInt() in listOf(DrumSound.HAT_CLOSED, DrumSound.SNARE_GHOST, DrumSound.TAMBOURINE).map { it.ordinal } || e.velocity <= 0.28f) 0.0 else 0.16
        val held = e.frames.toDouble() / SAMPLE_RATE * (if (e.articulation == Articulation.STACCATO) 0.55 else 1.0)
        return if (e.articulation == Articulation.TREMOLO) held else minOf(held + 0.05, Ring.of(s.instruments.getValue(e.role), e.pitch.toDouble()) * (0.65 + 0.8 * e.velocity).coerceAtMost(1.15))
    }
    fun pitched(e: NoteEvent) = e.role != Role.DRUMS && e.role != Role.PERC
}
