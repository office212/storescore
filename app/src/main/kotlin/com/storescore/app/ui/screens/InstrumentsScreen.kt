package com.storescore.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.InstrumentInfo
import com.storescore.engine.model.Role
import com.storescore.engine.model.StyleCategory
import kotlinx.coroutines.launch

/** Drums need a kit and melodies need pitches, so a role is offered only what can play it. */
internal fun InstrumentInfo.fits(role: Role): Boolean = kit == (role == Role.DRUMS || role == Role.PERC)

private fun InstrumentInfo.matches(words: List<String>): Boolean {
    val all = "${name.en} ${name.he} ${category.title.en} ${category.title.he}".lowercase()
    return words.all { it in all }
}

private class Shelf(val id: String, val title: String, val count: Boolean, val instruments: List<InstrumentInfo>)

/** Shelves of instruments by category, with a search field and a row of chips that jumps from shelf to shelf. [suggested] stand on a shelf of their own in front. */
@Composable
internal fun ColumnScope.InstrumentShelves(instruments: List<InstrumentInfo>, first: InstrumentCategory? = null, note: String? = null, bottom: Dp = Space.xl, suggested: List<InstrumentInfo> = emptyList(), tile: @Composable (InstrumentInfo) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val front = str(R.string.band_fits); val he = isHebrew()
    val shelves = remember(instruments, suggested, text, he) {
        val words = text.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        (if (suggested.isNotEmpty() && words.isEmpty()) listOf(Shelf("front", front, false, suggested)) else emptyList()) +
            instruments.filter { it.matches(words) }.groupBy { it.category }.toSortedMap().map { (c, l) -> Shelf(c.name, c.title.get(he), true, l) }
    }
    val grid = rememberLazyGridState(); val scope = rememberCoroutineScope()
    // Where each shelf begins in the grid, after the note and the legend: a heading, then its instruments.
    val starts = remember(shelves, note) { var at = if (note != null) 2 else 1; shelves.map { s -> (s.id to at).also { at += s.instruments.size + 1 } } }
    LaunchedEffect(Unit) { if (first != null && grid.firstVisibleItemIndex == 0) starts.firstOrNull { it.first == first.name }?.let { grid.scrollToItem(it.second) } }
    val here by remember(starts) { derivedStateOf { val at = grid.firstVisibleItemIndex; (starts.lastOrNull { it.second <= at } ?: starts.firstOrNull())?.first } }
    val chips = rememberLazyListState()
    LaunchedEffect(here) { starts.indexOfFirst { it.first == here }.let { if (it >= 0) chips.animateScrollToItem((it - 1).coerceAtLeast(0)) } }

    val low = windowDp().height < 480.dp
    val search = @Composable { m: Modifier -> SearchField(text, { text = it }, str(R.string.search_instruments), m) }
    if (!low || shelves.isEmpty()) search(Modifier.padding(horizontal = Space.lg))
    if (shelves.isEmpty()) {
        EmptyState(str(R.string.no_instruments), str(R.string.no_instruments_text), CoverKey(StyleCategory.WORLD, "empty"), Modifier.weight(1f).verticalScroll(rememberScrollState()), str(R.string.cmp_clear_search), { text = "" })
        return
    }
    val bar = @Composable { m: Modifier -> FilterBar(shelves.map { ChipItem(it.id, it.title) }, setOfNotNull(here), { id -> scope.launch { grid.animateScrollToItem(starts.first { it.first == id }.second) } }, m, state = chips) }
    // On its side a phone has width to spare and no height.
    if (low) Row(Modifier.padding(bottom = Space.xs), verticalAlignment = Alignment.CenterVertically) { search(Modifier.padding(start = Space.lg).weight(0.4f)); bar(Modifier.weight(0.6f)) }
    else bar(Modifier.padding(vertical = Space.xs))
    val columns = if (windowDp().width < 380.dp && LocalDensity.current.fontScale > 1.3f) GridCells.Fixed(2) else GridCells.Adaptive(textual(80.dp))
    LazyVerticalGrid(columns, Modifier.weight(1f), grid, contentPadding = PaddingValues(start = Space.lg, end = Space.lg, bottom = bottom)) {
        if (note != null) item("note", { GridItemSpan(maxLineSpan) }) { Text(note, Modifier.padding(vertical = Space.xs), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted) }
        item("legend", { GridItemSpan(maxLineSpan) }) { SoundLegend(Modifier.padding(vertical = Space.xs)) }
        for (s in shelves) {
            item(s.id, { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.padding(top = Space.sm), Arrangement.spacedBy(Space.md)) {
                    Text(s.title, Modifier.weight(1f).alignByBaseline().semantics { heading() }, style = StoreTheme.type.headline, color = StoreTheme.colors.ink)
                    if (s.count) Text(s.instruments.size.toString(), Modifier.alignByBaseline(), style = StoreTheme.type.label, color = StoreTheme.colors.inkMuted)
                }
            }
            items(s.instruments, key = { s.id + it.id }, contentType = { "i" }) { tile(it) }
        }
    }
}

/**
 * All instruments by category, each with a sample. For a [role] of the music that is playing it is a chooser;
 * without one it is a catalog with favourites.
 */
@Composable
fun InstrumentsScreen(role: Role? = null) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val bank = LocalInstruments.current
    val audition = rememberAudition()
    val all = remember(bank, role) { bank.all.filter { role == null || it.fits(role) } }
    val favorites by library { it.favoriteInstruments.toSet() }
    val current by player { s -> role?.let { r -> s.mixer.of(r).instrumentId ?: s.now?.parts?.firstOrNull { it.first == r }?.second } }
    val now = str(R.string.plays_now)
    var about by remember { mutableStateOf<InstrumentInfo?>(null) }
    about?.let { SoundDialog(it, it.name.text(), isHebrew()) { about = null } }
    Page(if (role == null) str(R.string.all_instruments) else str(R.string.choose_instrument, role.title.text())) {
        InstrumentShelves(all, if (role == Role.BASS) InstrumentCategory.BASS else null, if (role == null) plural(R.plurals.instruments, bank.all.size) + ". " + str(R.string.instruments_text) else null) { i ->
            val on = if (role == null) i.id in favorites else i.id == current
            val sounding = audition.ofInstrument(i.id) != AuditionState.Idle
            InstrumentTile(i, i.name.text(), on || sounding, {
                if (role == null) graph.player.auditionInstrument(i.id)
                else { val m = graph.player.state.value.mixer; graph.player.setMixer(m.with(role, m.of(role).copy(instrumentId = i.id))); nav.back() }
            }, selectable = role != null, state = if (role != null && on) now else null, sample = if (sounding) audition.progress else null, onAbout = { about = i }) {
                if (role == null) HeartButton(i.name.text(), on, { graph.toggleInstrument(i.id) }, Modifier.align(Alignment.TopEnd))
                else AuditionButton(i.name.text(), audition.ofInstrument(i.id), audition.progress, { graph.player.auditionInstrument(i.id) }, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}
