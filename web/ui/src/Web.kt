@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.storescore.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import com.storescore.app.assistant.offerTools
import com.storescore.app.core.AppGraph
import com.storescore.app.core.DeviceHealth
import com.storescore.app.core.Health
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.PlayerStatus
import com.storescore.app.core.RealStudio
import com.storescore.app.core.Tunes
import com.storescore.app.data.StoredSession
import com.storescore.app.data.WebLibrary
import com.storescore.app.di.CatalogPresets
import com.storescore.app.export.Helper
import com.storescore.app.export.locale
import com.storescore.app.platform.Back
import com.storescore.app.platform.Counter
import com.storescore.app.platform.LocalUiLocale
import com.storescore.app.platform.Readable
import com.storescore.app.platform.ReaderWords
import com.storescore.app.platform.Words
import com.storescore.app.platform.isHebrew
import com.storescore.app.platform.somethingOpen
import com.storescore.app.platform.startReader
import com.storescore.app.playback.WebPlayer
import com.storescore.app.ui.components.Banner
import com.storescore.app.ui.components.BannerKind
import com.storescore.app.ui.components.StoreIcons
import com.storescore.app.ui.nav.AppRoot
import com.storescore.app.ui.nav.Instruments
import com.storescore.app.ui.screens.setting
import com.storescore.app.ui.screens.togglePlay
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreScoreTheme
import com.storescore.app.ui.visual.Graphics
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.SessionEngine
import com.storescore.engine.session.SessionCodec
import com.storescore.engine.share.Link
import com.storescore.engine.share.Shared
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.synth.SynthRendererFactory
import com.storescore.web.js.memory
import com.storescore.web.js.steady
import com.storescore.web.js.warn
import com.storescore.web.wake
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Builds and owns everything that lives as long as the page. */
private class WebGraph {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val player = WebPlayer()
    val library: WebLibrary = WebLibrary(scope, player::library)
    private val helper = Helper(scope, library)
    // For names and proposals only: the page itself never makes a sound.
    private val parts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, CatalogPresets)
    val graph = AppGraph(library, player, helper, PageHealth, RealStudio(library, player, parts.recipes), Tunes(parts::piece, helper::tune))
    /** The browser has not let any sound out yet. */
    val shut = MutableStateFlow(false)
    /** What the address says about music, until the screens have shown it. */
    val link = MutableStateFlow<String?>(null)
    /** The same for the button that hands it to the app on this phone. */
    val forApp = MutableStateFlow<String?>(null)
    /** The address goes on naming the piece as long as it is the one on the page, so that it can be loaded again and passed on. */
    fun linked() {
        val query = link.value; link.value = null
        if (com.storescore.app.system.android() && APP_READS_LINKS) forApp.value = query
        val feed = graph.studio.state.value.feed
        if (query == null || Link.read(query).shared !is Shared.Music) return com.storescore.app.system.plain()
        scope.launch { graph.studio.state.first { it.feed !== feed }; com.storescore.app.system.plain(); forApp.value = null }
    }
    /**
     * What the system shows about the music, and the name of the tab. Not from the screens: they stand still on a page that nobody sees, and the keys of the
     * lock screen belong to just such a page.
     */
    init {
        scope.launch {
            combine(player.state, library.data) { s, d ->
                val locale = d.settings.language.locale(); val he = locale.isHebrew; val piece = s.now?.title?.get(he); val source = s.sourceTitle?.get(he) ?: "StoreScore"
                when (s.status) {
                    PlayerStatus.PLAYING -> Shown(piece ?: source, source, true, piece ?: source)
                    // Also while music waits for its recordings or is tried again: a page in the background that does not count as a player may be put to sleep.
                    PlayerStatus.PREPARING -> Shown(piece ?: source, source, true, null)
                    PlayerStatus.ERROR -> Shown(source, Words.text(locale, R.string.pb_retry), true, Words.text(locale, R.string.player_error))
                    else -> Shown(piece, source, false, null)
                }
            }.distinctUntilChanged().collect { com.storescore.app.system.media(it.name, it.text, it.on); com.storescore.app.system.title(it.tab?.let { t -> "$t · StoreScore" } ?: "StoreScore") }
        }
    }
    fun tools() = offerTools(graph, scope, shut) { link.value = it }
    private data class Shown(val name: String?, val text: String, val on: Boolean, val tab: String?)
    /** The player is still on its way, but what it is going to find is here. */
    fun wake(session: String?) {
        val e = SessionEngine(parts, Instant::now, { steady().toLong() }, ZoneId::systemDefault, threaded = false)
        try { e.wake(session?.let { SessionCodec.decode(StoredSession.serializer(), it) }, library.data.value, false); player.begin(e.state()) } catch (t: Throwable) { warn("last session: ${t.message}") }
    }
}

/** The app understands links since this version, and the page is always built for the version that people can download. */
private val APP_READS_LINKS = BuildConfig.VERSION_NAME.split('.').mapNotNull { it.toIntOrNull() }.let { v -> v.size > 1 && (v[0] != 1 || v[1] >= 3) }

/** Android's questions, which nobody asks a page. */
private object PageHealth : Health {
    override val state: StateFlow<DeviceHealth> = MutableStateFlow(DeviceHealth(batteryExempt = true, exactAlarms = true, notifications = true, aggressiveMaker = null, recentKills = 0))
    override fun refresh() = Unit
    override fun requestBatteryExemption() = Unit
    override fun requestExactAlarms() = Unit
    override fun openMakerSettings() = Unit
}

fun main() {
    com.storescore.app.system.start(memory())
    Locale.setDefault(Locale.forLanguageTag(com.storescore.app.system.language()))
    // Skia draws through the graphics chip on every page.
    Graphics.shaded = true
    Instruments.bank = SynthBank
    val web = WebGraph()
    val session = com.storescore.app.system.kept(WebPlayer.SESSION); web.wake(session)
    com.storescore.app.system.music(web.library.text, session, false, web.player::hear)
    com.storescore.app.system.leaving(web.library::save)
    com.storescore.app.system.shut { web.shut.value = it }
    com.storescore.app.system.seen(web.player::seen)
    com.storescore.app.system.keys { key ->
        when (key) { "Escape" -> !somethingOpen() && Back.press(); " " -> { web.graph.togglePlay(); true }; else -> false }
    }
    com.storescore.app.system.mediaKeys { key ->
        val status = web.player.state.value.status; val on = status == PlayerStatus.PLAYING || status == PlayerStatus.PREPARING
        when (key) {
            "nexttrack" -> web.player.next()
            "play" -> if (!on) web.graph.togglePlay()
            // Where music could not be made there is nothing that could pause, only the tries to end.
            else -> if (on) web.player.pause() else if (status == PlayerStatus.ERROR) web.player.stop()
        }
    }
    com.storescore.app.system.mediaSeek { s -> web.player.state.value.now?.let { web.player.seek(it.request, (s * 1000).toLong()) } }
    com.storescore.app.system.newer { web.player.stale.value = true }
    // Whoever comes from the landing page goes on in the language they read there.
    val wished = when (com.storescore.app.system.wished()) { "he" -> LanguageChoice.HEBREW; "en" -> LanguageChoice.ENGLISH; else -> LanguageChoice.SYSTEM }
    if (wished.locale().isHebrew != LanguageChoice.SYSTEM.locale().isHebrew && web.library.data.value.settings.language == LanguageChoice.SYSTEM) web.graph.setting { it.copy(language = wished) }
    val query = com.storescore.app.system.query()
    if (Link.has(query)) web.link.value = query
    startReader()
    web.tools()
    ComposeViewport("app", { isA11YEnabled = false }) { Readable { Shell(web) } }
}

@Composable
private fun Shell(web: WebGraph) {
    val settings by web.library.data.collectAsState()
    val locale = settings.settings.language.locale(); val he = locale.isHebrew
    CompositionLocalProvider(LocalUiLocale provides locale, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        val state by web.player.state.collectAsState()
        val link by web.link.collectAsState(); val forApp by web.forApp.collectAsState()
        val shut by web.shut.collectAsState(); val loading by web.player.loading.collectAsState(); val cutOff by web.player.cutOff.collectAsState(); val stale by web.player.stale.collectAsState()
        LaunchedEffect(he) { com.storescore.app.system.setLanguage(if (he) "he" else "en", he) }
        LaunchedEffect(Unit) { com.storescore.app.system.ready() }
        Box(Modifier.fillMaxSize().drawWithContent { drawContent(); if (Counter.light < 1f) drawRect(Color.Black, alpha = 1f - Counter.light) }) {
            // A new language is a new app: dates, numbers and the reading direction all change with it.
            key(locale) { AppRoot(web.graph, { choice -> web.graph.setting { it.copy(language = choice) } }, link = link, onLink = web::linked) }
            ReaderWords()
            // Only a wait that somebody notices is worth a word.
            val slow by produceState(false, loading != null) { value = false; if (loading != null) { delay(1200); value = true } }
            val at = Modifier.align(Alignment.TopCenter).padding(Space.lg).widthIn(max = 520.dp)
            StoreScoreTheme {
                when {
                    stale -> Banner(stringResource(R.string.web_new), at, text = stringResource(R.string.web_new_text), icon = StoreIcons.Repeat, action = stringResource(R.string.web_new_open), onAction = { com.storescore.app.system.reload() }, onDismiss = { web.player.stale.value = false })
                    cutOff -> Banner(stringResource(R.string.web_offline), at, BannerKind.Warning, stringResource(R.string.web_offline_text), StoreIcons.Warning)
                    shut && (state.status == PlayerStatus.PLAYING || state.audition != null) -> Banner(stringResource(R.string.web_touch), at, BannerKind.Warning, stringResource(R.string.web_touch_text), StoreIcons.VolumeUp)
                    forApp != null -> Banner(stringResource(R.string.web_app), at, icon = StoreIcons.Share, action = stringResource(R.string.web_app_open), onAction = { forApp?.let { com.storescore.app.system.openApp(it) } }, onDismiss = { web.forApp.value = null })
                    slow -> Banner(stringResource(R.string.web_loading) + loading?.let { " " + stringResource(R.string.cmp_percent, (it * 100).toInt()) }.orEmpty(), at, icon = StoreIcons.Repeat)
                }
            }
        }
    }
}
