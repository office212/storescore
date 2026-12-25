package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.BuildConfig
import com.storescore.app.R
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.ThemeChoice
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.LightHeader
import com.storescore.engine.catalog.BusinessType
import kotlin.math.roundToInt

@Composable
internal fun Scrolling(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = Space.lg, end = Space.lg, bottom = Space.xl).column(), Arrangement.spacedBy(Space.sm), content = content)

private fun themes() = listOf(ThemeChoice.SYSTEM to R.string.theme_system, ThemeChoice.LIGHT to R.string.theme_light, ThemeChoice.DARK to R.string.theme_dark)

@Composable
fun SettingsScreen(onLanguage: (LanguageChoice) -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val s by library { it.settings }
    val health by graph.health.state.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val languages = listOf(LanguageChoice.SYSTEM to str(R.string.language_system), LanguageChoice.ENGLISH to "English", LanguageChoice.HEBREW to "עברית")
    val looks = themes().map { it.first to str(it.second) }
    Page(str(R.string.settings)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // The shop's own window, and its name on the wall.
            val window = windowDp().height
            if (window >= 600.dp) {
                LightHeader((s.type ?: BusinessType.CAFE).picture, window * 0.24f)
                if (s.businessName.isNotBlank()) Text(s.businessName, Modifier.padding(start = Space.lg, end = Space.lg, bottom = Space.lg).column(), style = StoreTheme.type.display, color = StoreTheme.colors.ink)
            }
            Column(Modifier.padding(start = Space.lg, end = Space.lg, bottom = Space.xl).column(), Arrangement.spacedBy(Space.sm)) {
            SectionHeader(str(R.string.set_business))
            RowGroup {
                SettingsRow(str(R.string.set_business_type), icon = StoreIcons.Shop, value = s.type?.title?.text(), onClick = { nav.go(Route.Business) })
                Seam()
                SettingsRow(str(R.string.set_business_name), icon = StoreIcons.Edit, subtitle = s.businessName.ifBlank { str(R.string.set_business_name_text) }, onClick = { sheet = "name" })
            }
            SectionHeader(str(R.string.set_look))
            RowGroup {
                SettingsRow(str(R.string.language), icon = StoreIcons.Language, value = languages.first { it.first == s.language }.second, onClick = { sheet = "language" })
                Seam()
                SettingsRow(str(R.string.theme), icon = StoreIcons.Theme, value = looks.first { it.first == s.theme }.second, onClick = { sheet = "theme" })
            }
            SectionHeader(str(R.string.set_day))
            RowGroup {
                SwitchRow(str(R.string.set_autostart), s.autoStartProgram, { v -> graph.setting { it.copy(autoStartProgram = v) } }, subtitle = str(R.string.set_autostart_text), icon = StoreIcons.Calendar)
                if (com.storescore.app.platform.STARTS_ALONE) Seam()
                if (com.storescore.app.platform.STARTS_ALONE) SwitchRow(str(R.string.set_boot), s.startOnBoot, { v -> graph.setting { it.copy(startOnBoot = v) } }, subtitle = str(R.string.set_boot_text), icon = StoreIcons.Repeat)
                Seam()
                SettingsRow(str(R.string.reliability), subtitle = str(if (health.batteryExempt && health.exactAlarms && health.notifications) R.string.rel_ok else R.string.rel_open), icon = StoreIcons.Battery, onClick = { nav.go(Route.Reliability) })
            }
            SectionHeader(str(R.string.set_sound))
            RowGroup {
                CrossfadeRow(s.crossfadeSec) { v -> graph.setting { it.copy(crossfadeSec = v) } }
                if (com.storescore.app.platform.HEARS_OTHERS) {
                    Seam()
                    SwitchRow(str(R.string.set_duck), s.duck, { v -> graph.setting { it.copy(duck = v) } }, subtitle = str(R.string.set_duck_text))
                }
            }
            SectionHeader(str(R.string.counter_mode))
            RowGroup {
                SettingsRow(str(R.string.counter_open), subtitle = str(R.string.counter_text), icon = StoreIcons.Counter, onClick = { nav.go(Route.Counter) })
                Seam()
                SwitchRow(str(R.string.counter_auto), s.counterModeAuto, { v -> graph.setting { it.copy(counterModeAuto = v) } }, subtitle = str(R.string.counter_auto_text), icon = StoreIcons.Clock)
                Seam()
                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
                    var level by remember(s.counterModeBrightness) { mutableFloatStateOf(s.counterModeBrightness) }
                    val label = str(R.string.counter_brightness)
                    Row { Text(label, Modifier.weight(1f), style = StoreTheme.type.body); Text(str(R.string.cmp_percent, (level * 100).roundToInt()), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted) }
                    Fader(level, { level = it.coerceAtLeast(0.02f) }, label, str(R.string.cmp_percent, (level * 100).roundToInt()), onRelease = { graph.setting { it.copy(counterModeBrightness = level) } })
                }
            }
            AssistantRows()
            SectionHeader(str(R.string.set_about))
            RowGroup {
                SettingsRow(str(R.string.certificates), subtitle = str(R.string.yours_to_use), icon = StoreIcons.Certificate, onClick = { nav.go(Route.Certificates) })
                Seam()
                SettingsRow(str(R.string.about), icon = StoreIcons.Info, onClick = { nav.go(Route.About) })
            }
            }
        }
    }
    when (sheet) {
        "name" -> NameDialog(str(R.string.set_business_name), str(R.string.name), s.businessName, str(R.string.save), { sheet = null }) { n -> graph.setting { it.copy(businessName = n) } }
        "language" -> ChoiceDialog(str(R.string.language), languages, s.language, { sheet = null }, onPick = onLanguage)
        "theme" -> ChoiceDialog(str(R.string.theme), looks, s.theme, { sheet = null }) { t -> graph.setting { it.copy(theme = t) } }
    }
}

// --- Keeping the music alive ---

/** One thing the system may do to the music: solved, or explained with the button that solves it. */
@Composable
internal fun Check(ok: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, why: String, action: String, onFix: () -> Unit) {
    val c = StoreTheme.colors
    Column(Modifier.fillMaxWidth().clip(Shape.medium).background(c.surface).padding(Space.lg), Arrangement.spacedBy(Space.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(24.dp), tint = c.inkMuted)
            Text(title, Modifier.weight(1f).semantics { heading() }, style = StoreTheme.type.titleSmall, color = c.ink)
            if (ok) { Icon(StoreIcons.Check, null, Modifier.size(20.dp), tint = c.success); Text(str(R.string.rel_done), style = StoreTheme.type.label, color = c.success) }
        }
        if (!ok) { Text(why, style = StoreTheme.type.bodySmall, color = c.inkMuted); StoreButton(action, onFix, style = ButtonStyle.Secondary) }
    }
}

// --- About ---

/** Everybody whose recordings are in the instruments, with the terms. AboutTest compares this with docs/licenses/sounds/PROOF.md. */
internal val RECORDINGS = listOf(
    "Salamander Grand Piano, Alexander Holm" to "CC BY 3.0", "TamTam, One Laptop per Child" to "CC BY 3.0",
    "Open Path Music, One Laptop per Child" to "CC BY 3.0", "Richard Boulanger, One Laptop per Child" to "CC BY 3.0",
    "TinySOL: Carmine Emanuele Cella, Daniele Ghisi, Vincent Lostanlen, Fabien Lévy, Joshua Fineberg, Yan Maresz, Ircam" to "CC BY 4.0",
    "VocalSet: Julia Wilkins, Prem Seetharaman, Alison Wahl, Bryan Pardo" to "CC BY 4.0", "Tabla strokes dataset, Subodh Deolekar" to "CC BY 4.0",
    "University of Iowa Electronic Music Studios, Lawrence Fritts" to "Free use",
    "VSCO 2 CE, VCSL, Versilian Studios (Sam Gossner)" to "CC0", "Ivy Audio (Simon Dalzell)" to "CC0", "Karoryfer Samples" to "CC0", "FreePats project" to "CC0", "Ganjo, itsclipping" to "CC0", "Swietliste (Wikimedia Commons)" to "CC0",
)

@Composable
fun AboutScreen() {
    val c = StoreTheme.colors
    @Composable fun part(title: String, text: String) { SectionHeader(title); Text(text, style = StoreTheme.type.body, color = c.ink) }
    Page(str(R.string.about)) {
        Scrolling {
            Row(Modifier.padding(vertical = Space.sm), Arrangement.spacedBy(Space.lg), Alignment.CenterVertically) {
                PlayingMark(Modifier.size(40.dp))
                Column { Text(str(R.string.app_name), style = StoreTheme.type.headline, color = c.ink); Text(str(R.string.version, ltr(BuildConfig.VERSION_NAME)), style = StoreTheme.type.bodySmall, color = c.inkMuted) }
            }
            part(str(R.string.about_music), str(R.string.about_music_text))
            part(str(R.string.about_sounds), str(R.string.about_sounds_text))
            RowGroup(Modifier.padding(top = Space.md)) { RECORDINGS.forEachIndexed { i, (name, licence) -> if (i > 0) Seam(); SettingsRow(ltr(name), value = ltr(licence)) } }
            part(str(R.string.about_privacy), str(R.string.about_privacy_text))
            part(str(R.string.about_font), str(R.string.about_font_text))
            SectionHeader(str(R.string.about_libraries))
            RowGroup { LIBRARIES.forEachIndexed { i, (name, licence) -> if (i > 0) Seam(); SettingsRow(ltr(name), value = ltr(licence)) } }
        }
    }
}
