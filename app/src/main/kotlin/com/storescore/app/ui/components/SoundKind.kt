package com.storescore.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.InstrumentArt
import com.storescore.engine.model.InstrumentInfo

/** Where the sound of an instrument comes from. The engine says it at the beginning of [InstrumentInfo.source]; SoundKindTest holds the two together. */
enum class SoundKind(@param:StringRes val label: Int, @param:StringRes val text: Int) {
    RECORDED(R.string.sound_recorded, R.string.sound_recorded_text),
    RELATIVE(R.string.sound_relative, R.string.sound_relative_text),
    COMPUTED(R.string.sound_computed, R.string.sound_computed_text);

    companion object {
        fun of(source: String) = when { source.startsWith("Recorded relative") -> RELATIVE; source.startsWith("Recorded") -> RECORDED; else -> COMPUTED }
    }
}

val InstrumentInfo.kind get() = SoundKind.of(source)

/** Full, half or empty: as quiet as a full stop, and told apart without colour. */
@Composable
fun SoundMark(kind: SoundKind, modifier: Modifier = Modifier, color: Color = StoreTheme.colors.accent) {
    Canvas(modifier.size(9.dp)) { soundMark(kind, color, center, layoutDirection == LayoutDirection.Rtl) }
}

/** The same mark for a drawing of its own. The filled half looks at the word. */
internal fun DrawScope.soundMark(kind: SoundKind, color: Color, at: Offset, rtl: Boolean) {
    val w = 1.4.dp.toPx(); val r = 4.5.dp.toPx() - w / 2
    if (kind == SoundKind.RECORDED) { drawCircle(color, r + w / 2, at); return }
    drawCircle(color, r, at, style = Stroke(w))
    if (kind == SoundKind.RELATIVE) drawArc(color, if (rtl) 90f else -90f, 180f, true, at - Offset(r, r), Size(r * 2, r * 2))
}

/** What the marks mean, once, above the shelves. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundLegend(modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(Space.xs)) {
    val c = StoreTheme.colors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
        for (k in SoundKind.entries) Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
            SoundMark(k); Text(stringResource(k.label), style = StoreTheme.type.caption, color = c.ink)
        }
    }
    Text(stringResource(R.string.sound_hold), style = StoreTheme.type.caption, color = c.inkMuted)
}

/** One instrument and how its sound is made. */
@Composable
fun SoundDialog(info: InstrumentInfo, name: String, hebrew: Boolean, onDismiss: () -> Unit) = StoreDialog(stringResource(R.string.sound_about), stringResource(R.string.close), onDismiss, onDismiss) {
    val c = StoreTheme.colors
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.lg), Alignment.CenterVertically) {
        InstrumentArt(info.id, info.category, Modifier.height(104.dp), stage = true)
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(name, style = StoreTheme.type.title, color = c.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) { SoundMark(info.kind); Text(stringResource(info.kind.label), style = StoreTheme.type.label, color = c.accent) }
        }
    }
    Text(stringResource(info.kind.text), Modifier.padding(top = Space.md), style = StoreTheme.type.body, color = c.ink)
    // The engine describes each sound in English only. A Hebrew reader gets the sentence above and nothing half translated.
    if (!hebrew) Text(info.source, Modifier.padding(top = Space.sm), style = StoreTheme.type.bodySmall, color = c.inkMuted)
}
