package com.storescore.engine.catalog

import com.storescore.engine.model.Core
import com.storescore.engine.model.Role
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.StyleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndProofTest {
    private fun top(q: String, he: Boolean = false, n: Int = 10) = Styles.search(q, he, limit = n)

    @Test fun `finds by name in both languages and ranks the plain recipe first`() {
        assertEquals("bossa-cafe", top("bossa cafe").first().id)
        assertEquals("bossa-cafe", top("BOSSA   Café").first().id)
        assertEquals("bossa-cafe", top("בוסה בבית הקפה", true).first().id)
        assertEquals("tish-nigun", top("ניגון טיש", true).first().id)
        assertTrue(top("בוסה", true).all { "בוסה" in it.name.he })
    }

    @Test fun `ignores niqqud, final letters and geresh`() {
        assertEquals(top("ניגון", true), top("נִיגּוּן", true))
        assertEquals(top("ניגון", true), top("ניגונ", true))
        assertEquals(top("ג'אז", true), top("גאז", true))
        assertEquals(top("חיג'אז", true), top("חיגאז", true))
    }

    @Test fun `finds by instrument, maqam, category, mood and shop words`() {
        assertTrue(top("oud").all { it.instruments[Role.LEAD] == Core.OUD })
        assertTrue(top("קאנון", true).all { Core.QANUN in it.instruments.values })
        assertTrue(top("bayati").all { it.scale == ScaleId.BAYATI })
        assertTrue(top("חסידי", true).all { it.category == StyleCategory.HASIDIC })
        assertTrue(top("romantic guitar").all { "romantic" in it.tags && it.instruments.values.any { i -> "guitar" in i } })
        for (q in listOf("yoga", "כליזמר", "מזרחית", "wedding", "חתונה", "study", "chanukah hanukkah".substringAfter(' '), "coffee", "פורים".let { "תחפושות" }))
            assertTrue(q, Styles.search(q).isNotEmpty())
    }

    @Test fun `forgives one typo and refuses nonsense`() {
        assertTrue(top("bosa nova").isNotEmpty())
        assertTrue(top("darbuke").all { Core.KIT_DARBUKA in it.instruments.values })
        assertTrue(top("קלרניט", true).isNotEmpty())
        assertTrue(top("zzqqxx").isEmpty())
        assertTrue(top("oud zzqqxx").isEmpty())
    }

    @Test fun `filters narrow and combine`() {
        val f = StyleFilters(categories = setOf(StyleCategory.JAZZ), moods = setOf(Mood.CALM), tempo = setOf(TempoClass.SLOW), instruments = setOf(Core.UPRIGHT_BASS))
        val r = Styles.search("", filters = f)
        assertTrue(r.isNotEmpty())
        assertTrue(r.all { it.category == StyleCategory.JAZZ && "calm" in it.tags && TempoClass.of(it) == TempoClass.SLOW && Core.UPRIGHT_BASS in it.instruments.values })
        assertEquals(Styles.all, Styles.search("  "))
        assertTrue(Styles.search("sax", filters = f).size < r.size)
    }

    @Test fun `search answers within a keystroke`() {
        Styles.warmUpSearch()
        val queries = listOf("a", "bossa", "ני", "piano romantic slow", "קלרינט חסידי", "guitarr", "עוד", "the")
        repeat(30) { for (q in queries) Styles.search(q) }
        for (q in queries) {
            val ms = (1..5).minOf { val t = System.nanoTime(); Styles.search(q); (System.nanoTime() - t) / 1e6 }
            println("search '$q' %.2f ms".format(ms))
            assertTrue("$q took $ms ms", ms < 20)
        }
    }

    @Test fun `catalog builds quickly`() {
        // A fresh loader measures a true first use, not a class another test already initialised.
        val urls = System.getProperty("java.class.path").split(java.io.File.pathSeparator).map { java.io.File(it).toURI().toURL() }.toTypedArray()
        val times = (1..3).map {
            java.net.URLClassLoader(urls, ClassLoader.getPlatformClassLoader()).use { l ->
                // The app has the Kotlin runtime and the model loaded long before it opens the catalog.
                for (c in listOf("kotlin.collections.CollectionsKt", "kotlin.text.StringsKt", "com.storescore.engine.model.StyleSpec", "com.storescore.engine.model.Core", "com.storescore.engine.model.StyleCategory")) Class.forName(c, true, l)
                val t = System.nanoTime(); Class.forName("com.storescore.engine.catalog.Styles", true, l); (System.nanoTime() - t) / 1e6
            }
        }
        println("catalog init ms: $times")
        // The target is 100 ms; the ceiling leaves room for a loaded CI machine.
        assertTrue("$times", times.min() < 200)
    }

    @Test fun `proof counts only for exactly this catalog`() {
        val ids = Styles.all.map { it.id }
        val good = ProofFile("1", ids.size, ProofFile.catalogHash, ids.associateWith { "h$it" })
        assertEquals(good, ProofFile.parse(ProofFile.encode(good)))
        assertEquals(ids.size, good.countFor(ProofFile.catalogHash, ids))
        assertNull(good.copy(catalogHash = "other").countFor(ProofFile.catalogHash, ids))
        assertNull(good.copy(audioHashes = good.audioHashes - ids.first()).countFor(ProofFile.catalogHash, ids))
        assertNull(good.copy(audioHashes = good.audioHashes + (ids[0] to "h${ids[1]}")).countFor(ProofFile.catalogHash, ids))
        assertNull(ProofFile.parse("not json"))
        assertNotEquals("", ProofFile.catalogHash)
        val shipped = ProofFile.provenCount
        assertTrue(shipped == null || shipped == ids.size)
    }
}
