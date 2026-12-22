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
        "accordion", "harp", "folk_harp", "bagpipe", "vibraphone", "vibraphone_bowed", "marimba", "balafon", "xylophone", "glockenspiel", "tubular_bells", "hand_chimes", "kalimba", "mbira", "handpan", "wine_glass", "timpani", "santur")
    private val WOW = 0.7f
    private fun air(db: Double) = listOf(Biquad.shelf(3200.0, db))
    private fun boom(hz: Double, db: Double) = Biquad.peak(hz, 1.0, db)

    private fun keys() {
        rec("grand_piano", "Recorded: Steinway B grand piano, 43 notes in three dynamics with key releases", RecPatch("grand_steinway"))
        rec("soft_piano", "Recorded: Kawai grand piano, only the three quietest dynamics", RecPatch("grand_soft"))
        rec("felt_piano", "Recorded: the quietest dynamics of a Kawai grand, damped further by a filter as a felt strip would", RecPatch("grand_soft", loud = 0.5f, dark = 0.42f, releaseMs = 260f), body = listOf(boom(220.0, 2.0)))
    }

    private fun strings() {
        rec("violin", "Recorded: solo violin with the player's own vibrato, short bows and tremolo", RecPatch("violin", held = true), width = 0.1)
        rec("violin_romantic", "Recorded: the solo violin with wide slides and slower changes of bow, warmer", RecPatch("violin", held = true, bigger = 2f, dark = 0.3f, vibCents = 13f, glideMs = 150f, attackMs = 45f, releaseMs = 260f), width = 0.1, body = listOf(boom(420.0, 3.0)))
        rec("violin_mute", "Recorded: the solo violin behind a filter that does what the mute does", RecPatch("violin", held = true, loud = 0.5f, dark = 0.42f, attackMs = 25f), width = 0.1)
        rec("violin_ponticello", "Recorded: the solo violin, thinned and sharpened towards the sound near the bridge", RecPatch("violin", held = true, soft = 0.3f), width = 0.1, body = listOf(Biquad.highpass(620.0, 0.6), Biquad.shelf(3000.0, 7.0)))
        rec("fiddle", "Recorded: the solo violin with quick bows, nasal and dry", RecPatch("violin", held = true, soft = 0.4f, attackMs = 2f, releaseMs = 90f, glideMs = 45f), body = listOf(boom(1100.0, 3.5), Biquad.highpass(260.0)))
        rec("violin_pizz", "Recorded: solo violin, plucked", RecPatch("violin", only = "pluck"))
        rec("cello", "Recorded: solo cello in three dynamics", RecPatch("cello", held = true), width = 0.08)
        rec("cello_soft", "Recorded: the solo cello, quiet dynamics only, darkened as by a mute", RecPatch("cello", held = true, loud = 0.5f, dark = 0.35f, attackMs = 40f), width = 0.08)
        rec("viola_da_gamba", "Recorded relative: the solo cello without vibrato, taken from lower strings to sound smaller", RecPatch("cello", held = true, bigger = -3f, vibCents = 2f, loud = 0.7f), width = 0.1, body = listOf(boom(900.0, 2.5), Biquad.highpass(90.0)))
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
    }

    private fun winds() {
        rec("flute", "Recorded: orchestral flute with the player's vibrato, straight and short notes", RecPatch("flute", held = true), width = 0.06)
        rec("flute_wood", "Recorded relative: the orchestral flute without vibrato, darkened towards a wooden bore", RecPatch("flute", held = true, only = "sustain", bigger = 2f, dark = 0.2f, vibCents = 3f, glideMs = 35f), body = listOf(boom(700.0, 2.5)))
        rec("clarinet", "Recorded: B-flat clarinet", RecPatch("clarinet", held = true), width = 0.06)
    }

    private fun brass() {
    }

    private fun plucked() {
        rec("nylon_guitar", "Recorded: classical guitar, every semitone in three dynamics", RecPatch("nylon_guitar"), width = 0.08)
        rec("nylon_bright", "Recorded: the classical guitar played hard, brighter and drier, as flamenco players like it", RecPatch("nylon_guitar", soft = 0.5f, damp = 7f), width = 0.08, body = listOf(Biquad.shelf(2400.0, 5.0), boom(230.0, 2.0)))
        rec("nylon_soft", "Recorded: the classical guitar in its quiet dynamics, darkened", RecPatch("nylon_guitar", loud = 0.5f, dark = 0.32f), width = 0.08)
        rec("lute", "Recorded relative: the classical guitar taken from three semitones below, in pairs of strings", RecPatch("nylon_guitar", bigger = -3f, loud = 0.7f, double = 3.5f, damp = 4f), body = listOf(boom(700.0, 2.5), Biquad.highpass(100.0)))
    }

    private fun basses() {
        rec("upright_bass", "Recorded: 1958 double bass, plucked, four dynamics with four takes each", RecPatch("upright_bass"))
        rec("jazz_bass_soft", "Recorded: the double bass in its softer dynamics, rounded, long slides", RecPatch("upright_bass", loud = 0.55f, dark = 0.45f, glideMs = 130f, releaseMs = 220f))
        rec("guitarron", "Recorded relative: the double bass taken from five semitones below, shorter", RecPatch("upright_bass", bigger = -5f, damp = 10f), body = listOf(boom(180.0, 3.0), Biquad.highpass(55.0)))
    }

    private fun bells() {
        rec("vibraphone", "Recorded: vibraphone with soft and hard mallets, motor added", RecPatch("vibraphone", loud = 0.7f), width = 0.2, motion = Motion(4.6, 0.35f, 0.15f))
        rec("vibraphone_dry", "Recorded: vibraphone with the harder mallets, motor off", RecPatch("vibraphone", soft = 0.6f), width = 0.2, body = listOf(Biquad.shelf(2200.0, 5.0)))
    }

    /** Middle Eastern strings. */
    private fun eastern() {
        rec("oud", "Recorded relative: built from real plucked strings of other instruments, shaped to measurements of an oud; no recording of an oud", RecPatch("oud_built"), width = 0.05)
        rec("oud_soft", "Recorded relative: the same built oud in its softer strokes, darker", RecPatch("oud_built", loud = 0.5f, dark = 0.35f, vibCents = 12f), width = 0.05, body = listOf(boom(180.0, 2.0)))
        rec("oud_turkish", "Recorded relative: the built oud taken from two semitones below, smaller and brighter", RecPatch("oud_built", bigger = -2f, soft = 0.3f, tremoloHz = 13f), width = 0.05, body = listOf(boom(900.0, 2.0), Biquad.shelf(2600.0, 3.5)))
        rec("oud_bass", "Recorded relative: the built oud lowered by an octave", RecPatch("oud_built", bigger = 12f, dark = 0.1f), body = listOf(boom(120.0, 2.0)))
        rec("qanun", "Recorded relative: real zither strings (dan tranh), three to a note as on a qanun, with its skin panels modelled; no recording of a qanun", RecPatch("qanun"), width = 0.12)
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

    private val JAZZ = "kit_jazz"; private val BRUSH = "kit_brush"; private val PERC = "percussion"; private val HANDS = "goblet_drums"; private val PIT = "orchestral_drums"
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
        kit("kit_darbuka", "Recorded: clay darbuka: dum, tek, ka and sak, three dynamics; middle layer and some takes made from the recorded ones", darbuka())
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
        kit("kit_takht", "Recorded: darbuka, jingled frame drum and frame drum together", darbuka(), KA to h(RIQ, "KA"), SNARE_GHOST to h(RIQ, "KA"), DAF_DUM to h(FRAME, "DAF_DUM"), TOM_LOW to h(FRAME, "DUM"), CONGA_LOW to h(FRAME, "DUM"), CRASH to h(RIQ, "TAMBOURINE"), HAT_CLOSED to h(RIQ, "RIQ_JINGLE"), RIDE to h(RIQ, "KA"), RIQ_JINGLE to h(RIQ, "RIQ_JINGLE"))
        kit("kit_mizrahi_stage", "Recorded: darbuka tuned up a little, over the kick, claps and hats of a studio kit", darbuka(1.2), KICK to h(JAZZ, "KICK", -3.0, 1.0, 260.0), KICK_SOFT to h(JAZZ, "KICK", -3.0, -1.0, 260.0), SNARE to h(PERC, "CLAP"), CLAP to h(PERC, "CLAP"), HAT_CLOSED to h(JAZZ, "HAT_CLOSED"), HAT_OPEN to h(JAZZ, "HAT_OPEN", 0.0, 0.0, 300.0), RIDE to h(JAZZ, "RIDE"), CRASH to h(JAZZ, "CRASH"))
    }

    // Last, because the tables above are values the kits need.
    init { keys(); strings(); winds(); brass(); plucked(); basses(); bells(); eastern(); kits() }
}
