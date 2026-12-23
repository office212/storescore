package com.storescore.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.platform.mouseDrag
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Visually 36 dp high inside a 48 dp target. */
@Composable
fun StoreChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val c = StoreTheme.colors
    val fill by animateColorAsState(if (selected) c.primary else c.primary.copy(alpha = 0f), Motion.spec(Motion.QUICK), label = "chip")
    val ink = if (selected) c.onPrimary else c.ink
    Box(modifier.heightIn(min = Space.touch).alpha(if (enabled) 1f else 0.45f).toggleable(selected, enabled = enabled, role = Role.Checkbox, interactionSource = null, indication = null) { onClick() }, Alignment.Center) {
        Row(
            Modifier.heightIn(min = 36.dp).clip(Shape.round).background(fill).then(if (selected) Modifier else Modifier.border(1.dp, c.edge, Shape.round)).padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = ink)
            Text(text, style = StoreTheme.type.label, color = ink, maxLines = 1)
        }
    }
}

@Immutable
data class ChipItem(val id: String, val text: String, val icon: ImageVector? = null)

/** A scrolling line of chips, with an optional filter button that stays put. */
@Composable
fun FilterBar(
    chips: List<ChipItem>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = Space.lg),
    activeFilters: Int = 0,
    onOpenFilters: (() -> Unit)? = null,
    state: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f).mouseDrag(state), state, contentPadding = contentPadding, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            items(chips, key = { it.id }) { StoreChip(it.text, it.id in selected, { onToggle(it.id) }, icon = it.icon) }
        }
        if (onOpenFilters != null) StoreIconButton(StoreIcons.Filter, stringResource(R.string.cmp_filters_active, activeFilters), onOpenFilters, Modifier.padding(end = Space.xs), tint = if (activeFilters > 0) StoreTheme.colors.accent else StoreTheme.colors.ink)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = Space.touch), horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = StoreTheme.type.headline, color = StoreTheme.colors.ink)
        if (action != null) StoreButton(action, onAction, style = ButtonStyle.Quiet)
    }
}

/** Days in the order people here read a week: from Sunday in Israel and the US, from Monday in most of Europe. */
fun weekOrder(locale: Locale): List<DayOfWeek> {
    // A bare "Hebrew" locale has no country, and Java then falls back to Monday.
    val hebrew = locale.language == "iw" || locale.language == "he"
    val first = if (hebrew) DayOfWeek.SUNDAY else WeekFields.of(locale).firstDayOfWeek
    return List(7) { first.plus(it.toLong()) }
}

@Composable
fun DaySelector(selected: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit, modifier: Modifier = Modifier, today: DayOfWeek? = null) {
    val c = StoreTheme.colors
    val locale = com.storescore.app.platform.uiLocale()
    // Seven words do not fit a small phone at large text sizes; single letters do, and the full name is still spoken.
    val narrow = LocalDensity.current.fontScale > 1.2f
    Row(modifier.fillMaxWidth()) {
        for (day in weekOrder(locale)) {
            val on = day in selected
            val fill by animateColorAsState(if (on) c.primary else c.recessed, Motion.spec(Motion.QUICK), label = "day")
            val full = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            Box(
                Modifier.weight(1f).heightIn(min = Space.touch).toggleable(on, role = Role.Checkbox, interactionSource = null, indication = null) { onToggle(day) }
                    .semantics { contentDescription = full }.padding(horizontal = Space.xxs, vertical = Space.xxs),
                Alignment.Center,
            ) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(Shape.medium).background(fill)
                        .then(if (day == today) Modifier.border(2.dp, c.metal, Shape.medium) else Modifier),
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Text(shortDay(day, locale, narrow), style = StoreTheme.type.label, color = if (on) c.onPrimary else c.ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun shortDay(day: DayOfWeek, locale: Locale, narrow: Boolean): String =
    if (locale.language == "iw" || locale.language == "he") listOf("ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "ש׳", "א׳")[day.ordinal]
    else day.getDisplayName(if (narrow) TextStyle.NARROW_STANDALONE else TextStyle.SHORT_STANDALONE, locale)
