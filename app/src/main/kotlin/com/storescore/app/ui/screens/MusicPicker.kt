package com.storescore.app.ui.screens

import com.storescore.app.core.SavedRecipe
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.storescore.app.R
import com.storescore.app.core.SavedPiece
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.catalog.Preset
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.session.*

enum class PickKind(@param:StringRes val title: Int) { PRESETS(R.string.home_mixes), STYLES(R.string.styles), RECIPES(R.string.recipes), PIECES(R.string.my_pieces), PLAYLISTS(R.string.playlists) }

sealed interface Picked {
    data class OfPreset(val preset: Preset) : Picked
    data class OfStyle(val style: StyleSpec) : Picked
    data class OfRecipe(val recipe: SavedRecipe) : Picked
    data class OfPiece(val piece: SavedPiece) : Picked
    data class OfPlaylist(val playlist: Playlist) : Picked

    /** As a playlist entry with its own id and music. Playlists cannot be nested; the picker does not offer them where this is called. */
    fun item(limit: ItemLimit = ItemLimit.Endless): PlayItem = when (this) {
        is OfPreset -> PlayItem.Preset(fresh.id(), preset.id, fresh.seed(), limit)
        is OfStyle -> PlayItem.Style(fresh.id(), style.id, fresh.seed(), limit)
        is OfRecipe -> PlayItem.Recipe(fresh.id(), recipe.recipe, fresh.seed(), limit, title = recipe.name)
        is OfPiece -> if (piece.longForm) PlayItem.LongForm(fresh.id(), piece.request, piece.title) else PlayItem.SavedTrack(fresh.id(), piece.request, piece.title)
        is OfPlaylist -> playlist.items.first()
    }

    fun content(): BlockContent = if (this is OfPlaylist) BlockContent.OfPlaylist(playlist) else BlockContent.OfItem(item())
}

/**
 * Choosing music for a playlist, a block of the day or a long piece: everything can be heard before it is chosen.
 * With [soFar] several can be chosen in a row, and the bar at the bottom tells what they add up to.
 */
@Composable
fun MusicPicker(title: String, kinds: Set<PickKind>, onDismiss: () -> Unit, soFar: String? = null, onPick: (Picked) -> Unit) =
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(StoreTheme.colors.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(Modifier.weight(1f)) { PickerPanel(title, kinds, onDismiss, onPick) }
            if (soFar != null) PickedBar(soFar, onDismiss)
        }
    }

@Composable
internal fun PickedBar(soFar: String, onDone: () -> Unit) =
    Row(Modifier.fillMaxWidth().background(StoreTheme.colors.surface).padding(horizontal = Space.lg, vertical = Space.md), Arrangement.spacedBy(Space.md), Alignment.CenterVertically) {
        Text(soFar, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = StoreTheme.type.titleSmall, color = StoreTheme.colors.ink)
        StoreButton(str(R.string.done), onDone)
    }

@Composable
internal fun ColumnScope.PickerPanel(title: String, kinds: Set<PickKind>, onDismiss: () -> Unit, onPick: (Picked) -> Unit) {
    val graph = LocalGraph.current
    var kind by rememberSaveable { mutableStateOf(kinds.first()) }
    val audition = rememberAudition()
    val q = rememberStyleQuery()
    val data by library { it }
    StoreTopBar(title, onBack = onDismiss, insets = WindowInsets(0))
    if (kinds.size > 1) FilterBar(kinds.map { ChipItem(it.name, str(it.title)) }, setOf(kind.name), { kind = PickKind.valueOf(it) })
    if (kind == PickKind.STYLES) StyleSearchBar(q)
    if (!catalogReady()) return
    val hits = if (kind == PickKind.STYLES) rememberHits(q) else null
    val columns = GridCells.Adaptive(340.dp); val pad = PaddingValues(bottom = Space.lg)
    when (kind) {
        PickKind.PRESETS -> LazyVerticalGrid(columns, contentPadding = pad) {
            val mine = data.settings.type?.let(Presets::forBusiness).orEmpty()
            items((mine + Presets.all).distinct(), key = { it.id }) { p -> PresetRow(p, audition, p.id in data.favoritePresets) { onPick(Picked.OfPreset(p)) } }
        }
        PickKind.STYLES -> LazyVerticalGrid(columns, contentPadding = pad) {
            familyRows(hits.orEmpty(), audition, data.favoriteStyles.toSet(), null) { onPick(Picked.OfStyle(it)) }
        }
        PickKind.RECIPES -> if (data.recipes.isEmpty()) EmptyState(str(R.string.no_recipes), str(R.string.no_recipes_text), CoverKey(StyleCategory.MIDDLE_EASTERN, "none"), Modifier.verticalScroll(rememberScrollState()))
        else LazyVerticalGrid(columns, contentPadding = pad) {
            items(data.recipes, key = { it.id }) { r -> UpNextRow(styleCover(r.recipe.styleId), r.name, Styles.find(r.recipe.styleId)?.name?.text().orEmpty(), onClick = { onPick(Picked.OfRecipe(r)) }) }
        }
        PickKind.PIECES -> if (data.pieces.isEmpty()) EmptyState(str(R.string.no_pieces), str(R.string.no_pieces_text), CoverKey(StyleCategory.CLASSICAL, "none"), Modifier.verticalScroll(rememberScrollState()))
        else LazyVerticalGrid(columns, contentPadding = pad) {
            items(data.pieces, key = { it.id }) { p -> UpNextRow(p.cover(), p.title, p.subtitle(), onClick = { onPick(Picked.OfPiece(p)) }) }
        }
        PickKind.PLAYLISTS -> data.playlists.filter { !it.template && it.items.isNotEmpty() }.let { lists ->
            if (lists.isEmpty()) EmptyState(str(R.string.no_playlists), str(R.string.no_playlists_text), CoverKey(StyleCategory.JAZZ, "none"), Modifier.verticalScroll(rememberScrollState()))
            else LazyVerticalGrid(columns, contentPadding = pad) { items(lists, key = { it.id }) { p -> UpNextRow(p.cover(), p.name, runtimeText(p), onClick = { onPick(Picked.OfPlaylist(p)) }) } }
        }
    }
}

fun SavedPiece.cover() = CoverKey(Styles.find(request.styleId)?.category ?: StyleCategory.ACOUSTIC, request.seed)

@Composable
fun SavedPiece.subtitle(): String = listOfNotNull(Styles.find(request.styleId)?.name?.text(), lengthText(request.durationSec)).joinToString(" · ")

/** Whole minutes in words, anything else as a clock. */
@Composable
fun lengthText(sec: Int): String = if (sec % 60 == 0) durationText(sec / 60) else TimeText.elapsed(sec)

@Composable
fun runtimeText(p: Playlist): String {
    val total = remember(p) { p.runtime() }
    val count = plural(R.plurals.items, p.items.size)
    return if (p.items.isEmpty()) str(R.string.empty_playlist) else count + " · " + when (total) { is Runtime.Exact -> TimeText.elapsed(total.seconds.toInt()); Runtime.Endless -> str(R.string.endless) }
}
