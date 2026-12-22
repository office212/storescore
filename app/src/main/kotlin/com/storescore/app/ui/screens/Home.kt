package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.PlayerStatus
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
import com.storescore.engine.model.StyleCategory

/** What fits this business first, filled up from the general twelve, and never more than twelve. */
internal fun homePresets(type: BusinessType): List<Preset> = (Presets.forBusiness(type) + Presets.beginner).distinctBy { it.id }.take(12)

@Composable
fun HomeScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val settings by library { it.settings }
    val recent by library { it.recentStyles }
    val favorites by library { it.favoritePresets to it.favoriteStyles }
    val playing by player { it.presetId }
    val ready = catalogReady()
    val wide = windowDp().width >= 840.dp
    val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    val half: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(if (wide) maxLineSpan / 2 else maxLineSpan) }

    Column(Modifier.fillMaxSize()) {
        StoreTopBar(settings.businessName.ifBlank { str(R.string.app_name) }) {
            StoreIconButton(StoreIcons.Settings, str(R.string.settings), { nav.go(Route.Settings) })
        }
        if (!ready) return@Column
        LazyVerticalGrid(
            GridCells.Adaptive(if (windowDp().width >= 600.dp) 200.dp else 152.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.lg, end = Space.lg, bottom = Space.xl),
            horizontalArrangement = Arrangement.spacedBy(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            item("now", half) { NowCard(settings.type ?: BusinessType.CAFE) }
            item("day", half) { TodayCard(settings.type ?: BusinessType.CAFE) }
            item("reliability", full) { ReliabilityOffer() }

            item("mixes", full) { SectionHeader(str(R.string.home_mixes), action = str(R.string.see_all), onAction = { nav.go(Route.Presets) }) }
            items(homePresets(settings.type ?: BusinessType.CAFE), key = { it.id }) { p ->
                PresetCard(p.cover(), p.name.text(), p.description.text(), { graph.playPreset(p) }, Modifier.fillMaxHeight(), playing == p.id, 1.5f)
            }

            val liked = favorites.first.mapNotNull(Presets::find).map { Tile(it.id, it.cover(), it.name) { graph.playPreset(it) } } +
                favorites.second.mapNotNull(Styles::find).map { Tile(it.id, it.cover(), it.name) { graph.playStyle(it) } }
            if (liked.isNotEmpty()) item("favorites", full) { Shelf(str(R.string.favorites), liked.take(12), { nav.go(Route.Favorites) }) }
            val last = recent.mapNotNull(Styles::find).map { Tile(it.id, it.cover(), it.name) { graph.playStyle(it) } }
            if (last.isNotEmpty()) item("recent", full) { Shelf(str(R.string.recent), last.take(12), null) }

            item("catalog", full) { CatalogDoor() }
        }
    }
}

private class Tile(val id: String, val cover: CoverKey, val name: com.storescore.engine.model.L10n, val play: () -> Unit)

/** A line of small covers that runs off the edge. Tapping plays. */
@Composable
private fun Shelf(title: String, tiles: List<Tile>, onAll: (() -> Unit)?) = Column {
    val c = StoreTheme.colors
    SectionHeader(title, action = if (onAll != null) str(R.string.see_all) else null, onAction = { onAll?.invoke() })
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        items(tiles, key = { it.id }) { t ->
            Column(Modifier.width(112.dp).clip(Shape.small).clickable(onClickLabel = str(R.string.play), role = Role.Button, onClick = t.play), Arrangement.spacedBy(Space.xs)) {
                CoverArt(t.cover, Modifier.fillMaxWidth().aspectRatio(1.25f))
                Text(t.name.text(), style = StoreTheme.type.label, color = c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** What is playing, or the one button that starts it. */
@Composable
private fun NowCard(type: BusinessType) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors
    val s by player { it.copy(now = it.now?.copy(positionMs = 0, composed = 0f), audition = null) }
    val now = s.now
    val first = remember(type) { Presets.firstFor(type) }
    val cover = now?.let { styleCover(it.styleId) } ?: s.item?.cover() ?: first.cover()
    val small: String; val title: String; val line: String
    when {
        s.status == PlayerStatus.WAITING -> {
            small = s.sourceTitle?.text() ?: str(R.string.day_program)
            title = str(R.string.closed_now)
            line = s.nextOpening?.let { str(R.string.starts_by_itself_at, clockText(it)) } ?: str(R.string.no_opening)
        }
        s.status == PlayerStatus.ERROR -> { small = s.sourceTitle?.text().orEmpty(); title = str(R.string.player_error); line = str(R.string.player_error_text) }
        now != null -> {
            small = if (s.status == PlayerStatus.PAUSED) str(R.string.paused) else now.blockName ?: s.sourceTitle?.text().orEmpty()
            title = now.title.text()
            line = endText(s)
        }
        s.status == PlayerStatus.PREPARING -> { small = str(R.string.preparing); title = s.sourceTitle?.text().orEmpty(); line = "" }
        s.offerContinue -> { small = str(R.string.was_stopped); title = s.sourceTitle?.text() ?: str(R.string.last_music); line = str(R.string.continue_text) }
        else -> { small = str(R.string.ready_to_play); title = first.name.text(); line = first.description.text() }
    }
    Column(Modifier.fillMaxSize().clip(Shape.large).background(c.surface).clickable(enabled = now != null, onClickLabel = str(R.string.open_player), role = Role.Button) { nav.go(Route.NowPlaying) }) {
        CoverArt(cover, Modifier.fillMaxWidth().height(120.dp), RectangleShape)
        Row(Modifier.padding(start = Space.lg, end = Space.md, top = Space.md, bottom = Space.md), Arrangement.spacedBy(Space.sm), Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(Space.xxs)) {
                if (small.isNotEmpty()) Text(small, style = StoreTheme.type.label, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(title, style = StoreTheme.type.title, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (line.isNotEmpty()) Text(line, style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (s.status != PlayerStatus.WAITING) PlayButton(s.status.button, graph::togglePlay, size = 68.dp)
            else StoreButton(str(R.string.play_now), { graph.playPreset(first) }, style = ButtonStyle.Secondary)
            if (now != null) TapeDirection { StoreIconButton(StoreIcons.Next, str(R.string.cmp_next), graph.player::next) }
        }
    }
}

/** Today at a glance, started with one tap; or a ready day for this kind of business. */
@Composable
private fun TodayCard(type: BusinessType) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors
    val week by library { it.week }
    val now by rememberNow()
    val running by player { it.source is com.storescore.engine.session.SessionSource.Week && (it.active || it.status == PlayerStatus.WAITING) }
    val open = { nav.go(Route.Day) }; val he = isHebrew()
    Column(Modifier.fillMaxSize().clip(Shape.large).background(c.surface).clickable(role = Role.Button, onClick = open).padding(start = Space.lg, end = Space.lg, top = Space.md, bottom = Space.md), Arrangement.spacedBy(Space.xs)) {
        val w = week
        val program = remember(w, now.toLocalDate()) { w?.programOn(now.toLocalDate()) }
        if (w == null) {
            val template = remember(type) { DayTemplates.forBusiness(type).first() }
            val preview = remember(template) { template.program(java.time.DayOfWeek.MONDAY, false)!! }
            Text(str(R.string.day_offer_title), style = StoreTheme.type.titleSmall, color = c.ink)
            Text(str(R.string.day_offer_text), style = StoreTheme.type.bodySmall, color = c.inkMuted)
            ProgramStrip(preview, null)
            Spacer(Modifier.weight(1f))
            ButtonLine {
                StoreButton(str(R.string.day_offer_use), { val made = template.week(he); graph.library.update { it.copy(week = made) }; open() }, style = ButtonStyle.Secondary)
                StoreButton(str(R.string.day_offer_other), open, style = ButtonStyle.Quiet)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(str(R.string.today), Modifier.weight(1f), style = StoreTheme.type.titleSmall, color = c.ink)
                if (program != null) Text(TimeText.range(program.openMinute, program.closeMinute, is24Hour()), style = StoreTheme.type.label, color = c.inkMuted)
            }
            if (program == null) Text(str(R.string.closed_today), style = StoreTheme.type.body, color = c.inkMuted)
            else ProgramStrip(program, now.toLocalTime().minuteOfDay)
            Spacer(Modifier.weight(1f))
            ButtonLine {
                if (running) Fact(StoreIcons.Check, str(R.string.day_running), Modifier.weight(1f).heightIn(min = Space.touch), c.success)
                else if (program != null) StoreButton(str(R.string.day_start), { graph.startWeek(w) }, icon = StoreIcons.Calendar)
                StoreButton(str(R.string.day_edit), open, style = ButtonStyle.Quiet)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ButtonLine(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) =
    FlowRow(modifier.fillMaxWidth(), Arrangement.spacedBy(Space.sm), Arrangement.spacedBy(Space.xs), itemVerticalAlignment = Alignment.CenterVertically, content = content)

/** Shown quietly until it is dealt with or dismissed, and never before music has played. */
@Composable
private fun ReliabilityOffer() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val asked by library { it.settings.reliabilityAsked }
    val health by graph.health.state.collectAsState()
    if (!asked && !(health.batteryExempt && health.exactAlarms)) Banner(
        str(R.string.rel_offer_title), kind = BannerKind.Info, text = str(R.string.rel_offer_text), icon = StoreIcons.Battery, action = str(R.string.rel_offer_action),
        onAction = { graph.setting { it.copy(reliabilityAsked = true) }; nav.go(Route.Reliability) }, onDismiss = { graph.setting { it.copy(reliabilityAsked = true) } },
    )
}

@Composable
private fun CatalogDoor() {
    val nav = LocalNav.current; val c = StoreTheme.colors
    val count = provenStyles(); val instruments = LocalInstruments.current.all.size
    Column(Modifier.padding(top = Space.md)) {
        SectionHeader(str(R.string.home_more))
        Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(Space.md)) {
            CategoryTile(str(R.string.all_styles), StoreIcons.Library, { nav.go(Route.Styles) }, Modifier.weight(1f).fillMaxHeight(), count?.let { plural(R.plurals.styles, it) }, CoverKey(StyleCategory.WORLD, "door"))
            CategoryTile(str(R.string.all_instruments), StoreIcons.Mixer, { nav.go(Route.Instruments()) }, Modifier.weight(1f).fillMaxHeight(), plural(R.plurals.instruments, instruments), CoverKey(StyleCategory.ACOUSTIC, "door"))
        }
    }
}
