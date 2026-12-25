package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.components.*
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme

// The parts of the settings that are about the browser, under the names the shared screens know from AndroidScreens.kt.

/** What keeps the music going all day: the page has to stay open, and the device awake. */
@Composable
fun ReliabilityScreen() = Page(str(R.string.reliability)) {
    Scrolling {
        Text(str(R.string.rel_intro), Modifier.padding(bottom = Space.xs), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted)
        Fact(StoreIcons.Window, str(R.string.web_open), str(R.string.web_open_text))
        Fact(StoreIcons.Repeat, str(R.string.web_net), str(R.string.web_net_text))
        Fact(StoreIcons.Library, str(R.string.web_kept), str(R.string.web_kept_text))
        Fact(StoreIcons.Theme, str(R.string.desk_sleep), str(R.string.web_sleep_text))
        Fact(StoreIcons.Info, str(R.string.web_app), str(R.string.web_app_text))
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

/** Nobody has to be asked before the page may show its controls. */
@Composable
fun NotificationOffer(@Suppress("unused") playing: Boolean, @Suppress("unused") modifier: Modifier = Modifier) = Unit

/** A browser with an assistant finds the tools of the page by itself: see WebTools.kt. */
@Composable
fun AssistantRows() = Unit

internal val LIBRARIES = listOf(
    "Kotlin, kotlinx.coroutines, kotlinx.serialization, kotlinx-datetime" to "Apache 2.0", "Compose Multiplatform, Material 3, Navigation, Lifecycle" to "Apache 2.0",
    "Skia" to "BSD 3-Clause", "js-joda" to "BSD 3-Clause",
)
