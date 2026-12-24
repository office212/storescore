package com.storescore.app.ui.screens

import com.storescore.engine.model.InstrumentInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.R
import com.storescore.app.platform.mouseDrag
import com.storescore.app.core.AppGraph
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.*
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.InstrumentArt
import com.storescore.engine.catalog.*
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.StyleCategory

/** The recipe the stream opens with: the music that fits the shop, played by those who always play it. */
internal fun AppGraph.firstRecipe() = MusicRecipe(Presets.firstFor(business()).styles.first().styleId)

/** A page that changes the recipe of the stream, in the light of its style. */
@Composable
private fun RecipePage(title: String, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.(MusicRecipe) -> Unit) {
    val graph = LocalGraph.current
    val state by graph.studio.state.collectAsStateWithLifecycle()
    val ready = catalogReady()
    LaunchedEffect(ready) { if (ready && graph.studio.state.value.feed == null) graph.studio.open(graph.firstRecipe()) }
    val recipe = state.feed?.recipe
    InLight(if (ready) recipe?.let { Styles.find(it.styleId)?.category } else null) {
        Box(Modifier.fillMaxSize().background(StoreTheme.colors.background)) { Page(title, actions = actions) { if (ready && recipe != null) content(recipe) } }
    }
}

/** Who plays. Every touch changes the stream behind this page at once and lets the instrument be heard. */
@Composable
fun BandScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current; val bank = LocalInstruments.current
    val audition = rememberAudition()
    val most = MusicRecipe.MAX_INSTRUMENTS
    val full = str(R.string.band_full); val one = str(R.string.band_one); val c = StoreTheme.colors
    RecipePage(str(R.string.band_title)) { recipe ->
        val chosen = remember(recipe) { graph.studio.recipes.instruments(recipe) }
        val lit = remember(chosen) { chosen.toSet() }
        fun turn(id: String) {
            if (id in lit) { if (chosen.size == 1) nav.say(one) else graph.studio.change { it.copy(instruments = chosen - id) } }
            else if (chosen.size >= most) nav.say(full)
            else { graph.studio.change { it.copy(instruments = chosen + id) }; graph.player.auditionInstrument(id) }
        }
        // What the styles around this one are played with, most used first; the shelves behind hold everything else.
        val category = Styles.find(recipe.styleId)?.category
        val usual = remember(category) {
            Styles.all.filter { it.category == category }.flatMap { it.instruments.values.distinct() }.filter(bank::has).groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(9).map { bank.info(it.key) }
        }
        var about by remember { mutableStateOf<InstrumentInfo?>(null) }
        about?.let { SoundDialog(it, it.name.text(), isHebrew()) { about = null } }
        val shelves = @Composable { column: ColumnScope -> with(column) { InstrumentShelves(bank.all, suggested = usual) { i ->
            val sounding = audition.ofInstrument(i.id) != AuditionState.Idle
            InstrumentTile(i, i.name.text(), i.id in lit, { turn(i.id) }, sample = if (sounding) audition.progress else null, onAbout = { about = i })
        } } }
        val hear = { graph.player.stopAudition(); nav.back(); graph.studio.state.value.feed?.let { f -> runCatching { f.at(0) }.getOrNull()?.let(graph.studio::play) }; Unit }
        if (windowDp().height < 480.dp) Row(Modifier.weight(1f)) { Column(Modifier.weight(1f)) { shelves(this) }; BandTray(chosen, ::turn, Modifier.width(232.dp).fillMaxHeight(), side = true, onHear = hear) }
        else { shelves(this); BandTray(chosen, ::turn, Modifier.fillMaxWidth(), onHear = hear) }
    }
}

/** Those who were chosen, always in view. A tap lets one go. */
@Composable
private fun BandTray(chosen: List<String>, onTurn: (String) -> Unit, modifier: Modifier, side: Boolean = false, onHear: () -> Unit) {
    val c = StoreTheme.colors; val bank = LocalInstruments.current
    Column(
        modifier.background(c.raised).drawBehind {
            val x = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) size.width else 0f
            drawLine(c.metal, if (side) Offset(x, 0f) else Offset.Zero, if (side) Offset(x, size.height) else Offset(size.width, 0f), 1.5.dp.toPx())
        }.navigationBarsPadding().padding(vertical = Space.sm),
        Arrangement.spacedBy(Space.xs, if (side) Alignment.Bottom else Alignment.Top),
    ) {
        val row = rememberLazyListState()
        LaunchedEffect(chosen.size) { if (chosen.isNotEmpty()) row.animateScrollToItem(chosen.size - 1) }
        LazyRow(Modifier.fillMaxWidth().mouseDrag(row), row, contentPadding = PaddingValues(horizontal = Space.md)) {
            items(chosen, key = { it }) { id ->
                val name = instrumentName(id); val remove = str(R.string.band_remove, name)
                Box(Modifier.animateItem().clickable(role = Role.Button) { onTurn(id) }.semantics { contentDescription = remove }.padding(horizontal = Space.sm, vertical = Space.xs)) {
                    InstrumentArt(id, if (bank.has(id)) bank.info(id).category else null, Modifier.height(56.dp))
                }
            }
        }
        if (side) Column(Modifier.padding(horizontal = Space.lg), Arrangement.spacedBy(Space.sm)) {
            Text(str(R.string.band_count, chosen.size, MusicRecipe.MAX_INSTRUMENTS), style = StoreTheme.type.label, color = c.inkMuted)
            StoreButton(str(R.string.band_hear), onHear, Modifier.fillMaxWidth(), icon = StoreIcons.Play)
        } else Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg), Arrangement.spacedBy(Space.md), Alignment.CenterVertically) {
            IconLabels { Text(str(R.string.band_count, chosen.size, MusicRecipe.MAX_INSTRUMENTS), Modifier.weight(1f), style = StoreTheme.type.label, color = c.inkMuted, maxLines = 2) }
            StoreButton(str(R.string.band_hear), onHear, icon = StoreIcons.Play)
        }
    }
}

/** The style of the recipe. The chosen instruments stay; scale, rhythm and tempo follow the new style. */
@Composable
fun BandStyleScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val q = rememberStyleQuery(); val audition = rememberAudition()
    val favorites by library { it.favoriteStyles.toSet() }
    RecipePage(str(R.string.band_style_title)) { recipe ->
        SearchField(q.text, { q.text = it }, str(R.string.search_styles), Modifier.padding(horizontal = Space.lg))
        FilterBar(StyleCategory.entries.map { ChipItem(it.name, it.title.text()) }, q.filters.categories.mapTo(HashSet()) { it.name }, { id ->
            val cat = StyleCategory.valueOf(id); q.filters = StyleFilters(categories = if (cat in q.filters.categories) emptySet() else setOf(cat))
        }, Modifier.padding(vertical = Space.xs))
        val hits = rememberHits(q) ?: return@RecipePage
        if (hits.isEmpty()) EmptyState(str(R.string.no_styles), str(R.string.no_styles_text), CoverKey(StyleCategory.SPA, "empty"), Modifier.verticalScroll(rememberScrollState()), str(R.string.filters_reset), { q.text = ""; q.filters = StyleFilters() })
        else LazyVerticalGrid(GridCells.Adaptive(340.dp), contentPadding = PaddingValues(bottom = Space.xxxl)) {
            familyRows(hits, audition, favorites, recipe.styleId) { s ->
                graph.studio.change { it.copy(styleId = s.id, scale = null, rhythm = null, bpm = null) }; nav.back()
            }
        }
    }
}
