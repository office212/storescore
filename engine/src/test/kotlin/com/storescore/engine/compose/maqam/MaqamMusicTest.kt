package com.storescore.engine.compose.maqam

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.maqam.MaqamContractTest.Companion.all
import com.storescore.engine.compose.maqam.MaqamContractTest.Companion.mine
import com.storescore.engine.compose.maqam.MaqamContractTest.Companion.piece
import com.storescore.engine.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Rules of the tradition that can be checked on paper. They say that nothing is wrong, not that anything is beautiful. */
internal class MaqamMusicTest {
    private fun themes(sec: Int = 240, seeds: Int = 1, f: (MaqamPiece, Sec, Theme) -> Unit) { for (s in mine) for (k in 1..seeds) { val p = piece(s, 31L * k, sec); val seen = HashSet<Idea>(); for (x in p.plan.sections) { val i = x.idea ?: continue; if (seen.add(i)) f(p, x, p.theme(i)) } } }

    /** Intonation against the usual practice, in cents over the tonic. */
    @Test fun ajnasAreTuned() {
        fun at(scale: ScaleId, d: Int) = Maqamat.of(scale).home.cents(d, true)
        assertTrue("Rast third ${at(ScaleId.RAST, 2)}", at(ScaleId.RAST, 2) in 340..365)
        assertTrue("Bayati second ${at(ScaleId.BAYATI, 1)}", at(ScaleId.BAYATI, 1) in 135..160)
        assertTrue("Saba fourth ${at(ScaleId.SABA, 3)}", at(ScaleId.SABA, 3) in 380..410)
        assertTrue("Hijaz second ${at(ScaleId.HIJAZ, 1)}", at(ScaleId.HIJAZ, 1) in 90..130)
        for (s in listOf(ScaleId.RAST, ScaleId.BAYATI, ScaleId.SIKAH, ScaleId.SABA, ScaleId.HUZAM)) assertTrue("$s", Maqamat.of(s).quarter)
    }

    /** Every tune ends on the tonic, comes to it by step, and stays there. */
    @Test fun everyThemeEndsInAQafla() {
        var n = 0; var step = 0
        themes { p, s, th ->
            val z = th.notes.last(); val before = th.notes.last { it.degree != z.degree }
            assertEquals("${p.style.id} ${s.label}", 0, z.cents); assertTrue("${z.dur}", z.dur >= 0.5)
            n++; if (abs(before.degree - z.degree) == 1) step++
        }
        println("$n themes, $step close by step"); assertTrue(step > n * 0.97)
    }

    /** A melody is a line: mostly steps, leaps rare and never two in a row in the same direction beyond an octave. */
    @Test fun tunesMoveByStep() {
        var steps = 0; var same = 0; var leaps = 0; var wide = 0
        themes(seeds = 2) { _, _, th -> for (k in 1 until th.notes.size) when (abs(th.notes[k].degree - th.notes[k - 1].degree)) { 0 -> same++; 1 -> steps++; 2 -> leaps++; in 3..4 -> { leaps++; wide++ } else -> { leaps++; wide += 1 } } }
        val n = (steps + same + leaps).toDouble()
        println("steps %.3f repeated %.3f leaps %.3f of which a fourth or more %.3f".format(steps / n, same / n, leaps / n, wide / n))
        assertTrue(steps / n > 0.62); assertTrue(leaps / n < 0.16); assertTrue(wide / n < 0.07)
    }

    /** Whatever is sung belongs to the jins of the moment or is its leading tone. */
    @Test fun everyNoteBelongsToItsJins() = themes { p, s, th ->
        for (x in th.notes) {
            val st = x.station; val ok = x.cents == st.cents(x.degree, true) || x.cents == st.cents(x.degree, false)
            val lead = x.dur <= 1.01 && (abs(st.rootCents - x.cents) in 40..130 || abs(st.cents(st.rest, false) - x.cents) in 40..130)
            assertTrue("${p.style.id} ${s.label} ${x.cents} in $st", ok || lead)
        }
    }

    /** Dum and tak of the leading drum stand where the iqa' has them. */
    @Test fun theDrumKeepsTheIqa() {
        val dum = setOf(DrumSound.DUM, DrumSound.BENDIR_DUM, DrumSound.DAVUL_DUM, DrumSound.DAF_DUM, DrumSound.KICK, DrumSound.KICK_SOFT).map { it.ordinal }
        for (s in mine.filter { it.rhythm != RhythmId.DEEP_HOUSE && it.rhythm != RhythmId.HOUSE && (Role.DRUMS in it.instruments || Role.PERC in it.instruments) }) {
            val p = piece(s, 12, 120)
            for (x in p.plan.sections.filter { it.part == Part.TUNE }) {
                val e = p.events(x.index).filter { MaqamContractTest.drum(it.role) && it.pitch.toInt() in dum }
                val cycles = (x.quarters / x.iqa.quarters + 1e-6).toInt()
                for (c in 0 until cycles - 1) for (d in x.iqa.dums) {
                    val at = p.sections[x.index].startFrame + (c * x.iqa.quarters + d) * x.qSec * 44100
                    assertTrue("${s.id} ${x.iqa.name}: no dum at $d of cycle $c in ${x.label}", e.any { abs(it.start - at) < 44100 * 0.13 })
                }
            }
        }
    }

    /** The strokes every student learns, on eighths. */
    @Test fun iqaatAreTheRealOnes() {
        fun bare(i: Iqa) = (0 until i.steps step 2).joinToString("") { x -> when { i.dums.contains(x * 0.25) -> "D"; i.taks.contains(x * 0.25) -> "T"; else -> "-" } }
        assertEquals("DT-TD-T-", bare(Iqaat.maqsum)); assertEquals("DD-TD-T-", bare(Iqaat.baladi)); assertEquals("DT-DD-T-", bare(Iqaat.saidi))
        assertEquals("D--T-DDT--", bare(Iqaat.samai)); assertEquals("D-T-D-TTT", bare(Iqaat.karsilama))
    }

    /** Quarter tones are in the notes that sound, whatever the instrument, a piano too. */
    @Test fun quarterTonesArePlayed() {
        val s = Styles.get("cairo-cafe").copy(id = "x", scale = ScaleId.RAST, instruments = mapOf(Role.LEAD to "grand_piano", Role.CHORDS to "grand_piano", Role.BASS to "upright_bass"))
        val e = (1L..8L).map { MaqamContractTest.tune(all(piece(s, it, 120)), Role.LEAD) }
        fun share(l: List<NoteEvent>) = l.count { abs(it.pitch - Math.round(it.pitch)) > 0.3 } / l.size.toDouble()
        println("half-flat notes on a piano in Rast: " + e.joinToString { "%.2f".format(share(it)) })
        assertTrue(share(e.flatten()) > 0.12); assertTrue(e.all { share(it) > 0.05 }) // some take the road through Nahawand and Hijaz
    }

    /** The refrain comes back as the same tune. */
    @Test fun refrainsReturn() {
        var back = 0; var n = 0
        for (s in mine) { val p = piece(s, 77, 240); if (p.plan.form == Form.TAQSIM) continue; n++; val r = p.plan.sections.mapNotNull { it.idea }; if (r.size - r.toSet().size >= 1) back++ }
        println("$back of $n pieces of four minutes bring a tune back note for note"); assertTrue(back > n * 0.95)
    }

    /** A unit that hammers one note where a phrase should be means that its road and its range did not agree. */
    @Test fun phrasesMove() {
        val stuck = ArrayList<String>(); var seesaw = 0; var n = 0
        for (s in com.storescore.engine.catalog.Styles.all.filter { MaqamComposer.plays(it) }) for (seed in 1L..4L) {
            val p = MaqamPiece(s, PieceRequest(s.id, seed, 300))
            for (x in p.plan.sections) { val i = x.idea ?: continue; val th = p.theme(i)
                for (u in th.scheme.indices) { val l = th.notes.filter { it.at >= u * th.unitQ - 1e-6 && it.at < (u + 1) * th.unitQ - 1e-6 }; n++
                    if (l.size >= 4 && l.map { it.degree }.distinct().size == 1) stuck.add("${s.id} $seed ${x.label} unit $u")
                    if (l.size >= 5 && l.map { it.degree }.distinct().size == 2) seesaw++ } }
        }
        println("units of five notes and more on two pitches: $seesaw of $n")
        assertTrue("$seesaw of $n units go to and fro between two notes", seesaw < n * 0.04)
        assertTrue("${stuck.size} of $n: ${stuck.take(8)}", stuck.size <= n / 2000)
    }

    /** Who plays a style to a customer has ten seconds. */
    @Test fun theLeadIsHeardWithinTenSeconds() {
        val late = ArrayList<String>()
        for (s in com.storescore.engine.catalog.Styles.all.filter { MaqamComposer.plays(it) }) for (seed in 1L..8L) for (d in intArrayOf(15, 60, 180)) {
            val p = MaqamPiece(s, PieceRequest(s.id, seed * 37, d)); val tune = p.parts.map { it.role }.filter { it == Role.LEAD || it == Role.COUNTER }.ifEmpty { continue }
            val at = (0..minOf(3, p.sections.lastIndex)).firstNotNullOfOrNull { i -> p.events(i).firstOrNull { it.role in tune }?.start } ?: Long.MAX_VALUE
            if (at > SAMPLE_RATE * 10L) late.add("${s.id} $seed $d")
        }
        assertTrue("${late.size}: ${late.take(9)}", late.isEmpty())
    }

    /** Drums by themselves are either a real solo, dense and with strings beneath, in festive music and after the first minute and a half, or not there. */
    @Test fun noSparseDrumPassage() {
        val bad = ArrayList<String>(); var solos = 0; val sec = SAMPLE_RATE.toDouble()
        fun check(p: MaqamPiece, name: String) {
            if (p.band.voices.isEmpty() || !p.band.drums) return
            for ((k, s) in p.plan.sections.withIndex()) {
                val solo = s.part == Part.SOLO_DRUMS
                if (solo) { solos++; if (s.startSec < 85 || p.style.energy < 0.66f) bad.add("$name solo at ${s.startSec.toInt()}") }
                val e = p.events(k); val drums = e.filter { it.role == Role.DRUMS || it.role == Role.PERC }.map { it.start / sec }
                val tones = e.filter { it.role != Role.DRUMS && it.role != Role.PERC }
                if (solo && s.seconds > 3) { val n = drums.size / s.seconds; if (n < 4.5) bad.add("$name solo of %.1f strokes a second".format(n)) }
                // Where drums play, some string, wind or pad is never away for two seconds.
                var ends = s.startSec
                for (n in tones) { val a = n.start / sec; if (a - ends > 2 && drums.any { it > ends && it < a }) bad.add("$name ${s.part} drums alone %.1f to %.1f".format(ends, a)); ends = maxOf(ends, a + minOf(n.frames / sec, 1.5)) }
                if (s.startSec + s.seconds - ends > 2.5 && drums.any { it > ends + 0.5 } && !s.last) bad.add("$name ${s.part} drums alone from %.1f".format(ends))
            }
        }
        for (s in com.storescore.engine.catalog.Styles.all.filter { MaqamComposer.plays(it) }) for (seed in 1L..4L) for (d in intArrayOf(60, 210)) check(MaqamPiece(s, PieceRequest(s.id, seed, d)), "${s.id} $seed $d")
        // And the case that showed it: a cafe piece made to order for oud, qanun and darbuka.
        val recipes = com.storescore.engine.recipe.Recipes(com.storescore.engine.catalog.Styles, com.storescore.engine.synth.SynthBank, com.storescore.engine.compose.ProceduralComposer)
        for (d in intArrayOf(60, 210)) { val feed = recipes.feed(MusicRecipe("cairo-cafe", listOf("oud", "qanun", "kit_darbuka")), 7, d); for (k in 0..15) { val x = feed.at(k).request; check(MaqamPiece(recipes.arrangement(x).spec, x), "proposal $k $d") } }
        println("$solos drum solos"); assertTrue("${bad.size}: ${bad.take(12)}", bad.isEmpty() && solos > 0)
    }
}
