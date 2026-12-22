package com.storescore.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.storescore.app.R
import com.storescore.app.ui.theme.DarkStoreColors
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.theme.world
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey

/** "This one is playing", and the mark of the app: the window with the shadow of a note in it. Still on purpose; a dancing equaliser on every row would be noise. */
@Composable
fun PlayingMark(modifier: Modifier = Modifier, tint: Color = StoreTheme.colors.accent) = Icon(painterResource(R.drawable.ic_notification), null, modifier.size(18.dp), tint = tint)

/** A window onto a kind of music: the picture is the button, and its name stands at the foot of the wall, where the light has faded. */
@Composable
fun Poster(cover: CoverKey, title: String, onClick: () -> Unit, modifier: Modifier = Modifier, line: String? = null, picked: Boolean = false, large: Boolean = false) {
    val c = StoreTheme.colors; val shade = cover.category.world.night.shade; val ink = DarkStoreColors.ink
    Box(modifier.clip(Shape.medium).then(if (picked) Modifier.border(2.dp, c.metal, Shape.medium) else if (c.isCounter) Modifier.border(1.dp, c.seam, Shape.medium) else Modifier).clickable(role = Role.Button, onClick = onClick), propagateMinConstraints = true) {
        CoverArt(cover, Modifier.matchParentSize(), RectangleShape)
        Column(
            Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(0.25f to shade.copy(alpha = 0f), 0.68f to shade.copy(alpha = 0.80f), 1f to shade.copy(alpha = 0.96f))) }.padding(horizontal = if (large) Space.md else Space.sm, vertical = 10.dp),
            Arrangement.spacedBy(Space.xxs, Alignment.Bottom),
        ) {
            Text(title, style = if (large) StoreTheme.type.title else StoreTheme.type.titleSmall.copy(fontSize = 15.sp, lineHeight = 19.sp), color = ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (line != null) Text(line, style = StoreTheme.type.caption, color = ink.copy(alpha = 0.86f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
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
