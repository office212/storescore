package com.storescore.engine.compose.maqam

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.Fingerprint
import com.storescore.engine.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

/** What the renderer and the app rely on, over every style this composer claims and over the bands a user may put together. */
internal class MaqamContractTest {
    companion object {
        val mine = Styles.all.filter { MaqamComposer.plays(it) }
        fun piece(s: StyleSpec, seed: Long, sec: Int) = MaqamPiece(s, PieceRequest(s.id, seed, sec))
        fun all(p: Piece) = p.sections.indices.flatMap { p.events(it) }
        fun text(e: List<NoteEvent>) = e.joinToString { "${it.role} ${it.start} ${it.frames} ${it.pitch} ${it.velocity} ${it.articulation} ${it.glideFrom}" }
        fun drum(r: Role) = r == Role.DRUMS || r == Role.PERC
        /** The leader's own line: the top note where he doubles at the octave. */
        fun tune(e: List<NoteEvent>, role: Role): List<NoteEvent> {
            val o = ArrayList<NoteEvent>()
            for (n in e) if (n.role == role) { val l = o.lastOrNull(); if (l != null && n.start - l.start < 1300) { if (n.pitch > l.pitch) o[o.size - 1] = n } else o.add(n) }
            return o
        }
    }

    private fun collect(what: String, styles: List<StyleSpec> = mine, check: (Int, StyleSpec) -> Unit) {
        val bad = ArrayList<String>()
        for ((i, s) in styles.withIndex()) try { check(i, s) } catch (t: Throwable) { bad.add("${s.id} (${i}): ${t.toString().take(240)} ${t.stackTrace.firstOrNull { "maqam" in it.className && "Contract" !in it.className } ?: ""}") }
        assertTrue("$what: ${bad.size} of ${styles.size} fail\n" + bad.take(30).joinToString("\n"), bad.isEmpty())
    }

    fun check(p: MaqamPiece) {
        val total = p.request.durationSec * SAMPLE_RATE.toLong()
        assertEquals(total, p.totalFrames)
        assertEquals(0L, p.sections.first().startFrame); assertEquals(total, p.sections.last().endFrame)
        for (i in 1 until p.sections.size) assertEquals(p.sections[i - 1].endFrame, p.sections[i].startFrame)
        for (s in p.plan.sections) if (s.part == Part.FLOURISH) assertTrue("${s.seconds} s of prelude in ${p.plan.form}", s.seconds < maxOf(12.0, s.iqa.unitEighths * 0.5 * s.qSec * 8.2))
        for (s in p.sections) assertTrue("empty section ${s.label}", s.endFrame > s.startFrame)
        var sound = 0L; var first = true; val roles = p.parts.map { it.role }.toSet()
        for (s in p.sections) {
            var last = s.startFrame
            for (e in p.events(s.index)) {
                assertTrue("order", e.start >= last); last = e.start
                assertTrue("outside its section ${s.label}", e.start in s.startFrame until s.endFrame)
                assertTrue("past the end", e.end <= total)
                assertTrue("role ${e.role}", e.role in roles)
                assertTrue("velocity ${e.velocity}", e.velocity in 0.02f..1f)
                assertTrue("length ${e.frames}", e.frames in 600..SAMPLE_RATE * 20)
                if (drum(e.role)) assertTrue(e.pitch == Math.floor(e.pitch.toDouble()).toFloat() && e.pitch.toInt() in DrumSound.entries.indices)
                else assertTrue("pitch ${e.pitch} ${e.role}", e.pitch in 24f..102f)
                if (e.articulation == Articulation.TRILL) assertTrue("trill to ${e.glideFrom} from ${e.pitch}", e.glideFrom - e.pitch in 0.39f..3.01f)
                else if (!e.glideFrom.isNaN()) assertTrue("slide ${e.glideFrom} to ${e.pitch}", abs(e.glideFrom - e.pitch) < 5.1f)
                if (first) { assertTrue("starts at ${e.start / 44100.0}", e.start < SAMPLE_RATE / 2); first = false }
                val gap = (e.start - sound) / 44100.0
                assertTrue("silence of $gap s before ${e.start / 44100.0} in ${s.label} #${s.index}", gap <= if (p.plan.form == Form.TAQSIM) 1.3 else 1.0)
                if (!drum(e.role)) sound = max(sound, e.end) else sound = max(sound, e.start + 11025)
            }
        }
        assertTrue("last sound ${(total - sound) / 44100.0} s before the end", total - sound < SAMPLE_RATE * 4)
    }

    @Test fun everyClaimedStyleKeepsTheContract() = collect("60 s") { i, s -> check(piece(s, 100L + i, 60)) }

    @Test fun anyLengthIsExact() = collect("lengths", mine.filterIndexed { i, _ -> i % 7 == 0 }) { i, s -> for (sec in intArrayOf(15, 33, 61, 200, 601, 1800)) try { check(piece(s, 7L + i, sec)) } catch (t: Throwable) { throw AssertionError("$sec s: $t", t) } }

    @Test fun hoursAreASuite() = collect("hours", mine.filterIndexed { i, _ -> i % 60 == 5 }) { i, s ->
        val p = piece(s, 70L + i, if (i % 2 == 0) 14400 else 3600); check(p)
        val m = p.plan.sections.groupBy { it.movement }
        assertTrue("${m.size} movements", m.size >= 8)
        assertTrue("one maqam only", m.values.map { it[0].maqam.name to Math.round(it[0].tonic * 2) }.toSet().size >= 2)
    }

    @Test fun anySectionStandsAlone() = collect("purity", mine.filterIndexed { i, _ -> i % 11 == 0 }) { i, s ->
        val a = piece(s, 5L + i, 240); val want = a.sections.indices.map { text(a.events(it)) }
        val b = piece(s, 5L + i, 240)
        for (x in b.sections.indices.shuffled(java.util.Random(3))) assertEquals("section $x", want[x], text(b.events(x)))
        assertEquals(a.title, b.title)
    }

    @Test fun partsLieOnTheirInstruments() {
        val out = java.util.TreeMap<String, IntArray>()
        for ((i, s) in mine.withIndex()) for (e in all(piece(s, 500L + i, 90))) {
            if (drum(e.role)) continue
            val id = s.instruments.getValue(e.role); val info = com.storescore.engine.synth.SynthBank.info(id)
            val c = out.getOrPut("${e.role} $id ${info.low}..${info.high}") { intArrayOf(0, 0, 0) }
            c[0]++; if (e.pitch < info.low - 0.01) c[1]++; if (e.pitch > info.high + 0.01) c[2]++
        }
        val bad = out.filterValues { it[1] + it[2] > it[0] * 0.02 }.map { "${it.key}: ${it.value.toList()}" }
        assertTrue(bad.joinToString("\n", "\n"), bad.isEmpty())
    }

    /** Everybody the user hired is heard early: within 45 seconds, or by the end of the first refrain. */
    @Test fun everyRoleIsHeardEarly() = collect("roles") { i, s ->
        val p = piece(s, 900L + i, 180)
        val firstTune = p.plan.sections.firstOrNull { it.tutti }?.let { it.startSec + it.seconds } ?: 0.0
        val by = max(45.0, firstTune)
        val heard = all(p).filter { it.start / 44100.0 < by }.map { it.role }.toSet()
        assertEquals("by $by", s.instruments.keys.toSet(), heard)
    }

    private val base = Styles.get("cairo-cafe")
    private fun recipe(id: String, vararg i: Pair<Role, String>, scale: ScaleId = ScaleId.RAST, low: Int = base.bpmLow, high: Int = base.bpmHigh, tonics: List<Int> = emptyList(), rhythm: RhythmId = base.rhythm) =
        base.copy(id = "recipe-$id", scale = scale, instruments = mapOf(*i), bpmLow = low, bpmHigh = high, tonics = tonics, rhythm = rhythm)

    private val bands = listOf(
        recipe("takht", Role.LEAD to "oud", Role.COUNTER to "qanun", Role.DRUMS to "kit_darbuka"),
        recipe("oud", Role.LEAD to "oud", scale = ScaleId.BAYATI),
        recipe("ney-drone", Role.LEAD to "ney", Role.PAD to "drone", scale = ScaleId.SABA),
        recipe("drums", Role.DRUMS to "kit_darbuka"),
        recipe("drums2", Role.DRUMS to "kit_darbuka", Role.PERC to "kit_riq"),
        recipe("no-lead", Role.CHORDS to "qanun", Role.DRUMS to "kit_darbuka", scale = ScaleId.HIJAZ),
        recipe("bass-only", Role.BASS to "upright_bass"),
        recipe("piano", Role.LEAD to "grand_piano", Role.CHORDS to "grand_piano", Role.BASS to "grand_piano"),
        recipe("pad-only", Role.PAD to "string_ensemble", scale = ScaleId.SIKAH),
        recipe("crowd", Role.LEAD to "ney", Role.COUNTER to "eastern_violin", Role.CHORDS to "qanun", Role.ARP to "oud", Role.PAD to "eastern_strings", Role.BASS to "cello", Role.DRUMS to "kit_darbuka", Role.PERC to "kit_riq"),
        recipe("free", Role.LEAD to "oud", Role.COUNTER to "ney", Role.DRUMS to "kit_darbuka", rhythm = RhythmId.RUBATO),
    )

    @Test fun anyBandMakesMusic() = collect("bands", bands) { i, s ->
        for (sec in intArrayOf(15, 60, 240)) for (seed in 1L..4L) try {
            val p = piece(s, seed, sec); check(p)
            if (sec == 240) assertEquals(s.instruments.keys, all(p).map { it.role }.toSet())
        } catch (t: Throwable) { throw AssertionError("$sec s seed $seed: $t", t) }
    }

    @Test fun aGivenTempoAndTonicAreKept() = collect("fixed", bands) { _, s ->
        for (scale in listOf(ScaleId.RAST, ScaleId.SIKAH, ScaleId.HIJAZ)) for (rh in listOf(RhythmId.MAQSUM, RhythmId.SAMAI_THAQIL)) for (sec in intArrayOf(61, 1300)) {
            val p = piece(s.copy(scale = scale, rhythm = rh, bpmLow = 91, bpmHigh = 91, tonics = listOf(4)), 3, sec); check(p)
            for (x in p.sections) assertEquals("tempo", 91f, x.bpm, 0.001f)
            val pc = p.plan.sections[0].tonic % 12
            assertEquals("tonic", if (scale == ScaleId.SIKAH) 3.5 else 4.0, pc, 0.06)
        }
    }

    @Test fun differentSeedsAreDifferentTunes() = collect("variety", mine.filterIndexed { i, _ -> i % 9 == 0 }) { _, s ->
        val roles = Band(s).voices.map { it.role }
        val prints = (1L..7L).map { sd -> val p = piece(s, sd, 200); roles.flatMap { Fingerprint.ngrams(Fingerprint.tokens(p, it), 7) }.toHashSet() as Set<Long> }
        for (i in prints.indices) for (j in 0 until i) { val o = Fingerprint.overlap(prints[i], prints[j]); assertTrue("seeds ${i + 1}/${j + 1} share $o of ${prints[i].size}/${prints[j].size}", o < 0.12) }
    }

    @Test fun theFirstSectionIsReadyAtOnce() {
        repeat(3) { for (s in mine) piece(s, it.toLong(), 600).events(0) }
        // Processor time of this thread: a busy build machine is not the composer's fault.
        val clock = java.lang.management.ManagementFactory.getThreadMXBean()
        val t = mine.map { s -> val a = clock.currentThreadCpuTime; val p = piece(s, 999, 14400); p.events(0); p.events(1); (clock.currentThreadCpuTime - a) / 1e6 }.sorted()
        println("outline of 4 h and two sections: median %.2f ms, slowest %.2f ms".format(t[t.size / 2], t.last()))
        assertTrue("median ${t[t.size / 2]}", t[t.size / 2] < 30)
    }
}
