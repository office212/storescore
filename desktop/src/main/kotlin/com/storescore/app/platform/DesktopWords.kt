package com.storescore.app.platform

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import org.w3c.dom.Element
import java.io.InputStream
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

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

/** Files from Android's res folder, by the same numbers. */
object Files {
    fun open(path: String): InputStream = Files::class.java.getResourceAsStream("/storescore/$path") ?: error("missing in the program: $path")
    fun lines(path: String, each: (List<String>) -> Unit) = open(path).bufferedReader().useLines { it.forEach { l -> each(l.split('\t', limit = 3)) } }
    private val names: Map<Int, String> by lazy { HashMap<Int, String>().also { m -> lines("files.tsv") { (id, path) -> m[id.toInt()] = path } } }
    fun resource(id: Int): InputStream = open("res/${names.getValue(id)}")
}

/** One of the simple vector drawings of the app: paths in one colour each. */
fun drawing(id: Int): ImageVector {
    val root = Files.resource(id).use { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it) }.documentElement
    fun Element.number(name: String) = getAttribute("android:$name").removeSuffix("dp").toFloat()
    val b = ImageVector.Builder(defaultWidth = root.number("width").dp, defaultHeight = root.number("height").dp, viewportWidth = root.number("viewportWidth"), viewportHeight = root.number("viewportHeight"))
    val paths = root.getElementsByTagName("path")
    for (i in 0 until paths.length) (paths.item(i) as Element).let { p ->
        b.addPath(
            PathParser().parsePathString(p.getAttribute("android:pathData")).toNodes(), if (p.getAttribute("android:fillType") == "evenOdd") PathFillType.EvenOdd else PathFillType.NonZero,
            fill = SolidColor(p.getAttribute("android:fillColor").removePrefix("#").toLongOrNull(16)?.let { if (it > 0xFFFFFF) Color(it) else Color(it or 0xFF000000) } ?: Color.White),
        )
    }
    return b.build()
}
