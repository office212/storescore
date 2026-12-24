package com.storescore.app.ui.screens

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.storescore.app.platform.uiLocale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.R
import com.storescore.app.core.*
import com.storescore.app.ui.components.*
import com.storescore.app.ui.components.PlayState as ButtonState
import com.storescore.app.ui.nav.LocalClock
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.catalog.*
import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.model.L10n
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.session.*
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

// --- Words ---

@Composable @ReadOnlyComposable
fun str(@StringRes id: Int, vararg args: Any): String = stringResource(id, *args)

@Composable @ReadOnlyComposable
fun plural(@PluralsRes id: Int, n: Int, vararg args: Any = arrayOf(n)): String = pluralStringResource(id, n, *args)

val Locale.hebrew: Boolean get() = language == "iw" || language == "he"

@Composable @ReadOnlyComposable
fun isHebrew(): Boolean = uiLocale().hebrew

@Composable @ReadOnlyComposable
fun L10n.text(): String = get(isHebrew())

val LocalTime.minuteOfDay: Int get() = hour * 60 + minute

/** An instant as the wall clock of the shop shows it. */
@Composable
fun clockText(t: Instant): String = TimeText.clock(t.atZone(LocalClock.current.zone).toLocalTime().minuteOfDay, is24Hour())

/** The present minute; recomposes when it changes. */
@Composable
fun rememberNow(): State<ZonedDateTime> {
    val clock = LocalClock.current
    return produceState(ZonedDateTime.now(clock), clock) {
        while (true) {
            value = ZonedDateTime.now(clock)
            delay(60_000L - clock.millis() % 60_000 + 20)
        }
    }
}

// --- State ---

/** One aspect of the player. A screen that asks only for the title is left alone while the position runs. */
@Composable
fun <T> player(select: (PlayerState) -> T): State<T> = aspect(LocalGraph.current.player.state, select)

@Composable
fun <T> library(select: (LibraryData) -> T): State<T> = aspect(LocalGraph.current.library.data, select)

/** A question can speak of something that changes, such as "is the piece that is heard now a favorite?". So the newest one counts, not the first. */
@Composable
private fun <S, T> aspect(flow: StateFlow<S>, select: (S) -> T): State<T> {
    val all = flow.collectAsStateWithLifecycle(); val question by rememberUpdatedState(select)
    return remember(all) { derivedStateOf { question(all.value) } }
}

/**
 * The catalog has thousands of entries, and building it on the main thread would delay the first frame.
 * Screens that show styles or presets wait for [catalogReady] and draw their frame meanwhile.
 */
object Catalog {
    @Volatile var ready = false
        private set

    fun load() { Styles.all.size; Presets.all.size; DayTemplates.all.size; ready = true }

    suspend fun await() { if (!ready) withContext(Dispatchers.Default) { load() } }

    /** The search index and the proof check are slower and not needed for the first screens. */
    fun warmUp() { load(); Styles.warmUpSearch(); ProofFile.provenCount }
}

@Composable
fun catalogReady(): Boolean = produceState(Catalog.ready) { if (!value) { Catalog.await(); value = true } }.value

/** How many styles a test has proven distinct, or null: then no number may be shown anywhere. */
@Composable
fun provenStyles(): Int? = produceState<Int?>(null) { value = withContext(Dispatchers.Default) { ProofFile.provenCount } }.value

/** New ids and seeds. Main thread only. */
internal val fresh by lazy { Ids(SecureRandom().nextLong()) }

@Composable
fun windowDp(): DpSize {
    val px = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { DpSize(px.width.toDp(), px.height.toDp()) }
}

// --- Player ---

val PlayerState.item: PlayItem? get() = (source as? SessionSource.Endless)?.item
val PlayerState.presetId: String? get() = (item as? PlayItem.Preset)?.presetId?.takeIf { active }
val PlayerState.active: Boolean get() = status == PlayerStatus.PLAYING || status == PlayerStatus.PREPARING || status == PlayerStatus.PAUSED
val PlayerStatus.button: ButtonState get() = when (this) { PlayerStatus.PLAYING -> ButtonState.Playing; PlayerStatus.PREPARING -> ButtonState.Buffering; else -> ButtonState.Paused }

fun AppGraph.playPreset(p: Preset) = player.play(SessionSource.Endless(PlayItem.Preset(fresh.id(), p.id, fresh.seed())), p.name)

fun AppGraph.playStyle(s: StyleSpec) {
    library.update { it.copy(recentStyles = (listOf(s.id) + (it.recentStyles - s.id)).take(30)) }
    player.play(SessionSource.Endless(PlayItem.Style(fresh.id(), s.id, fresh.seed())), s.name)
}

/** Plays a finished piece once, at its own length. */
fun AppGraph.playPiece(p: SavedPiece) {
    val item = if (p.longForm) PlayItem.LongForm(p.id, p.request, p.title) else PlayItem.SavedTrack(p.id, p.request, p.title)
    playList(Playlist(p.id, p.title, listOf(item)))
}

fun AppGraph.playList(p: Playlist, from: String? = null) = player.play(SessionSource.OfPlaylist(p, from), L10n(p.name, p.name))

fun AppGraph.togglePlay() {
    val s = player.state.value
    when (s.status) {
        PlayerStatus.PLAYING, PlayerStatus.PREPARING -> player.pause()
        PlayerStatus.PAUSED -> player.resume()
        // Where music could not be made, play tries at once what is tried later anyway. To play the source would begin with its first piece again.
        else -> if (s.offerContinue || s.status == PlayerStatus.ERROR) player.continueLast() else s.source.let { if (it != null) player.play(it, s.sourceTitle ?: L10n("", "")) else playPreset(Presets.firstFor(business())) }
    }
}

fun AppGraph.business(): BusinessType = library.data.value.settings.type ?: BusinessType.CAFE
val Settings.type: BusinessType? get() = businessType?.let { n -> BusinessType.entries.firstOrNull { it.name == n } }

fun AppGraph.setting(change: (Settings) -> Settings) = library.update { it.copy(settings = change(it.settings)) }

fun AppGraph.toggleStyle(id: String) = library.update { it.copy(favoriteStyles = if (id in it.favoriteStyles) it.favoriteStyles - id else listOf(id) + it.favoriteStyles) }
fun AppGraph.togglePreset(id: String) = library.update { it.copy(favoritePresets = if (id in it.favoritePresets) it.favoritePresets - id else listOf(id) + it.favoritePresets) }
fun AppGraph.toggleInstrument(id: String) = library.update { it.copy(favoriteInstruments = if (id in it.favoriteInstruments) it.favoriteInstruments - id else listOf(id) + it.favoriteInstruments) }

/** Which sample is playing, and how far. Read [progress] while drawing only. */
@Stable
class AuditionView(private val now: State<Audition?>, private val at: State<Float>) {
    val progress: () -> Float = { at.value }
    private fun state(on: Boolean) = if (!on) AuditionState.Idle else if (now.value?.progress == 0f) AuditionState.Loading else AuditionState.Playing
    fun ofStyle(id: String) = state(now.value.let { it != null && it.instrumentId == null && it.styleId == id })
    fun ofInstrument(id: String) = state(now.value?.instrumentId == id)
}

@Composable
fun rememberAudition(): AuditionView {
    // Progress is rounded to started or not here, so rows recompose twice per sample instead of on every tick.
    val now = player { s -> s.audition?.let { it.copy(progress = if (it.progress > 0f) 1f else 0f) } }
    val at = player { it.audition?.progress ?: 0f }
    val player = LocalGraph.current.player
    // A sample belongs to the page it was started on.
    DisposableEffect(player) { onDispose { if (player.state.value.audition != null) player.stopAudition() } }
    return remember { AuditionView(now, at) }
}

// --- Pictures ---

fun styleCover(id: String) = CoverKey(Styles.find(id)?.category ?: StyleCategory.ACOUSTIC, id)
fun StyleSpec.cover() = CoverKey(category, id)
fun Preset.cover() = CoverKey(Styles.find(styles.first().styleId)?.category ?: StyleCategory.ACOUSTIC, id)

fun PlayItem.cover(): CoverKey = when (this) {
    is PlayItem.Style -> styleCover(styleId)
    is PlayItem.Recipe -> styleCover(recipe.styleId)
    is PlayItem.Preset -> Presets.find(presetId)?.cover() ?: CoverKey(StyleCategory.ACOUSTIC, id)
    is PlayItem.Fixed -> CoverKey(Styles.find(request.styleId)?.category ?: StyleCategory.ACOUSTIC, request.seed)
}

fun Playlist.cover(): CoverKey = items.firstOrNull()?.cover() ?: CoverKey(StyleCategory.CLASSICAL, id)
fun BlockContent.cover(): CoverKey = when (this) { is BlockContent.OfItem -> item.cover(); is BlockContent.OfPlaylist -> playlist.cover() }

fun PlayItem.name(he: Boolean): String = title?.takeIf { it.isNotBlank() } ?: when (this) {
    is PlayItem.Style -> Styles.find(styleId)?.name?.get(he)
    is PlayItem.Preset -> Presets.find(presetId)?.name?.get(he)
    is PlayItem.Recipe -> Styles.find(recipe.styleId)?.name?.get(he)
    is PlayItem.Fixed -> Styles.find(request.styleId)?.name?.get(he)
} ?: "?"

fun BlockContent.name(he: Boolean): String = when (this) { is BlockContent.OfItem -> item.name(he); is BlockContent.OfPlaylist -> playlist.name }

/** "Piano, double bass, brushes": who plays, each once. */
fun StyleSpec.players(bank: InstrumentBank, he: Boolean): String =
    instruments.values.distinct().filter(bank::has).joinToString(", ") { bank.info(it).name.get(he) }

/** A family's versions are called by what sets them apart; the plain one has nothing. */
fun StyleSpec.versionName(he: Boolean): String? = name.get(he).substringAfter(", ", "").takeIf { it.isNotEmpty() }?.replaceFirstChar(Char::uppercase)

/** Without the sentence that repeats the family's own description. */
fun StyleSpec.shortText(he: Boolean): String = description.get(he).substringBefore(if (he) " במקור: " else " Original: ")

// --- Page parts ---

@Composable
fun Page(title: String, back: Boolean = true, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val nav = LocalNav.current
    Column(Modifier.fillMaxSize()) {
        StoreTopBar(title, onBack = if (back) onBack ?: nav::back else null, actions = actions)
        content()
    }
}

/** Reading width on a tablet, centred. */
fun Modifier.column() = fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 640.dp).fillMaxWidth()

data class MenuAction(@param:StringRes val text: Int, val icon: ImageVector, val danger: Boolean = false, val onClick: () -> Unit)

@Composable
fun MoreMenu(name: String, actions: List<MenuAction>) {
    var open by remember { mutableStateOf(false) }
    val c = StoreTheme.colors
    Box {
        StoreIconButton(StoreIcons.More, str(R.string.more_for, name), { open = true }, tint = c.inkMuted)
        DropdownMenu(open, { open = false }, containerColor = c.raised, shape = com.storescore.app.ui.theme.Shape.medium) {
            for (a in actions) DropdownMenuItem(
                { Text(str(a.text), style = StoreTheme.type.body) }, { open = false; a.onClick() },
                leadingIcon = { Icon(a.icon, null, Modifier.size(22.dp)) },
                colors = if (a.danger) MenuDefaults.itemColors(textColor = c.danger, leadingIconColor = c.danger) else MenuDefaults.itemColors(textColor = c.ink, leadingIconColor = c.inkMuted),
            )
        }
    }
}

/** A style anywhere in the app: tap for its page, headphones for the sample, heart for favourites. */
@Composable
fun CatalogRow(s: StyleSpec, audition: AuditionView, favorite: Boolean, modifier: Modifier = Modifier, title: String = s.name.text(), subtitle: String = s.shortText(isHebrew()), playing: Boolean = false, onClick: (() -> Unit)? = null) {
    val graph = LocalGraph.current; val nav = LocalNav.current
    StyleRow(
        s.cover(), title, subtitle, onClick ?: { nav.go(com.storescore.app.ui.nav.Route.Style(s.id)) }, { graph.player.audition(s.id) }, { graph.toggleStyle(s.id) },
        modifier, favorite, playing, audition.ofStyle(s.id), audition.progress,
    )
}

/** A preset as a row; its sample is the style it opens with. */
@Composable
fun PresetRow(p: Preset, audition: AuditionView, favorite: Boolean, modifier: Modifier = Modifier, playing: Boolean = false, onClick: () -> Unit) {
    val graph = LocalGraph.current; val first = p.styles.first().styleId
    StyleRow(p.cover(), p.name.text(), p.description.text(), onClick, { graph.player.audition(first) }, { graph.togglePreset(p.id) }, modifier, favorite, playing, audition.ofStyle(first), audition.progress)
}

@Composable
fun instrumentName(id: String): String = LocalInstruments.current.let { if (it.has(id)) it.info(id).name.text() else id }

/** One line of small text with an icon, for facts. */
@Composable
fun Fact(icon: ImageVector, text: String, modifier: Modifier = Modifier, tint: Color = StoreTheme.colors.inkMuted) =
    Row(modifier, Arrangement.spacedBy(com.storescore.app.ui.theme.Space.sm), Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = tint)
        Text(text, style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
    }

/** Tiles that hold words get wider with the text size, so that a word is never broken in the middle. */
@Composable
fun textual(width: Dp): Dp = width * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
