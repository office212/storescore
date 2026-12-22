package com.storescore.engine.compose

import com.storescore.engine.catalog.Styles
import com.storescore.engine.synth.SynthBank
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every recipe the app ships must compose, and obey the same contract as the hand-written test bands. */
class CatalogComposeTest {
    @Test fun everyCatalogStyleComposes() {
        val bad = ArrayList<String>()
        for ((i, s) in Styles.all.withIndex()) try {
            ComposerSanityTest().check(TestStyles.compose(s, 100L + i, 60))
        } catch (t: Throwable) { bad.add("${s.id}: $t") }
        assertTrue("${bad.size} of ${Styles.all.size} fail:\n" + bad.take(25).joinToString("\n"), bad.isEmpty())
    }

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
}
