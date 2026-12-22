package com.storescore.engine.compose

import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test

/** The rhythm book and the titles. */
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
}
