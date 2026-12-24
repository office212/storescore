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
    /** The player is still on its way, but what it is going to find is here. */
    fun wake(session: String?) {
        val e = SessionEngine(parts, Instant::now, { steady().toLong() }, ZoneId::systemDefault, threaded = false)
        try { e.wake(session?.let { SessionCodec.decode(StoredSession.serializer(), it) }, library.data.value, false); player.begin(e.state()) } catch (t: Throwable) { warn("last session: ${t.message}") }
    }
}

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
        val playing = web.player.state.value.status == PlayerStatus.PLAYING
        when (key) { "nexttrack" -> web.player.next(); "play" -> if (!playing) web.graph.togglePlay(); else -> if (playing) web.player.pause() }
    }
    com.storescore.app.system.newer { web.player.stale.value = true }
    // Whoever comes from the landing page goes on in the language they read there.
    val wished = when (com.storescore.app.system.wished()) { "he" -> LanguageChoice.HEBREW; "en" -> LanguageChoice.ENGLISH; else -> LanguageChoice.SYSTEM }
    if (wished.locale().isHebrew != LanguageChoice.SYSTEM.locale().isHebrew && web.library.data.value.settings.language == LanguageChoice.SYSTEM) web.graph.setting { it.copy(language = wished) }
    startReader()
    ComposeViewport("app", { isA11YEnabled = false }) { Readable { Shell(web) } }
}

@Composable
private fun Shell(web: WebGraph) {
    val settings by web.library.data.collectAsState()
    val locale = settings.settings.language.locale(); val he = locale.isHebrew
    CompositionLocalProvider(LocalUiLocale provides locale, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        val state by web.player.state.collectAsState()
        val shut by web.shut.collectAsState(); val loading by web.player.loading.collectAsState(); val cutOff by web.player.cutOff.collectAsState(); val stale by web.player.stale.collectAsState()
        val name = state.now?.title?.get(he)?.takeIf { state.status == PlayerStatus.PLAYING }
        LaunchedEffect(name) { com.storescore.app.system.title(name?.let { "$it · StoreScore" } ?: "StoreScore") }
        val piece = state.now?.title?.get(he); val source = state.sourceTitle?.get(he) ?: "StoreScore"
        LaunchedEffect(piece, source, state.status) { com.storescore.app.system.media(piece, source, state.status == PlayerStatus.PLAYING) }
        LaunchedEffect(he) { com.storescore.app.system.setLanguage(if (he) "he" else "en", he) }
        LaunchedEffect(Unit) { com.storescore.app.system.ready() }
        Box(Modifier.fillMaxSize().drawWithContent { drawContent(); if (Counter.light < 1f) drawRect(Color.Black, alpha = 1f - Counter.light) }) {
            // A new language is a new app: dates, numbers and the reading direction all change with it.
            key(locale) { AppRoot(web.graph, { choice -> web.graph.setting { it.copy(language = choice) } }, null, 0) }
            ReaderWords()
            // Only a wait that somebody notices is worth a word.
            val slow by produceState(false, loading != null) { value = false; if (loading != null) { delay(1200); value = true } }
            val at = Modifier.align(Alignment.TopCenter).padding(Space.lg).widthIn(max = 520.dp)
            StoreScoreTheme {
                when {
                    stale -> Banner(stringResource(R.string.web_new), at, text = stringResource(R.string.web_new_text), icon = StoreIcons.Repeat, action = stringResource(R.string.web_new_open), onAction = { com.storescore.app.system.reload() }, onDismiss = { web.player.stale.value = false })
                    cutOff -> Banner(stringResource(R.string.web_offline), at, BannerKind.Warning, stringResource(R.string.web_offline_text), StoreIcons.Warning)
                    shut && (state.status == PlayerStatus.PLAYING || state.audition != null) -> Banner(stringResource(R.string.web_touch), at, BannerKind.Warning, stringResource(R.string.web_touch_text), StoreIcons.VolumeUp)
                    slow -> Banner(stringResource(R.string.web_loading) + loading?.let { " " + stringResource(R.string.cmp_percent, (it * 100).toInt()) }.orEmpty(), at, icon = StoreIcons.Repeat)
                }
            }
        }
    }
}
