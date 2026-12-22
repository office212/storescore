package com.storescore.app.export

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.testing.screenshotDir
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.session.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.Config(application = Application::class)
class CertificatePagesTest {
    private val names = object : MusicNames {
        override fun style(styleId: String) = Styles.get(styleId).name
        override fun title(request: PieceRequest): L10n { val i = Math.floorMod(request.seed, 5L).toInt(); return listOf(L10n("Lanterns over the harbour", "פנסים מעל הנמל"), L10n("Slow morning", "בוקר איטי"), L10n("The long way home", "הדרך הארוכה הביתה"), L10n("Copper and rain", "נחושת וגשם"), L10n("Window seat", "ליד החלון"))[i] }
        override fun instruments(request: PieceRequest) = listOf(L10n("Oud", "עוד"), L10n("Qanun", "קאנון"), L10n("Ney", "ניי"), L10n("Darbuka", "דרבוקה"), L10n("Upright bass", "קונטרבס"))
    }
    private val certificates = Certificates(names, com.storescore.app.BuildConfig.VERSION_NAME)

    private fun day(tracks: Int): TimedSession {
        val sec = 260L * 44100; val fade = 6L * 44100
        val list = List(tracks) { i -> TimedTrack(PlannedTrack(PieceRequest(Styles.all[(i * 37) % Styles.all.size].id, Rng.derive(5, i.toLong()), 260), i.toLong(), i * (sec - fade), sec), null) }
        return TimedSession("יום ראשון במאפייה", list, list.last().track.endFrame)
    }

    private fun draw(name: String, content: CertificateContent, hebrew: Boolean, styleId: String): CertificatePages {
        val pages = CertificateDesign.pages(ApplicationProvider.getApplicationContext(), content, hebrew, CoverKey(Styles.get(styleId).category, styleId))
        for (i in 0 until minOf(pages.pageCount, 3)) {
            val b = Bitmap.createBitmap(1190, 1684, Bitmap.Config.ARGB_8888)
            pages.draw(Canvas(b).apply { scale(2f, 2f) }, i)
            val f = File(screenshotDir, "certificate_${name}_${if (hebrew) "iw" else "en"}_${i + 1}.png"); f.parentFile!!.mkdirs()
            f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return pages
    }

    @Test fun `one track fits one page in both languages`() {
        val style = Styles.all.first { it.category == com.storescore.engine.model.StyleCategory.MIDDLE_EASTERN }.id
        val c = certificates.forPiece(PieceRequest(style, 123456789, 240), null, "Café Noga", LocalDate.of(2026, 12, 22))
        for (he in listOf(false, true)) assertEquals(1, draw("track", c, he, style).pageCount)
    }

    @Test fun `a day flows over pages`() {
        val c = certificates.forSession(CertificateKind.DAY_PROGRAM, day(170), "מאפיית הבוקר", LocalDate.of(2026, 12, 22))
        for (he in listOf(false, true)) assertTrue(draw("day", c, he, Styles.all[0].id).pageCount in 4..12)
    }

    @Test fun `a very long title and no business name do not break the page`() {
        val c = certificates.forPiece(PieceRequest(Styles.all[900].id, -1, 7200), "Music for the opening of our second shop on the corner of the old market street, spring collection, played twice", null, LocalDate.of(2026, 1, 1), true)
        assertEquals(1, draw("long", c, false, Styles.all[900].id).pageCount)
    }
}
