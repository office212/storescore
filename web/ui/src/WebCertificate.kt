package com.storescore.app.export

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import com.storescore.app.R
import com.storescore.app.platform.Files
import com.storescore.app.platform.Words
import com.storescore.app.platform.fromPage
import com.storescore.app.platform.toPage
import com.storescore.app.system.deflate
import com.storescore.app.system.deflated
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.session.CertificateText
import org.jetbrains.skia.Data
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Point
import org.jetbrains.skia.TextLine
import org.jetbrains.skia.shaper.Shaper
import org.jetbrains.skia.shaper.ShapingOptions
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.roundToInt

// The certificate as a PDF. On a phone and on a computer a library writes the file; a page has none, so this writes the few things that the pages use.

fun certificatePages(text: CertificateText, cover: CoverKey?): CertificatePages {
    val l = Locale.forLanguageTag(if (text.hebrew) "he" else "en")
    return CertificatePages(PlexLetters, text, cover, CertificatePages.Labels(Words.text(l, R.string.pb_cert_contents)) { page, of -> Words.text(l, R.string.pb_cert_page, page, of) })
}

private class Plex(val weight: Int, id: Int) {
    val file = Files.resource(id).readBytes()
    val face = checkNotNull(FontMgr.default.makeFromData(Data.makeFromBytes(file)))
    private fun u16(at: Int) = ((file[at].toInt() and 255) shl 8) or (file[at + 1].toInt() and 255)
    private fun s16(at: Int) = u16(at).toShort().toInt()
    private fun table(name: String): Int { for (i in 0 until u16(4)) { val r = 12 + 16 * i; if ((0..3).all { file[r + it].toInt() == name[it].code }) return (u16(r + 8) shl 16) or u16(r + 10) }; error("no $name") }
    val unit = u16(table("head") + 18)
    private val hhea = table("hhea"); private val hmtx = table("hmtx"); private val metrics = u16(hhea + 34)
    val ascent = s16(hhea + 4) / unit.toFloat(); val descent = -s16(hhea + 6) / unit.toFloat()
    val box = table("head").let { h -> (0..3).map { s16(h + 36 + 2 * it) * 1000 / unit } }
    fun advance(glyph: Int) = u16(hmtx + 4 * minOf(glyph, metrics - 1)) * 1000f / unit
    /** What a glyph stands for, so that the text of the PDF can be searched and copied. Some letters share one glyph, as in "certificate". */
    val letters = HashMap<Int, String>()
    /** The glyphs that are on the pages. */
    val used = HashSet<Int>()
    /** Text is measured large: at the size of a page the width of every letter would be rounded, and the letters would stand unevenly. */
    private val font = Font(face, LARGE)
    fun width(s: String, size: Float) = TextLine.make(s, font).width * size / LARGE
    fun line(s: String, size: Float, hebrew: Boolean): Line {
        for (c in s) if (!c.isSurrogate()) face.getUTF32Glyph(c.code).toInt().and(0xFFFF).let { if (it != 0) letters.getOrPut(it) { c.toString() } }
        for (j in JOINED) if (j in s) TextLine.make(j, font).glyphs.let { if (it.size == 1) letters.getOrPut(it[0].toInt() and 0xFFFF) { j } }
        if (s.isEmpty()) return Line(ShortArray(0), FloatArray(0), 0f)
        // The language of the certificate decides which way the line runs, whatever letter it begins with, and so where a word of the other script stands in it.
        val b = checkNotNull(ORDERED.shape(s, font, if (hebrew) RIGHT_TO_LEFT else ShapingOptions.DEFAULT, 1e7f, Point.ZERO))
        return Line(b.glyphs, b.positions.let { p -> FloatArray(p.size) { p[it] * size / LARGE } }, width(s, size))
    }
    companion object {
        private const val LARGE = 1000f
        private val JOINED = listOf("ffi", "ffl", "ff", "fi", "fl")
        private val ORDERED = Shaper.makeShaperDrivenWrapper(null)
        private val RIGHT_TO_LEFT = ShapingOptions.DEFAULT.withLeftToRight(false)
        private val all = HashMap<Int, Plex>()
        private val files = mapOf(300 to R.font.plex_light, 400 to R.font.plex_regular, 500 to R.font.plex_medium, 600 to R.font.plex_semibold)
        fun of(weight: Int) = all.getOrPut(weight) { Plex(weight, files.getValue(weight)) }
    }
}

/** The glyphs of a line as they stand from left to right, and where: x and y of each. */
private class Line(val glyphs: ShortArray, val at: FloatArray, val width: Float)

private class PlexBlock(val lines: List<Line>, val face: Face, val width: Int, val atRight: Boolean, val ascent: Float, val step: Float, last: Float) : Block {
    override val height: Int = (step * (lines.size - 1) + last).roundToInt()
}

/** Breaks text into lines the way Android does it for the same certificate: at spaces, in the reading order of both scripts, with "…" when the room ends. */
private object PlexLetters : Typesetter {
    override fun lay(text: String, face: Face, width: Int, hebrew: Boolean, end: Boolean, lines: Int, spacing: Float): Block {
        val f = Plex.of(face.weight)
        fun line(s: String) = f.line(s, face.size, hebrew)
        fun fits(s: String) = f.width(s.trimEnd(), face.size) <= width
        val out = ArrayList<Line>(); var rest = text
        while (rest.isNotEmpty() && out.size < lines) {
            var cut = 0
            for (i in 1..rest.length) if (i == rest.length || rest[i] != ' ' && (rest[i - 1] == ' ' || rest[i - 1] == '-' || rest[i - 1] == '/')) { if (fits(rest.substring(0, i))) cut = i else break }
            // A word longer than the line is broken where the line ends.
            if (cut == 0) { cut = 1; while (cut < rest.length && fits(rest.substring(0, cut + 1))) cut++ }
            if (out.size == lines - 1 && cut < rest.length) {
                var short = rest.substring(0, cut).trimEnd()
                while (short.isNotEmpty() && !fits("$short…")) short = short.dropLast(1).trimEnd()
                out += line("$short…"); break
            }
            out += line(rest.substring(0, cut).trimEnd()); rest = rest.substring(cut).trimStart()
        }
        if (out.isEmpty()) out += line("")
        val high = (f.ascent + f.descent) * face.size
        return PlexBlock(out, face, width, hebrew != end, f.ascent * face.size, high * spacing, high)
    }
}

/** What a page of a PDF is told to draw. Certificates count from the top, PDF from the bottom. */
private class PdfSheet(private val fonts: MutableMap<Int, Plex>, private val pictures: MutableList<ImageBitmap>, private val bands: MutableList<String>) : Sheet {
    val out = StringBuilder()
    private val high = CertificatePages.HEIGHT
    private fun op(name: String, vararg v: Float) { for (x in v) out.append(num(x)).append(' '); out.append(name).append('\n') }
    private fun fill(color: Int) = op("rg", (color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f)
    private fun stroke(color: Int, width: Float) { op("RG", (color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f); op("w", width) }
    private inline fun kept(what: () -> Unit) { op("q"); what(); op("Q") }

    override fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int) { fill(color); op("re", left, high - bottom, right - left, bottom - top); op("f") }
    override fun band(left: Float, top: Float, right: Float, bottom: Float, from: Float, to: Float, colors: IntArray, stops: FloatArray) = kept {
        fun rgb(i: Int) = "[${num((colors[i] shr 16 and 255) / 255f)} ${num((colors[i] shr 8 and 255) / 255f)} ${num((colors[i] and 255) / 255f)}]"
        // Straight lines between each two colours, joined at the stops.
        val parts = (0 until colors.lastIndex).joinToString(" ") { "<</FunctionType 2/Domain[0 1]/C0${rgb(it)}/C1${rgb(it + 1)}/N 1>>" }
        bands += "<</ShadingType 2/ColorSpace/DeviceRGB/Coords[${num(from)} 0 ${num(to)} 0]/Function<</FunctionType 3/Domain[0 1]/Functions[$parts]/Bounds[${stops.drop(1).dropLast(1).joinToString(" ") { num(it) }}]/Encode[${"0 1 ".repeat(colors.lastIndex)}]>>>>"
        op("re", left, high - bottom, right - left, bottom - top); op("W n"); out.append("/S${bands.lastIndex} sh\n")
    }
    override fun outline(left: Float, top: Float, right: Float, bottom: Float, color: Int, width: Float) { stroke(color, width); op("re", left, high - bottom, right - left, bottom - top); op("S") }
    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, width: Float) { stroke(color, width); op("m", x0, high - y0); op("l", x1, high - y1); op("S") }
    override fun disc(x: Float, y: Float, radius: Float, color: Int) { fill(color); round(x - radius, y - radius, x + radius, y + radius, radius); op("f") }

    /** A rectangle with round corners, as a path. */
    private fun round(l: Float, t: Float, r: Float, b: Float, k: Float) {
        val q = k * 0.44771525f; val top = high - t; val low = high - b
        op("m", l + k, top); op("l", r - k, top); op("c", r - q, top, r, top - q, r, top - k)
        op("l", r, low + k); op("c", r, low + q, r - q, low, r - k, low)
        op("l", l + k, low); op("c", l + q, low, l, low + q, l, low + k)
        op("l", l, top - k); op("c", l, top - q, l + q, top, l + k, top); op("h")
    }

    override fun shape(path: String, x: Float, y: Float, scale: Float, color: Int) = kept {
        op("cm", scale, 0f, 0f, -scale, x, high - y); fill(color)
        var px = 0f; var py = 0f
        for (n in PathParser().parsePathString(path).toNodes()) when (n) {
            is PathNode.MoveTo -> { op("m", n.x, n.y); px = n.x; py = n.y }
            is PathNode.LineTo -> { op("l", n.x, n.y); px = n.x; py = n.y }
            is PathNode.QuadTo -> { op("c", px + (n.x1 - px) * 2 / 3, py + (n.y1 - py) * 2 / 3, n.x2 + (n.x1 - n.x2) * 2 / 3, n.y2 + (n.y1 - n.y2) * 2 / 3, n.x2, n.y2); px = n.x2; py = n.y2 }
            is PathNode.CurveTo -> { op("c", n.x1, n.y1, n.x2, n.y2, n.x3, n.y3); px = n.x3; py = n.y3 }
            PathNode.Close -> op("h")
            else -> error("the mark uses $n")
        }
        op("f*")
    }

    override fun picture(image: ImageBitmap, left: Float, top: Float, size: Float, corner: Float) = kept {
        pictures += image; round(left, top, left + size, top + size, corner); op("W n")
        op("cm", size, 0f, 0f, size, left, high - top - size); out.append("/I${pictures.lastIndex} Do\n")
    }

    override fun text(block: Block, x: Float, y: Float) {
        val b = block as PlexBlock; val f = fonts.getOrPut(b.face.weight) { Plex.of(b.face.weight) }
        for ((i, line) in b.lines.withIndex()) {
            val glyphs = line.glyphs; if (glyphs.isEmpty()) continue
            val at = line.at; val left = if (b.atRight) x + b.width - line.width else x; val base = high - (y + i * b.step + b.ascent)
            fill(b.face.color); out.append("BT /F${b.face.weight} ${num(b.face.size)} Tf ${num(left + at[0])} ${num(base)} Td [")
            // Where the next letter would stand by itself, and by how much the shaper moved it.
            var pen = at[0]; var open = false
            for ((k, g) in glyphs.withIndex()) {
                val id = g.toInt() and 0xFFFF; val off = (pen - at[2 * k]) * 1000 / b.face.size
                if (off > 0.5f || off < -0.5f) { if (open) out.append('>'); open = false; out.append(num(off)); pen = at[2 * k] }
                if (!open) { out.append('<'); open = true }
                out.append(hex(id)); f.used += id; pen += f.advance(id) * b.face.size / 1000
            }
            if (open) out.append('>'); out.append("] TJ ET\n")
        }
    }
}

private fun hex(x: Int) = x.toString(16).padStart(4, '0')
private fun num(x: Float): String { val k = (x * 1000).roundToInt(); if (k % 1000 == 0) return (k / 1000).toString(); val a = if (k < 0) -k else k; return (if (k < 0) "-" else "") + a / 1000 + "." + (a % 1000).toString().padStart(3, '0').trimEnd('0') }

private suspend fun small(bytes: ByteArray): ByteArray {
    // The answer is the length; the bytes wait at the page.
    val n = suspendCoroutine { c -> toPage(bytes) { at -> deflate(at, bytes.size) { n -> c.resume(n) } } }
    return fromPage(n, ::deflated)
}

suspend fun CertificatePages.pdf(): ByteArray {
    val fonts = LinkedHashMap<Int, Plex>(); val pictures = ArrayList<ImageBitmap>(); val bands = ArrayList<String>()
    val pages = (0 until pageCount).map { PdfSheet(fonts, pictures, bands).also { s -> draw(s, it) }.out.toString() }

    val file = ByteArrayBuilder(); val places = ArrayList<Int>()
    fun begin(): Int { places += file.size; file.text("${places.size} 0 obj\n"); return places.size }
    fun plain(s: String): Int { val id = begin(); file.text("$s\nendobj\n"); return id }
    suspend fun stream(head: String, bytes: ByteArray): Int { val z = small(bytes); val id = begin(); file.text("<<$head/Filter/FlateDecode/Length ${z.size}>>stream\n"); file.bytes(z); file.text("\nendstream\nendobj\n"); return id }

    file.text("%PDF-1.5\n%"); file.bytes(byteArrayOf(-30, -29, -49, -45, 10))
    val faces = fonts.map { (w, f) ->
        val used = f.used.sorted(); val name = "/PlexSansHebrew-$w"
        val data = stream("/Length1 ${f.file.size}", f.file)
        val about = plain("<</Type/FontDescriptor/FontName$name/Flags 32/FontBBox[${f.box.joinToString(" ")}]/ItalicAngle 0/Ascent ${(f.ascent * 1000).roundToInt()}/Descent ${(-f.descent * 1000).roundToInt()}/CapHeight 698/StemV ${w / 5}/FontFile2 $data 0 R>>")
        val letters = used.filter { it in f.letters }.chunked(100).joinToString("\n") { c -> "${c.size} beginbfchar\n" + c.joinToString("\n") { "<${hex(it)}><${f.letters.getValue(it).map { c -> hex(c.code) }.joinToString("")}>" } + "\nendbfchar" }
        val map = stream("", "/CIDInit/ProcSet findresource begin 12 dict begin begincmap/CMapName/Plex def/CMapType 2 def 1 begincodespacerange<0000><FFFF>endcodespacerange\n$letters\nendcmap CMapName currentdict/CMap defineresource pop end end".encodeToByteArray())
        val widths = used.joinToString(" ") { "$it[${num(f.advance(it))}]" }
        val cid = plain("<</Type/Font/Subtype/CIDFontType2/BaseFont$name/CIDSystemInfo<</Registry(Adobe)/Ordering(Identity)/Supplement 0>>/FontDescriptor $about 0 R/CIDToGIDMap/Identity/DW 0/W[$widths]>>")
        w to plain("<</Type/Font/Subtype/Type0/BaseFont$name/Encoding/Identity-H/DescendantFonts[$cid 0 R]/ToUnicode $map 0 R>>")
    }
    val images = pictures.map { p ->
        val px = IntArray(p.width * p.height).also { p.readPixels(it) }; val rgb = ByteArray(3 * px.size)
        for ((i, x) in px.withIndex()) { rgb[3 * i] = (x shr 16).toByte(); rgb[3 * i + 1] = (x shr 8).toByte(); rgb[3 * i + 2] = x.toByte() }
        stream("/Type/XObject/Subtype/Image/Width ${p.width}/Height ${p.height}/ColorSpace/DeviceRGB/BitsPerComponent 8", rgb)
    }
    val shades = bands.map { plain(it) }
    val with = plain("<</Font<<${faces.joinToString("") { "/F${it.first} ${it.second} 0 R" }}>>/XObject<<${images.withIndex().joinToString("") { "/I${it.index} ${it.value} 0 R" }}>>/Shading<<${shades.withIndex().joinToString("") { "/S${it.index} ${it.value} 0 R" }}>>>>")
    val inside = pages.map { stream("", it.encodeToByteArray()) }
    val tree = places.size + pages.size + 1
    val leaves = inside.map { plain("<</Type/Page/Parent $tree 0 R/MediaBox[0 0 ${num(CertificatePages.WIDTH)} ${num(CertificatePages.HEIGHT)}]/Resources $with 0 R/Contents $it 0 R>>") }
    check(plain("<</Type/Pages/Kids[${leaves.joinToString(" ") { "$it 0 R" }}]/Count ${leaves.size}>>") == tree)
    val root = plain("<</Type/Catalog/Pages $tree 0 R>>"); val info = plain("<</Creator(StoreScore)>>")
    val at = file.size
    file.text("xref\n0 ${places.size + 1}\n0000000000 65535 f \n"); for (p in places) file.text(p.toString().padStart(10, '0') + " 00000 n \n")
    file.text("trailer\n<</Size ${places.size + 1}/Root $root 0 R/Info $info 0 R>>\nstartxref\n$at\n%%EOF\n")
    return file.take()
}

private class ByteArrayBuilder {
    private var b = ByteArray(1 shl 18); var size = 0; private set
    fun bytes(x: ByteArray) { if (size + x.size > b.size) b = b.copyOf(maxOf(2 * b.size, size + x.size)); x.copyInto(b, size); size += x.size }
    fun text(s: String) = bytes(s.encodeToByteArray())
    fun take() = b.copyOf(size)
}
