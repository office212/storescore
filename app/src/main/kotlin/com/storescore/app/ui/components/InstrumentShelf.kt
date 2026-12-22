package com.storescore.app.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.res.stringResource
import com.storescore.app.R
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.InstrumentArt
import com.storescore.engine.model.InstrumentInfo

/**
 * One instrument on the shelf. The chosen ones stand in the light. A sample that sounds is shown as a line of light running along the edge of the shelf.
 * The mark before the name says how the sound is made, [onAbout] tells more. [corner] holds a second small action.
 */
@Composable
fun InstrumentTile(
    info: InstrumentInfo, name: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, stands: Dp = 104.dp,
    selectable: Boolean = true, state: String? = null, sample: (() -> Float)? = null, onAbout: (() -> Unit)? = null, corner: (@Composable BoxScope.() -> Unit)? = null,
) {
    val c = StoreTheme.colors
    val about = if (onAbout != null) stringResource(R.string.sound_about) else null; val kind = stringResource(info.kind.label)
    val press = remember { MutableInteractionSource() }
    Box(modifier.combinedClickable(press, ripple(bounded = true), role = Role.Button, onLongClickLabel = about, onLongClick = onAbout, onClick = onClick).semantics { if (selectable) selected = on; stateDescription = listOfNotNull(state, kind).joinToString(", ") }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().padding(top = if (corner != null) 36.dp else Space.lg).drawBehind {
                    val y = size.height - stands.toPx() * 0.055f; val w = 1.dp.toPx()
                    drawLine(c.seam, Offset(0f, y), Offset(size.width, y), w)
                    if (sample != null) { val f = sample().coerceIn(0f, 1f) * size.width; drawLine(c.metal, Offset(0f, y), Offset(f, y), 2 * w) }
                },
                Alignment.BottomCenter,
            ) { InstrumentArt(info.id, info.category, Modifier.height(stands), on, stage = true) }
            Row(Modifier.padding(horizontal = Space.xxs, vertical = Space.sm), Arrangement.spacedBy(Space.xs, Alignment.CenterHorizontally)) {
                SoundMark(info.kind, Modifier.padding(top = 4.dp), if (on) c.accent else c.inkMuted)
                Text(
                    name, Modifier.weight(1f, false), style = StoreTheme.type.caption,
                    color = if (on) c.ink else c.inkMuted, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        corner?.invoke(this)
    }
}
