package com.storescore.engine.synth

import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.sqrt

class SynthBankTest {
    private val all = SynthBank.all

    private fun <T> parallel(f: (InstrumentInfo) -> T): List<T> {
        val out = arrayOfNulls<Any?>(all.size)
        IntStream.range(0, all.size).parallel().forEach { out[it] = f(all[it]) }
        @Suppress("UNCHECKED_CAST") return out.toList() as List<T>
    }

    @Test fun catalogIsCompleteAndWellFormed() {
        assertTrue("${all.size}", all.size >= 320)
        for (id in Core.ids) assertTrue(id, SynthBank.has(id))
        for (c in InstrumentCategory.entries) assertTrue(c.name, all.count { it.category == c } >= 12)
        assertTrue(all.count { it.kit } >= 25)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.name.en }.toSet().size)
        assertEquals("same Hebrew name twice: " + all.groupBy { it.name.he }.filter { it.value.size > 1 }.keys, all.size, all.map { it.name.he }.toSet().size)
        for (i in all) {
            assertTrue(i.id, i.name.he.any { it in 'א'..'ת' })
            assertTrue(i.id, i.source.length > 20 && '\n' !in i.source)
            if (!i.kit) assertTrue(i.id, i.high - i.low >= 20)
            assertNotNull("not calibrated: ${i.id}", Calibration.of(i.id, false))
        }
    }

    @Test fun soundsDocumentIsUpToDate() {
        val f = listOf(File("docs/SOUNDS.md"), File("../docs/SOUNDS.md")).first { it.exists() }
        assertEquals("run SynthTool docs", Lab.soundsDoc(), f.readText())
    }

    /** One phrase of everything: clean, balanced, no two alike. */
    @Test fun everyInstrumentIsCleanBalancedAndDistinct() {
        val problems = java.util.Collections.synchronizedList(ArrayList<String>())
        val features = parallel { i ->
            val x = Lab.phraseAudio(i)
            if (x.any { !it.isFinite() }) problems += "${i.id}: not finite"
            val lufs = Lab.lufs(x); val peak = Lab.peakDb(x)
            // Short percussive sounds are limited by their peak instead of their loudness.
            if (lufs > -21.5 || (lufs < -24.5 && peak < -4.5)) problems += "${i.id}: $lufs LUFS, peak $peak"
            if (peak > -1.5) problems += "${i.id}: peak $peak dBFS"
            val dc = x.average()
            if (abs(dc) > 1e-3) problems += "${i.id}: DC $dc"
            features(x) to x.contentHashCode()
        }
        assertEquals("identical audio", all.size, features.map { it.second }.toSet().size)
        val near = ArrayList<Pair<Double, String>>()
        for (a in all.indices) for (b in 0 until a) if (all[a].kit == all[b].kit) {
            val d = distance(features[a].first, features[b].first)
            near += d to "${all[a].id} / ${all[b].id}"
        }
        near.sortBy { it.first }
        println("closest instruments: " + near.take(25).joinToString { "%.2f %s".format(it.first, it.second) })
        near.filter { it.first < MIN_DISTANCE }.forEach { problems += "too similar: %.2f %s".format(it.first, it.second) }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun pitchedInstrumentsAreInTuneIncludingQuarterTones() {
        val bad = parallel { i ->
            if (i.kit) null else {
                val mid = Lab.mid(i)
                val errors = listOf(mid.toFloat(), quarter(i)).map { p -> p to centsOff(i, p) }
                if (errors.any { abs(it.second) > 5 }) "${i.id}: " + errors.joinToString { "%.1f: %.1f cents".format(it.first, it.second) } else null
            }
        }.filterNotNull()
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** The first samples rise from silence and the last ones return to it, also when a note is cut short. */
    @Test fun noClicksAtTheEdges() {
        val bad = parallel { i ->
            val r = Lab.role(i); val p = if (i.kit) DrumSound.KICK.ordinal.toFloat() else Lab.mid(i).toFloat()
            val x = Lab.render(Lab.piece(i.id, listOf(NoteEvent(r, 1000, 9000, p, 0.8f)), 14.0))
            val peak = x.maxOf { abs(it) }
            val first = x.indexOfFirst { abs(it) > 0.35f * peak } / 2 - x.indexOfFirst { abs(it) > 1e-5f * peak } / 2
            // The end of the sound itself, not the piece's own final fade.
            var tail = x.size / 2 - Lab.sec(0.3).toInt() - 1
            while (tail > 0 && abs(x[tail * 2]) + abs(x[tail * 2 + 1]) < 1e-9f) tail--
            var jump = 0f
            for (k in maxOf(1, tail - 400)..tail) jump = maxOf(jump, abs(x[k * 2] - x[k * 2 - 2]))
            when {
                x[2 * 990] != 0f -> "${i.id}: sound before the note"
                first < 3 -> "${i.id}: starts within $first samples"
                jump > 2e-3f * peak -> "${i.id}: ends with a step of ${jump / peak}"
                else -> null
            }
        }.filterNotNull()
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun everyKitAnswersEveryStroke() {
        for (i in all.filter { it.kit }) for (d in DrumSound.entries) {
            val x = Lab.render(Lab.piece(i.id, listOf(NoteEvent(Role.PERC, 0, 2000, d.ordinal.toFloat(), 0.8f)), 1.0))
            assertTrue("${i.id} $d ${Lab.peakDb(x)}", Lab.peakDb(x) > -45)
        }
    }

    private fun quarter(i: InstrumentInfo): Float { var p = 64.5f; while (p > i.high) p -= 12; while (p < i.low) p += 12; return p }

    /** Energy-weighted centre of the strongest low partial, so vibrato and detuned unisons average out. */
    private fun centsOff(i: InstrumentInfo, p: Float): Double {
        val x = Lab.render(Lab.piece(i.id, listOf(NoteEvent(Lab.role(i), 0, Lab.sec(2.4).toInt(), p, 0.7f)), 3.0))
        val n = 1 shl 18; val from = Lab.sec(0.18).toInt(); val len = minOf(Lab.sec(2.1).toInt(), n)
        val re = FloatArray(n); val im = FloatArray(n)
        for (k in 0 until len) re[k] = ((x[(from + k) * 2] + x[(from + k) * 2 + 1]) * (0.5 - 0.5 * cs(2 * Math.PI * k / len))).toFloat()
        Fft.of(n).run(re, im)
        fun at(hz: Double): Pair<Double, Double> {
            var e = 0.0; var m = 0.0
            for (k in (hz * cents(-60.0) / SR * n).toInt()..(hz * cents(60.0) / SR * n).toInt() + 1) { val a = (re[k] * re[k] + im[k] * im[k]).toDouble(); e += a; m += a * k }
            return e to m / e * SR / n
        }
        val f = midiHz(p.toDouble())
        val h = (1..3).map { at(f * it) }
        val use = if (h[0].first > 1e-3 * h.maxOf { it.first }) 1 else 2
        return 1200 * ln(h[use - 1].second / (f * use)) / ln(2.0)
    }

    /** Coarse picture of a sound: spectrum in third-octave-like bands for attack and body, loudness shape, movement. */
    private fun features(x: FloatArray): DoubleArray {
        val n = 4096; val hop = 2205; val bands = 26
        val frames = ArrayList<DoubleArray>()
        var o = 0
        while (o + n <= x.size / 2) {
            val re = FloatArray(n) { (x[(o + it) * 2] * (0.5 - 0.5 * cs(2 * Math.PI * it / n))).toFloat() }
            val im = FloatArray(n) { (x[(o + it) * 2 + 1] * (0.5 - 0.5 * cs(2 * Math.PI * it / n))).toFloat() }
            Fft.of(n).run(re, im)
            val b = DoubleArray(bands)
            for (k in 3 until n / 2) { val hz = k * SR / n; val z = (3.4 * ln(hz / 40) / ln(2.0)).toInt(); if (z in 0 until bands) b[z] += (re[k] * re[k] + im[k] * im[k] + re[n - k] * re[n - k] + im[n - k] * im[n - k]).toDouble() }
            frames += b; o += hop
        }
        fun lv(e: Double) = maxOf(-70.0, 10 * log10(e + 1e-12))
        val out = ArrayList<Double>()
        // Ten frames per half-second note: what happens at 0, 100, 250 and 400 ms of each note.
        for (slot in intArrayOf(1, 3, 6, 9)) for (b in 0 until bands) out += frames.filterIndexed { i, _ -> i % 10 == slot }.map { it[b] }.average().let { lv(it) }
        return out.toDoubleArray()
    }
    private fun distance(a: DoubleArray, b: DoubleArray): Double {
        var s = 0.0; for (i in a.indices) s += (a[i] - b[i]) * (a[i] - b[i]); return sqrt(s / a.size)
    }

    private companion object { const val MIN_DISTANCE = 2.0 }
}
