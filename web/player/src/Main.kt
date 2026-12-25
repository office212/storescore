@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package com.storescore.web.player

import com.storescore.app.core.LibraryData
import com.storescore.app.core.Tunes
import com.storescore.app.data.parseLibrary
import com.storescore.engine.compose.notes
import com.storescore.engine.share.Guide
import com.storescore.engine.share.Link
import com.storescore.engine.share.Shared
import com.storescore.engine.share.feed
import com.storescore.engine.synth.SoundPacks
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import com.storescore.web.WireTarget
import com.storescore.web.js.memory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

fun main() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val hub = Hub(scope)
    // Until the directories of the instruments are here, nothing may begin: a piece would play without its recordings.
    var library = LibraryData()
    fun say(t: Tell) = tell(Wire.encodeToString(Tell.serializer(), t))
    var open = false; val early = ArrayList<Ask>()
    fun act(a: Ask) = when (a) {
        is Ask.Export -> export(scope, hub.parts, library, a, ::say)
        is Ask.Notes -> say(Tell.Notes(notes(hub.parts.piece(a.piece))))
        is Ask.Guide -> say(Tell.Guide(Guide(hub.parts.recipes).run { when (a.what) { "find" -> find(a.words); "options" -> options(); else -> about(a.words) } }.toString()))
        is Ask.Make -> {
            val m = Link.read(a.link).shared as? Shared.Music
            if (m == null) say(Tell.Failed(false)) else hub.parts.recipes.feed(m).at(m.index).let { p ->
                export(scope, hub.parts, library, Ask.Export(WireTarget(p.request, null, p.title.get(a.hebrew), null), a.mp3, a.certificate, true, a.hebrew, "", "", 1e15), ::say)
            }
        }
        is Ask.Tune -> say(Tell.Tune(a.id, Tunes.read(hub.parts.piece(a.piece)).steps.map { if (it.isNaN()) null else it }))
        else -> hub.hear(a)
    }
    fun hear(text: String) {
        val a = Wire.decodeFromString(Ask.serializer(), text)
        if (a !is Ask.Start) { if (open) act(a) else early += a; return }
        packs(a.packs)
        loadHeads(a.play) {
            SoundPacks.source = ServerPacks
            library = parseLibrary(a.library) ?: library
            if (a.play) hub.open(a, library)
            open = true; early.forEach(::act); early.clear()
        }
    }
    start(memory(), ::hear, Delivery::arrived, hub::beforeWaiting, { say(Tell.Reach(it)); hub.reach = it }, { say(Tell.Stale) })
}
