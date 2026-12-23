package com.storescore.app.data

import com.storescore.app.core.Library
import com.storescore.app.core.LibraryData
import com.storescore.app.system.keep
import com.storescore.app.system.kept
import com.storescore.engine.session.SessionCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** All user data, in the storage of the browser. [changed] hears of every version that is saved. */
class WebLibrary(private val scope: CoroutineScope, private val changed: (String) -> Unit) : Library {
    private val state = MutableStateFlow(kept(NAME)?.let(::parseLibrary) ?: LibraryData())
    override val data: StateFlow<LibraryData> = state
    private var waiting = false
    private var saved = state.value
    val text: String get() = SessionCodec.encode(LibraryData.serializer(), state.value)

    override fun update(change: (LibraryData) -> LibraryData) {
        state.update(change)
        if (waiting) return
        waiting = true
        // Dragging a slider makes many changes; one write takes them all.
        scope.launch { delay(150); waiting = false; save() }
    }

    /** Also when the page is about to be closed. */
    fun save() { val now = state.value; if (now === saved) return; val t = text; changed(t); if (keep(NAME, t)) saved = now }

    private companion object { const val NAME = "library" }
}
