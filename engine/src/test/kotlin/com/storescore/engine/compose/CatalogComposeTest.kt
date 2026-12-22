package com.storescore.engine.compose

import com.storescore.engine.catalog.Styles
import com.storescore.engine.synth.SynthBank
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogComposeTest {
    /** Parts are written for the instruments that play them, against the bank's own ranges (a fourth of grace for a role's special register). */
    @Test fun catalogPartsFitTheirInstruments() {
        val out = java.util.TreeMap<String, IntArray>()
        for ((i, s) in Styles.all.withIndex()) {
            val p = TestStyles.compose(s, 500L + i, 90)
            for (x in p.sections.indices) for (e in p.events(x)) {
                if (!TestStyles.pitched(e)) continue
                val id = s.instruments.getValue(e.role); val info = SynthBank.info(id)
                val c = out.getOrPut("${e.role} $id ${info.low}..${info.high}") { intArrayOf(0, 0, 0) }
                c[0]++; if (e.pitch < info.low - 0.01) c[1]++; if (e.pitch > info.high + 0.01) c[2]++
            }
        }
        val bad = out.filterValues { it[1] + it[2] > it[0] * 0.02 }.map { "${it.key}: ${it.value.toList()}" }
        assertTrue(bad.joinToString("\n", "\n"), bad.isEmpty())
    }

    /** A listener may give any instrument the tune, so each needs a register of its own that it really has. */
    @Test fun everyInstrumentHasARegister() {
        val bad = SynthBank.all.filter { !it.kit }.mapNotNull { i -> val v = Ranges.voice(i.id); if (v.lo < i.low || v.hi > i.high || v.hi - v.lo < 12) "${i.id} has ${i.low}..${i.high}, written ${v.lo}..${v.hi}" else null }
        assertTrue(bad.joinToString("\n", "\n"), bad.isEmpty())
    }
}
