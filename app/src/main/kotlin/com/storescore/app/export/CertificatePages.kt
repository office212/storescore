package com.storescore.app.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.storescore.app.R
import com.storescore.app.ui.theme.HouseLight
import com.storescore.app.ui.theme.LightStoreColors
import com.storescore.app.ui.theme.world
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.LightTextures
import com.storescore.app.ui.visual.renderCover
import com.storescore.engine.session.CertificateRow
import com.storescore.engine.session.CertificateText
import java.io.OutputStream
import kotlin.math.max

/**
 * A certificate laid out on A4 pages, in the style of docs/DESIGN.md: a thin frame under a band of the music's own light. Measured in points of 1/72 inch.
 * Drawing needs only a [Canvas], so the same pages go into a PDF or, in tests, into a picture.
 */
class CertificatePages(context: Context, private val text: CertificateText, private val cover: CoverKey?, private val labels: Labels) {
    /** Words that belong to the page, not to the certificate. */
    class Labels(val contents: String, val page: (Int, Int) -> String)

    private val rtl = text.hebrew
    init { LightTextures.attach(context) }
    private val faces: Map<Int, Typeface> = mapOf(400 to R.font.plex_regular, 500 to R.font.plex_medium, 600 to R.font.plex_semibold, 300 to R.font.plex_light).mapValues { ResourcesCompat.getFont(context, it.value)!! }
    private val light = (cover?.category ?: HouseLight).world
    private val c = LightStoreColors
    private val ink = c.ink.toArgb(); private val muted = c.inkMuted.toArgb(); private val brass = c.metal.toArgb(); private val dark = c.accent.toArgb(); private val seam = c.seam.toArgb()

    private fun type(size: Float, weight: Int, color: Int = ink) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        hinting = Paint.HINTING_OFF; typeface = faces.getValue(weight); textSize = size; this.color = color
    }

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

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val pages = ArrayList<ArrayList<(Canvas) -> Unit>>()
    private var y = 0f

    val pageCount: Int get() = pages.size

    /** No., title, style, seed, duration; instruments stand below the title. */
    private val widths = floatArrayOf(30f, 158f, 136f, 98f, CONTENT - 30 - 158 - 136 - 98)

    init { firstPage(); table() }

    fun draw(canvas: Canvas, page: Int) {
        canvas.drawColor(Color.WHITE)
        frame(canvas)
        for (d in pages[page]) d(canvas)
        val at = HEIGHT - INSET + 2f
        lay(text.fields.first().value.ltr(), foot, WIDTH / 2 - INSET).let { put(canvas, it, 0f, at, WIDTH / 2 - INSET) }
        lay(labels.page(page + 1, pageCount), foot, WIDTH / 2 - INSET, end = true).let { put(canvas, it, WIDTH / 2 - INSET, at, WIDTH / 2 - INSET) }
    }

    fun writePdf(out: OutputStream) {
        val pdf = PdfDocument()
        try {
            for (i in 0 until pageCount) {
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH.toInt(), HEIGHT.toInt(), i + 1).create())
                draw(page.canvas, i)
                pdf.finishPage(page)
            }
            pdf.writeTo(out)
        } finally { pdf.close() }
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
        val picture = cover?.let { renderCover(it, 420, 420, rtl).asAndroidBitmap() }
        pages.last() += { c ->
            val box = RectF(x(wide + gap, art), top + 3, x(wide + gap, art) + art, top + 3 + art)
            if (picture != null) {
                val shape = Path().apply { addRoundRect(box, 5f, 5f, Path.Direction.CW) }
                c.withClip(shape) { drawBitmap(picture, null, box, Paint(Paint.FILTER_BITMAP_FLAG)) }
            }
            // The seal sits on the corner of the picture like on a deed.
            seal(c, if (rtl) box.right - 2 else box.left + 2, box.bottom - 1, 18f)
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
            if (shaded) { fill.color = ROW; c.drawRect(LEFT, top, LEFT + CONTENT, top + k.height, fill) }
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
        pages += ArrayList<(Canvas) -> Unit>()
        y = TOP
        if (!first) {
            put(lay("${text.heading}  ·  ${text.subject}", type(9f, 600, muted), CONTENT, lines = 1), 0f, CONTENT)
            y += 5; rule(seam, 0.8f); y += 16
        }
    }

    private fun room(height: Float) { if (y + height > BOTTOM) newPage(first = false) }

    private fun put(l: StaticLayout, at: Float, width: Float) { val top = y; pages.last() += { put(it, l, at, top, width) }; y += l.height }

    /** [at] counts from the side where reading starts. */
    private fun put(c: Canvas, l: StaticLayout, at: Float, top: Float, width: Float) = c.withTranslation(x(at, width), top) { l.draw(this) }

    private fun x(at: Float, width: Float) = if (rtl) LEFT + CONTENT - at - width else LEFT + at

    private fun lay(s: String, p: TextPaint, width: Float, end: Boolean = false, lines: Int = 100, spacing: Float = 1f): StaticLayout =
        StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt())
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setAlignment(if (end) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false).setLineSpacing(0f, spacing).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            .build()

    /** Keeps codes and times in one piece inside Hebrew text. */
    private fun String.ltr() = "\u2066$this\u2069"
    private fun String.asValue() = if (none { it in '\u0590'..'\u05FF' }) ltr() else this

    // ---- ornament ----

    private fun rule(color: Int, width: Float) {
        val at = y
        pages.last() += { c -> line.color = color; line.strokeWidth = width; c.drawLine(LEFT, at, LEFT + CONTENT, at, line) }
        y += width
    }

    /** A short stroke of the light in place of a bullet. */
    private fun ray(c: Canvas, x: Float, y: Float, i: Int) {
        val p = light.night
        line.color = (if (i % 2 == 0) p.light else p.bounce).toArgb(); line.strokeWidth = 1.6f; c.drawLine(x, y, x + 9, y, line)
    }

    /** The mark of the app on a disc of ink. As a path, so that it stays sharp in print. */
    private fun seal(c: Canvas, cx: Float, cy: Float, r: Float) {
        fill.color = Color.WHITE; c.drawCircle(cx, cy, r + 2.5f, fill)
        fill.color = ink; c.drawCircle(cx, cy, r, fill)
        fill.color = light.night.light.toArgb()
        c.withTranslation(cx - r * 0.62f, cy - r * 0.62f) { scale(r * 1.24f / 24, r * 1.24f / 24); drawPath(MARK, fill) }
    }

    /** One thin line round the page, and over its head the light of this music, brightest where it enters. */
    private fun frame(c: Canvas) {
        val o = MARGIN; val p = light.night
        line.color = seam; line.strokeWidth = 0.8f; c.drawRect(o, o, WIDTH - o, HEIGHT - o, line)
        val from = if (rtl) o else WIDTH - o; val to = WIDTH - from
        fill.shader = LinearGradient(from, 0f, to, 0f, intArrayOf(p.light.toArgb(), p.glow.toArgb(), p.bounce.toArgb(), p.shade.toArgb()), floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(o, o, WIDTH - o, o + BAND, fill)
        fill.shader = null
    }

    companion object {
        const val WIDTH = 595f; const val HEIGHT = 842f
        /** The window with the note, as in drawable/ic_notification.xml. */
        private val MARK = androidx.core.graphics.PathParser.createPathFromPathData(
            "M3.42,3.28Q3.20,2.20 4.30,2.20L15.70,2.20Q16.80,2.20 17.02,3.28L20.58,20.72Q20.80,21.80 19.70,21.80L8.30,21.80Q7.20,21.80 6.98,20.72zM12.86,15.98L12.8" +
                "1,16.34L12.68,16.71L12.47,17.06L12.18,17.39L11.83,17.69L11.43,17.94L10.98,18.14L10.52,18.27L10.05,18.34L9.58,18.34L9.15,18.27L8.76,18.14L8.43,17.94L8.16,17.69L7.97,17.39L7.87,17.06" +
                "L7.85,16.70L7.92,16.34L8.08,15.97L8.32,15.62L8.63,15.30L9.00,15.02L9.42,14.79L9.87,14.61L10.34,14.50L10.81,14.45L11.26,14.48L11.68,14.57L11.97,14.68L12.00,5.65L12.86,5.65C13.03,7.89 16.81,8.57 15.44,12.53C15.44,10.64 13.89,9.61 12.86,9.43z",
        )!!.apply { fillType = Path.FillType.EVEN_ODD }
        private const val MARGIN = 24f
        private const val BAND = 13f
        private const val INSET = 62f
        private const val LEFT = INSET
        private const val CONTENT = WIDTH - 2 * INSET
        private const val TOP = 64f
        private const val BOTTOM = HEIGHT - 70f
        private const val PAD = 8f
        private val ROW = Color.rgb(0xF4, 0xF6, 0xF3)
    }
}
