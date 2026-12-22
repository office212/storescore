package com.storescore.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme

internal fun Modifier.toggle(on: Boolean, press: MutableInteractionSource, enabled: Boolean, onClick: () -> Unit) =
    toggleable(on, press, ripple(bounded = false, radius = 24.dp), enabled, Role.Checkbox) { onClick() }

/** The drawing of a switch: a knob in a groove. On is at the end side, so it mirrors. Put it in a row that handles the tap. */
@Composable
fun SwitchMark(checked: Boolean, modifier: Modifier = Modifier) {
    val c = StoreTheme.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val on by animateFloatAsState(if (checked) 1f else 0f, Motion.spec(Motion.STANDARD), label = "switch")
    val groove by animateColorAsState(if (checked) c.primary else c.recessed, Motion.spec(), label = "groove")
    val cap = if (checked) c.onPrimary else c.edge
    Canvas(modifier.size(48.dp, 28.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(groove, cornerRadius = r)
        if (!checked) drawRoundRect(c.edge, Offset(0.75.dp.toPx(), 0.75.dp.toPx()), Size(size.width - 1.5.dp.toPx(), size.height - 1.5.dp.toPx()), r, style = Stroke(1.5.dp.toPx()))
        val h = size.height / 2; val travel = size.width - 2 * h
        drawCircle(cap, h - (if (checked) 4.dp else 7.dp).toPx(), Offset(h + travel * (if (rtl) 1 - on else on), h))
    }
}

/** A titled group of rows on one card, with seams between them. */
@Composable
fun RowGroup(modifier: Modifier = Modifier, fill: Color = StoreTheme.colors.surface, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(Shape.medium).background(fill), content = content)
}

@Composable
fun Seam(modifier: Modifier = Modifier) = HorizontalDivider(modifier, 1.dp, StoreTheme.colors.seam)

@Composable
private fun RowBody(title: String, modifier: Modifier, subtitle: String?, icon: ImageVector?, enabled: Boolean, end: @Composable RowScope.() -> Unit) {
    val c = StoreTheme.colors
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f).heightIn(min = 60.dp).padding(horizontal = Space.lg, vertical = Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(24.dp), tint = c.inkMuted)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            Text(title, style = StoreTheme.type.body, color = c.ink)
            if (subtitle != null) Text(subtitle, style = StoreTheme.type.bodySmall, color = c.inkMuted)
        }
        end()
    }
}

/** Opens something. [value] shows the current choice. Without [onClick] the row is plain information. */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    value: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val c = StoreTheme.colors
    // Large letters leave no room for two texts side by side.
    val below = value != null && LocalDensity.current.fontScale >= 1.6f
    RowBody(title, modifier.then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier), if (below) listOfNotNull(value, subtitle).joinToString("\n") else subtitle, icon, enabled) {
        if (value != null && !below) Text(value, Modifier.widthIn(max = 150.dp), style = StoreTheme.type.bodySmall, color = c.inkMuted, textAlign = TextAlign.End)
        if (onClick != null) Icon(StoreIcons.Chevron, null, Modifier.size(20.dp), tint = c.inkMuted)
    }
}

/** The whole row is the switch. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) = RowBody(title, modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange), subtitle, icon, enabled) { SwitchMark(checked) }

/** One of several. Wrap the rows in `Modifier.selectableGroup()`. */
@Composable
fun ChoiceRow(title: String, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null, icon: ImageVector? = null) {
    val c = StoreTheme.colors
    RowBody(title, modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect), subtitle, icon, true) {
        Icon(StoreIcons.Check, null, Modifier.size(24.dp), tint = if (selected) c.accent else Color.Transparent)
    }
}
