package com.storescore.engine.compose

import com.storescore.engine.model.*
import com.storescore.engine.synth.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.math.log10

/** Prints how long a mid-register note of each fading instrument stays within 22 dB of the engine's reference level; the table in Ranges rests on it. */
class RingProbe {
    @Test fun rings() {
        assumeTrue(System.getenv("RING") != null)
        for (i in SynthBank.all) {
            val v = Ranges.voice(i.id)
            val out = StringBuilder()
            var any = false
            for (pitch in listOf(v.lo + 2, v.hi - 6)) {
                val piece = object : Piece {
                    override val request = PieceRequest("x", 1, 7); override val title = L10n("", ""); override val totalFrames = 7L * SAMPLE_RATE
                    override val parts = listOf(PartSpec(Role.LEAD, i.id, 0f, 0f, 0f)); override val space = 0f
                    override val sections = listOf(SectionInfo(0, 0, totalFrames, 0, "A", 80f, 0.5f, 60))
                    override fun events(index: Int) = listOf(NoteEvent(Role.LEAD, 0, 6 * SAMPLE_RATE, pitch.toFloat(), 0.45f))
                }
                val src = SynthRendererFactory.create(piece, MixerState()); val hop = SAMPLE_RATE / 10; val b = FloatArray(2 * hop)
                var last = 0
                for (k in 0 until 60) { var f = 0; while (f < hop) { val n = src.render(b, f, hop - f); if (n == 0) break; f += n }
                    var s = 0.0; for (x in b) s += (x * x).toDouble(); if (10 * log10(s / b.size + 1e-12) > -45) last = k + 1 }
                out.append(" %.1f".format(last / 10.0)); if (last < 55) any = true
            }
            println("RING ${if (any) "fades" else "holds"} ${if (v.decays) "d" else "-"} ${i.id}$out")
        }
    }
}
