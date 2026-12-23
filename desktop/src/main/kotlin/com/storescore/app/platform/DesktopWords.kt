package com.storescore.app.platform

import java.util.Locale

val Locale.isHebrew: Boolean get() = language == "iw" || language == "he"

/** The texts of the app in both languages. The build makes the tables from Android's string files; see desktop/build.gradle.kts. */
object Words {
    private fun table(language: String): Map<Int, Map<String, String>> {
        val all = HashMap<Int, LinkedHashMap<String, String>>()
        Files.lines("words_$language.tsv") { (id, key, text) -> all.getOrPut(id.toInt(), ::LinkedHashMap)[key] = plain(text) }
        return all
    }
    private val english by lazy { table("en") }
    private val hebrew by lazy { table("iw") }

    private fun plain(s: String): String {
        if ('\\' !in s) return s
        val out = StringBuilder(); var i = 0
        while (i < s.length) { val c = s[i++]; if (c == '\\') out.append(if (s[i++] == 'n') '\n' else '\\') else out.append(c) }
        return out.toString()
    }

    /** What is not translated is shown in English, like on Android. */
    private fun entry(locale: Locale, id: Int): Map<String, String> = (if (locale.isHebrew) hebrew[id] else null) ?: english[id] ?: error("no text $id")

    fun text(locale: Locale, id: Int): String = entry(locale, id).getValue("")
    fun text(locale: Locale, id: Int, vararg args: Any): String = String.format(locale, text(locale, id), *args)
    fun plural(locale: Locale, id: Int, n: Int, vararg args: Any): String {
        val e = entry(locale, id)
        val key = if (n == 1) "one" else if (n == 2 && locale.isHebrew) "two" else "other"
        return String.format(locale, e[key] ?: e.getValue("other"), *args)
    }
    fun array(locale: Locale, id: Int): Array<String> = entry(locale, id).values.toTypedArray()
}
