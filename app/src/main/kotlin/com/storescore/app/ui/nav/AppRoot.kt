package com.storescore.app.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.storescore.app.R
import com.storescore.app.core.*
import com.storescore.app.ui.components.*
import com.storescore.app.ui.screens.*
import com.storescore.app.ui.theme.*
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.Role
import com.storescore.engine.session.WeekProgram
import com.storescore.engine.share.Link
import com.storescore.engine.share.Reading
import com.storescore.engine.share.Shared
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which bars a page shows. The player, the mixer and the editors take the whole height; the first three have their own transport. */
private enum class Chrome { TABS, MINI, NONE }

private fun NavDestination?.chrome(): Chrome = when {
    this == null || hasRoute<Route.Welcome>() || hasRoute<Route.NowPlaying>() || hasRoute<Route.Counter>() -> Chrome.NONE
    hasRoute<Route.Mixer>() || hasRoute<Route.NewPiece>() || hasRoute<Route.Band>() || hasRoute<Route.BandStyle>() -> Chrome.NONE
    hasRoute<Route.Playlist>() -> Chrome.MINI
    else -> Chrome.TABS
}

private fun NavDestination?.tab(): Route = when {
    this == null -> Route.Home
    hasRoute<Route.Create>() -> Route.Create
    hasRoute<Route.Day>() -> Route.Day
    hasRoute<Route.Library>() -> Route.Library
    hasRoute<Route.Styles>() || hasRoute<Route.Category>() || hasRoute<Route.Style>() || hasRoute<Route.Presets>() || hasRoute<Route.Favorites>() || hasRoute<Route.Instruments>() -> Route.Styles
    else -> Route.Home
}

/** Pages whose light fills the whole window. They keep clear of the bars themselves. */
private fun NavDestination?.full(): Boolean = this == null || hasRoute<Route.Welcome>() || hasRoute<Route.Home>() || hasRoute<Route.Create>() || hasRoute<Route.NowPlaying>() || hasRoute<Route.Counter>()

/** Where the words of a link go in a sentence that is written before they are known. */
private const val SLOT = "\u0001"

private val TABS: List<Route> = listOf(Route.Home, Route.Create, Route.Styles, Route.Day, Route.Library)

/** [start] is gone to again whenever [openings] changes. What a [link] holds is shown once; then [onLink] is called. */
@Composable
fun AppRoot(graph: AppGraph, onLanguage: (LanguageChoice) -> Unit, start: Route? = null, openings: Int = 0, link: String? = null, onLink: () -> Unit = {}) {
    val settings by graph.library.data.collectAsStateWithLifecycle()
    // Kept for the life of the task: the answer changes a second after the first tap, but the start of the graph must not.
    val welcome = rememberSaveable { start == null && link == null && graph.library.data.value.settings.businessType == null }
    val mode = when (settings.settings.theme) { ThemeChoice.SYSTEM -> ThemeMode.System; ThemeChoice.LIGHT -> ThemeMode.Light; ThemeChoice.DARK -> ThemeMode.Dark }
    CompositionLocalProvider(LocalGraph provides graph) {
        // The whole app stands in the light of the music that plays; in silence, in that of the shop's own genre.
        val sounding by player { it.now?.styleId }
        val ready = catalogReady()
        val light = (if (ready) sounding?.let { Styles.find(it)?.category } else null) ?: settings.settings.type?.picture?.category ?: HouseLight
        StoreScoreTheme(mode, light = light) { Shell(graph, if (welcome) Route.Welcome else Route.Home, start, openings, link, onLink, onLanguage) }
    }
}

@Composable
private fun Shell(graph: AppGraph, first: Route, open: Route?, openings: Int, link: String?, onLink: () -> Unit, onLanguage: (LanguageChoice) -> Unit) {
    val controller = rememberNavController()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var export by remember { mutableStateOf<ExportTarget?>(null) }
    val nav = remember(controller) {
        object : Nav {
            private var message: Job? = null
            override fun go(route: Route) {
                if (route in TABS) controller.navigate(route) { popUpTo<Route.Home> { saveState = true }; launchSingleTop = true; restoreState = true }
                else controller.navigate(route) { launchSingleTop = true }
            }
            override fun back() { if (controller.previousBackStackEntry != null) controller.popBackStack() }
            override fun welcomeDone() {
                controller.navigate(Route.Home) { popUpTo<Route.Welcome> { inclusive = true } }
                controller.navigate(Route.NowPlaying)
            }
            override fun export(target: ExportTarget) { if (graph.exporter.state.value !is ExportState.Running) graph.exporter.dismiss(); export = target }
            override fun say(text: String, action: String?, onAction: () -> Unit) {
                // The newest message matters; an older one gives way instead of queueing.
                message?.cancel()
                message = scope.launch { if (snack.showSnackbar(text, action, duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onAction() }
            }
        }
    }
    com.storescore.app.platform.BackKey(nav::back)
    LaunchedEffect(open, openings) { if (open != null && open != Route.Home) { controller.currentBackStackEntryFlow.first(); nav.go(open) } }
    var offered by remember { mutableStateOf<WeekProgram?>(null) }
    val missedText = str(R.string.link_missed, SLOT)
    val missed = { words: String -> missedText.replace(SLOT, words) }
    // The catalog is needed to read it, and on a weak phone that is still being built.
    val held by produceState<Reading?>(null, link) { value = link?.let { withContext(Dispatchers.Default) { Link.read(it) } } }
    LaunchedEffect(held) {
        val read = held ?: return@LaunchedEffect
        controller.currentBackStackEntryFlow.first()
        when (val s = read.shared) {
            is Shared.Music -> { graph.studio.open(s); nav.go(Route.Create) }
            is Shared.Days -> { nav.go(Route.Day); offered = s.week }
            null -> nav.go(Route.Create)
        }
        if (read.missed.isNotEmpty()) nav.say(missed(read.missed.joinToString(", ").take(60)))
        onLink()
    }

    val entry by controller.currentBackStackEntryAsState()
    val at = entry?.destination
    val chrome = at.chrome(); val wide = windowDp().width >= 600.dp
    val items = listOf(
        NavItem("0", str(R.string.tab_home), StoreIcons.Home), NavItem("1", str(R.string.tab_create), StoreIcons.Create), NavItem("2", str(R.string.tab_styles), StoreIcons.Window),
        NavItem("3", str(R.string.tab_day), StoreIcons.Clock), NavItem("4", str(R.string.tab_library), StoreIcons.Library),
    )
    // Music that got stuck comes back by itself, so every page says it and offers silence instead. These do that in their own way.
    val says = at == null || at.hasRoute<Route.Welcome>() || at.hasRoute<Route.Home>() || at.hasRoute<Route.NowPlaying>() || at.hasRoute<Route.Counter>()
    val stuck by player { it.status == PlayerStatus.ERROR }
    // On a phone that lies on its side Create fills only its first half, and a bar below would hide its play button. There the message takes the other half.
    val beside = at?.hasRoute<Route.Create>() == true && windowDp().height < 480.dp
    val tab = TABS.indexOf(at.tab()).toString()
    val onTab = { id: String ->
        val route = TABS[id.toInt()]
        // Tapping the tab one is in returns to its first page.
        if (id == tab) { if (!controller.popBackStack(route, false)) nav.go(route) } else nav.go(route)
    }

    CompositionLocalProvider(LocalNav provides nav) {
        CounterByItself(at?.hasRoute<Route.Counter>() == true || chrome == Chrome.NONE && at?.hasRoute<Route.NowPlaying>() != true, { nav.go(Route.Counter) }) {
            Row(Modifier.fillMaxSize().background(StoreTheme.colors.background)) {
                val rail = wide && chrome == Chrome.TABS
                if (rail) Column(Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)).verticalScroll(rememberScrollState())) {
                    StoreNavRail(items, tab, onTab, Modifier.height(IntrinsicSize.Min))
                }
                val sides = WindowInsets.safeDrawing.only(if (rail) WindowInsetsSides.End else WindowInsetsSides.Horizontal)
                WithBars(Modifier.weight(1f).fillMaxHeight().then(if (at.full()) Modifier else Modifier.windowInsetsPadding(sides).imePadding()), bars = {
                    if (stuck && !says && beside) Stuck(Modifier.align(Alignment.End).fillMaxWidth(0.5f).windowInsetsPadding(sides).padding(Space.sm))
                    StoreSnackbarHost(snack, Modifier.align(Alignment.CenterHorizontally).then(if (chrome == Chrome.NONE) Modifier.navigationBarsPadding() else Modifier))
                }, covering = {
                    if (chrome != Chrome.NONE || stuck && !says) Column(if (at.full()) Modifier.windowInsetsPadding(sides) else Modifier) {
                        val low = Modifier.padding(horizontal = Space.sm).padding(bottom = Space.xs)
                        if (stuck && !says && !beside) Stuck(low)
                        else if (chrome != Chrome.NONE && at?.hasRoute<Route.Home>() != true && at?.hasRoute<Route.Create>() != true) Mini(low)
                        if (chrome == Chrome.TABS && !wide) StoreNavBar(items, tab, onTab) else Spacer(Modifier.navigationBarsPadding())
                    }
                }) { Pages(controller, first, onLanguage) }
            }
        }
        export?.let { target -> ExportSheet(target) { export = null } }
        offered?.let { w -> OfferedWeek(w) { offered = null } }
        val ready = str(R.string.export_done); val show = str(R.string.show)
        val state by graph.exporter.state.collectAsStateWithLifecycle()
        LaunchedEffect(state is ExportState.Done) { (state as? ExportState.Done)?.let { d -> if (export == null) nav.say(ready, show) { export = d.target } } }
    }
}

@Composable
private fun Stuck(modifier: Modifier) = Banner(str(R.string.player_error), modifier, BannerKind.Warning, action = str(R.string.player_error_stop), onAction = LocalGraph.current.player::stop)

/** The page, the bars over its lower edge, and messages above them. The page learns how much is covered before it is laid out, so nothing jumps. */
@Composable
private fun WithBars(modifier: Modifier, bars: @Composable ColumnScope.() -> Unit, covering: @Composable () -> Unit, page: @Composable () -> Unit) {
    var covered by remember { mutableStateOf(0.dp) }
    SubcomposeLayout(modifier) { c ->
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val low = subcompose("bars", covering).map { it.measure(loose) }
        val space = (low.maxOfOrNull { it.height } ?: 0)
        covered = space.toDp()
        val full = subcompose("page") { CompositionLocalProvider(LocalBarSpace provides covered, content = page) }.map { it.measure(c) }
        val above = subcompose("messages") { Column(Modifier.fillMaxWidth(), content = bars) }.map { it.measure(loose) }
        layout(c.maxWidth, c.maxHeight) {
            full.forEach { it.place(0, 0) }
            low.forEach { it.place(0, c.maxHeight - space) }
            above.forEach { it.place(0, c.maxHeight - space - it.height) }
        }
    }
}

/** An ordinary page: on the wall, and clear of the bars. */
@Composable
private fun Seat(page: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(StoreTheme.colors.background).padding(bottom = LocalBarSpace.current)) { page() }

@Composable
private fun Pages(controller: androidx.navigation.NavHostController, first: Route, onLanguage: (LanguageChoice) -> Unit) {
    val still = LocalReducedMotion.current
    val enter: () -> EnterTransition = { if (still) EnterTransition.None else fadeIn(tween(Motion.STANDARD, easing = Motion.Settle)) }
    val exit: () -> ExitTransition = { if (still) ExitTransition.None else fadeOut(tween(Motion.QUICK, easing = Motion.Leave)) }
    NavHost(controller, first, Modifier.fillMaxSize(), enterTransition = { enter() }, exitTransition = { exit() }, popEnterTransition = { enter() }, popExitTransition = { exit() }) {
        composable<Route.Welcome> { WelcomeScreen(onLanguage) }
        composable<Route.Home> { HomeScreen() }
        composable<Route.Create> { CreateScreen() }
        composable<Route.Band> { Seat { BandScreen() } }
        composable<Route.BandStyle> { Seat { BandStyleScreen() } }
        composable<Route.Styles> { Seat { StylesScreen() } }
        composable<Route.Day> { Seat { DayScreen() } }
        composable<Route.Library> { Seat { LibraryScreen() } }
        composable<Route.Category> { entry -> Seat { CategoryScreen(entry.toRoute<Route.Category>().name) } }
        composable<Route.Style> { entry -> Seat { StyleScreen(entry.toRoute<Route.Style>().id) } }
        composable<Route.Presets> { Seat { PresetsScreen() } }
        composable<Route.Favorites> { Seat { FavoritesScreen() } }
        composable<Route.Instruments> { entry -> Seat { InstrumentsScreen(entry.toRoute<Route.Instruments>().role?.let(Role::valueOf)) } }
        composable<Route.NowPlaying> { NowPlayingScreen() }
        composable<Route.Mixer> { Seat { MixerScreen() } }
        composable<Route.Counter> { CounterScreen() }
        composable<Route.NewPiece> { entry -> Seat { NewPieceScreen(entry.toRoute<Route.NewPiece>().styleId) } }
        composable<Route.Playlist> { entry -> Seat { PlaylistScreen(entry.toRoute<Route.Playlist>().id) } }
        composable<Route.Settings> { Seat { SettingsScreen(onLanguage) } }
        composable<Route.Business> { Seat { BusinessScreen() } }
        composable<Route.Reliability> { Seat { ReliabilityScreen() } }
        composable<Route.Certificates> { Seat { CertificatesScreen() } }
        composable<Route.About> { Seat { AboutScreen() } }
    }
}

@Composable
private fun Mini(modifier: Modifier) {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val s by player { it.copy(now = it.now?.copy(positionMs = 0, composed = 0f), audition = null) }
    val at = player { p -> p.now?.let { if (it.durationMs > 0) it.positionMs.toFloat() / it.durationMs else 0f } ?: 0f }
    val now = s.now ?: return
    if (!catalogReady()) return
    MiniPlayer(styleCover(now.styleId), now.title.text(), now.blockName ?: endText(s), s.status.button, { at.value }, graph::togglePlay, graph.player::next, { nav.go(Route.NowPlaying) }, modifier)
}

/** If the owner wants it, a phone left alone while music plays turns into the counter screen before Android switches it off. */
@Composable
private fun CounterByItself(busy: Boolean, open: () -> Unit, content: @Composable () -> Unit) {
    val auto by library { it.settings.counterModeAuto }
    val playing by player { it.status == PlayerStatus.PLAYING }
    var touches by remember { mutableIntStateOf(0) }
    val on = auto && playing && !busy
    if (on) {
        com.storescore.app.platform.KeepScreenOn()
        LaunchedEffect(touches) { delay(60_000); open() }
    }
    Box(if (on) Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); touches++ } } else Modifier) { content() }
}
