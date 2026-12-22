package com.storescore.app.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.theme.StoreTheme

private const val LINE = 1.06f

/** The name of the music, as large as its words allow. A word is never broken, and the title never outgrows the room it is given. */
@Composable
fun HeroTitle(text: String, modifier: Modifier = Modifier, largest: Dp = 58.dp, smallest: Dp = 26.dp, maxLines: Int = 3) = BoxWithConstraints(modifier) {
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val width = constraints.maxWidth; val height = constraints.maxHeight
    val display = StoreTheme.type.display
    val style = remember(text, width, height, largest, density, display) {
        val words = text.split(' ')
        // Sized in dp: the title is already the largest thing on the page, and follows large type only as far as the page allows.
        val top = largest * density.fontScale.coerceIn(0.85f, 1.25f)
        var size = top
        fun at(d: Dp) = with(density) { display.copy(fontSize = d.toSp(), lineHeight = (d * LINE).toSp(), lineBreak = LineBreak.Heading) }
        while (size > smallest) {
            val s = at(size)
            val whole = measurer.measure(text, s, constraints = Constraints(maxWidth = width))
            if (whole.lineCount <= maxLines && whole.size.height <= height && words.all { measurer.measure(it, s, softWrap = false).size.width <= width }) break
            size -= 2.dp
        }
        at(size.coerceAtLeast(smallest))
    }
    Text(text, Modifier.semantics { heading() }, style = style, color = StoreTheme.colors.ink, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
