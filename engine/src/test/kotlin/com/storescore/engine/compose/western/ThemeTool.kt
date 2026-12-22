package com.storescore.engine.compose.western

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ScoreDump
import com.storescore.engine.compose.TestStyles
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleSpec

/** Prints themes in a compact notation, a line per phrase: bars, note names, lengths in steps; changes above. For reading, not for the build. */
internal object ThemeTool {
    fun text(s: StyleSpec, seed: Long, contrast: Boolean = false): String {
        val clock = Clock(s, (s.bpmLow + s.bpmHigh) / 2.0); val sp = Cells.speech(s)
        val blues = WesternForm.blues(s, clock)
        val units = if (blues) WesternForm.bluesUnits(clock) else clock.phraseUnits * 2
        val t = ThemeWriter(s, clock, sp).write(units, contrast, blues, seed)
        val sb = StringBuilder("${s.id} seed $seed ${s.scale} ${s.harmony} ${s.rhythm} q=%.0f unit %.1fs $sp scheme ${t.scheme} score %.2f range ${(t.high - t.low) / 100}\n".format(clock.qpm, clock.unitSec, t.score))
        for (u in 0 until units) {
            if (u % clock.phraseUnits == 0) sb.append("  -- phrase\n")
            val a = u * clock.unitQ; val b = a + clock.unitQ
            val ch = t.chart.spans.filter { it.end > a + 0.01 && it.at < b - 0.01 }.joinToString(" ") { it.chord.sym }
            val line = CharArray(clock.steps) { '.' }
            for (n in t.tones) if (n.at >= a - 0.01 && n.at < b - 0.01) { val i = Math.round((n.at - a) / clock.step).toInt(); for (k in 0 until Math.round(n.dur / clock.step).toInt()) if (i + k < line.size) line[i + k] = if (k == 0) 'x' else '-' }
            sb.append("  %-30s %s  %s\n".format(ch, String(line), t.tones.filter { it.at >= a - 0.01 && it.at < b - 0.01 }.joinToString(" ") { ScoreDump.name(60 + it.cents / 100.0) }))
        }
        return sb.toString()
    }
    @JvmStatic fun main(a: Array<String>) {
        for (id in a[0].split(",")) for (seed in a[1].split(",")) { val s = Styles.find(id) ?: TestStyles.get(id); println(text(s, Rng.derive(seed.toLong(), 1), a.size > 2)) }
    }
}
