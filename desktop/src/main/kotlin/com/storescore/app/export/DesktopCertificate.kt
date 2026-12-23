package com.storescore.app.export

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import com.storescore.app.R
import com.storescore.app.platform.Files
import com.storescore.app.platform.Words
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.session.CertificateContent
import org.apache.fontbox.ttf.OTFParser
import org.apache.pdfbox.cos.COSArray
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSFloat
import org.apache.pdfbox.cos.COSInteger
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.io.RandomAccessReadBuffer
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.graphics.shading.PDShadingType2
import org.apache.pdfbox.util.Matrix
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.TextLayout
import java.awt.geom.PathIterator
import java.awt.image.BufferedImage
import java.io.OutputStream
import java.text.Bidi
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.roundToInt

/** Both languages can be made whatever the program is set to. */
fun certificatePages(content: CertificateContent, hebrew: Boolean, cover: CoverKey?): CertificatePages {
    val l = Locale.forLanguageTag(if (hebrew) "he" else "en")
    return CertificatePages(
        PlexLetters(), content.text(hebrew), cover,
        CertificatePages.Labels(Words.text(l, R.string.pb_cert_contents)) { page, of -> Words.text(l, R.string.pb_cert_page, page, of) },
    )
}

fun CertificatePages.writePdf(out: OutputStream) {
    PDDocument().use { doc ->
        val fonts = HashMap<Int, PDType0Font>()
        doc.documentInformation.creator = "StoreScore"
        for (i in 0 until pageCount) {
            val page = PDPage(PDRectangle(CertificatePages.WIDTH, CertificatePages.HEIGHT)).also(doc::addPage)
            PDPageContentStream(doc, page).use { c -> draw(PdfSheet(doc, c) { w -> fonts.getOrPut(w) { PDType0Font.load(doc, Files.resource(PLEX.getValue(w)), true) } }, i) }
        }
        doc.save(out)
    }
}

private val PLEX = mapOf(300 to R.font.plex_light, 400 to R.font.plex_regular, 500 to R.font.plex_medium, 600 to R.font.plex_semibold)

/** Letters that stand next to each other, already in the order in which they are drawn, left to right. */
private class Run(val text: String, val width: Float, /** Plex has all of them. */ val known: Boolean)
private class Line(val runs: List<Run>) { val width = runs.sumOf { it.width.toDouble() }.toFloat() }
private class PlexBlock(val lines: List<Line>, val face: Face, val width: Int, val atRight: Boolean, val ascent: Float, val step: Float, val last: Float) : Block {
    override val height: Int = (step * (lines.size - 1) + last).roundToInt()
}

/** Breaks text into lines the way Android does it for the same certificate: at spaces, in the reading order of both scripts, with "…" when the room ends. */
private class PlexLetters : Typesetter {
    private class Metrics(id: Int) {
        private val ttf = OTFParser().parse(RandomAccessReadBuffer(Files.resource(id)))
        private val cmap = ttf.unicodeCmapLookup
        private val unit = 1f / ttf.unitsPerEm
        val ascent = ttf.horizontalHeader.ascender * unit; val descent = -ttf.horizontalHeader.descender * unit
        fun has(c: Int) = cmap.getGlyphId(c) != 0
        fun width(s: String) = s.codePoints().toArray().sumOf { ttf.getAdvanceWidth(cmap.getGlyphId(it)).toDouble() }.toFloat() * unit
    }
    private val metrics = HashMap<Int, Metrics>()

    override fun lay(text: String, face: Face, width: Int, hebrew: Boolean, end: Boolean, lines: Int, spacing: Float): Block {
        val m = metrics.getOrPut(face.weight) { Metrics(PLEX.getValue(face.weight)) }
        fun line(s: String): Line {
            val b = Bidi(s, if (hebrew) Bidi.DIRECTION_RIGHT_TO_LEFT else Bidi.DIRECTION_LEFT_TO_RIGHT)
            val order = (0 until b.runCount).toList().toTypedArray<Any>()
            Bidi.reorderVisually(ByteArray(b.runCount) { b.getRunLevel(it).toByte() }, 0, order, 0, order.size)
            return Line(order.flatMap { o -> val i = o as Int; pieces(s.substring(b.getRunStart(i), b.getRunLimit(i)), b.getRunLevel(i) % 2 == 1, face, m) })
        }
        fun fits(s: String) = line(s.trimEnd()).width <= width

        val out = ArrayList<Line>(); var rest = text
        while (rest.isNotEmpty() && out.size < lines) {
            val breaks = BreakIterator.getLineInstance(Locale.ROOT).apply { setText(rest) }
            var cut = 0; var next = breaks.next()
            while (next != BreakIterator.DONE && fits(rest.substring(0, next))) { cut = next; next = breaks.next() }
            // A word longer than the line is broken where the line ends.
            if (cut == 0) { cut = 1; while (cut < rest.length && fits(rest.substring(0, cut + 1))) cut++ }
            if (out.size == lines - 1 && cut < rest.length) {
                var short = rest.substring(0, cut).trimEnd()
                while (short.isNotEmpty() && !fits("$short…")) short = short.dropLast(1).trimEnd()
                out += line("$short…"); break
            }
            out += line(rest.substring(0, cut).trimEnd()); rest = rest.substring(cut).trimStart()
        }
        if (out.isEmpty()) out += Line(emptyList())
        val high = (m.ascent + m.descent) * face.size
        return PlexBlock(out, face, width, hebrew != end, m.ascent * face.size, high * spacing, high)
    }

    private fun pieces(s: String, rtl: Boolean, face: Face, m: Metrics): List<Run> {
        // Marks that only steer the direction have done their work by now.
        val chars = s.codePoints().toArray().filter { Character.getType(it) != Character.FORMAT.toInt() }
        val runs = ArrayList<Run>(); var i = 0
        while (i < chars.size) {
            val known = m.has(chars[i]); var j = i
            while (j < chars.size && m.has(chars[j]) == known) j++
            val part = chars.subList(i, j)
            runs += if (known) (if (rtl) part.reversed().map(::mirrored) else part).let { p -> String(p.toIntArray(), 0, p.size) }.let { Run(it, m.width(it) * face.size, true) }
            else String(part.toIntArray(), 0, part.size).let { Run(it, strange(it, face.size).advance, false) }
            i = j
        }
        return if (rtl) runs.reversed() else runs
    }

    private fun mirrored(c: Int): Int { val i = PAIRS.indexOf(c.toChar()); return if (c > 0xFFFF || i < 0) c else PAIRS[i xor 1].code }
    private companion object { const val PAIRS = "()[]{}<>«»" }
}

/** Letters Plex does not have, such as Arabic or a picture in a title, drawn with the computer's own font as outlines. */
private fun strange(s: String, size: Float) = TextLayout(s, Font(Font.DIALOG, Font.PLAIN, 1).deriveFont(size), FontRenderContext(null, true, true))

/** A page of a PDF. Certificates count from the top, PDF from the bottom. */
private class PdfSheet(private val doc: PDDocument, private val c: PDPageContentStream, private val font: (Int) -> PDType0Font) : Sheet {
    private val high = CertificatePages.HEIGHT
    private fun fill(color: Int) = c.setNonStrokingColor((color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f)
    private fun stroke(color: Int, width: Float) { c.setStrokingColor((color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f); c.setLineWidth(width) }
    private inline fun kept(what: () -> Unit) { c.saveGraphicsState(); what(); c.restoreGraphicsState() }

    override fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int) { fill(color); c.addRect(left, high - bottom, right - left, bottom - top); c.fill() }

    override fun band(left: Float, top: Float, right: Float, bottom: Float, from: Float, to: Float, colors: IntArray, stops: FloatArray) = kept {
        fun array(vararg v: Float) = COSArray().apply { v.forEach { add(COSFloat(it)) } }
        fun rgb(i: Int) = array((colors[i] shr 16 and 255) / 255f, (colors[i] shr 8 and 255) / 255f, (colors[i] and 255) / 255f)
        // Straight lines between each two colours, joined at the stops.
        val parts = COSArray().apply {
            for (i in 0 until colors.lastIndex) add(COSDictionary().apply { setInt(COSName.FUNCTION_TYPE, 2); setItem(COSName.DOMAIN, array(0f, 1f)); setItem(COSName.C0, rgb(i)); setItem(COSName.C1, rgb(i + 1)); setInt(COSName.N, 1) })
        }
        val function = COSDictionary().apply {
            setInt(COSName.FUNCTION_TYPE, 3); setItem(COSName.DOMAIN, array(0f, 1f)); setItem(COSName.FUNCTIONS, parts)
            setItem(COSName.BOUNDS, array(*stops.copyOfRange(1, stops.lastIndex)))
            setItem(COSName.ENCODE, COSArray().apply { repeat(colors.lastIndex) { add(COSInteger.ZERO); add(COSInteger.ONE) } })
        }
        val shading = PDShadingType2(COSDictionary()).apply {
            shadingType = org.apache.pdfbox.pdmodel.graphics.shading.PDShading.SHADING_TYPE2; colorSpace = PDDeviceRGB.INSTANCE
            coords = array(from, 0f, to, 0f); cosObject.setItem(COSName.FUNCTION, function)
        }
        c.addRect(left, high - bottom, right - left, bottom - top); c.clip(); c.shadingFill(shading)
    }

    override fun outline(left: Float, top: Float, right: Float, bottom: Float, color: Int, width: Float) { stroke(color, width); c.addRect(left, high - bottom, right - left, bottom - top); c.stroke() }
    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, width: Float) { stroke(color, width); c.moveTo(x0, high - y0); c.lineTo(x1, high - y1); c.stroke() }

    override fun disc(x: Float, y: Float, radius: Float, color: Int) {
        fill(color); round(x - radius, y - radius, x + radius, y + radius, radius); c.fill()
    }

    /** A rectangle with round corners, as a path. */
    private fun round(l: Float, t: Float, r: Float, b: Float, k: Float) {
        val q = k * 0.44771525f; val top = high - t; val low = high - b
        c.moveTo(l + k, top); c.lineTo(r - k, top); c.curveTo(r - q, top, r, top - q, r, top - k)
        c.lineTo(r, low + k); c.curveTo(r, low + q, r - q, low, r - k, low)
        c.lineTo(l + k, low); c.curveTo(l + q, low, l, low + q, l, low + k)
        c.lineTo(l, top - k); c.curveTo(l, top - q, l + q, top, l + k, top); c.closePath()
    }

    override fun shape(path: String, x: Float, y: Float, scale: Float, color: Int) = kept {
        c.transform(Matrix(scale, 0f, 0f, -scale, x, high - y)); fill(color)
        var px = 0f; var py = 0f
        for (n in PathParser().parsePathString(path).toNodes()) when (n) {
            is PathNode.MoveTo -> { c.moveTo(n.x, n.y); px = n.x; py = n.y }
            is PathNode.LineTo -> { c.lineTo(n.x, n.y); px = n.x; py = n.y }
            is PathNode.QuadTo -> { c.curveTo(px + (n.x1 - px) * 2 / 3, py + (n.y1 - py) * 2 / 3, n.x2 + (n.x1 - n.x2) * 2 / 3, n.y2 + (n.y1 - n.y2) * 2 / 3, n.x2, n.y2); px = n.x2; py = n.y2 }
            is PathNode.CurveTo -> { c.curveTo(n.x1, n.y1, n.x2, n.y2, n.x3, n.y3); px = n.x3; py = n.y3 }
            PathNode.Close -> c.closePath()
            else -> error("the mark uses $n")
        }
        c.fillEvenOdd()
    }

    override fun picture(image: ImageBitmap, left: Float, top: Float, size: Float, corner: Float) = kept {
        val pixels = IntArray(image.width * image.height).also { image.readPixels(it) }
        val b = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB).apply { setRGB(0, 0, width, height, pixels, 0, width) }
        round(left, top, left + size, top + size, corner); c.clip()
        c.drawImage(LosslessFactory.createFromImage(doc, b), left, high - top - size, size, size)
    }

    override fun text(block: Block, x: Float, y: Float) {
        val b = block as PlexBlock
        for ((i, line) in b.lines.withIndex()) {
            var at = if (b.atRight) x + b.width - line.width else x; val base = high - (y + i * b.step + b.ascent)
            fill(b.face.color)
            for (r in line.runs) {
                if (r.known) { c.beginText(); c.setFont(font(b.face.weight), b.face.size); c.newLineAtOffset(at, base); c.showText(r.text); c.endText() }
                else outline(strange(r.text, b.face.size), at, base)
                at += r.width
            }
        }
    }

    private fun outline(t: TextLayout, x: Float, y: Float) = kept {
        c.transform(Matrix(1f, 0f, 0f, -1f, x, y))
        val p = FloatArray(6); val it = t.getOutline(null).getPathIterator(null); var px = 0f; var py = 0f; var any = false
        while (!it.isDone) {
            when (it.currentSegment(p)) {
                PathIterator.SEG_MOVETO -> { c.moveTo(p[0], p[1]); px = p[0]; py = p[1]; any = true }
                PathIterator.SEG_LINETO -> { c.lineTo(p[0], p[1]); px = p[0]; py = p[1] }
                PathIterator.SEG_QUADTO -> { c.curveTo(px + (p[0] - px) * 2 / 3, py + (p[1] - py) * 2 / 3, p[2] + (p[0] - p[2]) * 2 / 3, p[3] + (p[1] - p[3]) * 2 / 3, p[2], p[3]); px = p[2]; py = p[3] }
                PathIterator.SEG_CUBICTO -> { c.curveTo(p[0], p[1], p[2], p[3], p[4], p[5]); px = p[4]; py = p[5] }
                PathIterator.SEG_CLOSE -> c.closePath()
            }
            it.next()
        }
        if (any) c.fill()
    }
}
