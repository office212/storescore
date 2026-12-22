package com.storescore.engine.compose

import com.storescore.engine.model.*
import org.junit.Test
import java.io.File

/** Prints music as text so it can be read. With env SCORE_DUMP=<dir> scores are written for the test styles and for a sample of the catalog. */
internal object ScoreDump {
    private val names = listOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    fun name(p: Double): String {
        val r = Math.floor(p + 0.25).toInt(); val q = p - r
        return names[mod(r, 12)] + (r / 12 - 1) + if (q > 0.3) "+" else if (q > 0.1 || q < -0.1) "~" else ""
    }

    fun section(piece: ComposedPiece, i: Int): String {
        val plan = piece.outline.sections[i]
        val c = SectionContext(piece.outline, plan)
        val sb = StringBuilder("== #$i mv${plan.movement} ${plan.label} ${plan.kind} occ${plan.occurrence} ${plan.scale} on ${name(plan.tonic)} qpm %.1f bars ${plan.bars}(+${plan.extraBars}) level %.2f roles ${plan.roles} tune ${plan.tune} counter ${plan.counter}\n".format(plan.qpm, plan.level))
        sb.append("  harmony: " + c.harmony.spans.joinToString(" ") { "%s@%.1f".format(it.chord.sym, it.start / c.barQ + 1) } + "\n")
        val ev = piece.events(i)
        for (r in Role.entries) {
            val e = ev.filter { it.role == r }; if (e.isEmpty()) continue
            sb.append("  $r:\n")
            var bar = -1
            for (n in e) {
                val q = (n.start - plan.startFrame).toDouble() / SAMPLE_RATE / c.qSec
                val b = Math.floor(q / c.barQ + 0.04).toInt()
                if (b != bar) { sb.append((if (bar >= 0) "\n" else "") + "    %2d| ".format(b + 1)); bar = b }
                val what = if (r == Role.DRUMS || r == Role.PERC) DrumSound.entries[n.pitch.toInt()].name.take(6) else name(n.pitch.toDouble())
                sb.append("%.2f:%s/%.1f%s ".format(q - b * c.barQ + 1, what, n.frames.toDouble() / SAMPLE_RATE / c.qSec, when (n.articulation) { Articulation.TRILL -> "tr"; Articulation.TREMOLO -> "trem"; else -> "" } + if (n.glideFrom.isNaN()) "" else "/^"))
            }
            sb.append("\n")
        }
        return sb.toString()
    }

    fun dump(s: StyleSpec, seed: Long, sec: Int): String {
        val p = TestStyles.compose(s, seed, sec)
        return "${s.id} \"${p.title.en}\" ${p.title.he} sections: " + p.sections.joinToString(" ") { it.label } + "\n" + p.sections.indices.joinToString("\n") { section(p, it) }
    }
}

class ScoreDumpTest {
    @Test fun writeScores() {
        val dir = System.getenv("SCORE_DUMP") ?: return
        File(dir).mkdirs()
        for (s in TestStyles.all) File(dir, s.id + ".txt").writeText(ScoreDump.dump(s, 7, 150))
        for (g in com.storescore.engine.catalog.Styles.all.groupBy { it.category }) for (k in 0..1) {
            val s = g.value[g.value.size * (2 * k + 1) / 4]
            File(dir, "cat_${g.key}_$k.txt").writeText("$s\n" + ScoreDump.dump(s, 11, 150))
        }
    }
}
