package com.storescore.engine.compose

import com.storescore.engine.catalog.Styles
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every recipe the app ships must compose, and obey the same contract as the hand-written test bands. */
class CatalogComposeTest {
    @Test fun everyCatalogStyleComposes() {
        val bad = ArrayList<String>()
        for ((i, s) in Styles.all.withIndex()) try {
            ComposerSanityTest().check(TestStyles.compose(s, 100L + i, 60))
        } catch (t: Throwable) { bad.add("${s.id}: $t") }
        assertTrue("${bad.size} of ${Styles.all.size} fail:\n" + bad.take(25).joinToString("\n"), bad.isEmpty())
    }
}
