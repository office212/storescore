package com.storescore.engine.compose.western

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.TestStyles
import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test

/** The contract, for every value of every style field: exact length, purity, tonic ending, no silence, everybody heard, tempo and key honoured. */
class WesternContractTest {
    private val base = TestStyles.get("bossa"); private val piano = TestStyles.get("romantic")
    private val pieces = ArrayList<Triple<StyleSpec, Long, Int>>()
    private fun add(s: StyleSpec, seed: Long, sec: Int) { pieces += Triple(s, seed, sec) }
    private fun run() {
        val bad = pieces.flatMap { (s, seed, d) -> (try { Contract.check(Contract.of(s, seed, d)) } catch (t: Throwable) { listOf("threw $t at ${t.stackTrace.take(2)}") }).map { "${s.id} seed $seed ${d}s: $it" } }
        assertTrue("${bad.size} complaints about ${pieces.size} pieces:\n" + bad.take(25).joinToString("\n"), bad.isEmpty())
    }

    @Test fun everyTestStyle() { for (s in TestStyles.all) for (seed in 1L..5L) add(s, seed, 200); run() }
    @Test fun everyScale() { for (x in ScaleId.entries) for (seed in 1L..3L) { add(base.copy(id = "sc$x", scale = x), seed, 100); add(piano.copy(id = "sp$x", scale = x), seed, 80) }; run() }
    @Test fun everyHarmony() { for (x in HarmonyId.entries) for (sc in listOf(ScaleId.MAJOR, ScaleId.MINOR, ScaleId.DORIAN, ScaleId.PHRYGIAN_DOMINANT, ScaleId.RAST, ScaleId.HIRAJOSHI, ScaleId.BLUES)) add(base.copy(id = "h$x$sc", harmony = x, scale = sc, color = 0.9f), 5, 90); run() }
    @Test fun everyRhythm() { for (x in RhythmId.entries) for (seed in 1L..3L) { add(base.copy(id = "r$x", rhythm = x), seed, 100); add(piano.copy(id = "e$x", rhythm = x), seed, 75) }; run() }
    @Test fun everyMelody() { for (x in MelodyId.entries) for (r in listOf(RhythmId.POP_STRAIGHT, RhythmId.KALAMATIANO, RhythmId.WALTZ, RhythmId.CHIFTETELLI, RhythmId.POLKA)) add(base.copy(id = "m$x$r", melody = x, rhythm = r), 3, 100); run() }
    @Test fun everyAccompanimentAndBass() {
        for (r in listOf(RhythmId.POP_STRAIGHT, RhythmId.KARSILAMA, RhythmId.WALTZ, RhythmId.JIG, RhythmId.ZEIBEKIKO, RhythmId.AYOUB)) {
            for (x in AccompId.entries) { add(base.copy(id = "a$x$r", accomp = x, rhythm = r), 2, 70); add(piano.copy(id = "p$x$r", accomp = x, rhythm = r), 2, 60) }
            for (x in BassId.entries) add(base.copy(id = "b$x$r", bass = x, rhythm = r), 2, 70)
        }
        run()
    }
    @Test fun everyFormAndCurve() { for (x in FormId.entries) for (cv in EnergyCurve.entries) add(base.copy(id = "f$x$cv", form = x, curve = cv), 4, 240); run() }

    /** A listener may choose any instrument for any job, one for several jobs, or only drums, and fix the tempo and the key. */
    @Test fun recipesOfAnyKind() {
        val full = mapOf(Role.LEAD to Core.NYLON_GUITAR, Role.CHORDS to Core.GRAND_PIANO, Role.PAD to Core.WARM_PAD, Role.BASS to Core.TUBA, Role.DRUMS to Core.KIT_LATIN, Role.PERC to Core.KIT_CAJON, Role.COUNTER to Core.CELLO, Role.ARP to Core.HARP)
        val sets = listOf(listOf(Role.LEAD), listOf(Role.CHORDS), listOf(Role.PAD), listOf(Role.BASS), listOf(Role.BASS, Role.DRUMS), listOf(Role.DRUMS), listOf(Role.LEAD, Role.PERC), listOf(Role.COUNTER, Role.ARP), listOf(Role.LEAD, Role.DRUMS, Role.PERC), listOf(Role.CHORDS, Role.BASS, Role.DRUMS), Role.entries.toList())
        val styles = listOf("bossa", "bebop", "classical", "spa", "lofi", "celtic").map(TestStyles::get)
        for (set in sets) for (s in styles) for (d in listOf(60, 200)) add(s.copy(id = "${s.id}$set", instruments = full.filterKeys { it in set }), 3, d)
        val solo = listOf(Role.LEAD, Role.CHORDS, Role.BASS)
        for (id in listOf(Core.GRAND_PIANO, Core.NYLON_GUITAR, Core.HARP, Core.ACCORDION, Core.VIBRAPHONE, Core.FLUTE, Core.CELLO, Core.STRING_ENSEMBLE, Core.TRUMPET, Core.MUSIC_BOX)) for (s in styles) for (roles in listOf(solo, listOf(Role.LEAD))) {
            val tempo = (s.bpmLow + s.bpmHigh) / 2
            add(s.copy(id = "${s.id}$id${roles.size}", instruments = roles.associateWith { id }, bpmLow = tempo, bpmHigh = tempo, tonics = listOf(3)), 8, 61); add(s.copy(id = "${s.id}$id${roles.size}", instruments = roles.associateWith { id }, bpmLow = tempo, bpmHigh = tempo, tonics = listOf(10)), 9, 700)
        }
        run()
        for ((s, seed, d) in pieces) if (s.tonics.size == 1) for (x in Contract.of(s, seed, d).sections) assertEquals(s.id, s.tonics[0], x.rootMidi % 12)
    }

    @Test fun everyLength() { for (d in listOf(5, 8, 15, 20, 30, 45, 61, 300, 599, 600, 3600, 7205, 14400)) for (id in listOf("bossa", "spa", "house", "arptune", "blues", "celtic")) add(TestStyles.get(id), 9, d); for (d in 60..200 step 7) for (s in TestStyles.all) add(s, d.toLong(), d); run() }

    @Test fun everyCatalogStyle() { for ((i, s) in Styles.all.withIndex()) add(s, 100L + i, if (i % 5 == 0) 180 else if (i % 5 == 1) 15 else 60); run() }

    private fun key(e: NoteEvent) = "${e.role}/${e.start}/${e.frames}/${e.pitch}/${e.velocity}/${e.articulation}/${e.glideFrom}"
    @Test fun sameSeedSameNotesInAnyOrder() {
        for (s in TestStyles.all) {
            val a = Contract.of(s, 42, 400); val b = Contract.of(s, 42, 400)
            val forward = a.sections.indices.map { i -> a.events(i).map(::key) }
            for (i in b.sections.indices.reversed()) assertEquals(s.id, forward[i], b.events(i).map(::key))
            assertEquals(a.title, b.title); assertEquals(a.parts, b.parts)
        }
    }

    /** Sound has to start at once, so the outline and first section together must be nearly free. Processor time, not the clock: a busy machine must not decide. */
    @Test fun theFirstSectionIsQuick() {
        val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
        val some = Styles.all.filterIndexed { i, _ -> i % 60 == 0 }
        val ms = (0 until 3).map { r -> some.map { s -> val t = cpu.currentThreadCpuTime; Contract.of(s, 70L + r, 3600).events(0); (cpu.currentThreadCpuTime - t) / 1e6 }.sorted() }.last()
        println("FIRST median %.1f ms, 95%% %.1f ms".format(ms[ms.size / 2], ms[ms.size * 95 / 100]))
        assertTrue("${ms[ms.size / 2]} ms", ms[ms.size / 2] < 30)
    }
}
