@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
@file:OptIn(InternalComposeUiApi::class)
package com.storescore.app.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireOwner
import androidx.compose.ui.scene.ComposeSceneContext
import androidx.compose.ui.scene.ComposeSceneLayer
import androidx.compose.ui.scene.LocalComposeSceneContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsInfo
import androidx.compose.ui.semantics.SemanticsListener
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.storescore.app.R
import com.storescore.app.ui.screens.str

/**
 * What a screen reader is told of the page, which is a single drawing: reader.mjs lays an unseen copy of plain elements over it. Compose has this too, but
 * until version 1.13 it falls silent once a dialog has closed, and never says whether a switch is on. With a newer Compose this file can go.
 */
private object Reader : SemanticsListener {
    /** The page, and on top of it whatever is open: a dialog, a sheet, a menu. */
    val open = ArrayList<SemanticsOwner>()
    /** For lists that hold only what is on the screen: a button that shows more, and one that goes back. */
    var words = ""

    fun add(o: SemanticsOwner) { open += o; o.listeners += this; com.storescore.app.system.readerSoon() }
    fun remove(o: SemanticsOwner) { open -= o; o.listeners -= this; com.storescore.app.system.readerSoon() }
    override fun onSemanticsChanged(semanticsInfo: SemanticsInfo, previousSemanticsConfiguration: SemanticsConfiguration?) = com.storescore.app.system.readerSoon()

    /** A line for every element, in the order in which it is read out. reader.mjs takes it apart again. */
    fun tell(): String = buildString { append(words).append('\n'); for (o in open.toList()) line(o.rootSemanticsNode, 0) }

    private fun StringBuilder.line(n: SemanticsNode, depth: Int) {
        val c = n.config; if (!n.layoutInfo.isPlaced || SemanticsProperties.HideFromAccessibility in c) return
        val role = c.getOrNull(SemanticsProperties.Role); val range = c.getOrNull(SemanticsProperties.ProgressBarRangeInfo); val written = c.getOrNull(SemanticsProperties.EditableText)?.text
        val on = c.getOrNull(SemanticsProperties.ToggleableState); val chosen = c.getOrNull(SemanticsProperties.Selected) == true; val said = c.getOrNull(SemanticsProperties.StateDescription)
        val kind = when {
            SemanticsProperties.IsDialog in c -> "dialog"
            written != null -> "textbox"
            range != null -> if (SemanticsActions.SetProgress in c) "slider" else "progressbar"
            on != null -> if (role == Role.Checkbox) "checkbox" else "switch"
            role == Role.RadioButton -> "radio"
            SemanticsActions.OnClick in c -> "button"
            SemanticsProperties.Heading in c -> "heading"
            role == Role.Image -> "img"
            else -> ""
        }
        val state = buildString {
            if (SemanticsProperties.Disabled in c) append('d')
            if (on == ToggleableState.On || kind == "radio" && chosen) append('c')
            if (kind == "button" && chosen) append('s')
            if (SemanticsProperties.LiveRegion in c) append('l')
            // The line of a melody runs from left to right in Hebrew too.
            if (kind == "slider" && n.layoutInfo.layoutDirection == LayoutDirection.Ltr) append('>')
            val way = c.getOrNull(SemanticsProperties.VerticalScrollAxisRange) ?: c.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)
            if (way != null && SemanticsActions.ScrollToIndex in c) { if (way.value() < way.maxValue()) append('+'); if (way.value() > 0f) append('-') }
        }
        val value = written ?: range?.let { "${it.current} ${it.range.start} ${it.range.endInclusive} ${said.orEmpty()}" }.orEmpty()
        val name = c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + listOfNotNull(said.takeIf { range == null }, c.getOrNull(SemanticsProperties.Error))
        val deeds = c.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        val at = n.positionInWindow; val s = n.layoutInfo.density.density
        listOf(depth, n.id, kind, state, (at.x / s).toInt(), (at.y / s).toInt(), (n.size.width / s).toInt(), (n.size.height / s).toInt(), value.flat(), name.filter { it.isNotBlank() }.joinToString("\r") { it.flat() }, deeds.joinToString("\r")).joinTo(this, "\t", postfix = "\n")
        for (child in n.children) line(child, depth + 1)
    }
    private fun String.flat() = replace('\n', ' ').replace('\t', ' ')

    /** Somebody has pressed an element of the copy. */
    fun act(id: Int, what: String, x: Double) {
        fun find(n: SemanticsNode): SemanticsNode? = if (n.id == id) n else n.children.firstNotNullOfOrNull(::find)
        val n = open.firstNotNullOfOrNull { find(it.rootSemanticsNode) } ?: return; val c = n.config
        fun scroll(by: Float) { c.getOrNull(SemanticsActions.ScrollBy)?.action?.let { if (SemanticsProperties.VerticalScrollAxisRange in c) it(0f, by * n.size.height) else it(by * n.size.width, 0f) } }
        when (what) {
            "press" -> c.getOrNull(SemanticsActions.OnClick)?.action?.invoke()
            "set" -> c.getOrNull(SemanticsActions.SetProgress)?.action?.invoke(x.toFloat())
            "further" -> scroll(.8f)
            "back" -> scroll(-.8f)
            else -> c.getOrNull(SemanticsActions.CustomActions)?.getOrNull(what.removePrefix("deed").toInt())?.action?.invoke()
        }
    }
}

private data object Heard : ModifierNodeElement<Heard.Node>() {
    class Node : Modifier.Node() {
        private var owner: SemanticsOwner? = null
        override fun onAttach() { owner = requireOwner().semanticsOwner.also(Reader::add) }
        override fun onDetach() { owner?.let(Reader::remove); owner = null }
    }
    override fun create() = Node()
    override fun update(node: Node) = Unit
}

/** Dialogs, sheets and menus are drawings of their own. Each of them reports to the reader as well. */
private class Layers(private val real: ComposeSceneContext) : ComposeSceneContext by real {
    override fun createLayer(density: Density, layoutDirection: LayoutDirection, focusable: Boolean, compositionContext: CompositionContext): ComposeSceneLayer {
        val layer = real.createLayer(density, layoutDirection, focusable, compositionContext)
        return object : ComposeSceneLayer by layer { override fun setContent(content: @Composable () -> Unit) = layer.setContent { Box(Heard); content() } }
    }
}

/** Everything in [content], and whatever opens over it, is told to screen readers. */
@Composable
fun Readable(content: @Composable () -> Unit) {
    val real = LocalComposeSceneContext.current ?: return content()
    CompositionLocalProvider(LocalComposeSceneContext provides remember(real) { Layers(real) }) { Box(Modifier.fillMaxSize().then(Heard)) { content() } }
}

/** The two words that only a reader needs. */
@Composable
fun ReaderWords() { Reader.words = str(R.string.web_further) + "\t" + str(R.string.web_back) }

/** A dialog, a sheet or a menu. It closes itself when somebody presses Escape. */
fun somethingOpen() = Reader.open.size > 1

fun startReader() = com.storescore.app.system.reader(Reader::tell, Reader::act)
