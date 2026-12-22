package com.storescore.app.ui

import com.storescore.app.ui.screens.RECORDINGS
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class AboutTest {
    /** CC BY asks for the name; the others get it as well. */
    @Test fun `everybody who recorded an instrument is named in the app`() {
        val shown = RECORDINGS.joinToString(" ") { it.first }
        val authors = File("../docs/licenses/sounds/PROOF.md").readLines().filter { it.startsWith("| http") }.map { it.split("|")[3].trim().substringBefore(",").substringBefore(" and ").substringBefore(" (").removeSuffix(" project") }
        assertEquals(emptyList<String>(), authors.distinct().filter { it !in shown })
    }
}
