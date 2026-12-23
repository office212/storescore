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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
fun TapeDirection(tape: Boolean = true, content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides if (tape) LayoutDirection.Ltr else LocalLayoutDirection.current, content = content)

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
            Text(subtitle, style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (time != null) Text(time, style = StoreTheme.type.label, color = c.inkMuted)
        trailing()
    }
}
