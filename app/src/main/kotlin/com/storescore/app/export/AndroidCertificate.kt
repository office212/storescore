package com.storescore.app.export

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.storescore.app.R
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.LightTextures
import com.storescore.engine.session.CertificateContent
import java.io.OutputStream
import java.util.Locale

object CertificateDesign {
    /** Both languages can be made whatever the phone is set to. */
    fun pages(context: Context, content: CertificateContent, hebrew: Boolean, cover: CoverKey?): CertificatePages {
        LightTextures.attach(context)
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(if (hebrew) "iw" else "en")) }
        val words = context.createConfigurationContext(config)
        return CertificatePages(
            AndroidLetters(context), content.text(hebrew), cover,
            CertificatePages.Labels(words.getString(R.string.pb_cert_contents)) { page, of -> words.getString(R.string.pb_cert_page, page, of) },
        )
    }
}

private class AndroidLetters(context: Context) : Typesetter {
    private val faces: Map<Int, Typeface> = mapOf(400 to R.font.plex_regular, 500 to R.font.plex_medium, 600 to R.font.plex_semibold, 300 to R.font.plex_light).mapValues { ResourcesCompat.getFont(context, it.value)!! }
    private val paints = HashMap<Face, TextPaint>()

    private fun paint(f: Face) = paints.getOrPut(f) {
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
            hinting = Paint.HINTING_OFF; typeface = faces.getValue(f.weight); textSize = f.size; color = f.color
        }
    }

    override fun lay(text: String, face: Face, width: Int, hebrew: Boolean, end: Boolean, lines: Int, spacing: Float): Block = AndroidBlock(
        StaticLayout.Builder.obtain(text, 0, text.length, paint(face), width)
            .setTextDirection(if (hebrew) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setAlignment(if (end) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false).setLineSpacing(0f, spacing).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            .build(),
    )
}

private class AndroidBlock(val layout: StaticLayout) : Block { override val height get() = layout.height }

private class AndroidSheet(private val canvas: Canvas) : Sheet {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private fun fill(color: Int) = fill.apply { this.color = color }
    private fun stroke(color: Int, width: Float) = stroke.apply { this.color = color; strokeWidth = width }

    override fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int) = canvas.drawRect(left, top, right, bottom, fill(color))
    override fun band(left: Float, top: Float, right: Float, bottom: Float, from: Float, to: Float, colors: IntArray, stops: FloatArray) {
        fill.shader = LinearGradient(from, 0f, to, 0f, colors, stops, Shader.TileMode.CLAMP)
        canvas.drawRect(left, top, right, bottom, fill)
        fill.shader = null
    }
    override fun outline(left: Float, top: Float, right: Float, bottom: Float, color: Int, width: Float) = canvas.drawRect(left, top, right, bottom, stroke(color, width))
    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, width: Float) = canvas.drawLine(x0, y0, x1, y1, stroke(color, width))
    override fun disc(x: Float, y: Float, radius: Float, color: Int) = canvas.drawCircle(x, y, radius, fill(color))
    override fun shape(path: String, x: Float, y: Float, scale: Float, color: Int) {
        val shape = PathParser.createPathFromPathData(path)!!.apply { fillType = Path.FillType.EVEN_ODD }
        canvas.withTranslation(x, y) { scale(scale, scale); drawPath(shape, fill(color)) }
    }
    override fun picture(image: ImageBitmap, left: Float, top: Float, size: Float, corner: Float) {
        val box = RectF(left, top, left + size, top + size)
        val shape = Path().apply { addRoundRect(box, corner, corner, Path.Direction.CW) }
        canvas.withClip(shape) { drawBitmap(image.asAndroidBitmap(), null, box, Paint(Paint.FILTER_BITMAP_FLAG)) }
    }
    override fun text(block: Block, x: Float, y: Float) = canvas.withTranslation(x, y) { (block as AndroidBlock).layout.draw(this) }
}

fun CertificatePages.draw(canvas: Canvas, page: Int) = draw(AndroidSheet(canvas), page)

fun CertificatePages.writePdf(out: OutputStream) {
    val pdf = PdfDocument()
    try {
        for (i in 0 until pageCount) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(CertificatePages.WIDTH.toInt(), CertificatePages.HEIGHT.toInt(), i + 1).create())
            draw(page.canvas, i)
            pdf.finishPage(page)
        }
        pdf.writeTo(out)
    } finally { pdf.close() }
}
