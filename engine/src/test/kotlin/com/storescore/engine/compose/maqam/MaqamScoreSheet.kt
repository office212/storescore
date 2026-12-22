package com.storescore.engine.compose.maqam

import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.*

/**
 * Scores on paper, for reading: every tune once, a line per unit, with its jins, note names (DO RE MI, "-" half-flat, "+" half-sharp; "," below middle C),
 * lengths and the strokes of the iqa' over it, then every part note by note.
 *
 * Arguments: style seed seconds [parts], as often as wanted; or `habits [seeds]` for what the whole catalog's tunes have in common.
 * Or `recipe style instrument,instrument,... seed count [parts]`: what the proposals of a recipe play.
 * Lengths: = sixteenth, none eighth, _ quarter, . dotted eighth or as given in quarters after __
 */
internal object MaqamScoreSheet {
    @JvmStatic fun main(args: Array<String>) {
        if (args.firstOrNull() == "habits") return println(habits(args.getOrNull(1)?.toInt() ?: 3))
        val parts = "parts" in args; val a = args.filter { it != "parts" }
        if (a.firstOrNull() == "recipe") {
            val recipes = com.storescore.engine.recipe.Recipes(Styles, com.storescore.engine.synth.SynthBank, com.storescore.engine.compose.ProceduralComposer)
            val feed = recipes.feed(MusicRecipe(a[1], a[2].split(",")), a[3].toLong())
            for (k in 0 until a[4].toInt()) { val x = feed.at(k); println("proposal $k: ${x.character.en}, ${x.instruments}\n" + text(MaqamPiece(recipes.arrangement(x.request).spec, x.request), parts) + "\n") }
            return
        }
        for (w in a.chunked(3)) println(text(MaqamPiece(Styles.get(w[0]), PieceRequest(w[0], w[1].toLong(), w[2].toInt())), parts) + "\n")
    }

    /** How often tunes say the same thing: closings, rhythms, sequences, summits, held notes, and how far seeds of one style lie apart. */
    fun habits(seeds: Int): String = buildString {
        val mine = Styles.all.filter { MaqamComposer.plays(it) }
        val closes = HashMap<String, HashMap<String, Int>>(); val inPiece = ArrayList<Double>(); val seedClose = ArrayList<Double>()
        var units = 0; var zig = 0; var held = 0; var rests = 0; var repeated = 0; var themes = 0; var once = 0; var seqRuns = 0; val cellShare = ArrayList<Double>(); val notes = ArrayList<Int>()
        for (s in mine) {
            val perSeed = ArrayList<Set<String>>()
            for (k in 1..seeds) {
                val p = MaqamPiece(s, PieceRequest(s.id, k * 17L, 200)); val seen = HashSet<Idea>(); val here = ArrayList<String>()
                for (x in p.plan.sections) { val i = x.idea ?: continue; if (!seen.add(i)) continue; val th = p.theme(i); themes++
                    val top = th.notes.maxOf { it.cents }; val runs = th.notes.withIndex().count { (n, t) -> t.cents == top && (n == 0 || th.notes[n - 1].cents != top) }; if (runs <= 2) once++
                    val rhythms = ArrayList<String>(); val pitches = ArrayList<List<Int>>()
                    for (u in th.scheme.indices) { val l = th.notes.filter { it.at >= u * th.unitQ - 1e-6 && it.at < (u + 1) * th.unitQ - 1e-6 }; if (l.isEmpty()) continue; units++; notes.add(l.size)
                        for (n in 3 until l.size) if (l[n].degree == l[n - 2].degree && l[n - 1].degree == l[n - 3].degree && l[n].degree != l[n - 1].degree) zig++
                        if (l.any { it.dur >= 1.49 }) held++; if (l[0].at - u * th.unitQ > 0.2 || l.zipWithNext().any { (a, b) -> b.at - a.at - a.dur > 0.2 } || (u + 1) * th.unitQ - l.last().at - l.last().dur > 0.2) rests++
                        rhythms.add(l.joinToString { "%.2f".format(it.at - u * th.unitQ) }); pitches.add(l.map { it.degree })
                        if (th.scheme[u] == 'Q') { val c = l.takeLast(6).joinToString(" ") { "${it.degree}" + (if (it.dur >= 1) "_" else "") }; closes.getOrPut(l.last().station.jins.name) { HashMap() }.merge(c, 1, Int::plus); here.add(c) } }
                    for (u in 1 until pitches.size) if (pitches[u] == pitches[u - 1]) repeated++
                    for (u in 2 until pitches.size) if (rhythms[u] == rhythms[u - 1] && rhythms[u - 1] == rhythms[u - 2]) seqRuns++
                    cellShare.add(rhythms.groupBy { it }.values.maxOf { it.size } / rhythms.size.toDouble()) }
                if (here.size > 1) inPiece.add(here.toSet().size / here.size.toDouble()); perSeed.add(here.toSet())
            }
            for (a in perSeed.indices) for (b in 0 until a) if (perSeed[a].isNotEmpty() && perSeed[b].isNotEmpty()) seedClose.add(perSeed[a].count { it in perSeed[b] } / perSeed[a].size.toDouble())
        }
        append("$themes tunes, $units units; notes in a unit %.1f\n".format(notes.average()))
        append("units with a held note %.2f, with a rest %.2f; literal repeats %.2f of units; zigzag notes %.2f a unit; three equal rhythms running %.2f of units\n".format(held / units.toDouble(), rests / units.toDouble(), repeated / units.toDouble(), zig / units.toDouble(), seqRuns / units.toDouble()))
        append("commonest rhythm covers %.2f of a tune; summit reached once or twice in %.2f of tunes\n".format(cellShare.average(), once / themes.toDouble()))
        append("different closings within a piece %.2f; shared by two seeds of a style %.2f\n".format(inPiece.average(), seedClose.average()))
        for ((j, m) in closes) append("  %-10s %4d closings of %4d kinds; commonest %s\n".format(j, m.values.sum(), m.size, m.entries.sortedByDescending { it.value }.take(3).joinToString { "${it.key} (%.0f%%)".format(100.0 * it.value / m.values.sum()) }))
        for (id in listOf("cairo-cafe", "court-samai", "shaded-courtyard", "village-dabke", "aegean-nine", "mizrahi-pop")) { append("$id\n"); for (k in 1L..8L) { val p = MaqamPiece(Styles.get(id), PieceRequest(id, k, 200)); append("   $k ${p.plan.form} on ${solfege(p.plan.sections[0].tonic)} qpm %.0f, ${p.plan.sections.joinToString("") { it.label.replace("Verse ", "V").replace("Khana ", "K").take(2) + " " }} road ${p.plan.sections.flatMap { it.stations }.distinct().joinToString(" ")} leaders ${p.plan.sections.map { p.band.voices.getOrNull(it.leader)?.id }.distinct()}\n".format(p.plan.sections.last().qpm)) } }
    }

    private fun strokes(i: Iqa): String = i.plain[0].chunked(4).joinToString(" ") { it.uppercase().replace('K', '.') }

        fun line(th: Theme, tonic: Double, metre: Metre): String = buildString {
            for (u in 0 until th.scheme.length) {
                val st = th.stations[u]
                append("   ${th.scheme[u]} %-14s ".format(st.toString()))
                for (n in th.notes.filter { it.at >= u * th.unitQ - 1e-6 && it.at < (u + 1) * th.unitQ - 1e-6 }) {
                    val p = tonic + n.cents / 100.0
                    append("%s%s ".format(solfege(p) + (if (p < 60) "," else if (p >= 72) "'" else ""), when { n.dur <= 0.26 -> "="; n.dur <= 0.51 -> ""; n.dur <= 0.76 -> "."; n.dur <= 1.01 -> "_"; else -> "__" + "%.1f".format(n.dur) }))
                }
                append("\n")
            }
        }

        fun text(p: MaqamPiece, parts: Boolean): String = buildString {
            append("${p.style.id} '${p.title.en}' / ${p.title.he}  form ${p.plan.form} maqam ${p.plan.maqam}\n")
            for (i in p.plan.sections.map { it.iqa }.distinct()) append("  iqa' ${i.name}: ${strokes(i)}  (a sign is a sixteenth; a line below is ${i.unitEighths} eighths, ${i.unitEighths * 0.5 / i.quarters} cycles)\n")
            val seen = HashSet<Any>()
            for (s in p.plan.sections) {
                append("%6.1fs #%d mv%d %-18s %s %s on %s qpm %.1f cycles %.2f level %.2f leader %s %s\n".format(s.startSec, s.index, s.movement, s.label, s.part, s.iqa.name, solfege(s.tonic), s.qpm, s.quarters / s.iqa.quarters, s.level, p.band.voices.getOrNull(s.leader)?.id, s.stations))
                val i = s.idea ?: continue
                if (seen.add(i)) { append("   ${s.maqam} rate %.1f range ${i.low}..${i.high}\n".format(i.rate)); append(line(p.theme(i), s.tonic, i.metre)) }
            }
            if (parts) for (x in p.plan.sections.indices) p.plan.sections.getOrNull(x)?.let { s -> append("\n-- events of #${s.index}\n"); for (r in Role.entries) {
                val e = p.events(s.index).filter { it.role == r }; if (e.isEmpty()) continue
                append("  $r ${p.style.instruments[r]}\n   "); var bar = 0
                for (n in e) { val q = ((n.start - p.sections[s.index].startFrame) / 44100.0) / s.qSec; val b = (q / s.iqa.quarters + 0.02).toInt(); if (b != bar) { append("\n   "); bar = b }
                    append("%.2f:%s/%.2f%s ".format(q - b * s.iqa.quarters, if (r == Role.DRUMS || r == Role.PERC) DrumSound.entries[n.pitch.toInt()].name else solfege(n.pitch.toDouble()) + ((n.pitch + 0.3) / 12 - 1).toInt(), n.frames / 44100.0 / s.qSec, when (n.articulation) { Articulation.TRILL -> "tr"; Articulation.TREMOLO -> "~"; else -> "" } + if (n.glideFrom.isNaN()) "" else "/")) }
                append("\n") } }
        }
    }
