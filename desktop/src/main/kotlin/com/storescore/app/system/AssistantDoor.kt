package com.storescore.app.system

import com.storescore.app.assistant.Assistant.Refused
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import kotlin.concurrent.thread

/**
 * How `StoreScore --mcp`, which an assistant starts, reaches the program that plays. A socket that is a file in the person's own folder: no network, no port, and
 * nobody else on this computer may open it. A second file says where it is and that the person allowed it; without that file the door does not exist.
 */
class AssistantDoor(private val dir: File) {
    private val sign = File(dir, "assistant")
    private var server: ServerSocketChannel? = null

    /** Whether the person has switched it on. Also known while the program is closed. */
    val allowed: Boolean get() = sign.isFile

    @Synchronized fun open(answer: (tool: String, args: JsonObject) -> JsonObject) {
        if (server != null) return
        val place = place(); place.delete()
        val s = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
        try { s.bind(UnixDomainSocketAddress.of(place.path)) } catch (e: IOException) { s.close(); throw e }
        // Only for the person's own account. On Windows the folder sees to that.
        if (Computer.kind != Computer.Kind.WINDOWS) { place.setReadable(false, false); place.setWritable(false, false); place.setExecutable(false, false); place.setReadable(true, true); place.setWritable(true, true) }
        server = s; sign.writeText(place.path)
        thread(isDaemon = true, name = "assistant-door") {
            while (true) {
                val c = try { s.accept() } catch (_: IOException) { break }
                thread(isDaemon = true, name = "assistant") { try { c.use { serve(it, answer) } } catch (e: Exception) { Log.warn("assistant", e) } }
            }
        }
    }

    private fun serve(c: SocketChannel, answer: (String, JsonObject) -> JsonObject) {
        val asked = Json.parseToJsonElement(Channels.newInputStream(c).bufferedReader().readLine() ?: return) as JsonObject
        val said = try { buildJsonObject { put("ok", answer((asked["tool"] as JsonPrimitive).content, asked["args"] as JsonObject)) } }
        catch (e: Refused) { buildJsonObject { put("no", e.message) } } catch (e: Exception) { Log.warn("assistant", e); buildJsonObject { put("no", "StoreScore could not do this.") } }
        Channels.newOutputStream(c).run { write((said.toString() + "\n").toByteArray()); flush() }
    }

    /** [forGood]: the person has switched it off. Else only the program ends, and an assistant may start it again. */
    @Synchronized fun close(forGood: Boolean) {
        server?.close(); server = null; if (allowed) runCatching { File(sign.readText()).delete() }; if (forGood) sign.delete()
    }

    // ---- the other side ----

    /** Asks the program that plays, and starts it if it is closed. */
    fun ask(tool: String, args: JsonObject, start: () -> Boolean): JsonObject {
        if (!allowed) throw Refused(OFF)
        val c = knock() ?: run {
            if (!start()) throw Refused("StoreScore is not open. Ask the person to open it.")
            val until = System.nanoTime() + 40_000_000_000
            var c: SocketChannel? = null
            while (c == null && System.nanoTime() < until) { Thread.sleep(250); if (!allowed) throw Refused(OFF); c = knock() }
            c ?: throw Refused("StoreScore did not open. Ask the person to open it.")
        }
        c.use {
            val line = try {
                Channels.newOutputStream(it).run { write((buildJsonObject { put("tool", tool); put("args", args) }.toString() + "\n").toByteArray()); flush() }
                Channels.newInputStream(it).bufferedReader().readLine()
            } catch (_: IOException) { null }
            // Closed, or switched off, in the middle of the question.
            val said = Json.parseToJsonElement(line ?: throw Refused(if (allowed) "StoreScore was closed." else OFF)) as JsonObject
            return said["ok"] as? JsonObject ?: throw Refused((said["no"] as? JsonPrimitive)?.contentOrNull ?: "StoreScore could not do this.")
        }
    }

    private fun knock(): SocketChannel? = try { SocketChannel.open(UnixDomainSocketAddress.of(sign.readText())) } catch (_: IOException) { null }

    /** The systems allow about a hundred letters for such an address. */
    private fun place(): File = File(dir, "assistant.socket").takeIf { it.path.toByteArray().size < 100 } ?: File(System.getProperty("java.io.tmpdir"), "storescore-${Integer.toHexString(dir.path.hashCode())}.socket")

    companion object { const val OFF = "The person has not allowed this yet. In StoreScore: Settings, AI assistants, switch it on. Searching for music and making links works without it." }
}
