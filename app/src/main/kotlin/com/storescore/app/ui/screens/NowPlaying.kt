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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.*
import com.storescore.app.core.save
import com.storescore.app.core.saved
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.*
import com.storescore.app.ui.theme.LocalLight
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.*
import com.storescore.app.ui.visual.LightField
import com.storescore.engine.catalog.Styles
import com.storescore.engine.recipe.sameMusic
import kotlin.math.roundToLong

/** When the music stops, in words. The sleep timer comes first because it wins. */
@Composable
fun endText(s: PlayerState): String = when {
    s.sleepEndsAt != null -> str(R.string.ends_sleep, clockText(s.sleepEndsAt))
    s.endsAt != null -> str(R.string.ends_at, clockText(s.endsAt))
    else -> str(R.string.ends_never)
}

/** The music that plays, in its own light. The melody of this very piece is the time line. */
@Composable
fun NowPlayingScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors
    val at by player { s -> s.now?.let { it.styleId to it.request.seed } ?: (s.item as? com.storescore.engine.session.PlayItem.Style)?.let { it.styleId to it.seed } }
    val playing by player { it.status == PlayerStatus.PLAYING }
    val title by player { it.sourceTitle }
    val ready = catalogReady()
    val size = windowDp(); val side = size.width > size.height && size.width >= 560.dp
    var words by remember { mutableStateOf(420.dp) }; val density = LocalDensity.current
    val light = if (ready) at?.let { (id, seed) -> styleCover(id).category to seed } else null
    Box(Modifier.fillMaxSize().background(c.background)) {
        LightField(light?.first ?: LocalLight.current, light?.second ?: 0L, Modifier.fillMaxSize(), graph.player::levels, playing, calmTop = if (side) null else 72.dp, atStart = side, calmBottom = if (side) size.height * 0.68f else (size.height - words).coerceAtLeast(size.height * 0.26f))
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Space.xs), Arrangement.spacedBy(Space.xs), Alignment.CenterVertically) {
                StoreIconButton(StoreIcons.ChevronDown, str(R.string.close_player), nav::back)
                Text(title?.text().orEmpty(), Modifier.weight(1f), style = StoreTheme.type.label, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // On a small phone with large text the controls outgrow the page; they scroll.
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.BottomCenter) {
                Column(Modifier.verticalScroll(rememberScrollState()).onSizeChanged { words = with(density) { it.height.toDp() } }.navigationBarsPadding().padding(bottom = Space.sm).then(if (side) Modifier.fillMaxWidth() else Modifier.column())) {
                    if (side) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) { Column(Modifier.weight(1f)) { Name(large = false) }; Column(Modifier.weight(1f)) { Controls() } }
                    else { Name(large = size.height >= 700.dp); Controls() }
                }
            }
        }
    }
}

@Composable
private fun Name(large: Boolean) {
    val nav = LocalNav.current; val graph = LocalGraph.current; val c = StoreTheme.colors
    val s by player { p -> p.copy(now = p.now?.copy(positionMs = 0, composed = 0f), audition = null) }
    val now = s.now
    val title = when {
        now != null -> now.title.text()
        s.status == PlayerStatus.WAITING -> str(R.string.closed_now)
        else -> s.sourceTitle?.text() ?: str(R.string.nothing_playing)
    }
    val small = when {
        s.status == PlayerStatus.PREPARING -> str(R.string.preparing)
        s.status == PlayerStatus.PAUSED -> str(R.string.paused)
        else -> now?.blockName.orEmpty()
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg), Arrangement.spacedBy(Space.xs)) {
        if (small.isNotEmpty()) Text(small, style = StoreTheme.type.label, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        HeroTitle(title, largest = if (large) 60.dp else 42.dp, maxLines = if (large) 3 else 2)
        val style = now?.let { Styles.find(it.styleId) }
        if (style != null) Row(Modifier.clip(Shape.small).clickable(role = Role.Button) { nav.go(Route.Style(style.id)) }.heightIn(min = Space.touch), Arrangement.spacedBy(Space.xs), Alignment.CenterVertically) {
            Text(style.name.text(), Modifier.weight(1f, false), style = StoreTheme.type.body, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(StoreIcons.Chevron, null, Modifier.size(18.dp), tint = c.ink)
        }
        if (s.status == PlayerStatus.WAITING) Text(s.nextOpening?.let { str(R.string.starts_by_itself_at, clockText(it)) } ?: str(R.string.no_opening), style = StoreTheme.type.body, color = c.ink)
        if (s.status == PlayerStatus.ERROR) Banner(str(R.string.player_error), Modifier.padding(vertical = Space.sm), BannerKind.Warning, str(R.string.player_error_text), action = str(R.string.player_error_stop), onAction = graph.player::stop)
    }
}

@Composable
private fun Controls() {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val he = isHebrew()
    val s by player { p -> p.copy(now = p.now?.copy(positionMs = p.now.positionMs / 1000 * 1000, composed = 0f), audition = null) }
    val played = player { p -> p.now?.let { if (it.durationMs > 0) it.positionMs.toFloat() / it.durationMs else 0f } ?: 0f }
    val rendered = player { it.now?.composed ?: 0f }
    // Only a long piece is heard before all of it has been made. In steps of ten seconds, and never a time that is already over.
    val ready by player { p -> p.now?.takeIf { it.durationMs > 600_000 && it.composed < 1f }?.let { maxOf((it.composed * it.durationMs).toInt() / 10_000 * 10, (it.positionMs / 1000).toInt()) } }
    val now = s.now
    val favorites by library { it.favoriteStyles }
    val saved by library { d -> now != null && d.saved(now.request)?.kept == true }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val title = now?.title?.text().orEmpty()
    val tune = rememberTune(graph.tunes, now?.request)

    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
        if (now != null) {
            val seek = { to: Float -> graph.player.seek(now.request, (to * now.durationMs).roundToLong()) }
            MelodyLine(
                tune, { played.value }, (now.positionMs / 1000).toInt(), (now.durationMs / 1000).toInt(), Modifier.padding(top = Space.sm), if (windowDp().height < 480.dp) 40.dp else 56.dp, { rendered.value },
                piece = now.styleId to now.request.seed, last = now.lastMs.toFloat() / now.durationMs.coerceAtLeast(1), onSeek = seek.takeIf { s.active },
            )
            ready?.let { Text(str(R.string.ready_up_to, TimeText.elapsed(it)), Modifier.padding(top = Space.xxs), style = StoreTheme.type.bodySmall, color = c.inkMuted) }
        }
        val saveName = str(R.string.save_track); val savedText = str(R.string.track_saved); val unsaved = str(R.string.track_removed); val undo = str(R.string.undo)
        TapeDirection {
            Row(Modifier.fillMaxWidth().padding(vertical = Space.sm), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                if (now != null) HeartButton(Styles.find(now.styleId)?.name?.get(he) ?: title, now.styleId in favorites, { graph.toggleStyle(now.styleId) }) else Spacer(Modifier.size(Space.touch))
                TransportControls(s.status.button, graph::togglePlay, graph.player::next)
                if (now != null) StoreIconButton(if (saved) StoreIcons.Check else StoreIcons.Save, saveName, {
                    val before = graph.library.data.value.pieces
                    if (saved) graph.library.update { d -> d.copy(pieces = d.pieces.filterNot { it.request.sameMusic(now.request) }) } else graph.library.save(now.request, now.title.get(he))
                    nav.say(if (saved) unsaved else savedText, undo) { graph.library.update { d -> d.copy(pieces = d.pieces.restored(before) { it.request.sameMusic(now.request) }) } }
                }, selected = saved, tint = c.ink) else Spacer(Modifier.size(Space.touch))
            }
        }
    }
    NotificationOffer(s.status == PlayerStatus.PLAYING, Modifier.padding(horizontal = Space.lg, vertical = Space.xs))
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.sm)) {
        Deed(StoreIcons.Mixer, str(R.string.instruments), Modifier.weight(1f), enabled = now != null) { nav.go(Route.Mixer) }
        Deed(StoreIcons.SleepTimer, str(R.string.sleep_timer), Modifier.weight(1f), if (s.sleepEndsAt != null) true else null, s.active) { sheet = "sleep" }
        Deed(StoreIcons.Export, str(R.string.save_file), Modifier.weight(1f), enabled = now != null) { now?.let { nav.export(ExportTarget.Piece(it.request, it.title.get(he))) } }
        Deed(StoreIcons.Counter, str(R.string.counter_short), Modifier.weight(1f)) { nav.go(Route.Counter) }
    }
    if (s.active) Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.xs), Arrangement.spacedBy(Space.xxs)) {
        s.next?.let { n ->
            val name = n.blockName ?: n.title.text()
            Text(n.startsAt?.let { str(R.string.next_at, name, clockText(it)) } ?: str(R.string.next_is, name), style = StoreTheme.type.bodySmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(endText(s), style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (sheet == "sleep") {
        val set = str(R.string.sleep_set)
        ChoiceDialog(str(R.string.sleep_timer), listOf(15, 30, 60, 90, 120).map<Int, Pair<Int?, String>> { it to durationText(it) } + (null to str(R.string.sleep_off)), if (s.sleepEndsAt == null) null else -1, { sheet = null }, str(R.string.sleep_text)) {
            graph.player.setSleepTimer(it); if (it != null) nav.say(set)
        }
    }
}
