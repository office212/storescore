package com.storescore.engine.synth

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import kotlin.math.log10

/** A recording filed under the wrong octave is in tune by the cent and still a wrong note. Every take of every layer is played and its partials are read. */
class OctaveHeavyTest {
    private companion object {
        /** Bars, bells, drums and a drone pipe: their partials are no multiples of the note, so this measure says nothing about them. */
        val NOT_JUDGED = setOf("balafon", "cowbells", "didgeridoo", "glockenspiel", "gong", "hand_chimes", "handpan", "kalimba", "marimba", "mbira", "timpani",
            "tubular_bells", "vibraphone", "vibraphone_bowed", "wind_tubes", "wine_glass", "xylophone", "goblet_drums", "orchestral_drums", "percussion")
        const val LEN = 65536
    }

    // Layers named "release" are not judged either: dampers, keys and breath have no clear tone of their own.
    private fun play(p: Pack, t: Take): FloatArray {
        val n = minOf(t.frames - 16, 40000); val l = FloatArray(n); val r = FloatArray(n)
        val reader = TakeReader(); reader.open(p, t, 0); val z = FloatArray(2); var o = 0
        while (o < n) { val m = minOf(64, n - o); reader.mix(1L shl 32, l, r, o, m, 0.5f, 0f, 0.5f, 0f, 0f, z); o += m }
        return FloatArray(n) { l[it] + r[it] }
    }

    /** What is wrong with a take's octave, or null. */
    private fun wrong(p: Pack, art: String, t: Take): String? {
        val x = play(p, t); val from = minOf(2000, x.size / 4); val n = x.size - from; if (n < 4096) return null
        val re = FloatArray(LEN); val im = FloatArray(LEN)
        for (i in 0 until n) re[i] = x[from + i] * (0.5 - 0.5 * StrictMath.cos(2 * Math.PI * i / n)).toFloat()
        Fft.of(LEN).run(re, im)
        val f0 = 440 * StrictMath.pow(2.0, (t.key - 69) / 12.0)
        fun e(h: Double): Double {
            val c = f0 * h * LEN / 44100; val w = maxOf(2.0, c * 0.015); var m = 0.0
            for (k in (c - w).toInt()..minOf((c + w).toInt() + 1, LEN / 2 - 1)) m = maxOf(m, (re[k] * re[k] + im[k] * im[k]).toDouble())
            return m
        }
        val full = e(1.0) + e(2.0) + e(3.0)
        val between = 10 * log10((e(0.5) + e(1.5) + e(2.5)) / full + 1e-12)
        val odd = 10 * log10((1..11 step 2).sumOf { e(it.toDouble()) } / (2..12 step 2).sumOf { e(it.toDouble()) } + 1e-12)
        val name = "${p.name} $art key %.1f strength ${t.vel} take ${t.turn}".format(t.key)
        // A string plucked at half its length lacks the odd partials too, by up to 34 dB; a hammer's knock lies up to -4 dB between the partials of the highest piano notes.
        return if (between > -3 && f0 > 50) "OCTAVE $name sounds an octave lower: %.1f dB".format(between) else if (odd < -40) "OCTAVE $name sounds an octave higher: %.1f dB".format(odd) else null
    }

    @Test fun everyTakeSoundsInTheOctaveItIsFiledUnder() {
        val packs = Recorded.packs.filter { !it.startsWith("kit_") && it !in NOT_JUDGED }
        val takes = packs.flatMap { name -> SoundPacks.get(name)!!.let { p -> p.arts.flatMap { (art, all) -> (if (art == "release") emptyArray() else all.at).flatMap { z -> z.flatMap { layer -> layer.map { Triple(p, art, it) } } } } } }.filter { it.third.key > 0 }
        val bad: List<String> = takes.parallelStream().map { (p, art, t) -> listOfNotNull(wrong(p, art, t)) }.collect(Collectors.toList()).flatten()
        bad.forEach(::println); println("OCTAVE ${bad.size} of ${takes.size} takes in ${packs.size} packs")
        assertTrue("${bad.size} of ${takes.size}: " + bad.take(30), bad.isEmpty() && takes.size > 5000)
    }
}
