package com.storescore.engine.share

import com.storescore.engine.catalog.Mood
import com.storescore.engine.catalog.MusicTerms
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.InstrumentInfo
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.PlayItem
import com.storescore.engine.synth.SynthBank
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** What an assistant asks before anything is played: which music there is, and what a link holds. It answers in JSON, and changes nothing. */
class Guide(private val recipes: Recipes) {
    private fun of(t: L10n) = buildJsonObject { put("en", t.en); put("he", t.he) }

    /** Styles and instruments for these words, the best first. A few are enough to choose from, and an assistant has to read them all. */
    fun find(words: String, limit: Int = 12): JsonObject = buildJsonObject {
        val missed = ArrayList<String>(); val n = limit.coerceIn(1, 50)
        // As in a link: what fits nothing is left out, not the whole question.
        val best = Link.style(words, missed); val used = words.split(' ', ',').filter { w -> missed.none { it.equals(w, true) } }.joinToString(" ")
        val styles = if (best == null) emptyList() else (listOf(best) + Styles.search(used, limit = n + 1)).distinct().take(n)
        putJsonArray("styles") { styles.forEach { add(style(it)) } }
        putJsonArray("instruments") { words.split(' ', ',').filter { it.length > 1 }.flatMap { Naming.instruments(it).take(4) }.distinct().take(n).forEach { add(instrument(it)) } }
        if (missed.isNotEmpty()) putJsonArray("not_understood") { missed.forEach { add(it) } }
    }

    fun style(s: StyleSpec): JsonObject = buildJsonObject {
        put("id", s.id); put("name", of(s.name)); put("category", Link.idOf(s.category))
        put("bpm", "${s.bpmLow}-${s.bpmHigh}"); put("scale", Link.idOf(s.scale)); put("rhythm", Link.idOf(s.rhythm)); put("energy", (s.energy * 100).toInt() / 100.0)
        putJsonArray("instruments") { s.instruments.values.distinct().forEach { add(it) } }
        putJsonArray("moods") { s.tags.mapNotNull { Mood.of(it) }.distinct().forEach { add(it.title.en.lowercase()) } }
    }

    fun instrument(i: InstrumentInfo): JsonObject = buildJsonObject { put("id", i.id); put("name", of(i.name)); put("category", Link.idOf(i.category)) }

    /** Everything that can stand behind `scale=` and `rhythm=`, the kinds of music, the ready mixes for a day, and the limits. */
    fun options(): JsonObject = buildJsonObject {
        putJsonObject("categories") { for (c in StyleCategory.entries) put(Link.idOf(c), of(c.title)) }
        putJsonObject("scales") { for (s in ScaleId.entries) put(Link.idOf(s), of(MusicTerms.scale(s))) }
        putJsonObject("rhythms") { for (r in RhythmId.entries) put(Link.idOf(r), of(MusicTerms.rhythm(r))) }
        putJsonObject("mixes") { for (p in Presets.all) put(p.id, of(p.name)) }
        putJsonObject("limits") { put("instruments", MusicRecipe.MAX_INSTRUMENTS); put("bpm", "${Link.TEMPO.first}-${Link.TEMPO.last}"); put("energy", "0-1"); put("minutes", "${MIN_PIECE_SEC / 60}-${MAX_PIECE_SEC / 60}") }
    }

    /** What somebody will find who opens this link: for an assistant, which cannot listen, the only way to know. */
    fun about(query: String): JsonObject = buildJsonObject {
        val r = Link.read(query)
        when (val s = r.shared) {
            null -> put("error", "No music in this link. It needs at least a style, for example style=bossa-cafe or style=calm piano.")
            is Shared.Music -> music(s)
            is Shared.Days -> { put("link", Link.address(query)); day(s) }
        }
        if (r.missed.isNotEmpty()) putJsonArray("not_understood") { r.missed.forEach { add(it) } }
    }

    private fun JsonObjectBuilder.music(s: Shared.Music) {
        val feed = recipes.feed(s); val p = feed.at(s.index)
        put("link", Link.PAGE + "?" + Link.of(s))
        put("title", of(p.title)); put("character", of(p.character)); put("style", s.recipe.styleId); put("style_name", of(Styles.get(s.recipe.styleId).name))
        putJsonArray("players") { recipes.players(p.request).forEach { add(instrument(SynthBank.info(it))) } }
        put("bpm", p.bpm); put("scale", Link.idOf(recipes.spec(p.request).scale)); put("rhythm", Link.idOf(recipes.spec(p.request).rhythm)); put("seconds", p.request.durationSec)
        // As text: a program that reads numbers as JavaScript does would lose the last digits.
        put("seed", s.seed.toString()); put("track", s.index + 1)
        putJsonArray("next_pieces") { for (i in 1..3) add(feed.at(s.index + i).title.en) }
    }

    private fun JsonObjectBuilder.day(s: Shared.Days) {
        put("name", s.week.name)
        putJsonObject("days") {
            for ((day, p) in s.week.days) putJsonArray(day.name.lowercase()) {
                for (b in p.blocks) {
                    val item = (b.content as BlockContent.OfItem).item
                    add(buildJsonObject { put("from", b.start.toString()); when (item) { is PlayItem.Preset -> put("mix", item.presetId); is PlayItem.Style -> put("style", item.styleId); else -> Unit } })
                }
                add(buildJsonObject { put("closes", p.closesAt.toString()) })
            }
        }
    }

    companion object {
        /** The query for these wishes, as an assistant hands them over: names as in a link, lists or single values. */
        fun query(wishes: JsonObject): String = wishes.entries.mapNotNull { (k, v) ->
            val text = when (v) { is JsonPrimitive -> v.content.takeIf { it != "null" }; is kotlinx.serialization.json.JsonArray -> v.filterIsInstance<JsonPrimitive>().joinToString(",") { it.content }; else -> null }
            text?.takeIf { it.isNotBlank() }?.let { Link.encode(if (k == "instruments") "with" else k) + "=" + Link.encode(it) }
        }.joinToString("&")
    }
}
