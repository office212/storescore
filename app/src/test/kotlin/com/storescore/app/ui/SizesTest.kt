package com.storescore.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.testing.*
import com.storescore.app.ui.nav.*
import com.storescore.app.ui.screens.Catalog
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Every page opens on a tablet, on a phone on its side and on a small phone. A layout that only breaks there would otherwise be met first by a customer. */
@RunWith(AndroidJUnit4::class)
class SizesTest {
    @get:Rule val rule = createComposeRule()
    @Before fun catalog() = Catalog.warmUp()

    private val tabs = listOf(Route.Home, Route.Create, Route.Styles, Route.Day, Route.Library)
    private val pages = listOf(
        Route.Category("MIDDLE_EASTERN"), Route.Style("dinner-jazz"), Route.Presets, Route.Favorites, Route.Instruments(), Route.Band, Route.BandStyle, Route.NowPlaying, Route.Mixer, Route.Counter,
        Route.NewPiece("grand-lobby"), Route.Playlist("p1"), Route.Settings, Route.Business, Route.Reliability, Route.Certificates, Route.About, Route.Welcome,
    )

    private fun openAll() {
        var route by mutableStateOf<Route>(Route.Home)
        rule.setContent {
            CompositionLocalProvider(LocalClock provides SHOP_CLOCK, LocalInstruments provides FakeBank) { key(route) { AppRoot(Shop.graph().graph, {}, route) } }
        }
        for (r in tabs + pages) {
            try {
                route = r
                rule.waitForIdle()
                if (r in tabs) for (t in listOf("Home", "Create", "Styles", "Day", "Mine")) rule.onAllNodes(hasText(t) and hasClickAction()).onFirst().assertIsDisplayed()
            } catch (e: Throwable) { throw AssertionError("$r does not open here", e) }
        }
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-hdpi") fun `on a tablet`() = openAll()
    @Test @Config(qualifiers = "w1280dp-h800dp-land-hdpi") fun `on a tablet on its side`() = openAll()
    @Test @Config(qualifiers = "w780dp-h360dp-land-xhdpi") fun `on a phone on its side`() = openAll()
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun `on a small phone`() = openAll()
}
