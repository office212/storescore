package com.storescore.app.widget

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.R
import com.storescore.app.core.LibraryData
import com.storescore.app.core.Settings
import com.storescore.app.playback.Artwork
import com.storescore.app.testing.ENDLESS
import com.storescore.app.testing.day
import com.storescore.app.testing.screenshotDir
import com.storescore.app.testing.week
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PlayingTrack
import com.storescore.engine.play.UpcomingTrack
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.runBlocking
import org.junit.After
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class WidgetTest {
    private val locale = Locale.getDefault()
    @After fun back() = Locale.setDefault(locale)
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val ten = LocalDateTime.of(2026, 12, 22, 10, 20)
    private val plain = LibraryData(settings = Settings(businessType = "CAFE"))
    private val style = Styles.all[0]
    private fun playing(source: SessionSource, block: String?) = EngineState(
        status = EngineStatus.PLAYING, source = source, sourceTitle = L10n("Shop day", "יום בחנות"),
        now = PlayingTrack(PieceRequest(style.id, 1, 200), L10n("Slow Morning on the Terrace", "בוקר איטי על המרפסת"), block, 200_000, 50_000, emptyList(), 1f),
        next = UpcomingTrack(PieceRequest(style.id, 2, 200), L10n("Copper and Rain", "נחושת וגשם"), if (block != null) "Noon" else null, ten.withHour(12).withMinute(0).atZone(zone).toInstant()),
    )

    private val failed = EngineState(status = EngineStatus.ERROR, source = SessionSource.Week(week()), sourceTitle = L10n("Shop day", "יום בחנות"))

    /** The names of everything that can be seen, as a screen reader tells them. */
    private fun names(v: View): List<String> = listOfNotNull(v.contentDescription?.toString()) + if (v is ViewGroup) (0 until v.childCount).flatMap { names(v.getChildAt(it)) } else emptyList()

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun shoot(name: String, size: DpSize, content: @Composable () -> Unit): List<String> = runBlocking {
        val views = GlanceRemoteViews().compose(context, size, content = content).remoteViews
        val d = context.resources.displayMetrics.density
        val w = (size.width.value * d).toInt(); val h = (size.height.value * d).toInt()
        val root = FrameLayout(context); root.layoutDirection = context.resources.configuration.layoutDirection
        root.addView(views.apply(context, root))
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); root.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w + 40, h + 40, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b).apply { drawColor(0xFF6F8F9A.toInt()); translate(20f, 20f) })
        val f = File(screenshotDir, "widget_$name.png"); f.parentFile!!.mkdirs()
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        names(root)
    }

    @Test fun `pictures in all sizes`() {
        for ((tag, q) in listOf("en_light" to "en-notnight-xhdpi", "iw_dark" to "iw-ldrtl-night-xhdpi")) {
            RuntimeEnvironment.setQualifiers(q)
            // Widgets take their direction from the locale of the process that shows them.
            Locale.setDefault(context.resources.configuration.locales[0])
            val art = Artwork { Styles }
            val armed = plain.copy(week = week())
            val states = listOf(
                "playing" to widgetModel(context, playing(SessionSource.Week(week()), "Morning"), armed, ten, zone),
                "idle" to widgetModel(context, EngineState(), armed, ten, zone),
                "other" to widgetModel(context, playing(ENDLESS, null), armed, ten, zone),
                "quick" to widgetModel(context, playing(ENDLESS, null).copy(status = EngineStatus.PAUSED), plain, ten, zone),
                "retry" to widgetModel(context, failed, armed, ten, zone),
            )
            for ((s, m) in states) for ((z, size) in listOf("small" to MusicWidget.SMALL, "medium" to DpSize(330.dp, 110.dp), "large" to DpSize(330.dp, 230.dp)))
                shoot("${s}_${z}_$tag", size) { WidgetBody(context, m, art) }.let { names ->
                    // Between two tries there is nothing to skip, but somebody may want silence.
                    if (s == "retry" && z != "small") { assertTrue("$names", context.getString(R.string.pb_stop) in names); assertFalse("$names", context.getString(R.string.pb_skip) in names) }
                    if (s == "playing" && z != "small") { assertTrue("$names", context.getString(R.string.pb_skip) in names); assertFalse("$names", context.getString(R.string.pb_stop) in names) }
                }
        }
    }

    @Test fun `the model follows the day`() {
        val armed = plain.copy(week = week())
        fun at(h: Int, s: EngineState = EngineState()) = widgetModel(context, s, armed, ten.withHour(h), zone)
        assertTrue(at(10).canStartToday); assertEquals(listOf(true, false, false), at(10).blocks.map { it.now }); assertEquals("08:00", at(10).blocks[0].time)
        assertFalse(at(6).canStartToday); assertEquals("Music starts at 08:00", at(6).line)
        assertEquals("No music right now", at(22).line); assertEquals("Closed now", at(22).short); assertEquals("Opens at 08:00", at(6).short)
        assertFalse(at(10, playing(SessionSource.Week(week()), "Morning")).canStartToday)
        assertTrue("other music plays, the program can still be started", at(10, playing(ENDLESS, null)).canStartToday)
        at(10, failed).let { assertEquals(listOf("Shop day", "Trying to play again", "Trying again"), listOf(it.title, it.line, it.short)); assertFalse(it.playing); assertFalse(it.canStartToday) }
        assertTrue("other music cannot be made, the program can still be started", at(10, failed.copy(source = ENDLESS)).canStartToday)
        assertNull(at(10).next); assertEquals(3, widgetModel(context, EngineState(), plain, ten, zone).quick.size)
    }

    @Test fun `after midnight a bar is still in yesterday's program`() {
        val bar = day(from = "18:00", noon = "22:00", to = "02:00").let { d -> d.copy(blocks = d.blocks.take(2), closesNextDay = true) }
        val m = widgetModel(context, EngineState(), plain.copy(week = week(bar)), ten.withHour(1), zone)
        assertTrue(m.canStartToday); assertEquals("22:00", m.blocks.single { it.now }.time)
    }

    /** Android scales one large picture for the notification, the lock screen and the media controls, so it is looked at large and small. */
    @Test fun `cover art of the notification is a full square in every category`() {
        val art = Artwork { Styles }
        val some = Styles.all.distinctBy { it.category }
        val sheet = Bitmap.createBitmap(4 * 250, ((some.size + 3) / 4) * 250, Bitmap.Config.ARGB_8888); val c = Canvas(sheet)
        for ((i, st) in some.withIndex()) {
            val b = art.bitmap(st.id, 480)
            assertEquals(480, b.width); assertEquals(480, b.height)
            for ((x, y) in listOf(0 to 0, 479 to 0, 0 to 479, 479 to 479)) assertEquals(st.id, 255, b.getPixel(x, y) ushr 24)
            val x = (i % 4) * 250; val y = (i / 4) * 250
            c.drawBitmap(b, null, android.graphics.Rect(x + 5, y + 5, x + 245, y + 245), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
        File(screenshotDir, "notification_art.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
