package com.storescore.app

import com.storescore.app.export.CertificatePages
import com.storescore.app.export.certificatePages
import com.storescore.app.export.writePdf
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.session.CertificateContent
import com.storescore.engine.session.CertificateKind
import com.storescore.engine.session.Certificates
import com.storescore.engine.session.MusicNames
import com.storescore.engine.session.PlannedTrack
import com.storescore.engine.session.TimedSession
import com.storescore.engine.session.TimedTrack
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import javax.imageio.ImageIO

/** The same certificates as in the test of :app, so that the pictures can be laid side by side. */
class PdfTest {
    private val names = object : MusicNames {
        override fun style(styleId: String) = Styles.get(styleId).name
        override fun title(request: PieceRequest): L10n { val i = Math.floorMod(request.seed, 5L).toInt(); return listOf(L10n("Lanterns over the harbour", "פנסים מעל הנמל"), L10n("Slow morning", "בוקר איטי"), L10n("The long way home", "הדרך הארוכה הביתה"), L10n("Copper and rain", "נחושת וגשם"), L10n("Window seat", "ליד החלון"))[i] }
        override fun instruments(request: PieceRequest) = listOf(L10n("Oud", "עוד"), L10n("Qanun", "קאנון"), L10n("Ney", "ניי"), L10n("Darbuka", "דרבוקה"), L10n("Upright bass", "קונטרבס"))
    }
    private val certificates = Certificates(names, BuildConfig.VERSION_NAME)

    private fun day(tracks: Int): TimedSession {
        val sec = 260L * 44100; val fade = 6L * 44100
        val list = List(tracks) { i -> TimedTrack(PlannedTrack(PieceRequest(Styles.all[(i * 37) % Styles.all.size].id, Rng.derive(5, i.toLong()), 260), i.toLong(), i * (sec - fade), sec), null) }
        return TimedSession("יום ראשון במאפייה", list, list.last().track.endFrame)
    }

    private fun draw(name: String, content: CertificateContent, hebrew: Boolean, styleId: String): Pair<CertificatePages, String> {
        val pages = certificatePages(content, hebrew, CoverKey(Styles.get(styleId).category, styleId))
        val out = ByteArrayOutputStream(); pages.writePdf(out)
        assertTrue("${out.size()} bytes", out.size() < 900_000)
        File(shots, "certificate_${name}_${if (hebrew) "iw" else "en"}.pdf").writeBytes(out.toByteArray())
        Loader.loadPDF(out.toByteArray()).use { doc ->
            assertEquals(pages.pageCount, doc.numberOfPages)
            for (i in 0 until minOf(pages.pageCount, 2)) ImageIO.write(PDFRenderer(doc).renderImage(i, 2f), "png", File(shots, "certificate_${name}_${if (hebrew) "iw" else "en"}_${i + 1}.png"))
            return pages to PDFTextStripper().getText(doc)
        }
    }

    @Test fun `one track fits one page in both languages`() {
        val style = Styles.all.first { it.category == StyleCategory.MIDDLE_EASTERN }.id
        val c = certificates.forPiece(PieceRequest(style, 123456789, 240), null, "Café Noga", LocalDate.of(2026, 12, 22))
        for (he in listOf(false, true)) {
            val (pages, text) = draw("track", c, he, style)
            assertEquals(1, pages.pageCount)
            // Text, not pictures of text: it can be searched and copied, and Hebrew comes out in reading order.
            assertTrue(text, "Café Noga" in text && (if (he) "ליד החלון" else "Window seat") in text)
        }
    }

    @Test fun `a day flows over pages`() {
        val c = certificates.forSession(CertificateKind.DAY_PROGRAM, day(170), "מאפיית הבוקר", LocalDate.of(2026, 12, 22))
        for (he in listOf(false, true)) assertTrue(draw("day", c, he, Styles.all[0].id).first.pageCount in 4..12)
    }

    @Test fun `long titles and letters the font does not have do not break the page`() {
        val c = certificates.forPiece(PieceRequest(Styles.all[900].id, -1, 7200), "Music for the opening of our second shop on the corner of the old market street, spring collection, played twice", null, LocalDate.of(2026, 1, 1), true)
        assertEquals(1, draw("long", c, false, Styles.all[900].id).first.pageCount)
        val d = certificates.forPiece(PieceRequest(Styles.all[10].id, 3, 200), "موسيقى للمحل ☕ (Zoë’s) 花", "محل القهوة", LocalDate.of(2026, 1, 1), true)
        for (he in listOf(false, true)) assertEquals(1, draw("strange", d, he, Styles.all[10].id).first.pageCount)
    }
}
