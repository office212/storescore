package com.storescore.engine.compose.jewish

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.Fingerprint
import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class JewishTraditionTest {
    private val mine = Styles.all.filter { JewishTradition.plays(it) }
    private fun make(s: StyleSpec, seed: Long, sec: Int) = JewishTradition.compose(s, PieceRequest(s.id, seed, sec)) as JewishPiece
    private fun pitched(e: NoteEvent) = e.role != Role.DRUMS && e.role != Role.PERC
    private fun key(e: NoteEvent) = "${e.role}/${e.start}/${e.frames}/${e.pitch}/${e.velocity}/${e.articulation}/${e.glideFrom}"

    private fun check(p: JewishPiece) {
        val id = "${p.style.id} seed ${p.request.seed} ${p.request.durationSec}s"
        assertEquals(id, p.request.durationSec.toLong() * SAMPLE_RATE, p.totalFrames)
        assertEquals(id, p.totalFrames, p.sections.last().endFrame); assertEquals(id, 0L, p.sections[0].startFrame)
        var sound = 0L
        val melodic = p.style.instruments.keys.any { it != Role.DRUMS && it != Role.PERC }
        for (s in p.sections) {
            if (s.index > 0) assertEquals(id, p.sections[s.index - 1].endFrame, s.startFrame)
            assertTrue("$id empty section ${s.index}", s.endFrame > s.startFrame)
            val ev = p.events(s.index)
            assertTrue("$id ${s.label} ${s.index} silent", ev.isNotEmpty())
            var prev = 0L
            for (e in ev) {
                assertTrue("$id order", e.start >= prev); prev = e.start
                assertTrue("$id outside section", e.start >= s.startFrame && e.start < s.endFrame)
                assertTrue("$id past end", e.end <= p.totalFrames && e.frames > 0)
                assertTrue("$id velocity ${e.velocity}", e.velocity in 0.02f..1f)
                if (pitched(e)) assertTrue("$id ${e.role} pitch ${e.pitch} in ${s.label}", e.pitch in 24f..102f) else assertTrue(e.pitch.toInt() in DrumSound.entries.indices)
                if (pitched(e) || !melodic) {
                    if (sound == 0L) assertTrue("$id starts at ${e.start}", e.start < SAMPLE_RATE / 2)
                    assertTrue("$id silence of ${(e.start - sound) / 44100.0}s in ${s.label} ${s.index}", (e.start - sound) / SAMPLE_RATE.toDouble() < maxOf(3.2, 60.0 / s.bpm * 4.5))
                    sound = maxOf(sound, e.end)
                }
            }
        }
        if (melodic) {
            // The last chord, rolled or struck, stands on the tonic, and whoever leads stops there.
            val end = p.events(p.sections.size - 1).filter(::pitched); val final = end.filter { it.start > end.maxOf { x -> x.start } - 30000 && it.end > sound - 9000 }
            val root = p.sections.last().rootMidi
            assertEquals("$id lowest", 0, Math.floorMod(Math.round(final.minBy { it.pitch }.pitch) - root, 12))
            for (r in listOf(Role.LEAD, Role.COUNTER)) end.lastOrNull { it.role == r }?.let { e -> assertTrue("$id $r", end.any { it.role == r && it.start > e.start - 9000 && Math.floorMod(Math.round(it.pitch) - root, 12) == 0 }) }
            assertTrue("$id rings until ${(p.totalFrames - sound) / 44100.0}", p.totalFrames - sound in SAMPLE_RATE / 3..SAMPLE_RATE * 3L)
        }
        // Everyone the listener chose is heard early.
        val heard = p.sections.filter { it.startFrame < 45L * SAMPLE_RATE }.flatMap { p.events(it.index) }.filter { it.start < 45L * SAMPLE_RATE }.map { it.role }.toSet()
        assertEquals("$id heard early", p.style.instruments.keys, heard)
    }

    private fun all(what: List<StyleSpec>, seconds: (Int) -> Int, seeds: LongRange = 1L..1L) {
        val bad = ArrayList<String>()
        for ((i, s) in what.withIndex()) for (seed in seeds) try { check(make(s, seed * 1000 + i, seconds(i))) } catch (t: Throwable) { bad += "${t.message ?: t}  ${t.stackTrace.firstOrNull { "jewish" in it.className && "Test" !in it.className }}" }
        assertTrue("${bad.size} of ${what.size}:\n" + bad.take(25).joinToString("\n"), bad.isEmpty())
    }

    @Test fun schemesParse() { for ((m, t) in Schemes.everything) { val b = Schemes.parse(t, m); assertTrue(t, b.size == 4 || b.size == 8); assertEquals("$t comes home", 0, b.last().chords.last().root) } }
    @Test fun cadencesFillTheirBars() { for ((f, n) in Cadences.everything) assertEquals(f.text, n, f.lengths.sumOf { abs(it) }); for (m in Shteyger.entries) assertTrue(Cadences.walks(m, Meter(8, 2.0, 4, 4)).distinctBy { it.text }.size >= 40) }

    /** No walk home twice in a tune, and no favourite over the seeds. */
    @Test fun cadencesDiffer() {
        val count = HashMap<String, Int>(); var n = 0; var twice = 0; var tunes = 0
        for (id in listOf("tish-nigun", "hasidic-dance", "wedding-joy", "klezmer-set", "bulgar", "dveykus-nigun")) for (seed in 1L..40L) {
            val p = make(Styles.get(id), seed, 180); val t = p.tune(p.outline.tunes[0]); val u = t.meter.units
            val c = t.strains.values.map { s -> s.tones.filter { it.bar == s.bars.size - 2 }.joinToString(" ") { "${Math.floorMod(it.sem, 12)}:${it.dur}" } }
            tunes++; if (c.toSet().size < c.size) twice++
            for (x in c) { count.merge("$id $x", 1, Int::plus); n++ }
        }
        println("steps and cadences: ${count.size} different in $n, most often ${count.maxBy { it.value }}, twice in a tune $twice of $tunes"); assertTrue(count.values.max() <= 14); assertTrue(twice <= tunes / 20)
    }

    /** The same rule as for the whole catalog, for these styles alone and more seeds. */
    @Test fun nobodyLeavesTheRoom() {
        val bad = ArrayList<String>()
        for ((i, s) in mine.withIndex()) for (d in listOf(15, 120, 200)) {
            val p = make(s, 300L + i, d); val x = p.sections.indices.flatMap { p.events(it) }.map { it.start to it.start + (com.storescore.engine.compose.TestStyles.audible(s, it) * SAMPLE_RATE).toLong() }
            var end = 0L; var worst = 0L; var at = 0L
            for ((a, b) in x) { if (a - end > worst && a <= x.last().first) { worst = a - end; at = end }; end = maxOf(end, b) }
            if (worst > SAMPLE_RATE * 0.55) bad += "${s.id} $d %.2f s at %.1f in ${p.sections.last { it.startFrame <= at }.label}".format(worst.toDouble() / SAMPLE_RATE, at.toDouble() / SAMPLE_RATE)
            val tune = p.sections.take(4).firstNotNullOfOrNull { q -> p.events(q.index).firstOrNull { it.role == Role.LEAD || it.role == Role.COUNTER } }?.start ?: 0
            if (tune > SAMPLE_RATE * 10L) bad += "${s.id} $d tune at ${tune / SAMPLE_RATE}"
        }
        assertTrue("${bad.size}:\n" + bad.take(25).joinToString("\n"), bad.isEmpty())
    }

    @Test fun everyoneStaysOnTheirInstrument() {
        val n = HashMap<String, IntArray>()
        for ((i, s) in mine.withIndex()) { val p = make(s, 500L + i, 90); for (q in p.sections) for (e in p.events(q.index)) if (pitched(e)) {
            val info = com.storescore.engine.synth.SynthBank.info(s.instruments.getValue(e.role)); val c = n.getOrPut("${e.role} ${s.instruments[e.role]} ${info.low}..${info.high}") { IntArray(2) }
            c[0]++; if (e.pitch < info.low - 0.01 || e.pitch > info.high + 0.01) c[1]++
        } }
        val bad = n.filter { it.value[1] > it.value[0] * 0.02 }
        assertTrue(bad.entries.joinToString("\n") { "${it.key} ${it.value.toList()}" }, bad.isEmpty())
    }

    /** A long or leaning note is in its chord or falls a step into it; and no bar is said four times in eight outside the quick dances. */
    @Test fun longNotesBelong() {
        var n = 0; var bad = 0
        for ((i, s) in mine.withIndex()) { val p = make(s, 70L + i, 180); for (t in p.outline.tunes) for (x in p.tune(t).strains.values) { val (a, b) = Belonging.strange(x, t.meter.units); n += a; bad += b } }
        println("steps and strange long notes $bad of $n"); assertTrue("$bad of $n", bad <= n / 200)
    }

    /** The third hearing of a strain is not the first one again: a quarter of the notes of the tune's voices, or of the whole band, are others. */
    @Test fun thirdTimeIsDifferent() {
        var n = 0; val dull = ArrayList<String>()
        for ((i, s) in mine.withIndex()) { val p = make(s, 40L + i, 300); for (q in p.outline.sections) if (q.twist != Twist.NONE) {
            val first = p.outline.sections.first { it.tune === q.tune && it.letter == q.letter && it.part == Part.STRAIN }
            val (tune, band) = Belonging.alike(p, first, q); n++
            if (tune > 0.75 && band > 0.75) dull += "${s.id} ${q.index} ${q.letter} ${q.twist} %.2f %.2f".format(tune, band)
        } }
        println("steps and third times: ${dull.size} of $n too like the first"); assertTrue(dull.take(20).joinToString("\n"), n > 100 && dull.size <= n / 20)
    }

    @Test fun everyStyleShort() = all(mine, { 60 + it % 7 * 17 })
    @Test fun everyStyleThreeMinutes() = all(mine, { 180 }, 1L..2L)
    @Test fun longSets() = all(mine.filterIndexed { i, _ -> i % 17 == 3 }, { intArrayOf(900, 3600, 7205, 14400)[it % 4] })

    @Test fun anyRecipe() {
        val base = mine.first { it.id == "hasidic-dance" }
        val bands = listOf(
            mapOf(Role.LEAD to Core.GRAND_PIANO), mapOf(Role.LEAD to Core.VIOLIN), mapOf(Role.DRUMS to Core.KIT_DARBUKA), mapOf(Role.CHORDS to Core.ACCORDION), mapOf(Role.BASS to Core.TUBA, Role.DRUMS to Core.KIT_ACOUSTIC),
            mapOf(Role.LEAD to Core.GRAND_PIANO, Role.CHORDS to Core.GRAND_PIANO, Role.BASS to Core.GRAND_PIANO), mapOf(Role.LEAD to Core.TUBA, Role.COUNTER to Core.MENS_CHOIR, Role.ARP to Core.QANUN, Role.PAD to Core.WARM_PAD),
            mapOf(Role.LEAD to Core.OUD, Role.COUNTER to Core.VIOLIN, Role.CHORDS to Core.CLARINET, Role.ARP to Core.HARP, Role.PAD to Core.CHOIR_AH, Role.BASS to Core.UPRIGHT_BASS, Role.DRUMS to Core.KIT_BRUSH, Role.PERC to Core.KIT_RIQ),
            mapOf(Role.PAD to Core.STRING_ENSEMBLE, Role.PERC to Core.KIT_FRAME_DRUMS), mapOf(Role.COUNTER to Core.FLUTE),
        )
        val list = ArrayList<StyleSpec>()
        for (b in bands) for (r in RhythmId.entries) list += base.copy(id = "r$r", rhythm = r, instruments = b)
        for (x in ScaleId.entries.filter { !it.maqam }) list += base.copy(id = "s$x", scale = x)
        for (x in AccompId.entries) for (r in listOf(RhythmId.HASIDIC_DANCE, RhythmId.HASIDIC_WALTZ, RhythmId.RUBATO)) list += base.copy(id = "a$x$r", accomp = x, rhythm = r)
        for (x in BassId.entries) for (r in listOf(RhythmId.HORA, RhythmId.HASIDIC_WALTZ, RhythmId.KALAMATIANO)) list += base.copy(id = "b$x$r", bass = x, rhythm = r)
        for (x in FormId.entries) for (c in EnergyCurve.entries) list += base.copy(id = "f$x$c", form = x, curve = c)
        all(list, { 60 + it % 5 * 35 })
    }

    @Test fun aTempoAndKeySetByHandAreKept() {
        for ((i, s) in mine.withIndex()) if (i % 5 == 0) { val x = s.copy(bpmLow = 60 + i % 90, bpmHigh = 60 + i % 90, tonics = listOf(i % 12)); val p = make(x, i.toLong(), 60 + i % 200); check(p); for (q in p.sections) { assertEquals(x.id, x.bpmLow.toFloat(), q.bpm, 0.01f); assertEquals(x.id, i % 12, Math.floorMod(q.rootMidi, 12)) } }
    }

    @Test fun tempoStaysInRange() { for ((i, s) in mine.withIndex()) for (d in listOf(60, 180, 1800)) if (d < 1000 || i % 9 == 0) for (x in make(s, i.toLong(), d).sections) assertTrue("${s.id} $d ${x.bpm} of ${s.bpmLow}..${s.bpmHigh}", x.bpm >= s.bpmLow * 0.97 && x.bpm <= s.bpmHigh * 1.03) }

    @Test fun pureInAnyOrder() {
        for (s in mine.filterIndexed { i, _ -> i % 11 == 0 }) {
            val a = make(s, 42, 400); val b = make(s, 42, 400)
            val fwd = a.sections.indices.map { i -> a.events(i).map(::key) }
            for (i in b.sections.indices.reversed()) assertEquals(s.id, fwd[i], b.events(i).map(::key))
            assertEquals(a.title, b.title); assertEquals(a.parts, b.parts)
        }
    }

    @Test fun seedsGiveOtherTunes() {
        for (s in mine.filterIndexed { i, _ -> i % 7 == 0 }) {
            val prints = (1L..8L).map { Fingerprint.fingerprint(make(s, it, 90), 7) }
            for (i in prints.indices) for (j in 0 until i) assertTrue("${s.id} $i $j ${Fingerprint.overlap(prints[i], prints[j])}", Fingerprint.overlap(prints[i], prints[j]) < 0.25)
        }
    }

    @Test fun startsQuickly() {
        make(mine[0], 1, 180).events(1)
        val t = System.nanoTime(); var n = 0
        for (s in mine.take(60)) { val p = make(s, 5, 180); p.events(0); p.events(1); n++ }
        val ms = (System.nanoTime() - t) / 1e6 / n
        println("outline and first sections: %.1f ms".format(ms)); assertTrue("$ms ms", ms < 60)
    }

    /** The tune as written: closes at home, mostly by step, on the chord where it leans. */
    @Test fun tunesAreSingable() {
        var step = 0; var all = 0; var wide = 0
        for ((i, s) in mine.withIndex()) {
            val p = make(s, i.toLong(), 180)
            for (t in p.outline.tunes) for (x in p.tune(t).strains.values) {
                val id = "${s.id} ${x.letter}\n" + ScoreSheet.strain(x, t.meter)
                assertEquals(id, 0, Math.floorMod(x.tones.last().sem, 12))
                for (k in 1 until x.tones.size) { val d = abs(x.tones[k].sem - x.tones[k - 1].sem); all++; if (d <= 4) step++; if (d > 12) wide++; assertTrue("$id\nleap $d", d <= 15) }
                assertTrue(id, x.tones.maxOf { it.sem } - x.tones.minOf { it.sem } in 4..22)
            }
        }
        println("steps and thirds ${step * 100 / all}%, beyond an octave $wide of $all"); assertTrue(step > all * 0.8)
    }
}
