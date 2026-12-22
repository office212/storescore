package com.storescore.app.ui.screens

import com.storescore.app.ui.theme.InLight
import com.storescore.app.ui.visual.LightField
import androidx.compose.ui.text.style.TextOverflow
import com.storescore.engine.model.MusicRecipe
import com.storescore.app.ui.theme.world
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Brush
import com.storescore.app.ui.theme.Lamplit
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.catalog.*
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.session.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// --- Searching ---

/** What the owner is looking for. Survives rotation. */
@Stable
class StyleQuery(text: String = "", filters: StyleFilters = StyleFilters()) {
    var text by mutableStateOf(text)
    var filters by mutableStateOf(filters)
    val blank: Boolean get() = text.isBlank() && filters == StyleFilters()
    val activeFilters: Int get() = with(filters) { categories.size + moods.size + tempo.size + instruments.size }

    companion object {
        val Saver = listSaver<StyleQuery, ArrayList<String>>(
            { q -> listOf(arrayListOf(q.text), ArrayList(q.filters.categories.map { it.name }), ArrayList(q.filters.moods.map { it.name }), ArrayList(q.filters.tempo.map { it.name }), ArrayList(q.filters.instruments)) },
            { (t, c, m, p, i) -> StyleQuery(t[0], StyleFilters(c.map(StyleCategory::valueOf).toSet(), m.map(Mood::valueOf).toSet(), p.map(TempoClass::valueOf).toSet(), i.toSet())) },
        )
    }
}

@Composable
fun rememberStyleQuery(): StyleQuery = rememberSaveable(saver = StyleQuery.Saver) { StyleQuery() }

/** One recipe, shown by its best match, so thousands of variations never become a wall. */
@Immutable
class FamilyHit(val family: StyleFamily, val best: StyleSpec) { val plain: Boolean get() = best.id == family.id }

internal fun familyHits(q: String, filters: StyleFilters, he: Boolean): List<FamilyHit> {
    val seen = LinkedHashMap<String, FamilyHit>()
    for (s in Styles.search(q, he, filters)) { val f = Styles.familyOf(s.id) ?: continue; if (f.id !in seen) seen[f.id] = FamilyHit(f, s) }
    return seen.values.toList()
}

/** Null while the first search runs; afterwards the last answer stays until the next one is ready. */
@Composable
fun rememberHits(q: StyleQuery): List<FamilyHit>? {
    val he = isHebrew()
    var hits by remember { mutableStateOf<List<FamilyHit>?>(null) }
    LaunchedEffect(q.text, q.filters, he) {
        // Wait for a pause in typing.
        if (hits != null && q.text.isNotEmpty()) delay(180)
        hits = withContext(Dispatchers.Default) { familyHits(q.text, q.filters, he) }
    }
    return hits
}

@Composable
private fun moodChips() = Mood.entries.map { ChipItem(it.name, it.title.text()) }

private fun <T> Set<T>.flip(x: T) = if (x in this) this - x else this + x

/** Search field, moods and the filter sheet, shared by the catalog and the music picker. */
@Composable
fun StyleSearchBar(q: StyleQuery, modifier: Modifier = Modifier) {
    var sheet by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        SearchField(q.text, { q.text = it }, str(R.string.search_styles), Modifier.padding(horizontal = Space.lg))
        FilterBar(
            moodChips(), q.filters.moods.mapTo(HashSet()) { it.name }, { id -> q.filters = q.filters.copy(moods = q.filters.moods.flip(Mood.valueOf(id))) },
            Modifier.padding(vertical = Space.xs), activeFilters = q.activeFilters, onOpenFilters = { sheet = true },
        )
    }
    if (sheet) StoreSheet(str(R.string.filters), { sheet = false }) { FilterPanel(q) { sheet = false } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.FilterPanel(q: StyleQuery, onDone: () -> Unit) {
    val f = q.filters; val bank = LocalInstruments.current
    // Only instruments some style really uses by default can narrow the list.
    val used = produceState(emptyList<Pair<InstrumentCategory, List<String>>>(), bank) {
        value = withContext(Dispatchers.Default) {
            Styles.all.flatMapTo(HashSet()) { it.instruments.values }.filter(bank::has).groupBy { bank.info(it).category }.toSortedMap().map { (k, v) -> k to v.sorted() }
        }
    }.value
    @Composable fun <T> group(title: String, all: List<Pair<T, String>>, on: Set<T>, set: (T) -> Unit) {
        Text(title, Modifier.padding(top = Space.md).semantics { heading() }, style = StoreTheme.type.label, color = StoreTheme.colors.inkMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) { for ((v, t) in all) StoreChip(t, v in on, { set(v) }) }
    }
    LazyColumn(Modifier.weight(1f, false), contentPadding = PaddingValues(horizontal = Space.lg)) {
        item { group(str(R.string.filter_tempo), TempoClass.entries.map { it to it.title.text() }, f.tempo) { q.filters = f.copy(tempo = f.tempo.flip(it)) } }
        item { group(str(R.string.filter_mood), Mood.entries.map { it to it.title.text() }, f.moods) { q.filters = f.copy(moods = f.moods.flip(it)) } }
        item { group(str(R.string.filter_category), StyleCategory.entries.map { it to it.title.text() }, f.categories) { q.filters = f.copy(categories = f.categories.flip(it)) } }
        for ((cat, ids) in used) item(cat) { group(str(R.string.filter_with, cat.title.text()), ids.map { it to bank.info(it).name.text() }, f.instruments) { q.filters = f.copy(instruments = f.instruments.flip(it)) } }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm), Arrangement.spacedBy(Space.sm, Alignment.End)) {
        StoreButton(str(R.string.filters_clear), { q.filters = StyleFilters() }, style = ButtonStyle.Quiet, enabled = q.activeFilters > 0)
        StoreButton(str(R.string.filters_show), onDone)
    }
}

/** Results as rows, one per recipe. */
fun LazyGridScope.familyRows(hits: List<FamilyHit>, audition: AuditionView, favorites: Set<String>, playing: String?, onClick: ((StyleSpec) -> Unit)? = null) =
    items(hits, key = { it.family.id }, contentType = { "family" }) { h ->
        CatalogRow(h.best, audition, h.best.id in favorites, title = (if (h.plain) h.family.name else h.best.name).text(), playing = h.best.id == playing, onClick = onClick?.let { f -> { f(h.best) } })
    }

@Composable
private fun playingStyle(): State<String?> = player { it.now?.styleId }

// --- The catalog ---

@Composable
fun StylesScreen() {
    val nav = LocalNav.current
    val q = rememberStyleQuery()
    val ready = catalogReady(); val audition = rememberAudition()
    val favorites by library { it.favoriteStyles.toSet() }
    val playing by playingStyle()
    Column(Modifier.fillMaxSize()) {
        StoreTopBar(str(R.string.styles)) { StoreIconButton(StoreIcons.Heart, str(R.string.favorites), { nav.go(Route.Favorites) }) }
        StyleSearchBar(q)
        if (!ready) return@Column
        if (q.blank) Doors() else {
            val hits = rememberHits(q)
            if (hits != null && hits.isEmpty()) EmptyState(str(R.string.no_styles), str(R.string.no_styles_text), CoverKey(StyleCategory.SPA, "empty"), Modifier.verticalScroll(rememberScrollState()), str(R.string.filters_reset), { q.text = ""; q.filters = StyleFilters() })
            else if (hits != null) LazyVerticalGrid(GridCells.Adaptive(340.dp), contentPadding = PaddingValues(bottom = Space.xl)) { familyRows(hits, audition, favorites, playing) }
        }
    }
}

@Composable
private fun Doors() {
    val nav = LocalNav.current; val c = StoreTheme.colors
    val count = provenStyles(); val bank = LocalInstruments.current
    val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    LazyVerticalGrid(
        GridCells.Adaptive(textual(156.dp)), contentPadding = PaddingValues(start = Space.lg, end = Space.lg, top = Space.xs, bottom = Space.xl),
        horizontalArrangement = Arrangement.spacedBy(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        if (count != null) item("count", full) { Text(plural(R.plurals.styles_proven, count), style = StoreTheme.type.bodySmall, color = c.inkMuted) }
        items(StyleCategory.entries, key = { it.name }) { cat ->
            Poster(CoverKey(cat, "tile"), cat.title.text(), { nav.go(Route.Category(cat.name)) }, Modifier.heightIn(min = 168.dp), if (count != null) plural(R.plurals.styles, Styles.countByCategory[cat] ?: 0) else null, large = true)
        }
        item("more", full) { SectionHeader(str(R.string.more_ways)) }
        item("presets") { Poster(CoverKey(StyleCategory.CAFE, "mixes"), str(R.string.home_mixes), { nav.go(Route.Presets) }, Modifier.heightIn(min = 120.dp), large = true) }
        item("instruments") { Poster(CoverKey(StyleCategory.CLASSICAL, "players"), str(R.string.all_instruments), { nav.go(Route.Instruments()) }, Modifier.heightIn(min = 120.dp), plural(R.plurals.instruments, bank.all.size), large = true) }
    }
}

/** The window of a genre with its name in the shade below, for the top of its page. */
@Composable
private fun Window(category: StyleCategory) = Box(Modifier.fillMaxWidth().height(300.dp)) {
    LightField(category, 3, Modifier.matchParentSize(), calmTop = 60.dp, calmBottom = 232.dp)
    val count = provenStyles()
    Column(Modifier.align(Alignment.BottomStart).padding(horizontal = Space.lg, vertical = Space.sm), Arrangement.spacedBy(Space.xxs)) {
        HeroTitle(category.title.text(), largest = 48.dp, maxLines = 2)
        if (count != null) Text(plural(R.plurals.styles, Styles.countByCategory[category] ?: 0), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
    }
}

@Composable
fun CategoryScreen(name: String) {
    val category = remember(name) { StyleCategory.valueOf(name) }
    val audition = rememberAudition()
    val favorites by library { it.favoriteStyles.toSet() }
    val playing by playingStyle()
    var tempo by rememberSaveable { mutableStateOf<String?>(null) }
    InLight(category) { Box(Modifier.fillMaxSize().background(StoreTheme.colors.background)) {
        if (!catalogReady()) return@Box
        val hits = remember(category, tempo) {
            Styles.families.filter { it.category == category }.mapNotNull { f ->
                val all = f.styleIds.map(Styles::get)
                (if (tempo == null) all.first() else all.firstOrNull { TempoClass.of(it).name == tempo })?.let { FamilyHit(f, it) }
            }
        }
        val grid = rememberLazyGridState()
        LazyVerticalGrid(GridCells.Adaptive(340.dp), Modifier.fillMaxSize(), grid, contentPadding = PaddingValues(bottom = Space.xl)) {
            item("light", { GridItemSpan(maxLineSpan) }) { Window(category) }
            item("tempo", { GridItemSpan(maxLineSpan) }) { FilterBar(TempoClass.entries.map { ChipItem(it.name, it.title.text()) }, setOfNotNull(tempo), { tempo = if (tempo == it) null else it }) }
            familyRows(hits, audition, favorites, playing)
        }
        // The light begins at the very edge. Once it has scrolled away, the name moves into the bar.
        val away by remember { derivedStateOf { grid.firstVisibleItemIndex > 0 } }
        StoreTopBar(if (away) category.title.text() else "", if (away) Modifier.background(StoreTheme.colors.background) else Modifier, onBack = LocalNav.current::back)
    } }
}

/** Every ready mix, those for this business first. */
@Composable
fun PresetsScreen() {
    val graph = LocalGraph.current
    val audition = rememberAudition()
    val type by library { it.settings.type }
    val favorites by library { it.favoritePresets.toSet() }
    val playing by player { it.presetId }
    Page(str(R.string.home_mixes)) {
        if (!catalogReady()) return@Page
        val mine = remember(type) { type?.let(Presets::forBusiness).orEmpty() }
        val others = remember(mine) { val ids = mine.mapTo(HashSet()) { it.id }; Presets.all.filter { it.id !in ids } }
        LazyVerticalGrid(GridCells.Adaptive(340.dp), contentPadding = PaddingValues(bottom = Space.xl)) {
            fun group(title: Int, list: List<Preset>) {
                if (list.isEmpty()) return
                item(title, { GridItemSpan(maxLineSpan) }) { SectionHeader(str(title), Modifier.padding(horizontal = Space.lg)) }
                items(list, key = { it.id }) { p -> PresetRow(p, audition, p.id in favorites, playing = playing == p.id) { graph.playPreset(p) } }
            }
            group(R.string.mixes_for_you, mine); group(R.string.mixes_all, others)
        }
    }
}

@Composable
fun FavoritesScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val audition = rememberAudition()
    val data by library { it.favoritePresets to it.favoriteStyles }
    val playing by player { it.presetId to it.now?.styleId }
    Page(str(R.string.favorites)) {
        if (!catalogReady()) return@Page
        val presets = data.first.mapNotNull(Presets::find); val styles = data.second.mapNotNull(Styles::find)
        if (presets.isEmpty() && styles.isEmpty()) EmptyState(str(R.string.no_favorites), str(R.string.no_favorites_text), CoverKey(StyleCategory.KIDS, "heart"), Modifier.verticalScroll(rememberScrollState()), str(R.string.all_styles), { nav.go(Route.Styles) })
        else LazyVerticalGrid(GridCells.Adaptive(340.dp), contentPadding = PaddingValues(bottom = Space.xl)) {
            items(presets, key = { "p" + it.id }) { p -> PresetRow(p, audition, true, playing = playing.first == p.id) { graph.playPreset(p) } }
            items(styles, key = { it.id }) { s -> CatalogRow(s, audition, true, playing = playing.second == s.id) }
        }
    }
}

// --- One style ---

@Composable
fun StyleScreen(id: String) {
    val ready = catalogReady()
    var shown by rememberSaveable(id) { mutableStateOf(id) }
    val s = if (ready) Styles.find(shown) else null
    Page(if (ready) Styles.familyOf(id)?.name?.text().orEmpty() else "") {
        if (s == null) return@Page
        val audition = rememberAudition()
        val graph = LocalGraph.current
        LaunchedEffect(s.id) {
            delay(300) // Not for a version that is only passed by.
            graph.player.expect(SessionSource.Endless(PlayItem.Style("ready", s.id, fresh.seed())))
        }
        val versions = remember(id) { Styles.familyOf(id)?.styleIds.orEmpty().map(Styles::get) }
        val favorites by library { it.favoriteStyles.toSet() }
        if (windowDp().width >= 840.dp) Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Space.lg)) { StyleCard(s, audition, s.id in favorites) }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = Space.sm)) { versionRows(versions, s.id, audition, favorites) { shown = it } }
        } else LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
            item { Column(Modifier.padding(horizontal = Space.lg)) { StyleCard(s, audition, s.id in favorites) } }
            versionRows(versions, s.id, audition, favorites) { shown = it }
        }
    }
}

private fun LazyListScope.versionRows(all: List<StyleSpec>, shown: String, audition: AuditionView, favorites: Set<String>, onShow: (String) -> Unit) {
    if (all.size < 2) return
    item { SectionHeader(str(R.string.versions), Modifier.padding(horizontal = Space.lg).padding(top = Space.md)) }
    items(all, key = { it.id }) { v ->
        val graph = LocalGraph.current; val c = StoreTheme.colors; val on = v.id == shown
        val name = v.versionName(isHebrew()) ?: str(R.string.version_plain); val chosen = str(R.string.shown_now)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.sm).clip(Shape.medium).background(if (on) c.primarySoft else c.background).heightIn(min = 52.dp)
                .clickable(role = Role.Button) { onShow(v.id) }.semantics { if (on) stateDescription = chosen },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(horizontal = Space.sm, vertical = Space.xs)) {
                Text(name, style = StoreTheme.type.titleSmall, color = if (on) c.onPrimarySoft else c.ink)
                Text(TempoClass.of(v).title.text() + " · " + v.tags.take(3).mapNotNull(Mood::of).map { it.title.text() }.joinToString(" · "), style = StoreTheme.type.bodySmall, color = if (on) c.onPrimarySoft else c.inkMuted)
            }
            AuditionButton(v.name.text(), audition.ofStyle(v.id), audition.progress, { graph.player.audition(v.id) })
            HeartButton(v.name.text(), v.id in favorites, { graph.toggleStyle(v.id) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleCard(s: StyleSpec, audition: AuditionView, favorite: Boolean) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val he = isHebrew()
    val bank = LocalInstruments.current
    val playing by playingStyle()
    var adding by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.md)) {
        val shade = s.category.world.night.shade
        Box(Modifier.fillMaxWidth().heightIn(min = 300.dp).clip(Shape.large).then(if (playing == s.id) Modifier.border(2.dp, c.metal, Shape.large) else Modifier), Alignment.BottomStart) {
            CoverArt(s.cover(), Modifier.matchParentSize(), RectangleShape)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.3f to shade.copy(alpha = 0f), 0.75f to shade.copy(alpha = 0.82f), 1f to shade.copy(alpha = 0.96f))))
            // Words on a picture of the night are lamplit in the light theme as well.
            Lamplit(s.category) {
                Row(Modifier.padding(start = Space.lg, end = Space.sm, bottom = Space.md, top = 120.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(Space.xs)) {
                        Text(s.category.title.text(), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
                        HeroTitle(s.versionName(he) ?: str(R.string.version_plain), largest = 38.dp, smallest = 24.dp)
                    }
                    AuditionButton(s.name.text(), audition.ofStyle(s.id), audition.progress, { graph.player.audition(s.id) })
                    HeartButton(s.name.text(), favorite, { graph.toggleStyle(s.id) })
                }
            }
        }
        Text(s.shortText(he), style = StoreTheme.type.body, color = c.ink)
        StoreButton(str(R.string.play_endless), { graph.playStyle(s); nav.go(Route.NowPlaying) }, Modifier.fillMaxWidth(), icon = StoreIcons.Play)
        StoreButton(str(R.string.style_create), { graph.studio.open(MusicRecipe(s.id)); nav.go(Route.Create) }, Modifier.fillMaxWidth(), ButtonStyle.Secondary, StoreIcons.Create)
        Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(Space.sm)) {
            StoreButton(str(R.string.exact_length), { nav.go(Route.NewPiece(s.id)) }, Modifier.weight(1f).fillMaxHeight(), ButtonStyle.Secondary)
            StoreButton(str(R.string.add_to_playlist), { adding = true }, Modifier.weight(1f).fillMaxHeight(), ButtonStyle.Secondary)
        }
        RowGroup {
            Column(Modifier.padding(Space.lg), Arrangement.spacedBy(Space.sm)) {
                FactLine(str(R.string.filter_mood), s.tags.mapNotNull(Mood::of).map { it.title.text() }.joinToString(", "))
                FactLine(str(R.string.filter_tempo), str(R.string.tempo_value, TempoClass.of(s).title.text(), s.pulseBpm.toInt()))
                FactLine(str(R.string.scale), MusicTerms.scale(s.scale).text())
                FactLine(str(R.string.rhythm), MusicTerms.rhythm(s.rhythm).text())
            }
        }
        SectionHeader(str(R.string.style_players))
        FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = 4) {
            for ((role, id) in s.instruments.toSortedMap()) if (bank.has(id)) Column(Modifier.width(textual(84.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
                InstrumentTile(bank.info(id), instrumentName(id), true, { graph.player.auditionInstrument(id) }, selectable = false)
                Text(role.title.text(), style = StoreTheme.type.caption, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (adding) AddToPlaylist({ PlayItem.Style(fresh.id(), s.id, fresh.seed(), ItemLimit.Minutes(30)) }, s.name.text()) { adding = false }
}

@Composable
private fun FactLine(label: String, value: String) = Row(Modifier.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(Space.md)) {
    Text(label, Modifier.width(88.dp), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
    Text(value, Modifier.weight(1f), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.ink)
}

/** Which playlist? A new one is always possible. */
@Composable
fun AddToPlaylist(item: () -> PlayItem, name: String, onDismiss: () -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val lists by library { d -> d.playlists.filter { !it.template } }
    val added = str(R.string.added); val open = str(R.string.open); val title = str(R.string.new_playlist_name, lists.size + 1)
    fun add(p: Playlist) {
        val next = Edit.add(p, item())
        graph.library.update { d -> d.copy(playlists = if (d.playlists.any { it.id == p.id }) d.playlists.map { if (it.id == p.id) next else it } else d.playlists + next) }
        onDismiss(); nav.say(added, open) { nav.go(Route.Playlist(p.id)) }
    }
    StoreDialog(str(R.string.add_to_playlist), str(R.string.cancel), onDismiss, onDismiss, name) {
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
            for (p in lists) SettingsRow(p.name, icon = StoreIcons.Playlist, onClick = { add(p) })
            SettingsRow(str(R.string.new_playlist), icon = StoreIcons.Add, onClick = { add(Playlist(fresh.id(), title)) })
        }
    }
}
