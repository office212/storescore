package com.storescore.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.storescore.app.core.AppGraph
import com.storescore.app.core.LanguageChoice
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.ui.theme.LightStoreColors
import androidx.compose.ui.graphics.toArgb
import com.storescore.app.ui.nav.AppRoot
import com.storescore.app.ui.nav.HasGraph
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.screens.Catalog
import com.storescore.app.ui.screens.setting
import com.storescore.engine.share.Link
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val graph: AppGraph get() = graphOf(applicationContext)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base, graphOf(base.applicationContext).library.data.value.settings.language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val theme = graph.library.data.value.settings.theme
        val night = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (theme == com.storescore.app.core.ThemeChoice.LIGHT || theme == com.storescore.app.core.ThemeChoice.SYSTEM && !night) window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(LightStoreColors.background.toArgb()))
        // The window takes its direction from the phone's language, which may not be the language chosen here.
        window.decorView.layoutDirection = resources.configuration.layoutDirection
        // Building the catalog takes a moment on a weak phone; it must not hold up the first frame.
        lifecycleScope.launch(Dispatchers.Default) { Catalog.warmUp() }
        AppLanguage.fromSystem(this)?.let { chosen -> if (graph.library.data.value.settings.language != chosen) graph.setting { it.copy(language = chosen) } }
        if (savedInstanceState == null) follow(intent)
        setContent { AppRoot(graph, ::language, open, openings, link) { link = null } }
    }

    /** The app was already there when the notification was tapped. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    private var open by mutableStateOf<Route?>(null)
    private var openings by mutableIntStateOf(0)
    private var link by mutableStateOf<String?>(null)

    private fun follow(intent: Intent) {
        // Any page may send this, so it only shows: nothing plays, is saved or is replaced without a tap.
        intent.data?.takeIf { it.scheme == Link.SCHEME }?.let { link = it.encodedQuery.orEmpty(); return }
        if (intent.getStringExtra(EXTRA_OPEN) != OPEN_PLAYER || graph.library.data.value.settings.businessType == null) return
        open = Route.NowPlaying; openings++
    }

    private fun language(choice: LanguageChoice) {
        graph.setting { it.copy(language = choice) }
        if (!AppLanguage.apply(this, choice)) recreate()
    }

    companion object {
        /** The notification and the widget open the player with this extra. */
        const val EXTRA_OPEN = "open"
        const val OPEN_PLAYER = "player"

        private fun graphOf(app: Context): AppGraph = (app as HasGraph).graph
    }
}
