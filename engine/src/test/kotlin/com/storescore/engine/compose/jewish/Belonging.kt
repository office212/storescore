package com.storescore.engine.compose.jewish

import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.*
import kotlin.math.abs

/** How many long or leaning notes of the tunes stand outside their chord without resolving. */
internal object Belonging {
    /** A note that has to belong: three eighths of the bar or more, or a quarter of it on the downbeat. */
    fun leans(t: Tone, u: Int) = t.dur * 8 >= u * 3 || t.at % u == 0 && t.dur * 4 >= u
    fun strange(s: Strain, u: Int): Pair<Int, Int> {
        var n = 0; var bad = 0
        for ((i, t) in s.tones.withIndex()) if (leans(t, u)) {
            n++; val b = s.bars[t.bar]; val c = b.chord(t.at % u, u)
            if (c.has(t.sem)) continue
            val x = s.tones.getOrNull(i + 1)
            if (x == null || x.bar != t.bar || abs(x.degree - t.degree) != 1 || !b.chord(x.at % u, u).has(x.sem)) bad++
        }
        return n to bad
    }
    /** Share of notes that two sections have in common, among the voices of the tune (whoever plays the second one) and in the whole band. */
    fun alike(p: JewishPiece, x: Sec, y: Sec): Pair<Double, Double> {
        fun face(s: Sec): Set<Triple<Role, Int, Int>> { val f = 60.0 / p.sections[s.index].bpm * SAMPLE_RATE / 2; return p.events(s.index).map { Triple(it.role, Math.round((it.start - p.sections[s.index].startFrame) / f).toInt(), Math.round(it.pitch)) }.toSet() }
        fun share(a: Set<Triple<Role, Int, Int>>, b: Set<Triple<Role, Int, Int>>) = a.intersect(b).size.toDouble() / maxOf(1, a.size, b.size)
        val a = face(x); val b = face(y); val tune = setOf(p.outline.leader, Role.LEAD, Role.COUNTER) + listOfNotNull(Scene(p.outline, y, p.outline.sections.getOrNull(y.index + 1), p::tune).helper)
        return share(a.filter { it.first in tune }.toSet(), b.filter { it.first in tune }.toSet()) to share(a, b)
    }
    @JvmStatic fun main(a: Array<String>) {
        var n = 0; var bad = 0; val per = HashMap<String, IntArray>()
        for ((i, s) in Styles.all.filter { JewishTradition.plays(it) }.withIndex()) {
            val p = JewishTradition.compose(s, PieceRequest(s.id, i.toLong(), 180)) as JewishPiece; val t = p.tune(p.outline.tunes[0])
            for (x in t.strains.values) { val (q, w) = strange(x, t.meter.units); n += q; bad += w; val c = per.getOrPut(t.home.name) { IntArray(2) }; c[0] += q; c[1] += w }
        }
        println("strange long notes $bad of $n = %.1f%%  ".format(bad * 100.0 / n) + per.entries.joinToString { "${it.key} %.1f%%".format(it.value[1] * 100.0 / it.value[0]) })
        for (id in listOf("tish-nigun", "hasidic-dance")) println(id + (1L..10L).joinToString { val p = JewishTradition.compose(Styles.get(id), PieceRequest(id, it, 180)) as JewishPiece; " %.0f/%d".format(p.outline.tunes[0].bpm, p.outline.tunes[0].tonic) } + "  of ${Styles.get(id).bpmLow}..${Styles.get(id).bpmHigh}")
        val n2 = java.util.TreeMap<String, IntArray>(); val ex = HashMap<String, String>()
        for ((i, s) in Styles.all.filter { JewishTradition.plays(it) }.withIndex()) {
            val p = JewishTradition.compose(s, PieceRequest(s.id, 40L + i, 300)) as JewishPiece
            for (q in p.outline.sections) if (q.twist != Twist.NONE) {
                val (t, b) = alike(p, p.outline.sections.first { it.tune === q.tune && it.letter == q.letter && it.part == Part.STRAIN }, q)
                val c = n2.getOrPut("${q.twist}") { IntArray(4) }; c[0]++; if (t > 0.75) c[1]++; if (b > 0.75) c[2]++; if (t > 0.75 && b > 0.75) { c[3]++; val first = p.outline.sections.first { it.tune === q.tune && it.letter == q.letter && it.part == Part.STRAIN }; ex["${s.id} ${q.index}"] = "${q.tune.genre} ${q.letter} ${q.twist} first ${first.second}/${first.texture}/${first.roles.size} now ${q.second}/${q.texture}/${q.roles.size} tune %.2f band %.2f ${s.instruments.values}".format(t, b) }
            }
        }
        for ((k, v) in n2) println("$k n ${v[0]} tune alike ${v[1]} band alike ${v[2]} both ${v[3]}")
        ex.entries.sortedBy { it.key }.forEach { println("${it.key} ${it.value}") }
    }
}
