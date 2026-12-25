package com.storescore.app.system

import com.storescore.app.BuildConfig
import com.storescore.app.assistant.Assistant
import com.storescore.app.assistant.Assistant.Refused
import com.storescore.engine.share.Guide
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.OutputStream
import java.io.Reader
import java.util.concurrent.Executors

/**
 * The Model Context Protocol, by which AI assistants use other programs: one line of JSON for each message, over standard input and output. It speaks the version
 * of July 2026, in which every message stands for itself, and the earlier ones, which begin with a greeting.
 * [guide] answers what only needs the catalog; [player] passes everything else on to the program that plays.
 */
class Mcp(private val guide: () -> Guide, private val player: (String, JsonObject) -> JsonObject) {

    /** Until the assistant closes its end. */
    fun serve(input: InputStream, output: OutputStream) {
        val lines = BufferedReader(input.reader(Charsets.UTF_8) as Reader)
        // One tool after another; a greeting or a question in between is answered at once.
        val tools = Executors.newSingleThreadExecutor { Thread(it, "tools").apply { isDaemon = true } }
        fun say(o: JsonObject) = synchronized(output) { output.write((o.toString() + "\n").toByteArray()); output.flush() }
        while (true) {
            val line = lines.readLine() ?: break; if (line.isBlank()) continue
            val message = try { Json.parseToJsonElement(line) } catch (_: Exception) { say(error(JsonNull, -32700, "This is no JSON.")); continue }
            // Only the version of March 2025 sends several at once.
            for (m in message as? JsonArray ?: listOf(message)) {
                val call = m as? JsonObject; val method = (call?.get("method") as? JsonPrimitive)?.contentOrNull
                val id = call?.get("id") ?: if (method != null) continue else JsonNull
                if (method == null) { if (call?.containsKey("result") != true && call?.containsKey("error") != true) say(error(id, -32600, "This is no request.")); continue }
                val params = call["params"] as? JsonObject ?: JsonObject(emptyMap())
                if (method == "tools/call") tools.execute { say(try { answer(id, method, params) } catch (e: Throwable) { Log.warn("assistant", e); error(id, -32603, "StoreScore could not do this.") }) }
                else say(answer(id, method, params))
            }
        }
    }

    internal fun answer(id: JsonElement, method: String, params: JsonObject): JsonObject {
        val asked = ((params["_meta"] as? JsonObject)?.get("io.modelcontextprotocol/protocolVersion") as? JsonPrimitive)?.contentOrNull
        if (asked != null && asked !in MODERN && asked !in EARLIER) return error(id, -32022, "Unsupported protocol version", buildJsonObject { putJsonArray("supported") { MODERN.forEach { add(it) } }; put("requested", asked) })
        /** What the newer version wants with every answer; the earlier ones would not know it. */
        fun result(fresh: Boolean = false, content: JsonObjectBuilder.() -> Unit) = buildJsonObject {
            put("jsonrpc", "2.0"); put("id", id)
            putJsonObject("result") {
                content()
                if (asked in MODERN || method == "server/discover") { put("resultType", "complete"); if (fresh) { put("ttlMs", 3_600_000); put("cacheScope", "public") }; putJsonObject("_meta") { put("io.modelcontextprotocol/serverInfo", ME) } }
            }
        }
        return when (method) {
            "initialize" -> result {
                val wanted = (params["protocolVersion"] as? JsonPrimitive)?.contentOrNull
                put("protocolVersion", if (wanted in EARLIER) wanted!! else EARLIER.first()); putJsonObject("capabilities") { putJsonObject("tools") { } }; put("serverInfo", ME); put("instructions", Assistant.INSTRUCTIONS)
            }
            "server/discover" -> result(true) { putJsonArray("supportedVersions") { MODERN.forEach { add(it) } }; putJsonObject("capabilities") { putJsonObject("tools") { } }; put("instructions", Assistant.INSTRUCTIONS) }
            "ping" -> result { }
            "tools/list" -> result(true) { putJsonArray("tools") { TOOLS.forEach { add(it) } } }
            "tools/call" -> {
                val name = (params["name"] as? JsonPrimitive)?.contentOrNull.orEmpty(); val args = params["arguments"] as? JsonObject ?: JsonObject(emptyMap())
                if (Assistant.TOOLS.none { it.name == name }) return error(id, -32602, "There is no tool \"$name\".")
                val said = try { Assistant.known(guide(), name, args) ?: player(name, args) } catch (e: Refused) { null to e.message!! }
                result {
                    if (said is JsonObject) { putJsonArray("content") { add(text(said.toString())) }; put("structuredContent", said); put("isError", false) }
                    else { putJsonArray("content") { add(text((said as Pair<*, *>).second as String)) }; put("isError", true) }
                }
            }
            else -> error(id, -32601, "There is no method \"$method\".")
        }
    }

    private fun text(t: String) = buildJsonObject { put("type", "text"); put("text", t) }
    private fun error(id: JsonElement, code: Int, message: String, data: JsonObject? = null) = buildJsonObject { put("jsonrpc", "2.0"); put("id", id); putJsonObject("error") { put("code", code); put("message", message); if (data != null) put("data", data) } }

    companion object {
        const val FLAG = "--mcp"
        private val MODERN = listOf("2026-07-28")
        private val EARLIER = listOf("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05")
        private val ME = buildJsonObject { put("name", "storescore"); put("title", "StoreScore"); put("version", BuildConfig.VERSION_NAME) }
        private val TOOLS = Assistant.TOOLS.map { t ->
            buildJsonObject {
                put("name", t.name); put("title", t.title); put("description", t.description); put("inputSchema", t.input)
                putJsonObject("annotations") { put("title", t.title); put("readOnlyHint", t.reads); put("destructiveHint", false); put("openWorldHint", false) }
            }
        }
    }
}
