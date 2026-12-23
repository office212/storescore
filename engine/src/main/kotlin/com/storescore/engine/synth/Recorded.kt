package com.storescore.engine.synth

import com.storescore.engine.model.DrumSound
import com.storescore.engine.model.DrumSound.*

/** Which instruments of the bank are played from recordings, and how. Everything not listed here is synthetic and says so in its source line. */
internal object Recorded {
    class Rec(val source: String, val patch: Patch)

    private val map = LinkedHashMap<String, Rec>()
    fun of(id: String): Rec? = map[id]
    val ids: Set<String> get() = map.keys
    /** Every pack some instrument asks for. */
    val packs: Set<String> by lazy { map.values.flatMap { r -> when (val p = r.patch) { is RecPatch -> setOf(p.pack); is RecKitPatch -> p.packs; else -> emptySet() } }.toSortedSet() }

    private fun rec(id: String, source: String, patch: RecPatch, width: Double = 0.0, body: List<Biquad> = emptyList(), motion: Motion? = null) {
        check(id !in map) { id }
        if (patch.pack in FIXED) patch.glideMs = 0f
        map[id] = Rec(source, patch.also { it.width = width.toFloat(); it.body = body; it.motion = motion })
    }

    /** Every note has its own key, bar or bell. */
    private val FIXED = setOf("grand_steinway", "grand_yamaha", "grand_soft", "upright", "upright_old", "honky_tonk", "fm_piano", "harpsichord", "harpsichord_octave", "harpsichord_lute", "organ_church", "organ_flute", "organ_renaissance",
        "accordion", "harp", "folk_harp", "bagpipe", "vibraphone", "vibraphone_bowed", "marimba", "balafon", "xylophone", "glockenspiel", "tubular_bells", "hand_chimes", "kalimba", "mbira", "handpan", "wine_glass", "timpani", "santur", "gong", "cowbells", "wind_tubes")
    private val WOW = 0.7f
    private fun air(db: Double) = listOf(Biquad.shelf(3200.0, db))
    /** Recorded at arm's length: more bow and edge than anybody hears across a room. */
    private val CLOSE_VIOLIN = listOf(Biquad.peak(3200.0, 0.6, -4.0))
    /** The microphones heard mostly the lowest partial, which a small speaker cannot play at all: less of it, more of string, finger and wood. */
    private val PLUCKED_BASS = listOf(Biquad.peak(75.0, 0.9, -6.0), Biquad.peak(230.0, 0.8, 6.0), Biquad.peak(650.0, 0.8, 9.0), Biquad.shelf(1500.0, 10.0))
    private fun boom(hz: Double, db: Double) = Biquad.peak(hz, 1.0, db)

    private fun keys() {
        rec("grand_piano", "Recorded: Steinway B grand piano, 43 notes in three dynamics with key releases", RecPatch("grand_steinway", soft = 0.2f))
        rec("concert_grand", "Recorded: Yamaha C5 grand piano, 30 notes in the lower four of five dynamics, with key releases", RecPatch("grand_yamaha", loud = 0.75f))
        rec("bright_piano", "Recorded: the Yamaha C5 grand played in its two loudest dynamics, top opened by the equaliser", RecPatch("grand_yamaha", soft = 0.75f), body = air(4.0))
        rec("soft_piano", "Recorded: Kawai grand piano, only the three quietest dynamics", RecPatch("grand_soft"))
        rec("felt_piano", "Recorded: the three quietest dynamics of a Kawai grand, which have the soft beginning a felt strip gives", RecPatch("grand_soft", soft = 0.35f, releaseMs = 260f), body = listOf(boom(220.0, 2.0)))
        rec("upright_piano", "Recorded: Yamaha upright piano, two dynamics with key releases", RecPatch("upright"))
        rec("parlour_piano", "Recorded: old Knight upright piano", RecPatch("upright_old"))
        rec("honky_tonk", "Recorded: neglected old piano, every note doubled a few cents apart", RecPatch("honky_tonk", double = 9f))
        rec("tack_piano", "Recorded: neglected old piano, hammers hardened by the equaliser", RecPatch("honky_tonk", damp = 3f), body = listOf(Biquad.shelf(2200.0, 6.0), Biquad.highpass(140.0)))
        rec("lofi_piano", "Recorded: Yamaha upright through a worn, slowly wavering tape", RecPatch("upright", loud = 0.7f, dark = 0.5f, vibCents = 6f, vibHz = WOW), body = listOf(Biquad.highpass(110.0), boom(700.0, 2.0)))
        rec("muted_piano", "Recorded: Yamaha upright with the strings damped", RecPatch("upright", loud = 0.8f, dark = 0.55f, damp = 16f, releaseMs = 120f))
        rec("fm_piano", "Recorded: electric piano of a Yamaha TX81Z FM synthesiser", RecPatch("fm_piano"), width = 0.18, motion = Motion(1.2, 0.04f, 0.2f))
        rec("harpsichord", "Recorded: French double-manual harpsichord with the click of the returning jacks", RecPatch("harpsichord"))
        rec("harpsichord_octave", "Recorded: the high register of a Flemish harpsichord", RecPatch("harpsichord_octave"), body = listOf(Biquad.highpass(40.0), Biquad.highpass(40.0)))
        rec("harpsichord_lute", "Recorded: lute stop of an English harpsichord", RecPatch("harpsichord_lute"))
        rec("organ_church", "Recorded: church pipe organ, full principal chorus, pedal in the bass", RecPatch("organ_church", held = true))
        rec("organ_flute", "Recorded: church pipe organ, quiet flue stops", RecPatch("organ_flute", held = true))
        rec("organ_reed", "Recorded: Renaissance organ, all stops", RecPatch("organ_renaissance", held = true))
        rec("accordion", "Recorded: concert accordion in three bellows dynamics, reeds doubled a few cents apart for the musette sound", RecPatch("accordion", held = true, double = 13f))
        rec("accordion_dry", "Recorded relative: concert accordion without tremolo, darkened towards a bandoneon", RecPatch("accordion", held = true, dark = 0.15f), body = listOf(boom(480.0, 2.0)))
        rec("harmonium", "Recorded relative: free reeds of a concert accordion, four semitones lower and darker", RecPatch("accordion", held = true, bigger = 4f, dark = 0.3f, attackMs = 45f, releaseMs = 190f), width = 0.1)
        rec("melodica", "Recorded relative: free reeds of a chromatic harmonica, blown straight", RecPatch("chromatic_harmonica", held = true, only = "sustain", vibCents = 4f, attackMs = 14f), body = listOf(boom(1500.0, 2.5)))
        // Not the glockenspiel: slowed down by an octave, its second mode is louder than the note. Bars over resonators keep the note in front, as in a celesta.
        rec("celesta", "Recorded relative: vibraphone bars with soft mallets, motor off, damped like a key let go", RecPatch("vibraphone", loud = 0.5f, releaseMs = 260f, damp = 11f))
    }

    private fun strings() {
        rec("violin", "Recorded: solo violin with the player's own vibrato, short bows and tremolo; the closeness of the microphone softened by an equaliser", RecPatch("violin", held = true), width = 0.1, body = CLOSE_VIOLIN)
        rec("violin_romantic", "Recorded: the solo violin with wide slides and slower changes of bow, warmer", RecPatch("violin", held = true, bigger = 2f, dark = 0.3f, vibCents = 13f, glideMs = 150f, attackMs = 45f, releaseMs = 260f), width = 0.1, body = listOf(boom(420.0, 3.0)))
        rec("violin_mute", "Recorded: the solo violin behind a filter that does what the mute does", RecPatch("violin", held = true, loud = 0.5f, dark = 0.42f, attackMs = 25f), width = 0.1)
        rec("violin_ponticello", "Recorded: the solo violin, thinned and sharpened towards the sound near the bridge", RecPatch("violin", held = true, soft = 0.3f), width = 0.1, body = listOf(Biquad.highpass(620.0, 0.6), Biquad.shelf(3000.0, 7.0)))
        rec("fiddle", "Recorded: the solo violin with quick bows, nasal and dry", RecPatch("violin", held = true, soft = 0.4f, attackMs = 2f, releaseMs = 90f, glideMs = 45f), body = CLOSE_VIOLIN + listOf(boom(1100.0, 3.5), Biquad.highpass(260.0)))
        rec("violin_pizz", "Recorded: solo violin, plucked", RecPatch("violin", only = "pluck"))
        rec("viola", "Recorded: solo viola in three dynamics", RecPatch("viola", held = true), width = 0.1)
        // Twenty singers were recorded one by one; every choir note is a group of them. No choir was recorded.
        rec("choir_ah", "Recorded: mixed choir on ah, built from single recorded singers", RecPatch("choir_ah", held = true, attackMs = 60f), width = 0.5)
        rec("choir_oo", "Recorded: mixed choir on oo, built from single recorded singers", RecPatch("choir_oo", held = true, attackMs = 60f), width = 0.5)
        rec("choir_oh", "Recorded: men's choir on oh, women's part transposed, built from single recorded singers", RecPatch("choir_men_oh", held = true, attackMs = 60f), width = 0.5)
        rec("mens_choir", "Recorded: men's choir on ah, built from single recorded singers", RecPatch("choir_men_ah", held = true, attackMs = 45f), width = 0.5)
        rec("mens_choir_oy", "Recorded: men's choir on a dark oh, built from single recorded singers", RecPatch("choir_men_oh", held = true, attackMs = 30f, dark = 0.12f), width = 0.4)
        rec("womens_choir", "Recorded: women's choir on ah, built from single recorded singers", RecPatch("choir_women_ah", held = true, attackMs = 60f), width = 0.5)
        rec("doo_choir", "Recorded: the oo choir, entering at once", RecPatch("choir_oo", held = true, attackMs = 12f, releaseMs = 110f, damp = 5f), width = 0.4)
        rec("voice_lead", "Recorded: one mezzo-soprano on oh", RecPatch("voice_woman", held = true), width = 0.05)
        rec("voice_tenor", "Recorded: one tenor on oh", RecPatch("voice_man", held = true), width = 0.05)
        rec("voice_cantor", "Recorded: the tenor, louder, with deeper slides", RecPatch("voice_man", held = true, soft = 0.5f, glideMs = 130f, scoopCents = -60f), width = 0.05, body = listOf(boom(2700.0, 3.0)))
        rec("gong", "Recorded relative: one large gong, moved to the other notes", RecPatch("gong"), width = 0.2)
        rec("cowbells_tuned", "Recorded relative: two cowbells, moved to the other notes", RecPatch("cowbells"), width = 0.15)
        rec("wind_chimes", "Recorded relative: thin steel tubes of a tubular glockenspiel, ringing freely", RecPatch("wind_tubes", releaseMs = 2500f), width = 0.3)
        rec("temple_blocks", "Recorded relative: wooden bars of a balafon, damped until they only knock", RecPatch("balafon", damp = 9f), width = 0.15, body = listOf(Biquad.highpass(160.0)))
        rec("church_bell", "Recorded relative: orchestral tubular bells taken from a fifth above, darker and further away", RecPatch("tubular_bells", bigger = 7f, dark = 0.25f, releaseMs = 4000f), width = 0.3)
        rec("kamancheh", "Recorded relative: solo violin through the body of a small fiddle, thinner and breathier; no recording of a kamancheh", RecPatch("kemenche", held = true, bigger = -2f, dark = 0.12f, scoopCents = -25f), width = 0.06, body = listOf(boom(620.0, 3.0), Biquad.highpass(200.0)))
        rec("joza", "Recorded relative: the same small fiddle, brighter and drier; no recording of a joza", RecPatch("kemenche", held = true, bigger = -4f, soft = 0.3f, vibCents = 10f, glideMs = 60f), width = 0.05, body = listOf(boom(980.0, 4.0), Biquad.highpass(260.0)))
        rec("rebab", "Recorded relative: the small fiddle on a low, covered string, raw and without vibrato; no recording of a rababa", RecPatch("kemenche", held = true, bigger = 5f, vibCents = 0f, dark = 0.2f, scoopCents = -35f), width = 0.04, body = listOf(boom(430.0, 4.0), Biquad.shelf(4200.0, -4.0)))
        rec("yayli_tanbur", "Recorded relative: solo cello, which has the same range, thinner and with a metallic edge; no recording of a bowed tanbur", RecPatch("cello", held = true, vibCents = 8f, glideMs = 80f), width = 0.06, body = listOf(boom(520.0, 4.0), Biquad.shelf(1800.0, 3.0), Biquad.highpass(90.0)))
        rec("yemeni_oud", "Recorded relative: the built oud, smaller, shorter and nasal like a skin top; no recording of a qanbus", RecPatch("oud_built", bigger = -4f, damp = 3.5f), width = 0.04, body = listOf(boom(720.0, 4.0), Biquad.highpass(130.0)))
        rec("drone", "Recorded relative: open low string of a cello, bowed without a break, dark", RecPatch("cello", held = true, dark = 0.45f, loud = 0.5f, attackMs = 900f, releaseMs = 1600f, vibCents = 0f), width = 0.3, body = listOf(boom(140.0, 2.0)))
        rec("cello", "Recorded: solo cello in three dynamics", RecPatch("cello", held = true), width = 0.08)
        rec("cello_soft", "Recorded: the solo cello, quiet dynamics only, darkened as by a mute", RecPatch("cello", held = true, loud = 0.5f, dark = 0.35f, attackMs = 40f), width = 0.08)
        rec("viola_da_gamba", "Recorded relative: the solo cello without vibrato, taken from lower strings to sound smaller", RecPatch("cello", held = true, bigger = -3f, vibCents = 2f, loud = 0.7f), width = 0.1, body = listOf(boom(900.0, 2.5), Biquad.highpass(90.0)))
        rec("contrabass_arco", "Recorded: solo double bass, bowed, with short bows and tremolo", RecPatch("contrabass", held = true))
        rec("string_ensemble", "Recorded: orchestral violin, viola and cello sections in stereo", RecPatch("strings", held = true))
        rec("strings_chamber", "Recorded: the string sections, close, quick and without the slow attack", RecPatch("strings", held = true, attackMs = 8f, releaseMs = 190f, soft = 0.3f), body = listOf(Biquad.shelf(2500.0, 2.0), Biquad.highpass(90.0)))
        rec("strings_soft", "Recorded: the string sections in their quiet dynamics, slow bows, dark", RecPatch("strings", held = true, loud = 0.4f, dark = 0.35f, attackMs = 140f, releaseMs = 600f))
        rec("strings_tremolo", "Recorded: the string sections playing tremolo", RecPatch("strings", held = true, only = "tremolo"))
        rec("strings_low", "Recorded: cellos and double bass, deepened", RecPatch("strings", held = true, bigger = 2f), body = listOf(boom(130.0, 2.0)))
        rec("strings_high", "Recorded: the violin section, top opened", RecPatch("strings", held = true, bigger = -2f), body = listOf(Biquad.highpass(220.0), Biquad.shelf(4000.0, 2.0)))
        rec("strings_vintage", "Recorded: the string sections doubled a few cents apart, as on an old record", RecPatch("strings", held = true, dark = 0.4f, double = 11f, attackMs = 60f), body = listOf(Biquad.highpass(180.0), boom(900.0, 2.5)))
        rec("strings_marcato", "Recorded: the string sections, loud dynamic, short release", RecPatch("strings", held = true, soft = 0.7f, attackMs = 2f, releaseMs = 150f, damp = 12f), body = listOf(boom(2200.0, 3.5), Biquad.shelf(3500.0, 3.0), Biquad.highpass(110.0)))
        rec("strings_pizz", "Recorded: the string sections, plucked", RecPatch("strings", only = "pluck"))
        rec("cello_pizz", "Recorded: the cello section, plucked", RecPatch("strings", only = "pluck", dark = 0.15f, bigger = 1f), body = listOf(boom(180.0, 2.5)))
        rec("harp", "Recorded: concert harp in two dynamics", RecPatch("harp"))
        rec("harp_near_board", "Recorded: the concert harp, thinned towards the sound near the soundboard", RecPatch("harp", soft = 0.4f, damp = 6f), body = listOf(Biquad.highpass(330.0, 0.6), Biquad.shelf(2200.0, 5.0)))
        rec("celtic_harp", "Recorded: small folk harp in several dynamics", RecPatch("folk_harp"))
        rec("eastern_violin", "Recorded: solo violin on its lower strings in high positions, three dynamics, with long slides and a late, wide vibrato", RecPatch("eastern_violin", held = true, glideMs = 130f, scoopCents = -25f), width = 0.08)
        rec("eastern_strings", "Recorded: violin and viola sections with two solo violins in front, playing one line with slides", RecPatch("eastern_strings", held = true, scoopCents = -20f))
        rec("kemenche", "Recorded relative: solo violin on its lower strings through the body of a small pear-shaped fiddle", RecPatch("kemenche", held = true, scoopCents = -20f), width = 0.06)
        rec("kemenche_black_sea", "Recorded relative: the same small fiddle, taken from three semitones below, bowed hard and bright", RecPatch("kemenche", held = true, bigger = -3f, soft = 0.5f, vibCents = 9f, glideMs = 45f), width = 0.06, body = listOf(boom(1500.0, 3.0), Biquad.highpass(260.0)))
        rec("nyckelharpa", "Recorded relative: the solo viola without vibrato, two strings at once, ringing on like the drones of a keyed fiddle", RecPatch("viola", held = true, soft = 0.4f, vibCents = 0f, double = 6f, releaseMs = 520f), width = 0.18, body = listOf(boom(1400.0, 3.0), Biquad.highpass(180.0)))
    }

    private fun winds() {
        rec("flute", "Recorded: orchestral flute with the player's vibrato, straight and short notes", RecPatch("flute", held = true), width = 0.06)
        rec("alto_flute", "Recorded: alto flute in three dynamics", RecPatch("alto_flute", held = true), width = 0.06)
        rec("bass_flute", "Recorded: bass flute in three dynamics", RecPatch("bass_flute", held = true), width = 0.06)
        rec("piccolo", "Recorded: orchestral piccolo", RecPatch("piccolo", held = true), width = 0.06)
        rec("flute_wood", "Recorded relative: the orchestral flute without vibrato, darkened towards a wooden bore", RecPatch("flute", held = true, only = "sustain", bigger = 2f, dark = 0.2f, vibCents = 3f, glideMs = 35f), body = listOf(boom(700.0, 2.5)))
        rec("clarinet", "Recorded: B-flat clarinet", RecPatch("clarinet", held = true), width = 0.06)
        rec("bass_clarinet", "Recorded: bass clarinet in three dynamics", RecPatch("bass_clarinet", held = true))
        rec("klezmer_clarinet", "Recorded: B-flat clarinet in three dynamics, slightly brightened, with scoops, slides and a quick vibrato", RecPatch("klezmer_clarinet", held = true, glideMs = 100f, scoopCents = -60f), width = 0.06)
        rec("turkish_clarinet", "Recorded relative: the clarinet lowered to the size of the G instrument, with long slides and wide vibrato", RecPatch("klezmer_clarinet", held = true, bigger = 3f, vibCents = 30f, vibHz = 5f, glideMs = 170f, scoopCents = -45f), body = listOf(boom(1100.0, 2.5)))
        rec("oboe", "Recorded: orchestral oboe with vibrato, straight and short notes", RecPatch("oboe", held = true), width = 0.06)
        rec("english_horn", "Recorded relative: the oboe lowered by a fifth, which is the size of the English horn", RecPatch("oboe", held = true, bigger = 7f, dark = 0.1f), width = 0.06)
        rec("bassoon", "Recorded: orchestral bassoon with vibrato, straight and short notes", RecPatch("bassoon", held = true))
        rec("soprano_sax", "Recorded: curved soprano saxophone (Saxello) in several dynamics", RecPatch("saxello", held = true), width = 0.06)
        rec("alto_sax", "Recorded: alto saxophone in three dynamics, with and without vibrato", RecPatch("alto_sax", held = true), width = 0.06)
        rec("tenor_sax", "Recorded: tenor saxophone with vibrato, straight and short notes", RecPatch("tenor_sax", held = true), width = 0.06)
        rec("baritone_sax", "Recorded: baritone saxophone in four dynamics", RecPatch("baritone_sax", held = true))
        rec("sax_section", "Recorded: alto, tenor, baritone and soprano saxophones combined into a section", RecPatch("saxes", held = true))
        rec("recorder", "Recorded: baroque tenor, alto and soprano recorders", RecPatch("recorder", held = true), width = 0.06)
        rec("bass_recorder", "Recorded: baroque bass recorder", RecPatch("bass_recorder", held = true), width = 0.06)
        rec("whistle", "Recorded relative: the high recorders, brightened, with quick fingers", RecPatch("recorder", held = true, bigger = -3f, vibCents = 6f, glideMs = 22f, attackMs = 0f), body = air(4.0))
        rec("low_whistle", "Recorded relative: the recorders taken from higher ones and slowed, with slow vibrato", RecPatch("recorder", held = true, bigger = 7f, vibCents = 9f, vibHz = 4.6f, glideMs = 90f), width = 0.1)
        rec("ocarina", "Recorded: clay ocarinas", RecPatch("ocarina", held = true), width = 0.06)
        rec("harmonica", "Recorded: diatonic harmonicas in C and F, hand vibrato and straight notes", RecPatch("harmonica", held = true), width = 0.06)
        rec("chromatic_harmonica", "Recorded: chromatic harmonica, vibrato and straight notes", RecPatch("chromatic_harmonica", held = true), width = 0.06)
        rec("woodwind_ensemble", "Recorded: flute, oboe, clarinet and bassoon combined", RecPatch("woodwinds", held = true))
    }

    private fun brass() {
        rec("trumpet", "Recorded: orchestral trumpet with vibrato, straight and short notes", RecPatch("trumpet", held = true), width = 0.05)
        rec("trumpet_soft", "Recorded: the trumpet in its quiet dynamic, darkened, slower attack", RecPatch("trumpet", held = true, loud = 0.3f, dark = 0.35f, attackMs = 30f, vibCents = 12f, only = "sustain"), width = 0.05)
        rec("trumpet_muted", "Recorded: trumpet with Harmon mute", RecPatch("trumpet_harmon", held = true), width = 0.05)
        rec("trumpet_cup", "Recorded relative: trumpet with straight mute, covered further by a filter", RecPatch("trumpet_straight", held = true, dark = 0.45f), width = 0.05, body = listOf(boom(1000.0, 2.5)))
        rec("flugelhorn", "Recorded relative: the trumpet lowered to a wider bore, dark", RecPatch("trumpet", held = true, bigger = 4f, loud = 0.6f, dark = 0.45f, attackMs = 18f), width = 0.05, body = listOf(boom(420.0, 2.0)))
        rec("cornet", "Recorded relative: the trumpet, slightly larger and rounder, quicker vibrato", RecPatch("trumpet", held = true, bigger = 2f, dark = 0.22f, only = "sustain", vibCents = 13f, vibHz = 5.9f), width = 0.05)
        rec("french_horn", "Recorded: French horn", RecPatch("horn", held = true), width = 0.05)
        rec("horn_section", "Recorded: three horn takes combined into a section", RecPatch("horns", held = true))
        rec("horn_stopped", "Recorded: French horn, muted", RecPatch("horn_stopped", held = true), width = 0.05)
        rec("trombone", "Recorded: tenor trombone with vibrato, straight and short notes", RecPatch("trombone", held = true), width = 0.05)
        rec("trombones", "Recorded: trombone takes and a tuba combined into a choir", RecPatch("trombones", held = true, loud = 0.6f, dark = 0.12f, attackMs = 35f))
        rec("euphonium", "Recorded relative: the tuba taken from lower notes, which gives the size of a tenor tuba", RecPatch("tuba", held = true, bigger = -7f, dark = 0.1f, vibCents = 9f, vibHz = 5.2f), width = 0.05)
        rec("tuba", "Recorded: orchestral tuba", RecPatch("tuba", held = true))
        rec("brass_section", "Recorded: trumpets, trombone and horn combined into a section", RecPatch("brass", held = true), body = air(1.5))
        rec("brass_soft", "Recorded: the brass section behind a filter, slowly swelling", RecPatch("brass", held = true, bigger = 2f, dark = 0.6f, attackMs = 190f, releaseMs = 420f))
        rec("brass_mizrahi", "Recorded relative: two trumpets a few cents apart with the wide, fast vibrato of Balkan bands", RecPatch("trumpet", held = true, only = "sustain", soft = 0.5f, vibCents = 24f, vibHz = 6.6f, double = 10f, scoopCents = -40f, glideMs = 80f), body = listOf(boom(1000.0, 3.0)))
        rec("alphorn", "Recorded relative: the French horn lowered, long and open", RecPatch("horn", held = true, bigger = 4f, vibCents = 0f, attackMs = 50f, releaseMs = 380f), body = listOf(boom(300.0, 3.0)))
    }

    private fun plucked() {
        rec("nylon_guitar", "Recorded: classical guitar, every semitone in three dynamics", RecPatch("nylon_guitar"), width = 0.08)
        rec("nylon_bright", "Recorded: the classical guitar played hard, brighter and drier, as flamenco players like it", RecPatch("nylon_guitar", soft = 0.5f, damp = 7f), width = 0.08, body = listOf(Biquad.shelf(2400.0, 5.0), boom(230.0, 2.0)))
        rec("nylon_soft", "Recorded: the classical guitar in its quiet dynamics, darkened", RecPatch("nylon_guitar", loud = 0.5f, dark = 0.32f), width = 0.08)
        rec("steel_guitar", "Recorded: steel-string archtop guitar by microphone, four dynamics with four takes each", RecPatch("archtop_acoustic"), width = 0.1, body = listOf(boom(110.0, 2.5), Biquad.shelf(5000.0, 2.0)))
        rec("steel_fingers", "Recorded: the steel-string guitar in its softer dynamics, rounded", RecPatch("archtop_acoustic", loud = 0.6f, dark = 0.28f), width = 0.1, body = listOf(boom(120.0, 3.5)))
        rec("twelve_string", "Recorded relative: every note of the steel-string guitar played by two takes a few cents apart", RecPatch("archtop_acoustic", double = 7f), body = listOf(Biquad.shelf(3000.0, 4.5)))
        rec("steel_muted", "Recorded: the steel-string guitar, strings damped", RecPatch("archtop_acoustic", damp = 34f, dark = 0.3f, releaseMs = 70f), width = 0.06, body = listOf(boom(160.0, 3.0)))
        rec("resonator_guitar", "Recorded relative: the steel-string guitar shaped by the resonances of a metal cone, with slides", RecPatch("archtop_acoustic", soft = 0.3f, glideMs = 170f, vibCents = 14f, damp = 3f), width = 0.06, body = listOf(boom(480.0, 4.0), Biquad.peak(1250.0, 1.6, 6.0), Biquad.highpass(140.0)))
        rec("parlor_guitar", "Recorded: the steel-string guitar without its deep bass, midrange forward", RecPatch("archtop_acoustic", loud = 0.8f, damp = 5f), width = 0.06, body = listOf(Biquad.highpass(170.0), boom(600.0, 3.5)))
        rec("jazz_guitar", "Recorded: electric guitar on its neck side sound, tone rolled off, two dynamics", RecPatch("electric_jazz", dark = 0.18f))
        rec("clean_electric", "Recorded: clean electric guitar, two dynamics with several takes", RecPatch("electric_clean"))
        rec("tremolo_guitar", "Recorded: clean electric guitar through a tremolo", RecPatch("electric_clean", dark = 0.22f), width = 0.15, motion = Motion(4.6, 0.62f))
        rec("ambient_guitar", "Recorded: clean electric guitar with the attack faded away and two copies apart", RecPatch("electric_clean", loud = 0.4f, dark = 0.2f, attackMs = 330f, releaseMs = 1400f, double = 7f))
        rec("surf_guitar", "Recorded: solid-body electric guitar played hard, treble raised", RecPatch("electric_clean", soft = 0.5f), width = 0.06, body = listOf(Biquad.shelf(2000.0, 6.0), Biquad.highpass(130.0)))
        rec("lofi_guitar", "Recorded: electric guitar on a worn, slowly wavering tape", RecPatch("electric_jazz", loud = 0.6f, dark = 0.45f, vibCents = 9f, vibHz = WOW), width = 0.08, body = listOf(Biquad.highpass(140.0)))
        rec("funk_guitar", "Recorded: clean electric guitar, choked", RecPatch("electric_clean", soft = 0.5f, damp = 30f, releaseMs = 45f), body = listOf(Biquad.highpass(260.0), Biquad.shelf(2600.0, 4.0)))
        rec("pedal_steel", "Recorded relative: clean electric guitar with a soft attack, long slides and vibrato", RecPatch("electric_clean", attackMs = 22f, glideMs = 220f, vibCents = 13f, vibHz = 5.6f, releaseMs = 450f), width = 0.2)
        rec("hawaiian_guitar", "Recorded relative: solid-body electric guitar with a soft attack, slides and wide vibrato", RecPatch("electric_clean", loud = 0.6f, dark = 0.2f, attackMs = 6f, glideMs = 190f, vibCents = 22f, vibHz = 5.2f, releaseMs = 260f), width = 0.1)
        rec("mandolin", "Recorded relative: real steel strings in pairs, taken from three semitones below, over a small body; no recording of a mandolin", RecPatch("buzuq", bigger = -3f, tremoloHz = 13f), body = listOf(boom(430.0, 3.0), Biquad.highpass(180.0)))
        rec("mandola", "Recorded relative: real steel strings in pairs, taken from two semitones above, over a mid-sized body; no recording of a mandola", RecPatch("buzuq", bigger = 2f, tremoloHz = 12f), body = listOf(boom(300.0, 3.0), Biquad.highpass(120.0)))
        rec("lute", "Recorded relative: the classical guitar taken from three semitones below, in pairs of strings", RecPatch("nylon_guitar", bigger = -3f, loud = 0.7f, double = 3.5f, damp = 4f), body = listOf(boom(700.0, 2.5), Biquad.highpass(100.0)))
        rec("banjo", "Recorded: open-back banjo with several takes of every note", RecPatch("banjo"), width = 0.06)
        rec("banjo_open", "Recorded: the banjo plucked over the neck: darker, more skin", RecPatch("banjo", dark = 0.4f, damp = 5f), width = 0.06, body = listOf(boom(320.0, 3.0)))
        rec("ukulele", "Recorded: soprano ukulele", RecPatch("ukulele"), width = 0.06)
        rec("ukulele_baritone", "Recorded relative: the ukulele lowered by five semitones", RecPatch("ukulele", bigger = 5f, dark = 0.15f), width = 0.06)
        rec("zither", "Recorded relative: Vietnamese dan tranh taken from lower strings, without its slides", RecPatch("dan_tranh", bigger = -5f, vibCents = 0f, loud = 0.6f, double = 2f, tremoloHz = 12f), body = listOf(boom(400.0, 2.0)))
        rec("koto", "Recorded relative: Vietnamese dan tranh, a sister of the koto, lowered and darkened", RecPatch("dan_tranh", bigger = 3f, dark = 0.2f, vibCents = 5f), width = 0.15)
        rec("guzheng", "Recorded relative: Vietnamese dan tranh, the smaller sister of the guzheng", RecPatch("dan_tranh", vibCents = 10f, vibHz = 5.4f, glideMs = 130f), width = 0.2, body = air(2.0))
        rec("cuatro", "Recorded relative: strumstick, a small steel-string folk lute, in pairs", RecPatch("strumstick", double = 5f), body = listOf(boom(500.0, 2.0)))
    }

    private fun basses() {
        rec("upright_bass", "Recorded: 1958 double bass, plucked, four dynamics with four takes each; string and wood raised as an engineer would in a mix", RecPatch("upright_bass"), body = PLUCKED_BASS)
        rec("jazz_bass_soft", "Recorded: the double bass in its softer dynamics, rounded, long slides", RecPatch("upright_bass", loud = 0.55f, dark = 0.2f, glideMs = 130f, releaseMs = 220f), body = PLUCKED_BASS)
        rec("guitarron", "Recorded relative: the double bass taken from five semitones below, shorter", RecPatch("upright_bass", bigger = -5f, damp = 10f), body = listOf(boom(180.0, 3.0), Biquad.highpass(55.0)))
        rec("finger_bass", "Recorded: electric bass played with the fingers, four dynamics", RecPatch("electric_bass"))
        rec("vintage_bass", "Recorded: a second electric bass, damped and darkened like flat strings over foam", RecPatch("electric_bass_soft", dark = 0.5f, damp = 12f))
        rec("pick_bass", "Recorded: the electric bass in its loud dynamics, treble raised", RecPatch("electric_bass", soft = 0.55f), body = listOf(Biquad.shelf(1400.0, 6.0), boom(90.0, -1.5)))
        rec("muted_bass", "Recorded: the electric bass, short notes", RecPatch("electric_bass", only = "mute", dark = 0.4f, releaseMs = 70f))
        rec("fretless_bass", "Recorded relative: the second electric bass with slides and vibrato, midrange forward", RecPatch("electric_bass_soft", glideMs = 150f, vibCents = 12f, vibHz = 4.8f, attackMs = 7f, dark = 0.2f), body = listOf(Biquad.peak(620.0, 1.2, 5.0)))
        rec("acoustic_bass", "Recorded relative: the steel-string guitar slowed down by an octave, the size of an acoustic bass guitar", RecPatch("archtop_acoustic", bigger = 12f, loud = 0.7f), body = listOf(boom(90.0, 3.0)))
    }

    private fun bells() {
        rec("vibraphone", "Recorded: vibraphone with soft and hard mallets, motor added", RecPatch("vibraphone", loud = 0.7f), width = 0.2, motion = Motion(4.6, 0.35f, 0.15f))
        rec("vibraphone_dry", "Recorded: vibraphone with the harder mallets, motor off", RecPatch("vibraphone", soft = 0.6f), width = 0.2, body = listOf(Biquad.shelf(2200.0, 5.0)))
        rec("vibraphone_bowed", "Recorded: vibraphone bars played with a bow", RecPatch("vibraphone_bowed", held = true, attackMs = 90f, releaseMs = 1200f), width = 0.2)
        rec("marimba", "Recorded: marimba in three dynamics", RecPatch("marimba"), width = 0.15)
        rec("marimba_bass", "Recorded: the marimba lowered by five semitones, soft mallets", RecPatch("marimba", bigger = 5f, loud = 0.5f, dark = 0.2f), width = 0.1)
        rec("balafon", "Recorded: West African balafon with traditional mallets", RecPatch("balafon"), width = 0.15)
        rec("xylophone", "Recorded: orchestral xylophone, two dynamics", RecPatch("xylophone"), width = 0.12)
        rec("wood_xylophone", "Recorded relative: the xylophone lowered by five semitones, softer", RecPatch("xylophone", bigger = 5f, loud = 0.4f, dark = 0.3f), width = 0.12)
        rec("glockenspiel", "Recorded: glockenspiel in three dynamics", RecPatch("glockenspiel"), width = 0.15)
        rec("glockenspiel_soft", "Recorded: the glockenspiel in its soft dynamic, darkened", RecPatch("glockenspiel", loud = 0.3f, dark = 0.25f, bigger = 2f), width = 0.15)
        rec("kalimba", "Recorded: Kenyan kalimba", RecPatch("kalimba"), width = 0.12)
        rec("mbira", "Recorded: mbira dzavadzimu from Zimbabwe with its buzzing shells", RecPatch("mbira"), width = 0.15)
        rec("tubular_bells", "Recorded: orchestral tubular bells", RecPatch("tubular_bells", releaseMs = 2500f), width = 0.15)
        rec("hand_bells", "Recorded: hand chimes", RecPatch("hand_chimes"), width = 0.18)
        rec("glass_harp", "Recorded: wine glasses rubbed with wet fingers", RecPatch("wine_glass", held = true), width = 0.2)
        rec("handpan", "Recorded: hang in D minor with several takes of every note", RecPatch("handpan"))
        rec("handpan_low", "Recorded: the hang lowered by five semitones", RecPatch("handpan", bigger = 5f), body = listOf(boom(150.0, 2.0)))
        rec("tongue_drum", "Recorded relative: the hang, struck softly, without its metallic top", RecPatch("handpan", loud = 0.5f, dark = 0.5f, bigger = 2f, damp = 3f))
        rec("bagpipes", "Recorded: Highland bagpipe chanter", RecPatch("bagpipe", held = true))
        rec("didgeridoo", "Recorded: didgeridoo, single notes", RecPatch("didgeridoo", held = true))
    }

    /** Middle Eastern strings. */
    private fun eastern() {
        rec("oud", "Recorded relative: built from real plucked strings of other instruments, shaped to measurements of an oud; no recording of an oud", RecPatch("oud_built"), width = 0.05)
        rec("oud_soft", "Recorded relative: the same built oud in its softer strokes, darker", RecPatch("oud_built", loud = 0.5f, dark = 0.35f, vibCents = 12f), width = 0.05, body = listOf(boom(180.0, 2.0)))
        rec("oud_turkish", "Recorded relative: the built oud taken from two semitones below, smaller and brighter", RecPatch("oud_built", bigger = -2f, soft = 0.3f, tremoloHz = 13f), width = 0.05, body = listOf(boom(900.0, 2.0), Biquad.shelf(2600.0, 3.5)))
        rec("oud_bass", "Recorded relative: the built oud lowered by an octave", RecPatch("oud_built", bigger = 12f, dark = 0.1f), body = listOf(boom(120.0, 2.0)))
        rec("qanun", "Recorded relative: real zither strings (dan tranh), three to a note as on a qanun, with its skin panels modelled; no recording of a qanun", RecPatch("qanun"), width = 0.12)
        rec("buzuq", "Recorded relative: a strumstick, a fretted folk lute with steel strings, in pairs, three semitones lower, bright; no recording of a buzuq", RecPatch("strumstick", bigger = 3f, double = 8f), width = 0.06, body = listOf(boom(330.0, 3.5), Biquad.shelf(3000.0, 3.0)))
        rec("saz", "Recorded relative: a strumstick, a fretted folk lute with steel strings, in pairs, struck firmly, two semitones lower with a narrow, nasal body; no recording of a saz", RecPatch("strumstick", soft = 0.3f, bigger = 2f, double = 4f), width = 0.06, body = listOf(boom(520.0, 4.0), Biquad.peak(1800.0, 1.2, 3.0)))
        rec("saz_electric", "Recorded relative: real steel strings of a strumstick, in pairs with an octave string, body thinned as a pickup hears them", RecPatch("saz", soft = 0.3f, releaseMs = 260f), body = listOf(Biquad.highpass(170.0), boom(1400.0, 4.0)))
        rec("cura", "Recorded relative: real steel strings of a strumstick, in pairs with an octave string, taken from five semitones below, small and bright", RecPatch("saz", bigger = -5f, tremoloHz = 13.5f), width = 0.06, body = listOf(Biquad.highpass(230.0), boom(1100.0, 2.5)))
        rec("tanbur", "Recorded relative: real steel strings of a strumstick, in pairs with an octave string, five semitones lower, darker, for a very long neck", RecPatch("saz", bigger = 5f, dark = 0.25f, vibCents = 14f, glideMs = 80f), body = listOf(boom(260.0, 2.5)))
        rec("setar", "Recorded relative: real steel strings of a strumstick and a zither, in pairs, played softly, thin body", RecPatch("buzuq", loud = 0.4f, bigger = -2f, dark = 0.1f), body = listOf(Biquad.highpass(200.0), boom(600.0, 3.0)))
        rec("tar_lute", "Recorded relative: real steel strings of a strumstick and a zither, in pairs, short and nasal as over a skin", RecPatch("buzuq", soft = 0.3f, damp = 4f), body = listOf(boom(750.0, 5.0), Biquad.highpass(150.0)))
        rec("bouzouki", "Recorded relative: a strumstick, a fretted folk lute with steel strings, in pairs, four semitones lower over a deeper body; no recording of a bouzouki", RecPatch("strumstick", bigger = 4f, double = 5f, tremoloHz = 13f), width = 0.08, body = listOf(boom(230.0, 3.0)))
        rec("baglamas", "Recorded relative: a strumstick, a fretted folk lute of about this size, its steel strings in pairs; no recording of a baglamas", RecPatch("strumstick", double = 5f, tremoloHz = 13.5f), width = 0.08, body = listOf(Biquad.highpass(280.0)))
        rec("santur", "Recorded relative: real zither strings, four to a note, with the hammer of a dulcimer; no recording of a santur", RecPatch("santur"), width = 0.2)
        rec("santur_soft", "Recorded relative: the same strings struck softly, as with felt", RecPatch("santur", loud = 0.5f, dark = 0.2f), width = 0.2)
        rec("cimbalom", "Recorded relative: the santur strings four semitones lower, softer beaters", RecPatch("santur", bigger = 4f, dark = 0.2f), width = 0.25, body = listOf(boom(220.0, 2.0)))
        rec("ney", "Recorded relative: tone and breath of a real flute, rebalanced towards an end-blown reed; no recording of a ney", RecPatch("ney", held = true, scoopCents = -30f), width = 0.06)
        rec("ney_turkish", "Recorded relative: the same rebuilt flute three semitones lower, darker", RecPatch("ney", held = true, bigger = 3f, dark = 0.2f, vibCents = 18f, vibHz = 4.6f, scoopCents = -30f), width = 0.06)
        rec("kaval", "Recorded relative: the same rebuilt flute, overtones raised, little vibrato", RecPatch("ney", held = true, soft = 0.4f, vibCents = 10f, glideMs = 60f, scoopCents = -15f), width = 0.06, body = listOf(boom(1500.0, 4.0)))
        rec("qanun_muted", "Recorded relative: the same zither strings, stopped by the left hand", RecPatch("qanun", only = "mute", dark = 0.15f), width = 0.1)
    }

    private val DARB = "kit_darbuka"; private val RIQ = "kit_riq"; private val FRAME = "kit_frame_drums"; private val DAVUL = "kit_davul"
    /**
     * A hand drum as a whole kit: [low], [high], [soft], [slap] and [roll] are its strokes, [ring] whatever jingles. A western groove is answered with the
     * drum's own strokes, metal stays metal.
     */
    private fun hand(low: RecHit, high: RecHit, soft: RecHit, slap: RecHit, roll: RecHit, ring: RecHit, crash: RecHit = ring): Map<DrumSound, RecHit> = brush() + mapOf(
        DUM to low, TEK to high, KA to soft, SAK to slap, ROLL to roll, KICK to low, KICK_SOFT to low.copy(gainDb = low.gainDb - 2), SNARE to high, SNARE_GHOST to soft, RIM to soft, CLAP to slap, BRUSH_TAP to soft, BRUSH_SWEEP to roll,
        HAT_CLOSED to ring, HAT_OPEN to ring, HAT_PEDAL to soft, RIDE to ring, RIDE_BELL to h(RIQ, "SAGAT"), CRASH to crash, TOM_LOW to low, TOM_MID to slap, TOM_HIGH to high, CONGA_LOW to low, CONGA_HIGH to high, CONGA_SLAP to slap,
        BONGO_LOW to soft, BONGO_HIGH to high, CAJON_BASS to low, CAJON_SLAP to slap, GUIRO to roll)
    private fun darbuka(semis: Double = 0.0, dark: Double = 0.0, ring: Double = 0.0): Map<DrumSound, RecHit> {
        fun d(s: String) = h(DARB, s, semis, 0.0, ring, dark)
        return hand(d("DUM"), d("TEK"), d("KA"), d("SAK"), d("ROLL"), h(RIQ, "RIQ_JINGLE", 0.0, -3.0), h(RIQ, "TAMBOURINE")) + mapOf(BONGO_LOW to d("BONGO_LOW"), BONGO_HIGH to d("BONGO_HIGH"))
    }
    private fun riq(semis: Double = 0.0, dark: Double = 0.0, ring: Double = 0.0): Map<DrumSound, RecHit> {
        fun d(s: String) = h(RIQ, s, semis, 0.0, ring, dark)
        return hand(d("DUM"), d("TEK"), d("KA"), d("SAK"), d("ROLL"), d("RIQ_JINGLE"), d("TAMBOURINE")) + mapOf(RIQ_JINGLE to d("RIQ_JINGLE"), TAMBOURINE to d("TAMBOURINE"), SAGAT to h(RIQ, "SAGAT"))
    }
    private fun frame(low: String, high: String, soft: String, semis: Double = 0.0, dark: Double = 0.0, ring: Double = 0.0): Map<DrumSound, RecHit> {
        fun d(s: String, g: Double = 0.0) = h(FRAME, s, semis, g, ring, dark)
        return hand(d(low), d(high), d(soft, if (soft == high) -4.0 else 0.0), d(high, 1.0), h(RIQ, "ROLL", semis, 0.0, 0.0, 0.3), d("DAF_RING", -3.0))
    }
    private fun davul(semis: Double = 0.0, dark: Double = 0.0, ring: Double = 0.0): Map<DrumSound, RecHit> {
        fun d(s: String, g: Double = 0.0) = h(DAVUL, s, semis, g, ring, dark)
        return hand(d("DAVUL_DUM"), d("DAVUL_TEK"), d("TEK"), d("DAVUL_TEK", 1.0), d("ROLL"), h(RIQ, "RIQ_JINGLE", 0.0, -3.0)) + mapOf(DAVUL_DUM to d("DAVUL_DUM"), DAVUL_TEK to d("DAVUL_TEK"))
    }

    /** The clay darbuka was recorded from afar: tek and ka have about 10 dB less above 8 kHz than the slap, part of which was recorded close. */
    private val CLOSER = listOf(Biquad.shelf(5000.0, 8.0))
    private val JAZZ = "kit_jazz"; private val BRUSH = "kit_brush"; private val PERC = "percussion"; private val HANDS = "goblet_drums"; private val PIT = "orchestral_drums"
    /** Everything on the two drums: a tabla player has no jingles, so quick finger strokes stand in where other kits ring. */
    private fun tabla(): Map<DrumSound, RecHit> {
        fun t(s: String, gain: Double = 0.0) = h("kit_tabla", s, 0.0, gain)
        val ti = t("TI", -5.0); val ke = t("KE", -6.0)
        return hand(t("DUM"), t("TEK"), ti, t("SAK"), t("ROLL", -3.0), ti, t("OPEN")) + mapOf(
            RIQ_JINGLE to ti, TAMBOURINE to ti, SHAKER to ke, SAGAT to t("RING", -3.0), RIDE_BELL to t("RING", -3.0), DAF_DUM to t("DUM"), DAF_RING to t("OPEN"), BENDIR_DUM to t("DUM"), BENDIR_TAK to t("TEK"),
            DAVUL_DUM to t("DUM"), DAVUL_TEK to t("TIN"), BONGO_LOW to t("KA", -3.0), BONGO_HIGH to t("TIN"), COWBELL to t("RING"), CLAVE to t("TEK"), WOODBLOCK to ke, TRIANGLE to t("RING", -5.0), SLEIGH_BELLS to ke)
    }
    private fun h(pack: String, sound: String, semis: Double = 0.0, gain: Double = 0.0, ring: Double = 0.0, dark: Double = 0.0) = RecHit(pack, sound, semis.toFloat(), gain.toFloat(), ring.toFloat(), dark.toFloat())

    /** What every western kit shares: hand percussion, and an answer to each eastern stroke. */
    private val COMMON: Map<DrumSound, RecHit> = mapOf(
        CLAP to h(PERC, "CLAP"), SHAKER to h(PERC, "SHAKER"), TAMBOURINE to h(PERC, "TAMBOURINE"), COWBELL to h(PERC, "COWBELL"), CLAVE to h(PERC, "CLAVE"), WOODBLOCK to h(PERC, "WOODBLOCK"), TRIANGLE to h(PERC, "TRIANGLE"),
        CONGA_LOW to h(PERC, "CONGA_LOW"), CONGA_HIGH to h(PERC, "CONGA_HIGH"), CONGA_SLAP to h(PERC, "CONGA_SLAP"), BONGO_LOW to h(PERC, "BONGO_LOW"), BONGO_HIGH to h(PERC, "BONGO_HIGH"), GUIRO to h(PERC, "GUIRO"),
        CAJON_BASS to h(PERC, "CAJON_BASS"), CAJON_SLAP to h(PERC, "CAJON_SLAP"), SLEIGH_BELLS to h(PERC, "SLEIGH_BELLS"), SAGAT to h(RIQ, "SAGAT"), RIQ_JINGLE to h(RIQ, "RIQ_JINGLE"),
        DAF_RING to h(FRAME, "DAF_RING"), DAF_DUM to h(FRAME, "DAF_DUM"), BENDIR_DUM to h(FRAME, "BENDIR_DUM"), BENDIR_TAK to h(FRAME, "BENDIR_TAK"),
        DUM to h(DARB, "DUM"), TEK to h(DARB, "TEK"), KA to h(DARB, "KA"), SAK to h(DARB, "SAK"), ROLL to h(DARB, "ROLL"), DAVUL_DUM to h(DAVUL, "DAVUL_DUM"), DAVUL_TEK to h(DAVUL, "DAVUL_TEK"),
    )
    private fun jazz(semis: Double = 0.0, dark: Double = 0.0, ring: Double = 0.0): Map<DrumSound, RecHit> {
        fun d(s: String, g: Double = 0.0, more: Double = 0.0) = h(JAZZ, s, semis + more, g, ring, dark)
        return mapOf(KICK to d("KICK"), KICK_SOFT to d("KICK_SOFT"), SNARE to d("SNARE"), SNARE_GHOST to d("SNARE_GHOST"), RIM to d("RIM"), BRUSH_TAP to h(BRUSH, "BRUSH_TAP", semis), BRUSH_SWEEP to h(BRUSH, "BRUSH_SWEEP"),
            HAT_CLOSED to d("HAT_CLOSED"), HAT_OPEN to d("HAT_OPEN"), HAT_PEDAL to d("HAT_PEDAL"), RIDE to d("RIDE"), RIDE_BELL to d("RIDE_BELL"), CRASH to d("CRASH"), TOM_LOW to d("TOM_LOW"), TOM_MID to d("TOM_HIGH", 0.0, -3.0), TOM_HIGH to d("TOM_HIGH"))
    }
    private fun brush(semis: Double = 0.0, dark: Double = 0.0, ring: Double = 0.0): Map<DrumSound, RecHit> {
        fun d(s: String, g: Double = 0.0, more: Double = 0.0) = h(BRUSH, s, semis + more, g, ring, dark)
        return mapOf(KICK to d("KICK"), KICK_SOFT to d("KICK", -1.0), SNARE to d("SNARE"), SNARE_GHOST to d("SNARE_GHOST"), RIM to h(JAZZ, "RIM", semis), BRUSH_TAP to d("BRUSH_TAP"), BRUSH_SWEEP to d("BRUSH_SWEEP"),
            HAT_CLOSED to d("HAT_CLOSED"), HAT_OPEN to d("HAT_OPEN"), HAT_PEDAL to d("HAT_PEDAL"), RIDE to d("RIDE"), RIDE_BELL to d("RIDE", 0.0, 3.0), CRASH to d("CRASH"), TOM_LOW to d("TOM_LOW"), TOM_MID to d("TOM_MID"), TOM_HIGH to d("TOM_HIGH"))
    }

    private fun kit(id: String, source: String, base: Map<DrumSound, RecHit>, vararg own: Pair<DrumSound, RecHit>, eq: List<Biquad> = emptyList()) {
        val all = COMMON + base + own.toMap()
        map[id] = Rec(source, RecKitPatch(Array(DrumSound.entries.size) { all.getValue(DrumSound.entries[it]) }).also { it.body = eq })
    }

    private fun kits() {
        val shaker = h(PERC, "SHAKER"); val tamb = h(PERC, "TAMBOURINE")
        kit("kit_acoustic", "Recorded: drum kit played with sticks, tuned down a little, up to five dynamics", jazz(-1.5))
        kit("kit_jazz", "Recorded: small jazz kit played with sticks, many soft dynamics", jazz(1.0), RIDE to h(JAZZ, "RIDE", 0.0, 2.0), HAT_PEDAL to h(JAZZ, "HAT_PEDAL", 0.0, 3.0))
        kit("kit_brush", "Recorded: drum kit played with brushes, taps, sweeps and stirs", brush(), CLAP to h(BRUSH, "BRUSH_TAP"), BRUSH_SWEEP to h(BRUSH, "BRUSH_SWEEP", 0.0, 2.0))
        kit("kit_rods", "Recorded relative: the brushed kit with its loud dynamics and the stick kit's cross-stick, between both", brush(1.0), SNARE to h(BRUSH, "SNARE", 2.0, 1.0), KICK to h(JAZZ, "KICK_SOFT"))
        kit("kit_vintage", "Recorded: the stick kit tuned down, damped with cloth, dark", jazz(-3.0, 0.3, 260.0), RIDE to h(JAZZ, "RIDE", -2.0, 0.0, 1500.0, 0.3), CRASH to h(JAZZ, "CRASH", -2.0, 0.0, 1400.0, 0.3), HAT_OPEN to h(JAZZ, "HAT_OPEN", -2.0, 0.0, 600.0, 0.3))
        kit("kit_studio_big", "Recorded: the stick kit tuned low with its room", jazz(-4.0), SNARE to h(JAZZ, "SNARE", -2.0, 1.0), HAT_CLOSED to h(JAZZ, "HAT_CLOSED"), HAT_OPEN to h(JAZZ, "HAT_OPEN"), RIDE to h(JAZZ, "RIDE"), RIDE_BELL to h(JAZZ, "RIDE_BELL"), CRASH to h(JAZZ, "CRASH"))
        kit("kit_lofi", "Recorded: the stick kit, short, tuned down and dull, as from an old sampler", jazz(-2.5, 0.55, 330.0), eq = listOf(Biquad.lowpass(5200.0, 0.8), Biquad.highpass(45.0)))
        kit("kit_soft_perc", "Recorded: hands on small drums, shaker, triangle", brush(0.0, 0.2), KICK to h(PERC, "CAJON_BASS", -1.0, -1.0, 0.0, 0.3), KICK_SOFT to h(PERC, "CAJON_BASS", -1.0, -3.0, 0.0, 0.4), SNARE to h(PERC, "BONGO_LOW", 0.0, -1.0, 0.0, 0.2), SNARE_GHOST to h(PERC, "BONGO_HIGH", 0.0, -3.0, 0.0, 0.3), CLAP to h(JAZZ, "RIM"), CRASH to h(PERC, "TRIANGLE"), RIDE to shaker, HAT_CLOSED to shaker, HAT_PEDAL to h(PERC, "CABASA", 0.0, -3.0), HAT_OPEN to h(PERC, "CABASA"), TOM_LOW to h(PERC, "CONGA_LOW"), TOM_MID to h(PERC, "CONGA_HIGH"), TOM_HIGH to h(PERC, "BONGO_HIGH"))
        kit("kit_cajon", "Recorded: cajon in several dynamics, shaker on the side", brush(), KICK to h(PERC, "CAJON_BASS"), KICK_SOFT to h(PERC, "CAJON_BASS", 0.0, -2.0), SNARE to h(PERC, "CAJON_SLAP"), SNARE_GHOST to h(PERC, "CAJON_TIP"), CLAP to h(PERC, "CAJON_SLAP", 1.0), RIM to h(PERC, "CAJON_TIP", 1.0), BRUSH_TAP to h(PERC, "CAJON_TIP"), TOM_LOW to h(PERC, "CAJON_BASS", -2.0), HAT_CLOSED to shaker, HAT_PEDAL to h(PERC, "CABASA", 0.0, -3.0), HAT_OPEN to tamb, DUM to h(PERC, "CAJON_BASS"), TEK to h(PERC, "CAJON_SLAP"), KA to h(PERC, "CAJON_TIP"))
        kit("kit_latin", "Recorded: congas, tumba, bongos, shaker, claves, guiro and cowbell", jazz(), KICK to h(PERC, "CAJON_BASS"), KICK_SOFT to h(PERC, "CONGA_LOW"), SNARE to h(PERC, "CONGA_SLAP"), SNARE_GHOST to h(PERC, "BONGO_LOW", 0.0, -3.0), BRUSH_TAP to h(PERC, "BONGO_LOW", 0.0, -3.0), BRUSH_SWEEP to h(PERC, "GUIRO"), RIM to h(PERC, "CLAVE"), CLAP to h(PERC, "CONGA_SLAP"), HAT_CLOSED to shaker, HAT_PEDAL to h(PERC, "CABASA", 0.0, -3.0), HAT_OPEN to h(PERC, "GUIRO"), RIDE to h(PERC, "COWBELL"), RIDE_BELL to h(PERC, "COWBELL", 2.0), TOM_LOW to h(PERC, "CONGA_LOW"), TOM_MID to h(PERC, "CONGA_HIGH"), TOM_HIGH to h(PERC, "BONGO_HIGH"), DUM to h(PERC, "CONGA_LOW"), TEK to h(PERC, "CONGA_SLAP"), KA to h(PERC, "BONGO_HIGH", 0.0, -3.0), SAK to h(PERC, "CONGA_SLAP"))
        kit("kit_bossa", "Recorded: cross-stick, soft bass drum and small shaker", brush(1.0), KICK to h(JAZZ, "KICK_SOFT", 1.0, 0.0, 0.0, 0.2), SNARE to h(JAZZ, "RIM", 0.0, 3.0), CLAP to h(JAZZ, "RIM", 0.0, 2.0), BRUSH_TAP to h(JAZZ, "RIM"), HAT_CLOSED to shaker, HAT_PEDAL to h(PERC, "CABASA", 0.0, -3.0))
        kit("kit_afro", "Recorded: djembe, congas, shakers and bells", jazz(), KICK to h(HANDS, "DJEMBE_BASS"), KICK_SOFT to h(HANDS, "DJEMBE_BASS", 0.0, -2.0), SNARE to h(HANDS, "DJEMBE_SLAP"), SNARE_GHOST to h(HANDS, "DJEMBE_TONE", 0.0, -3.0), CLAP to h(PERC, "CLAP"), HAT_CLOSED to h(PERC, "CABASA"), HAT_PEDAL to shaker, HAT_OPEN to h(PERC, "SHAKER", -4.0), RIDE to h(PERC, "COWBELL", -3.0), RIDE_BELL to h(PERC, "COWBELL"), RIM to h(PERC, "LOG"), TOM_LOW to h(PERC, "CONGA_LOW", -2.0), TOM_MID to h(PERC, "CONGA_HIGH"), TOM_HIGH to h(HANDS, "DJEMBE_TONE"), DUM to h(HANDS, "DJEMBE_BASS"), TEK to h(HANDS, "DJEMBE_SLAP"), KA to h(HANDS, "DJEMBE_TONE", 0.0, -3.0))
        kit("kit_djembe", "Recorded: djembes and shakers", brush(), KICK to h(HANDS, "DJEMBE_BASS", -1.0), KICK_SOFT to h(HANDS, "DJEMBE_BASS", -1.0, -2.0), SNARE to h(HANDS, "DJEMBE_SLAP", 1.0), SNARE_GHOST to h(HANDS, "DJEMBE_TONE", 1.0, -3.0), RIM to h(HANDS, "DJEMBE_TONE", 2.0), HAT_CLOSED to shaker, HAT_PEDAL to shaker, HAT_OPEN to h(PERC, "CABASA"), TOM_LOW to h(HANDS, "DJEMBE_BASS", -3.0), TOM_MID to h(HANDS, "DJEMBE_TONE", -2.0), TOM_HIGH to h(HANDS, "DJEMBE_TONE", 3.0), DUM to h(HANDS, "DJEMBE_BASS"), TEK to h(HANDS, "DJEMBE_SLAP"), KA to h(HANDS, "DJEMBE_TONE", 0.0, -3.0), SAK to h(HANDS, "DJEMBE_SLAP", 2.0))
        kit("kit_folk", "Recorded: big drum for the foot, hand claps, tambourine", brush(), KICK to h(PIT, "KICK", 5.0, 0.0, 420.0, 0.2), KICK_SOFT to h(PIT, "KICK", 5.0, -2.0, 420.0, 0.3), SNARE to h(PERC, "CLAP"), HAT_CLOSED to shaker, HAT_OPEN to tamb, RIDE to tamb)
        val pit = mapOf(KICK to h(PIT, "KICK"), KICK_SOFT to h(PIT, "KICK", 0.0, -2.0, 0.0, 0.2), SNARE to h(PIT, "SNARE"), SNARE_GHOST to h(PIT, "SNARE", 0.0, -2.0, 0.0, 0.15), RIM to h(PIT, "SNARE_OFF"), CRASH to h(PIT, "CLASH"), HAT_CLOSED to h(PERC, "TRIANGLE", 0.0, 0.0, 300.0), HAT_OPEN to h(PERC, "TRIANGLE"), RIDE to h(PIT, "CYMBAL"), RIDE_BELL to h(PERC, "TRIANGLE"), TOM_LOW to h(PIT, "TOM_LOW"), TOM_MID to h(PIT, "TOM_HIGH", -2.0), TOM_HIGH to h(PIT, "TOM_HIGH", 1.0))
        kit("kit_orchestral", "Recorded: concert bass drum, snare drum, cymbals and triangle", brush() + pit)
        kit("kit_march", "Recorded: rope-tension field drums and bass drum", brush() + pit, KICK to h(PIT, "KICK", 4.0, 0.0, 380.0), SNARE to h(PIT, "FIELD"), SNARE_GHOST to h(PIT, "FIELD", 0.0, -3.0), RIM to h(PIT, "FIELD_OFF"), HAT_CLOSED to h(PIT, "FIELD_HIGH", 0.0, -2.0), HAT_PEDAL to h(PIT, "FIELD_OFF", 0.0, -4.0))
        kit("kit_kids", "Recorded: woodblocks, small drums, triangle", brush(4.0), KICK to h(PERC, "BONGO_LOW", -2.0), KICK_SOFT to h(PERC, "BONGO_LOW", -2.0, -2.0), SNARE to h(PERC, "WOODBLOCK", 0.0, 3.0), SNARE_GHOST to h(PERC, "WOODBLOCK", 3.0), HAT_CLOSED to h(PERC, "SHAKER", 3.0), RIDE to h(PERC, "TRIANGLE"), TOM_LOW to h(PERC, "BONGO_LOW", 1.0), TOM_MID to h(PERC, "BONGO_HIGH"), TOM_HIGH to h(PERC, "BONGO_HIGH", 3.0), CRASH to h(PERC, "TRIANGLE"))
        val bells = h(PERC, "SLEIGH_BELLS")
        kit("kit_sleigh", "Recorded: sleigh bells, brushes and a soft bass drum", brush(0.0, 0.15), KICK to h(JAZZ, "KICK_SOFT", 0.0, 0.0, 0.0, 0.3), HAT_CLOSED to bells, HAT_OPEN to bells, RIDE to bells, SHAKER to bells, TAMBOURINE to bells)
        kit("kit_darbuka", "Recorded: clay darbuka: dum, tek, ka and sak, three dynamics; middle layer and some takes made from the recorded ones; treble raised by an equaliser, because the microphone stood far away", darbuka(), eq = CLOSER)
        kit("kit_tabla", "Recorded: tabla, single strokes of professional players: open, closed and rim strokes with several takes, one dynamic", tabla())
        kit("kit_darbuka_metal", "Recorded relative: the darbuka tuned up, treble raised", darbuka(2.0), eq = listOf(Biquad.shelf(2500.0, 4.0)))
        kit("kit_doholla", "Recorded relative: the darbuka tuned down by a fourth, the size of a doholla", darbuka(-5.0, 0.1), eq = listOf(boom(90.0, 2.0)))
        kit("kit_tombak", "Recorded relative: the darbuka a little lower and duller, towards a wooden shell", darbuka(-1.5, 0.3, 420.0), eq = listOf(boom(320.0, 2.5)))
        kit("kit_riq", "Recorded relative: frame drum with jingles and headed tambourine, tuned towards a riq", riq())
        kit("kit_riq_soft", "Recorded relative: the same jingled drum, darker and short, jingles held back", riq(-1.5, 0.45, 170.0))
        kit("kit_mazhar", "Recorded relative: the jingled frame drum tuned down to the size of a mazhar", riq(-5.0, 0.0), eq = listOf(boom(120.0, 2.5)))
        kit("kit_sagat", "Recorded relative: finger cymbals over the jingled frame drum", riq(1.0, 0.3), HAT_CLOSED to h(RIQ, "SAGAT"), RIDE to h(RIQ, "SAGAT"), RIQ_JINGLE to h(RIQ, "SAGAT"), HAT_OPEN to h(RIQ, "SAGAT"))
        kit("kit_frame_drums", "Recorded: large and small frame drums played with the hands", frame("DUM", "TEK", "KA"))
        kit("kit_bendir", "Recorded: frame drum, the buzz of the snares under its skin modelled", frame("BENDIR_DUM", "BENDIR_TAK", "BENDIR_TAK"))
        kit("kit_daf", "Recorded: large frame drum with the rings of another frame drum laid over its strokes", frame("DAF_DUM", "DAF_RING", "KA"))
        kit("kit_tar_frame", "Recorded relative: the large frame drum tuned down", frame("DUM", "TEK", "KA", -3.5, 0.15), eq = listOf(boom(75.0, 2.0)))
        kit("kit_khaliji", "Recorded relative: frame drums tuned up and short, towards mirwas and tar", frame("DUM", "TEK", "KA", 4.0, 0.0, 300.0), SAK to h(DARB, "SAK", -1.0), CLAP to h(PERC, "CLAP"))
        kit("kit_davul", "Recorded relative: built from a bass drum, a frame drum and a stick; no recording of a davul", davul())
        kit("kit_dohol", "Recorded relative: the same two-headed drum lower and drier", davul(-3.0, 0.2, 420.0))
        kit("kit_takht", "Recorded: darbuka, jingled frame drum and frame drum together", darbuka(), KA to h(RIQ, "KA"), SNARE_GHOST to h(RIQ, "KA"), DAF_DUM to h(FRAME, "DAF_DUM"), TOM_LOW to h(FRAME, "DUM"), CONGA_LOW to h(FRAME, "DUM"), CRASH to h(RIQ, "TAMBOURINE"), HAT_CLOSED to h(RIQ, "RIQ_JINGLE"), RIDE to h(RIQ, "KA"), RIQ_JINGLE to h(RIQ, "RIQ_JINGLE"), eq = listOf(Biquad.shelf(5000.0, 4.0)))
        kit("kit_mizrahi_stage", "Recorded: darbuka tuned up a little, over the kick, claps and hats of a studio kit", darbuka(1.2), KICK to h(JAZZ, "KICK", -3.0, 1.0, 260.0), KICK_SOFT to h(JAZZ, "KICK", -3.0, -1.0, 260.0), SNARE to h(PERC, "CLAP"), CLAP to h(PERC, "CLAP"), HAT_CLOSED to h(JAZZ, "HAT_CLOSED"), HAT_OPEN to h(JAZZ, "HAT_OPEN", 0.0, 0.0, 300.0), RIDE to h(JAZZ, "RIDE"), CRASH to h(JAZZ, "CRASH"))
        rec("timpani", "Recorded: kettledrums in three dynamics", RecPatch("timpani"), width = 0.1)
    }

    // Last, because the tables above are values the kits need.
    init { keys(); strings(); winds(); brass(); plucked(); basses(); bells(); eastern(); kits() }
}
