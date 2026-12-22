package com.storescore.engine.compose

import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.*
import org.junit.Assert.assertTrue
import org.junit.Test

/** An hour has to be composed as an hour: movements of different kinds and lengths, a still centre, a summit, and the opening theme coming home. */
class LongFormTest {
    /** What a movement amounts to for a listener: how much happens, and over how much of the compass. */
    private class Movement(val character: Character?, val sections: List<SectionPlan>, val rate: Double, val spread: Double, val from: Double, val to: Double) {
        val labels get() = sections.map { it.label }
        val seconds get() = to - from
    }

    private fun measure(p: ComposedPiece): List<Movement> = p.outline.sections.groupBy { it.movement }.values.map { s ->
        val ev = s.flatMap { p.events(it.index) }
        val a = s.first().startFrame.toDouble() / SAMPLE_RATE; val b = s.last().endFrame.toDouble() / SAMPLE_RATE
        // Compass as it is heard: from the lowest to the highest note within four seconds, averaged over the movement.
        val windows = ev.filter { TestStyles.pitched(it) }.groupBy { it.start / (SAMPLE_RATE * 4L) }.values.map { w -> (w.maxOf { it.pitch } - w.minOf { it.pitch }).toDouble() }
        Movement(s[0].character, s, ev.size / (b - a), windows.average(), a, b)
    }

    private val own = Styles.all.filter(TestStyles::hasOutline)

    /** Per category its smallest band, its largest, and one in between. */
    private val styles = StyleCategory.entries.flatMap { cat -> own.filter { it.category == cat }.sortedBy { it.instruments.size }.let { l -> if (l.isEmpty()) l else listOf(l.first(), l[l.size / 2], l.last()) } }.distinct()

    private fun each(durations: List<Int>, some: List<StyleSpec> = styles, check: (String, ComposedPiece) -> Unit) {
        val bad = ArrayList<String>()
        for (s in some) for (seed in 1L..3L) for (d in durations) try { check("${s.id} seed $seed $d s", TestStyles.outlined(s, seed, d)) } catch (e: AssertionError) { bad += e.message.toString() }
        assertTrue("${bad.size}:\n" + bad.take(25).joinToString("\n"), bad.isEmpty())
    }

    @Test fun movementsDifferInKindLengthAndPlan() = each(listOf(900, 1800, 3600, 7200)) { id, p ->
        val m = p.outline.sections.groupBy { it.movement }.values.toList()
        val sec = m.map { (it.last().endFrame - it.first().startFrame) / SAMPLE_RATE.toDouble() }
        assertTrue("$id ${m.size} movements", m.size in (if (p.totalFrames <= 1800L * SAMPLE_RATE) 3..6 else if (p.totalFrames <= 3600L * SAMPLE_RATE) 8..14 else 18..27))
        assertTrue("$id lengths ${sec.map { it.toInt() }}", sec.min() > 125 && sec.max() < 575 && sec.max() > sec.min() * (if (m.size <= 4) 1.25 else 1.5))
        val kinds = m.map { it[0].character }
        assertTrue("$id $kinds", kinds.distinct().size >= minOf(4, m.size) && (m.size < 8 || kinds.distinct().size >= 7))
        for (i in 1 until m.size) {
            assertTrue("$id $i ${kinds[i]} twice", kinds[i] != kinds[i - 1])
            assertTrue("$id $i same order ${m[i].map { it.label }}", m[i].map { it.label } != m[i - 1].map { it.label })
        }
        // No single plan runs through the hour either.
        assertTrue("$id plans repeat", m.map { l -> l.map { it.label to it.texture }.take(6) }.distinct().size >= m.size * 0.6)
    }

    @Test fun twoSeedsGiveTwoPlans() {
        for (s in styles) for (d in listOf(900, 3600)) {
            val plans = (1L..3L).map { seed -> TestStyles.outlined(s, seed, d).outline.sections.map { listOf(it.movement, it.label, it.texture, it.phrases) } }
            assertTrue("${s.id} $d", plans.distinct().size == 3)
        }
    }

    /** Measured on the notes themselves, for the smallest band of every category as well as a larger one. */
    @Test fun theStillCentreAndTheSummitAreFarApart() {
        val one = StyleCategory.entries.mapNotNull { cat -> styles.firstOrNull { it.category == cat } }
        each(listOf(900, 3600), styles.filterIndexed { i, _ -> i % 3 != 2 }, ::farApart)
        each(listOf(7200), one, ::farApart)
    }

    private fun farApart(id: String, p: ComposedPiece) {
        val m = measure(p)
        val summit = m.single { it.character == Character.SUMMIT }; val still = m.single { it.character == Character.SOLILOQUY }
        assertTrue("$id notes a second %.1f to %.1f".format(still.rate, summit.rate), summit.rate >= still.rate * 1.8)
        assertTrue("$id compass %.0f to %.0f semitones".format(still.spread, summit.spread), summit.spread >= still.spread * 1.8)
        // They are what they claim to be: nothing is much fuller than the summit, or much emptier than the still centre.
        assertTrue("$id summit %.1f of %.1f".format(summit.rate, m.maxOf { it.rate }), summit.rate >= m.maxOf { it.rate } * 0.85)
        assertTrue("$id centre %.1f, but also %.1f".format(still.rate, m.minOf { it.rate }), still.rate <= maxOf(m.minOf { it.rate } * 1.4, 1.6))
        assertTrue("$id centre comes after the summit", still.to <= summit.from + 1)
        val at = (summit.from + summit.to) / 2 / (p.totalFrames.toDouble() / SAMPLE_RATE)
        assertTrue("$id summit at %.2f".format(at), at in 0.6..0.8)
        assertTrue("$id nobody ever plays alone", p.outline.sections.any { it.roles.size == 1 })
    }

    @Test fun theOpeningThemeComesHomeChanged() = each(listOf(900, 3600, 7200)) { id, p ->
        val last = p.outline.sections.last().movement
        val back = p.outline.sections.filter { it.movement == last && it.theme == 'A' && it.kind == Kind.THEME }
        val first = p.outline.sections.first { it.movement == 0 && it.theme == 'A' && it.kind == Kind.THEME }
        assertTrue("$id no return", back.isNotEmpty() && back.all { it.themeMovement == 0 && it.themeSeed == first.themeSeed })
        assertTrue("$id unchanged", back[0].broad && back[0].texture != first.texture)
    }
}
