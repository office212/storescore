package com.storescore.app.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.platform.LocalView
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
import com.storescore.engine.model.Role
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which bars a page shows. The player, the mixer and the editors take the whole height; the first three have their own transport. */
private enum class Chrome { TABS, MINI, NONE }

private fun NavDestination?.chrome(): Chrome = when {
    this == null || hasRoute<Route.Welcome>() || hasRoute<Route.NowPlaying>() || hasRoute<Route.Counter>() -> Chrome.NONE
    hasRoute<Route.Mixer>() || hasRoute<Route.NewPiece>() -> Chrome.NONE
    hasRoute<Route.Playlist>() -> Chrome.MINI
    else -> Chrome.TABS
}

private fun NavDestination?.tab(): Route = when {
    this == null -> Route.Home
    hasRoute<Route.Day>() -> Route.Day
    hasRoute<Route.Library>() -> Route.Library
    hasRoute<Route.Styles>() || hasRoute<Route.Category>() || hasRoute<Route.Style>() || hasRoute<Route.Presets>() || hasRoute<Route.Favorites>() || hasRoute<Route.Instruments>() -> Route.Styles
    else -> Route.Home
}

private val TABS = listOf(Route.Home, Route.Styles, Route.Day, Route.Library)

/** [start] is gone to again whenever [openings] changes. */
@Composable
fun AppRoot(graph: AppGraph, onLanguage: (LanguageChoice) -> Unit, start: Route? = null, openings: Int = 0) {
    val settings by graph.library.data.collectAsStateWithLifecycle()
    // Kept for the life of the task: the answer changes a second after the first tap, but the start of the graph must not.
    val welcome = rememberSaveable { start == null && graph.library.data.value.settings.businessType == null }
    val mode = when (settings.settings.theme) { ThemeChoice.SYSTEM -> ThemeMode.System; ThemeChoice.LIGHT -> ThemeMode.Light; ThemeChoice.DARK -> ThemeMode.Dark }
    CompositionLocalProvider(LocalGraph provides graph) {
        StoreScoreTheme(mode) { Shell(graph, if (welcome) Route.Welcome else Route.Home, start, openings, onLanguage) }
    }
}

@Composable
private fun Shell(graph: AppGraph, first: Route, open: Route?, openings: Int, onLanguage: (LanguageChoice) -> Unit) {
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
    LaunchedEffect(open, openings) { if (open != null && open != Route.Home) { controller.currentBackStackEntry; nav.go(open) } }

    val entry by controller.currentBackStackEntryAsState()
    val at = entry?.destination
    val chrome = at.chrome(); val wide = windowDp().width >= 600.dp
    val items = listOf(NavItem("0", str(R.string.tab_home), StoreIcons.Home), NavItem("1", str(R.string.tab_styles), StoreIcons.Library), NavItem("2", str(R.string.tab_day), StoreIcons.Calendar), NavItem("3", str(R.string.tab_library), StoreIcons.Playlist))
    val tab = TABS.indexOf(at.tab()).toString()
    val onTab = { id: String ->
        val route = TABS[id.toInt()]
        // Tapping the tab one is in returns to its first page.
        if (id == tab) { if (!controller.popBackStack(route, false)) nav.go(route) } else nav.go(route)
    }

    CompositionLocalProvider(LocalNav provides nav) {
        CounterByItself(at?.hasRoute<Route.Counter>() == true || chrome == Chrome.NONE && at?.hasRoute<Route.NowPlaying>() != true, { nav.go(Route.Counter) }) {
            Row(Modifier.fillMaxSize().background(StoreTheme.colors.background)) {
                if (wide && chrome == Chrome.TABS) Column(Modifier.fillMaxHeight().background(StoreTheme.colors.surface).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)).verticalScroll(rememberScrollState())) {
                    StoreNavRail(items, tab, onTab, Modifier.height(IntrinsicSize.Min))
                }
                val own = chrome == Chrome.NONE && at?.hasRoute<Route.Mixer>() != true && at?.hasRoute<Route.NewPiece>() != true
                Column(Modifier.weight(1f).fillMaxHeight().then(if (own) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(if (wide && chrome == Chrome.TABS) WindowInsetsSides.End else WindowInsetsSides.Horizontal)).imePadding())) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Pages(controller, first, onLanguage)
                        StoreSnackbarHost(snack, Modifier.align(Alignment.BottomCenter).then(if (chrome == Chrome.NONE) Modifier.navigationBarsPadding() else Modifier))
                    }
                    if (chrome != Chrome.NONE) {
                        if (at?.hasRoute<Route.Home>() != true) Mini(Modifier.padding(horizontal = Space.sm).padding(bottom = Space.sm))
                        if (chrome == Chrome.TABS && !wide) StoreNavBar(items, tab, onTab) else Spacer(Modifier.navigationBarsPadding())
                    }
                }
            }
        }
        export?.let { target -> ExportSheet(target) { export = null } }
        val ready = str(R.string.export_done); val show = str(R.string.show)
        val state by graph.exporter.state.collectAsStateWithLifecycle()
        LaunchedEffect(state is ExportState.Done) { (state as? ExportState.Done)?.let { d -> if (export == null) nav.say(ready, show) { export = d.target } } }
    }
}

@Composable
private fun Pages(controller: androidx.navigation.NavHostController, first: Route, onLanguage: (LanguageChoice) -> Unit) {
    val still = LocalReducedMotion.current
    val enter: () -> EnterTransition = { if (still) EnterTransition.None else fadeIn(tween(Motion.STANDARD, easing = Motion.Settle)) }
    val exit: () -> ExitTransition = { if (still) ExitTransition.None else fadeOut(tween(Motion.QUICK, easing = Motion.Leave)) }
    NavHost(controller, first, Modifier.fillMaxSize(), enterTransition = { enter() }, exitTransition = { exit() }, popEnterTransition = { enter() }, popExitTransition = { exit() }) {
        composable<Route.Welcome> { WelcomeScreen(onLanguage) }
        composable<Route.Home> { HomeScreen() }
        composable<Route.Styles> { StylesScreen() }
        composable<Route.Day> { DayScreen() }
        composable<Route.Library> { LibraryScreen() }
        composable<Route.Category> { CategoryScreen(it.toRoute<Route.Category>().name) }
        composable<Route.Style> { StyleScreen(it.toRoute<Route.Style>().id) }
        composable<Route.Presets> { PresetsScreen() }
        composable<Route.Favorites> { FavoritesScreen() }
        composable<Route.Instruments> { InstrumentsScreen(it.toRoute<Route.Instruments>().role?.let(Role::valueOf)) }
        composable<Route.NowPlaying> { NowPlayingScreen() }
        composable<Route.Mixer> { MixerScreen() }
        composable<Route.Counter> { CounterScreen() }
        composable<Route.NewPiece> { NewPieceScreen(it.toRoute<Route.NewPiece>().styleId) }
        composable<Route.Playlist> { PlaylistScreen(it.toRoute<Route.Playlist>().id) }
        composable<Route.Settings> { SettingsScreen(onLanguage) }
        composable<Route.Business> { BusinessScreen() }
        composable<Route.Reliability> { ReliabilityScreen() }
        composable<Route.Certificates> { CertificatesScreen() }
        composable<Route.About> { AboutScreen() }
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
    val view = LocalView.current
    if (on) {
        DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
        LaunchedEffect(touches) { delay(60_000); open() }
    }
    Box(if (on) Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); touches++ } } else Modifier) { content() }
}
