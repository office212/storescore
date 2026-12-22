package com.storescore.engine.compose

import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** The contract: exact length, purity, and no broken event for any value of any style field. */
class ComposerSanityTest {
    private fun key(e: NoteEvent) = "${e.role}/${e.start}/${e.frames}/${e.pitch}/${e.velocity}/${e.articulation}/${e.glideFrom}"

    internal fun check(p: Piece) {
        val id = "${p.request.styleId} seed ${p.request.seed} ${p.request.durationSec}s"
        assertEquals(id, p.request.durationSec.toLong() * SAMPLE_RATE, p.totalFrames)
        assertEquals(id, p.totalFrames, p.sections.last().endFrame)
        assertEquals(0L, p.sections.first().startFrame)
        var sound = 0L
        var lastStart = 0L; var lastPitch = 0f
        val outline = (p as? ComposedPiece)?.outline
        val maxGap = 1.5 * (outline?.groove?.barQ ?: 4.0)
        for (s in p.sections) {
            if (s.index > 0) assertEquals(id, p.sections[s.index - 1].endFrame, s.startFrame)
            assertTrue("$id empty length", s.endFrame > s.startFrame)
            val ev = p.events(s.index)
            assertTrue("$id section ${s.index} ${s.label} empty", ev.isNotEmpty())
            var prev = 0L
            for (e in ev) {
                assertTrue("$id sorted", e.start >= prev); prev = e.start
                assertTrue("$id in section", e.start >= s.startFrame && e.start < s.endFrame)
                assertTrue("$id past end", e.end <= p.totalFrames)
                assertTrue("$id frames ${e.frames}", e.frames > 0)
                assertTrue("$id velocity ${e.velocity}", e.velocity in 0.02f..1f)
                if (TestStyles.pitched(e)) {
                    assertTrue("$id pitch ${e.role} ${e.pitch}", e.pitch in 24f..102f)
                    val gap = (e.start - sound) / SAMPLE_RATE.toDouble() * (outline?.sections?.get(s.index)?.qpm ?: s.bpm.toDouble()) / 60
                    if (s.index > 0 || sound > 0) assertTrue("$id silence of $gap quarters before ${e.start / SAMPLE_RATE}s in ${s.label} ${s.index}", gap <= maxGap + 0.2)
                    if (e.start >= lastStart) { lastStart = e.start; lastPitch = e.pitch }
                } else assertTrue(e.pitch.toInt() in DrumSound.entries.indices)
                if (sound == 0L) assertTrue("$id first sound at ${e.start}", e.start < SAMPLE_RATE / 2)
                sound = maxOf(sound, e.end)
            }
        }
        // A section names its tonic to the nearest semitone; the tonic of Sikah lies half way between two.
        val tonic = outline?.sections?.last()?.tonic?.toDouble() ?: p.sections.last().rootMidi.toDouble(); val near = if (outline == null) 55 else 5
        val pc = (((lastPitch - tonic) * 100).toInt() + 120000) % 1200
        assertTrue("$id ends on $lastPitch, not the tonic $tonic", pc < near || pc > 1200 - near)
        assertTrue("$id last sound too early", p.totalFrames - sound in SAMPLE_RATE / 3..SAMPLE_RATE * 3L)
    }

    private val base = TestStyles.get("bossa")
    private val east = TestStyles.get("bayati")

    @Test fun everyTestStyle() { for (s in TestStyles.all) for (seed in 1L..6L) check(TestStyles.compose(s, seed, 200)) }
    @Test fun everyScale() { for (x in ScaleId.entries) for (seed in 1L..3L) { check(TestStyles.compose(base.copy(id = "sc$x", scale = x), seed, 100)); check(TestStyles.compose(east.copy(id = "sm$x", scale = x), seed, 100)) } }
    @Test fun everyHarmony() { for (x in HarmonyId.entries) for (sc in listOf(ScaleId.MAJOR, ScaleId.MINOR, ScaleId.DORIAN, ScaleId.PHRYGIAN_DOMINANT, ScaleId.RAST, ScaleId.HIRAJOSHI, ScaleId.BLUES)) check(TestStyles.compose(base.copy(id = "h$x$sc", harmony = x, scale = sc, color = 0.9f), 5, 90)) }
    @Test fun everyRhythm() { for (x in RhythmId.entries) for (seed in 1L..3L) { check(TestStyles.compose(base.copy(id = "r$x", rhythm = x), seed, 100)); check(TestStyles.compose(east.copy(id = "e$x", rhythm = x), seed, 75)) } }
    @Test fun everyMelody() { for (x in MelodyId.entries) for (r in listOf(RhythmId.POP_STRAIGHT, RhythmId.KALAMATIANO, RhythmId.WALTZ, RhythmId.CHIFTETELLI, RhythmId.POLKA)) check(TestStyles.compose(base.copy(id = "m$x$r", melody = x, rhythm = r), 3, 100)) }
    @Test fun everyAccompanimentAndBass() {
        for (r in listOf(RhythmId.POP_STRAIGHT, RhythmId.KARSILAMA, RhythmId.WALTZ, RhythmId.JIG, RhythmId.ZEIBEKIKO, RhythmId.AYOUB)) {
            for (x in AccompId.entries) check(TestStyles.compose(base.copy(id = "a$x$r", accomp = x, rhythm = r), 2, 70))
            for (x in BassId.entries) check(TestStyles.compose(base.copy(id = "b$x$r", bass = x, rhythm = r), 2, 70))
        }
    }
    @Test fun everyFormAndCurve() { for (x in FormId.entries) for (cv in EnergyCurve.entries) { check(TestStyles.compose(base.copy(id = "f$x$cv", form = x, curve = cv), 4, 240)); check(TestStyles.compose(east.copy(id = "g$x$cv", form = x, curve = cv), 4, 61)) } }
    @Test fun oddBands() {
        val sets = listOf(listOf(Role.LEAD), listOf(Role.CHORDS), listOf(Role.PAD), listOf(Role.BASS, Role.DRUMS), listOf(Role.DRUMS), listOf(Role.LEAD, Role.PERC), listOf(Role.COUNTER, Role.ARP), listOf(Role.LEAD, Role.DRUMS, Role.PERC))
        val full = mapOf(Role.LEAD to Core.OUD, Role.CHORDS to Core.GRAND_PIANO, Role.PAD to Core.WARM_PAD, Role.BASS to Core.TUBA, Role.DRUMS to Core.KIT_LATIN, Role.PERC to Core.KIT_RIQ, Role.COUNTER to Core.CELLO, Role.ARP to Core.HARP)
        for (set in sets) for (s in listOf(base, east, TestStyles.get("sikahtaqsim"), TestStyles.get("spa"))) for (d in listOf(60, 200)) {
            val p = TestStyles.compose(s.copy(id = "${s.id}$set", instruments = full.filterKeys { it in set }), 3, d)
            if (set == listOf(Role.DRUMS)) { for (x in p.sections) assertTrue(p.events(x.index).all { it.role == Role.DRUMS }) } else check(p)
            for (x in p.sections) assertTrue(p.events(x.index).all { it.role in set })
        }
    }

    @Test fun exactDurations() { for (d in listOf(60, 61, 300, 3600, 7205, 14400)) for (id in listOf("bossa", "rastsamai", "hasidicdance", "spa")) check(TestStyles.compose(TestStyles.get(id), 9, d)) }
    @Test fun shortPiecesAtEveryLength() { for (d in 60..200 step 7) for (s in TestStyles.all) check(TestStyles.compose(s, d.toLong(), d)) }

    @Test fun tempoStaysInTheStyleRange() {
        for (s in TestStyles.all) for (seed in 1L..8L) for (d in listOf(60, 180, 3600)) for (x in TestStyles.compose(s, seed, d).sections)
            assertTrue("${s.id} $d ${x.bpm}", x.bpm >= s.bpmLow * 0.985 && x.bpm <= s.bpmHigh * 1.015)
    }

    @Test fun deterministicInAnyOrder() {
        for (s in TestStyles.all) {
            val a = TestStyles.compose(s, 42, 400); val b = TestStyles.compose(s, 42, 400)
            val forward = a.sections.indices.associateWith { i -> a.events(i).map(::key) }
            for (i in b.sections.indices.reversed()) assertEquals(s.id, forward[i], b.events(i).map(::key))
            for (i in listOf(3, 1, 3)) assertEquals(forward[i], a.events(i).map(::key))
            assertEquals(a.title, b.title); assertEquals(a.parts, b.parts)
        }
    }

    @Test fun mixerNeverChangesNotes() {
        val s = TestStyles.get("soul")
        val a = ProceduralComposer.compose(s, PieceRequest(s.id, 4, 200))
        val b = ProceduralComposer.compose(s, PieceRequest(s.id, 4, 200, MixerState().with(Role.LEAD, PartMix(Core.OUD, 0.3f, mute = true))))
        for (i in a.sections.indices) assertEquals(a.events(i).map(::key), b.events(i).map(::key))
    }

    @Test fun outlineOfFourHoursIsQuick() {
        TestStyles.compose(TestStyles.all[0], 1, 14400)
        val t = System.nanoTime()
        repeat(10) { TestStyles.compose(TestStyles.all[it], it.toLong(), 14400) }
        assertTrue((System.nanoTime() - t) / 1e7 < 250) // average ms, generous for a loaded CI machine
    }

    @Test fun gridsAndChordsParse() {
        for (r in RhythmId.entries) Grooves.of(r)
        for (cell in Progressions.allCells()) { val slots = cell.split(" "); assertEquals(cell, 4, slots.size); slots.forEach { sl -> sl.split(".").forEach { Roman.parse(it) } } }
    }
}
