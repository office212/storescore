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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.R
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme

// The parts of the settings that are about Android itself. The desktop module has its own in DesktopScreens.kt.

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
    val state by health.state.collectAsStateWithLifecycle(); val allowed = state.notifications
    // Somebody may come back from the phone's settings, where it was allowed.
    LifecycleResumeEffect(health) { health.refresh(); onPauseOrDispose { } }
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var asked by remember { mutableStateOf(prefs.getBoolean(ASKED, false)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { health.refresh() }
    fun done() { asked = true; prefs.edit { putBoolean(ASKED, true) } }
    if (playing && !allowed && !asked) Banner(
        str(R.string.notify_offer), modifier, text = str(R.string.notify_offer_text), icon = StoreIcons.Info, action = str(R.string.rel_notify_action),
        onAction = { done(); launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }, onDismiss = ::done,
    )
}

/** Only a computer has assistants that can use other programs. */
@Composable
fun AssistantRows() = Unit

internal val LIBRARIES = listOf(
    "Kotlin, kotlinx.coroutines, kotlinx.serialization" to "Apache 2.0", "Jetpack Compose, Material 3, Navigation, Lifecycle" to "Apache 2.0",
    "Media3" to "Apache 2.0", "Glance" to "Apache 2.0", "WorkManager" to "Apache 2.0",
)
