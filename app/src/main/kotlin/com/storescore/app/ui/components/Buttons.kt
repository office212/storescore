package com.storescore.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme

enum class ButtonStyle {
    /** One per screen: the thing to do. */
    Primary,
    /** An equal alternative. */
    Secondary,
    /** Text only: cancel, "see all". */
    Quiet,
    /** Deletes or stops something. */
    Danger,
}

@Composable
fun StoreButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = StoreTheme.colors
    val fill = when (style) { ButtonStyle.Primary -> c.primary; ButtonStyle.Danger -> c.danger; else -> Color.Transparent }
    val ink = when (style) { ButtonStyle.Primary -> c.onPrimary; ButtonStyle.Danger -> c.onDanger; ButtonStyle.Secondary -> c.ink; ButtonStyle.Quiet -> if (c.isDark) c.accent else c.primary }
    Row(
        modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = Space.touch)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(Shape.medium)
            .background(fill)
            .then(if (style == ButtonStyle.Secondary) Modifier.border(BorderStroke(1.dp, c.edge), Shape.medium) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (style == ButtonStyle.Quiet) Space.md else 20.dp, vertical = Space.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = ink)
            Spacer(Modifier.width(Space.sm))
        }
        Text(text, color = ink, style = StoreTheme.type.titleSmall, textAlign = TextAlign.Center)
    }
}

/** [selected] draws a soft plate behind the icon and is announced as the state of a toggle. Leave it null for plain actions. */
@Composable
fun StoreIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = StoreTheme.colors.ink,
    selected: Boolean? = null,
    enabled: Boolean = true,
) {
    val c = StoreTheme.colors
    val plate by animateColorAsState(if (selected == true) c.primarySoft else Color.Transparent, Motion.spec(Motion.QUICK), label = "plate")
    val press = remember { MutableInteractionSource() }
    val tap = if (selected == null) Modifier.clickable(press, ripple(bounded = false, radius = 24.dp), enabled, role = Role.Button, onClick = onClick)
    else Modifier.toggle(selected, press, enabled, onClick)
    Box(modifier.size(Space.touch).then(tap).semantics { contentDescription = description }, Alignment.Center) {
        Box(Modifier.size(38.dp).clip(Shape.medium).background(plate), Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp).alpha(if (enabled) 1f else 0.4f), tint = if (selected == true) c.onPrimarySoft else tint)
        }
    }
}

/** Angle of a travelling segment while something is being prepared; it stands still under reduced motion. */
@Composable
internal fun bufferingTurn(active: Boolean): Float = if (active && !LocalReducedMotion.current) {
    rememberInfiniteTransition(label = "buffer").animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "turn").value
} else 0f

enum class PlayState { Paused, Buffering, Playing }

/**
 * The one control that matters: a solid cap in an engraved bezel. Paused shows a triangle that folds into two bars.
 * While buffering, a lit segment travels round the bezel; when playing the whole bezel is lit.
 */
@Composable
fun PlayButton(state: PlayState, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 88.dp) {
    val c = StoreTheme.colors
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val sink by animateFloatAsState(if (pressed) 1f else 0f, Motion.spec(Motion.QUICK), label = "sink")
    val morph by animateFloatAsState(if (state == PlayState.Paused) 0f else 1f, Motion.spec(), label = "morph")
    val lit by animateFloatAsState(if (state == PlayState.Playing) 1f else 0f, Motion.spec(Motion.SLOW), label = "bezel")
    val turn = bufferingTurn(state == PlayState.Buffering)
    val action = stringResource(if (state == PlayState.Paused) R.string.cmp_play else R.string.cmp_pause)
    val busy = stringResource(R.string.cmp_buffering)

    Canvas(
        modifier.size(size).clip(CircleShape)
            .clickable(press, ripple(color = c.onPrimary), role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = action
                if (state == PlayState.Buffering) { stateDescription = busy; liveRegion = LiveRegionMode.Polite }
            },
    ) {
        val r = this.size.minDimension / 2
        val bezel = r * 0.105f
        drawCircle(c.recessed, r)
        val marks = 48
        for (i in 0 until marks) rotate(i * 360f / marks) {
            val inSegment = state == PlayState.Buffering && ((i * 360f / marks - turn + 720f) % 360f) < 110f
            val a = if (inSegment) 1f else 0.45f + 0.55f * lit
            drawLine(
                if (inSegment || lit > 0f) c.metal else c.edge,
                Offset(center.x, center.y - r + bezel * 0.45f), Offset(center.x, center.y - r + bezel * 1.15f),
                strokeWidth = r * 0.026f, cap = StrokeCap.Round, alpha = a,
            )
        }
        drawCircle(c.primary, r - bezel * 1.75f - sink * r * 0.025f)
        drawCircle(Color.White, r - bezel * 1.75f - sink * r * 0.025f - 0.75.dp.toPx(), alpha = if (c.isCounter) 0.05f else 0.16f, style = Stroke(1.dp.toPx()))
        playGlyph(morph, r * 0.62f, c.onPrimary)
    }
}

/** Triangle (0) to pause bars (1). Each half of the triangle becomes one bar. */
internal fun DrawScope.playGlyph(morph: Float, extent: Float, color: Color) {
    fun mix(a: Float, b: Float) = a + (b - a) * morph
    val u = extent / 2
    val cx = center.x; val cy = center.y
    // The triangle is nudged forward so that it looks centred.
    val shift = mix(u * 0.14f, 0f)
    val l = cx - u * mix(0.72f, 0.70f) + shift
    val m1 = cx + u * mix(0.02f, -0.18f) + shift
    val m2 = cx + u * mix(0.0f, 0.18f) + shift
    val e = cx + u * mix(0.86f, 0.70f) + shift
    val h = u * mix(0.92f, 0.82f); val hm = u * mix(0.49f, 0.82f); val he = u * mix(0.0f, 0.82f)
    val a = Path().apply { moveTo(l, cy - h); lineTo(m1, cy - hm); lineTo(m1, cy + hm); lineTo(l, cy + h); close() }
    val b = Path().apply { moveTo(m2, cy - hm); lineTo(e, cy - he); lineTo(e, cy + he); lineTo(m2, cy + hm); close() }
    val corner = Stroke(u * 0.14f, join = StrokeJoin.Round)
    for (p in listOf(a, b)) { drawPath(p, color, style = Fill); drawPath(p, color, style = corner) }
}

/** A quiet round button around a transport glyph, for the mini player and rows. */
@Composable
fun SmallPlayButton(state: PlayState, onClick: () -> Unit, modifier: Modifier = Modifier, description: String? = null) {
    val c = StoreTheme.colors
    val morph by animateFloatAsState(if (state == PlayState.Paused) 0f else 1f, Motion.spec(), label = "morph")
    val turn = bufferingTurn(state == PlayState.Buffering)
    val action = description ?: stringResource(if (state == PlayState.Paused) R.string.cmp_play else R.string.cmp_pause)
    val busy = stringResource(R.string.cmp_buffering)
    Canvas(
        modifier.size(Space.touch).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = action; if (state == PlayState.Buffering) stateDescription = busy },
    ) {
        val inset = 3.dp.toPx()
        drawCircle(c.primary, this.size.minDimension / 2 - inset)
        if (state == PlayState.Buffering) drawArc(c.metal, turn - 90f, 100f, false, Offset(inset / 2, inset / 2), Size(this.size.width - inset, this.size.height - inset), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        playGlyph(morph, this.size.minDimension * 0.34f, c.onPrimary)
    }
}
