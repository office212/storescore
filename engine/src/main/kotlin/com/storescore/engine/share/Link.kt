package com.storescore.engine.share

import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.session.Block
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.Ids
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.SeedCode
import com.storescore.engine.session.WeekProgram
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.math.roundToInt

/** What a link can carry. */
sealed interface Shared {
    /**
     * A stream of music: what [Recipes.feed] makes of [recipe], [seed], [lengthSec] and [like]. Everybody who opens the link hears the same.
     * [index] is the piece that was meant; the others follow it.
     */
    data class Music(val recipe: MusicRecipe, val seed: Long, val lengthSec: Int = Recipes.DEFAULT_LENGTH, val index: Int = 0, val like: Long? = null) : Shared
    /** What plays at which hour, for each day of the week. */
    data class Days(val week: WeekProgram) : Shared
}

/** [missed]: words that mean nothing here. The rest of the link counts all the same. */
class Reading(val shared: Shared?, val missed: List<String>)

/**
 * Music as the query of a web address, for example `style=cairo-cafe&with=oud,ney&minutes=3`. People and their AI assistants write such links by hand, so this
 * forgives a lot: ids or words in English and Hebrew, any case, numbers beyond the limits. Opening a link never plays, saves or replaces anything by itself.
 */
object Link {
    const val PAGE = "https://office212.github.io/storescore/app/"
    /** For the app on a phone. */
    const val SCHEME = "storescore"

    val TEMPO = 40..200
    /** A stream is looked at in order; nobody goes further by hand. */
    private const val FURTHEST = 100_000
    private val DAYS = DayOfWeek.entries.associateBy { it.name.take(3).lowercase() }
    private val KEYS = setOf("style", "with", "scale", "rhythm", "bpm", "energy", "minutes", "seconds", "seed", "track", "like", "day", "name") + DAYS.keys

    /** Whether [query] is meant for us at all. A page gets other things in its address too. */
    fun has(query: String): Boolean = parts(query).any { it.first in KEYS }

    fun read(query: String): Reading {
        val all = parts(query).toMap(); val missed = ArrayList<String>()
        return Reading(if (all.keys.any { it == "day" || it in DAYS }) days(all, missed) else music(all, missed), missed)
    }

    // ---- music ----

    private fun music(all: Map<String, String>, missed: MutableList<String>): Shared.Music? {
        fun number(key: String): Double? = all[key]?.let { t -> t.replace(',', '.').removeSuffix("%").trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: null.also { missed += t } }
        val with = all["with"]?.split(',', ';', '|')?.filter { it.isNotBlank() }?.mapNotNull { w -> instrument(w) ?: null.also { missed += w.trim() } }?.distinct()?.take(MusicRecipe.MAX_INSTRUMENTS).orEmpty()
        val scale = all["scale"]?.let { w -> scale(w) ?: null.also { missed += w } }
        val rhythm = all["rhythm"]?.let { w -> rhythm(w) ?: null.also { missed += w } }
        val style = all["style"]?.let { style(it, missed) }
            // Whoever names only the players means music in which they are at home.
            ?: if (with.isEmpty() && scale == null && rhythm == null) return null else Styles.all.maxBy { s -> 4 * with.count { it in s.instruments.values } + (if (s.scale == scale) 3 else 0) + if (s.rhythm == rhythm) 2 else 0 }
        val energy = number("energy")?.let { (if (it > 1) it / 100 else it).toFloat().coerceIn(0f, 1f) }
        val recipe = MusicRecipe(style.id, with, scale, rhythm, number("bpm")?.roundToInt()?.coerceIn(TEMPO), energy)
        val length = (number("seconds") ?: number("minutes")?.let { it * 60 })?.coerceIn(MIN_PIECE_SEC.toDouble(), MAX_PIECE_SEC.toDouble())?.roundToInt() ?: Recipes.DEFAULT_LENGTH
        return Shared.Music(recipe, all["seed"]?.let(::seed) ?: ownSeed(recipe, length), length, number("track")?.let { it.coerceIn(1.0, FURTHEST.toDouble()).toInt() - 1 } ?: 0, all["like"]?.let(::seed))
    }

    /** The query that [read] turns into [m] again. */
    fun of(m: Shared.Music): String = buildList {
        addAll(words(m.recipe, m.lengthSec).let { if (m.lengthSec == Recipes.DEFAULT_LENGTH) it.dropLast(1) else it })
        if (m.seed != ownSeed(m.recipe, m.lengthSec)) add("seed=${m.seed}")
        if (m.like != null) add("like=${m.like}")
        if (m.index > 0) add("track=${m.index + 1}")
    }.joinToString("&")

    private fun words(r: MusicRecipe, lengthSec: Int): List<String> = listOfNotNull(
        "style=${r.styleId}", r.instruments.takeIf { it.isNotEmpty() }?.let { "with=" + it.joinToString(",") }, r.scale?.let { "scale=${idOf(it)}" }, r.rhythm?.let { "rhythm=${idOf(it)}" },
        r.bpm?.let { "bpm=$it" }, r.energy?.let { "energy=${(it * 100).roundToInt() / 100.0}" }, if (lengthSec % 60 == 0) "minutes=${lengthSec / 60}" else "seconds=$lengthSec",
    )

    /** A link without a seed still means one certain music, for everybody and for ever. */
    private fun ownSeed(r: MusicRecipe, lengthSec: Int) = Rng.derive(0, words(r, lengthSec).joinToString("&"))

    /** Numbers and the music codes of the app as they are; anything else is a name for a seed. */
    private fun seed(text: String): Long = text.trim().let { it.toLongOrNull() ?: SeedCode.parse(it) ?: Rng.derive(1, it.lowercase()) }

    // ---- days ----

    private fun days(all: Map<String, String>, missed: MutableList<String>): Shared.Days? {
        val ids = Ids(all["seed"]?.let(::seed) ?: Rng.derive(2, all.entries.joinToString("&") { "${it.key}=${it.value}" }))
        val name = all["name"]?.trim()?.take(60)?.ifEmpty { null } ?: "StoreScore"
        val usual = all["day"]
        val days = DAYS.entries.mapNotNull { (key, day) -> (all[key] ?: usual)?.let { text -> program(text, name, ids, missed)?.let { day to it } } }.toMap()
        return if (days.isEmpty()) null else Shared.Days(WeekProgram(ids.id(), name, days))
    }

    private val TIME = Regex("""^(\d{1,2})(?:[:.]?(\d{2}))?(?!\d)[\s\-=~]*(.*)$""")
    private val END = setOf("", "close", "closed", "closing", "end", "stop")

    /** `08:00-bossa-cafe,12:00-oud cafe,20:00`: each time with what begins then, and at last the time of closing. */
    private fun program(text: String, name: String, ids: Ids, missed: MutableList<String>): DayProgram? {
        if (text.trim().lowercase() in END) return null
        val blocks = ArrayList<Block>(); var closes: Int? = null; var last = -1
        for (part in text.split(',', ';', '|').map { it.trim() }.filter { it.isNotEmpty() }) {
            val m = TIME.find(part); val hour = m?.groupValues?.get(1)?.toInt() ?: 99; val minute = m?.groupValues?.get(2)?.ifEmpty { "0" }?.toInt() ?: 99
            if (m == null || hour > 24 || minute > 59) { missed += part; continue }
            // A time that is not later than the one before belongs to the night after.
            var at = (hour * 60 + minute) % DAY; if (at <= last) at += DAY
            if (at <= last || blocks.isNotEmpty() && at > blocks[0].minute + DAY) { missed += part; continue }
            val what = m.groupValues[3].trim()
            if (what.lowercase() in END) { closes = at; break }
            val content = content(what, ids, missed) ?: continue
            blocks += Block(ids.id(), LocalTime.of(at / 60 % 24, at % 60), BlockContent.OfItem(content), at >= DAY); last = at
        }
        if (blocks.isEmpty()) return null
        val end = closes ?: minOf(maxOf(last + 60, 22 * 60), blocks[0].minute + DAY)
        return DayProgram(ids.id(), name, blocks, LocalTime.of(end / 60 % 24, end % 60), end >= DAY)
    }

    private fun content(words: String, ids: Ids, missed: MutableList<String>): PlayItem? {
        val id = words.lowercase().replace(' ', '-')
        Presets.find(id)?.let { return PlayItem.Preset(ids.id(), it.id, ids.seed()) }
        return style(words, missed)?.let { PlayItem.Style(ids.id(), it.id, ids.seed()) }
    }

    private val Block.minute get() = start.hour * 60 + start.minute + if (nextDay) DAY else 0
    private const val DAY = 24 * 60

    // ---- names ----

    /** The style with this id, or the best one for as many of these words as possible. */
    fun style(words: String, missed: MutableList<String> = ArrayList()): StyleSpec? {
        val id = words.trim().lowercase(); Styles.find(id)?.let { return it }
        var best: StyleSpec? = null; var used = ""
        for (w in id.split(' ', ',', '-', '_', '+').filter { it.isNotEmpty() && it !in IDLE }) {
            val more = "$used $w".trim(); val hit = Styles.search(more, hebrew = w.any { it in 'א'..'ת' }, limit = 1).firstOrNull()
            if (hit != null) { best = hit; used = more } else missed += w
        }
        return best
    }

    /** Words that say nothing about which music. */
    private val IDLE = "a an the for of in with and to at on some music background song track style vibe מוזיקה מוזיקת מוסיקה רקע של עם את שיר בסגנון".split(' ').toSet()

    fun instrument(words: String): String? = Naming.instrument(words)
    fun scale(words: String) = Naming.scale(words)
    fun rhythm(words: String) = Naming.rhythm(words)
    /** As it stands in a link: `hijaz-kar`. */
    fun idOf(e: Enum<*>): String = e.name.lowercase().replace('_', '-')

    // ---- addresses ----

    private fun parts(query: String): List<Pair<String, String>> = query.substringAfter('?', query).substringBefore('#').split('&').filter { it.isNotEmpty() }
        .map { p -> decode(p.substringBefore('=')).trim().lowercase() to decode(p.substringAfter('=', "")).trim() }

    /** The whole link, however it was written. */
    fun address(query: String): String = PAGE + "?" + parts(query).joinToString("&") { (k, v) -> encode(k) + "=" + encode(v) }

    private const val PLAIN = "-_.~,:;"
    fun encode(text: String): String = buildString {
        for (b in text.encodeToByteArray()) { val c = b.toInt() and 255
            if (c < 128 && (c.toChar().isLetterOrDigit() || c.toChar() in PLAIN)) append(c.toChar()) else if (c == 32) append('+') else append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15]) }
    }

    private fun decode(text: String): String {
        if ('%' !in text && '+' !in text) return text
        val bytes = ArrayList<Byte>(text.length); var i = 0
        while (i < text.length) {
            val hex = if (text[i] == '%') text.substring(i + 1, minOf(i + 3, text.length)).takeIf { it.length == 2 }?.toIntOrNull(16) else null
            if (hex != null) { bytes += hex.toByte(); i += 3; continue }
            // A letter outside the plane of ordinary ones consists of two characters.
            val n = if (text[i].isHighSurrogate() && i + 1 < text.length) 2 else 1
            for (b in (if (text[i] == '+') " " else text.substring(i, i + n)).encodeToByteArray()) bytes += b
            i += n
        }
        return bytes.toByteArray().decodeToString()
    }
}

/** The stream that a link names. */
fun Recipes.feed(m: Shared.Music) = feed(m.recipe, m.seed, m.lengthSec, m.like?.let { com.storescore.engine.model.PieceRequest(m.recipe.styleId, it, m.lengthSec, recipe = m.recipe) })
