package com.storescore.engine.compose

import com.storescore.engine.model.*
import org.junit.Test

/** Note names for reading scores; + is a quarter tone up. */
internal object ScoreDump {
    private val names = listOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    fun name(p: Double): String {
        val r = Math.floor(p + 0.25).toInt(); val q = p - r
        return names[mod(r, 12)] + (r / 12 - 1) + if (q > 0.3) "+" else if (q > 0.1 || q < -0.1) "~" else ""
    }
}

/** Measures the real balance: each role soloed through the synth, in LUFS relative to the tune. Runs only with env BALANCE=1. */
class BalanceProbe {
    @Test fun rolesAgainstTheTune() {
        if (System.getenv("BALANCE") == null) return
        val sample = TestStyles.all + com.storescore.engine.catalog.Styles.all.groupBy { it.category }.values.flatMap { g -> (0..2).map { g[g.size * (2 * it + 1) / 6] } }
        for (s in sample) {
            val p = TestStyles.compose(s, 7, 90)
            val from = 18L * SAMPLE_RATE
            val sb = StringBuilder("BAL ${s.id}:")
            var lead = Double.NaN
            for (r in listOf(Role.LEAD) + (Role.entries - Role.LEAD)) if (r in s.instruments) {
                val src = com.storescore.engine.synth.SynthRendererFactory.create(p, MixerState(mapOf(r to PartMix(solo = true))), from)
                val m = com.storescore.engine.master.LoudnessMeter()
                val buf = FloatArray(2 * 4096); var peak = 0f
                for (k in 0 until 450) { val n = src.render(buf, 0, 4096); if (n <= 0) break; m.process(buf, 0, n); for (i in 0 until 2 * n) peak = maxOf(peak, kotlin.math.abs(buf[i])) }
                val l = m.integrated
                if (r == Role.LEAD) lead = l
                sb.append(" %s=%.1f".format(r.name.lowercase(), l - (if (lead.isNaN()) 0.0 else lead)))
                if (r == Role.LEAD) sb.append("(%.1f, peak %.2f)".format(l, peak))
            }
            println(sb)
        }
    }
}
