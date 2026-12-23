package com.storescore.app.data

import com.storescore.app.core.LibraryData
import com.storescore.engine.session.SessionCodec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** What was saved, or null when nothing of it can be read. */
internal fun parseLibrary(text: String): LibraryData? = SessionCodec.decode(LibraryData.serializer(), text) ?: salvage(text)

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
