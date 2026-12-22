package com.storescore.app.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.testing.*
import com.storescore.app.ui.theme.ThemeMode
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.FlowMode
import com.storescore.engine.model.StyleCategory
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GalleryScreenshotTest {
    @Test fun buttons() = capture("gallery-buttons", Matrix.Compact, 880) { ButtonsPage() }
    @Test fun cards() = capture("gallery-cards", Matrix.Full, 1080) { CardsPage() }
    @Test fun mixer() = capture("gallery-mixer", Matrix.Compact, 1010) { MixerPage() }
    @Test fun day() = capture("gallery-day", Matrix.Compact, 1080) { DayPage() }
    @Test fun lists() = capture("gallery-lists", Matrix.Compact, 1420) { ListsPage() }
    @Test fun certificate() = capture("gallery-certificate", Matrix.Compact, 460) { CertificatePage() }
    @Test fun counter() = capture("gallery-counter", Matrix.Counter, 1100) { MixerPage() }

    @Test fun largeText() {
        val small = Matrix.of(Triple(Lang.En, ThemeMode.Light, Shot.Small), Triple(Lang.He, ThemeMode.Light, Shot.Small))
        capture("large-buttons", small, 1300, fontScale = 1.5f) { ButtonsPage() }
        capture("large-cards", small, 1500, fontScale = 1.5f) { CardsPage() }
        capture("large-mixer", small, 1400, fontScale = 1.5f) { MixerPage() }
        capture("large-day", small, 1500, fontScale = 1.5f) { DayPage() }
        capture("large-lists", small, 2000, fontScale = 1.5f) { ListsPage() }
    }

    @Test fun flow() {
        val both = Matrix(Lang.entries.zip(listOf(ThemeMode.Light, ThemeMode.Dark)).map { Triple(it.first, it.second, Shot.Normal) })
        capture("flow-cafe", both) { PlayerPage(FlowMode.Still, CoverKey(StyleCategory.CAFE, "morning-cafe")) }
        capture("flow-spa", both) { PlayerPage(FlowMode.Still, CoverKey(StyleCategory.SPA, "still-water")) }
        capture("flow-counter", Matrix.of(Triple(Lang.En, ThemeMode.Counter, Shot.Normal))) { PlayerPage(FlowMode.Counter, CoverKey(StyleCategory.CAFE, "morning-cafe")) }
    }

    @Test fun launcher() = capture("sheet-launcher", Matrix.Compact, 400) { IconsOnLauncher() }
    @Test fun icons() = capture("sheet-icons", Matrix.of(Triple(Lang.En, ThemeMode.Light, Shot.Tablet)), 1150) { IconsPage() }
    @Test fun covers() = capture("sheet-covers", Matrix.of(Triple(Lang.En, ThemeMode.Light, Shot.Tablet)), 1930) { CoversPage() }
}
