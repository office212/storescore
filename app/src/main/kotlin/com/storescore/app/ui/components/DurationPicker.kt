package com.storescore.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/** Minutes on a ruler where short lengths get room for single minutes and long ones step in tens. */
object DurationScale {
    const val MIN = MIN_PIECE_SEC / 60
    const val MAX = MAX_PIECE_SEC / 60
    val quick = listOf(5, 15, 30, 60, 120)
    internal val marks = listOf(5, 15, 30, 60, 120, 240)
    private const val SHIFT = 9f
    private val span = ln((MAX + SHIFT) / (MIN + SHIFT))

    fun toPosition(minutes: Int): Float = (ln((minutes.coerceIn(MIN, MAX) + SHIFT) / (MIN + SHIFT)) / span).coerceIn(0f, 1f)

    fun toMinutes(position: Float): Int {
        val raw = (MIN + SHIFT) * exp(position.coerceIn(0f, 1f) * span) - SHIFT
        val step = when { raw < 30 -> 1; raw < 120 -> 5; else -> 10 }
        return ((raw / step).roundToInt() * step).coerceIn(MIN, MAX)
    }

    /** The typed value, or null when it is not a whole number in range. */
    fun parse(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in MIN..MAX }
}

/** Quick choices, a fader, and an exact number. All three always show the same length. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DurationPicker(minutes: Int, onMinutesChange: (Int) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val type = StoreTheme.type; val c = StoreTheme.colors
    var typed by remember { mutableStateOf(minutes.toString()) }
    // Follow outside changes, but never fight a half-typed number.
    var seen by remember { mutableIntStateOf(minutes) }
    if (seen != minutes) { seen = minutes; if (DurationScale.parse(typed) != minutes) typed = minutes.toString() }
    val valid = DurationScale.parse(typed) != null

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.Top) {
            Text(durationText(minutes), Modifier.weight(1f).padding(top = Space.sm), style = type.headline, color = c.ink)
            StoreTextField(
                value = typed,
                onValueChange = { t -> typed = t.filter(Char::isDigit).take(3); DurationScale.parse(typed)?.let { seen = it; onMinutesChange(it) } },
                label = stringResource(R.string.cmp_minutes_label),
                modifier = Modifier.widthIn(min = 96.dp, max = 128.dp),
                error = !valid,
                enabled = enabled,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
        }
        if (!valid) FieldError(stringResource(R.string.cmp_minutes_error, DurationScale.MIN, DurationScale.MAX))
        Column {
            Fader(
                position = DurationScale.toPosition(minutes), onPositionChange = { typed = DurationScale.toMinutes(it).toString(); onMinutesChange(DurationScale.toMinutes(it)) },
                description = stringResource(R.string.cmp_length), valueText = durationText(minutes), enabled = enabled,
                marks = DurationScale.marks.map(DurationScale::toPosition), keyStep = 0.02f,
            )
            MarkLabels()
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            for (q in DurationScale.quick) StoreChip(durationText(q), selected = q == minutes, onClick = { typed = q.toString(); onMinutesChange(q) }, enabled = enabled)
        }
    }
}

/** Numbers engraved under the ruler, each centred on its mark; a number that would touch its neighbour is left out. */
@Composable
private fun MarkLabels() {
    val c = StoreTheme.colors; val style = StoreTheme.type.caption
    Layout(content = { for (m in DurationScale.marks) Text(ltr(m.toString()), style = style, color = c.inkMuted, maxLines = 1) }, Modifier.fillMaxWidth().clearAndSetSemantics { }) { items, constraints ->
        val placed = items.map { it.measure(Constraints()) }
        val pad = 8.dp.roundToPx(); val width = constraints.maxWidth
        layout(width, placed.maxOf { it.height }) {
            var edge = Int.MAX_VALUE
            for (i in placed.indices.reversed()) {
                val p = placed[i]
                val x = (pad + (width - 2 * pad) * DurationScale.toPosition(DurationScale.marks[i]) - p.width / 2f).roundToInt().coerceIn(0, width - p.width)
                if (x + p.width + 6.dp.roundToPx() <= edge) { p.placeRelative(x, 0); edge = x }
            }
        }
    }
}
