package com.storescore.engine.session

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

abstract class TextSerializer<T>(name: String, private val parse: (String) -> T) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("storescore.$name", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): T = parse(decoder.decodeString())
}

object LocalTimeText : TextSerializer<LocalTime>("LocalTime", LocalTime::parse)
object LocalDateText : TextSerializer<LocalDate>("LocalDate", LocalDate::parse)
object InstantText : TextSerializer<Instant>("Instant", Instant::parse)
object DayOfWeekText : TextSerializer<DayOfWeek>("DayOfWeek", DayOfWeek::valueOf)

/** An item this version cannot read (written by a newer one) is skipped, so it does not take the whole playlist with it. */
object TolerantItems : KSerializer<List<PlayItem>> {
    private val plain = ListSerializer(PlayItem.serializer())
    override val descriptor = plain.descriptor
    override fun serialize(encoder: Encoder, value: List<PlayItem>) = plain.serialize(encoder, value)
    override fun deserialize(decoder: Decoder): List<PlayItem> {
        val json = decoder as? JsonDecoder ?: return plain.deserialize(decoder)
        val array = json.decodeJsonElement() as? JsonArray ?: return emptyList()
        return array.mapNotNull { runCatching { json.json.decodeFromJsonElement(PlayItem.serializer(), it) }.getOrNull() }
    }
}

/**
 * Persistence for everything in this package: `{"schema":1,"data":{...}}`.
 * Decoding ignores unknown fields, fills missing optional ones, and returns null for damaged text instead of throwing.
 */
object SessionCodec {
    const val SCHEMA = 1

    @Serializable
    private data class Envelope(val schema: Int = SCHEMA, val data: JsonElement)

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        // Written out so that changing a default later does not change what a shop has already saved.
        encodeDefaults = true
    }

    fun <T> encode(serializer: KSerializer<T>, value: T): String =
        json.encodeToString(Envelope.serializer(), Envelope(data = json.encodeToJsonElement(serializer, value)))

    fun <T> decode(serializer: KSerializer<T>, text: String): T? = runCatching {
        // Future schemas migrate envelope.data here before decoding. A newer schema than ours is still attempted.
        val envelope = json.decodeFromString(Envelope.serializer(), text)
        json.decodeFromJsonElement(serializer, envelope.data)
    }.getOrNull()
}
