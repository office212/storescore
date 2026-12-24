package com.storescore.app.ui.screens

import com.storescore.app.core.removeRecipe
import com.storescore.engine.catalog.Styles
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.AppGraph
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.SavedPiece
import com.storescore.app.core.restored
import com.storescore.app.ui.components.*
import com.storescore.app.ui.components.PlayState
import com.storescore.app.ui.nav.*
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.L10n
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.session.*

/** A playlist somebody has already thought through. Its entries are presets with a length each. */
class PlaylistTemplate(val name: L10n, val text: L10n, val parts: List<Pair<String, Int>>, val repeat: Boolean = false) {
    fun playlist(he: Boolean) = Playlist(
        fresh.id(), name.get(he), parts.map { (preset, minutes) -> PlayItem.Preset(fresh.id(), preset, fresh.seed(), ItemLimit.Minutes(minutes)) },
        repeat = if (repeat) RepeatRule.ALL else RepeatRule.OFF,
    )
}

val PlaylistTemplates = listOf(
    PlaylistTemplate(L10n("Calm to lively", "מרגוע לתוסס"), L10n("Three hours that wake up slowly.", "שלוש שעות שמתעוררות לאט."), listOf("morning-cafe" to 60, "soft-jazz" to 60, "weekend-groove" to 60)),
    PlaylistTemplate(L10n("Dinner service", "ארוחת ערב"), L10n("From the first guests to the last coffee.", "מהאורחים הראשונים ועד הקפה האחרון."), listOf("mediterranean-sun" to 60, "candle-dinner" to 90, "soft-jazz" to 60)),
    PlaylistTemplate(L10n("Eastern evening", "ערב מזרחי"), L10n("Oud and qanun first, then dancing.", "קודם עוּד וקאנון, אחר כך ריקודים."), listOf("oud-and-qanun" to 60, "eastern-night" to 45, "eastern-celebration" to 60)),
    PlaylistTemplate(L10n("Simcha", "שמחה"), L10n("Warm welcome, then the dance floor.", "קבלת פנים חמה, ואז רחבת הריקודים."), listOf("hasidic-warmth" to 45, "simcha" to 90, "hasidic-warmth" to 30)),
    PlaylistTemplate(L10n("Quiet all day", "שקט כל היום"), L10n("Three calm hours that start over with new music.", "שלוש שעות רגועות שמתחילות שוב עם מוזיקה חדשה."), listOf("quiet-focus" to 60, "lobby-piano" to 60, "deep-calm" to 60), true),
)

internal fun AppGraph.putPlaylist(p: Playlist) = library.update { d -> d.copy(playlists = if (d.playlists.any { it.id == p.id }) d.playlists.map { if (it.id == p.id) p else it } else listOf(p) + d.playlists) }

@Composable
fun LibraryScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current; val he = isHebrew()
    var shelf by rememberSaveable { mutableStateOf("lists") }
    val pieces = shelf == "pieces"
    val recipes by library { it.recipes }
    val data by library { it.playlists to it.pieces }
    val playing by player { ((it.source as? SessionSource.OfPlaylist)?.playlist?.id).takeIf { _ -> it.active } }
    val undo = str(R.string.undo); val fallback = str(R.string.new_playlist_name, data.first.count { !it.template } + 1)
    Column(Modifier.fillMaxSize()) {
        StoreTopBar(str(R.string.library)) {
            StoreButton(str(when (shelf) { "pieces" -> R.string.new_piece; "recipes" -> R.string.recipe_new; else -> R.string.new_playlist }), {
                if (shelf == "recipes") nav.go(Route.Create) else if (pieces) nav.go(Route.NewPiece()) else { val p = Playlist(fresh.id(), fallback); graph.putPlaylist(p); nav.go(Route.Playlist(p.id)) }
            }, style = ButtonStyle.Quiet, icon = StoreIcons.Add)
        }
        FilterBar(listOf(ChipItem("lists", str(R.string.playlists), StoreIcons.Playlist), ChipItem("pieces", str(R.string.my_pieces), StoreIcons.Clock), ChipItem("recipes", str(R.string.recipes), StoreIcons.Create)), setOf(shelf), { shelf = it })
        if (!catalogReady()) return@Column
        val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
        if (shelf == "recipes") LazyVerticalGrid(GridCells.Adaptive(330.dp), contentPadding = PaddingValues(top = Space.xs, bottom = Space.xl)) {
            if (recipes.isEmpty()) item("none", full) { EmptyState(str(R.string.no_recipes), str(R.string.no_recipes_text), CoverKey(StyleCategory.MIDDLE_EASTERN, "none"), action = str(R.string.home_create_action), onAction = { nav.go(Route.Create) }) }
            items(recipes, key = { it.id }) { r ->
                val gone = str(R.string.removed_named, r.name)
                val open = { graph.studio.open(r.recipe); nav.go(Route.Create) }
                UpNextRow(styleCover(r.recipe.styleId), r.name, Styles.find(r.recipe.styleId)?.name?.text().orEmpty(), onClick = open) {
                    MoreMenu(r.name, listOf(MenuAction(R.string.delete, StoreIcons.Delete, true) {
                        val before = graph.library.data.value.recipes
                        graph.library.removeRecipe(r.id)
                        nav.say(gone, undo) { graph.library.update { d -> d.copy(recipes = d.recipes.restored(before) { it.id == r.id }) } }
                    }))
                }
            }
        } else if (pieces) LazyVerticalGrid(GridCells.Adaptive(330.dp), contentPadding = PaddingValues(top = Space.xs, bottom = Space.xl)) {
            if (data.second.isEmpty()) item("none", full) {
                EmptyState(str(R.string.no_pieces), str(R.string.no_pieces_text), CoverKey(StyleCategory.CLASSICAL, "none"), action = str(R.string.new_piece), onAction = { nav.go(Route.NewPiece()) })
            }
            items(data.second, key = { it.id }) { p -> PieceRow(p, playing == p.id, undo) }
        } else LazyVerticalGrid(GridCells.Adaptive(330.dp), contentPadding = PaddingValues(top = Space.xs, bottom = Space.xl)) {
            val (saved, own) = data.first.partition { it.template }
            if (own.isEmpty()) item("intro", full) { Text(str(R.string.playlists_text), Modifier.padding(horizontal = Space.lg, vertical = Space.sm), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted) }
            items(own, key = { it.id }) { p ->
                val gone = str(R.string.removed_named, p.name)
                UpNextRow(p.cover(), p.name, runtimeText(p), onClick = { nav.go(Route.Playlist(p.id)) }) {
                    if (p.items.isNotEmpty()) SmallPlayButton(if (playing == p.id) PlayState.Playing else PlayState.Paused, { if (playing == p.id) graph.togglePlay() else graph.playList(p) }, description = str(if (playing == p.id) R.string.cmp_pause else R.string.play_named, p.name))
                    MoreMenu(p.name, listOf(
                        MenuAction(R.string.duplicate, StoreIcons.Duplicate) { graph.putPlaylist(Edit.instantiate(p, p.name, fresh)) },
                        MenuAction(R.string.delete, StoreIcons.Delete, true) {
                            val before = graph.library.data.value.playlists
                            graph.library.update { d -> d.copy(playlists = d.playlists.filter { it.id != p.id }) }
                            nav.say(gone, undo) { graph.library.update { d -> d.copy(playlists = d.playlists.restored(before) { it.id == p.id }) } }
                        },
                    ))
                }
            }
            item("templates", full) { SectionHeader(str(R.string.playlist_templates), Modifier.padding(start = Space.lg, top = Space.md)) }
            items(saved, key = { it.id }) { t ->
                UpNextRow(t.cover(), t.name, runtimeText(t), onClick = { val p = Edit.instantiate(t, t.name, fresh); graph.putPlaylist(p); nav.go(Route.Playlist(p.id)) }) {
                    val gone = str(R.string.removed_named, t.name)
                    MoreMenu(t.name, listOf(MenuAction(R.string.delete, StoreIcons.Delete, true) {
                        val before = graph.library.data.value.playlists
                        graph.library.update { d -> d.copy(playlists = d.playlists.filter { it.id != t.id }) }
                        nav.say(gone, undo) { graph.library.update { d -> d.copy(playlists = d.playlists.restored(before) { it.id == t.id }) } }
                    }))
                }
            }
            items(PlaylistTemplates, key = { it.name.en }) { t ->
                val preset = com.storescore.engine.catalog.Presets.get(t.parts[0].first)
                UpNextRow(preset.cover(), t.name.text(), t.text.text(), time = durationText(t.parts.sumOf { it.second }), onClick = { val p = t.playlist(he); graph.putPlaylist(p); nav.go(Route.Playlist(p.id)) })
            }
        }
    }
}

@Composable
private fun PieceRow(p: SavedPiece, playing: Boolean, undo: String) {
    val graph = LocalGraph.current; val nav = LocalNav.current
    var sheet by rememberSaveable(p.id) { mutableStateOf<String?>(null) }
    val gone = str(R.string.removed_named, p.title)
    UpNextRow(p.cover(), p.title, p.subtitle(), onClick = { sheet = "info" }) {
        SmallPlayButton(if (playing) PlayState.Playing else PlayState.Paused, { if (playing) graph.togglePlay() else graph.playPiece(p) }, description = str(if (playing) R.string.cmp_pause else R.string.play_named, p.title))
        MoreMenu(p.title, listOf(
            MenuAction(R.string.rename, StoreIcons.Edit) { sheet = "rename" },
            MenuAction(R.string.save_file, StoreIcons.Export) { nav.export(ExportTarget.Piece(p.request, p.title)) },
            MenuAction(R.string.show_code, StoreIcons.Seed) { sheet = "info" },
            MenuAction(R.string.delete, StoreIcons.Delete, true) {
                val before = graph.library.data.value.pieces
                graph.library.update { d -> d.copy(pieces = d.pieces.filter { it.id != p.id }) }
                nav.say(gone, undo) { graph.library.update { d -> d.copy(pieces = d.pieces.restored(before) { it.id == p.id }) } }
            },
        ))
    }
    when (sheet) {
        "rename" -> NameDialog(str(R.string.rename), str(R.string.name), p.title, str(R.string.save), { sheet = null }) { n -> graph.library.update { d -> d.copy(pieces = d.pieces.map { if (it.id == p.id) it.copy(title = n) else it }) } }
        "info" -> StoreDialog(p.title, str(R.string.close), { sheet = null }, { sheet = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(p.subtitle(), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted)
                Text(str(R.string.music_code), style = StoreTheme.type.caption, color = StoreTheme.colors.inkMuted)
                androidx.compose.foundation.text.selection.SelectionContainer { Text(ltr(SeedCode.of(p.request.seed)), style = StoreTheme.type.title, color = StoreTheme.colors.ink) }
                Text(str(R.string.music_code_text), style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
            }
        }
    }
}

// --- One playlist ---

@Composable
fun PlaylistScreen(id: String) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val he = isHebrew(); val c = StoreTheme.colors
    val stored by library { d -> d.playlists.find { it.id == id } }
    val p = stored
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val ready = catalogReady()
    if (p == null) { LaunchedEffect(Unit) { nav.back() }; return }
    /** The list moves under the finger at once; the file on disk follows when the finger lifts. */
    var draft by remember(p) { mutableStateOf(p) }
    fun save(next: Playlist) {
        draft = next
        graph.library.update { d ->
            // Days carry their own copy of a playlist, so they have to be told.
            d.copy(playlists = d.playlists.map { if (it.id == id) next else it }, week = d.week?.let { Edit.refreshPlaylist(it, next) })
        }
    }
    val undo = str(R.string.undo); val templated = str(R.string.template_saved); val deleted = str(R.string.removed_named, draft.name)
    val playing by player { s -> (s.source as? SessionSource.OfPlaylist)?.takeIf { s.active && it.playlist.id == id }?.playlist }
    val current by player { it.now?.styleId }

    Page(draft.name, actions = {
        StoreIconButton(StoreIcons.Edit, str(R.string.rename), { sheet = "rename" })
        MoreMenu(draft.name, buildList {
            if (draft.items.isNotEmpty()) {
                add(MenuAction(R.string.save_as_template, StoreIcons.Template) { graph.putPlaylist(Edit.saveAsTemplate(draft, draft.name, fresh)); nav.say(templated) })
                add(MenuAction(R.string.save_file, StoreIcons.Export) { nav.export(ExportTarget.Session(SessionSource.OfPlaylist(draft), draft.name, java.time.LocalDate.now())) })
            }
            add(MenuAction(R.string.delete, StoreIcons.Delete, true) {
                val before = graph.library.data.value.playlists
                // Without its playlist this page closes itself.
                graph.library.update { d -> d.copy(playlists = d.playlists.filter { it.id != id }) }
                nav.say(deleted, undo) { graph.library.update { d -> d.copy(playlists = d.playlists.restored(before) { it.id == id }) } }
            })
        })
    }) {
        if (!ready) return@Page
        if (draft.items.isEmpty()) EmptyState(str(R.string.empty_playlist), str(R.string.empty_playlist_text), CoverKey(StyleCategory.JAZZ, id), action = str(R.string.add_music), onAction = { sheet = "add" })
        else ReorderableColumn(
            draft.items, { it.id }, { a, b -> draft = Edit.move(draft, a, b) }, Modifier.weight(1f).column(), onSettled = { save(draft) }, contentPadding = PaddingValues(bottom = Space.xl),
            header = {
                Column(Modifier.padding(start = Space.lg, end = Space.lg, bottom = Space.sm), Arrangement.spacedBy(Space.md)) {
                    Column {
                        val total = remember(draft) { draft.runtime() }; val once = remember(draft) { draft.singlePass() }
                        Text(when (total) { is Runtime.Exact -> TimeText.elapsed(total.seconds.toInt()); Runtime.Endless -> str(R.string.endless) }, style = StoreTheme.type.headline, color = c.ink)
                        Text(if (total is Runtime.Endless && once is Runtime.Exact) str(R.string.one_round, TimeText.elapsed(once.seconds.toInt())) else str(R.string.total_exact), style = StoreTheme.type.bodySmall, color = c.inkMuted)
                    }
                    Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Space.sm)) {
                        StoreButton(str(if (playing != null) R.string.restart else R.string.play), { graph.playList(draft) }, Modifier.weight(1f).fillMaxHeight(), icon = StoreIcons.Play)
                        StoreButton(str(R.string.add_music), { sheet = "add" }, Modifier.weight(1f).fillMaxHeight(), ButtonStyle.Secondary, StoreIcons.Add)
                    }
                    for (problem in remember(draft) { Validation.check(draft) }.distinctBy { it::class }) Banner(problemText(problem, java.util.Locale.ROOT), kind = BannerKind.Warning)
                }
            },
            footer = { PlaylistOptions(draft, ::save) },
        ) { index, item ->
            val name = item.name(he); val gone = str(R.string.removed_named, name)
            Box {
                TrackRow(item.cover(), name, limitText(item), Modifier.clickable(item !is PlayItem.SavedTrack, str(R.string.set_length)) { sheet = "l" + item.id }, playing = playing != null && (item as? PlayItem.Style)?.styleId == current && current != null) {
                    MoreMenu(name, buildList {
                        add(MenuAction(R.string.play_from_here, StoreIcons.Play) { graph.playList(draft, item.id) })
                        if (item !is PlayItem.SavedTrack) add(MenuAction(R.string.set_length, StoreIcons.Clock) { sheet = "l" + item.id })
                        add(MenuAction(R.string.duplicate, StoreIcons.Duplicate) { save(Edit.duplicate(draft, item.id, fresh)) })
                        add(MenuAction(R.string.remove, StoreIcons.Delete, true) {
                            save(Edit.remove(draft, item.id))
                            nav.say(gone, undo) { graph.library.data.value.playlists.find { it.id == id }?.let { graph.putPlaylist(Edit.add(it, item, index)) } }
                        })
                    })
                }
            }
        }
    }
    val s = sheet
    if (s == "rename") NameDialog(str(R.string.rename), str(R.string.name), draft.name, str(R.string.save), { sheet = null }) { save(draft.copy(name = it)) }
    if (s == "add") {
        // Stays open: a playlist is several choices in a row.
        MusicPicker(str(R.string.add_music), setOf(PickKind.PRESETS, PickKind.STYLES, PickKind.RECIPES, PickKind.PIECES), { sheet = null }, soFar = runtimeText(draft)) { picked ->
            graph.library.data.value.playlists.find { it.id == id }?.let { save(Edit.add(it, picked.item(ItemLimit.Minutes(30)))) }
        }
    }
    if (s?.startsWith("l") == true) draft.items.find { it.id == s.drop(1) }?.let { item -> LengthDialog(item, { sheet = null }) { save(Edit.setLimit(draft, item.id, it)) } }
}

@Composable
private fun limitText(item: PlayItem): String = when (item) {
    is PlayItem.Fixed -> lengthText(item.request.durationSec)
    is PlayItem.Generated -> when (val l = item.limit) {
        is ItemLimit.Minutes -> durationText(l.minutes)
        is ItemLimit.Tracks -> plural(R.plurals.tracks, l.count)
        ItemLimit.Endless -> str(R.string.endless)
    }
}

@Composable
private fun PlaylistOptions(p: Playlist, save: (Playlist) -> Unit) = Column(Modifier.padding(horizontal = Space.lg, vertical = Space.lg), Arrangement.spacedBy(Space.md)) {
    val c = StoreTheme.colors
    SectionHeader(str(R.string.how_it_plays))
    RowGroup {
        SwitchRow(str(R.string.shuffle), p.shuffle, { save(p.copy(shuffle = it)) }, icon = StoreIcons.Shuffle, subtitle = str(R.string.shuffle_text))
        Seam()
        SwitchRow(str(R.string.repeat), p.repeat != RepeatRule.OFF, { save(p.copy(repeat = if (it) RepeatRule.ALL else RepeatRule.OFF)) }, icon = StoreIcons.Repeat, subtitle = str(R.string.repeat_text))
        Seam()
        CrossfadeRow(p.crossfadeSec) { save(p.copy(crossfadeSec = it)) }
    }
}

/** 4 to 8 seconds, the range in which a change of track is smooth without two tunes fighting. */
@Composable
fun CrossfadeRow(seconds: Int, onChange: (Int) -> Unit) = Stepper(
    str(R.string.crossfade), plural(R.plurals.seconds, seconds), { onChange(seconds - 1) }.takeIf { seconds > 4 }, { onChange(seconds + 1) }.takeIf { seconds < 8 },
)

@Composable
private fun LengthDialog(item: PlayItem, onDismiss: () -> Unit, onSet: (ItemLimit) -> Unit) {
    val start = (item as? PlayItem.Generated)?.limit ?: ItemLimit.Minutes((item as PlayItem.Fixed).request.durationSec / 60)
    var kind by rememberSaveable { mutableStateOf(when (start) { is ItemLimit.Minutes -> "m"; is ItemLimit.Tracks -> "t"; ItemLimit.Endless -> "e" }) }
    var minutes by rememberSaveable { mutableIntStateOf((start as? ItemLimit.Minutes)?.minutes ?: 30) }
    var tracks by rememberSaveable { mutableIntStateOf((start as? ItemLimit.Tracks)?.count ?: 5) }
    StoreDialog(str(R.string.set_length), str(R.string.save), { onSet(when (kind) { "m" -> ItemLimit.Minutes(minutes); "t" -> ItemLimit.Tracks(tracks); else -> ItemLimit.Endless }); onDismiss() }, onDismiss, item.name(isHebrew()), str(R.string.cancel)) {
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
            if (item is PlayItem.Generated) FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                StoreChip(str(R.string.by_time), kind == "m", { kind = "m" })
                StoreChip(str(R.string.by_tracks), kind == "t", { kind = "t" })
                StoreChip(str(R.string.endless), kind == "e", { kind = "e" })
            }
            when (kind) {
                "m" -> DurationPicker(minutes, { minutes = it })
                "t" -> Stepper(str(R.string.track_count), ltr(tracks.toString()), { tracks -= 1 }.takeIf { tracks > 1 }, { tracks += 1 }.takeIf { tracks < 100 })
                else -> Text(str(R.string.endless_text), Modifier.padding(vertical = Space.md), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted)
            }
        }
    }
}
