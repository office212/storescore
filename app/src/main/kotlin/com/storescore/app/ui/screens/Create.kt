package com.storescore.app.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.R
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.PlayerStatus
import com.storescore.app.core.isFavorite
import com.storescore.app.core.restored
import com.storescore.app.core.save
import com.storescore.app.core.saved
import com.storescore.app.core.toggleFavorite
import com.storescore.app.platform.mouseDrag
import com.storescore.app.platform.wheelTurnsPages
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalBarSpace
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.theme.*
import com.storescore.app.ui.visual.CoverCache
import com.storescore.app.ui.visual.InstrumentArt
import com.storescore.app.ui.visual.LightField
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.Proposal
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.recipe.ProposalFeed
import com.storescore.engine.recipe.sameMusic
import com.storescore.engine.session.SeedCode
import com.storescore.engine.share.Link
import com.storescore.engine.share.Shared
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Nobody reaches the end of it; a pager only wants a number. */
private const val ENDLESS = 1_000_000

/** The heart of the app: original music from one recipe, proposal after proposal, each a swipe away. */
@Composable
fun CreateScreen() {
    val graph = LocalGraph.current
    val state by graph.studio.state.collectAsStateWithLifecycle()
    val ready = catalogReady()
    LaunchedEffect(ready) { if (ready && graph.studio.state.value.feed == null) graph.studio.open(graph.firstRecipe()) }
    val feed = state.feed
    if (!ready || feed == null) return
    val style = Styles.find(feed.recipe.styleId)
    val category = style?.category ?: HouseLight
    var tuning by rememberSaveable { mutableStateOf(false) }
    val density = LocalDensity.current
    var head by remember { mutableStateOf(152.dp) }
    InLight(category) {
        Box(Modifier.fillMaxSize()) {
            Crossfade(feed, animationSpec = Motion.spec(Motion.SLOW), label = "stream") { f -> Stream(f, if (f === feed) state.first else 0, category, head) }
            Head(feed, style?.name?.text().orEmpty(), state.canGoBack, Modifier.onSizeChanged { head = with(density) { it.height.toDp() } }) { tuning = true }
        }
        if (tuning) StoreSheet(str(R.string.studio_tune), { tuning = false }) { TuningPanel(feed.recipe) { tuning = false } }
    }
}

/** What the music is made from: style on the first line, players on the second. Each opens its own chooser. */
@Composable
private fun Head(feed: ProposalFeed, style: String, canGoBack: Boolean, modifier: Modifier, onTune: () -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val bank = LocalInstruments.current
    val chooseStyle = str(R.string.studio_style, style); val choosePlayers = str(R.string.studio_players)
    Column(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = if (canGoBack) Space.xs else Space.lg, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            if (canGoBack) StoreIconButton(StoreIcons.Back, str(R.string.studio_back), graph.studio::back)
            Row(Modifier.weight(1f).clip(Shape.small).clickable(role = Role.Button) { nav.go(Route.BandStyle) }.heightIn(min = Space.touch).semantics(mergeDescendants = true) { contentDescription = chooseStyle }, Arrangement.spacedBy(Space.sm), Alignment.CenterVertically) {
                Column(Modifier.weight(1f, false)) {
                    val like = remember(feed) { runCatching { feed.likeness }.getOrNull() }
                    if (like != null) Text(str(R.string.studio_like, like.title.text()), style = StoreTheme.type.caption, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(style, style = StoreTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(StoreIcons.ChevronDown, null, Modifier.size(20.dp), tint = c.ink)
            }
            StoreIconButton(StoreIcons.Mixer, str(R.string.studio_tune), onTune)
        }
        val players = remember(feed) { graph.studio.recipes.instruments(feed.recipe) }
        val names = players.map { instrumentName(it) }.joinToString(", ")
        val row = rememberLazyListState()
        LazyRow(
            Modifier.fillMaxWidth().mouseDrag(row).clickable(role = Role.Button) { nav.go(Route.Band) }.semantics(mergeDescendants = true) { contentDescription = choosePlayers; stateDescription = names }, row,
            contentPadding = PaddingValues(horizontal = Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.Bottom,
        ) {
            items(players, key = { it }) { id -> InstrumentArt(id, if (bank.has(id)) bank.info(id).category else null, Modifier.height(52.dp).animateItem()) }
            item("add") { Box(Modifier.size(Space.touch), Alignment.Center) { Box(Modifier.size(36.dp).clip(Shape.round).drawRing(c.ink), Alignment.Center) { Icon(StoreIcons.Add, null, Modifier.size(20.dp), tint = c.ink) } } }
        }
    }
}

private fun Modifier.drawRing(color: androidx.compose.ui.graphics.Color) = drawWithContent { drawContent(); drawCircle(color, size.minDimension / 2 - density, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * density)) }

@Composable
private fun Stream(feed: ProposalFeed, first: Int, category: StyleCategory, head: Dp) {
    val graph = LocalGraph.current; val studio = graph.studio
    val sounding by player { it.now?.request }
    // A page that is opened again begins with the card that is heard.
    val pager = rememberPagerState(remember(feed) { sounding?.let { r -> (0..600).firstOrNull { feed.request(it).sameMusic(r) } } ?: first }) { ENDLESS }
    val scope = rememberCoroutineScope()
    val height = windowDp().height
    val peek = if (height < 480.dp) 0.dp else (height * 0.115f).coerceIn(72.dp, 116.dp)
    val fromRecipe by player { !it.active || it.now?.request?.recipe != null }
    // Which card is heard. The stream runs on by itself, also for a day while somebody is on another page, so look far ahead.
    val heard = remember(sounding, feed) { sounding?.let { r -> (0..pager.currentPage + 600).firstOrNull { feed.request(it).sameMusic(r) } } }
    val heardNow by rememberUpdatedState(heard); val free by rememberUpdatedState(fromRecipe)
    LaunchedEffect(feed) {
        studio.look(pager.currentPage)
        snapshotFlow { pager.settledPage }.drop(1).collect { p ->
            studio.look(p)
            // One swipe brings the next and plays it. Only a shop that hears its program or another list is not interrupted by looking around.
            if (free && heardNow != p) proposal(feed, p)?.let(studio::play)
        }
    }
    // When a track ends and the next proposal begins, the page turns with it, if one was looking at the old one. The same for whoever comes back later.
    var last by rememberSaveable(feed.seed) { mutableStateOf(heard) }
    LaunchedEffect(heard) { val h = heard; val l = last; if (h != null) { last = h; if (l != null && h > l && pager.settledPage == l) { if (h == l + 1) pager.animateScrollToPage(h) else pager.scrollToPage(h) } } }

    VerticalPager(pager, Modifier.fillMaxSize().wheelTurnsPages(pager), contentPadding = PaddingValues(bottom = LocalBarSpace.current + peek), beyondViewportPageCount = 1) { page ->
        val p by produceState(if (CoverCache.atOnce) feed.at(page) else null, feed, page) { var made = proposal(feed, page); while (made == null) { value = null; delay(3000); made = proposal(feed, page) }; value = made }
        Card(p, feed, page, category, heard == page, pager, head, peek) { scope.launch { pager.animateScrollToPage(page) } }
    }
}

/** Null where it cannot be made, for example without memory: then this one card has no words for a while, and the page lives on. */
private suspend fun proposal(feed: ProposalFeed, page: Int): Proposal? = withContext(Dispatchers.Default) { runCatching { feed.at(page) }.getOrNull() }

/** One proposal in its own light. While it waits below, only its head is seen, and it says what a swipe will do. */
@Composable
private fun Card(p: Proposal?, feed: ProposalFeed, page: Int, category: StyleCategory, heard: Boolean, pager: PagerState, head: Dp, peek: Dp, onCome: () -> Unit) {
    val graph = LocalGraph.current; val c = StoreTheme.colors
    val request = remember(feed, page) { feed.request(page) }
    val status by player { it.status }
    val here = { ((page - pager.currentPage) - pager.currentPageOffsetFraction).coerceIn(-1f, 1f) }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Box(Modifier.fillMaxSize().then(if (page == 0) Modifier else Modifier.graphicsLayer { clip = here() > 0.001f; this.shape = shape })) {
        var words by remember { mutableStateOf(0.dp) }; val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // On its side the light falls beside the words, as on the home page.
            val side = windowDp().height < 480.dp
            LightField(category, request.seed, Modifier.fillMaxSize(), if (heard) graph.player::levels else null, status == PlayerStatus.PLAYING, calmTop = if (side) null else if (maxHeight < 560.dp) 56.dp else head, calmBottom = if (side) null else (maxHeight - (if (words > 0.dp) words else maxHeight * 0.5f)).coerceAtLeast(head))
        }
        Body(p, feed, page, heard, Modifier.align(Alignment.BottomStart).padding(top = head).onSizeChanged { words = with(density) { it.height.toDp() } }.graphicsLayer { alpha = (1f - 1.6f * abs(here())).coerceIn(0f, 1f) })
        if (page > 0 && peek > 0.dp) Coming(p, page, peek, Modifier.graphicsLayer { alpha = ((here() - 0.45f) * 1.9f).coerceIn(0f, 1f) }, { here() > 0.5f }, onCome)
    }
}

/** The head of the next card: a streak of light along its edge, its name, and the promise. */
@Composable
private fun Coming(p: Proposal?, page: Int, peek: Dp, modifier: Modifier, waiting: () -> Boolean, onCome: () -> Unit) {
    val c = StoreTheme.colors
    val open by remember { derivedStateOf(waiting) }
    if (!open) return
    Row(
        modifier.fillMaxWidth().height(peek).drawWithContent {
            drawRect(Brush.verticalGradient(listOf(c.background.copy(alpha = 0.30f), c.background.copy(alpha = 0.62f))))
            drawContent()
            drawLine(Brush.horizontalGradient(0f to c.metal.copy(alpha = 0f), 0.5f to c.metal, 1f to c.metal.copy(alpha = 0f)), Offset(0f, density), Offset(size.width, density), 2 * density)
        }.clickable(role = Role.Button, onClick = onCome).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = Space.lg),
        Arrangement.spacedBy(Space.md), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.xxs)) {
            Text(str(R.string.studio_next, page + 1), style = StoreTheme.type.caption, color = c.accent, maxLines = 1)
            Text(p?.title?.text().orEmpty(), style = StoreTheme.type.title.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (peek > 84.dp && LocalDensity.current.fontScale < 1.5f) Text(str(R.string.studio_swipe), style = StoreTheme.type.caption, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(StoreIcons.ArrowUp, null, Modifier.size(28.dp), tint = c.ink)
    }
}

@Composable
private fun Body(p: Proposal?, feed: ProposalFeed, page: Int, heard: Boolean, modifier: Modifier) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors; val he = isHebrew()
    val request = p?.request
    val tune = rememberTune(graph.tunes, request)
    val status by player { it.status }
    val at = player { s -> s.now?.let { if (it.durationMs > 0) it.positionMs.toFloat() / it.durationMs else 0f } ?: 0f }
    val seconds by player { s -> if (heard) ((s.now?.positionMs ?: 0) / 1000).toInt() else 0 }
    val composed = player { it.now?.composed ?: 0f }
    val length by player { it.now?.durationMs ?: 0L }; val last by player { it.now?.lastMs ?: 0L }; val active by player { it.active }
    val favorite by library { d -> request != null && d.isFavorite(request) }
    val kept by library { d -> request != null && d.saved(request)?.kept == true }
    val low = windowDp().height < 720.dp
    Column(modifier.fillMaxWidth(if (windowDp().height < 480.dp) 0.5f else 1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).column().padding(horizontal = Space.lg).padding(bottom = if (low) Space.xs else Space.md)) {
        if (p == null || request == null) return@Column
        val title = p.title.text()
        var details by rememberSaveable(request.seed) { mutableStateOf(false) }
        val side = windowDp().height < 480.dp
        val number = @Composable { Row(Modifier.clip(Shape.small).clickable(role = Role.Button, onClickLabel = str(R.string.studio_details)) { details = true }.heightIn(min = Space.touch), Arrangement.spacedBy(Space.xs), Alignment.CenterVertically) {
            Text(str(R.string.studio_number, page + 1), style = StoreTheme.type.label, color = c.accent, maxLines = 1)
            Icon(StoreIcons.Info, null, Modifier.size(16.dp), tint = c.accent)
        } }
        if (!side) number()
        if (details) StoreDialog(title, str(R.string.close), { details = false }, { details = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(p.character.text(), style = StoreTheme.type.body, color = c.ink)
                Text(p.instruments.values.map { instrumentName(it) }.distinct().joinToString(", ") + " · " + TimeText.elapsed(request.durationSec), style = StoreTheme.type.bodySmall, color = c.inkMuted)
                Text(str(R.string.music_code), Modifier.padding(top = Space.sm), style = StoreTheme.type.caption, color = c.inkMuted)
                androidx.compose.foundation.text.selection.SelectionContainer { Text(ltr(SeedCode.of(request.seed)), style = StoreTheme.type.title, color = c.ink) }
                Text(str(R.string.music_code_text), style = StoreTheme.type.bodySmall, color = c.inkMuted)
                val copy = com.storescore.app.platform.rememberCopy(); var copied by remember { mutableStateOf(false) }
                StoreButton(str(if (copied) R.string.link_copied else R.string.link_copy), { copy(Link.PAGE + "?" + Link.of(Shared.Music(feed.recipe, feed.seed, feed.lengthSec, page, feed.like?.seed))); copied = true }, style = ButtonStyle.Secondary, icon = if (copied) StoreIcons.Check else StoreIcons.Share)
                Text(str(R.string.link_copy_text), style = StoreTheme.type.bodySmall, color = c.inkMuted)
            }
        }
        if (side) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) { HeroTitle(title, Modifier.weight(1f, false), 30.dp, 22.dp, maxLines = 2); number() }
        else HeroTitle(title, Modifier.weight(1f, false).padding(top = Space.xxs), if (low) 42.dp else if (windowDp().width >= 600.dp) 84.dp else 54.dp, maxLines = 2)
        Text(p.character.text(), Modifier.padding(top = Space.xs), style = StoreTheme.type.body, color = c.ink, maxLines = if (low) 1 else 2, overflow = TextOverflow.Ellipsis)
        val seek = { to: Float -> graph.player.seek(request, (to * length).roundToLong()) }
        MelodyLine(
            tune, { if (heard) at.value else 0f }, seconds, request.durationSec, Modifier.padding(top = Space.sm), if (low) 36.dp else 52.dp, { if (heard) composed.value else 1f },
            piece = request.seed, last = last.toFloat() / length.coerceAtLeast(1), onSeek = seek.takeIf { heard && active && length > 0 },
        )
        val saved = str(R.string.track_saved); val removed = str(R.string.track_removed); val undo = str(R.string.undo); val more = str(R.string.studio_like, title); val back = str(R.string.cmp_back)
        Row(Modifier.fillMaxWidth().padding(top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            PlayButton(if (heard) status.button else PlayState.Paused, { if (heard && status != PlayerStatus.ERROR) graph.togglePlay() else graph.studio.play(p) }, size = if (low) 72.dp else 84.dp, description = if (heard) null else str(R.string.play_named, title))
            Spacer(Modifier.width(Space.sm))
            Deed(if (favorite) StoreIcons.HeartFilled else StoreIcons.Heart, str(R.string.studio_favorite), Modifier.weight(1f), favorite) { graph.library.toggleFavorite(p, he) }
            Deed(if (kept) StoreIcons.Check else StoreIcons.Save, str(if (kept) R.string.studio_saved else R.string.studio_save), Modifier.weight(1f), kept) {
                val before = graph.library.data.value.pieces
                if (kept) graph.library.update { d -> d.copy(pieces = d.pieces.filterNot { it.request.sameMusic(request) }) } else graph.library.save(p, title)
                nav.say(if (kept) removed else saved, undo) { graph.library.update { d -> d.restored(request, before) } }
            }
            Deed(StoreIcons.Export, str(R.string.studio_export), Modifier.weight(1f)) { nav.export(ExportTarget.Piece(request, title)) }
            Deed(StoreIcons.Seed, str(R.string.studio_more), Modifier.weight(1f)) { graph.studio.moreLikeThis(p); nav.say(more, back, graph.studio::back) }
        }
    }
}

/** What can be done with this track: an icon and its word. */
@Composable
internal fun Deed(icon: ImageVector, label: String, modifier: Modifier = Modifier, on: Boolean? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val c = StoreTheme.colors
    Column(
        modifier.clip(Shape.medium).then(if (on == null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { toggleableState = ToggleableState(on) })
            .heightIn(min = 60.dp).alpha(if (enabled) 1f else 0.45f).padding(horizontal = 1.dp, vertical = Space.sm),
        Arrangement.spacedBy(Space.xs, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = if (on == true) c.accent else c.ink)
        IconLabels { Text(label, style = StoreTheme.type.caption, color = c.ink, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}
