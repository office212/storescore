package com.storescore.app

import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.LanguageChoice.ENGLISH
import com.storescore.app.core.LanguageChoice.HEBREW
import com.storescore.app.core.Settings
import com.storescore.app.core.ThemeChoice
import com.storescore.app.ui.nav.Route
import org.junit.Test

/** Every page of the program in both languages, for people to look at, and proof that each of them opens. */
abstract class Tours {
    protected fun tour(language: LanguageChoice, theme: ThemeChoice, pages: List<Pair<String, Route>>, width: Int = 1180, height: Int = 800, size: String = "") {
        val d = desk(look(language, theme)); val tag = "${if (language == HEBREW) "iw" else "en"}_${theme.name.lowercase()}$size"
        stage(d, width, height) {
            for ((name, route) in pages) { go(route); shoot("${name}_$tag") }
        }
        d.close()
    }

    companion object {
        val MUSIC = listOf(
            "home" to Route.Home, "create" to Route.Create, "band" to Route.Band, "band_style" to Route.BandStyle, "styles" to Route.Styles, "category" to Route.Category("JAZZ"),
            "style" to Route.Style("bossa-cafe"), "presets" to Route.Presets, "favorites" to Route.Favorites, "instruments" to Route.Instruments(),
        )
        val SHOP = listOf(
            "playing" to Route.NowPlaying, "mixer" to Route.Mixer, "counter" to Route.Counter, "piece" to Route.NewPiece(), "day" to Route.Day, "library" to Route.Library,
            "settings" to Route.Settings, "business" to Route.Business, "reliability" to Route.Reliability, "certificates" to Route.Certificates, "about" to Route.About,
        )
        val SMALL = listOf("home" to Route.Home, "create" to Route.Create, "playing" to Route.NowPlaying, "day" to Route.Day, "settings" to Route.Settings, "instruments" to Route.Instruments())
    }
}

class EnglishTour : Tours() {
    @Test fun music() = tour(ENGLISH, ThemeChoice.DARK, MUSIC)
    @Test fun shop() = tour(ENGLISH, ThemeChoice.DARK, SHOP)
}

class HebrewTour : Tours() {
    @Test fun music() = tour(HEBREW, ThemeChoice.LIGHT, MUSIC)
    @Test fun shop() = tour(HEBREW, ThemeChoice.LIGHT, SHOP)
}

class SizesTour : Tours() {
    @Test fun narrow() = tour(HEBREW, ThemeChoice.DARK, SMALL, 400, 680, "_narrow")
    @Test fun large() = tour(ENGLISH, ThemeChoice.LIGHT, SMALL, 1920, 1080, "_large")
    @Test fun low() = tour(HEBREW, ThemeChoice.DARK, SMALL, 960, 560, "_low")
}

class FirstTour : Tours() {
    @Test fun welcome() {
        for (l in listOf(ENGLISH, HEBREW)) { val d = desk(Settings(language = l, theme = ThemeChoice.DARK)); stage(d) { shoot("welcome_${if (l == HEBREW) "iw" else "en"}") }; d.close() }
    }
    /** What a computer without a graphics chip shows. */
    @Test fun painted() {
        val d = desk(look()); stage(d) { shoot("home_painted", shaded = false); go(Route.Create); shoot("create_painted", shaded = false) }; d.close()
    }
}
