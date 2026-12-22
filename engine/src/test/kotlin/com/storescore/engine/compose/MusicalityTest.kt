package com.storescore.engine.compose

import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** The rhythm book, the titles, and what every composer owes a listener. */
class MusicalityTest {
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

    @Test fun titlesAreVariedAndBilingual() {
        for (cat in StyleCategory.entries) {
            val s = TestStyles.all[0].copy(category = cat)
            val t = (1L..2000L).map { Titles.make(s, it) }
            assertTrue("$cat ${t.distinct().size}", t.distinct().size > 400)
            for (x in t) { assertTrue(x.en, x.en.split(" ").size in 1..7 && x.en.none { it in 'א'..'ת' }); assertTrue(x.he, x.he.any { it in 'א'..'ת' } && x.he.none { it in 'a'..'z' }) }
        }
    }

    private fun lead(p: Piece, i: Int) = p.events(i).filter { it.role == Role.LEAD }
    private fun e(p: Float): Double = (p - Math.floor(p.toDouble()))
    /** The tune is in one of the two melody parts, or in the only part there is. */
    private fun tuneStart(p: Piece, within: IntRange): Long = within.firstNotNullOfOrNull { i ->
        val tune = p.parts.map { it.role }.let { l -> l.filter { it == Role.LEAD || it == Role.COUNTER }.ifEmpty { l } }; p.events(i).firstOrNull { it.role in tune }?.start
    } ?: Long.MAX_VALUE

    @Test fun quarterTonesAreReal() {
        for (scale in listOf(ScaleId.RAST, ScaleId.BAYATI, ScaleId.SIKAH, ScaleId.HUZAM, ScaleId.SABA, ScaleId.HUSAYNI, ScaleId.IRAQ, ScaleId.SUZNAK)) {
            val p = TestStyles.compose(TestStyles.get("bayati").copy(id = "q$scale", scale = scale), 3, 240)
            val ev = p.sections.indices.flatMap { lead(p, it) }
            val quarter = ev.count { val f = e(it.pitch); f in 0.4..0.6 }
            assertTrue("$scale $quarter/${ev.size}", quarter > ev.size * 0.08)
        }
        val sikah = TestStyles.compose(TestStyles.get("sikahtaqsim"), 1, 100)
        assertEquals(0.5, e(sikah.sections.indices.flatMap { sikah.events(it) }.last { TestStyles.pitched(it) }.pitch), 0.03)
    }

    @Test fun linesAreSingable() {
        for (s in TestStyles.all.filter { it.melody !in setOf(MelodyId.AMBIENT_TONES, MelodyId.MINIMAL_CELLS, MelodyId.ARPEGGIO_TUNE) }) {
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

    @Test fun differentSeedsAreDifferentTunes() {
        for (s in TestStyles.all) {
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
            // A theme has 25 to 51 notes and may come back once word for word, as people like it to. More than that is a copy.
            assertTrue("$id repeats $longest notes verbatim", longest <= 45)
        }
    }

    /** What a 15-second audition and a shop at opening time hear first. */
    @Test fun theTuneArrivesSoon() {
        for (s in TestStyles.all.filter { Role.LEAD in it.instruments && it.melody != MelodyId.AMBIENT_TONES }) for (d in listOf(15, 60, 200, 590, 3600)) {
            val p = TestStyles.compose(s, 4, d)
            val first = tuneStart(p, p.sections.indices)
            assertTrue("${s.id} $d tune after ${first / SAMPLE_RATE}s", first < SAMPLE_RATE * (if (d < 600) 10L else 26L))
        }
    }

    @Test fun trillsNameTheirUpperNoteAndNothingIsHeldForever() {
        var trills = 0
        for (s in TestStyles.all) for (seed in 1L..3L) { val p = TestStyles.compose(s, seed, 300); for (i in p.sections.indices) for (e in p.events(i)) {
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
            val close = sounds.last().first
            var end = 0L; var worst = 0L; var at = 0L
            for ((a, b) in sounds) { if (a - end > worst && a <= close) { worst = a - end; at = end }; end = maxOf(end, b) }
            if (worst > SAMPLE_RATE * 0.55) bad += "${s.id} $d %.2f s at %.1f".format(worst.toDouble() / SAMPLE_RATE, at.toDouble() / SAMPLE_RATE)
        }
        assertTrue("${bad.size}: ${bad.take(20).joinToString("\n")}", bad.isEmpty())
    }

    /** Sound has to start at once, so the outline and first section together must be nearly free. The median ignores a busy machine. */
    /** Processor time of this thread, not the clock: a busy machine must not decide. */
    @Test fun theFirstSectionIsQuick() {
        val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
        val some = com.storescore.engine.catalog.Styles.all.filterIndexed { i, _ -> i % 60 == 0 }
        val ms = (0 until 3).map { r -> some.map { s -> val t = cpu.currentThreadCpuTime; TestStyles.compose(s, 70L + r, 3600).events(0); (cpu.currentThreadCpuTime - t) / 1e6 }.sorted() }.last()
        println("FIRST median %.1f ms, 95%% %.1f ms".format(ms[ms.size / 2], ms[ms.size * 95 / 100]))
        assertTrue("${ms[ms.size / 2]} ms", ms[ms.size / 2] < 30)
    }
}
