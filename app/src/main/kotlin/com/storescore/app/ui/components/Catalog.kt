package com.storescore.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey

/** The big choice on the home screen. The picture is the button; tapping anywhere starts the music. */
@Composable
fun PresetCard(cover: CoverKey, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier, playing: Boolean = false, coverRatio: Float = 1.15f) {
    val c = StoreTheme.colors
    val state = stringResource(R.string.cmp_playing_now)
    Column(
        modifier.clip(Shape.medium).background(c.surface)
            .then(if (playing) Modifier.border(2.dp, c.metal, Shape.medium) else if (c.isCounter) Modifier.border(1.dp, c.seam, Shape.medium) else Modifier)
            .clickable(role = Role.Button, onClick = onClick).semantics { if (playing) stateDescription = state },
    ) {
        CoverArt(cover, Modifier.fillMaxWidth().aspectRatio(coverRatio), RectangleShape)
        Row(Modifier.fillMaxWidth().padding(start = Space.md, end = Space.md, top = 10.dp, bottom = Space.md), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text(title, style = StoreTheme.type.titleSmall, color = c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = StoreTheme.type.bodySmall, color = c.inkMuted, minLines = 2, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (playing) PlayingMark(Modifier.padding(top = Space.xs))
        }
    }
}

/** "This one is playing": the awning of the logo, still on purpose. A dancing equaliser on every row would be noise. */
@Composable
fun PlayingMark(modifier: Modifier = Modifier) {
    val color = StoreTheme.colors.accent
    Canvas(modifier.size(16.dp)) {
        val lengths = floatArrayOf(0.52f, 0.76f, 1f, 0.76f, 0.52f)
        val w = size.width / 9f
        for ((i, l) in lengths.withIndex()) drawLine(color, Offset(w / 2 + i * w * 2, w / 2), Offset(w / 2 + i * w * 2, size.height * l - w / 2), w, StrokeCap.Round)
    }
}

enum class AuditionState { Idle, Loading, Playing }

/** Starts the 15 second sample. The ring is the time used; [progress] is read while drawing, so it can change every frame for free. */
@Composable
fun AuditionButton(name: String, state: AuditionState, progress: () -> Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = StoreTheme.colors
    val label = stringResource(if (state == AuditionState.Idle) R.string.cmp_audition else R.string.cmp_audition_stop, name)
    val busy = stringResource(R.string.cmp_buffering)
    val turn = bufferingTurn(state == AuditionState.Loading)
    Box(
        modifier.size(Space.touch).clip(Shape.round).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; if (state == AuditionState.Loading) stateDescription = busy },
        Alignment.Center,
    ) {
        Canvas(Modifier.size(38.dp)) {
            val w = 2.5.dp.toPx(); val loading = state == AuditionState.Loading; val box = Size(size.width - w, size.height - w); val at = Offset(w / 2, w / 2)
            if (state == AuditionState.Idle) drawCircle(c.edge, (size.minDimension - 1.5.dp.toPx()) / 2, style = Stroke(1.5.dp.toPx()))
            else {
                drawCircle(c.primarySoft, size.minDimension / 2)
                drawArc(c.metal, -90f + if (loading) turn else 0f, 360f * (if (loading) 0.2f else progress().coerceIn(0f, 1f)), false, at, box, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        Icon(if (state == AuditionState.Idle) StoreIcons.Audition else StoreIcons.Stop, null, Modifier.size(if (state == AuditionState.Idle) 20.dp else 18.dp), tint = if (state == AuditionState.Idle) c.ink else c.onPrimarySoft)
    }
}

@Composable
fun HeartButton(name: String, favorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) = StoreIconButton(
    if (favorite) StoreIcons.HeartFilled else StoreIcons.Heart,
    stringResource(if (favorite) R.string.cmp_favorite_remove else R.string.cmp_favorite_add, name),
    onToggle, modifier, tint = if (favorite) StoreTheme.colors.accent else StoreTheme.colors.inkMuted,
)

/** One of thousands. Tap the row to play it, the headphones to sample it. */
@Composable
fun StyleRow(
    cover: CoverKey,
    name: String,
    subtitle: String,
    onClick: () -> Unit,
    onAudition: () -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    favorite: Boolean = false,
    playing: Boolean = false,
    audition: AuditionState = AuditionState.Idle,
    auditionProgress: () -> Float = { 0f },
) {
    val c = StoreTheme.colors
    val state = stringResource(R.string.cmp_playing_now)
    Row(modifier.fillMaxWidth().heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 72.dp).clickable(role = Role.Button, onClick = onClick).semantics { if (playing) stateDescription = state }
                .padding(start = Space.lg, end = Space.sm, top = Space.sm, bottom = Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(cover, Modifier.size(56.dp).then(if (playing) Modifier.border(2.dp, c.metal, Shape.small) else Modifier))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text(name, style = StoreTheme.type.titleSmall, color = if (playing) c.accent else c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        AuditionButton(name, audition, auditionProgress, onAudition)
        HeartButton(name, favorite, onFavorite, Modifier.padding(end = Space.xs))
    }
}

/** [count] is a finished line such as "312 styles". */
@Composable
fun CategoryTile(title: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, count: String? = null, cover: CoverKey? = null) {
    val c = StoreTheme.colors
    Row(
        modifier.heightIn(min = 112.dp).height(IntrinsicSize.Min).clip(Shape.medium).background(c.surface)
            .then(if (c.isCounter) Modifier.border(1.dp, c.seam, Shape.medium) else Modifier).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cover != null) CoverArt(cover, Modifier.width(44.dp).fillMaxHeight(), RectangleShape)
        Column(Modifier.weight(1f).padding(horizontal = Space.md, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            Icon(icon, null, Modifier.size(22.dp), tint = c.accent)
            Text(title, style = StoreTheme.type.label, color = c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (count != null) Text(count, style = StoreTheme.type.caption, color = c.inkMuted)
        }
    }
}
