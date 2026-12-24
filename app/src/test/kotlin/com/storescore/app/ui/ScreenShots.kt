package com.storescore.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.core.*
import com.storescore.app.testing.*
import com.storescore.app.ui.components.SheetPanel
import com.storescore.app.ui.nav.*
import com.storescore.app.ui.screens.*
import com.storescore.app.ui.screens.TuningPanel
import com.storescore.app.ui.theme.ThemeMode
import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The design gate: every page inside the real shell. */
@RunWith(AndroidJUnit4::class)
class ScreenShots {
    @Before fun catalog() = Catalog.warmUp()

    private val normal = Matrix(Lang.entries.flatMap { l -> listOf(ThemeMode.Light, ThemeMode.Dark).map { t -> Triple(l, t, Shot.Normal) } })
    private val large = normal

    @Composable private fun Around(graph: AppGraph, content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalClock provides SHOP_CLOCK, LocalInstruments provides FakeBank, LocalGraph provides graph, content = content)

    /** [make] is told whether the picture is Hebrew, because names the owner typed are data. */
    private fun page(name: String, route: Route?, matrix: Matrix = normal, fontScale: Float = 1f, act: SemanticsNodeInteractionsProvider.() -> Unit = {}, make: (Boolean) -> FakeGraph = { Shop.graph(it) }) =
        capture(name, matrix, fontScale = fontScale, act = act) {
            val he = isHebrew(); val graph = remember { make(he).graph }
            Around(graph) { AppRoot(graph, {}, route) }
        }

    private fun sheet(name: String, title: @Composable () -> String, graph: (Boolean) -> FakeGraph = { Shop.graph(it) }, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
        capture(name, normal) {
            val he = isHebrew(); val g = remember { graph(he).graph }
            Around(g) { CompositionLocalProvider(LocalNav provides NoNav) { Column { SheetPanel(title(), {}, content) } } }
        }

    private object NoNav : Nav {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun welcomeDone() = Unit
        override fun export(target: ExportTarget) = Unit
        override fun say(text: String, action: String?, onAction: () -> Unit) = Unit
    }

    private val fresh get() = FakeLibrary(LibraryData(settings = Settings(theme = ThemeChoice.SYSTEM)))

    /** The recipe the owner named: oud, qanun and darbuka in a Middle Eastern style. */
    private fun takht(he: Boolean, playing: Boolean = true) = Shop.graph(he).also { g ->
        g.graph.studio.open(MusicRecipe("cairo-cafe", listOf(Core.OUD, Core.QANUN, Core.KIT_DARBUKA)))
        val p = g.graph.studio.state.value.feed!!.at(0)
        if (playing) g.player.state.value = PlayerState(PlayerStatus.PLAYING, sourceTitle = p.title, now = NowPlaying(p.request, p.title, p.request.styleId, null, 210_000, 74_000, p.instruments.toList(), 1f))
    }

    // All three sizes
    @Test fun create() = page("create", Route.Create, Matrix.Full) { takht(it) }
    @Test fun createCafe() = page("create-cafe", Route.Create) { he -> Shop.graph(he).also { it.graph.studio.open(MusicRecipe("bossa-cafe", listOf(Core.GRAND_PIANO, Core.VIOLIN, Core.CELLO, Core.UPRIGHT_BASS))) } }
    @Test fun band() = page("band", Route.Band, Matrix.Full) { takht(it, false) }
    @Test fun bandStyle() = page("band-style", Route.BandStyle) { takht(it, false) }
    @Test fun home() = page("home", Route.Home, Matrix.Full)
    @Test fun homeBelow() = page("home-below", Route.Home, act = { onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp(bottom * 0.9f, bottom * 0.2f, 1000) } })
    @Test fun details() = page("create-details", Route.Create, act = { onAllNodes(hasText("No. 1") or hasText("מס׳ 1")).onFirst().performClick() }) { takht(it) }
    @Test fun sound() = page("instruments-sound", Route.Instruments(), act = { onAllNodes(hasClickAction() and (hasText("Grand piano", ignoreCase = true) or hasText("פסנתר כנף"))).onFirst().performTouchInput { longClick() } })
    @Test fun tuning() = sheet("sheet-tuning", { str(com.storescore.app.R.string.studio_tune) }, { takht(it) }) { TuningPanel(MusicRecipe("cairo-cafe", listOf(Core.OUD))) {} }
    @Test fun styles() = page("styles", Route.Styles, Matrix.Full)
    @Test fun nowPlaying() = page("now", Route.NowPlaying, Matrix.Full)
    @Test fun day() = page("day", Route.Day, Matrix.Full)
    @Test fun mixer() = page("mixer", Route.Mixer, Matrix.Full)
    @Test fun counter() = page("counter", Route.Counter, Matrix.Full)

    @Test fun welcome() = page("welcome", null, Matrix.Full) { FakeGraph(fresh) }
    @Test fun homeFirstDay() = page("home-first", Route.Home) {
        FakeGraph(FakeLibrary(LibraryData(settings = Settings(theme = ThemeChoice.SYSTEM, businessType = "JUDAICA"))), FakePlayer(), health = FakeHealth(DeviceHealth(false, false, true, "samsung", 0)))
    }
    @Test fun dayFirst() = page("day-first", Route.Day) { Shop.graph(it, Shop.playingPreset(), program = false) }
    @Test fun category() = page("category", Route.Category("MIDDLE_EASTERN"))
    @Test fun style() = page("style", Route.Style("dinner-jazz"))
    @Test fun presets() = page("presets", Route.Presets)
    @Test fun favorites() = page("favorites", Route.Favorites)
    @Test fun instruments() = page("instruments", Route.Instruments())
    @Test fun instrumentPicker() = page("instrument-picker", Route.Instruments("LEAD"))
    @Test fun newPiece() = page("new-piece", Route.NewPiece("grand-lobby"))
    @Test fun library() = page("library", Route.Library)
    @Test fun playlist() = page("playlist", Route.Playlist("p1"))
    @Test fun settings() = page("settings", Route.Settings)
    @Test fun business() = page("business", Route.Business)
    @Test fun certificates() = page("certificates", Route.Certificates)
    @Test fun about() = page("about", Route.About)
    @Test fun reliability() = page("reliability", Route.Reliability) { he ->
        Shop.graph(he).let { FakeGraph(it.library, it.player, it.exporter, FakeHealth(DeviceHealth(false, true, true, "xiaomi", 3))) }
    }
    @Test fun nowLong() = page("now-long", Route.NowPlaying) { he ->
        Shop.graph(he, PlayerState(PlayerStatus.PLAYING, SessionSource.OfPlaylist(Shop.playlist(he)), L10n("Piano for dessert", "פסנתר לקינוח"), Shop.now("grand-lobby", seconds = 3600, at = 312, composed = 0.38f), endsAt = at(11, 19)))
    }
    @Test fun nowClosed() = page("now-closed", Route.NowPlaying) { Shop.graph(it, PlayerState(PlayerStatus.WAITING, SessionSource.Week(Shop.week(it)), L10n("Day program", "תוכנית יומית"), nextOpening = at(7))) }

    @Test fun export() = sheet("sheet-export", { str(com.storescore.app.R.string.save_file) }) { ExportPanel(ExportTarget.Piece(PieceRequest("dinner-jazz", 77, 263), if (isHebrew()) "אור איטי" else "Slow Light")) {} }
    @Test fun exportDone() = sheet("sheet-export-done", { str(com.storescore.app.R.string.save_file) }, { he ->
        val t = ExportTarget.Piece(PieceRequest("dinner-jazz", 77, 263), "Slow Light")
        Shop.graph(he).let { FakeGraph(it.library, it.player, FakeExporter(ExportState.Done(t, listOf(ExportedFile("Slow Light.mp3", "", "audio/mpeg"), ExportedFile("Slow Light - certificate.pdf", "", "application/pdf"))))) }
    }) { ExportPanel(ExportTarget.Piece(PieceRequest("dinner-jazz", 77, 263), "Slow Light")) {} }
    @Test fun filters() = sheet("sheet-filters", { str(com.storescore.app.R.string.filters) }) { FilterPanel(remember { StyleQuery(filters = com.storescore.engine.catalog.StyleFilters(moods = setOf(com.storescore.engine.catalog.Mood.CALM))) }) {} }
    @Test fun block() = sheet("sheet-block", { str(com.storescore.app.R.string.block) }) { val d = Shop.week().days.values.first(); BlockEditor(d.blocks[1], d, {}, {}, {}) }
    @Test fun picker() = capture("picker", normal) { val g = remember { Shop.graph().graph }; Around(g) { CompositionLocalProvider(LocalNav provides NoNav) { Column { Column(Modifier.weight(1f)) { PickerPanel(str(com.storescore.app.R.string.add_music), PickKind.entries.toSet(), {}, {}) }; PickedBar(runtimeText(Shop.playlist()), {}) } } } }

    @Test fun closing() = sheet("sheet-closing", { str(com.storescore.app.R.string.closing_music) }) { ClosingPanel(Shop.week(isHebrew()).days.values.first(), {}, {}) }
    @Test fun templates() = sheet("sheet-templates", { str(com.storescore.app.R.string.day_templates) }) { TemplateChooser(Shop.week(), com.storescore.app.ui.screens.Target.Weekday(java.time.DayOfWeek.TUESDAY)) {} }
    @Test fun exportRunning() = sheet("sheet-export-running", { str(com.storescore.app.R.string.save_file) }, { he ->
        Shop.graph(he).let { FakeGraph(it.library, it.player, FakeExporter(ExportState.Running(ExportTarget.Piece(PieceRequest("dinner-jazz", 77, 263), if (he) "אור איטי" else "Slow Light"), 0.42f))) }
    }) { ExportPanel(ExportTarget.Piece(PieceRequest("dinner-jazz", 77, 263), "Slow Light")) {} }
    @Test fun homeStopped() = page("home-stopped", Route.Home) { Shop.graph(it, PlayerState(sourceTitle = L10n("Morning Cafe", "קפה של בוקר"), offerContinue = true)) }
    /** Music that could not be made: nothing is known of a piece, neither of this one nor of the next. */
    @Test fun stuck() {
        for ((name, route) in listOf("now" to Route.NowPlaying, "home" to Route.Home, "counter" to Route.Counter, "create" to Route.Create)) {
            val make = { he: Boolean -> Shop.graph(he, Shop.playingPreset().copy(status = PlayerStatus.ERROR, now = null, next = null)) }
            page("$name-error", route, make = make); page("large-$name-error", route, large, 2f, make = make)
            page("wide-$name-error", route, Matrix(normal.shots.map { (l, t, _) -> Triple(l, t, Shot.Landscape) }), make = make)
        }
    }
    /** The dot in somebody's hand. */
    @Test fun nowDrag() = page("now-drag", Route.NowPlaying, act = {
        onNode(hasContentDescription("Position in track") or hasContentDescription("מיקום בקטע")).performTouchInput {
            for (x in listOf(.36f, .5f, .7f)) androidx.compose.ui.geometry.Offset(width * x, height * .3f).let { if (x == .36f) down(it) else moveTo(it) }
        }
    })
    @Test fun notifications() = page("now-offer", Route.NowPlaying) { he -> Shop.graph(he, Shop.playingPreset()).let { FakeGraph(it.library, it.player, it.exporter, FakeHealth(DeviceHealth(true, true, false, null, 0))) } }
    @Test fun special() = page("counter-closed", Route.Counter) { Shop.graph(it, PlayerState(PlayerStatus.WAITING, SessionSource.Week(Shop.week(it)), L10n("Day program", "תוכנית יומית"), nextOpening = at(7))) }
    @Test fun mixerEmpty() = page("mixer-empty", Route.Mixer) { Shop.graph(it, PlayerState()) }
    @Test fun favoritesEmpty() = page("favorites-empty", Route.Favorites) { FakeGraph(fresh) }

    @Test fun largeText() {
        for ((name, route) in listOf("home" to Route.Home, "styles" to Route.Styles, "now" to Route.NowPlaying, "day" to Route.Day, "mixer" to Route.Mixer, "counter" to Route.Counter, "new-piece" to Route.NewPiece("grand-lobby"), "playlist" to Route.Playlist("p1"), "settings" to Route.Settings, "library" to Route.Library, "create" to Route.Create, "band" to Route.Band))
            page("large-$name", route, large, 2f)
        page("large-welcome", null, large, 2f) { FakeGraph(fresh) }
    }

    @Test fun landscape() {
        for ((name, route) in listOf("home" to Route.Home, "now" to Route.NowPlaying, "day" to Route.Day, "mixer" to Route.Mixer, "counter" to Route.Counter, "styles" to Route.Styles, "create" to Route.Create, "band" to Route.Band, "settings" to Route.Settings))
            page("wide-$name", route, Matrix(normal.shots.map { (l, t, _) -> Triple(l, t, Shot.Landscape) }))
    }
}
