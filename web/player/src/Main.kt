@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package com.storescore.web.player

import com.storescore.app.core.LibraryData
import com.storescore.app.core.Tunes
import com.storescore.app.data.parseLibrary
import com.storescore.engine.compose.notes
import com.storescore.engine.synth.SoundPacks
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import com.storescore.web.js.memory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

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
        is Ask.Tune -> say(Tell.Tune(a.id, Tunes.read(hub.parts.piece(a.piece)).steps.map { if (it.isNaN()) null else it }))
        else -> hub.hear(a)
    }
    fun hear(text: String) {
        val a = Wire.decodeFromString(Ask.serializer(), text)
        if (a !is Ask.Start) { if (open) act(a) else early += a; return }
        packs(a.packs, Wire.encodeToString(MapSerializer(String.serializer(), Int.serializer()), a.sizes))
        loadHeads { ok ->
            if (!ok) { say(Tell.Problem("recordings", true)); return@loadHeads }
            SoundPacks.source = ServerPacks
            library = parseLibrary(a.library) ?: library
            if (a.play) hub.open(a, library)
            open = true; early.forEach(::act); early.clear()
        }
    }
    start(memory(), ::hear, Delivery::arrived, hub::beforeWaiting)
}
