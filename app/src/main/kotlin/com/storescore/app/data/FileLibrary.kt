package com.storescore.app.data

import com.storescore.app.core.Library
import com.storescore.app.core.LibraryData
import com.storescore.app.platform.logError
import com.storescore.engine.session.SessionCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** All user data in one file. Reading happens once, at creation; writing in the background, a moment after each change. */
class FileLibrary(file: File) : Library {
    private val store = SafeFile(file)
    private val writer = Executors.newSingleThreadScheduledExecutor { Thread(it, "library").apply { isDaemon = true } }
    private val scheduled = AtomicBoolean()
    private val state = MutableStateFlow(store.read(::parse) ?: LibraryData())
    /** What the last write put on disk. Only the writer thread touches it. */
    private var saved: LibraryData? = null
    override val data: StateFlow<LibraryData> = state.asStateFlow()

    override fun update(change: (LibraryData) -> LibraryData) {
        state.update(change)
        // Dragging a slider makes many changes; one write takes them all.
        if (scheduled.compareAndSet(false, true)) writer.schedule(::save, 150, TimeUnit.MILLISECONDS)
    }

    private fun save() {
        scheduled.set(false)
        // A full disk must not take the music down. The next change tries again.
        val now = state.value
        // After a flush the delayed write still comes; it has nothing left to do.
        if (now === saved) return
        try { store.write(SessionCodec.encode(LibraryData.serializer(), now)); saved = now } catch (e: Exception) { logError("library not saved", e) }
    }

    /** Waits until everything is on disk. */
    fun flush() { writer.submit(::save).get(5, TimeUnit.SECONDS) }

    companion object {
        internal fun parse(text: String): LibraryData? =
            SessionCodec.decode(LibraryData.serializer(), text) ?: salvage(text)

        /** One unreadable entry must not cost a shop its other playlists and programs: takes field by field, and lists entry by entry. */
        private fun salvage(text: String): LibraryData? {
            val json = SessionCodec.json
            val fields = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull()?.get("data") as? JsonObject ?: return null
            fun readable(o: JsonObject) = runCatching { json.decodeFromJsonElement(LibraryData.serializer(), o) }.isSuccess
            val good = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
            for ((key, value) in fields) {
                if (readable(JsonObject(mapOf(key to value)))) good[key] = value
                else if (value is JsonArray) good[key] = JsonArray(value.filter { readable(JsonObject(mapOf(key to JsonArray(listOf(it))))) })
            }
            return json.decodeFromJsonElement(LibraryData.serializer(), JsonObject(good))
        }
    }
}
