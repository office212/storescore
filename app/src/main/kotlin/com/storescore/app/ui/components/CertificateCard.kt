package com.storescore.app.ui.components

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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey

@Immutable
data class CertificateLine(val label: String, val value: String)

/** On-screen preview of the licence certificate: who, what, when, and the plain-language grant, under the light of the music. */
@Composable
fun CertificateCard(title: String, statement: String, lines: List<CertificateLine>, cover: CoverKey, modifier: Modifier = Modifier) {
    val c = StoreTheme.colors; val type = StoreTheme.type
    Column(modifier.fillMaxWidth().clip(Shape.large).background(if (c.isCounter) c.raised else c.surface).border(1.dp, c.seam, Shape.large)) {
        CoverArt(cover, Modifier.fillMaxWidth().height(96.dp), RectangleShape)
        Column(Modifier.padding(Space.xl), Arrangement.spacedBy(Space.lg)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = type.headline, color = c.ink)
                PlayingMark(Modifier.size(40.dp), c.metal)
            }
            for (l in lines) Column(Modifier.semantics(mergeDescendants = true) { }) {
                Text(l.label, style = type.caption, color = c.inkMuted)
                Text(l.value, style = type.titleSmall, color = c.ink)
            }
            Text(statement, style = type.bodySmall, color = c.ink)
        }
    }
}
