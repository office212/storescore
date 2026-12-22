package com.storescore.engine.catalog

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetsTest {
    private fun none(what: String, bad: List<String>) = assertTrue("$what:\n" + bad.joinToString("\n"), bad.isEmpty())

    @Test fun `presets are complete`() {
        assertTrue(Presets.all.size >= 45)
        assertEquals(12, Presets.beginner.toSet().size)
        assertEquals("קפה של בוקר", Presets.beginner.first().name.he)
        assertEquals("Morning Cafe", Presets.beginner.first().name.en)
        val all = Presets.all
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.name.en }.toSet().size)
        assertEquals(all.size, all.map { it.name.he }.toSet().size)
        none("size", all.filter { it.styles.size !in 6..20 }.map { "${it.id} ${it.styles.size}" })
        none("weights", all.filter { p -> p.styles.any { it.weight < 1 } || p.styles.map { it.styleId }.toSet().size != p.styles.size }.map { it.id })
        none("missing style", all.flatMap { p -> p.styles.filter { Styles.find(it.styleId) == null }.map { "${p.id} ${it.styleId}" } })
        none("keys", all.filter { it.icon !in Presets.iconKeys || it.color !in Presets.colorKeys || it.businessTypes.isEmpty() }.map { it.id })
    }

    @Test fun `styles inside a preset belong together`() {
        none("spread", Presets.all.mapNotNull { p ->
            val e = p.styles.map { Styles.get(it.styleId).energy }
            val spread = e.max() - e.min()
            if (spread > .32f) "${p.id} %.2f %s".format(spread, p.styles.map { it.styleId.substringBefore('_') to Styles.get(it.styleId).energy }.toSet()) else null
        })
    }

    @Test fun `quiet businesses start quietly`() {
        for (t in listOf(BusinessType.SPA, BusinessType.CLINIC, BusinessType.OFFICE)) for (w in Presets.firstFor(t).styles) assertTrue(w.styleId, Styles.get(w.styleId).energy <= .35f)
    }

    @Test fun `every business type has an opener and a choice`() {
        for (t in BusinessType.entries) {
            val list = Presets.forBusiness(t)
            assertTrue("$t opener", t in list.first().businessTypes)
            assertTrue("$t ${list.size}", list.size >= 3)
            assertEquals(list.size, list.toSet().size)
        }
    }

    @Test fun `day templates are playable`() {
        for (t in BusinessType.entries) assertTrue("$t", DayTemplates.forBusiness(t).size in 2..3)
        assertEquals(DayTemplates.all.size, DayTemplates.all.map { it.id }.toSet().size)
        none("order", DayTemplates.all.filter { d -> d.slots.zipWithNext().any { (a, b) -> b.startMinute - a.startMinute < 60 } || d.closingMinute - d.slots.last().startMinute < 60 || d.closingMinute > 26 * 60 }.map { it.id })
        none("preset", DayTemplates.all.flatMap { d -> d.slots.filter { s -> Presets.find(s.presetId)?.businessTypes?.contains(d.businessType) != true }.map { "${d.id} ${it.presetId}" } })
        val cafe = DayTemplates.all.first { it.id == "cafe-classic" }
        assertEquals(14 * 60 + 30, WeekTemplate.ISRAEL.closingMinute(DayOfWeek.FRIDAY, cafe))
        assertNull(WeekTemplate.ISRAEL.closingMinute(DayOfWeek.SATURDAY, cafe))
        assertEquals(20 * 60, WeekTemplate.ISRAEL.closingMinute(DayOfWeek.SUNDAY, cafe))
        assertNull(WeekTemplate.SUNDAY_CLOSED.closingMinute(DayOfWeek.SUNDAY, cafe))
        assertNull(WeekTemplate.ISRAEL.closingMinute(DayOfWeek.FRIDAY, DayTemplates.all.first { it.id == "winebar-evening" }))
        for (d in DayTemplates.all) assertTrue(d.id, DayOfWeek.entries.count { d.week.closingMinute(it, d) != null } >= 5)
    }
}
