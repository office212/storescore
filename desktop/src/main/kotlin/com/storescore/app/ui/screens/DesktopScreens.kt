package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.R
import com.storescore.app.di.DesktopHealth
import com.storescore.app.platform.rememberCopy
import com.storescore.app.system.Computer
import com.storescore.app.system.Connect
import com.storescore.app.system.Mcp
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme

// The parts of the settings that are about the computer, under the names the shared screens know from AndroidScreens.kt.

/** What keeps the music going all day: the program has to run, and the computer has to be awake. */
@Composable
fun ReliabilityScreen() {
    val health = LocalGraph.current.health
    val h by health.state.collectAsStateWithLifecycle()
    LaunchedEffect(health) { health.refresh() }
    val desk = health as? DesktopHealth
    Page(str(R.string.reliability)) {
        Scrolling {
            Text(str(R.string.rel_intro), Modifier.padding(bottom = Space.xs), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted)
            RowGroup {
                if (desk?.canStart == false) SettingsRow(str(R.string.desk_autostart), subtitle = str(R.string.desk_autostart_missing), icon = StoreIcons.Clock)
                else SwitchRow(str(R.string.desk_autostart), h.exactAlarms, { health.requestExactAlarms() }, subtitle = str(R.string.desk_autostart_text), icon = StoreIcons.Clock)
            }
            Fact(StoreIcons.Window, str(R.string.desk_closing), str(if (desk?.staysBesideClock != false) R.string.desk_closing_text else R.string.desk_closing_none))
            Fact(StoreIcons.Theme, str(R.string.desk_sleep), str(R.string.desk_sleep_text))
        }
    }
}

@Composable
private fun Fact(icon: ImageVector, title: String, text: String) {
    val c = StoreTheme.colors
    Row(Modifier.fillMaxWidth().clip(Shape.medium).background(c.surface).padding(Space.lg), Arrangement.spacedBy(Space.md), Alignment.Top) {
        Icon(icon, null, Modifier.size(24.dp), tint = c.inkMuted)
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(title, Modifier.semantics { heading() }, style = StoreTheme.type.titleSmall, color = c.ink)
            Text(text, style = StoreTheme.type.bodySmall, color = c.inkMuted)
        }
    }
}

/** Settings for AI assistants: whether they may, and how they find this program. See docs/DESKTOP.md. */
@Composable
fun AssistantRows() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val on by library { it.settings.assistants }; val connect = remember { Connect() }
    var other by remember { mutableStateOf(false) }
    SectionHeader(str(R.string.desk_ai))
    RowGroup {
        SwitchRow(str(R.string.desk_ai_allow), on, { v -> graph.setting { it.copy(assistants = v) } }, subtitle = str(R.string.desk_ai_allow_text), icon = StoreIcons.Create)
        if (on && connect.possible) {
            Seam()
            val folder = Computer.downloads; val done = str(R.string.desk_ai_claude_done, folder.name); val failed = str(R.string.desk_ai_claude_failed)
            SettingsRow(str(R.string.desk_ai_claude), subtitle = str(R.string.desk_ai_claude_text), icon = StoreIcons.Add, onClick = { nav.say(Computer.quietly("extension") { Computer.openFile(connect.writeExtension(folder)) }?.let { done } ?: failed) })
            Seam()
            SettingsRow(str(R.string.desk_ai_other), subtitle = str(R.string.desk_ai_other_text), icon = StoreIcons.Duplicate, onClick = { other = true })
        }
    }
    if (other) OtherAssistants(connect) { other = false }
}

@Composable
private fun OtherAssistants(connect: Connect, close: () -> Unit) {
    val copy = rememberCopy(); val copied = str(R.string.desk_ai_copied); var last by remember { mutableStateOf(-1) }
    StoreDialog(str(R.string.desk_ai_other), str(R.string.desk_ai_close), close, close) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Text(str(R.string.desk_ai_other_how), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted)
            RowGroup {
                listOf(R.string.desk_ai_command to connect.command, R.string.desk_ai_argument to Mcp.FLAG, R.string.desk_ai_codex to connect.codex, R.string.desk_ai_claude_code to connect.claudeCode, R.string.desk_ai_json to connect.json).forEachIndexed { i, (name, text) ->
                    if (i > 0) Seam()
                    SettingsRow(str(name), subtitle = if (i < 2) ltr(text) else null, icon = StoreIcons.Duplicate, value = copied.takeIf { i == last }, onClick = { copy(text); last = i })
                }
            }
        }
    }
}

/** On a computer nobody has to be asked before the player may show its controls. */
@Composable
fun NotificationOffer(@Suppress("unused") playing: Boolean, @Suppress("unused") modifier: Modifier = Modifier) = Unit

internal val LIBRARIES = listOf(
    "Kotlin, kotlinx.coroutines, kotlinx.serialization" to "Apache 2.0", "Compose Multiplatform, Material 3, Navigation, Lifecycle" to "Apache 2.0",
    "Skia" to "BSD 3-Clause", "Apache PDFBox" to "Apache 2.0", "Java Native Access" to "Apache 2.0", "OpenJDK" to "GPL 2.0 + Classpath Exception",
)
