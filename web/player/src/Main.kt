@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package com.storescore.web.player

import com.storescore.engine.compose.notes
import com.storescore.engine.synth.SoundPacks
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

fun main() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val hub = Hub(scope)
    // Until the directories of the instruments are here, nothing may begin: a piece would play without its recordings.
    var open = false; val early = ArrayList<Ask>()
    fun act(a: Ask) = when (a) {
        is Ask.ToFile -> toFile(scope, hub.parts, a)
        is Ask.Notes -> tell(Wire.encodeToString(Tell.serializer(), Tell.Notes(notes(hub.parts.piece(a.piece)))))
        else -> hub.hear(a)
    }
    fun hear(text: String) {
        val a = Wire.decodeFromString(Ask.serializer(), text)
        if (a !is Ask.Start) { if (open) act(a) else early += a; return }
        packs(a.packs, Wire.encodeToString(MapSerializer(String.serializer(), Int.serializer()), a.sizes))
        loadHeads { ok ->
            if (!ok) { tell(Wire.encodeToString(Tell.serializer(), Tell.Problem("recordings", true))); return@loadHeads }
            SoundPacks.source = ServerPacks
            if (a.library != null) hub.open(a)
            open = true; early.forEach(::act); early.clear()
        }
    }
    start(memory(), ::hear, Delivery::arrived, hub::beforeWaiting)
}
