package com.storescore.app.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.storescore.app.R
import com.storescore.app.ui.theme.Elevation
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey

// --- Bars ---

@Composable
fun StoreTopBar(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null, insets: WindowInsets = WindowInsets.statusBars, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().windowInsetsPadding(insets).heightIn(min = 64.dp).padding(start = if (onBack != null) Space.xs else Space.lg, end = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) StoreIconButton(StoreIcons.Back, stringResource(R.string.cmp_back), onBack)
        Text(
            title, Modifier.weight(1f).padding(start = if (onBack != null) Space.xs else Space.xxs, end = Space.sm).semantics { heading() },
            style = if (onBack != null) StoreTheme.type.title else StoreTheme.type.headline, color = StoreTheme.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

@Immutable
data class NavItem(val id: String, val label: String, val icon: ImageVector)

/** Lies over the page, whose own colour rises behind it. */
@Composable
fun StoreNavBar(items: List<NavItem>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, insets: WindowInsets = WindowInsets.navigationBars) {
    val c = StoreTheme.colors
    Row(
        modifier.fillMaxWidth().background(Brush.verticalGradient(0f to c.background.copy(alpha = 0f), 0.13f to c.background, 1f to c.background))
            .windowInsetsPadding(insets).padding(top = Space.xs).selectableGroup(),
    ) { for (item in items) NavCell(item, item.id == selected, { onSelect(item.id) }, Modifier.weight(1f)) }
}

/** The same choices at the start side, for windows 600 dp and wider. */
@Composable
fun StoreNavRail(items: List<NavItem>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    // On a phone on its side all five still have to be in sight. (Not measured from inside: the shell asks the rail for its natural size.)
    val low = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480
    Column(modifier.fillMaxHeight().width(92.dp).padding(top = if (low) 0.dp else Space.lg).selectableGroup(), if (low) Arrangement.SpaceEvenly else Arrangement.spacedBy(Space.sm)) {
        for (item in items) NavCell(item, item.id == selected, { onSelect(item.id) }, Modifier.fillMaxWidth(), if (low) 0.dp else Space.sm, rail = true)
    }
}

/** A streak of light lies above the page one is on; in the rail it stands at the edge, since above would be below the neighbour. */
@Composable
private fun NavCell(item: NavItem, on: Boolean, onClick: () -> Unit, modifier: Modifier, air: Dp = Space.sm, rail: Boolean = false) {
    val c = StoreTheme.colors
    val lit by animateFloatAsState(if (on) 1f else 0f, Motion.spec(), label = "tab")
    Column(modifier.selectable(on, role = Role.Tab, onClick = onClick).drawBehind {
        if (!rail || lit == 0f) return@drawBehind
        val x = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) size.width - 5.dp.toPx() else 5.dp.toPx(); val h = 14.dp.toPx() * lit
        drawLine(c.metal, Offset(x, center.y - h), Offset(x, center.y + h), 2.5.dp.toPx(), StrokeCap.Round)
    }.heightIn(min = if (air > 0.dp) 64.dp else 56.dp).padding(horizontal = Space.xxs, vertical = air), Arrangement.spacedBy(Space.xs, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        if (!rail) Box(Modifier.size(26.dp, 2.5.dp).drawBehind { if (lit > 0f) drawLine(c.metal, Offset(center.x - size.width / 2 * lit, center.y), Offset(center.x + size.width / 2 * lit, center.y), size.height, StrokeCap.Round) })
        Icon(item.icon, null, Modifier.size(24.dp), tint = if (on) c.ink else c.inkMuted)
        IconLabels { Text(item.label, style = StoreTheme.type.caption, color = if (on) c.ink else c.inkMuted, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** Five labels share one line. Beyond this text size their words would be cut, and the icons carry them. */
@Composable
fun IconLabels(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.1f)), content = content)
}

// --- Above the page ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoreDialog(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    text: String? = null,
    dismiss: String? = null,
    icon: ImageVector? = null,
    danger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) = Dialog(onDismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
    // Our own margin: what Android gives differs between versions.
    Box(Modifier.padding(Space.lg)) { DialogPanel(title, confirm, onConfirm, onDismiss, text, dismiss, icon, danger, content) }
}

/** The dialog without its window. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogPanel(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    text: String? = null,
    dismiss: String? = null,
    icon: ImageVector? = null,
    danger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val c = StoreTheme.colors
    Column(
        Modifier.widthIn(max = 480.dp).fillMaxWidth().shadow(Elevation.dialog, Shape.large).clip(Shape.large).background(c.raised).semantics { paneTitle = title }
            .padding(start = Space.xl, end = Space.xl, top = Space.xl, bottom = Space.lg),
        Arrangement.spacedBy(Space.md),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(28.dp), tint = if (danger) c.danger else c.accent)
        Text(title, Modifier.semantics { heading() }, style = StoreTheme.type.title, color = c.ink)
        if (text != null) Text(text, style = StoreTheme.type.body, color = c.inkMuted)
        // On a low screen the content gives way, so that the buttons are always there.
        Column(Modifier.weight(1f, fill = false), Arrangement.spacedBy(Space.md), content = content)
        FlowRow(Modifier.fillMaxWidth().padding(top = Space.sm), Arrangement.spacedBy(Space.sm, Alignment.End), Arrangement.spacedBy(Space.sm)) {
            if (dismiss != null) StoreButton(dismiss, onDismiss, style = ButtonStyle.Quiet)
            StoreButton(confirm, onConfirm, style = if (danger) ButtonStyle.Danger else ButtonStyle.Primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = StoreTheme.colors
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = Shape.sheet, containerColor = c.raised, contentColor = c.ink, scrimColor = c.scrim, dragHandle = null) {
        SheetPanel(title, onDismiss, content)
    }
}

/** The sheet without its window. */
@Composable
fun SheetPanel(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = StoreTheme.colors
    Column(Modifier.fillMaxWidth().clip(Shape.sheet).background(c.raised).padding(bottom = Space.lg)) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp).size(36.dp, 4.dp).background(c.edge, Shape.round))
        Row(Modifier.fillMaxWidth().padding(start = Space.lg, end = Space.xs, top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = StoreTheme.type.title, color = c.ink)
            StoreIconButton(StoreIcons.Close, stringResource(R.string.cmp_close), onDismiss, tint = c.inkMuted)
        }
        content()
    }
}

// --- Messages ---

enum class BannerKind { Info, Success, Warning }

/** Stays until solved or dismissed. A warning says what may happen to the music and offers the fix as its action. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Banner(
    title: String,
    modifier: Modifier = Modifier,
    kind: BannerKind = BannerKind.Info,
    text: String? = null,
    icon: ImageVector = when (kind) { BannerKind.Info -> StoreIcons.Info; BannerKind.Success -> StoreIcons.Check; BannerKind.Warning -> StoreIcons.Warning },
    action: String? = null,
    onAction: () -> Unit = {},
    onDismiss: (() -> Unit)? = null,
) {
    val c = StoreTheme.colors
    val warn = kind == BannerKind.Warning
    val ink = if (warn) c.onWarningSoft else c.ink
    Row(
        modifier.fillMaxWidth().clip(Shape.medium).background(if (warn) c.warningSoft else c.surface).semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = Space.lg, end = if (onDismiss != null) Space.xs else Space.lg),
        Arrangement.spacedBy(Space.md),
    ) {
        Icon(icon, null, Modifier.padding(top = 14.dp).size(22.dp), tint = when (kind) { BannerKind.Warning -> c.warning; BannerKind.Success -> c.success; BannerKind.Info -> c.accent })
        Column(Modifier.weight(1f).padding(top = Space.md, bottom = if (action != null) Space.xs else Space.md)) {
            Text(title, style = StoreTheme.type.titleSmall, color = ink)
            if (text != null) Text(text, Modifier.padding(top = Space.xxs), style = StoreTheme.type.bodySmall, color = if (warn) ink else c.inkMuted)
            if (action != null) Box(
                Modifier.heightIn(min = Space.touch).clip(Shape.small).clickable(role = Role.Button, onClick = onAction), Alignment.CenterStart,
            ) { Text(action, style = StoreTheme.type.titleSmall, color = if (warn) c.warning else c.accent) }
        }
        if (onDismiss != null) StoreIconButton(StoreIcons.Close, stringResource(R.string.cmp_close), onDismiss, tint = ink)
    }
}

@Composable
fun StoreSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) =
    SnackbarHost(state, modifier) { Snack(it.visuals.message, action = it.visuals.actionLabel, onAction = it::performAction) }

/** A short confirmation, with "Undo" where something was removed. */
@Composable
fun Snack(message: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val c = StoreTheme.colors
    val plate = if (c.isDark) c.recessed else c.ink; val ink = if (c.isDark) c.ink else c.background
    Row(
        modifier.padding(Space.md).widthIn(max = 560.dp).fillMaxWidth().shadow(Elevation.floating, Shape.medium).clip(Shape.medium).background(plate).heightIn(min = 52.dp).padding(start = Space.lg, end = Space.xs),
        Arrangement.spacedBy(Space.md), Alignment.CenterVertically,
    ) {
        Text(message, Modifier.weight(1f).padding(vertical = Space.md), style = StoreTheme.type.bodySmall, color = ink)
        if (action != null) Box(Modifier.heightIn(min = Space.touch).clip(Shape.small).clickable(role = Role.Button, onClick = onAction).padding(horizontal = Space.md), Alignment.Center) {
            Text(action, style = StoreTheme.type.titleSmall, color = if (c.isDark) c.accent else androidx.compose.ui.graphics.Color(0xFFFFC98C))
        }
    }
}

/** Nothing here yet: says why, and what to do about it. */
@Composable
fun EmptyState(title: String, text: String, cover: CoverKey, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val c = StoreTheme.colors
    val window = com.storescore.app.ui.screens.windowDp().height
    Column(modifier.fillMaxWidth().padding(bottom = Space.md)) {
        com.storescore.app.ui.visual.LightHeader(cover, (window * 0.4f).coerceIn(140.dp, 440.dp))
        Column(Modifier.padding(horizontal = Space.lg).widthIn(max = 560.dp), Arrangement.spacedBy(Space.sm)) {
            Text(title, Modifier.semantics { heading() }, style = StoreTheme.type.headline, color = c.ink)
            Text(text, style = StoreTheme.type.body, color = c.inkMuted)
            if (action != null) StoreButton(action, onAction, Modifier.padding(top = Space.md))
        }
    }
}
