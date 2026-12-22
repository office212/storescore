package com.storescore.engine.compose

import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test

/** What holds whichever composer writes the piece. */
class ComposerSanityTest {
    private fun key(e: NoteEvent) = "${e.role}/${e.start}/${e.frames}/${e.pitch}/${e.velocity}/${e.articulation}/${e.glideFrom}"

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
