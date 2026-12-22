package com.storescore.engine.compose.western

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.Character
import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.Fingerprint
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Kind
import com.storescore.engine.compose.Roman
import com.storescore.engine.compose.TestStyles
import com.storescore.engine.compose.mod
import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** What a teacher would mark: is there a theme, does it come back, does it sing, does the harmony carry it, can the instruments play it. */
class WesternMusicTest {
    private val styles = TestStyles.all.filter { it.category != StyleCategory.MIDDLE_EASTERN && it.category != StyleCategory.HASIDIC }
    private fun of(s: StyleSpec, seed: Long, d: Int = 200) = Contract.of(s, seed, d)
    private fun p0(s: StyleSpec) = of(s, 1, 60).plan
    /** The tune in quarters from the start of its section, graces left out. */
    private fun tune(p: WesternPiece, i: Int): List<Pair<Double, NoteEvent>> {
        val x = p.plan.sections[i]; val role = x.tune ?: return emptyList()
        val all = p.events(i).filter { it.role == role && it.start < (if (x.final) x.closeFrame - 4000 else Long.MAX_VALUE) }
        // Chords of a player who accompanies himself lie below the tune.
        return all.filter { e -> all.none { it !== e && abs(it.start - e.start) < 2200 && it.pitch > e.pitch } && e.frames > SAMPLE_RATE / 9 }.map { (it.start - x.startFrame) / 44100.0 * x.qpm / 60 to it }
    }

    @Test fun theThemeComesBackAndIsRecognised() {
        var same = 0; var all = 0
        for (s in styles) for (seed in 1L..3L) {
            val p = of(s, seed, 240)
            // Loops repeat a line on purpose; something around it has to move.
            fun whole(x: Sec) = p.events(x.index).filter { it.role != Role.DRUMS && it.role != Role.PERC }.map { Triple(it.role, it.pitch, (it.start - x.startFrame) / 9000) }
            val a = p.plan.sections.filter { it.theme == 'A' && it.kind != Kind.SOLO && it.cut == Cut.WHOLE && it.tune != null && !it.final && !(it.manner == Manner.BROAD) && it.units == p.plan.theme('A', 0).units }
            if (a.size < 2) continue
            fun strong(x: Sec) = Stage(p.plan, x).let { c -> Singer.tones(c).filter { it.weight >= 0.6 }.map { Math.round(it.at * 2) to mod(it.cents, 1200) }.toSet() }
            val first = strong(a[0])
            for (b in a.drop(1)) { val t = strong(b); all += first.size; same += first.count { it in t } }
            for (b in a.drop(1)) assertNotEquals("${s.id} $seed told twice in the same words", whole(a[0]), whole(b))
        }
        assertTrue("$same of $all main notes return", same > all * 0.7)
    }

    @Test fun differentSeedsAreDifferentTunes() {
        for (s in styles) {
            val prints = (1L..8L).map { Fingerprint.fingerprint(of(s, it), if (s.melody == MelodyId.ARPEGGIO_TUNE || s.melody == MelodyId.MINIMAL_CELLS || s.melody == MelodyId.AMBIENT_TONES) 9 else 6) }
            for (i in prints.indices) for (j in 0 until i) assertTrue("${s.id} $i/$j ${Fingerprint.overlap(prints[i], prints[j])}", Fingerprint.overlap(prints[i], prints[j]) < 0.12)
        }
    }

    /** Twenty proposals from one recipe have to be twenty pieces. */
    @Test fun twentyProposalsAreTwentyPieces() {
        for (s in styles) {
            val p = (1L..20L).map { of(s, it, 120) }
            val themes = p.map { it.plan.theme('A', 0) }
            assertTrue("${s.id} rhythms", themes.map { t -> t.tones.map { Math.round(it.at * 4) } }.distinct().size >= 15)
            assertTrue("${s.id} openings", themes.map { t -> t.tones.take(7).map { it.cents } }.distinct().size >= (if (s.melody == MelodyId.MINIMAL_CELLS) 15 else 19))
            assertTrue("${s.id} harmonies", themes.map { t -> t.chart.spans.map { it.chord.sym } }.distinct().size >= (if (p[0].plan.world == HarmonicWorld.MONODIC) 1 else if (Changes.looping(s.harmony)) 3 else 5))
            assertTrue("${s.id} plans", p.map { x -> x.plan.sections.map { listOf(it.kind, it.theme, it.units, it.tune, it.roles) } }.distinct().size >= (if (s.instruments.size > 2) 9 else 3))
            assertTrue("${s.id} keys", s.tonics.size == 1 || p.map { it.sections[0].rootMidi }.distinct().size >= 2)
            if (s.bpmHigh - s.bpmLow > 5) assertTrue("${s.id} tempi", p.map { it.sections[0].bpm.toInt() }.distinct().size >= 4)
        }
    }

    @Test fun mainNotesAreCarriedByTheHarmony() {
        for (s in styles) {
            var n = 0; var good = 0; var out = 0; var all = 0
            for (seed in 1L..6L) for (letter in "AB") {
                val p = of(s, seed, 120); val t = p.plan.theme(letter, 0)
                for (x in t.tones) {
                    val ch = t.chart.at(x.at + 0.01); val pc = mod(x.cents, 1200); all++
                    // Minor keys own both their sixths and sevenths.
                    val minor = s.scale == ScaleId.HARMONIC_MINOR && pc in setOf(900, 1000)
                    if (!Stage(p.plan, p.plan.sections[0]).mode.inScale(pc) && !ch.has(pc) && !minor) out++
                    if (p.plan.clock.strength(x.at % t.unitQ) < 0.7) continue
                    n++; if (ch.has(pc) || mod(pc - ch.root, 1200).let { it == 200 || it == 900 }) good++
                }
            }
            assertTrue("${s.id} $good of $n", good >= n * 0.8); assertTrue("${s.id} $out of $all outside", out <= all * 0.02)
        }
    }

    @Test fun linesCanBeSung() {
        for (s in styles.filter { it.melody !in setOf(MelodyId.AMBIENT_TONES, MelodyId.MINIMAL_CELLS, MelodyId.ARPEGGIO_TUNE, MelodyId.BAROQUE_SPIN) }) {
            var n = 0; var step = 0; var wide = 0; var lost = 0; var leaps = 0; var sec = 0.0
            for (seed in 1L..4L) {
                val p = of(s, seed)
                for (x in p.plan.sections) {
                    if (x.tune == null) continue
                    val c = Stage(p.plan, x); val l = Singer.play(c, x.tune!!, Singer.tones(c)).filter { it.dur * c.qSec > 0.11 }; sec += (x.endFrame - x.startFrame) / 44100.0
                    for (i in 1 until l.size) {
                        val d = l[i].pitch - l[i - 1].pitch; n++; if (abs(d) <= (if (s.scale.cents.size <= 5) 5.1 else 4.1)) step++; if (abs(d) > 12.6) wide++
                        if (abs(d) >= 4.9 && i + 1 < l.size) { leaps++; val e = l[i + 1].pitch - l[i].pitch; if (abs(e) > 4.6 && (e > 0) == (d > 0)) lost++ }
                    }
                }
            }
            assertTrue("${s.id} steps $step/$n", step > n * 0.68); assertTrue("${s.id} wide $wide/$n", wide <= n * 0.02)
            assertTrue("${s.id} leaps $lost/$leaps", lost <= leaps * 0.2 + 2); assertTrue("${s.id} ${n / sec} notes a second", n / sec < (if (p0(s).speech == Speech.REEL) 4.2 else 3.4))
        }
    }

    /** The first theme says where home is, and comes back to it. */
    @Test fun themesBeginAndEndAtHome() {
        val loops = setOf(HarmonyId.LOFI_LOOP, HarmonyId.HOUSE_VAMP, HarmonyId.FUNK_VAMP, HarmonyId.SYNTHWAVE, HarmonyId.AMBIENT_FLOAT, HarmonyId.MODAL_DRONE, HarmonyId.MINIMALIST, HarmonyId.REGGAE, HarmonyId.JAZZ_MODAL)
        val strict = setOf(StyleCategory.KIDS, StyleCategory.CLASSICAL, StyleCategory.SEASONAL)
        val some = Styles.all.filter { it.category != StyleCategory.MIDDLE_EASTERN && it.category != StyleCategory.HASIDIC }.filterIndexed { i, _ -> i % 12 == 0 }
        var home = 0; var n = 0
        for (s in some + styles) for (seed in 1L..4L) {
            val pl = of(s, seed, 60).plan; if (pl.world != HarmonicWorld.TRIADIC) continue
            val t = pl.theme('A', 0); val first = t.chart.spans[0].chord.root == 0; n++; if (first) home++
            if (s.category in strict) assertTrue("${s.id} $seed opens on ${t.chart.spans[0].chord.sym}", first)
            if (s.harmony in loops) continue
            val last = t.tones.last(); val ch = t.chart.at(last.at + 0.01)
            assertEquals("${s.id} $seed closes on ${ch.sym}", 0, ch.root)
            assertTrue("${s.id} $seed rests on ${last.cents}", mod(last.cents, 1200).let { it == 0 || it in 270..430 || it == 700 })
        }
        assertTrue("$home of $n open at home", home >= n * 0.85)
    }

    /** Whoever hears one minute hears a tune from its first note on, not its second half. */
    @Test fun aPieceBeginsWithTheBeginningOfItsTune() {
        for (s in styles) for (seed in 1L..6L) for (sec in listOf(30, 45, 60, 75, 90)) {
            val p = of(s, seed, sec).plan; if (p.blues) continue
            val x = p.sections.firstOrNull { it.kind == com.storescore.engine.compose.Kind.THEME && it.units >= 2 } ?: continue
            assertEquals("${s.id} $seed $sec s enters its tune late", 0, Stage(p, x).firstUnit())
        }
    }

    @Test fun phrasesComeToRest() {
        for (s in styles) for (seed in 1L..6L) {
            val t = of(s, seed, 60).plan.theme('A', 0); if (p0(s).blues) continue
            val half = t.tones.lastOrNull { it.at < t.lengthQ / 2 }!!; val last = t.tones.last()
            assertTrue("${s.id} $seed no close", last.close && half.close)
            assertTrue("${s.id} $seed ends on ${last.cents}", t.chart.at(last.at).has(mod(last.cents, 1200)))
            assertTrue("${s.id} $seed the last note is short", last.dur >= t.tones.map { it.dur }.average())
        }
    }

    /** Harmony keeps a third away from the tune while it sounds, and under it unless the tune itself is a low voice. */
    @Test fun theTuneIsNeverCovered() {
        val bad = ArrayList<String>()
        val shared = styles.filter { Role.LEAD in it.instruments && Role.CHORDS in it.instruments }.flatMap { s -> listOf(Core.GRAND_PIANO, Core.NYLON_GUITAR).map { s.copy(id = s.id + it, instruments = s.instruments + (Role.LEAD to it) + (Role.CHORDS to it)) } }
        for (s in styles.filter { Role.LEAD in it.instruments } + shared) {
            var over = 0L; var sum = 0L
            for (seed in 1L..3L) { val p = of(s, seed); for (x in p.plan.sections) {
                if (x.tune != Role.LEAD || x.final) continue
                val c = Stage(p.plan, x); c.tune = Singer.play(c, Role.LEAD, Singer.tones(c))
                val ev = p.events(x.index); val ch = ev.filter { it.role == Role.CHORDS || it.role == Role.PAD || it.role == Role.ARP }
                for (n in ev) if (n.role == Role.LEAD && n.frames > 6000) { sum += n.frames; if (ch.any { it.start < n.end - 6500 && minOf(it.end, it.start + SAMPLE_RATE / 2) > n.start + 6500 && (if (c.over || n.pitch < Stage.LOW) abs(it.pitch - n.pitch) < 2.5 else it.pitch > n.pitch - 2.5) }) over += n.frames }
            } }
            if (over > sum * 0.04) bad += "${s.id} covered ${over * 100 / sum}%"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun windPlayersBreathe() {
        for (s in Styles.all.filterIndexed { i, x -> i % 9 == 0 && x.category != StyleCategory.MIDDLE_EASTERN && x.category != StyleCategory.HASIDIC && x.instruments[Role.LEAD]?.let { Player(it).breathes } == true }) {
            val p = of(s, 5, 120); var from = 0L; var end = 0L; var worst = 0L
            for (x in p.plan.sections) if (x.tune == Role.LEAD) for (e in p.events(x.index)) if (e.role == Role.LEAD) { if (e.start > end + SAMPLE_RATE / 14) from = e.start; end = maxOf(end, e.end); if (e.start < p.plan.sections.last().closeFrame) worst = maxOf(worst, end - from) }
            assertTrue("${s.id} ${worst / SAMPLE_RATE}s in one breath", worst < SAMPLE_RATE * 14L)
        }
    }

    @Test fun chordShapesFitALeftHand() {
        val symbols = listOf("I", "i", "V7", "ii7", "IM7", "IV", "vi", "bVII", "iih7", "V7b9", "IM9", "iv", "V7s", "#io7", "ii9", "V13", "bIIM7")
        for (id in listOf(Core.NYLON_GUITAR, Core.UKULELE, Core.MANDOLIN, Core.BANJO, Core.BOUZOUKI)) { val t = Player(id).tuning!!; for (tonic in 36..59) { val f = Fretboard(t, tonic.toDouble()); for (y in symbols) {
            val ch: Chord = Roman.parse(y); val g = f.shape(ch, true, 72.0)
            assertTrue("$id $y on $tonic ${g.toList()}", g.size in 2..t.size)
            for (x in g) assertTrue("$id $y $x", ch.has(Math.round((x - tonic) * 100).toInt()))
            // Every note on a string of its own, the fretted ones within a hand's span.
            fun fits(i: Int, used: Int, lo: Int, hi: Int): Boolean { if (i == g.size) return true; for (s in t.indices) if (used and (1 shl s) == 0) { val fr = Math.round(g[i]).toInt() - t[s]; if (fr < 0 || fr > 12) continue; val a = if (fr == 0) lo else minOf(lo, fr); val b = if (fr == 0) hi else maxOf(hi, fr); if (b - a <= 3 || b == 0) if (fits(i + 1, used or (1 shl s), a, b)) return true }; return false }
            assertTrue("$id $y on $tonic ${g.toList()}", fits(0, 0, 99, 0))
        } } }
    }

    @Test fun theBassKnowsWhereItGoes() {
        for (s in styles.filter { it.bass in setOf(BassId.WALKING, BassId.ROOT_FIFTH, BassId.OOM, BassId.ROOTS_LONG, BassId.BOSSA, BassId.ARCO_LINE, BassId.BAROQUE_WALK, BassId.SYNCOPATED) && Role.BASS in it.instruments }) {
            var hit = 0; var n = 0; var led = 0; var w = 0
            for (seed in 1L..4L) { val p = of(s, seed); for (x in p.plan.sections) {
                if (Role.BASS !in x.roles || Role.BASS in x.enters) continue
                val c = Stage(p.plan, x); if (c.plan.world != HarmonicWorld.TRIADIC) continue
                val notes = Bass(c).write()
                for (sp in c.chart.spans) { n++; if (notes.any { abs(it.at - sp.at) < 0.55 * c.clock.stretch && mod(Math.round((it.pitch - x.tonic) * 100).toInt() - sp.chord.bass, 1200) == 0 }) hit++ }
                if (s.bass == BassId.WALKING) for (i in 1 until notes.size) if (c.chart.spans.any { abs(it.at - notes[i].at) < 0.01 && it.at > 0 }) { w++; if (abs(notes[i].pitch - notes[i - 1].pitch).let { it <= 2.1 || abs(it - 5) < 0.1 || abs(it - 7) < 0.1 }) led++ }
            } }
            assertTrue("${s.id} roots $hit/$n", hit >= n * 0.85); assertTrue("${s.id} led $led/$w", led >= w * 0.8)
        }
    }

    @Test fun anHourIsComposedAsAnHour() {
        val some = StyleCategory.entries.filter { it != StyleCategory.MIDDLE_EASTERN && it != StyleCategory.HASIDIC }.flatMap { cat -> Styles.all.filter { it.category == cat }.sortedBy { it.instruments.size }.let { listOf(it.first(), it[it.size / 2]) } }
        val bad = ArrayList<String>()
        for (s in some) for (d in listOf(900, 3600)) for (seed in 1L..2L) {
            val p = of(s, seed, d); val id = "${s.id} $d seed $seed"; val m = p.plan.sections.groupBy { it.movement }.values.toList()
            fun need(ok: Boolean, what: String) { if (!ok) bad += "$id: $what" }
            val sec = m.map { (it.last().endFrame - it.first().startFrame) / 44100.0 }
            need(m.size in (if (d == 900) 3..6 else 8..14), "${m.size} movements"); need(sec.min() > 110 && sec.max() < 590, "lengths $sec")
            val kinds = m.map { it[0].character }; need(kinds.distinct().size >= minOf(4, m.size), "$kinds")
            for (i in 1 until m.size) need(kinds[i] != kinds[i - 1] && m[i].map { it.label } != m[i - 1].map { it.label }, "$i like its neighbour")
            fun rate(k: Character) = m.single { it[0].character == k }.let { l -> l.sumOf { p.events(it.index).size } / ((l.last().endFrame - l[0].startFrame) / 44100.0) }
            // What dies within a second has to keep striking, so a music box alone cannot stand still.
            val brief = p.plan.band.pitched.all { com.storescore.engine.compose.Ring.of(p.plan.band.of(it).id, 72.0) < 1.3 }
            val top = rate(Character.SUMMIT); val still = rate(Character.SOLILOQUY); need(top >= still * (if (brief) 1.03 else if (p.plan.speech == Speech.AMBIENT) 1.2 else 1.4), "summit %.1f, still centre %.1f notes a second".format(top, still))
            need(m.last().any { it.theme == 'A' && it.owner == 0 && it.tune != null }, "the first theme does not come home")
            if (s.tonics.isEmpty() && d == 3600) need(p.sections.map { it.rootMidi }.distinct().size >= 3, "one key")
        }
        assertTrue("${bad.size}:\n" + bad.take(20).joinToString("\n"), bad.isEmpty())
    }

    @Test fun fieldsMatter() {
        val b = TestStyles.get("soul")
        fun all(s: StyleSpec) = (1L..4L).flatMap { of(s, it).let { p -> p.sections.indices.flatMap { i -> p.events(i) } } }
        fun lead(s: StyleSpec) = (1L..8L).sumOf { of(s, it).plan.theme('A', 0).tones.size }
        assertTrue("${lead(b.copy(density = 0.9f))} ${lead(b.copy(density = 0.1f))}", lead(b.copy(density = 0.9f)) > lead(b.copy(density = 0.1f)) * 1.25)
        assertTrue(all(b.copy(energy = 0.95f)).map { it.velocity }.average() > all(b.copy(energy = 0.05f)).map { it.velocity }.average())
        assertTrue(all(b.copy(ornament = 0.95f)).count { it.role == Role.LEAD } > all(b.copy(ornament = 0f)).count { it.role == Role.LEAD } * 1.05)
        fun rich(s: StyleSpec) = (1L..8L).flatMap { of(s, it).plan.theme('A', 0).chart.spans }.map { it.chord.tones.size }.average()
        assertTrue(rich(b.copy(harmony = HarmonyId.POP_DIATONIC, color = 1f)) > rich(b.copy(harmony = HarmonyId.POP_DIATONIC, color = 0f)) + 0.2)
        assertEquals(EnergyCurve.entries.size, EnergyCurve.entries.map { cv -> of(b.copy(curve = cv), 3, 300).sections.map { it.energy } }.distinct().size)
    }

    /** What the app plays: a style with instruments the listener chose. Whoever is meant to have the tune gets its notes, and everybody chosen is heard. */
    @Test fun chosenInstrumentsGetTheirMusic() {
        val recipes = com.storescore.engine.recipe.Recipes(Styles, com.storescore.engine.synth.SynthBank, com.storescore.engine.compose.ProceduralComposer)
        val bands = listOf(
            listOf(Core.GRAND_PIANO), listOf(Core.FLUTE), listOf(Core.GRAND_PIANO, Core.STRING_ENSEMBLE), listOf(Core.NYLON_GUITAR, Core.UPRIGHT_BASS), listOf(Core.VIOLIN, Core.CELLO, Core.HARP),
            listOf(Core.CLARINET, Core.VIBRAPHONE, Core.UPRIGHT_BASS, Core.KIT_BRUSH), listOf(Core.UPRIGHT_BASS, Core.KIT_BRUSH), listOf(Core.FLUTE, Core.VIOLIN, Core.CELLO, Core.GRAND_PIANO, Core.NYLON_GUITAR, Core.UPRIGHT_BASS, Core.KIT_BRUSH),
        )
        val bad = ArrayList<String>()
        for (id in listOf("bossa-cafe", "campfire", "quiet-strings", "window-house", "lobby-piano", "taverna", "blue-ballad")) for (band in bands) for (seed in 1L..4L) {
            val q = PieceRequest(id, seed, 120, recipe = MusicRecipe(id, band)); val p = recipes.compose(q)
            val base = com.storescore.engine.compose.ProceduralComposer.compose(recipes.spec(q), q) as? WesternPiece ?: continue
            val name = "$id $band seed $seed"; var sung = 0
            for (x in base.plan.sections) {
                val tune = x.tune ?: continue
                val written = base.events(x.index).count { it.role == tune }; val played = p.events(x.index).count { it.role == tune }; sung += played
                if (written == 0 || played < written) bad += "$name ${x.label}: $tune has $played of $written notes"
            }
            if (sung < 20) bad += "$name: $sung notes of tune in two minutes"
            val heard = recipes.players(q); for (b in band) if (b !in heard) bad += "$name: $b does not play"
        }
        assertTrue(bad.take(30).joinToString("\n") + "\n${bad.size}", bad.isEmpty())
    }

    /** A brush sweep is a long hiss. Drawn on every beat at the strength of the taps it buried a whole ballad band. */
    @Test fun brushSweepsStayUnderTheTaps() {
        for (seed in 1L..4L) {
            val p = of(Styles.get("blue-ballad"), seed, 120)
            val hits = p.plan.sections.flatMap { p.events(it.index) }.filter { it.role == Role.DRUMS }
            fun mean(d: DrumSound) = hits.filter { Math.round(it.pitch) == d.ordinal }.map { it.velocity }.average()
            val sweep = mean(DrumSound.BRUSH_SWEEP); val tap = mean(DrumSound.BRUSH_TAP)
            assertTrue("seed $seed: sweeps $sweep, taps $tap", sweep < tap * 0.7)
        }
    }
}
