package com.storescore.app.export

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.storescore.app.ui.theme.HouseLight
import com.storescore.app.ui.theme.LightStoreColors
import com.storescore.app.ui.theme.world
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.renderCover
import com.storescore.engine.session.CertificateRow
import com.storescore.engine.session.CertificateText
import kotlin.math.max

/** One look of the text on a certificate. [weight] is that of the font file: 300, 400, 500 or 600. */
data class Face(val size: Float, val weight: Int, val color: Int)

/** Text broken into lines of one width, ready to be drawn. */
interface Block { val height: Int }

/** Sets text. The page decides where it stands, the platform how letters become lines. */
fun interface Typesetter { fun lay(text: String, face: Face, width: Int, hebrew: Boolean, end: Boolean, lines: Int, spacing: Float): Block }

/** What a certificate is drawn on: a page of a PDF or a picture. Colours are ARGB, lengths points. */
interface Sheet {
    fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int)
    /** A rectangle whose colours run from [from] to [to], both measured across the page. */
    fun band(left: Float, top: Float, right: Float, bottom: Float, from: Float, to: Float, colors: IntArray, stops: FloatArray)
    fun outline(left: Float, top: Float, right: Float, bottom: Float, color: Int, width: Float)
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, width: Float)
    fun disc(x: Float, y: Float, radius: Float, color: Int)
    /** The drawing [path], measured in units of [scale], filled where an odd number of its outlines overlap. */
    fun shape(path: String, x: Float, y: Float, scale: Float, color: Int)
    fun picture(image: ImageBitmap, left: Float, top: Float, size: Float, corner: Float)
    fun text(block: Block, x: Float, y: Float)
}

/**
 * A certificate laid out on A4 pages, in the style of docs/DESIGN.md: a thin frame under a band of the music's own light. Measured in points of 1/72 inch.
 * Drawing needs only a [Sheet], so the same pages go into a PDF on a phone, a PDF on a computer or, in tests, into a picture.
 */
class CertificatePages(private val letters: Typesetter, private val text: CertificateText, private val cover: CoverKey?, private val labels: Labels) {
    /** Words that belong to the page, not to the certificate. */
    class Labels(val contents: String, val page: (Int, Int) -> String)

    private val rtl = text.hebrew
    private val light = (cover?.category ?: HouseLight).world
    private val c = LightStoreColors
    private val ink = c.ink.toArgb(); private val muted = c.inkMuted.toArgb(); private val brass = c.metal.toArgb(); private val dark = c.accent.toArgb(); private val seam = c.seam.toArgb()

    private fun type(size: Float, weight: Int, color: Int = ink) = Face(size, weight, color)

    private val heading = type(27f, 300)
    private val subject = type(16f, 500, dark)
    private val label = type(8.5f, 500, muted)
    private val value = type(11f, 600)
    private val section = type(13f, 600)
    private val body = type(9.5f, 400)
    private val columnHead = type(8f, 600, muted)
    private val cell = type(9f, 400)
    private val cellStrong = type(9f, 600)
    private val foot = type(8f, 500, muted)

    private val pages = ArrayList<ArrayList<(Sheet) -> Unit>>()
    private var y = 0f

    val pageCount: Int get() = pages.size

    /** No., title, style, seed, duration; instruments stand below the title. */
    private val widths = floatArrayOf(30f, 158f, 136f, 98f, CONTENT - 30 - 158 - 136 - 98)

    init { firstPage(); table() }

    fun draw(sheet: Sheet, page: Int) {
        sheet.rect(0f, 0f, WIDTH, HEIGHT, WHITE)
        frame(sheet)
        for (d in pages[page]) d(sheet)
        val at = HEIGHT - INSET + 2f
        lay(text.fields.first().value.ltr(), foot, WIDTH / 2 - INSET).let { put(sheet, it, 0f, at, WIDTH / 2 - INSET) }
        lay(labels.page(page + 1, pageCount), foot, WIDTH / 2 - INSET, end = true).let { put(sheet, it, WIDTH / 2 - INSET, at, WIDTH / 2 - INSET) }
    }

    // ---- content ----

    private fun firstPage() {
        newPage(first = true)
        val art = 84f; val gap = 20f
        val wide = CONTENT - art - gap
        val top = y
        put(lay(text.heading, heading, wide, spacing = 0.96f), 0f, wide)
        y += 5
        put(lay(text.subject, subject, wide, lines = 3), 0f, wide)
        val bottom = y
        val picture = cover?.let { renderCover(it, 420, 420, rtl) }
        pages.last() += { c ->
            val left = x(wide + gap, art)
            if (picture != null) c.picture(picture, left, top + 3, art, 5f)
            // The seal sits on the corner of the picture like on a deed.
            seal(c, if (rtl) left + art - 2 else left + 2, top + 3 + art - 1, 18f)
        }
        y = max(bottom, top + art + 20) + 8
        rule(seam, 0.8f); y += 18

        val half = (CONTENT - 24) / 2
        for (pair in text.fields.chunked(2)) {
            var low = y
            for ((i, f) in pair.withIndex()) {
                val at = i * (half + 24); val from = y
                val a = lay(f.label, label, half); val b = lay(f.value.asValue(), value, half)
                pages.last() += { put(it, a, at, from, half); put(it, b, at, from + a.height + 1, half) }
                low = max(low, from + a.height + 1 + b.height)
            }
            y = low + 9
        }
        y += 7
        put(lay(text.termsHeading, section, CONTENT), 0f, CONTENT); y += 6
        for ((i, t) in text.terms.withIndex()) {
            val l = lay(t, body, CONTENT - 18, spacing = 1.08f)
            room(l.height + 5f)
            val at = y
            pages.last() += { c -> ray(c, x(0f, 9f), at + 7.6f, i); put(c, l, 18f, at, CONTENT - 18) }
            y += l.height + 5
        }
        y += 3
        put(lay(text.verification, type(9f, 400, muted), CONTENT, spacing = 1.08f), 0f, CONTENT)
        y += 13
    }

    private fun table() {
        // A heading with a single line below it at the foot of a page looks like a mistake.
        val need = 23 + 15 + text.rows.take(2).sumOf { rowHeight(it).toDouble() }.toFloat() + if (text.rows.size <= 2) totalHeight().toInt() + 5 else 0
        room(need)
        put(lay(labels.contents, section, CONTENT), 0f, CONTENT); y += 6
        tableHead()
        for ((i, r) in text.rows.withIndex()) {
            val last = i == text.rows.lastIndex
            if (y + rowHeight(r) + (if (last) totalHeight() else 0f) > BOTTOM) { newPage(first = false); tableHead() }
            row(r, shaded = i % 2 == 1)
        }
        total()
    }

    private fun tableHead() {
        var at = 0f; val top = y; var tallest = 0f
        val heads = text.columns.take(5).mapIndexed { i, h -> lay(h, columnHead, widths[i] - PAD, end = i == 4) }
        for (h in heads) tallest = max(tallest, h.height.toFloat())
        pages.last() += { c -> at = 0f; for ((i, h) in heads.withIndex()) { put(c, h, at + PAD / 2, top, widths[i] - PAD); at += widths[i] } }
        y += tallest + 4
        rule(brass, 1.1f)
    }

    private inner class Cells(r: CertificateRow) {
        val number = lay(r.number.toString(), cell, widths[0] - PAD)
        val title = lay(r.title, cellStrong, widths[1] - PAD, lines = 3)
        val style = lay(r.style, cell, widths[2] - PAD, lines = 3)
        val seed = lay(r.seed.ltr(), cell, widths[3] - PAD)
        val duration = lay(r.duration.ltr(), cell, widths[4] - PAD, end = true)
        val instruments = r.instruments?.let { lay("${text.columns[5]}: $it", type(8f, 400, muted), CONTENT - widths[0] - PAD, lines = 2) }
        val high = maxOf(title.height, style.height, seed.height).toFloat()
        val height = high + (instruments?.let { it.height + 1.5f } ?: 0f) + 9f
    }

    private fun rowHeight(r: CertificateRow) = Cells(r).height

    private fun row(r: CertificateRow, shaded: Boolean) {
        val k = Cells(r); val top = y
        pages.last() += { c ->
            if (shaded) c.rect(LEFT, top, LEFT + CONTENT, top + k.height, ROW)
            var at = PAD / 2
            for ((i, l) in listOf(k.number, k.title, k.style, k.seed, k.duration).withIndex()) { put(c, l, at, top + 4, widths[i] - PAD); at += widths[i] }
            k.instruments?.let { put(c, it, widths[0] + PAD / 2, top + 4 + k.high + 1.5f, CONTENT - widths[0] - PAD) }
        }
        y += k.height
    }

    private fun note() = text.totalNote?.let { lay(it, type(8f, 400, muted), CONTENT - 60) }
    private fun totalHeight() = 24f + (note()?.height ?: 0)

    private fun total() {
        rule(brass, 1.1f); y += 5
        val a = lay(text.totalLabel, cellStrong, CONTENT / 2); val b = lay(text.total.ltr(), type(10.5f, 600), CONTENT / 2 - PAD, end = true)
        val top = y
        pages.last() += { put(it, a, PAD / 2, top, CONTENT / 2); put(it, b, CONTENT / 2 + PAD / 2, top - 1, CONTENT / 2 - PAD) }
        y += a.height + 3
        note()?.let { put(it, PAD / 2, CONTENT - 60) }
    }

    // ---- flow ----

    private fun newPage(first: Boolean) {
        pages += ArrayList<(Sheet) -> Unit>()
        y = TOP
        if (!first) {
            put(lay("${text.heading}  ·  ${text.subject}", type(9f, 600, muted), CONTENT, lines = 1), 0f, CONTENT)
            y += 5; rule(seam, 0.8f); y += 16
        }
    }

    private fun room(height: Float) { if (y + height > BOTTOM) newPage(first = false) }

    private fun put(l: Block, at: Float, width: Float) { val top = y; pages.last() += { put(it, l, at, top, width) }; y += l.height }

    /** [at] counts from the side where reading starts. */
    private fun put(c: Sheet, l: Block, at: Float, top: Float, width: Float) = c.text(l, x(at, width), top)

    private fun x(at: Float, width: Float) = if (rtl) LEFT + CONTENT - at - width else LEFT + at

    private fun lay(s: String, face: Face, width: Float, end: Boolean = false, lines: Int = 100, spacing: Float = 1f) = letters.lay(s, face, width.toInt(), rtl, end, lines, spacing)

    /** Keeps codes and times in one piece inside Hebrew text. */
    private fun String.ltr() = "\u2066$this\u2069"
    private fun String.asValue() = if (none { it in '\u0590'..'\u05FF' }) ltr() else this

    // ---- ornament ----

    private fun rule(color: Int, width: Float) {
        val at = y
        pages.last() += { c -> c.line(LEFT, at, LEFT + CONTENT, at, color, width) }
        y += width
    }

    /** A short stroke of the light in place of a bullet. */
    private fun ray(c: Sheet, x: Float, y: Float, i: Int) {
        val p = light.night
        c.line(x, y, x + 9, y, (if (i % 2 == 0) p.light else p.bounce).toArgb(), 1.6f)
    }

    /** The mark of the app on a disc of ink. As a path, so that it stays sharp in print. */
    private fun seal(c: Sheet, cx: Float, cy: Float, r: Float) {
        c.disc(cx, cy, r + 2.5f, WHITE)
        c.disc(cx, cy, r, ink)
        c.shape(MARK, cx - r * 0.62f, cy - r * 0.62f, r * 1.24f / 24, light.night.light.toArgb())
    }

    /** One thin line round the page, and over its head the light of this music, brightest where it enters. */
    private fun frame(c: Sheet) {
        val o = MARGIN; val p = light.night
        c.outline(o, o, WIDTH - o, HEIGHT - o, seam, 0.8f)
        val from = if (rtl) o else WIDTH - o; val to = WIDTH - from
        c.band(o, o, WIDTH - o, o + BAND, from, to, intArrayOf(p.light.toArgb(), p.glow.toArgb(), p.bounce.toArgb(), p.shade.toArgb()), floatArrayOf(0f, 0.3f, 0.7f, 1f))
    }

    companion object {
        const val WIDTH = 595f; const val HEIGHT = 842f
        /** The window with the note, as in drawable/ic_notification.xml. */
        private const val MARK =
            "M3.42,3.28Q3.20,2.20 4.30,2.20L15.70,2.20Q16.80,2.20 17.02,3.28L20.58,20.72Q20.80,21.80 19.70,21.80L8.30,21.80Q7.20,21.80 6.98,20.72zM12.86,15.98L12.8" +
                "1,16.34L12.68,16.71L12.47,17.06L12.18,17.39L11.83,17.69L11.43,17.94L10.98,18.14L10.52,18.27L10.05,18.34L9.58,18.34L9.15,18.27L8.76,18.14L8.43,17.94L8.16,17.69L7.97,17.39L7.87,17.06" +
                "L7.85,16.70L7.92,16.34L8.08,15.97L8.32,15.62L8.63,15.30L9.00,15.02L9.42,14.79L9.87,14.61L10.34,14.50L10.81,14.45L11.26,14.48L11.68,14.57L11.97,14.68L12.00,5.65L12.86,5.65C13.03,7.89 16.81,8.57 15.44,12.53C15.44,10.64 13.89,9.61 12.86,9.43z"
        private const val MARGIN = 24f
        private const val BAND = 13f
        private const val INSET = 62f
        private const val LEFT = INSET
        private const val CONTENT = WIDTH - 2 * INSET
        private const val TOP = 64f
        private const val BOTTOM = HEIGHT - 70f
        private const val PAD = 8f
        private const val WHITE = -0x1
        private const val ROW = 0xFFF4F6F3.toInt()
    }
}
