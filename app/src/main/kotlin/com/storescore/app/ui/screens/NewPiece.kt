package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.SavedPiece
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.SeedCode

/** One piece with a beginning and an ending, exactly as long as asked. */
@Composable
fun NewPieceScreen(styleId: String?) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val he = isHebrew()
    if (!catalogReady()) { Page(str(R.string.new_piece)) { }; return }
    var style by rememberSaveable { mutableStateOf(styleId ?: graph.player.state.value.now?.styleId ?: Presets.firstFor(graph.business()).styles.first().styleId) }
    var minutes by rememberSaveable { mutableIntStateOf(60) }
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val spec = Styles.find(style) ?: Styles.all.first()
    val seed = if (code.isBlank()) null else SeedCode.parse(code)
    val bad = code.isNotBlank() && seed == null
    val ownName = str(R.string.piece_name, spec.name.get(he), durationText(minutes))

    Page(str(R.string.new_piece)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm).column(), Arrangement.spacedBy(Space.lg)) {
            Text(str(R.string.new_piece_text), style = StoreTheme.type.body, color = c.inkMuted)
            RowGroup {
                UpNextRow(spec.cover(), spec.name.text(), str(R.string.change_style), onClick = { picking = true }) { Icon(StoreIcons.Chevron, null, Modifier.size(20.dp), tint = c.inkMuted) }
            }
            DurationPicker(minutes, { minutes = it })
            StoreTextField(name, { name = it.take(60) }, str(R.string.name_optional), Modifier.fillMaxWidth(), ownName)
            if (!advanced) StoreButton(str(R.string.have_code), { advanced = true }, style = ButtonStyle.Quiet, icon = StoreIcons.Seed)
            else Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                StoreTextField(code, { code = it.uppercase().take(20) }, str(R.string.music_code), Modifier.fillMaxWidth(), "7K2M-09QF-XB31C", error = bad, keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done))
                if (bad) FieldError(str(R.string.music_code_error)) else Text(str(R.string.music_code_text), style = StoreTheme.type.bodySmall, color = c.inkMuted)
            }
        }
        Box(Modifier.fillMaxWidth().background(c.background).navigationBarsPadding().padding(horizontal = Space.lg, vertical = Space.md).column()) {
            StoreButton(str(R.string.create_and_play), {
                val piece = SavedPiece(fresh.id(), name.trim().ifEmpty { ownName }, PieceRequest(spec.id, seed ?: fresh.seed(), minutes * 60), System.currentTimeMillis(), true)
                graph.library.update { it.copy(pieces = listOf(piece) + it.pieces) }
                graph.playPiece(piece)
                nav.back(); nav.go(Route.NowPlaying)
            }, Modifier.fillMaxWidth(), icon = StoreIcons.Play, enabled = !bad)
        }
    }
    if (picking) MusicPicker(str(R.string.change_style), setOf(PickKind.STYLES), { picking = false }) { if (it is Picked.OfStyle) style = it.style.id; picking = false }
}
