package com.storescore.app.system

import com.storescore.app.BuildConfig
import com.storescore.app.platform.Files
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** What other programs have to be told so that they find StoreScore. Nothing is written into their settings: the person does that, with what stands here. */
class Connect(private val program: String? = System.getProperty("jpackage.app-path")) {
    /** Only an installed program has a place to be started from. */
    val possible: Boolean get() = program != null
    val command: String get() = program.orEmpty()

    private fun quoted() = if (Computer.kind == Computer.Kind.WINDOWS) "\"$command\"" else "'" + command.replace("'", "'\\''") + "'"
    val claudeCode: String get() = "claude mcp add --scope user storescore -- ${quoted()} ${Mcp.FLAG}"
    val codex: String get() = "codex mcp add storescore -- ${quoted()} ${Mcp.FLAG}"
    val json: String get() = "{\n  \"mcpServers\": {\n    \"storescore\": { \"command\": ${text(command)}, \"args\": [\"${Mcp.FLAG}\"] }\n  }\n}"

    /** The file that the Claude program installs as an extension. It holds no part of StoreScore, only the way to it. */
    fun writeExtension(folder: File): File {
        folder.mkdirs(); val file = File(folder, "StoreScore.mcpb"); val part = File(folder, "StoreScore.mcpb.part")
        ZipOutputStream(part.outputStream()).use { z ->
            fun put(name: String, data: ByteArray) { z.putNextEntry(ZipEntry(name)); z.write(data); z.closeEntry() }
            fun read(name: String) = Files.open(name).use { it.readBytes() }
            put("manifest.json", read("claude/manifest.json").decodeToString().replace("\"VERSION\"", text(BuildConfig.VERSION_NAME)).toByteArray())
            put("server/index.js", read("claude/index.js").decodeToString().replace("[PROGRAM,", "[" + text(command) + ",").toByteArray())
            put("icon.png", read("icon.png"))
        }
        java.nio.file.Files.move(part.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        return file
    }

    private fun text(t: String) = Json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(t))
}
