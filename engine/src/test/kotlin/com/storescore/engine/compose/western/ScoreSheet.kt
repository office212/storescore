package com.storescore.engine.compose.western

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.TestStyles
import com.storescore.engine.model.*

/**
 * Prints the themes of pieces as a musician reads them, bar by bar: chords, note names as if in C, lengths in grid steps, z for a rest.
 * For judging by eye, not a test. Arguments: styles (comma), seeds (comma), seconds [120]. ' is the octave above middle C's, , the one below.
 */
internal object ScoreSheet {
    private val names = arrayOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    fun name(cents: Int): String { val s = Math.round(cents / 100.0).toInt(); return names[Math.floorMod(s, 12)] + (if (s < 0) "," else "'".repeat(s / 12)) + (if (cents % 100 != 0) "+" else "") }
    fun chord(c: Chord): String {
        val t = c.tones.toSet(); fun has(x: Int) = t.any { it % 1200 == x }
        val base = names[Math.floorMod(Math.round(c.root / 100.0).toInt(), 12)]
        val q = when { has(300) && has(600) && has(900) -> "o7"; has(300) && has(600) && has(1000) -> "m7b5"; has(300) && has(600) -> "o"; has(300) -> "m"; has(400) && has(800) -> "+"; has(400) -> ""; has(500) -> "sus4"; has(200) -> "sus2"; else -> "5" }
        val s = if (q == "o7" || q == "m7b5") "" else if (has(1100)) "maj7" else if (has(1000)) "7" else if (has(900)) "6" else ""
        val x = (if (t.any { it == 1400 } || has(200) && s != "" && q != "sus2") "9" else "") + (if (has(100)) "b9" else "")
        return base + q + s + (if (x.isEmpty()) "" else "($x)") + (if (c.bass != c.root) "/" + names[Math.floorMod(Math.round(c.bass / 100.0).toInt(), 12)] else "")
    }

    fun theme(t: Theme, clock: Clock, title: String): String {
        val b = StringBuilder("  $title  [${t.scheme}] score %.1f  compass ${name(t.low)}..${name(t.high)}\n".format(t.score))
        val bars = Math.round(t.lengthQ / clock.barQ).toInt(); val g = clock.step
        for (i in 0 until bars) {
            val a = i * clock.barQ; val z = a + clock.barQ
            val ch = t.chart.spans.filter { it.end > a + 0.01 && it.at < z - 0.01 && (it.at >= a - 0.01 || i % clock.unitBars == 0 || true) }.joinToString(" ") { (if (it.at < a - 0.01) "(" + chord(it.chord) + ")" else chord(it.chord)) }
            var at = a; val x = StringBuilder()
            for (n in t.tones) if (n.at >= a - 1e-6 && n.at < z - 1e-6) {
                if (n.at > at + 0.01) x.append("z").append(Math.round((n.at - at) / g)).append(' ')
                x.append(name(n.cents)).append(Math.round(n.dur / g)).append(' '); at = n.end
            }
            if (at < z - 0.01 && t.tones.none { it.at < a && it.end > a + 0.01 } || at > a && at < z - 0.01) x.append("z").append(Math.round((z - at) / g))
            b.append("    %3d | %-26s| %s\n".format(i + 1, ch, x))
            if ((i + 1) % (clock.phraseUnits * clock.unitBars) == 0 && i + 1 < bars) b.append("        |\n")
        }
        return b.toString()
    }

    fun piece(p: WesternPiece): String {
        val s = p.plan.style; val c = p.plan.clock
        val b = StringBuilder("== ${s.id} seed ${p.request.seed}: ${p.title.en}   ${s.scale} ${s.harmony} ${s.rhythm} ${p.plan.speech}, ${s.instruments.entries.joinToString(" ") { "${it.key.name.lowercase()}=${it.value}" }}\n")
        b.append("   tonic ${names[Math.floorMod(Math.round(p.plan.home).toInt(), 12)]}, %.0f quarters a minute, %s quarters a bar, step = 1/%.0f quarter\n".format(p.plan.sections[0].qpm, c.barQ.toString().removeSuffix(".0"), 1 / c.step))
        for (l in p.plan.sections.filter { it.movement == 0 && it.tune != null }.map { it.theme }.distinct()) b.append(theme(p.plan.theme(l, 0), c, "Theme $l"))
        b.append("   form: " + p.plan.sections.joinToString(" | ") { "${it.label} ${it.units * c.unitBars + it.extraBars}b ${if (it.tune == null) "-" else it.tune!!.name.lowercase() + " " + it.manner.name.lowercase()}" } + "\n")
        return b.toString()
    }

    @JvmStatic fun main(a: Array<String>) {
        for (id in a[0].split(",")) for (seed in a[1].split(",")) {
            val s = Styles.find(id) ?: TestStyles.get(id)
            println(piece(Contract.of(s, seed.toLong(), a.getOrNull(2)?.toInt() ?: 120)))
        }
    }
}
