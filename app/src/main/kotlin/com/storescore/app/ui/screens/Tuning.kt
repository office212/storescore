package com.storescore.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.R
import com.storescore.app.core.removeRecipe
import com.storescore.app.core.restored
import com.storescore.app.core.saveRecipe
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.engine.catalog.MusicTerms
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.ScaleId
import kotlin.math.roundToInt

private val SLOWEST = com.storescore.engine.share.Link.TEMPO.first
private val FASTEST = com.storescore.engine.share.Link.TEMPO.last

/** Everything about a recipe besides style and players. Each change is heard in the stream behind the sheet. */
@Composable
internal fun ColumnScope.TuningPanel(recipe: MusicRecipe, onDone: () -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val studio = graph.studio; val recipes = studio.recipes
    val state by studio.state.collectAsStateWithLifecycle()
    val mine by library { it.recipes }
    var naming by rememberSaveable { mutableStateOf(false) }
    val style = str(R.string.tune_by_style); val c = StoreTheme.colors
    Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(bottom = Space.lg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg), Arrangement.spacedBy(Space.sm)) {
            StoreButton(str(R.string.tune_refresh), { studio.refresh(); onDone() }, icon = StoreIcons.Dice)
        }
        val usual = remember(recipe) { recipes.bpm(recipe.copy(bpm = null)) }
        val bpm = recipe.bpm ?: ((usual.first + usual.last) / 2)
        Knob(str(R.string.tune_tempo), recipe.bpm?.let { str(R.string.tune_tempo_value, it) } ?: style, recipe.bpm != null, { studio.change { it.copy(bpm = null) } }) {
            Fader((bpm - SLOWEST).toFloat() / (FASTEST - SLOWEST), { f -> studio.change { it.copy(bpm = (SLOWEST + f * (FASTEST - SLOWEST)).roundToInt()) } }, str(R.string.tune_tempo), str(R.string.tune_tempo_value, bpm))
        }
        val energy = recipes.energy(recipe)
        val percent = str(R.string.cmp_percent, (energy * 100).roundToInt())
        Knob(str(R.string.tune_energy), if (recipe.energy == null) style else percent, recipe.energy != null, { studio.change { it.copy(energy = null) } }) {
            Fader(energy, { f -> studio.change { it.copy(energy = f) } }, str(R.string.tune_energy), percent)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { for (t in listOf(R.string.tune_calm, R.string.tune_lively)) Text(str(t), style = StoreTheme.type.caption, color = c.inkMuted) }
        }
        val scales = remember(recipe.styleId) { recipes.scales(recipe) }; val rhythms = remember(recipe.styleId) { recipes.rhythms(recipe) }
        Choice(str(R.string.scale), scales.map { ChipItem(it.name, MusicTerms.scale(it).text()) }, recipe.scale?.name, str(R.string.tune_auto)) { id -> studio.change { it.copy(scale = id?.let(ScaleId::valueOf)) } }
        Choice(str(R.string.rhythm), rhythms.map { ChipItem(it.name, MusicTerms.rhythm(it).text()) }, recipe.rhythm?.name, style) { id -> studio.change { it.copy(rhythm = id?.let(RhythmId::valueOf)) } }
        Knob(str(R.string.tune_length), lengthText(state.lengthSec), false, {}) {}
        FilterBar(LENGTHS.map { ChipItem(it.toString(), lengthText(it)) }, setOf(state.lengthSec.toString()), { studio.setLength(it.toInt()) })
        SwitchRow(str(R.string.tune_going), state.keepGoing, studio::setKeepGoing, subtitle = str(R.string.tune_going_text))
        Seam(Modifier.padding(horizontal = Space.lg, vertical = Space.sm))
        SettingsRow(str(R.string.recipe_save), icon = StoreIcons.Save, onClick = { naming = true })
        if (mine.isNotEmpty()) {
            SectionHeader(str(R.string.recipes), Modifier.padding(horizontal = Space.lg))
            val undo = str(R.string.undo)
            for (r in mine) Row(verticalAlignment = Alignment.CenterVertically) {
                val gone = str(R.string.removed_named, r.name)
                SettingsRow(r.name, Modifier.weight(1f), subtitle = Styles.find(r.recipe.styleId)?.name?.text(), onClick = { studio.open(r.recipe); onDone() })
                StoreIconButton(StoreIcons.Delete, str(R.string.delete_named, r.name), {
                    val before = graph.library.data.value.recipes
                    graph.library.removeRecipe(r.id)
                    nav.say(gone, undo) { graph.library.update { d -> d.copy(recipes = d.recipes.restored(before) { it.id == r.id || it.recipe == r.recipe }) } }
                }, Modifier.padding(end = Space.xs), tint = c.inkMuted)
            }
        }
    }
    val kept = str(R.string.recipe_saved)
    if (naming) NameDialog(str(R.string.recipe_save), str(R.string.recipe_name), recipes.name(recipe).text(), str(R.string.save), { naming = false }) { graph.library.saveRecipe(recipe, it); naming = false; nav.say(kept) }
}

private val LENGTHS = listOf(60, 120, 180, 210, 300, 600, 900, 1800, 3600, 7200, 14400)

/** A title with its present value, and a way back to what the style does by itself. */
@Composable
private fun Knob(title: String, value: String, changed: Boolean, onReset: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
        val c = StoreTheme.colors
        Row(Modifier.fillMaxWidth().heightIn(min = Space.touch), Arrangement.spacedBy(Space.md), Alignment.CenterVertically) {
            Text(title, style = StoreTheme.type.titleSmall, color = c.ink)
            Text(value, Modifier.weight(1f), style = StoreTheme.type.bodySmall, color = c.inkMuted)
            if (changed) StoreButton(str(R.string.tune_by_style), onReset, style = ButtonStyle.Quiet)
        }
        content()
    }

@Composable
private fun Choice(title: String, all: List<ChipItem>, selected: String?, byStyle: String, onPick: (String?) -> Unit) {
    Knob(title, all.firstOrNull { it.id == selected }?.text ?: byStyle, selected != null, { onPick(null) }) {}
    FilterBar(all, setOfNotNull(selected), { onPick(if (it == selected) null else it) })
}
