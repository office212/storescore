package com.storescore.app.ui.screens

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import com.storescore.app.ui.theme.LocalLight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.R
import com.storescore.app.platform.mouseDrag
import com.storescore.app.core.PlayerStatus
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalBarSpace
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.theme.InLight
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.InstrumentArt
import com.storescore.app.ui.visual.LightField
import com.storescore.engine.catalog.*
import com.storescore.engine.model.StyleCategory

/** What fits this business first, filled up from the general twelve, and never more than twelve. */
internal fun homePresets(type: BusinessType): List<Preset> = (Presets.forBusiness(type) + Presets.beginner).distinctBy { it.id }.take(12)

/** The shop's own page: the light of its music from edge to edge, the name of what plays, one button. Everything else lies below. */
@Composable
fun HomeScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val settings by library { it.settings }
    val recent by library { it.recentStyles }
    val favorites by library { it.favoritePresets to it.favoriteStyles }
    val playing by player { it.presetId }
    if (!catalogReady()) return
    val type = settings.type ?: BusinessType.CAFE
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val wide = windowDp().width >= 840.dp
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The next chapter looks over the lower edge, so nobody takes the light for the whole page.
        val stage = maxHeight - LocalBarSpace.current - if (maxHeight < 480.dp) 0.dp else 60.dp
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarSpace.current + Space.xl)) {
            item("now") { Stage(type, settings.businessName.ifBlank { str(R.string.app_name) }, stage) }
            item("own") { Column(Modifier.windowInsetsPadding(sides)) { OwnMusic() } }
            item("day") { Box(Modifier.windowInsetsPadding(sides).padding(horizontal = Space.lg).padding(top = Space.xxl).then(if (wide) Modifier.widthIn(max = 720.dp) else Modifier)) { TodayCard(type) } }
            item("reliability") { Box(Modifier.windowInsetsPadding(sides).padding(horizontal = Space.lg).padding(top = Space.lg)) { ReliabilityOffer() } }

            val mixes = homePresets(type).map { Tile(it.id, it.cover(), it.name, playing == it.id) { graph.playPreset(it) } }
            item("mixes") { Shelf(str(R.string.home_mixes), mixes, Modifier.windowInsetsPadding(sides), 156.dp, 208.dp) { nav.go(Route.Presets) } }
            val liked = favorites.first.mapNotNull(Presets::find).map { Tile(it.id, it.cover(), it.name) { graph.playPreset(it) } } +
                favorites.second.mapNotNull(Styles::find).map { Tile(it.id, it.cover(), it.name) { graph.playStyle(it) } }
            if (liked.isNotEmpty()) item("favorites") { Shelf(str(R.string.favorites), liked.take(12), Modifier.windowInsetsPadding(sides)) { nav.go(Route.Favorites) } }
            val last = recent.mapNotNull(Styles::find).map { Tile(it.id, it.cover(), it.name) { graph.playStyle(it) } }
            if (last.isNotEmpty()) item("recent") { Shelf(str(R.string.recent), last.take(12), Modifier.windowInsetsPadding(sides), onAll = null) }
            item("catalog") { Column(Modifier.windowInsetsPadding(sides).padding(horizontal = Space.lg)) { CatalogDoor() } }
        }
    }
}

private class Tile(val id: String, val cover: CoverKey, val name: com.storescore.engine.model.L10n, val playing: Boolean = false, val play: () -> Unit)

/** Windows side by side, running off the edge. Tapping one plays its music. */
@Composable
private fun Shelf(title: String, tiles: List<Tile>, modifier: Modifier = Modifier, width: Dp = 116.dp, height: Dp = 148.dp, onAll: (() -> Unit)?) = Column(modifier.padding(top = Space.xl)) {
    val c = StoreTheme.colors; val on = str(R.string.plays_now)
    SectionHeader(title, Modifier.padding(start = Space.lg, end = Space.xs), action = if (onAll != null) str(R.string.see_all) else null, onAction = { onAll?.invoke() })
    val row = rememberLazyListState()
    LazyRow(Modifier.mouseDrag(row), row, contentPadding = PaddingValues(horizontal = Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        items(tiles, key = { it.id }) { t ->
            Column(Modifier.width(textual(width)).clip(Shape.medium).clickable(onClickLabel = str(R.string.play), role = Role.Button, onClick = t.play).semantics { if (t.playing) stateDescription = on }.padding(bottom = Space.sm), Arrangement.spacedBy(Space.sm)) {
                Box {
                    CoverArt(t.cover, Modifier.fillMaxWidth().height(height), Shape.medium)
                    if (t.playing) Box(Modifier.align(Alignment.BottomStart).padding(Space.sm).size(32.dp).background(c.primary, Shape.round), Alignment.Center) { androidx.compose.material3.Icon(StoreIcons.VolumeUp, null, Modifier.size(18.dp), tint = c.onPrimary) }
                }
                Text(t.name.text(), style = StoreTheme.type.titleSmall, color = c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** What is playing, or the one button that starts it, standing in its light. */
@Composable
private fun Stage(type: BusinessType, shop: String, page: Dp) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val bank = LocalInstruments.current; val he = isHebrew()
    val s by player { it.copy(now = it.now?.copy(positionMs = 0, composed = 0f), audition = null) }
    val now = s.now
    val first = remember(type) { Presets.firstFor(type) }
    val week by library { it.week }
    val clock by rememberNow(); val date = clock.toLocalDate()
    val cover = now?.let { CoverKey(styleCover(it.styleId).category, it.request.seed) } ?: s.item?.cover() ?: first.cover()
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
            line = now.parts.map { it.second }.distinct().filter(bank::has).joinToString(", ") { bank.info(it).name.get(he) }
        }
        s.status == PlayerStatus.PREPARING -> { small = str(R.string.preparing); title = s.sourceTitle?.text().orEmpty(); line = "" }
        s.offerContinue -> { small = str(R.string.was_stopped); title = s.sourceTitle?.text() ?: str(R.string.last_music); line = str(R.string.continue_text) }
        else -> { small = str(R.string.ready_to_play); title = first.name.text(); line = first.description.text() }
    }
    val low = page < 520.dp
    // On a phone on its side the words stand beside the light instead of below it.
    val lying = windowDp().let { it.width > it.height && it.height < 520.dp }
    var text by remember { mutableStateOf(300.dp) }; val density = LocalDensity.current
    // Large type takes its room from the page below, never from the light.
    val height = if (windowDp().height < 480.dp) page else maxOf(page, text + 230.dp)
    Box(Modifier.fillMaxWidth().heightIn(min = maxOf(height, 0.dp)).clickable(enabled = now != null, onClickLabel = str(R.string.open_player), role = Role.Button) { nav.go(Route.NowPlaying) }) {
        LightField(cover.category, cover.seed, Modifier.matchParentSize(), graph.player::levels, s.status == PlayerStatus.PLAYING, calmTop = if (lying) null else 72.dp, calmBottom = if (lying) null else (height - text).coerceAtLeast(height * 0.3f))
        Column(Modifier.fillMaxWidth().heightIn(min = height).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)), Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = Space.lg, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(shop, Modifier.weight(1f), style = StoreTheme.type.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StoreIconButton(StoreIcons.Settings, str(R.string.settings), { nav.go(Route.Settings) })
            }
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(if (lying) 0.55f else 1f).onSizeChanged { text = with(density) { it.height.toDp() } }.padding(horizontal = Space.lg).padding(bottom = if (low) Space.sm else Space.xl), Arrangement.spacedBy(Space.sm)) {
                if (small.isNotEmpty()) Text(small, style = StoreTheme.type.label, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HeroTitle(title, largest = if (low) 44.dp else if (windowDp().width >= 600.dp) 84.dp else 64.dp)
                if (line.isNotEmpty()) Text(line, style = StoreTheme.type.body, color = c.ink, maxLines = if (s.status == PlayerStatus.ERROR) 6 else 2, overflow = TextOverflow.Ellipsis)
                if (s.status == PlayerStatus.WAITING) StoreButton(str(R.string.play_now), { graph.playPreset(first) }, Modifier.padding(top = Space.sm), icon = StoreIcons.Play)
                // On a wide window a lone button belongs under the words, not at the far end of an empty row.
                else TapeDirection(now != null || windowDp().width < 840.dp) {
                    Row(Modifier.fillMaxWidth().padding(top = Space.sm), Arrangement.spacedBy(Space.md), Alignment.CenterVertically) {
                        PlayButton(s.status.button, graph::togglePlay, size = if (low) 76.dp else 96.dp)
                        val today = week?.takeIf { w -> remember(w, date) { w.programOn(date) } != null }
                        if (now == null && today != null && s.source !is com.storescore.engine.session.SessionSource.Week) StoreButton(str(R.string.day_start), { graph.startWeek(today) }, Modifier.padding(start = Space.xs), ButtonStyle.Secondary, StoreIcons.Calendar)
                        if (now != null) {
                            StoreIconButton(StoreIcons.Next, str(R.string.cmp_next), graph.player::next, Modifier.scale(1.15f))
                            val liked by library { now.styleId in it.favoriteStyles }
                            Spacer(Modifier.weight(1f))
                            HeartButton(Styles.find(now.styleId)?.name?.text() ?: title, liked, { graph.toggleStyle(now.styleId) })
                        }
                    }
                }
                if (s.status == PlayerStatus.ERROR) StoreButton(str(R.string.player_error_stop), graph.player::stop, style = ButtonStyle.Quiet)
                if (now != null) Column(Modifier.padding(top = Space.xs)) {
                    val next = s.next
                    val name = next?.blockName ?: next?.title?.text()
                    if (next != null && name != null) Text(next.startsAt?.let { str(R.string.next_at, name, clockText(it)) } ?: str(R.string.next_is, name), style = StoreTheme.type.bodySmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(endText(s), style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The way into the stream of proposals, with the players of the last recipe waiting in the light. */
@Composable
private fun OwnMusic() {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val bank = LocalInstruments.current
    val studio by graph.studio.state.collectAsStateWithLifecycle()
    val type by library { it.settings.type }
    val recipe = studio.feed?.recipe ?: remember(type) { graph.firstRecipe() }
    val players = remember(recipe) { graph.studio.recipes.instruments(recipe) }
    InLight(Styles.find(recipe.styleId)?.category) {
        val open = { nav.go(Route.Create) }
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = str(R.string.home_create_action), onClick = open).padding(top = Space.sm)) {
            Text(str(R.string.home_create_title), Modifier.padding(horizontal = Space.lg).semantics { heading() }, style = StoreTheme.type.headline, color = c.ink)
            // The band stands in the light of its own style, ready to play.
            Box(Modifier.fillMaxWidth().height(264.dp)) {
                LightField(Styles.find(recipe.styleId)?.category ?: LocalLight.current, 7, Modifier.matchParentSize().drawWithContent { drawContent(); drawRect(Brush.verticalGradient(0f to c.background, 0.22f to c.background.copy(alpha = 0f), 0.80f to c.background.copy(alpha = 0f), 1f to c.background)) }, calmTop = 12.dp, calmBottom = 176.dp)
                Row(Modifier.align(Alignment.BottomStart).padding(horizontal = Space.lg), Arrangement.spacedBy(Space.md), Alignment.Bottom) {
                    players.take(if (windowDp().width < 600.dp) 4 else 8).forEach { id -> InstrumentArt(id, if (bank.has(id)) bank.info(id).category else null, Modifier.weight(1f, false).heightIn(max = 124.dp), stage = true) }
                }
            }
            Text(str(R.string.home_create_text), Modifier.padding(horizontal = Space.lg).padding(top = Space.md).widthIn(max = 520.dp), style = StoreTheme.type.body, color = c.ink)
            StoreButton(str(R.string.home_create_action), open, Modifier.padding(start = Space.lg, top = Space.md), icon = StoreIcons.Create)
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
    Column(Modifier.fillMaxWidth().clip(Shape.large).background(c.surface).clickable(role = Role.Button, onClick = open).padding(start = Space.lg, end = Space.lg, top = Space.md, bottom = Space.md), Arrangement.spacedBy(Space.xs)) {
        val w = week
        val program = remember(w, now.toLocalDate()) { w?.programOn(now.toLocalDate()) }
        if (w == null) {
            val template = remember(type) { DayTemplates.forBusiness(type).first() }
            val preview = remember(template) { template.program(java.time.DayOfWeek.MONDAY, false)!! }
            Text(str(R.string.day_offer_title), style = StoreTheme.type.titleSmall, color = c.ink)
            Text(str(R.string.day_offer_text), style = StoreTheme.type.bodySmall, color = c.inkMuted)
            ProgramStrip(preview, null)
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
            Poster(CoverKey(StyleCategory.WORLD, "door"), str(R.string.all_styles), { nav.go(Route.Styles) }, Modifier.weight(1f).fillMaxHeight().heightIn(min = 148.dp), count?.let { plural(R.plurals.styles, it) }, large = true)
            Poster(CoverKey(StyleCategory.CLASSICAL, "door"), str(R.string.all_instruments), { nav.go(Route.Instruments()) }, Modifier.weight(1f).fillMaxHeight().heightIn(min = 148.dp), plural(R.plurals.instruments, instruments), large = true)
        }
    }
}
