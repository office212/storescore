package com.storescore.app

import com.storescore.app.assistant.Assistant
import com.storescore.app.core.PlayerStatus
import com.storescore.app.di.CatalogPresets
import com.storescore.app.di.DesktopGraph
import com.storescore.app.system.AssistantDoor
import com.storescore.app.system.Connect
import com.storescore.app.system.Mcp
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.play.EngineParts
import com.storescore.engine.share.Guide
import com.storescore.engine.synth.SynthRendererFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.ServerSocketChannel
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.ZipFile
import kotlin.concurrent.thread

/** An AI assistant and the whole program, with everything that lies between them except the start of the program itself; that is tried where it is installed. */
class AssistantTest {
    private val guide by lazy { Guide(EngineParts(Styles, ProceduralComposer, SynthRendererFactory, CatalogPresets).recipes) }

    /** The end that Claude or ChatGPT holds. */
    private inner class Client(dir: File) : AutoCloseable {
        private val door = AssistantDoor(dir); private var n = 0
        private val toServer = PipedOutputStream(); private val fromServer = PipedInputStream(1 shl 20)
        private val server = PipedInputStream(toServer).let { i -> val o = PipedOutputStream(fromServer); thread(isDaemon = true) { Mcp({ guide }) { tool, args -> door.ask(tool, args) { false } }.serve(i, o); o.close() } }
        private val lines = fromServer.bufferedReader()
        fun raw(text: String) { toServer.write((text + "\n").toByteArray()); toServer.flush() }
        fun read(): JsonObject = Json.parseToJsonElement(lines.readLine()).jsonObject
        fun ask(method: String, params: String = "{}"): JsonObject { val id = ++n; raw("""{"jsonrpc":"2.0","id":$id,"method":"$method","params":$params}"""); return read().also { assertEquals(id, it.getValue("id").jsonPrimitive.int) } }
        /** What the tool said, or the words with which it refused. */
        fun call(tool: String, args: String = "{}"): Pair<JsonObject?, String> = ask("tools/call", """{"name":"$tool","arguments":$args}""").getValue("result").jsonObject.let { r ->
            val text = r.getValue("content").jsonArray.single().jsonObject.getValue("text").jsonPrimitive.content
            if (r.getValue("isError").jsonPrimitive.boolean) null to text else r.getValue("structuredContent").jsonObject.also { assertEquals(it, Json.parseToJsonElement(text)) } to text
        }
        fun ok(tool: String, args: String = "{}") = call(tool, args).let { (o, text) -> assertTrue(text, o != null); o!! }
        override fun close() { toServer.close(); server.join(5000); assertFalse("it ends with the assistant", server.isAlive) }
    }
    private fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.content
    private fun until(what: String, ok: () -> Boolean) { val end = System.nanoTime() + 60_000_000_000; while (!ok()) { assertTrue(what, System.nanoTime() < end); Thread.sleep(20) } }

    @Test fun `it plays, saves and proposes, but only when the person allows it, and takes nothing away`() {
        val home = Files.createTempDirectory("assistant").toFile(); val dir = File(home, "data"); val shown = CopyOnWriteArrayList<String>()
        val d: DesktopGraph = desk(dir = home); d.start(false); d.openDoor { shown += it }
        Client(dir).use { c ->
            assertEquals("2025-06-18", c.ask("initialize", """{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"t","version":"1"}}""").getValue("result").jsonObject.text("protocolVersion"))
            c.raw("""{"jsonrpc":"2.0","method":"notifications/initialized"}""")
            assertEquals(Assistant.TOOLS.map { it.name }, c.ask("tools/list").getValue("result").jsonObject.getValue("tools").jsonArray.map { it.jsonObject.text("name") })
            // Closed until the person opens it, except for the catalog.
            assertEquals(AssistantDoor.OFF, c.call("get_state").second); assertEquals(AssistantDoor.OFF, c.call("play_music", """{"style":"bossa-cafe"}""").second); assertEquals(PlayerStatus.IDLE, d.graph.player.state.value.status)
            assertTrue(c.ok("find_music", """{"words":"עוד רגוע"}""").getValue("styles").jsonArray.isNotEmpty())
            d.library.update { it.copy(settings = it.settings.copy(assistants = true)) }; until("open") { AssistantDoor(dir).allowed && c.call("get_state").first != null }

            val link = c.ok("make_link", """{"style":"cairo-cafe","instruments":["oud","ney"],"track":2}""").text("link")!!
            val s = c.ok("play_music", """{"link":"$link"}"""); assertEquals("playing", s.text("status")); val now = s.getValue("now").jsonObject; assertEquals(link, now.text("link")); assertEquals("cairo-cafe", now.text("style"))
            assertEquals(1, d.graph.studio.state.value.first)
            assertEquals("40", c.ok("control_playback", """{"volume_percent":40,"action":"pause"}""").text("volume_percent")); assertEquals(PlayerStatus.PAUSED, d.graph.player.state.value.status)
            assertEquals("playing", c.ok("control_playback", """{"action":"play"}""").text("status"))
            assertTrue(c.ok("control_playback", """{"action":"next","sleep_timer_minutes":30}""").run { getValue("now").jsonObject.text("title") != now.text("title") && text("sleep_timer_ends") != null })
            assertTrue(c.call("control_playback", """{"action":"explode"}""").first == null)

            val saved = c.ok("save_music", """{"link":"$link","title":"Courtyard"}"""); assertEquals("Courtyard", saved.text("title"))
            // The person's name for it stays.
            assertEquals("Courtyard", c.ok("save_music", """{"link":"$link","title":"Other"}""").text("title")); assertEquals(1, d.library.data.value.pieces.size)
            assertEquals(saved.text("id"), c.ok("list_saved_music").getValue("pieces").jsonArray.single().jsonObject.text("id"))
            assertEquals("Courtyard", c.ok("play_music", """{"saved":"${saved.text("id")}"}""").text("playing_from")); assertNull(c.call("play_music", """{"saved":"nothing"}""").first)

            val file = c.ok("save_file", """{"style":"corner-piano","minutes":1,"certificate":true}"""); assertEquals("true", file.text("finished"))
            assertEquals(3, file.getValue("files").jsonArray.size); for (f in file.getValue("files").jsonArray) assertTrue(File(java.net.URI(f.jsonObject.text("address")!!)).length() > 10_000)

            c.ok("propose_day_program", """{"day":"08:00-bossa-cafe,20:00","sat":"closed","name":"Shop"}"""); assertEquals(listOf("day=08:00-bossa-cafe,20:00&sat=closed&name=Shop"), shown.toList())
            assertNull("only the person takes it over", d.library.data.value.week); assertNull(c.call("propose_day_program", """{"day":"music"}""").first); assertNull(c.call("play_music", """{"day_program":true}""").first)
            assertEquals("stopped", "idle", c.ok("control_playback", """{"action":"stop"}""").text("status"))

            d.library.update { it.copy(settings = it.settings.copy(assistants = false)) }; until("shut") { c.call("get_state").second == AssistantDoor.OFF }
        }
        d.close()
    }

    @Test fun `switched off in the middle of a question, it says that and no more`() {
        val dir = Files.createTempDirectory("shut").toFile(); val place = File(dir, "s"); val sign = File(dir, "assistant").apply { writeText(place.path) }
        // Somebody is there, but shuts before it was this question's turn.
        val door = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(UnixDomainSocketAddress.of(place.path))
        thread { Thread.sleep(300); sign.delete(); door.close() }
        Client(dir).use { assertEquals(null to AssistantDoor.OFF, it.call("get_state")) }
    }

    @Test fun `it speaks the newest version and survives nonsense`() = Client(Files.createTempDirectory("mcp").toFile()).use { c ->
        val meta = """{"_meta":{"io.modelcontextprotocol/protocolVersion":"2026-07-28","io.modelcontextprotocol/clientInfo":{"name":"t","version":"1"},"io.modelcontextprotocol/clientCapabilities":{}}"""
        val found = c.ask("server/discover", "$meta}").getValue("result").jsonObject
        assertEquals("""["2026-07-28"]""", found.getValue("supportedVersions").toString()); assertEquals("complete", found.text("resultType")); assertEquals("public", found.text("cacheScope")); assertEquals(Assistant.INSTRUCTIONS, found.text("instructions"))
        assertEquals("3600000", c.ask("tools/list", "$meta}").getValue("result").jsonObject.text("ttlMs"))
        assertEquals("complete", c.ask("tools/call", """$meta,"name":"music_options","arguments":{}}""").getValue("result").jsonObject.text("resultType"))
        val old = c.ask("tools/list", meta.replace("2026-07-28", "2031-01-01") + "}").getValue("error").jsonObject; assertEquals("-32022", old.text("code"))
        assertEquals("-32602", c.ask("tools/call", """{"name":"delete_everything"}""").getValue("error").jsonObject.text("code")); assertEquals("-32601", c.ask("resources/list").getValue("error").jsonObject.text("code"))
        for ((bad, code) in listOf("{" to "-32700", "[]7" to "-32700", "{}" to "-32600", "7" to "-32600", "null" to "-32600")) { c.raw(bad); assertEquals(bad, code, c.read().getValue("error").jsonObject.text("code")) }
        c.raw("""{"jsonrpc":"2.0","method":"notifications/cancelled","params":{"requestId":1}}"""); assertTrue(c.ask("ping").getValue("result").jsonObject.isEmpty())
        assertEquals(AssistantDoor.OFF, c.call("get_state").second)
    }

    @Test fun `the tools tell the assistant what they do, and none deletes`() {
        assertEquals(10, Assistant.TOOLS.size)
        for (t in Assistant.TOOLS) { assertTrue(t.name, t.description.length in 40..300 && Regex("[a-z_]{4,40}").matches(t.name)); assertFalse(t.name, Regex("delete|remove|clear|reset").containsMatchIn(t.name)) }
    }

    @Test fun `the extension for Claude knows the way to this program`() {
        val folder = Files.createTempDirectory("extension").toFile(); val c = Connect("C:\\Users\\Dana O'Neil\\StoreScore\\StoreScore.exe"); val f = c.writeExtension(folder)
        assertEquals(listOf("StoreScore.mcpb"), folder.list()!!.toList())
        ZipFile(f).use { z ->
            fun read(n: String) = z.getInputStream(z.getEntry(n)).readBytes().decodeToString()
            val m = Json.parseToJsonElement(read("manifest.json")).jsonObject; assertEquals(BuildConfig.VERSION_NAME, m.text("version")); assertTrue(z.getEntry(m.text("icon")) != null)
            assertTrue(z.getEntry(m.getValue("server").jsonObject.text("entry_point")) != null); assertTrue(""""C:\\Users\\Dana O'Neil\\StoreScore\\StoreScore.exe"""" in read("server/index.js"))
        }
        assertEquals(c.command, Json.parseToJsonElement(c.json).jsonObject.getValue("mcpServers").jsonObject.getValue("storescore").jsonObject.text("command"))
        File(System.getProperty("java.io.tmpdir"), "StoreScore-test.mcpb").let { f.copyTo(it, true) }
    }
}
