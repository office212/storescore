package com.storescore.engine.compose.maqam

import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.*
import org.junit.Test
import java.io.File

/** Scores as a musician of this tradition would read them. With env MAQAM_DUMP="style:seed:seconds[:lead,co,ch,...] ..." they go to MAQAM_OUT. */
internal class MaqamDump {
    @Test fun dump() {
        val what = System.getenv("MAQAM_DUMP") ?: return
        val dir = File(System.getenv("MAQAM_OUT") ?: "build/maqam").apply { mkdirs() }
        for (w in what.split(" ")) { val (id, seed, sec) = w.split(":"); File(dir, "$id-$seed.txt").writeText(text(MaqamPiece(Styles.get(id), PieceRequest(id, seed.toLong(), sec.toInt())))) }
    }

    companion object {
        fun line(th: Theme, tonic: Double, metre: Metre): String = buildString {
            for (u in 0 until th.scheme.length) {
                val st = th.stations[u]
                append("   ${th.scheme[u]} %-14s ".format(st.toString()))
                for (n in th.notes.filter { it.at >= u * th.unitQ - 1e-6 && it.at < (u + 1) * th.unitQ - 1e-6 }) {
                    val p = tonic + n.cents / 100.0
                    append("%s%s ".format(solfege(p) + (if (p < 60) "," else if (p >= 72) "'" else ""), when { n.dur <= 0.26 -> "="; n.dur <= 0.51 -> ""; n.dur <= 1.01 -> "_"; else -> "__" + "%.1f".format(n.dur) }))
                }
                append("\n")
            }
        }

        fun text(p: MaqamPiece): String = buildString {
            append("${p.style.id} '${p.title.en}' / ${p.title.he}  form ${p.plan.form} maqam ${p.plan.maqam}\n")
            val seen = HashSet<Any>()
            for (s in p.plan.sections) {
                append("%6.1fs #%d mv%d %-18s %s %s on %s qpm %.1f cycles %.2f level %.2f leader %s %s\n".format(s.startSec, s.index, s.movement, s.label, s.part, s.iqa.name, solfege(s.tonic), s.qpm, s.quarters / s.iqa.quarters, s.level, p.band.voices.getOrNull(s.leader)?.id, s.stations))
                val i = s.idea ?: continue
                if (seen.add(i)) { append("   ${s.maqam} rate %.1f range ${i.low}..${i.high}\n".format(i.rate)); append(line(p.theme(i), s.tonic, i.metre)) }
            }
            for (x in listOf(1, 2, 3)) p.plan.sections.getOrNull(x)?.let { s -> append("\n-- events of #${s.index}\n"); for (r in Role.entries) {
                val e = p.events(s.index).filter { it.role == r }; if (e.isEmpty()) continue
                append("  $r ${p.style.instruments[r]}\n   "); var bar = 0
                for (n in e) { val q = ((n.start - p.sections[s.index].startFrame) / 44100.0) / s.qSec; val b = (q / s.iqa.quarters + 0.02).toInt(); if (b != bar) { append("\n   "); bar = b }
                    append("%.2f:%s/%.2f%s ".format(q - b * s.iqa.quarters, if (r == Role.DRUMS || r == Role.PERC) DrumSound.entries[n.pitch.toInt()].name else solfege(n.pitch.toDouble()) + ((n.pitch + 0.3) / 12 - 1).toInt(), n.frames / 44100.0 / s.qSec, when (n.articulation) { Articulation.TRILL -> "tr"; Articulation.TREMOLO -> "~"; else -> "" } + if (n.glideFrom.isNaN()) "" else "/")) }
                append("\n") } }
        }
    }
}
