package com.storescore.app.ui.screens

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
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
private fun Scrolling(content: @Composable ColumnScope.() -> Unit) =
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
                Seam()
                SwitchRow(str(R.string.set_boot), s.startOnBoot, { v -> graph.setting { it.copy(startOnBoot = v) } }, subtitle = str(R.string.set_boot_text), icon = StoreIcons.Repeat)
                Seam()
                SettingsRow(str(R.string.reliability), subtitle = str(if (health.batteryExempt && health.exactAlarms && health.notifications) R.string.rel_ok else R.string.rel_open), icon = StoreIcons.Battery, onClick = { nav.go(Route.Reliability) })
            }
            SectionHeader(str(R.string.set_sound))
            RowGroup {
                CrossfadeRow(s.crossfadeSec) { v -> graph.setting { it.copy(crossfadeSec = v) } }
                Seam()
                SwitchRow(str(R.string.set_duck), s.duck, { v -> graph.setting { it.copy(duck = v) } }, subtitle = str(R.string.set_duck_text))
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

private class Maker(@param:StringRes val name: Int, @param:ArrayRes val steps: Int)

private fun maker(key: String?): Maker? = when (key?.lowercase()) {
    "samsung" -> Maker(R.string.maker_samsung, R.array.steps_samsung)
    "xiaomi", "redmi", "poco" -> Maker(R.string.maker_xiaomi, R.array.steps_xiaomi)
    "huawei", "honor" -> Maker(R.string.maker_huawei, R.array.steps_huawei)
    "oppo", "realme" -> Maker(R.string.maker_oppo, R.array.steps_oppo)
    "vivo", "iqoo" -> Maker(R.string.maker_vivo, R.array.steps_vivo)
    "oneplus" -> Maker(R.string.maker_oneplus, R.array.steps_oneplus)
    null, "" -> null
    else -> Maker(R.string.maker_other, R.array.steps_other)
}

@Composable
fun ReliabilityScreen() {
    val health = LocalGraph.current.health
    val h by health.state.collectAsStateWithLifecycle()
    // The owner comes back from Android's own settings; look again.
    LifecycleResumeEffect(health) { health.refresh(); onPauseOrDispose { } }
    val ask = rememberNotificationRequest()
    val c = StoreTheme.colors
    Page(str(R.string.reliability)) {
        Scrolling {
            Text(str(R.string.rel_intro), Modifier.padding(bottom = Space.xs), style = StoreTheme.type.body, color = c.inkMuted)
            if (h.recentKills > 0) Banner(plural(R.plurals.rel_kills, h.recentKills), kind = BannerKind.Warning, text = str(R.string.rel_kills_text))
            Check(h.batteryExempt, StoreIcons.Battery, str(R.string.rel_battery), str(R.string.rel_battery_why), str(R.string.rel_battery_action), health::requestBatteryExemption)
            Check(h.exactAlarms, StoreIcons.Clock, str(R.string.rel_alarm), str(R.string.rel_alarm_why), str(R.string.rel_alarm_action), health::requestExactAlarms)
            Check(h.notifications, StoreIcons.Info, str(R.string.rel_notify), str(R.string.rel_notify_why), str(R.string.rel_notify_action), ask)
            maker(h.aggressiveMaker)?.let { m ->
                SectionHeader(str(R.string.rel_maker_title, str(m.name)))
                Text(str(R.string.rel_maker_text), style = StoreTheme.type.body, color = c.inkMuted)
                RowGroup {
                    Column(Modifier.padding(Space.lg), Arrangement.spacedBy(Space.md)) {
                        stringArrayResource(m.steps).forEachIndexed { i, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                                Box(Modifier.size(28.dp).clip(Shape.small).background(c.primarySoft), Alignment.Center) { Text((i + 1).toString(), style = StoreTheme.type.label, color = c.onPrimarySoft) }
                                Text(step, Modifier.weight(1f).padding(top = Space.xxs), style = StoreTheme.type.body, color = c.ink)
                            }
                        }
                        StoreButton(str(R.string.rel_maker_action), health::openMakerSettings, Modifier.fillMaxWidth(), ButtonStyle.Secondary)
                    }
                }
                Text(str(R.string.rel_maker_note), style = StoreTheme.type.bodySmall, color = c.inkMuted)
            }
        }
    }
}

/** One thing Android may do to the music: solved, or explained with the button that solves it. */
@Composable
private fun Check(ok: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, why: String, action: String, onFix: () -> Unit) {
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

private const val PREFS = "ui"
private const val ASKED = "notifications_asked"

/** Asks Android for the notification permission; the answer is read back by the health check. */
@Composable
private fun rememberNotificationRequest(): () -> Unit {
    val health = LocalGraph.current.health; val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        health.refresh()
        // After two refusals Android no longer asks, and only its own settings page helps.
        if (!granted) runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) }
    }
    return { if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}

/** Offered once, next to the music it is about, and only when music is already playing. */
@Composable
fun NotificationOffer(playing: Boolean, modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current; val health = LocalGraph.current.health
    val allowed by remember(health) { derivedStateOf { health.state.value.notifications } }
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var asked by remember { mutableStateOf(prefs.getBoolean(ASKED, false)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { health.refresh() }
    fun done() { asked = true; prefs.edit { putBoolean(ASKED, true) } }
    if (playing && !allowed && !asked) Banner(
        str(R.string.notify_offer), modifier, text = str(R.string.notify_offer_text), icon = StoreIcons.Info, action = str(R.string.rel_notify_action),
        onAction = { done(); launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }, onDismiss = ::done,
    )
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

private val LIBRARIES = listOf(
    "Kotlin, kotlinx.coroutines, kotlinx.serialization" to "Apache 2.0", "Jetpack Compose, Material 3, Navigation, Lifecycle" to "Apache 2.0",
    "Media3" to "Apache 2.0", "Glance" to "Apache 2.0", "WorkManager" to "Apache 2.0",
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
