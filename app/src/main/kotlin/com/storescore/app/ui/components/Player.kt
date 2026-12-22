package com.storescore.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.Elevation
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey

/** Transport and track time run left to right in both languages, as on every deck ever made. */
@Composable
fun TapeDirection(content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

/** Previous, play, next. [onPrevious] null leaves the balance intact but shows no button. */
@Composable
fun TransportControls(state: PlayState, onPlay: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier, onPrevious: (() -> Unit)? = null) = TapeDirection {
    val c = StoreTheme.colors
    Row(modifier, Arrangement.spacedBy(Space.xl), Alignment.CenterVertically) {
        if (onPrevious != null) StoreIconButton(StoreIcons.Previous, stringResource(R.string.cmp_previous), onPrevious, tint = c.ink)
        else androidx.compose.foundation.layout.Spacer(Modifier.size(Space.touch))
        PlayButton(state, onPlay)
        StoreIconButton(StoreIcons.Next, stringResource(R.string.cmp_next), onNext, tint = c.ink)
    }
}

/** Always visible above the navigation bar while something is loaded. Tap opens the player. */
@Composable
fun MiniPlayer(
    cover: CoverKey,
    title: String,
    subtitle: String,
    state: PlayState,
    progress: () -> Float,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = StoreTheme.colors
    Column(modifier.fillMaxWidth().shadow(if (c.isDark) Elevation.flat else Elevation.floating, Shape.medium).clip(Shape.medium).background(c.raised).clickable(role = Role.Button, onClick = onOpen)) {
        Row(Modifier.padding(start = Space.sm, end = Space.xs, top = Space.sm, bottom = Space.sm), horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
            CoverArt(cover, Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = StoreTheme.type.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TapeDirection {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallPlayButton(state, onPlay)
                    StoreIconButton(StoreIcons.Next, stringResource(R.string.cmp_next), onNext, tint = c.ink)
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(2.dp)) {
            drawRect(c.seam)
            drawRect(c.metal, size = size.copy(width = size.width * progress().coerceIn(0f, 1f)))
        }
    }
}

/**
 * Track time. The bright part has been heard; the pale part is already composed and waiting, which is how an owner can see
 * that the music will not stop. Seeking is optional.
 */
@Composable
fun PlaybackProgress(
    played: () -> Float,
    rendered: () -> Float,
    elapsedText: String,
    totalText: String,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null,
) = TapeDirection {
    val c = StoreTheme.colors
    val label = stringResource(R.string.cmp_playback_position)
    val seek by rememberUpdatedState(onSeek)
    var drag by remember { mutableStateOf<Float?>(null) }
    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier.fillMaxWidth().height(if (onSeek != null) Space.touch else Space.lg)
                .semantics {
                    contentDescription = label; stateDescription = "$elapsedText / $totalText"
                    progressBarRangeInfo = ProgressBarRangeInfo(played().coerceIn(0f, 1f), 0f..1f)
                    seek?.let { s -> setProgress { s(it.coerceIn(0f, 1f)); true } }
                }
                .then(
                    if (onSeek == null) Modifier else Modifier
                        .pointerInput(Unit) { detectTapGestures { seek?.invoke((it.x / size.width).coerceIn(0f, 1f)) } }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                                onDragEnd = { drag?.let { seek?.invoke(it) }; drag = null }, onDragCancel = { drag = null },
                            ) { p, _ -> p.consume(); drag = (p.position.x / size.width).coerceIn(0f, 1f) }
                        },
                ),
        ) {
            val y = center.y; val w = 4.dp.toPx(); val pad = w / 2; val span = size.width - w
            val at = (drag ?: played()).coerceIn(0f, 1f)
            drawLine(if (c.isDark) c.recessed else c.seam, Offset(pad, y), Offset(size.width - pad, y), w, StrokeCap.Round)
            val ready = rendered().coerceIn(0f, 1f)
            if (ready > 0f) drawLine(c.metal, Offset(pad, y), Offset(pad + span * ready, y), w, StrokeCap.Round, alpha = 0.42f)
            if (at > 0f) drawLine(c.primary, Offset(pad, y), Offset(pad + span * at, y), w, StrokeCap.Round)
            // The tone arm: a needle, so it is not mistaken for a volume fader.
            drawLine(c.primary, Offset(pad + span * at, y - 9.dp.toPx()), Offset(pad + span * at, y + 9.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth().offset(y = if (onSeek != null) (-8).dp else 0.dp).clearAndSetSemantics { }, Arrangement.SpaceBetween) {
            Text(elapsedText, style = StoreTheme.type.caption, color = c.inkMuted)
            Text(totalText, style = StoreTheme.type.caption, color = c.inkMuted)
        }
    }
}

/** A coming track or program block. [time] is when it starts, already formatted. */
@Composable
fun UpNextRow(cover: CoverKey, title: String, subtitle: String, modifier: Modifier = Modifier, time: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val c = StoreTheme.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = Space.lg, vertical = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(cover, Modifier.size(44.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = StoreTheme.type.titleSmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (time != null) Text(time, style = StoreTheme.type.label, color = c.inkMuted)
        trailing()
    }
}
