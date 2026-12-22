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
        val p = TestStyles.outlined(s, seed, sec)
        return "${s.id} \"${p.title.en}\" ${p.title.he} sections: " + p.sections.joinToString(" ") { it.label } + "\n" + p.sections.indices.joinToString("\n") { section(p, it) }
    }
}

class ScoreDumpTest {
    private fun name(p: Double) = ScoreDump.name(p)
    @Test fun writeScores() {
        val dir = System.getenv("SCORE_DUMP") ?: return
        File(dir).mkdirs()
        // Titles, and the plan of hour-long pieces with two of their movements, for judging by eye.
        val all = com.storescore.engine.catalog.Styles.all
        File(dir, "titles.txt").writeText((0 until 208).joinToString("\n") { k -> val g = all.filter { it.category == StyleCategory.entries[k % 16] }; val s = g[(k * 7919) % g.size]; Titles.make(s, k * 31L).let { "${s.id}\t${it.en}\t${it.he}" } })
        for (id in listOf("cairo-cafe", "nocturne", "deep-work", "bossa-cafe", "singing-bowls", "wedding-joy", "desk-guitar")) all.firstOrNull { it.id == id && TestStyles.hasOutline(it) }?.let { s ->
            val p = TestStyles.outlined(s, 5, 3600)
            File(dir, "hour_$id.txt").writeText(p.outline.sections.joinToString("\n") { x -> "%6.0fs mv%d %-10s %-9s occ%d %s on %s qpm %.0f lvl %.2f %s tune %s".format(x.startFrame.toDouble() / SAMPLE_RATE, x.movement, x.label, x.kind, x.occurrence, x.scale, name(x.tonic), x.qpm, x.level, x.roles, x.tune) } +
                "\n\n" + p.outline.sections.filter { it.movement == 4 || it.movement == 8 }.joinToString("\n") { ScoreDump.section(p, it.index) })
        }
        for (s in TestStyles.all.filter(TestStyles::hasOutline)) File(dir, s.id + ".txt").writeText(ScoreDump.dump(s, 7, 150))
        for (g in com.storescore.engine.catalog.Styles.all.filter(TestStyles::hasOutline).groupBy { it.category }) for (k in 0..1) {
            val s = g.value[g.value.size * (2 * k + 1) / 4]
            File(dir, "cat_${g.key}_$k.txt").writeText("$s\n" + ScoreDump.dump(s, 11, 150))
        }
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
