package com.storescore.engine.compose.western

import com.storescore.engine.compose.Balance
import com.storescore.engine.model.*
import kotlin.math.log10
import kotlin.math.pow

/**
 * Puts the tune the same small step in front of its company in every style. How loud an accompaniment is depends far more on what is written for it
 * and on how many play than on the instrument with the tune, so the level of every part is foreseen from its pattern and all of them move together.
 * The numbers are loudness at zero gain, measured on each part alone (BalanceTool `levels` and `check`); measure again when patterns or sounds change much.
 */
internal object Mix {
    /** Tune over accompaniment in LU, middle of the piece. */
    private const val FRONT = 4.6
    /** The sum of the parts at their loudest overstates what sounds under the tune at any one moment. */
    private const val OVERLAP = 1.2

    fun parts(style: StyleSpec): List<PartSpec> {
        val base = Balance.parts(style)
        val lead = base.firstOrNull { it.role == Role.LEAD } ?: return base
        val rest = base.filter { it.role != Role.LEAD && it.role != Role.COUNTER }; if (rest.isEmpty()) return base
        val tune = tunes.of(style.melody.name) + leadOwn.of(lead.instrumentId) + lead.gainDb
        val sum = 10 * log10(rest.sumOf { 10.0.pow((level(style, it) + it.gainDb) / 10) })
        // A style keeps some of its own character: a drummer may be nearer in a dance than in a ballad.
        val shift = ((tune - sum + OVERLAP - FRONT) * 0.9).coerceIn(-6.0, 4.5).toFloat()
        // The answering voice is a soloist too, so it follows only halfway.
        return base.map { if (it.role == Role.LEAD) it else it.copy(gainDb = it.gainDb + if (it.role == Role.COUNTER) shift * 0.5f else shift) }
    }

    private fun level(s: StyleSpec, p: PartSpec): Double = when (p.role) {
        Role.BASS -> basses.of(s.bass.name) + bassOwn.of(p.instrumentId)
        Role.DRUMS -> drums.of(s.rhythm.name) + if (p.instrumentId == "kit_brush") sweeps.of(s.rhythm.name) else 0.0
        Role.PERC -> percussion.of(s.rhythm.name)
        Role.PAD -> pads.of(p.instrumentId)
        else -> chords.of(s.accomp.name) + chordsOwn.of(p.instrumentId)
    }

    private class Levels(val map: Map<String, Double>, val other: Double) { fun of(k: String) = map[k] ?: other }
    private fun table(s: String, other: Double) = Levels(s.split(" ").chunked(2).associate { it[0] to it[1].toDouble() }, other)

    private val tunes = table("AMBIENT_TONES -25.9 ARPEGGIO_TUNE -26.8 BAROQUE_SPIN -25.9 BEBOP -26.7 BLUES_LICKS -26.8 CALL_RESPONSE -26.6 CHANT -25.2 CLASSICAL_PERIOD -26.7 " +
        "FOLK_DANCE -25.5 HOOK -26.6 LYRICAL -26.7 MINIMAL_CELLS -26.5 NIGUN -26.1 ORNAMENTED -26.4 PLAYFUL -27.0 RIFF -26.2 SPARSE -26.8 TAQSIM -26.1", -26.5)
    private val chords = table("ALBERTI -29.4 ARP_UP -29.0 ARP_WAVE -29.3 BLOCK_RHYTHMIC -27.3 BLOCK_SOFT -30.2 BOSSA_GUITAR -27.0 BROKEN_TENTHS -30.3 DRONE -30.6 FINGERPICK -29.5 " +
        "FUNK_STABS -29.5 HETEROPHONY -31.1 HOUSE_STABS -27.8 JAZZ_COMP -29.0 MONTUNO -26.9 MUSIC_BOX_FIGURE -30.1 OOM_PAH -30.6 OSTINATO -29.4 " +
        "RASGUEADO -25.7 SKANK -30.0 STRIDE -28.9 STRUM_FOLK -25.5 STRUM_POP -25.9 SUSTAINED -29.2 TREMOLO_BED -29.2", -28.9)
    private val basses = table("ARCO_LINE -27.7 BAROQUE_WALK -28.9 BOSSA -28.5 FUNK -28.7 HOUSE_OFFBEAT -29.6 OCTAVES -28.2 OOM -29.0 PEDAL -31.7 POP_EIGHTHS -28.2 REGGAE -28.6 " +
        "ROOTS_LONG -30.2 ROOT_FIFTH -29.7 SUB_SPARSE -28.9 SYNCOPATED -28.6 TUMBAO -28.9 WALKING -28.6", -29.4)
    private val drums = table("AFROBEAT -26.3 AFRO_6_8 -27.8 BOSSA -29.5 BREAKBEAT_SOFT -25.3 CHA_CHA -27.5 DEEP_HOUSE -25.5 DISCO -24.6 DOWNTEMPO -27.4 FUNK -25.6 " +
        "HASIDIC_WALTZ -28.8 HIPHOP_CHILL -25.5 HOUSE -23.8 JAZZ_WALTZ -30.3 KLEZMER_SHER -27.5 LOFI_SWUNG -27.6 MARCH -28.4 POLKA -24.8 POP_HALFTIME -26.0 " +
        "POP_STRAIGHT -27.3 REGGAE_ONE_DROP -27.3 RUMBA_BOLERO -28.5 SAMBA -26.8 SHUFFLE -25.9 SKA -26.8 SLEIGH -30.5 SLOW_6_8 -28.5 SOFT_BACKBEAT -28.8 " +
        "SON_CLAVE -27.9 SOUL -26.7 SWING -29.3 SWING_BALLAD -30.9 SYNTHWAVE -25.7 TRAIN -29.1 TRIPHOP -28.2 WALTZ -30.3", -27.4)
    /** What brushes take away where they sweep instead of tap. */
    private val sweeps = table("JAZZ_WALTZ -3.5 SLEIGH -3.2 SLOW_6_8 -3.5 SWING -3.6 SWING_BALLAD -8.4 WALTZ -2.0", 0.0)
    private val percussion = table("AFROBEAT -29.6 AFRO_6_8 -29.3 BOSSA -28.1 BULERIA -27.2 CHA_CHA -31.3 DEEP_HOUSE -32.0 DOWNTEMPO -30.3 FOLK_STOMP -25.4 FRAME_DRUM_SLOW -29.1 " +
        "HORA -26.4 HOUSE -26.9 INDIAN_KEHERWA -28.0 JIG -28.0 KALAMATIANO -26.7 KIDS_BOUNCE -30.9 MALFUF -27.4 MAQSUM -25.7 POLKA -27.2 POP_STRAIGHT -27.4 " +
        "REEL -27.4 RUMBA_BOLERO -27.5 RUMBA_FLAMENCA -28.4 SAMBA -26.7 SHUFFLE -28.1 SLOW_6_8 -30.6 SOFT_BACKBEAT -30.2 SON_CLAVE -28.2 SYRTOS -28.5 " +
        "TAIKO_SLOW -28.6 TARANTELLA -27.6 TRAIN -28.3 WAHDA -26.4", -28.4)
    private val pads = table("air_pad -23.6 analog_pad -25.1 glass_pad -27.3 singing_bowl -28.8 string_ensemble -26.4 warm_pad -24.5", -25.1)
    private val leadOwn = table("acoustic_bass -1.8 air_pad 1.8 analog_pad 1.5 bass_recorder 2.0 brass_section 1.4 cello -1.6 cello_soft 2.8 cimbalom -2.6 dark_pad 1.5 " +
        "didgeridoo -2.0 drone 4.4 drone_strings 2.8 dub_bass -1.9 eastern_strings 1.6 electric_grand -1.9 felt_piano -1.3 finger_bass -1.4 " +
        "flugelhorn 1.4 fretless_bass -1.4 gong -1.5 granular_cloud 1.5 harmonica 1.4 harp_near_board 1.9 harpsichord_lute -1.3 jazz_bass_soft -2.5 " +
        "klezmer_clarinet 1.7 mandola -1.7 mandolin 1.6 marimba_bass -1.3 mbira -1.5 melodica 1.5 music_box_old 1.3 ngoni 1.0 ocean_pad 2.1 " +
        "organ_flute 1.7 pedal_steel -1.4 pick_bass -2.0 shamisen -3.1 shimmer_pad 2.5 steel_fingers -2.7 strings_col_legno -2.7 strings_high 2.2 " +
        "strings_soft 4.4 tanbur 1.9 tanpura -2.4 temple_blocks -1.1 trombone 5.0 trombones 1.3 vibraphone_bowed 2.3 viola 2.5 viola_da_gamba 3.1 " +
        "violin_harmonics -1.7 violin_mute 4.4 violin_ponticello -1.3 voice_cantor 1.8 voice_tenor 3.5 warm_pad 2.7 wurli_dirty -1.4 yayli_tanbur " +
        "-2.0", 0.0)
    private val chordsOwn = table("air_pad 5.7 ambient_guitar 3.5 analog_pad 3.7 bouzouki 3.0 boys_choir 3.4 brass_mizrahi 1.5 brass_section 2.2 brass_soft 3.0 bright_pad 3.5 " +
        "cello_pizz -3.4 choir_ah 2.2 choir_mm 3.5 choir_oh 2.7 choir_oo 1.5 choir_pad 3.8 choir_whisper 4.1 church_bell -1.6 cimbalom -4.1 " +
        "clean_electric 2.0 crystal_bowl -1.8 dark_pad 5.7 doo_choir -2.6 drone 8.2 drone_strings 6.1 eastern_strings 3.1 fifth_pad 5.0 flute -1.4 " +
        "flute_wood -3.0 funk_guitar -2.9 gamelan -1.3 glass_harp -1.7 glockenspiel_soft 1.6 granular_cloud 4.1 guzheng -1.4 handpan -1.7 handpan_low " +
        "-2.6 harmonium 1.6 harp_near_board -1.9 hawaiian_guitar 2.2 horn_section 2.9 jazz_guitar 2.3 kalimba -2.2 kora -2.1 lofi_guitar 1.4 " +
        "lofi_piano -1.9 mandola -1.6 marimba_bass -2.6 marimba_pluck -1.9 mbira -4.2 melodica 2.6 mens_choir 2.2 mens_choir_oy 1.6 ngoni -1.1 " +
        "ocean_pad 6.9 organ_ballad 1.9 organ_church 1.9 organ_flute 2.3 organ_gospel 1.5 organ_jazz 1.8 organ_pad 2.3 organ_reed 1.4 " +
        "oriental_synth_strings 1.9 oud_turkish -2.6 pipa -3.4 poly_keys -2.2 prepared_piano 1.8 qanun -1.5 qanun_muted -3.1 rubab -3.3 santur -1.9 " +
        "santur_soft -1.6 sarod -3.5 saz 1.7 setar -4.2 shamisen -5.5 shimmer_pad 6.7 sitar -1.7 steel_guitar 1.3 steel_muted 1.4 string_ensemble 1.8 " +
        "strings_chamber 2.2 strings_col_legno -4.6 strings_high 2.4 strings_marcato -1.5 strings_pad 4.2 strings_soft 7.7 strings_tremolo -2.0 " +
        "strings_vintage 2.3 surf_guitar -1.4 sweep_pad 2.8 synth_brass 1.7 tanbur 1.7 tanpura -2.0 tape_pad 1.3 tongue_drum -3.2 tremolo_guitar 2.8 " +
        "trombones 2.7 tubular_bells -1.4 ukulele -1.5 vibraphone_bowed 2.1 violin_pizz -1.5 warm_pad 6.5 wind_chimes -1.6 womens_choir 3.4 " +
        "wood_xylophone -1.8 yayli_tanbur -3.5 yemeni_oud -1.4 zither -2.8", 0.0)
    private val bassOwn = table("cello -5.2 didgeridoo -1.3 drone 3.1 drone_strings 1.3 electric_grand 1.5 fretless_bass -1.3 jazz_bass_soft -3.0 lofi_piano -1.5 lute -1.4 " +
        "marimba_bass -1.3 organ_flute 1.8 organ_reed -1.2 pick_bass -1.5 pulse_seq 1.4 steel_muted 2.2 strings_low -1.3 strings_soft 3.2 surf_guitar " +
        "-2.8 tanbur 2.8 tanpura -1.4 timpani 1.1 tremolo_guitar 1.9 trombone 3.5 upright_bass -2.5 yayli_tanbur -4.5", 0.0)
}
