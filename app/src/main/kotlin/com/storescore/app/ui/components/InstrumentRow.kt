package com.storescore.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import kotlin.math.roundToInt

/** One channel of the mixer. [audible] is false when this channel is silent because of its own mute or somebody else's solo. */
@Composable
fun InstrumentRow(
    icon: ImageVector,
    name: String,
    role: String,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    muted: Boolean,
    onMute: () -> Unit,
    solo: Boolean,
    onSolo: () -> Unit,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier,
    audible: Boolean = !muted,
    onVolumeCommitted: () -> Unit = {},
    /** What the position means, when it is not simply a percentage of the fader. */
    volumeText: String = stringResource(R.string.cmp_percent, (volume * 100).roundToInt()),
) {
    val c = StoreTheme.colors
    Column(modifier.fillMaxWidth().padding(start = Space.lg, end = Space.xs, top = Space.sm, bottom = Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).alpha(if (audible) 1f else 0.6f), horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(c.recessed, Shape.medium), Alignment.Center) { Icon(icon, null, Modifier.size(26.dp), tint = c.ink) }
                Column {
                    Text(name, style = StoreTheme.type.titleSmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(role, style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            StoreIconButton(if (muted) StoreIcons.VolumeOff else StoreIcons.VolumeUp, stringResource(R.string.cmp_mute, name), onMute, selected = muted, tint = c.inkMuted)
            StoreIconButton(StoreIcons.Solo, stringResource(R.string.cmp_solo, name), onSolo, selected = solo, tint = c.inkMuted)
            StoreIconButton(StoreIcons.Swap, stringResource(R.string.cmp_swap, name), onSwap, tint = c.inkMuted)
        }
        Fader(
            volume, onVolumeChange, stringResource(R.string.cmp_volume_of, name), volumeText,
            Modifier.padding(end = Space.md).alpha(if (audible) 1f else 0.55f), onRelease = onVolumeCommitted,
        )
    }
}
