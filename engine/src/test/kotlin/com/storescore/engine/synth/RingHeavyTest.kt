package com.storescore.engine.synth

import com.storescore.engine.model.InstrumentInfo
import com.storescore.engine.model.NoteEvent
import com.storescore.engine.model.Role
import com.storescore.engine.model.SAMPLE_RATE
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import java.util.stream.IntStream
import kotlin.math.log10

/** A note that dies long before its neighbours sounds like a mistake of the player, and in a held chord like a missing note. */
class RingHeavyTest {
    private companion object { const val FALL_DB = 24.0 }

    private val hop = SAMPLE_RATE / 20

    /** Level of a held note every 0.05 s, dBFS; [turn] strokes before it give every take its turn. */
    private fun levels(id: String, pitch: Int, velocity: Float, turn: Int): FloatArray {
        val lead = 2205; val start = turn * lead / 2 + lead
        val notes = List(turn) { NoteEvent(Role.LEAD, (it * lead / 2).toLong(), 400, pitch.toFloat(), 0.01f) } + NoteEvent(Role.LEAD, start.toLong(), 6 * SAMPLE_RATE, pitch.toFloat(), velocity)
        val src = SynthRenderer(Lab.piece(id, notes, 6.4), com.storescore.engine.model.MixerState(), 0, false)
        val b = FloatArray(2 * hop); val out = FloatArray(118) { -120f }; val from = start / hop
        for (k in 0 until from + out.size) {
            b.fill(0f); var f = 0; while (f < hop) { val n = src.render(b, f, hop - f); if (n == 0) break; f += n }
            if (k < from) continue
            var e = 0.0; for (x in b) e += x * x
            out[k - from] = (10 * log10(e / b.size + 1e-12)).toFloat()
        }
        return out
    }

    /** Seconds until the note is under [line] for good. */
    private fun ring(l: FloatArray, line: Float) = (l.indexOfLast { it > line } + 1) / 20.0

    private fun fades(i: InstrumentInfo): Boolean {
        val p = Recorded.of(i.id)?.patch as? RecPatch ?: return false
        return !p.held && SoundPacks.get(p.pack)?.arts?.get(p.only ?: "pluck")?.at?.all { z -> z.all { r -> r.all { it.loop < 0 } } } == true
    }

    @Test fun noRecordedNoteDiesLongBeforeItsNeighbours() {
        val ids = SynthBank.all.filter(::fades); val short = ArrayList<String>(); var all = 0; var fixed = 0
        for (i in ids) {
            val keys = (i.low..i.high).toList()
            for (v in floatArrayOf(0.25f, 0.45f, 0.65f)) {
                val l = IntStream.range(0, keys.size).parallel().mapToObj { levels(i.id, keys[it], v, it % 3) }.collect(Collectors.toList())
                for (k in keys.indices) {
                    val near = keys.indices.filter { it != k && kotlin.math.abs(keys[it] - keys[k]) <= 7 }
                    fun median(x: List<Double>) = x.sorted()[x.size / 2]
                    // One line for the whole neighbourhood: a note that is merely much too quiet is found as well.
                    val line = (median(near.map { l[it].max().toDouble() }) - FALL_DB).toFloat()
                    val r = ring(l[k], line); val m = median(near.map { ring(l[it], line) }); all++
                    if (r < 0.45 * m) short += "RINGS ${i.id} ${keys[k]} at $v: %.2f s, neighbours %.2f s".format(r, m)
                    if (ring(l[k], -45f) < 0.45 * median(near.map { ring(l[it], -45f) })) fixed++
                }
            }
        }
        println("RINGS against a fixed line of -45 dBFS: $fixed")
        short.forEach(::println); println("RINGS ${short.size} of $all notes of ${ids.size} instruments")
        assertTrue("${short.size} of $all notes: " + short.take(40), short.isEmpty())
    }
}
