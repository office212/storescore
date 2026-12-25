@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package com.storescore.app.assistant

import com.storescore.app.core.AppGraph
import com.storescore.app.core.ExportState
import com.storescore.app.platform.logError
import com.storescore.app.system.assistants
import com.storescore.app.system.give
import com.storescore.app.system.toolSaid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The page's own tools for a browser that has an AI assistant (WebMCP). Such an assistant sees the page and could press its buttons anyway; this only spares it
 * the searching, so there is no switch. A browser without an assistant never asks.
 */
fun offerTools(graph: AppGraph, scope: CoroutineScope, shut: StateFlow<Boolean>, show: (String) -> Unit) {
    val assistant = Assistant(graph, Dispatchers.Default, show)
    val list = JsonArray(Assistant.TOOLS.map { t -> buildJsonObject { put("name", t.name); put("title", t.title); put("description", t.description); put("inputSchema", t.input); put("reads", t.reads) } })
    assistants(list.toString()) { id, tool, args ->
        scope.launch {
            val said = try {
                val r = assistant.call(tool, Json.parseToJsonElement(args) as? JsonObject ?: JsonObject(emptyMap()))
                if (tool == "save_file") handOver(graph, r) else if (tool in PLAYS && shut.value) JsonObject(r + ("note" to JsonPrimitive("The browser keeps the sound off until the person touches the page once. Tell them to click anywhere on it."))) else r
            } catch (e: Assistant.Refused) { buildJsonObject { put("error", e.message) } }
            catch (e: Throwable) { logError("assistant", e); buildJsonObject { put("error", "StoreScore could not do this.") } }
            toolSaid(id, said.toString())
        }
    }
}

private val PLAYS = setOf("play_music", "control_playback")

/** A file on the page has no address of its own yet: the browser saves it where it saves everything. */
private fun handOver(graph: AppGraph, said: JsonObject): JsonObject {
    val done = graph.exporter.state.value as? ExportState.Done ?: return said
    if ((said["finished"] as? JsonPrimitive)?.booleanOrNull != true) return said
    give(done.files.joinToString("\n") { "${it.name}\t${it.uri}\t${it.mime}" })
    return buildJsonObject { put("finished", true); put("files", JsonArray(done.files.map { JsonPrimitive(it.name) })); put("note", "The browser saves it in the folder for downloads.") }
}
