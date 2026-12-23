package com.storescore.app

import com.storescore.app.platform.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class WordsTest {
    private val en = Locale.ENGLISH; private val he = Locale.forLanguageTag("he")
    private val used: Map<String, Int> = File(System.getProperty("storescore.sources")).readLines().filter { !it.endsWith("/R.kt") && !it.endsWith("\\R.kt") }.map { File(it).readText() }
        .flatMap { t -> Regex("R\\.string\\.(\\w+)").findAll(t).map { it.groupValues[1] } }.toSet().associateWith { R.string::class.java.getField(it).getInt(null) }

    /** Rows the desktop never shows, because no computer tells one program that another one speaks. */
    private val hidden = setOf("set_duck", "set_duck_text")

    @Test fun `nothing speaks of phones, fingers or apps`() {
        assertTrue("${used.size}", used.size > 300)
        val english = Regex("""\b(phone|tap|taps|swipe|android|touch|finger|app|battery)\b""", RegexOption.IGNORE_CASE); val hebrew = Regex("טלפון|אנדרואיד|נגיע|לגעת|נוגע|מחליק|אצבע|אפליקצ|סוללה")
        val wrong = (used - hidden).flatMap { (name, id) -> listOf(name to raw(en, id), "$name (iw)" to raw(he, id)) }.filter { (_, t) -> english.containsMatchIn(t) || hebrew.containsMatchIn(t) }
        assertEquals(emptyList<Any>(), wrong)
    }

    @Test fun `both languages take the same values`() {
        val value = Regex("%(\\d\\$)?[sdf]|%%")
        for ((name, id) in used) assertEquals(name, value.findAll(raw(en, id)).map { it.value }.sorted().toList(), value.findAll(raw(he, id)).map { it.value }.sorted().toList())
    }

    @Test fun `the desktop says its own words`() {
        assertEquals("Show in folder", Words.text(en, R.string.share)); assertEquals("הצגה בתיקייה", Words.text(he, R.string.share))
        // A right-to-left mark written as a number in the file has to arrive as one character.
        assertTrue(Words.text(he, R.string.about_font_text).startsWith("\u200EIBM"))
        assertEquals("StoreScore", Words.text(he, R.string.app_name))
    }

    private fun raw(l: Locale, id: Int) = Words.text(l, id)
}
