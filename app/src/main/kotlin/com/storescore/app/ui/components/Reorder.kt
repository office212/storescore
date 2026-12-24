package com.storescore.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.storescore.app.R
import com.storescore.app.ui.theme.Elevation
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Stable
internal class ReorderState(private val list: LazyListState, private val scope: CoroutineScope, private val onMove: (Int, Int) -> Unit) {
    /** List positions of the movable rows; a header or footer around them stays put. */
    var movable: IntRange = 0..Int.MAX_VALUE

    var key by mutableStateOf<Any?>(null); private set
    var offset by mutableFloatStateOf(0f); private set

    /** Where the row was just sent. Several touches can arrive before the list is laid out again; acting on the old layout would swap it back. */
    private var awaiting = -1

    fun start(k: Any) { key = k; offset = 0f; awaiting = -1 }
    fun stop() { key = null; offset = 0f; awaiting = -1 }

    fun drag(dy: Float) {
        offset += dy
        val visible = list.layoutInfo.visibleItemsInfo
        val me = visible.firstOrNull { it.key == key } ?: return
        if (awaiting >= 0) { if (me.index != awaiting) return else awaiting = -1 }
        val top = me.offset + offset; val middle = top + me.size / 2f
        val other = visible.firstOrNull { it.key != key && it.index in movable && if (it.index > me.index) middle > it.offset + it.size / 2f else middle < it.offset + it.size / 2f && it.index < me.index }
        if (other != null) {
            // Keep the row under the finger while the list changes beneath it.
            offset += if (other.index > me.index) -(other.offset + other.size - me.offset - me.size).toFloat() else (me.offset - other.offset).toFloat()
            // Without this the list would keep the first visible row in place by scrolling.
            if (me.index == list.firstVisibleItemIndex || other.index == list.firstVisibleItemIndex) list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            awaiting = other.index
            onMove(me.index - movable.first, other.index - movable.first)
            return
        }
        val info = list.layoutInfo
        val over = (top + me.size - info.viewportEndOffset).coerceAtLeast(0f) + (top - info.viewportStartOffset).coerceAtMost(0f)
        if (over != 0f) scope.launch { offset += list.scrollBy(over.coerceIn(-24f, 24f)) }
    }
}

@Stable
class ReorderScope internal constructor(val dragging: Boolean, private val handle: @Composable (String) -> Unit) {
    /** The grip. Touch drags it; a screen reader offers "Move up" and "Move down" on it. [name] is the row's title. */
    @Composable fun Handle(name: String) = handle(name)
}

/** A list whose rows can be put in another order. [onMove] must apply the change to [items] at once. Keys must be unique and saveable. */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    key: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(),
    onSettled: () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    row: @Composable ReorderScope.(index: Int, item: T) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // The rows keep what they were first given, and by then the page knows more.
    val move by rememberUpdatedState(onMove); val settled by rememberUpdatedState(onSettled)
    val reorder = remember(state) { ReorderState(state, scope) { a, b -> move(a, b) } }
    val first = if (header != null) 1 else 0
    reorder.movable = first until first + items.size
    LazyColumn(modifier, state, contentPadding) {
        if (header != null) item("header") { header() }
        itemsIndexed(items, key = { _, it -> key(it) }) { index, item ->
            val k = key(item); val dragging = reorder.key == k
            Box(placement(dragging, reorder)) {
                val inner = remember(dragging, index, items.size) {
                    ReorderScope(dragging) { name -> Grip(reorder, k, name, { settled() }, { if (index > 0) { move(index, index - 1); settled() } }.takeIf { index > 0 }, { move(index, index + 1); settled() }.takeIf { index < items.lastIndex }) }
                }
                inner.row(index, item)
            }
        }
        if (footer != null) item("footer") { footer() }
    }
}

@Suppress("ModifierFactoryExtensionFunction") // It needs animateItem, which only the item scope has.
private fun LazyItemScope.placement(dragging: Boolean, s: ReorderState): Modifier =
    if (dragging) Modifier.zIndex(1f).graphicsLayer { translationY = s.offset } else Modifier.animateItem()

@Composable
private fun Grip(state: ReorderState, key: Any, name: String, onSettled: () -> Unit, up: (() -> Unit)?, down: (() -> Unit)?) {
    val haptic = LocalHapticFeedback.current
    val label = stringResource(R.string.cmp_reorder, name)
    val upText = stringResource(R.string.cmp_move_up); val downText = stringResource(R.string.cmp_move_down)
    val settled by rememberUpdatedState(onSettled)
    Box(
        Modifier.size(Space.touch).pointerInput(key) {
            detectDragGestures(
                onDragStart = { state.start(key); haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                onDragEnd = { state.stop(); settled() }, onDragCancel = { state.stop(); settled() },
            ) { change, amount -> change.consume(); state.drag(amount.y) }
        }.semantics {
            contentDescription = label; role = Role.Button
            customActions = listOfNotNull(up?.let { CustomAccessibilityAction(upText) { it(); true } }, down?.let { CustomAccessibilityAction(downText) { it(); true } })
        },
        Alignment.Center,
    ) { Icon(StoreIcons.DragHandle, null, Modifier.size(24.dp), tint = StoreTheme.colors.inkMuted) }
}

/** The look of a movable row: it lifts off the list while dragged. */
@Composable
fun ReorderScope.TrackRow(cover: CoverKey, title: String, subtitle: String, modifier: Modifier = Modifier, playing: Boolean = false, trailing: @Composable () -> Unit = {}) {
    val c = StoreTheme.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).shadow(if (dragging) Elevation.floating else Elevation.flat, Shape.medium).clip(Shape.medium)
            .background(if (dragging) c.raised else c.background).padding(start = Space.lg, end = Space.xs, top = Space.sm, bottom = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(cover, Modifier.size(44.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = StoreTheme.type.titleSmall, color = if (playing) c.accent else c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = StoreTheme.type.bodySmall, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) { trailing(); Handle(title) }
    }
}
