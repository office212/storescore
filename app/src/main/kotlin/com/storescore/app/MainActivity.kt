package com.storescore.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.storescore.app.core.AppGraph
import com.storescore.app.core.LanguageChoice
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.ui.nav.AppRoot
import com.storescore.app.ui.nav.HasGraph
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.nav.memoryGraph
import com.storescore.app.ui.screens.Catalog
import com.storescore.app.ui.screens.setting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private val fallback by lazy(::memoryGraph)

class MainActivity : ComponentActivity() {
    private val graph: AppGraph get() = graphOf(applicationContext)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base, graphOf(base.applicationContext).library.data.value.settings.language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The window takes its direction from the phone's language, which may not be the language chosen here.
        window.decorView.layoutDirection = resources.configuration.layoutDirection
        // Building the catalog takes a moment on a weak phone; it must not hold up the first frame.
        lifecycleScope.launch(Dispatchers.Default) { Catalog.warmUp() }
        AppLanguage.fromSystem(this)?.let { chosen -> if (graph.library.data.value.settings.language != chosen) graph.setting { it.copy(language = chosen) } }
        val open = if (savedInstanceState == null && intent.getStringExtra(EXTRA_OPEN) == OPEN_PLAYER && graph.library.data.value.settings.businessType != null) Route.NowPlaying else null
        setContent { AppRoot(graph, ::language, open) }
    }

    private fun language(choice: LanguageChoice) {
        graph.setting { it.copy(language = choice) }
        if (!AppLanguage.apply(this, choice)) recreate()
    }

    companion object {
        /** The notification and the widget open the player with this extra. */
        const val EXTRA_OPEN = "open"
        const val OPEN_PLAYER = "player"

        private fun graphOf(app: Context?): AppGraph = (app as? HasGraph)?.graph ?: fallback
    }
}
