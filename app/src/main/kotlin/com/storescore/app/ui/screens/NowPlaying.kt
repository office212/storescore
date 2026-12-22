package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.*
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.*
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.*
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.StyleCategory

/** When the music stops, in words. The sleep timer comes first because it wins. */
@Composable
fun endText(s: PlayerState): String = when {
    s.sleepEndsAt != null -> str(R.string.ends_sleep, clockText(s.sleepEndsAt))
    s.endsAt != null -> str(R.string.ends_at, clockText(s.endsAt))
    else -> str(R.string.ends_never)
}

@Composable
fun NowPlayingScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val style by player { it.now?.styleId ?: it.item?.let { i -> (i as? com.storescore.engine.session.PlayItem.Style)?.styleId } }
    val ready = catalogReady()
    val woods = remember(style, ready) { if (ready) style?.let { styleCover(it).woods() } else null }
    val size = windowDp()
    val side = size.width > size.height && size.width >= 560.dp

    @Composable fun picture(modifier: Modifier) = Box(modifier) {
        FlowField(graph.player::levels, FlowMode.Live, Modifier.fillMaxSize(), woods)
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start)).padding(Space.sm)) {
            Plate(StoreIcons.ChevronDown, str(R.string.close_player), nav::back)
        }
    }
    if (side) Row(Modifier.fillMaxSize()) {
        picture(Modifier.weight(1f).fillMaxHeight())
        Column(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)).padding(vertical = Space.md), Arrangement.Center) { Controls() }
    } else Column(Modifier.fillMaxSize()) {
        picture(Modifier.weight(1f).fillMaxWidth())
        // On a small phone with large text the controls outgrow the screen; they scroll and the picture keeps a strip.
        Column(Modifier.fillMaxWidth().heightIn(max = size.height - 132.dp).background(StoreTheme.colors.background).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = Space.lg, bottom = Space.sm).column()) { Controls() }
    }
}

/** A control over the picture always lies on its own plate. */
@Composable
private fun Plate(icon: ImageVector, description: String, onClick: () -> Unit) =
    Box(Modifier.clip(Shape.medium).background(StoreTheme.colors.raised)) { StoreIconButton(icon, description, onClick) }

@Composable
private fun Controls() {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val he = isHebrew()
    val s by player { p -> p.copy(now = p.now?.copy(positionMs = p.now.positionMs / 1000 * 1000, composed = (p.now.composed * 100).toInt() / 100f), audition = null) }
    val played = player { p -> p.now?.let { if (it.durationMs > 0) it.positionMs.toFloat() / it.durationMs else 0f } ?: 0f }
    val rendered = player { it.now?.composed ?: 0f }
    val now = s.now
    val favorites by library { it.favoriteStyles }
    val saved by library { d -> d.pieces.map { it.request } }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }

    val title = when {
        now != null -> now.title.text()
        s.status == PlayerStatus.WAITING -> str(R.string.closed_now)
        s.status == PlayerStatus.ERROR -> str(R.string.player_error)
        else -> s.sourceTitle?.text() ?: str(R.string.nothing_playing)
    }
    val small = when {
        s.status == PlayerStatus.PREPARING -> str(R.string.preparing)
        s.status == PlayerStatus.PAUSED -> str(R.string.paused)
        now?.blockName != null -> now.blockName
        else -> s.sourceTitle?.text().orEmpty()
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg), Arrangement.spacedBy(Space.xxs)) {
        if (small.isNotEmpty()) Text(small, style = StoreTheme.type.label, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(title, Modifier.semantics { heading() }, style = StoreTheme.type.headline, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val style = now?.let { Styles.find(it.styleId) }
        if (style != null) Row(Modifier.clip(Shape.small).clickable(role = Role.Button) { nav.go(Route.Style(style.id)) }.heightIn(min = Space.touch), Arrangement.spacedBy(Space.xs), Alignment.CenterVertically) {
            Text(style.name.text(), Modifier.weight(1f, false), style = StoreTheme.type.body, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(StoreIcons.Chevron, null, Modifier.size(18.dp), tint = c.inkMuted)
        }
        if (s.status == PlayerStatus.WAITING) Text(s.nextOpening?.let { str(R.string.starts_by_itself_at, clockText(it)) } ?: str(R.string.no_opening), style = StoreTheme.type.body, color = c.inkMuted)
        if (s.status == PlayerStatus.ERROR) Banner(str(R.string.player_error), Modifier.padding(vertical = Space.sm), kind = BannerKind.Warning, text = str(R.string.player_error_text))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
        if (now != null) {
            PlaybackProgress({ played.value }, { rendered.value }, TimeText.elapsed((now.positionMs / 1000).toInt()), TimeText.elapsed((now.durationMs / 1000).toInt()), Modifier.padding(top = Space.xs))
            if (now.durationMs > 600_000 && now.composed < 1f) Text(str(R.string.composed_so_far, (now.composed * 100).toInt()), Modifier.padding(top = Space.xxs), style = StoreTheme.type.bodySmall, color = c.inkMuted)
        }
        val saveName = str(R.string.save_track); val savedText = str(R.string.track_saved); val unsaved = str(R.string.track_removed); val undo = str(R.string.undo)
        TapeDirection {
            Row(Modifier.fillMaxWidth().padding(vertical = Space.sm), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                if (now != null) HeartButton(Styles.find(now.styleId)?.name?.get(he) ?: title, now.styleId in favorites, { graph.toggleStyle(now.styleId) }) else Spacer(Modifier.size(Space.touch))
                TransportControls(s.status.button, graph::togglePlay, graph.player::next)
                if (now != null) {
                    val on = now.request in saved
                    StoreIconButton(if (on) StoreIcons.Check else StoreIcons.Save, saveName, {
                        val before = graph.library.data.value.pieces
                        if (on) { graph.library.update { d -> d.copy(pieces = d.pieces.filter { it.request != now.request }) }; nav.say(unsaved, undo) { graph.library.update { it.copy(pieces = before) } } }
                        else {
                            val piece = SavedPiece(fresh.id(), now.title.get(he), now.request, System.currentTimeMillis())
                            graph.library.update { it.copy(pieces = listOf(piece) + it.pieces) }
                            nav.say(savedText, undo) { graph.library.update { d -> d.copy(pieces = d.pieces.filter { it.id != piece.id }) } }
                        }
                    }, selected = on, tint = c.inkMuted)
                } else Spacer(Modifier.size(Space.touch))
            }
        }
    }
    NotificationOffer(s.status == PlayerStatus.PLAYING, Modifier.padding(horizontal = Space.lg, vertical = Space.xs))
    s.next?.let { n ->
        UpNextRow(styleCover(n.styleId), n.title.text(), str(R.string.up_next) + (n.blockName?.takeIf { it != n.title.get(he) }?.let { " · $it" } ?: ""), time = n.startsAt?.let { clockText(it) })
    }
    if (s.active) Fact(StoreIcons.Clock, endText(s), Modifier.padding(horizontal = Space.lg, vertical = Space.xs))
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.sm).height(IntrinsicSize.Max)) {
        Tool(StoreIcons.Mixer, str(R.string.instruments), now != null, Modifier.weight(1f)) { nav.go(Route.Mixer) }
        Tool(StoreIcons.SleepTimer, str(R.string.sleep_timer), s.active, Modifier.weight(1f), s.sleepEndsAt != null) { sheet = "sleep" }
        Tool(StoreIcons.Export, str(R.string.save_file), now != null, Modifier.weight(1f)) { now?.let { nav.export(ExportTarget.Piece(it.request, it.title.get(he))) } }
        Tool(StoreIcons.Counter, str(R.string.counter_short), true, Modifier.weight(1f)) { nav.go(Route.Counter) }
    }
    if (sheet == "sleep") {
        val set = str(R.string.sleep_set)
        ChoiceDialog(str(R.string.sleep_timer), listOf(15, 30, 60, 90, 120).map<Int, Pair<Int?, String>> { it to durationText(it) } + (null to str(R.string.sleep_off)), if (s.sleepEndsAt == null) null else -1, { sheet = null }, str(R.string.sleep_text)) {
            graph.player.setSleepTimer(it); if (it != null) nav.say(set)
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, label: String, enabled: Boolean, modifier: Modifier, on: Boolean = false, onClick: () -> Unit) {
    val c = StoreTheme.colors; val tint = if (!enabled) c.edge else if (on) c.accent else c.ink
    Column(modifier.fillMaxHeight().clip(Shape.medium).clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = Space.xxs, vertical = Space.sm), Arrangement.spacedBy(Space.xs), Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(24.dp), tint = tint)
        IconLabels { Text(label, style = StoreTheme.type.caption, color = if (on) c.accent else c.inkMuted, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}
