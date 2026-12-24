package com.storescore.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.UserManager
import android.util.Log
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.storescore.app.MainActivity
import com.storescore.app.R
import com.storescore.app.data.isHebrew
import com.storescore.app.di.StoreScoreApp
import com.storescore.app.di.app
import com.storescore.app.playback.Artwork
import com.storescore.app.playback.PlaybackHub
import com.storescore.app.playback.PlaybackService
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.ui.theme.DarkStoreColors
import java.time.LocalDateTime
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MusicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusicWidget()
}

class MusicWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.app
        provideContent {
            val state by app.hub.state.collectAsState()
            val data by app.library.data.collectAsState()
            val words = AppLanguage.wrap(context, data.settings.language)
            WidgetBody(words, widgetModel(words, state, data, LocalDateTime.now()), app.artwork)
        }
    }

    companion object {
        val SMALL = DpSize(120.dp, 110.dp)
        val MEDIUM = DpSize(250.dp, 110.dp)
        val LARGE = DpSize(250.dp, 230.dp)
    }
}

/** The widget is always lamplit, whatever the phone's theme: it is a window, not a panel. */
private fun tone(c: androidx.compose.ui.graphics.Color) = ColorProvider(c)
private val ink = tone(DarkStoreColors.ink)
private val muted = tone(DarkStoreColors.ink.copy(alpha = 0.80f))
private val onPrimary = tone(DarkStoreColors.onPrimary)
private val soft = tone(DarkStoreColors.ink.copy(alpha = 0.14f))
private val accent = tone(DarkStoreColors.accent)

/**
 * Shapes are drawables and rounded bitmaps, because Android rounds the corners of a view only from version 12 on.
 * Android draws widgets itself and does not allow a font of ours there; everything else is the app's design.
 */
@Composable
internal fun WidgetBody(context: Context, m: WidgetModel, art: Artwork) {
    val size = LocalSize.current
    val open = actionStartActivity(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_PLAYER).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    val rtl = Resources.getSystem().configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    val tall = size.width < MusicWidget.MEDIUM.width
    val wall = art.scene(m.styleId, (size.width.value * SHARP).toInt(), (size.height.value * SHARP).toInt(), 22 * SHARP, rtl, context.isHebrew, tall)
    Box(GlanceModifier.fillMaxSize().background(ImageProvider(wall)).clickable(open)) {
        when {
            size.width < MusicWidget.MEDIUM.width -> Small(context, m)
            size.height < MusicWidget.LARGE.height -> Now(context, m, GlanceModifier.fillMaxSize())
            else -> Column(GlanceModifier.fillMaxSize()) {
                Now(context, m, GlanceModifier.fillMaxWidth().height(110.dp))
                Box(GlanceModifier.fillMaxWidth().height(1.dp).background(soft)) {}
                if (m.blocks.isNotEmpty()) Today(context, m) else Quick(context, m, art)
            }
        }
    }
}

@Composable
private fun Small(context: Context, m: WidgetModel) = Column(GlanceModifier.fillMaxSize().padding(10.dp)) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Spacer(GlanceModifier.defaultWeight())
        PlayButton(context, m, 40.dp)
    }
    Spacer(GlanceModifier.defaultWeight())
    Words(m.title, 13.sp, ink, bold = true, lines = 2)
    Words(m.short, 12.sp, muted)
}

@Composable
private fun Now(context: Context, m: WidgetModel, modifier: GlanceModifier) = Row(modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(GlanceModifier.defaultWeight().padding(end = 8.dp)) {
        Words(m.title, if (m.title.length > 18) 16.sp else 19.sp, ink, lines = 2)
        if (m.line.isNotEmpty()) Words(m.line, 13.sp, muted)
        m.next?.let { Words(it, 12.sp, accent) }
    }
    // One rule for "next": it is there whenever a piece plays or rests, because only then there is something to skip.
    // The tape runs from left to right in every language, so "next" stays on the right of "play" when the row is mirrored.
    val mirrored = Resources.getSystem().configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    if (mirrored && m.active) Beside(context, m)
    PlayButton(context, m, 52.dp)
    if (!mirrored && m.active) Beside(context, m)
}

/** Between two tries there is nothing to skip, but somebody may want silence. */
@Composable
private fun Beside(context: Context, m: WidgetModel) =
    if (m.stuck) Tap(R.drawable.pb_stop, context.getString(R.string.pb_stop), 48.dp, false, ink, service(context, PlaybackService.STOP))
    else Tap(R.drawable.pb_next, context.getString(R.string.pb_skip), 48.dp, false, ink, service(context, PlaybackService.NEXT))

/** Pixels per dp of the painted wall. Android limits what a widget may weigh, and light is soft. */
private const val SHARP = 1.6f

/** Today's program: what is on now, what comes, and one tap to start it. */
@Composable
private fun Today(context: Context, m: WidgetModel) = Column(GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
    // The round button above already starts the program, unless other music plays now.
    val button = m.canStartToday && m.active
    // The names stay on the dark side of the wall.
    val rows = LocalSize.current.width * 0.62f
    for (b in if (button) m.blocks.take(2) else m.blocks) Row(
        GlanceModifier.width(rows).height(26.dp).let { if (b.now) it.background(soft).cornerRadius(6.dp) else it }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(b.time, style = TextStyle(color = if (b.now) ink else muted, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        Spacer(GlanceModifier.width(10.dp))
        Words(b.name, 13.sp, if (b.now) ink else ink, bold = b.now, modifier = GlanceModifier.defaultWeight())
    }
    if (button) {
        Spacer(GlanceModifier.defaultWeight())
        Box(
            GlanceModifier.fillMaxWidth().height(48.dp).background(ImageProvider(R.drawable.pb_widget_button)).clickable(service(context, PlaybackService.PLAY_TODAY)),
            contentAlignment = Alignment.Center,
        ) { Text(context.getString(R.string.pb_widget_start_today), style = TextStyle(color = onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium), maxLines = 1) }
    }
}

@Composable
private fun Quick(context: Context, m: WidgetModel, art: Artwork) = Row(GlanceModifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 10.dp)) {
    for (q in m.quick) Column(
        GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 4.dp)
            .clickable(actionStartService(PlaybackService.intent(context, PlaybackService.PLAY_PRESET).putExtra(PlaybackService.PRESET, q.presetId).setData(android.net.Uri.parse("preset:${q.presetId}")), isForegroundService = true))
            .semantics { contentDescription = context.getString(R.string.pb_widget_play_named, q.name) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Cover(q.styleId, art, 58.dp)
        Spacer(GlanceModifier.height(4.dp))
        Text(q.name, style = TextStyle(color = ink, fontSize = 12.sp, textAlign = androidx.glance.text.TextAlign.Center), maxLines = 2)
    }
}

@Composable
private fun Cover(styleId: String?, art: Artwork, size: Dp) {
    val picture = art.rounded(styleId, 200, 0.12f)
    Image(ImageProvider(picture), null, GlanceModifier.size(size), ContentScale.Fit)
}

@Composable
private fun PlayButton(context: Context, m: WidgetModel, size: Dp) =
    if (m.playing) Tap(R.drawable.pb_pause, context.getString(R.string.pb_pause), size, true, onPrimary, service(context, PlaybackService.PAUSE))
    else Tap(R.drawable.pb_play, context.getString(R.string.pb_play), size, true, onPrimary, service(context, if (!m.active && m.canStartToday) PlaybackService.PLAY_TODAY else PlaybackService.RESUME))

@Composable
private fun Tap(icon: Int, label: String, size: Dp, cap: Boolean, tint: androidx.glance.unit.ColorProvider, action: Action) = Box(
    GlanceModifier.size(size).let { if (cap) it.background(ImageProvider(R.drawable.pb_widget_cap)) else it }.clickable(action).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { Image(ImageProvider(icon), null, GlanceModifier.size(26.dp), colorFilter = ColorFilter.tint(tint)) }

@Composable
private fun Words(text: String, size: TextUnit, color: androidx.glance.unit.ColorProvider, bold: Boolean = false, modifier: GlanceModifier = GlanceModifier, lines: Int = 1) =
    Text(text, modifier, TextStyle(color = color, fontSize = size, fontWeight = if (bold) FontWeight.Medium else FontWeight.Normal), maxLines = lines)

private fun service(context: Context, action: String) = actionStartService(PlaybackService.intent(context, action), isForegroundService = true)

/** Redraws the widget when something visible in it changes, never for the running position. */
object WidgetUpdates {
    @OptIn(FlowPreview::class)
    fun follow(app: StoreScoreApp, hub: PlaybackHub) {
        app.scope.launch {
            combine(hub.state, app.library.data) { s, d ->
                listOf(s.status, s.pause, s.now?.title, s.now?.blockName, s.next?.title, s.next?.blockName, s.sourceTitle, d.week, d.settings.language, d.settings.businessType)
            }.distinctUntilChanged().debounce(300).collect { refresh(app) }
        }
    }

    private suspend fun refresh(context: Context) {
        // Glance keeps its state in storage that is locked until the first unlock.
        if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
        try {
            val ids = AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
            if (ids != null && ids.isNotEmpty()) MusicWidget().updateAll(context)
        } catch (e: RuntimeException) { Log.w("StoreScore", "widget not updated", e) }
    }
}
