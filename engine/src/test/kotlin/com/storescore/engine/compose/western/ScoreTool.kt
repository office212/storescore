package com.storescore.engine.compose.western

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.compose.ScoreDump
import com.storescore.engine.compose.TestStyles
import com.storescore.engine.model.*

/** Prints a composed piece section by section so that it can be read like a score. For people, not for the build. */
internal object ScoreTool {
    fun head(x: Sec) = "#${x.index} mv${x.movement} ${x.character ?: ""} ${x.label} ${x.kind} ${x.theme}${x.occurrence} ${x.cut} units ${x.units}+${x.extraBars} ${x.manner} ${x.texture} on ${ScoreDump.name(x.tonic)} q=%.1f lvl %.2f ${x.roles} tune ${x.tune} %.1fs..%.1fs enters ${x.enters}".format(x.qpm, x.level, x.startFrame / 44100.0, x.endFrame / 44100.0)
    fun section(p: WesternPiece, i: Int): String {
        val x = p.plan.sections[i]; val c = Stage(p.plan, x); val sb = StringBuilder(head(x) + "\n")
        val ev = p.events(i); val g = c.clock.step
        val n = Math.ceil((c.bodyQ + (if (x.final) c.unitQ else 0.0)) / c.unitQ - 1e-6).toInt()
        for (u in 0 until n) {
            val a = if (x.units == 0) u * c.unitQ else c.introQ + u * c.unitQ; val lo = if (u == 0) -1.0 else a
            sb.append(" u$u  | " + c.chart.spans.filter { it.end > lo + 0.01 && it.at < a + c.unitQ - 0.01 }.joinToString(" ") { "%s@%.2g".format(it.chord.sym, it.at - a) } + "\n")
            for (r in Role.entries) {
                val e = ev.filter { it.role == r }.map { ((it.start - x.startFrame) / 44100.0 / c.qSec) to it }.filter { it.first >= lo - 0.06 && it.first < a + c.unitQ - 0.06 }
                if (e.isEmpty()) continue
                val groups = ArrayList<MutableList<Pair<Double, NoteEvent>>>()
                for (y in e) { if (groups.isNotEmpty() && y.first - groups.last()[0].first < 0.11) groups.last().add(y) else groups.add(arrayListOf(y)) }
                sb.append("   %-7s".format(r) + groups.joinToString(" ") { gr ->
                    val q = Math.round((gr[0].first - a) / g * 2) / 2.0
                    (if (q == Math.floor(q)) "%d".format(q.toInt()) else "$q") + ":" + gr.joinToString("+") { y -> if (r == Role.DRUMS || r == Role.PERC) DrumSound.entries[y.second.pitch.toInt()].name.split("_").joinToString("") { it.take(2) } else ScoreDump.name(y.second.pitch.toDouble()) } + (if (r == Role.LEAD || r == Role.COUNTER) "/%.1f".format(gr[0].second.frames / 44100.0 / c.qSec / g) else "")
                } + "\n")
            }
        }
        return sb.toString()
    }
    private val recipes by lazy { com.storescore.engine.recipe.Recipes(Styles, com.storescore.engine.synth.SynthBank, ProceduralComposer) }

    /** style@LEAD=flute+BASS=tuba puts other instruments into a style; style*flute+harp asks the recipe engine, and the seed counts its proposals. */
    fun piece(id: String, seed: Long, sec: Int): WesternPiece {
        val name = id.substringBefore('@').substringBefore('*')
        val b = Styles.find(name) ?: TestStyles.all.find { it.id == name } ?: Styles.all.first { it.id.startsWith(name) }
        if ('*' in id) { val r = recipes.feed(MusicRecipe(b.id, id.substringAfter('*').split("+")), 7, sec).at(seed.toInt()).request; return ProceduralComposer.compose(recipes.arrangement(r).spec, r) as WesternPiece }
        val s = if ('@' !in id) b else b.copy(id = id, instruments = id.substringAfter('@').split("+").associate { Role.valueOf(it.substringBefore('=')) to it.substringAfter('=') })
        return ProceduralComposer.compose(s, PieceRequest(s.id, seed, sec)) as WesternPiece
    }

    @JvmStatic fun main(a: Array<String>) {
        for (id in a[0].split(",")) for (seed in a[1].split(",")) {
            val p = piece(id, seed.toLong(), a[2].toInt()); val s = p.plan.style
            println("=== ${s.id} seed $seed \"${p.title.en}\" ${s.scale} ${s.harmony} ${s.rhythm} ${s.melody} ${s.accomp} ${s.bass} ${s.form} ${s.instruments}")
            if (a.size > 3 && a[3] == "form") p.plan.sections.forEach { println(head(it)) }
            else (if (a.size > 3) a[3].split("-").let { it[0].toInt()..it.last().toInt() } else p.plan.sections.indices).forEach { if (it in p.plan.sections.indices) println(section(p, it)) }
        }
    }
}
