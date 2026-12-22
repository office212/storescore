package com.storescore.app.ui

import com.storescore.app.ui.components.SoundKind
import com.storescore.engine.synth.SynthBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundKindTest {
    /** The marks on the shelf promise something about the sound, so they may not drift away from what the engine says. */
    @Test fun `every instrument says how it is made, in words the shelf understands`() {
        val kinds = SynthBank.all.groupBy { SoundKind.of(it.source) }
        assertEquals(SoundKind.entries.toSet(), kinds.keys)
        // "Recorded" must be followed by a colon or by "relative:", and nothing computed may mention a recording at its beginning.
        for (i in kinds.getValue(SoundKind.RECORDED)) assertTrue(i.id + ": " + i.source, i.source.startsWith("Recorded: "))
        for (i in kinds.getValue(SoundKind.RELATIVE)) assertTrue(i.id + ": " + i.source, i.source.startsWith("Recorded relative: "))
    }
}
