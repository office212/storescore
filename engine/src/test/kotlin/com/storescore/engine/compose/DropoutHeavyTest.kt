package com.storescore.engine.compose

import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.*
import com.storescore.engine.tools.mastered
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import kotlin.math.log10

/** A shop must never think the app has died: mastered audio of a broad catalog sample, searched for half seconds of near silence. */
class DropoutHeavyTest {
    /** Quietest half second between the first second and the closing chord, in dBFS, and where it is. */
    private fun quietest(piece: Piece): Triple<Double, Double, Int> {
        val hop = SAMPLE_RATE / 20
        val src = mastered(piece); val buf = FloatArray(2 * hop)
        val e = ArrayList<Double>()
        var fill = 0
        while (true) {
            val n = src.render(buf, fill, hop - fill); if (n == 0) break
            fill += n
            if (fill == hop) { var s = 0.0; for (x in buf) s += (x * x).toDouble(); e.add(s / buf.size); fill = 0 }
        }
        // The last chord rings alone; everything up to it must sound.
        val last = piece.events(piece.sections.lastIndex)
        val close = last.maxOf { it.start } / hop
        var worst = 0.0; var at = 0.0; var bad = 0
        for (i in 20 until (close - 10).toInt()) {
            var s = 0.0; for (k in 0 until 10) s += e[i + k]
            val db = 10 * log10(s / 10 + 1e-12)
            if (db < worst) { worst = db; at = i / 20.0 }
            if (db < FLOOR) bad++
        }
        return Triple(worst, at, bad)
    }

    @Test fun noHalfSecondOfSilenceAnywhere() {
        val jobs = Styles.all.filterIndexed { i, _ -> i % 29 == 7 }.map { Triple(it.id, 7L, 180) } + listOf("cairo-cafe", "desk-guitar", "singing-bowls", "nocturne").map { Triple(it, 7L, 600) } +
            // The smallest band of every category, in the form long pieces take.
            com.storescore.engine.model.StyleCategory.entries.map { cat -> Triple(Styles.all.filter { it.category == cat }.minBy { it.instruments.size }.id, 5L, 900) } + TestStyles.all.map { Triple(it.id, 7L, 180) }
        val rows = jobs.parallelStream().map { (id, seed, sec) ->
            val s = if (Styles.all.any { it.id == id }) Styles.get(id) else TestStyles.get(id)
            val p = TestStyles.compose(s, seed, sec)
            val (db, at, bad) = quietest(p)
            val sect = p.sections.last { it.startFrame <= at * SAMPLE_RATE }
            Triple(db, "%-40s %.1f dB at %.1f s (%s, %.1f in) windows %d".format(id, db, at, sect.label, at - sect.startFrame.toDouble() / SAMPLE_RATE, bad), bad)
        }.collect(Collectors.toList()).sortedBy { it.first }
        val fails = rows.filter { it.third > 0 }
        println("QUIET ${fails.size} of ${rows.size} below $FLOOR dBFS"); rows.take(40).forEach { println("QUIET ${it.second}") }
        assertTrue(fails.take(10).joinToString("\n") { it.second }, fails.isEmpty())
    }

    private companion object { const val FLOOR = -45.0 }
}
