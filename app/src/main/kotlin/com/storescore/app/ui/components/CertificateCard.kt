package com.storescore.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreColors
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class CertificateLine(val label: String, val value: String)

/** On-screen preview of the licence certificate: who, what, when, and the plain-language grant. */
@Composable
fun CertificateCard(title: String, statement: String, lines: List<CertificateLine>, cover: CoverKey, modifier: Modifier = Modifier) {
    val c = StoreTheme.colors; val type = StoreTheme.type
    Column(
        modifier.fillMaxWidth().clip(Shape.large).background(if (c.isCounter) c.raised else c.surface).padding(Space.sm)
            .border(1.5.dp, c.metal, Shape.medium).padding(Space.xs).border(0.75.dp, c.metal, Shape.small).padding(Space.lg),
        Arrangement.spacedBy(Space.lg),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = type.headline.copy(fontSize = type.title.fontSize * 1.15f, lineHeight = type.title.lineHeight * 1.15f), color = c.ink)
            Seal(c)
        }
        Guilloche(c)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            CoverArt(cover, Modifier.size(64.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(Space.sm)) {
                for (l in lines) Column(Modifier.semantics(mergeDescendants = true) { }) {
                    Text(l.label, style = type.caption, color = c.inkMuted)
                    Text(l.value, style = type.titleSmall, color = c.ink)
                }
            }
        }
        Text(statement, style = type.bodySmall, color = c.ink)
    }
}

@Composable
private fun Seal(c: StoreColors) = Canvas(Modifier.size(52.dp)) {
    val r = size.minDimension / 2
    val rim = Path()
    for (i in 0..72) {
        val a = i / 72f * 2 * PI.toFloat(); val q = r * (0.93f + 0.07f * cos(a * 18))
        val x = center.x + cos(a) * q; val y = center.y + sin(a) * q
        if (i == 0) rim.moveTo(x, y) else rim.lineTo(x, y)
    }
    drawPath(rim, c.metal)
    drawCircle(c.surface, r * 0.76f, style = Stroke(1.dp.toPx()))
    // The awning from the logo.
    val w = r * 0.15f
    for ((i, l) in floatArrayOf(0.44f, 0.62f, 0.82f, 0.62f, 0.44f).withIndex()) {
        val x = center.x + (i - 2) * w * 1.65f; val top = center.y - r * 0.38f
        drawLine(c.surface, Offset(x, top), Offset(x, top + r * l), w, StrokeCap.Round)
    }
}

/** The interlaced line that banknotes use, here as a rule between title and facts. */
@Composable
private fun Guilloche(c: StoreColors) = Canvas(Modifier.fillMaxWidth().height(10.dp)) {
    val step = 2.dp.toPx(); val wave = 26.dp.toPx()
    for (k in 0 until 3) {
        val p = Path(); var x = 0f
        while (x <= size.width) {
            val y = center.y + sin(x / wave * 2 * PI.toFloat() + k * 2.094f) * size.height * 0.42f
            if (x == 0f) p.moveTo(x, y) else p.lineTo(x, y)
            x += step
        }
        drawPath(p, c.metal, style = Stroke(0.9.dp.toPx()))
    }
}
