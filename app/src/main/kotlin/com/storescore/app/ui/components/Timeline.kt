package com.storescore.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import kotlin.math.max
import kotlin.math.roundToInt

/** Part of a day program. Minutes of the day; an end of 1440 is midnight. A block past midnight is given as two blocks. */
@Immutable
data class TimeBlock(val id: String, val start: Int, val end: Int, val title: String, val subtitle: String, val cover: CoverKey)

/**
 * Maps minutes to a height. Proportional, except that a short block is stretched to [minBlock] so it can still be read
 * and touched. The rest of the day moves down with it, so hours always line up with blocks.
 */
class TimeRuler(blocks: List<TimeBlock>, val from: Int, val to: Int, perHour: Float, minBlock: Float) {
    private val minutes = ArrayList<Int>(); private val tops = ArrayList<Float>()

    init {
        minutes += from; tops += 0f
        for (b in blocks.sortedBy { it.start }) {
            val s = b.start.coerceIn(minutes.last(), to); val e = b.end.coerceIn(s, to)
            if (e == s) continue
            if (s > minutes.last()) { tops += tops.last() + (s - minutes.last()) * perHour / 60f; minutes += s }
            tops += tops.last() + max(minBlock, (e - s) * perHour / 60f); minutes += e
        }
        if (minutes.last() < to) { tops += tops.last() + (to - minutes.last()) * perHour / 60f; minutes += to }
    }

    val height: Float get() = tops.last()

    fun y(minute: Int): Float {
        val m = minute.coerceIn(from, to)
        for (i in 1 until minutes.size) if (m <= minutes[i]) {
            val a = minutes[i - 1]; val f = (m - a) / (minutes[i] - a).toFloat()
            return tops[i - 1] + (tops[i] - tops[i - 1]) * f
        }
        return tops.last()
    }
}

/** The whole day as a column: hours at the start side, blocks beside them, a line of light at the present minute. Put it in a scrolling parent. */
@Composable
fun DayTimeline(
    blocks: List<TimeBlock>,
    onBlockClick: (TimeBlock) -> Unit,
    modifier: Modifier = Modifier,
    now: Int? = null,
    fromHour: Int = 6,
    toHour: Int = 24,
    hourHeight: Dp = 56.dp,
) {
    val c = StoreTheme.colors; val type = StoreTheme.type
    val density = LocalDensity.current
    val is24 = is24Hour()
    val ruler = remember(blocks, fromHour, toHour, hourHeight, density) {
        with(density) { TimeRuler(blocks, fromHour * 60, toHour * 60, hourHeight.toPx(), max(56.dp.toPx(), 3.7f * 13.sp().toPx())) }
    }
    // Android enlarges small type more than large type, so the room is measured in letters of the size that stands in it.
    val letter = with(density) { type.caption.fontSize.toDp() }
    val gutter = letter * if (is24) 4f else 6.2f
    // Room for one line of label, centred on its mark; grows with the text size.
    val lane = with(density) { max(16.dp.toPx(), 20.sp().toPx()).toDp() }
    fun dp(px: Float) = with(density) { px.toDp() }

    Box(modifier.fillMaxWidth().padding(vertical = Space.sm).height(dp(ruler.height) + lane)) {
        // Hour marks; those squeezed closer than a line of text are skipped.
        val gap = with(density) { 30.sp().toPx() }
        var last = -gap
        for (h in fromHour..toHour) {
            val y = ruler.y(h * 60)
            val nowNear = now != null && kotlin.math.abs(ruler.y(now) - y) < gap * 0.75f
            if (y - last < gap) continue
            last = y
            Row(Modifier.offset(y = dp(y)).fillMaxWidth().height(lane), verticalAlignment = Alignment.CenterVertically) {
                Text(if (nowNear) "" else TimeText.hour(h, is24), Modifier.width(gutter), style = type.caption, color = c.inkMuted, maxLines = 1, softWrap = false)
                Box(Modifier.weight(1f).height(1.dp).background(c.seam))
            }
        }
        for (b in blocks) {
            val top = ruler.y(b.start); val bottom = ruler.y(b.end)
            if (bottom <= top) continue
            val live = now != null && now >= b.start && now < b.end
            BlockCard(b, live, is24, if (live) (ruler.y(now!!) - top).roundToInt() else null, { onBlockClick(b) }, Modifier.padding(start = gutter).offset(y = dp(top) + lane / 2).height(dp(bottom - top)).fillMaxWidth().padding(vertical = 1.5.dp))
        }
        if (now != null && now in fromHour * 60..toHour * 60) {
            val label = stringResource(R.string.cmp_now) + ", " + TimeText.clock(now, is24)
            Row(Modifier.offset(y = dp(ruler.y(now))).fillMaxWidth().height(lane).semantics(mergeDescendants = true) { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
                Text(TimeText.clock(now, is24), Modifier.width(gutter).clearAndSetSemantics { }, style = type.caption, color = c.accent, maxLines = 1, softWrap = false)
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                Canvas(Modifier.weight(1f).fillMaxHeight()) {
                    val r = 5.dp.toPx(); val x = if (rtl) size.width else 0f
                    drawLine(c.background, Offset(0f, center.y), Offset(size.width, center.y), 5.dp.toPx())
                    drawLine(c.metal, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx())
                    drawCircle(c.background, r + 2.dp.toPx(), Offset(x, center.y)); drawCircle(c.metal, r, Offset(x, center.y))
                }
            }
        }
    }
}

private fun Int.sp() = androidx.compose.ui.unit.TextUnit(toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)

@Composable
private fun BlockCard(b: TimeBlock, live: Boolean, is24: Boolean, nowLine: Int?, onClick: () -> Unit, modifier: Modifier) {
    val c = StoreTheme.colors; val type = StoreTheme.type
    val time = TimeText.range(b.start, b.end, is24)
    Row(
        modifier.clip(Shape.medium).background(if (live) c.primarySoft else if (c.isCounter) c.raised else c.surface)
            .then(if (live) Modifier.border(1.5.dp, c.metal, Shape.medium) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        // Very large type needs the width more than the picture does.
        if (LocalDensity.current.fontScale < 1.6f) CoverArt(b.cover, Modifier.width(64.dp).fillMaxHeight(), RectangleShape)
        // Lines that do not fit are dropped whole, never cut in half.
        Layout(
            content = {
                val ink = if (live) c.onPrimarySoft else c.ink; val quiet = if (live) c.onPrimarySoft else c.inkMuted
                Text(b.title, style = type.titleSmall, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(time, style = type.bodySmall, color = quiet, maxLines = 1, softWrap = false)
                Text(b.subtitle, style = type.bodySmall, color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            Modifier.weight(1f).padding(horizontal = Space.md),
        ) { items, k ->
            val loose = Constraints(maxWidth = k.maxWidth)
            val lines = items.map { it.measure(loose) }
            val h = if (k.hasBoundedHeight) k.maxHeight else lines.sumOf { it.height }
            val clear = 5.dp.roundToPx()
            /** Tops of as many lines as fit from [first] on, stepping over the present-time line. */
            fun stack(first: Int): List<Int> {
                val tops = ArrayList<Int>(); var y = first
                for (l in lines) {
                    if (nowLine != null && y < nowLine + clear && y + l.height > nowLine - clear) y = nowLine + clear
                    if (tops.isNotEmpty() && y + l.height > h - 3.dp.roundToPx()) break
                    tops += y; y += l.height
                }
                return tops
            }
            val centred = lines.runningFold(0) { a, l -> a + l.height }.last { it <= h - 6.dp.roundToPx() || it == 0 || it == lines[0].height }
            val tops = stack(if (h - centred > 40.dp.roundToPx()) 10.dp.roundToPx() else ((h - centred) / 2).coerceAtLeast(0))
            layout(k.maxWidth, h) { tops.forEachIndexed { i, y -> lines[i].placeRelative(0, y) } }
        }
    }
}

/** The day at a glance: one strip, morning at the reading start. Each part shows the light of its music. */
@Composable
fun DayStrip(blocks: List<TimeBlock>, description: String, modifier: Modifier = Modifier, now: Int? = null, fromHour: Int = 6, toHour: Int = 24) {
    val c = StoreTheme.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val is24 = is24Hour()
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }) {
        Box(Modifier.fillMaxWidth().height(36.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = Space.xs).height(28.dp).clip(Shape.small).background(c.recessed)) {
                val span = (toHour - fromHour) * 60f; val width = maxWidth
                for (b in blocks) {
                    val s = ((b.start - fromHour * 60) / span).coerceIn(0f, 1f); val e = ((b.end - fromHour * 60) / span).coerceIn(0f, 1f)
                    if (e > s) CoverArt(b.cover, Modifier.offset(x = width * s).width(width * (e - s)).fillMaxHeight().padding(end = 1.5.dp), RectangleShape)
                }
            }
            if (now != null) Canvas(Modifier.fillMaxSize()) {
                val f = ((now - fromHour * 60) / ((toHour - fromHour) * 60f)).coerceIn(0f, 1f)
                val x = (if (rtl) 1 - f else f) * size.width
                val w = 3.dp.toPx()
                drawRect(c.background, Offset(x - w, 0f), Size(w * 2, size.height)); drawRect(c.metal, Offset(x - w / 2, 0f), Size(w, size.height))
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.SpaceBetween) {
            for (h in listOf(fromHour, (fromHour + toHour) / 2, toHour)) Text(TimeText.hour(h, is24), style = StoreTheme.type.caption, color = c.inkMuted)
        }
    }
}
