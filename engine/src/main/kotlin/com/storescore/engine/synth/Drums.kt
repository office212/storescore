package com.storescore.engine.synth

import com.storescore.engine.model.DrumSound
import com.storescore.engine.model.DrumSound.*
import com.storescore.engine.model.Rng

internal enum class KickType { ACOUSTIC, DAMPED, ANALOG_LONG, ANALOG_PUNCH, SOFT, CONCERT, STOMP }
internal enum class SnareType { WIRES, BRUSH, DAMPED, ANALOG, GATED, FIELD, RODS, STICK }
internal enum class HatType { BRONZE, DARK, ANALOG, SHAKEN, TICK }

/**
 * A hand drum: the goblet family, frame drums and their cousins differ in the low air tone of the centre stroke,
 * the ringing of the rim stroke and what rattles along.
 */
internal class Hand(
    val dum: Double, val dumT: Double, val drop: Double = 1.35,
    val tek: Double, val tekT: Double, val ring: Double = 1.0, val snap: Double = 4200.0,
    val jingle: Double = 0.0, val snare: Double = 0.0, val body: Double = 0.4,
)

internal class Kit(
    val tune: Double = 1.0, val decay: Double = 1.0, val bright: Double = 1.0,
    val kick: KickType = KickType.ACOUSTIC, val kickHz: Double = 58.0, val kickT: Double = 0.38,
    val snare: SnareType = SnareType.WIRES, val snareHz: Double = 190.0, val snareT: Double = 0.17,
    val hat: HatType = HatType.BRONZE,
    val hand: Hand = CLAY,
    val lowpass: Double = 0.0, val drive: Double = 0.0, val room: Double = 0.0,
    val map: Map<DrumSound, DrumSound> = WESTERN,
    val trim: Map<DrumSound, Double> = emptyMap(),
) {
    /** Peak level of the finished kit relative to its automatic levelling is set per sound, as a mixer would. */
    fun hit(id: String, ordinal: Int, v: Double, variant: Int): LazySample {
        val asked = DrumSound.entries[Math.floorMod(ordinal, DrumSound.entries.size)]
        val sound = map[asked] ?: asked
        // Metal keeps its own fixed modes from hit to hit; only the excitation varies.
        val s = Strike(Rng.derive(Rng.derive(0xD12, id), sound.ordinal.toLong(), variant.toLong()))
        val fixed = Rng(Rng.derive(Rng.derive(0xD13, id), sound.ordinal.toLong()))
        s.attackMs = 0.35; s.maxSec = 3.2
        val wobble = 1 + 0.011 * s.rng.gaussian()
        Hit(this, s, fixed, v, tune * wobble, variant).play(sound)
        if (room > 0) s.noise(900.0 * bright, 0.5, room * 0.5, 0.35 * decay, 0.012)
        s.squash = 0.33 + 0.6 * drive
        if (lowpass > 0) s.filters += Biquad.lowpass(lowpass, 0.8)
        s.level = db(LEVEL[sound.ordinal] + (trim[sound] ?: 0.0) + (if (asked != sound && asked in QUIET) -4.0 else 0.0) + 0.8 * s.rng.gaussian() * 0.6)
        return LazySample(s)
    }

    companion object {
        const val VARIANTS = 4
        const val LAYERS = 3
        val CLAY = Hand(dum = 98.0, dumT = 0.42, tek = 410.0, tekT = 0.17, ring = 0.8, snap = 3800.0, body = 0.5)

        private val QUIET = setOf(SNARE_GHOST, KA, HAT_PEDAL, BRUSH_TAP, KICK_SOFT)
        /** Loudness of each sound against the kick at equal velocity, dB. Soft backgrounds, never harsh tops. */
        private val LEVEL = DoubleArray(DrumSound.entries.size) {
            when (DrumSound.entries[it]) {
                KICK, DUM, DAVUL_DUM, CAJON_BASS -> 0.0
                KICK_SOFT, DAF_DUM, BENDIR_DUM -> -1.0
                SNARE, CLAP -> -2.5
                TEK, CAJON_SLAP, CONGA_SLAP -> -3.0
                TOM_LOW, TOM_MID, TOM_HIGH, CONGA_LOW, CONGA_HIGH -> -2.5
                BONGO_LOW, BONGO_HIGH, SAK, BENDIR_TAK, DAVUL_TEK -> -4.5
                RIM, BRUSH_TAP, KA, ROLL, WOODBLOCK, CLAVE, COWBELL -> -7.0
                SNARE_GHOST, BRUSH_SWEEP, CRASH, DAF_RING, GUIRO -> -9.0
                RIDE, RIDE_BELL, HAT_OPEN, TAMBOURINE, RIQ_JINGLE -> -10.0
                HAT_CLOSED, SHAKER, SLEIGH_BELLS, SAGAT, TRIANGLE -> -11.5
                HAT_PEDAL -> -15.0
            }
        }

        /** Linear mix level of a sound inside a kit. */
        fun level(ordinal: Int): Float = LINEAR[ordinal]
        private val LINEAR = FloatArray(DrumSound.entries.size) { db(LEVEL[it]).toFloat() }

        fun place(ordinal: Int): Float = when (DrumSound.entries[Math.floorMod(ordinal, DrumSound.entries.size)]) {
            HAT_CLOSED, HAT_OPEN, HAT_PEDAL -> 0.30f
            RIDE, RIDE_BELL, TRIANGLE, SAGAT -> -0.32f
            CRASH, TAMBOURINE, SLEIGH_BELLS, RIQ_JINGLE -> 0.22f
            SHAKER, GUIRO -> -0.28f
            TOM_HIGH, BONGO_HIGH, CONGA_HIGH, CONGA_SLAP -> 0.18f
            TOM_LOW, BONGO_LOW, CONGA_LOW -> -0.16f
            CLAVE, WOODBLOCK, COWBELL -> 0.25f
            KA, BENDIR_TAK, DAVUL_TEK -> 0.10f
            TEK, SAK, ROLL -> -0.08f
            else -> 0f
        }

        /** Western kits answer eastern strokes with their nearest drum. */
        val WESTERN = mapOf(
            DUM to TOM_LOW, TEK to RIM, KA to SNARE_GHOST, SAK to RIM, ROLL to SNARE_GHOST, RIQ_JINGLE to TAMBOURINE, DAF_DUM to KICK_SOFT,
            DAF_RING to TAMBOURINE, BENDIR_DUM to TOM_LOW, BENDIR_TAK to RIM, SAGAT to TRIANGLE, DAVUL_DUM to KICK, DAVUL_TEK to SNARE_GHOST,
        )
        val LATIN = mapOf(
            KICK to CAJON_BASS, KICK_SOFT to CONGA_LOW, SNARE to CONGA_SLAP, SNARE_GHOST to BONGO_LOW, BRUSH_TAP to BONGO_LOW, BRUSH_SWEEP to GUIRO,
            RIM to CLAVE, CLAP to CONGA_SLAP, HAT_CLOSED to SHAKER, HAT_PEDAL to SHAKER, HAT_OPEN to GUIRO, RIDE to COWBELL, RIDE_BELL to COWBELL,
            TOM_LOW to CONGA_LOW, TOM_MID to CONGA_HIGH, TOM_HIGH to BONGO_HIGH, DUM to CONGA_LOW, TEK to CONGA_SLAP, KA to BONGO_HIGH, SAK to CONGA_SLAP,
            ROLL to BONGO_HIGH, RIQ_JINGLE to SHAKER, DAF_DUM to CONGA_LOW, DAF_RING to SHAKER, BENDIR_DUM to CONGA_LOW, BENDIR_TAK to CONGA_SLAP,
            SAGAT to TRIANGLE, DAVUL_DUM to CAJON_BASS, DAVUL_TEK to BONGO_HIGH,
        )
        /** Hand-drum kits answer a western groove with their own strokes. */
        val EASTERN = mapOf(
            KICK to DUM, KICK_SOFT to DUM, SNARE to TEK, SNARE_GHOST to KA, RIM to KA, CLAP to SAK, BRUSH_TAP to KA, BRUSH_SWEEP to ROLL,
            HAT_CLOSED to RIQ_JINGLE, HAT_OPEN to RIQ_JINGLE, HAT_PEDAL to KA, RIDE to RIQ_JINGLE, RIDE_BELL to SAGAT, CRASH to DAF_RING,
            TOM_LOW to DUM, TOM_MID to SAK, TOM_HIGH to TEK, SHAKER to RIQ_JINGLE, TAMBOURINE to RIQ_JINGLE, COWBELL to SAGAT, CLAVE to SAK,
            WOODBLOCK to KA, TRIANGLE to SAGAT, CONGA_LOW to DUM, CONGA_HIGH to TEK, CONGA_SLAP to SAK, BONGO_LOW to KA, BONGO_HIGH to TEK,
            GUIRO to ROLL, CAJON_BASS to DUM, CAJON_SLAP to SAK, SLEIGH_BELLS to RIQ_JINGLE,
        )
    }
}

/** One stroke. Frequencies follow published modes of round membranes, cymbals and wooden boxes. */
private class Hit(val k: Kit, val s: Strike, val fixed: Rng, val v: Double, val tune: Double, val variant: Int) {
    private val r = s.rng
    private val dec = k.decay
    private val br = k.bright * (0.62 + 0.5 * v)
    private fun u(lo: Double, hi: Double) = lo + (hi - lo) * r.nextDouble()
    private fun fx(lo: Double, hi: Double) = lo + (hi - lo) * fixed.nextDouble()

    /** Round membrane: high modes die quickly; [edge] moves the energy from the fundamental to the rim modes. */
    private fun skin(f: Double, t: Double, edge: Double, a: Double = 1.0, damp: Double = 1.0) {
        for ((i, m) in MODES.withIndex()) {
            val lvl = a * (if (i == 0) 1.05 - edge else (0.16 + edge) * pw(i.toDouble(), -0.55 + 0.35 * edge)) * u(0.75, 1.2)
            s.partial(f * m * fx(0.992, 1.008), lvl, t / (1 + damp * 0.55 * i), u(0.0, 0.6))
        }
    }

    private fun metal(n: Int, lo: Double, hi: Double, t: Double, a: Double = 1.0, tilt: Double = 0.3, spread: Double = 0.5) {
        for (i in 0 until n) {
            val x = (i + fx(0.0, 1.0)) / n
            val f = lo * pw(hi / lo, x)
            s.partial(f, a * pw(f / lo, -tilt) * fx(0.4, 1.0) * u(0.7, 1.2), t * fx(1 - spread, 1 + spread) * pw(f / lo, -0.45), u(0.0, 6.2))
        }
    }

    fun play(sound: DrumSound) {
        when (sound) {
            KICK -> kick(1.0)
            KICK_SOFT -> kick(0.35)
            SNARE -> snare(false)
            SNARE_GHOST -> snare(true)
            RIM -> { s.partial(1720 * tune, 1.0, 0.055, 0.4); s.partial(2480 * tune, 0.5, 0.04); s.partial(505 * tune, 0.55, 0.08); s.noise(3300 * br, 1.0, 0.35, 0.02) }
            CLAP -> clap()
            BRUSH_TAP -> { skin(k.snareHz * tune, 0.12 * dec, 0.15, 0.6); s.noise(2300 * br, 0.7, 0.8, 0.09 * dec, 0.002); s.noise(5600 * br, 0.8, 0.3, 0.05, 0.003, density = 9000.0) }
            BRUSH_SWEEP -> {
                val t = u(0.9, 1.15)
                s.noise(2700 * br * u(0.92, 1.08), 0.6, 1.0, 0.16, 0.085 * t, density = 14000.0, hold = 0.05)
                s.noise(5200 * br, 0.9, 0.35, 0.14, 0.11 * t, density = 9000.0, hold = 0.03)
                s.noise(480.0, 1.0, 0.25, 0.12, 0.07)
            }
            HAT_CLOSED -> hat(0.075, 1.0)
            HAT_PEDAL -> hat(0.045, 0.62)
            HAT_OPEN -> hat(0.42, 0.95)
            RIDE -> { metal(26, 420 * tune, 8200 * br, 2.0 * dec, 1.0, 0.15); metal(5, 2600 * tune, 5200.0, 0.35, 0.9, 0.0); s.noise(5200 * br, 1.3, 0.35, 0.03) ; s.noise(6500 * br, 0.7, 0.20, 0.8 * dec, 0.004) }
            RIDE_BELL -> { for ((i, m) in doubleArrayOf(1.0, 1.51, 2.07, 2.92, 4.1, 5.6).withIndex()) s.partial(760 * tune * m * fx(0.99, 1.01), 1.0 / (1 + 0.35 * i), 1.8 * dec / (1 + 0.25 * i), u(0.0, 3.0)); metal(14, 1200.0, 8000 * br, 1.0, 0.5) }
            CRASH -> { for (i in 0 until 30) { val f = fx(0.0, 1.0).let { 320 * pw(9000 * br / 320, it) }; s.rising(f, fx(0.4, 1.0), 0.05, 2.4 * dec * pw(f / 320, -0.4), u(0.0, 6.0)) }; s.noise(5200 * br, 0.5, 0.9, 1.5 * dec, 0.006); s.noise(2300.0, 0.6, 0.5, 0.8 * dec, 0.004) }
            TOM_LOW -> tom(84.0, 0.55)
            TOM_MID -> tom(118.0, 0.46)
            TOM_HIGH -> tom(162.0, 0.38)
            SHAKER -> {
                val a = u(0.018, 0.034)
                s.noise(6100 * br * u(0.94, 1.06), 1.7, 1.0, 0.07 * dec, a, density = 3200.0)
                s.noise(3900 * br, 1.4, 0.4, 0.06 * dec, a, density = 2200.0)
                s.noise(9000 * br, 1.2, 0.35, 0.05, a + 0.004, density = 3000.0)
            }
            TAMBOURINE -> { jingle(1.0, 0.30 * dec, 7000 * br); jingle(0.5, 0.22 * dec, 9800 * br, u(0.012, 0.022)); s.noise(420.0, 1.0, 0.25, 0.05) }
            COWBELL -> { for ((i, f) in doubleArrayOf(562.0, 845.0, 1370.0, 2060.0, 3150.0).withIndex()) s.partial(f * tune, doubleArrayOf(1.0, 0.95, 0.35, 0.3, 0.15)[i], doubleArrayOf(0.34, 0.26, 0.12, 0.09, 0.05)[i]); s.noise(2600.0, 1.0, 0.2, 0.015) }
            CLAVE -> { s.partial(2430 * tune, 1.0, 0.085, 0.3); s.partial(2430 * 2.72 * tune, 0.12, 0.02); s.noise(3500.0, 1.5, 0.15, 0.008) }
            WOODBLOCK -> { s.partial(910 * tune, 1.0, 0.075); s.partial(1490 * tune, 0.55, 0.05); s.partial(2700 * tune, 0.25, 0.03); s.noise(1900.0, 1.0, 0.25, 0.012) }
            TRIANGLE -> { for (m in doubleArrayOf(1.0, 2.41, 3.05, 3.92, 4.8, 6.1)) s.partial(1310 * tune * m, fx(0.4, 1.0) * (if (m == 1.0) 0.35 else 0.8), 2.6 * dec / (0.7 + 0.25 * m), u(0.0, 6.0)); s.noise(8000.0, 1.0, 0.12, 0.01) }
            CONGA_LOW -> conga(158.0, 0.36, 0.12)
            CONGA_HIGH -> conga(218.0, 0.28, 0.16)
            CONGA_SLAP -> { skin(330 * tune, 0.09, 0.75, 1.0, 0.5); s.noise(2500 * br, 0.8, 0.9, 0.035); s.noise(4600 * br, 1.0, 0.4, 0.02) }
            BONGO_LOW -> conga(318.0, 0.17, 0.25)
            BONGO_HIGH -> conga(432.0, 0.13, 0.32)
            GUIRO -> {
                val n = 9
                for (i in 0 until n) s.noise((2600 + 170 * i) * br, 2.6, 0.55 + 0.4 * (i + 1) / n, 0.016, 0.0008, at = i * 0.0125 * u(0.9, 1.1))
                s.partial(1300.0, 0.1, 0.1)
            }
            CAJON_BASS -> { s.sweep(112 * tune, 74 * tune, 0.02, 1.0, 0.26 * dec); skin(148 * tune, 0.12, 0.3, 0.45); s.noise(420.0, 0.8, 0.35, 0.05); s.noise(3000 * br, 0.8, 0.10 * v, 0.03) }
            CAJON_SLAP -> { skin(235 * tune, 0.10, 0.5, 0.7); s.noise(1500 * br, 0.7, 0.7, 0.06); s.noise(4300 * br, 0.8, 0.75, 0.085, 0.001, density = 5000.0) }
            SLEIGH_BELLS -> {
                metal(22, 2900 * tune, 9500 * br, 0.30 * dec, 1.0, 0.0)
                for (i in 0 until 5) s.noise(u(4200.0, 7600.0) * br, 4.5, 0.55, 0.11 * dec, 0.001, at = i * u(0.010, 0.022), density = 2500.0)
            }
            DUM -> dum()
            TEK -> tek(1.0, 1.0)
            KA -> tek(0.72, 0.62)
            SAK -> { val h = k.hand; skin(h.tek * 0.82 * tune, 0.05, 0.8, 1.0, 0.4); s.noise(1500 * br, 0.8, 0.75, 0.035); s.noise(h.snap * br, 0.9, 0.55, 0.022); if (h.jingle > 0) jingle(h.jingle * 0.5, 0.06, 7200 * br) }
            ROLL -> roll()
            RIQ_JINGLE -> { jingle(1.0, 0.16 * dec, 6400 * br); jingle(0.45, 0.13 * dec, 9200 * br, u(0.008, 0.016)); s.noise(700.0, 1.0, 0.12, 0.03) }
            DAF_DUM -> { drop(78.0, 0.55, 1.25); skin(112 * tune, 0.24, 0.28, 0.5); s.noise(300.0, 0.8, 0.22, 0.05); jingle(0.10, 0.35, 4300 * br, 0.006) }
            DAF_RING -> { jingle(1.0, 0.42 * dec, 4300 * br); jingle(0.7, 0.36 * dec, 5900 * br, u(0.01, 0.02)); skin(190 * tune, 0.12, 0.6, 0.6) }
            BENDIR_DUM -> { drop(88.0, 0.40, 1.2); skin(128 * tune, 0.2, 0.3, 0.5); s.noise(1700 * br, 0.7, 0.24, 0.24, 0.004, density = 1400.0) }
            BENDIR_TAK -> { skin(325 * tune, 0.14, 0.7); s.noise(2300 * br, 0.8, 0.45, 0.03); s.noise(1900 * br, 0.7, 0.35, 0.16, 0.003, density = 1500.0) }
            SAGAT -> { for (d in doubleArrayOf(1.0, 1.0075)) for ((i, m) in doubleArrayOf(1.0, 1.96, 2.74, 3.81).withIndex()) s.partial(2350 * tune * d * m, doubleArrayOf(0.8, 1.0, 0.6, 0.35)[i], 0.75 * dec / (1 + 0.3 * i), u(0.0, 6.0)); s.noise(6800.0, 1.4, 0.2, 0.012) }
            DAVUL_DUM -> { drop(62.0, 0.62, 1.45); skin(96 * tune, 0.28, 0.25, 0.5); s.noise(900 * br, 0.8, 0.28, 0.025); s.noise(200.0, 0.8, 0.3, 0.07) }
            DAVUL_TEK -> { skin(285 * tune, 0.10, 0.85, 0.7, 0.3); s.noise(3100 * br, 1.0, 0.65, 0.028); s.noise(5200 * br, 1.0, 0.3, 0.018) }
        }
    }

    private fun drop(f: Double, t: Double, ratio: Double) = s.sweep(f * ratio * tune, f * tune, 0.022, 1.0, t * dec)

    private fun kick(hard: Double) {
        val f = k.kickHz * tune; val t = k.kickT * dec
        val c = (0.3 + v) * (0.25 + 0.75 * hard)
        when (k.kick) {
            KickType.ACOUSTIC -> { s.sweep(f * 2.1, f, 0.013, 1.0, t); skin(f * 1.62, t * 0.35, 0.3, 0.35); s.noise(3100 * br, 0.8, 0.13 * c, 0.012); s.noise(850.0, 0.8, 0.16 * c, 0.025) }
            KickType.DAMPED -> { s.sweep(f * 1.8, f, 0.012, 1.0, t * 0.6); skin(f * 1.6, t * 0.2, 0.3, 0.45); s.noise(1500 * br, 0.8, 0.17 * c, 0.018); s.noise(330.0, 0.8, 0.25, 0.04) }
            KickType.ANALOG_LONG -> { s.sweep(f * 2.6, f, 0.014, 1.0, t * 2.0); s.noise(1900.0, 0.8, 0.05 * c, 0.008) }
            KickType.ANALOG_PUNCH -> { s.sweep(f * 4.6, f, 0.017, 1.0, t * 1.05); s.partial(f * 2, 0.10, 0.08); s.noise(3600 * br, 0.8, 0.10 * c, 0.007) }
            KickType.SOFT -> { s.attackMs = 3.0; s.sweep(f * 1.5, f, 0.018, 1.0, t); s.noise(260.0, 0.8, 0.16 * c, 0.04) }
            KickType.CONCERT -> { s.attackMs = 4.0; s.sweep(f * 1.12, f, 0.05, 1.0, t * 3.2); skin(f * 1.5, t * 1.4, 0.3, 0.6); s.noise(150.0, 0.8, 0.25, 0.12) }
            KickType.STOMP -> { s.attackMs = 1.5; s.sweep(f * 1.5, f, 0.012, 0.8, t * 0.5); s.partial(168 * tune, 0.5, 0.09); s.partial(236 * tune, 0.35, 0.07); s.noise(420.0, 0.7, 0.5, 0.045); s.noise(1600.0, 0.8, 0.12 * c, 0.02) }
        }
    }

    private fun snare(ghost: Boolean) {
        val f = k.snareHz * tune; val t = k.snareT * dec * (if (ghost) 0.62 else 1.0); val w = if (ghost) 0.6 else 1.0
        when (k.snare) {
            SnareType.WIRES -> { skin(f, t * 0.85, 0.3); s.noise(3100 * br, 0.55, 0.75 * w, t, 0.0008); s.noise(6400 * br, 0.7, 0.33 * w, t * 0.8, 0.001); s.noise(1200.0, 0.8, 0.4, 0.04) }
            SnareType.BRUSH -> { skin(f, t * 0.5, 0.2, 0.55); s.noise(2500 * br, 0.55, 0.9 * w, t, 0.004, density = 16000.0); s.noise(5200 * br, 0.7, 0.35 * w, t * 0.7, 0.006, density = 9000.0) }
            SnareType.DAMPED -> { skin(f, t * 0.55, 0.22); s.noise(2100 * br, 0.6, 0.6 * w, t * 0.6, 0.0008); s.noise(900.0, 0.8, 0.45, 0.045) }
            SnareType.ANALOG -> { s.sweep(f * 1.3, f, 0.012, 0.75, t * 0.7); s.partial(f * 1.77, 0.45, t * 0.5); s.noise(4300 * br, 0.5, 0.72 * w, t, 0.0006) }
            SnareType.GATED -> { s.sweep(f * 1.25, f, 0.015, 0.8, 0.16); s.noise(2600 * br, 0.5, 1.0 * w, 0.05, 0.001, hold = 0.13 * dec); s.noise(6000 * br, 0.7, 0.3 * w, 0.05, 0.001, hold = 0.10 * dec) }
            SnareType.FIELD -> { skin(f, t * 0.8, 0.45); s.noise(3900 * br, 0.7, 0.8 * w, t * 0.7, 0.0006, density = 12000.0); s.noise(1700.0, 1.0, 0.4, 0.03) }
            SnareType.RODS -> { skin(f, t * 0.7, 0.3, 0.8); for (i in 0..2) s.noise(3000 * br * u(0.9, 1.1), 0.8, 0.45 * w, 0.045, at = i * u(0.002, 0.005)); s.noise(4600 * br, 0.6, 0.3 * w, t * 0.7, 0.002) }
            SnareType.STICK -> { s.partial(980 * tune, 0.8, 0.045); s.partial(1640 * tune, 0.7, 0.04); s.partial(f * 1.8, 0.5, 0.06); s.noise(2800 * br, 1.0, 0.5 * w, 0.02) }
        }
    }

    private fun hat(t: Double, open: Double) {
        val d = t * dec * u(0.9, 1.12)
        when (k.hat) {
            HatType.BRONZE -> { metal(38, 2900 * tune, 11500 * br, d * 1.4, 1.0, -0.1); s.noise(7600 * br * open, 0.9, 1.0, d, 0.0008); s.noise(4200.0, 1.2, 0.25, 0.012) }
            HatType.DARK -> { metal(34, 1900 * tune, 7600 * br, d * 1.6, 1.0, 0.25); s.noise(5000 * br * open, 0.8, 0.6, d, 0.001); s.noise(2600.0, 1.0, 0.25, 0.012) }
            HatType.ANALOG -> {
                for (f in doubleArrayOf(205.3, 304.4, 369.6, 522.7, 540.0, 800.0)) for (n in intArrayOf(9, 13, 17, 23)) s.partial(f * n * tune * k.bright, 1.0 / pw(n.toDouble(), 0.3), d * 1.1, u(0.0, 6.0))
                s.noise(8200 * br * open, 1.1, 0.45, d, 0.0006)
            }
            HatType.SHAKEN -> { s.noise(6800 * br * open, 1.6, 1.0, d * 1.1, 0.010, density = 4200.0); s.noise(4400 * br, 1.3, 0.35, d, 0.008, density = 2600.0) }
            HatType.TICK -> { s.partial(5200 * tune * open, 1.0, d * 0.35); s.partial(7900 * tune, 0.5, d * 0.25); s.noise(8800 * br, 1.8, 0.6, d * 0.45) }
        }
    }

    private fun clap() {
        val f = 1250 * br * u(0.94, 1.06)
        for (t in doubleArrayOf(0.0, 0.0105, 0.021)) s.noise(f, 1.1, 0.8, 0.018, 0.0008, at = t * u(0.9, 1.1))
        s.noise(f * 1.1, 0.9, 0.7, 0.15 * dec, 0.001, at = 0.031); s.noise(f * 2.6, 0.9, 0.25, 0.10 * dec, 0.001, at = 0.031)
    }

    private fun tom(f: Double, t: Double) { s.sweep(f * 1.4 * tune, f * tune, 0.03, 0.9, t * dec); skin(f * tune, t * 0.5 * dec, 0.25, 0.5); s.noise(2400 * br, 0.8, 0.14 * v, 0.02); s.noise(400.0, 0.8, 0.15, 0.04) }

    private fun conga(f: Double, t: Double, edge: Double) { skin(f * tune, t * dec, edge); s.sweep(f * 1.12 * tune, f * tune, 0.02, 0.5, t * 0.8 * dec); s.noise(1300 * br, 0.7, 0.24 * (0.4 + v), 0.018); s.noise(420.0, 0.9, 0.2, 0.03) }

    private fun jingle(a: Double, t: Double, f: Double, at: Double = 0.0) {
        // Pairs of small brass discs hitting each other many times: collisions through narrow, high resonances.
        for (i in 0 until 3) s.noise(f * fx(0.82, 1.22), 6.0, a * 0.62, t * fx(0.8, 1.2), 0.0015, at = at, density = 2600.0)
        s.noise(f * 1.35, 1.6, a * 0.4, t * 0.6, 0.001, at = at, density = 3600.0)
    }

    private fun dum() {
        val h = k.hand
        // Air in the shell gives the deep tone; the skin tightens under the hand, so the pitch falls as it lets go.
        s.sweep(h.dum * h.drop * tune, h.dum * tune, 0.028, 1.0, h.dumT * dec)
        skin(h.dum * 1.72 * tune, h.dumT * 0.4, 0.2, h.body)
        s.noise(520.0, 0.8, 0.26 * (0.4 + v), 0.035); s.noise(1900 * br, 0.8, 0.07 * v, 0.02)
        if (h.jingle > 0) jingle(h.jingle * 0.28, 0.12, 6600 * br, 0.003)
        if (h.snare > 0) s.noise(1800 * br, 0.7, h.snare * 0.4, 0.22, 0.004, density = 1400.0)
    }

    private fun tek(level: Double, bright: Double) {
        val h = k.hand; val f = h.tek * tune * (if (bright < 1) 0.93 else 1.0)
        val t = h.tekT * dec * (0.55 + 0.45 * bright)
        for ((i, m) in RIM_MODES.withIndex()) s.partial(f * m * fx(0.99, 1.01), RIM_LEVELS[i] * pw(bright, i * 0.6) * u(0.8, 1.15) * (if (i >= 2) h.ring else 1.0), t * (if (i == 0) 0.8 else 1.15) / (1 + 0.16 * i), u(0.0, 0.8))
        s.noise(h.snap * br * bright, 0.9, 0.42 * level * (0.5 + 0.6 * v), 0.02); s.noise(1100.0, 1.0, 0.2, 0.018)
        if (h.jingle > 0) jingle(h.jingle * 0.6 * level, 0.13, 6900 * br, 0.002)
        if (h.snare > 0) s.noise(2000 * br, 0.7, h.snare * 0.5, 0.15, 0.003, density = 1500.0)
    }

    private fun roll() {
        val h = k.hand; val n = 6
        for (i in 0 until n) {
            val at = i * 0.027 * u(0.93, 1.07); val a = 0.45 + 0.55 * i / (n - 1)
            s.sweep(h.tek * tune * 1.05, h.tek * tune * (if (i % 2 == 0) 1.0 else 0.94), 0.01, 0.30 * a, 0.09, at)
            s.sweep(h.tek * 2.2 * tune, h.tek * 2.14 * tune, 0.01, 0.22 * a, 0.07, at)
            s.sweep(h.tek * 3.6 * tune, h.tek * 3.5 * tune, 0.01, 0.13 * a, 0.05, at)
            s.noise(h.snap * br * 0.8, 0.9, 0.16 * a, 0.018, at = at)
            if (h.jingle > 0) jingle(h.jingle * 0.4 * a, 0.08, 6800 * br, at)
        }
    }

    private companion object {
        val MODES = doubleArrayOf(1.0, 1.594, 2.136, 2.296, 2.653, 2.918, 3.156, 3.600, 4.060)
        // Rim strokes on a tensioned goblet drum ring in near-harmonic modes.
        val RIM_MODES = doubleArrayOf(1.0, 1.98, 2.71, 3.55, 4.62, 5.9, 7.4)
        val RIM_LEVELS = doubleArrayOf(0.62, 1.0, 0.72, 0.62, 0.45, 0.30, 0.18)
    }
}
