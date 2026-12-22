package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.*

/** Drums need a kit and melodies need pitches, so a role is offered only what can play it. */
internal fun InstrumentInfo.fits(role: Role): Boolean = kit == (role == Role.DRUMS || role == Role.PERC)

private fun InstrumentInfo.matches(words: List<String>): Boolean {
    val all = "${name.en} ${name.he} ${category.title.en} ${category.title.he}".lowercase()
    return words.all { it in all }
}

/**
 * All instruments by category, each with a sample. For a [role] of the music that is playing it is a chooser;
 * without one it is a catalog with favourites.
 */
@Composable
fun InstrumentsScreen(role: Role? = null) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val bank = LocalInstruments.current
    val audition = rememberAudition()
    var text by rememberSaveable { mutableStateOf("") }
    val choices = remember(bank, role) { bank.all.filter { role == null || it.fits(role) }.groupBy { it.category }.toSortedMap() }
    var only by rememberSaveable { mutableStateOf(if (role == Role.BASS) InstrumentCategory.BASS.name else null) }
    val favorites by library { it.favoriteInstruments.toSet() }
    val current by player { s -> role?.let { r -> s.mixer.of(r).instrumentId ?: s.now?.parts?.firstOrNull { it.first == r }?.second } }
    val shown = remember(choices, text, only) {
        val words = text.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        choices.filterKeys { words.isNotEmpty() || only == null || it.name == only }.mapValues { (_, v) -> v.filter { it.matches(words) } }.filterValues { it.isNotEmpty() }
    }
    Page(if (role == null) str(R.string.all_instruments) else str(R.string.choose_instrument, role.title.text())) {
        SearchField(text, { text = it }, str(R.string.search_instruments), Modifier.padding(horizontal = Space.lg))
        FilterBar(choices.keys.map { ChipItem(it.name, it.title.text(), StoreIcons.of(it)) }, setOfNotNull(only), { only = if (only == it) null else it }, Modifier.padding(vertical = Space.xs))
        if (shown.isEmpty()) { EmptyState(str(R.string.no_instruments), str(R.string.no_instruments_text), CoverKey(StyleCategory.WORLD, "empty"), Modifier.verticalScroll(rememberScrollState()), str(R.string.cmp_clear_search), { text = "" }); return@Page }
        LazyVerticalGrid(GridCells.Adaptive(300.dp), contentPadding = PaddingValues(start = Space.lg, end = Space.lg, bottom = Space.xl), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            if (role == null && only == null && text.isBlank()) item("count", { GridItemSpan(maxLineSpan) }) {
                Text(plural(R.plurals.instruments, bank.all.size) + ". " + str(R.string.instruments_text), Modifier.padding(vertical = Space.xs), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
            }
            for ((cat, list) in shown) {
                item(cat.name, { GridItemSpan(maxLineSpan) }) { SectionHeader(cat.title.text()) }
                items(list, key = { it.id }, contentType = { "i" }) { i ->
                    val on = i.id == current
                    val press: () -> Unit = {
                        if (role == null) graph.player.auditionInstrument(i.id)
                        else { val m = graph.player.state.value.mixer; graph.player.setMixer(m.with(role, m.of(role).copy(instrumentId = i.id))); nav.back() }
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = press).semantics { if (role != null) selected = on }, Arrangement.spacedBy(Space.sm), Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(if (on) StoreTheme.colors.primarySoft else StoreTheme.colors.surface, Shape.medium).then(if (on) Modifier.border(2.dp, StoreTheme.colors.metal, Shape.medium) else Modifier), Alignment.Center) {
                            Icon(StoreIcons.of(i.category), null, Modifier.size(24.dp), tint = if (on) StoreTheme.colors.onPrimarySoft else StoreTheme.colors.inkMuted)
                        }
                        Column(Modifier.weight(1f).padding(horizontal = Space.xs)) {
                            Text(i.name.text(), style = StoreTheme.type.titleSmall, color = if (on) StoreTheme.colors.accent else StoreTheme.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (on) Text(str(R.string.plays_now), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
                        }
                        AuditionButton(i.name.text(), audition.ofInstrument(i.id), audition.progress, { graph.player.auditionInstrument(i.id) })
                        if (role == null) HeartButton(i.name.text(), i.id in favorites, { graph.toggleInstrument(i.id) })
                    }
                }
            }
        }
    }
}
