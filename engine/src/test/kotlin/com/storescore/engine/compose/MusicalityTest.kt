package com.storescore.engine.compose

import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** Measures the things a teacher would mark: scale, cadence, line, voicing, variety, form. */
class MusicalityTest {
    private val names = TestStyles.all
    private val outlined = names.filter(TestStyles::hasOutline)

    private fun lead(p: Piece, i: Int) = p.events(i).filter { it.role == Role.LEAD }

    @Test fun rhythmsArePairwiseDistinct() {
        // Compared as onset sets on a common grid, so two names for one pattern cannot hide.
        val seen = HashMap<String, RhythmId>()
        for (r in RhythmId.entries) {
            val g = Grooves.of(r)
            for ((n, pat) in listOf("a" to g.a, "b" to g.b, "c" to g.c)) assertTrue("$r $n", pat.lines.isNotEmpty())
            val sig = "${g.steps}:" + g.a.lines.sortedBy { it.sound }.joinToString("|") { l -> l.sound.name + l.hits.joinToString("") { if (it > 0) "x" else "." } }
            assertNull("$r equals ${seen[sig]}", seen.put(sig, r))
            fun flat(p: DrumPattern) = p.lines.joinToString { it.sound.name + it.hits.joinToString("") }
            assertTrue("$r variations", setOf(flat(g.a), flat(g.b), flat(g.c), flat(g.fill)).size == 4)
        }
    }

    @Test fun iqaatHaveTheirSkeletons() {
        val expected = mapOf(
            RhythmId.MAQSUM to "DT.TD.T.", RhythmId.BALADI to "DD.TD.T.", RhythmId.SAIDI to "DT.DD.T.", RhythmId.SAMAI_THAQIL to "D..T.DDT..", RhythmId.KARSILAMA to "D.T.D.T.T", RhythmId.CURCUNA to "D..T.D.T..",
        )
        for ((r, s) in expected) for (p in Grooves.of(r).let { listOf(it.a, it.b, it.c) }) {
            val got = CharArray(s.length) { '.' }
            for (l in p.lines) for ((k, h) in l.hits.withIndex()) if (k % 2 == 0 && h >= 8) { if (l.sound == DrumSound.DUM) got[k / 2] = 'D'; if (l.sound == DrumSound.TEK) got[k / 2] = 'T' }
            assertEquals("$r", s, String(got).let { x -> if (x.startsWith(s.trimEnd('.'))) x.take(s.length) else x }.let { x -> x.indices.joinToString("") { i -> if (s[i] == '.' ) "." else x[i].toString() } })
            for (i in s.indices) if (s[i] == '.') assertNotEquals("$r extra dum at $i", 'D', got[i])
        }
        fun hits(r: RhythmId, d: DrumSound) = Grooves.of(r).a.lines.first { it.sound == d }.hits.indices.filter { k -> Grooves.of(r).a.lines.first { it.sound == d }.hits[k] >= 7 }
        assertEquals(listOf(0), hits(RhythmId.MALFUF, DrumSound.DUM)); assertEquals(listOf(3, 6), hits(RhythmId.MALFUF, DrumSound.TEK))
        assertEquals(listOf(0, 4), hits(RhythmId.AYOUB, DrumSound.DUM)); assertEquals(listOf(0, 3), hits(RhythmId.KHALIJI, DrumSound.DUM))
        assertEquals(listOf(0, 6, 12), hits(RhythmId.BULGAR, DrumSound.KICK))
    }

    /** The tune stays in the scale of its section, except leading tones and applied chords, chromatic approaches and blue inflections. */
    @Test fun leadConformsToScale() {
        for (s in outlined) for (seed in 1L..3L) {
            val p = TestStyles.outlined(s, seed, 240)
            var n = 0; var bad = 0; val which = java.util.TreeMap<Int, Int>()
            for (x in p.outline.sections) {
                val c = SectionContext(p.outline, x)
                for (e in lead(p, x.index)) {
                    n++
                    val cents = mod(Math.round((e.pitch - x.tonic) * 100).toInt(), 1200)
                    val q = (e.start - x.startFrame).toDouble() / SAMPLE_RATE / c.qSec
                    if (!c.mode.inScale(cents) && !c.harmony.at(q).has(cents) && !c.harmony.at(q + 0.2).has(cents)) { bad++; which.merge(cents, 1, Int::plus) }
                }
            }
            val allowed = if (s.melody == MelodyId.BEBOP || s.scale == ScaleId.BLUES) 0.12 else if (c(s) == HarmonicWorld.TRIADIC) 0.06 else 0.0
            if (System.getenv("DBG") != null) println("SC ${s.id} $bad/$n $which")
            assertTrue("${s.id}: $bad of $n outside scale and chord", bad <= n * allowed)
        }
    }
    private fun c(s: StyleSpec) = harmonicWorld(s.harmony, s.scale)

    @Test fun quarterTonesAreReal() {
        for (scale in listOf(ScaleId.RAST, ScaleId.BAYATI, ScaleId.SIKAH, ScaleId.HUZAM, ScaleId.SABA, ScaleId.HUSAYNI, ScaleId.IRAQ, ScaleId.SUZNAK)) {
            val p = TestStyles.compose(TestStyles.get("bayati").copy(id = "q$scale", scale = scale), 3, 240)
            val ev = p.sections.indices.flatMap { lead(p, it) }
            val quarter = ev.count { val f = e(it.pitch); f in 0.4..0.6 }
            assertTrue("$scale $quarter/${ev.size}", quarter > ev.size * 0.08)
            // Nothing may sound a semitone off against a quarter tone of the mode: every pitched part stays inside the section's scale.
            if (p is ComposedPiece) for (x in p.outline.sections) { val m = Mode(x.scale, x.tonic); for (n in p.events(x.index)) if (TestStyles.pitched(n)) assertTrue("$scale ${n.role} ${n.pitch}", m.inScale(mod(Math.round((n.pitch - x.tonic) * 100).toInt(), 1200))) }
        }
        val sikah = TestStyles.compose(TestStyles.get("sikahtaqsim"), 1, 100)
        assertEquals(0.5, e(sikah.sections.indices.flatMap { sikah.events(it) }.last { TestStyles.pitched(it) }.pitch), 0.03)
    }
    private fun e(p: Float): Double = (p - Math.floor(p.toDouble()))

    @Test fun phrasesCadenceAndBreathe() {
        for (s in outlined.filter { it.melody !in setOf(MelodyId.AMBIENT_TONES, MelodyId.MINIMAL_CELLS, MelodyId.TAQSIM) }) {
            var closes = 0; var home = 0; var breaths = 0; var phrases = 0
            for (seed in 1L..4L) {
                val p = TestStyles.outlined(s, seed, 240)
                for (x in p.outline.sections) {
                    if (x.tune != Role.LEAD || x.kind != Kind.THEME) continue
                    val c = SectionContext(p.outline, x)
                    val l = lead(p, x.index); if (l.isEmpty()) continue
                    if (c.harmony.spans.last().chord.root == 0 && x.nextTonic == null) { closes++; val pc = mod(Math.round((l.last().pitch - x.tonic) * 100).toInt(), 1200); if (pc < 5 || pc > 1195 || s.melody == MelodyId.ARPEGGIO_TUNE) home++ }
                    for (ph in 0 until x.phrases) {
                        phrases++
                        val a = x.startFrame + (c.phraseStart(ph) * c.qSec * SAMPLE_RATE).toLong(); val b = a + (c.phraseQ * c.qSec * SAMPLE_RATE).toLong()
                        val inside = l.filter { it.start in a until b }
                        val rest = (listOf(a) + inside.map { it.end }).zip(inside.map { it.start } + b).maxOf { it.second - it.first }
                        if (rest > SAMPLE_RATE * 0.12) breaths++
                    }
                }
            }
            assertTrue("${s.id} closes $home/$closes", home >= closes * 0.8)
            assertTrue("${s.id} breathes $breaths/$phrases", breaths >= phrases * 0.8)
        }
    }

    @Test fun linesAreSingable() {
        for (s in names.filter { it.melody !in setOf(MelodyId.AMBIENT_TONES, MelodyId.MINIMAL_CELLS, MelodyId.ARPEGGIO_TUNE) }) {
            var n = 0; var step = 0; var wide = 0; var unrecovered = 0; var leaps = 0; var dur = 0.0; var notes = 0
            for (seed in 1L..4L) {
                val p = TestStyles.compose(s, seed, 200)
                for (x in p.sections) {
                    val l = lead(p, x.index).filter { it.frames > SAMPLE_RATE * 0.12 }
                    notes += l.size; dur += (x.endFrame - x.startFrame).toDouble() / SAMPLE_RATE
                    for (i in 1 until l.size) {
                        val d = l[i].pitch - l[i - 1].pitch
                        n++; if (abs(d) <= 4.1) step++; if (abs(d) > 12.1) wide++
                        if (abs(d) >= 4.9 && i + 1 < l.size) { leaps++; val d2 = l[i + 1].pitch - l[i].pitch; if (abs(d2) > 2.6 && (d2 > 0) == (d > 0)) unrecovered++ }
                    }
                }
            }
            assertTrue("${s.id} steps $step/$n", step > n * 0.7)
            assertTrue("${s.id} wide $wide", wide <= n * 0.02)
            assertTrue("${s.id} unrecovered $unrecovered/$leaps", unrecovered <= leaps * 0.25 + 2)
            assertTrue("${s.id} busy ${notes / dur}", notes / dur < 3.6)
        }
    }

    @Test fun voicingsMoveLittleAndStayClear() {
        for (s in outlined.filter { c(it) == HarmonicWorld.TRIADIC && Role.CHORDS in it.instruments }) {
            val c0 = TestStyles.outlined(s, 2, 240).outline
            for (x in c0.sections) {
                val c = SectionContext(c0, x); val v = c.voice(Role.CHORDS)
                val vo = Voicer(x.tonic, v.lo, v.hi, true)
                var prev: DoubleArray? = null; var prevBass = 0
                var parallels = 0; var move = 0.0; var k = 0
                for (sp in c.harmony.spans) {
                    val a = vo.next(sp.chord, 3, false)
                    for (i in 1 until a.size) assertFalse("${s.id} mud ${a.toList()}", a[i - 1] < 47 && a[i] - a[i - 1] < 4)
                    // The dominant of a new key is allowed its jump.
                    if (!sp.chord.sym.startsWith("pivot")) prev?.let { p -> move += a.indices.sumOf { abs(a[it] - p[it]) } / a.size; k++
                        val i1 = mod(((p.last() - x.tonic) * 100).toInt() - prevBass, 1200); val i2 = mod(((a.last() - x.tonic) * 100).toInt() - sp.chord.bass, 1200)
                        if (i1 == i2 && (i1 == 0 || i1 == 700) && p.last() != a.last() && prevBass != sp.chord.bass) parallels++ }
                    prev = a; prevBass = sp.chord.bass
                }
                if (k >= 3) assertTrue("${s.id} movement ${move / k}", move / k < 3.2)
                assertTrue("${s.id} parallels $parallels", parallels <= 1)
            }
        }
    }

    @Test fun differentSeedsAreDifferentTunes() {
        for (s in names) {
            // Broken chords share short shapes by nature, so there the comparison spans two chords.
            val size = if (s.melody == MelodyId.ARPEGGIO_TUNE) 10 else 6
            val prints = (1L..6L).map { Fingerprint.fingerprint(TestStyles.compose(s, it, 200), size) }
            for (i in prints.indices) for (j in 0 until i) assertTrue("${s.id} $i/$j ${Fingerprint.overlap(prints[i], prints[j])}", Fingerprint.overlap(prints[i], prints[j]) < 0.12)
        }
    }

    @Test fun anHourHasRealFormAndNoCopies() {
        for (id in listOf("bossa", "jazzballad", "lofi", "bayati", "hasidicdance", "classical", "spa", "house", "minimal", "celtic")) {
            val p = TestStyles.compose(TestStyles.get(id), 5, 3600)
            assertTrue(id, p.sections.map { it.movement }.distinct().size >= 8)
            assertTrue("$id bands", p.sections.map { x -> p.events(x.index).map { it.role }.toSet() }.distinct().size >= 5)
            assertTrue("$id keys", p.sections.map { it.rootMidi }.distinct().size >= 3)
            assertTrue("$id energy", p.sections.maxOf { it.energy } - p.sections.minOf { it.energy } > 0.12)
            val t = Fingerprint.tokens(p)
            val longest = Fingerprint.longestRepeat(t)
            assertTrue("$id repeats $longest notes verbatim", longest <= (if (id == "minimal" || id == "house") 32 else 18))
            // Same label, same movement: never the same notes.
            val byLabel = (p as? ComposedPiece ?: continue).outline.sections.filter { it.tune == Role.LEAD && it.kind == Kind.THEME }.groupBy { it.movement to it.theme }
            fun sig(i: Int) = lead(p, i).map { it.pitch to Math.round((it.start - p.sections[i].startFrame) / (p.sections[i].endFrame - p.sections[i].startFrame).toDouble() * 64) }
            for (l in byLabel.values) for (k in 1 until l.size) {
                assertNotEquals("$id ${l[k - 1].index}", sig(l[k - 1].index), sig(l[k].index))
            }
        }
    }

    @Test fun everyNumericFieldMatters() {
        val b = TestStyles.get("soul")
        fun notes(s: StyleSpec) = TestStyles.compose(s, 3, 200).let { p -> p.sections.indices.flatMap { p.events(it) } }
        fun leadRate(s: StyleSpec) = notes(s).count { it.role == Role.LEAD }
        assertTrue(leadRate(b.copy(density = 0.9f)) > leadRate(b.copy(density = 0.1f)) * 1.3)
        assertTrue(notes(b.copy(energy = 0.95f)).map { it.velocity }.average() > notes(b.copy(energy = 0.05f)).map { it.velocity }.average())
        val j = TestStyles.get("bayati")
        assertTrue(notes(j.copy(ornament = 0.95f)).count { it.role == Role.LEAD } > notes(j.copy(ornament = 0f)).count { it.role == Role.LEAD } * 1.1)
        fun size(s: StyleSpec) = TestStyles.outlined(s, 3, 200).outline.let { o -> o.sections.flatMap { SectionContext(o, it).harmony.spans }.map { it.chord.tones.size }.average() }
        assertTrue(size(b.copy(color = 1f)) > size(b.copy(color = 0f)) + 0.2)
        assertTrue(Balance.parts(b.copy(space = 0.9f)).sumOf { it.reverb.toDouble() } > Balance.parts(b.copy(space = 0.1f)).sumOf { it.reverb.toDouble() })
        val c0 = SectionContext(TestStyles.outlined(b.copy(swing = 0f), 1, 100).outline, TestStyles.outlined(b, 1, 100).outline.sections[1])
        assertTrue(c0.groove.warp(0.25, 0.8) > 0.25)
        fun curve(cv: EnergyCurve) = TestStyles.compose(b.copy(curve = cv), 3, 300).sections.map { it.energy }
        assertEquals(EnergyCurve.entries.size, EnergyCurve.entries.map { curve(it) }.distinct().size)
    }

    @Test fun titlesAreVariedAndBilingual() {
        for (cat in StyleCategory.entries) {
            val s = TestStyles.all[0].copy(category = cat)
            val t = (1L..2000L).map { Titles.make(s, it) }
            assertTrue("$cat ${t.distinct().size}", t.distinct().size > 400)
            for (x in t) { assertTrue(x.en, x.en.split(" ").size in 1..7 && x.en.none { it in 'א'..'ת' }); assertTrue(x.he, x.he.any { it in 'א'..'ת' } && x.he.none { it in 'a'..'z' }) }
        }
    }

    /** The last chord before the closing tonic pulls home, and the tonic then sounds. */
    @Test fun piecesEndWithARealCadence() {
        for (s in outlined.filter { c(it) == HarmonicWorld.TRIADIC }) for (seed in 1L..8L) {
            val p = TestStyles.outlined(s, seed, 120)
            val x = p.outline.sections.last(); val c = SectionContext(p.outline, x)
            val ch = c.harmony.at(c.bodyQ - 0.1)
            assertTrue("${s.id} $seed ${ch.sym}", ch.root != 0 && !ch.sym.contains('/'))
            val landing = x.closeFrame - SAMPLE_RATE * 0.3
            assertTrue("${s.id} $seed", p.events(x.index).any { it.start > landing && TestStyles.pitched(it) && mod(Math.round((it.pitch - x.tonic) * 100).toInt(), 1200) == 0 })
        }
    }

    /** Where no outline says who has the tune, it is one of the two melody parts, or the only part there is. */
    private fun tuneStart(p: Piece, within: IntRange): Long = within.firstNotNullOfOrNull { i ->
        if (p is ComposedPiece) p.outline.sections[i].tune?.let { r -> p.events(i).firstOrNull { it.role == r }?.start }
        else { val tune = p.parts.map { it.role }.let { l -> l.filter { it == Role.LEAD || it == Role.COUNTER }.ifEmpty { l } }; p.events(i).firstOrNull { it.role in tune }?.start }
    } ?: Long.MAX_VALUE

    /** What a 15-second audition and a shop at opening time hear first. */
    @Test fun theTuneArrivesSoon() {
        for (s in names.filter { Role.LEAD in it.instruments && it.melody != MelodyId.AMBIENT_TONES }) for (d in listOf(15, 60, 200, 590, 3600)) {
            val p = TestStyles.compose(s, 4, d)
            val first = tuneStart(p, p.sections.indices)
            assertTrue("${s.id} $d tune after ${first / SAMPLE_RATE}s", first < SAMPLE_RATE * (if (d < 600) 10L else 26L))
        }
    }

    @Test fun trillsNameTheirUpperNoteAndNothingIsHeldForever() {
        var trills = 0
        for (s in names) for (seed in 1L..3L) { val p = TestStyles.compose(s, seed, 300); for (i in p.sections.indices) for (e in p.events(i)) {
            assertTrue("${s.id} ${e.role} held ${e.frames / SAMPLE_RATE}s", e.frames < SAMPLE_RATE * 20)
            if (e.articulation == Articulation.TRILL) { trills++; assertTrue("${s.id} ${e.glideFrom - e.pitch}", e.glideFrom - e.pitch in 0.39f..3.01f) }
        } }
        assertTrue(trills > 0)
    }

    /** The whole catalog: a shorter piece shows its tune within ten seconds. */
    @Test fun everyCatalogStyleShowsItsTuneAtOnce() {
        val late = ArrayList<String>()
        for ((i, s) in com.storescore.engine.catalog.Styles.all.withIndex()) {
            val p = TestStyles.compose(s, 900L + i, if (i % 2 == 0) 15 else 180)
            val first = tuneStart(p, 0..minOf(3, p.sections.lastIndex))
            if (first > SAMPLE_RATE * 10L) late += "${s.id} ${first / SAMPLE_RATE}"
        }
        assertTrue("${late.size}: ${late.take(20)}", late.isEmpty())
    }

    /** No style leaves the air empty: the notes with their measured decay never leave a hole of half a second, section joins included. */
    @Test fun nothingFallsSilent() {
        val bad = ArrayList<String>()
        val all = com.storescore.engine.catalog.Styles.all + TestStyles.all
        // Long pieces are put together differently, so a share of the catalog is checked at half an hour as well.
        for ((i, s, d) in all.mapIndexed { i, s -> Triple(i, s, 120) } + all.withIndex().filter { it.index % 23 == 0 }.map { Triple(it.index, it.value, 1800) }) {
            val p = TestStyles.compose(s, 300L + i, d)
            val sounds = p.sections.indices.flatMap { p.events(it) }.map { it.start to it.start + (TestStyles.audible(s, it) * SAMPLE_RATE).toLong() }
            val close = (p as? ComposedPiece)?.outline?.sections?.last()?.closeFrame ?: sounds.last().first
            var end = 0L; var worst = 0L; var at = 0L
            for ((a, b) in sounds) { if (a - end > worst && a <= close) { worst = a - end; at = end }; end = maxOf(end, b) }
            if (worst > SAMPLE_RATE * 0.55) bad += "${s.id} $d %.2f s at %.1f".format(worst.toDouble() / SAMPLE_RATE, at.toDouble() / SAMPLE_RATE)
        }
        assertTrue("${bad.size}: ${bad.take(20).joinToString("\n")}", bad.isEmpty())
    }

    /** Sound has to start at once, so the outline and first section together must be nearly free. The median ignores a busy machine. */
    @Test fun theFirstSectionIsQuick() {
        val some = com.storescore.engine.catalog.Styles.all.filterIndexed { i, _ -> i % 60 == 0 }
        val ms = (0 until 3).map { r -> some.map { s -> val t = System.nanoTime(); TestStyles.compose(s, 70L + r, 3600).events(0); (System.nanoTime() - t) / 1e6 }.sorted() }.last()
        println("FIRST median %.1f ms, 95%% %.1f ms".format(ms[ms.size / 2], ms[ms.size * 95 / 100]))
        assertTrue("${ms[ms.size / 2]} ms", ms[ms.size / 2] < 30)
    }
}
