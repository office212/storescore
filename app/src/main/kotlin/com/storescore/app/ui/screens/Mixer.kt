package com.storescore.app.ui.screens

import com.storescore.engine.catalog.BusinessType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.storescore.app.core.PlayerStatus
import com.storescore.app.R
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.theme.LocalLight
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.LightField
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PartMix
import com.storescore.engine.model.StyleCategory
import kotlin.math.roundToInt

/** The players on stage. Everything here is heard at once, without restarting the music. */
@Composable
fun MixerScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current; val bank = LocalInstruments.current
    val parts by player { it.now?.parts.orEmpty() }
    val mixer by player { it.mixer }
    val volume by player { it.volume }
    val title by player { it.now?.title }
    val undo = str(R.string.undo); val reset = str(R.string.mixer_reset_done)
    Page(str(R.string.mixer), actions = {
        if (mixer != MixerState()) StoreButton(str(R.string.reset), { val before = mixer; graph.player.setMixer(MixerState()); nav.say(reset, undo) { graph.player.setMixer(before) } }, style = ButtonStyle.Quiet)
    }) {
        if (parts.isEmpty()) {
            if (!catalogReady()) return@Page
            val last by library { d -> d.recentStyles.firstOrNull()?.let(::styleCover) ?: (d.settings.type ?: BusinessType.CAFE).picture }
            EmptyState(str(R.string.mixer_empty), str(R.string.mixer_empty_text), last, Modifier.verticalScroll(rememberScrollState()), str(R.string.studio_players), { nav.go(Route.Band) })
            return@Page
        }
        val tall = windowDp().let { it.height >= 1000.dp && it.width >= 600.dp }
        val ground = StoreTheme.colors.background
        val at by player { s -> s.now?.let { it.styleId to it.request.seed } }
        val playing by player { it.status == PlayerStatus.PLAYING }
        val light = at?.takeIf { catalogReady() }?.let { (id, seed) -> styleCover(id).category to seed } ?: (LocalLight.current to 0L)
        LazyVerticalGrid(GridCells.Adaptive(330.dp), contentPadding = PaddingValues(bottom = Space.xl), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            // A tall page has room to spare: the players stand under the light of the music they play.
            if (tall) item("light", { GridItemSpan(maxLineSpan) }) {
                LightField(light.first, light.second, Modifier.fillMaxWidth().height(windowDp().height * 0.52f).drawWithContent {
                    drawContent(); drawRect(Brush.verticalGradient(0f to ground, 0.16f to ground.copy(alpha = 0f), 0.7f to ground.copy(alpha = 0f), 1f to ground))
                }, graph.player::levels, playing)
            }
            item("title", { GridItemSpan(maxLineSpan) }) {
                Text(str(R.string.mixer_text, title?.text().orEmpty()), Modifier.padding(horizontal = Space.lg, vertical = Space.xs), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
            }
            items(parts, key = { it.first.name }) { (role, id) ->
                val mix = mixer.of(role)
                // Follows the finger here and reaches the engine on release, because a change re-renders the music ahead.
                var level by remember(mix.volume) { mutableFloatStateOf(mix.volume) }
                fun set(m: PartMix) = graph.player.setMixer(graph.player.state.value.mixer.with(role, m))
                Column {
                    InstrumentRow(
                        id, if (bank.has(id)) bank.info(id).category else null, instrumentName(id), role.title.text(),
                        level / 2, { level = it * 2 }, mix.mute, { set(mix.copy(mute = !mix.mute)) }, mix.solo, { set(mix.copy(solo = !mix.solo)) },
                        { nav.go(Route.Instruments(role.name)) }, audible = mixer.gain(role) > 0f || mix.volume == 0f && !mix.mute,
                        onVolumeCommitted = { set(mix.copy(volume = level)) }, volumeText = str(R.string.cmp_percent, (level * 100).roundToInt()),
                    )
                    Seam(Modifier.padding(horizontal = Space.lg))
                }
            }
            item("all", { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
                    var level by remember(volume) { mutableFloatStateOf(volume) }
                    val label = str(R.string.overall_volume)
                    Row {
                        Text(label, Modifier.weight(1f), style = StoreTheme.type.titleSmall, color = StoreTheme.colors.ink)
                        Text(str(R.string.cmp_percent, (level * 100).roundToInt()), style = StoreTheme.type.label, color = StoreTheme.colors.inkMuted)
                    }
                    Fader(level, { level = it; graph.player.setVolume(it) }, label, str(R.string.cmp_percent, (level * 100).roundToInt()))
                }
            }
        }
    }
}
