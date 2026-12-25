package com.storescore.app.assistant

import com.storescore.app.core.AppGraph
import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.PlayerStatus
import com.storescore.app.core.save
import com.storescore.app.core.saved
import com.storescore.app.ui.screens.playList
import com.storescore.app.ui.screens.playPiece
import com.storescore.app.ui.screens.togglePlay
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.recipe.sameMusic
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.SessionSource
import com.storescore.engine.share.Guide
import com.storescore.engine.share.Link
import com.storescore.engine.share.Shared
import com.storescore.engine.share.feed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.coroutines.CoroutineContext
import kotlin.math.roundToInt

/**
 * What an AI assistant may do with StoreScore: the computer program offers it through the Model Context Protocol, the page to browsers with an assistant.
 * Nothing in this list deletes anything or replaces what the person has made; a program for the day is only shown to them.
 * [show] opens a link's query in the window. [main] is where the screens live, whose stream of proposals shows what plays.
 */
class Assistant(private val graph: AppGraph, private val main: CoroutineContext, private val show: (String) -> Unit) {
    /** Said to the assistant instead of a result. */
    class Refused(message: String) : Exception(message)

    private val guide = Guide(graph.studio.recipes)

    suspend fun call(tool: String, args: JsonObject): JsonObject = known(guide, tool, args) ?: when (tool) {
        "get_state" -> state()
        "list_saved_music" -> saved()
        "play_music" -> play(args)
        "control_playback" -> control(args)
        "save_music" -> save(args)
        "save_file" -> file(args)
        "propose_day_program" -> day(args)
        else -> throw Refused("There is no tool $tool.")
    }

    // ---- what there is ----

    private fun state() = buildJsonObject {
        val s = graph.player.state.value; val d = graph.library.data.value; val now = s.now
        put("status", s.status.name.lowercase())
        if (now != null) putJsonObject("now") {
            put("title", now.title.en); put("title_he", now.title.he); put("style", now.styleId); putJsonArray("players") { now.parts.map { it.second }.distinct().forEach { add(it) } }
            put("position_seconds", now.positionMs / 1000); put("length_seconds", now.durationMs / 1000); link(s.source, now.request)?.let { put("link", it) }
        }
        s.sourceTitle?.let { put("playing_from", it.en) }; s.next?.let { put("next", it.title.en) }
        put("volume_percent", (s.volume * 100).roundToInt()); s.sleepEndsAt?.let { put("sleep_timer_ends", it.toString()) }
        if (s.source?.scheduled == true) put("day_program_runs", true)
        s.nextOpening?.let { put("next_opening", it.toString()) }; put("has_day_program", d.week != null)
        put("saved_pieces", d.pieces.size); put("saved_mixes", d.recipes.size); put("playlists", d.playlists.size)
        when (val e = graph.exporter.state.value) { is ExportState.Idle -> Unit; else -> put("file", files(e)) }
    }

    /** Where this piece stands in the stream that plays, so that others can hear it too. */
    private fun link(source: SessionSource?, piece: PieceRequest): String? {
        val r = (source as? SessionSource.Endless)?.item as? PlayItem.Recipe ?: return null
        val m = Shared.Music(r.recipe, r.seed, r.trackSec ?: Recipes.DEFAULT_LENGTH, 0, r.like); val feed = graph.studio.recipes.feed(m)
        val at = (r.from..r.from + 300).firstOrNull { feed.request(it).sameMusic(piece) } ?: return null
        return Link.PAGE + "?" + Link.of(m.copy(index = at))
    }

    private fun saved() = buildJsonObject {
        val d = graph.library.data.value
        putJsonArray("pieces") { d.pieces.take(MOST).forEach { p -> add(buildJsonObject { put("id", p.id); put("title", p.title); put("style", p.request.styleId); put("seconds", p.request.durationSec); if (p.favorite) put("favorite", true) }) } }
        putJsonArray("mixes") { d.recipes.take(MOST).forEach { r -> add(buildJsonObject { put("id", r.id); put("name", r.name); put("style", r.recipe.styleId); putJsonArray("instruments") { r.recipe.instruments.forEach { add(it) } } }) } }
        putJsonArray("playlists") { d.playlists.take(MOST).forEach { p -> add(buildJsonObject { put("id", p.id); put("name", p.name); put("pieces", p.items.size) }) } }
        d.week?.let { w -> putJsonObject("day_program") { put("name", w.name); putJsonObject("hours") { w.days.forEach { (day, p) -> put(day.name.lowercase(), "${p.blocks.first().start}-${p.closesAt}") } } } }
        if (maxOf(d.pieces.size, d.recipes.size, d.playlists.size) > MOST) put("note", "Only the newest $MOST of each kind.")
    }

    // ---- what plays ----

    private suspend fun play(args: JsonObject): JsonObject {
        val id = args.text("saved"); val before = graph.player.state.value
        when {
            args["day_program"].yes() -> graph.library.data.value.week.let { w -> w ?: throw Refused("There is no day program yet. propose_day_program shows one to the person."); graph.player.play(SessionSource.Week(w), L10n(w.name, w.name)) }
            id != null -> {
                val d = graph.library.data.value
                val piece = d.pieces.firstOrNull { it.id == id }; val list = d.playlists.firstOrNull { it.id == id }; val mix = d.recipes.firstOrNull { it.id == id }
                when {
                    piece != null -> graph.playPiece(piece); list != null -> graph.playList(list)
                    mix != null -> withContext(main) { graph.studio.open(mix.recipe); graph.studio.play(graph.studio.state.value.feed!!.at(0)) }
                    else -> throw Refused("Nothing is saved under this id. list_saved_music has the ids.")
                }
            }
            else -> music(args).let { m -> withContext(main) { graph.studio.open(m); graph.studio.play(graph.studio.state.value.feed!!.at(m.index)) } }
        }
        // What played before is still there for a moment, and it may be the very same.
        if (withTimeoutOrNull(1500) { graph.player.state.first { it.source != before.source } } != null || before.status != PlayerStatus.PLAYING)
            withTimeoutOrNull(PATIENCE) { graph.player.state.first { it.status == PlayerStatus.WAITING || it.status == PlayerStatus.ERROR || it.status == PlayerStatus.PLAYING && it.now != null && it.now.request != before.now?.request } }
        return state()
    }

    private suspend fun control(args: JsonObject): JsonObject {
        val s = graph.player.state.value; val action = args.text("action"); val volume = args.number("volume_percent"); val sleep = args.number("sleep_timer_minutes"); val place = args.number("position_seconds")
        if (action == null && volume == null && sleep == null && place == null) throw Refused("Say what to do: action, volume_percent, position_seconds or sleep_timer_minutes.")
        if (volume != null) { val v = (volume.coerceIn(0.0, 100.0) / 100).toFloat(); graph.player.setVolume(v); withTimeoutOrNull(1500) { graph.player.state.first { it.volume == v } } }
        if (sleep != null) { val m = sleep.roundToInt().coerceIn(0, 24 * 60).takeIf { it > 0 }; val was = s.sleepEndsAt; graph.player.setSleepTimer(m); withTimeoutOrNull(1500) { graph.player.state.first { if (m == null) it.sleepEndsAt == null else it.sleepEndsAt != null && it.sleepEndsAt != was } } }
        if (place != null) s.now?.let { graph.player.seek(it.request, (place * 1000).toLong().coerceIn(0, it.lastMs)) } ?: throw Refused("Nothing plays.")
        val before = s.now?.request
        when (action) {
            null -> Unit
            "play" -> { if (s.status != PlayerStatus.PLAYING && s.status != PlayerStatus.PREPARING) withContext(main) { graph.togglePlay() }; settled { it == PlayerStatus.PLAYING || it == PlayerStatus.WAITING || it == PlayerStatus.ERROR } }
            "pause" -> { graph.player.pause(); settled { it != PlayerStatus.PLAYING && it != PlayerStatus.PREPARING } }
            "next" -> { if (before == null) throw Refused("Nothing plays."); graph.player.next(); withTimeoutOrNull(PATIENCE) { graph.player.state.first { it.now != null && it.now.request != before } } }
            "stop" -> { graph.player.stop(); settled { it == PlayerStatus.IDLE } }
            else -> throw Refused("action is one of play, pause, next, stop.")
        }
        return state()
    }

    /** The answer should tell how it is afterwards, but music that takes long to make must not keep the assistant waiting. */
    private suspend fun settled(enough: (PlayerStatus) -> Boolean) { withTimeoutOrNull(PATIENCE) { graph.player.state.first { enough(it.status) } } }

    // ---- what stays ----

    private fun save(args: JsonObject): JsonObject {
        val (piece, name) = chosen(args); val was = graph.library.data.value.saved(piece)
        // To save again would give it the new name instead of the person's own.
        if (was?.kept == true) return buildJsonObject { put("already_saved", true); put("id", was.id); put("title", was.title) }
        val title = args.text("title")?.take(120) ?: name.get(hebrew())
        graph.library.save(piece, was?.title ?: title)
        return buildJsonObject { put("saved", true); graph.library.data.value.saved(piece)?.let { put("id", it.id); put("title", it.title) } }
    }

    private suspend fun file(args: JsonObject): JsonObject {
        if (graph.exporter.state.value is ExportState.Running) throw Refused("Another file is being made. get_state tells when it is finished.")
        val (piece, name) = chosen(args); val target = ExportTarget.Piece(piece, graph.library.data.value.saved(piece)?.title ?: name.get(hebrew()))
        graph.exporter.export(target, if (args.text("format")?.lowercase() == "wav") ExportFormat.WAV else ExportFormat.MP3, args["certificate"].yes())
        val end = withTimeoutOrNull(40_000) { graph.exporter.state.first { (it as? ExportState.Done)?.target == target || (it as? ExportState.Failed)?.target == target } }
        return files(end ?: graph.exporter.state.value)
    }

    private fun files(e: ExportState) = buildJsonObject {
        when (e) {
            is ExportState.Done -> { put("finished", true); putJsonArray("files") { e.files.forEach { f -> add(buildJsonObject { put("name", f.name); put("address", f.uri) }) } } }
            is ExportState.Running -> { put("finished", false); put("percent", (e.progress * 100).roundToInt()); put("note", "It is still being made. get_state tells when it is finished.") }
            is ExportState.Failed -> put("error", if (e.noSpace) "The disk is full." else "The file could not be made.")
            else -> put("finished", false)
        }
    }

    private fun day(args: JsonObject): JsonObject {
        val query = Guide.query(args); val read = Link.read(query)
        if (read.shared !is Shared.Days) throw Refused("This is no program. Example: day = \"08:00-bossa-cafe,12:00-oud cafe,20:00\"; the last time is the closing hour.")
        show(query)
        return buildJsonObject { put("shown", true); put("note", "StoreScore now shows this program in its window. It is used only when the person agrees there; tell them to look."); put("program", guide.about(query)) }
    }

    // ---- small things ----

    private fun hebrew() = graph.library.data.value.settings.language == LanguageChoice.HEBREW
    private fun music(args: JsonObject): Shared.Music = Link.read(query(args)).shared as? Shared.Music ?: throw Refused("No music in this. Give a style such as bossa-cafe or \"calm piano\", or a link from make_link.")

    /** The piece that the wishes name, or the one that is heard. */
    private fun chosen(args: JsonObject): Pair<PieceRequest, L10n> {
        if (args.keys.any { it !in OWN }) return music(args).let { m -> graph.studio.recipes.feed(m).at(m.index).let { it.request to it.title } }
        val now = graph.player.state.value.now ?: throw Refused("Nothing plays. Say which music is meant, by a link or by its style.")
        val minutes = args.number("minutes")
        return (if (minutes == null) now.request else now.request.copy(durationSec = (minutes * 60).roundToInt().coerceIn(MIN_PIECE_SEC, MAX_PIECE_SEC))) to now.title
    }

    class Tool(val name: String, val title: String, val description: String, val input: JsonObject, /** It changes nothing. */ val reads: Boolean, /** It works without the program: only the catalog is asked. */ val alone: Boolean = false)

    companion object {
        private const val PATIENCE = 8000L
        private const val MOST = 100
        private val OWN = setOf("title", "format", "certificate", "minutes")

        /** What the assistant is told once, about all of it. */
        const val INSTRUCTIONS = "StoreScore composes and plays original instrumental background music on this device. Choose a style with find_music, then play_music, or give the person a link from make_link that opens the same piece in any browser. " +
            "You cannot hear the music: describe what the answers say. Do not start, stop or change music that the person did not ask you to change; a shop may be listening. Nothing here deletes anything. A day program is only shown to the person, who decides."

        /** The part that needs no player, so that it also works while the program is closed. */
        fun known(guide: Guide, tool: String, args: JsonObject): JsonObject? = when (tool) {
            "find_music" -> guide.find(args.text("words") ?: throw Refused("Say what to look for in words, for example: calm oud cafe."), args.number("limit")?.roundToInt() ?: 12)
            "music_options" -> guide.options()
            "make_link" -> guide.about(query(args)).also { a -> (a["error"] as? JsonPrimitive)?.let { throw Refused(it.content) } }
            else -> null
        }

        /** Wishes and a link may come together: the wishes win. */
        private fun query(args: JsonObject): String {
            val link = args.text("link")?.substringAfter('?', args.text("link").orEmpty())?.substringBefore('#').orEmpty()
            val wishes = JsonObject(args.filterKeys { it != "link" && it !in setOf("title", "format", "certificate") })
            val mine = wishes.keys.map { if (it == "instruments") "with" else it }.toSet()
            return (link.split('&').filter { p -> p.isNotEmpty() && p.substringBefore('=').lowercase() !in mine } + Guide.query(wishes)).filter { it.isNotEmpty() }.joinToString("&")
        }

        private fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
        private fun JsonObject.number(key: String) = text(key)?.toDoubleOrNull()?.takeIf { it.isFinite() }
        private fun JsonElement?.yes() = (this as? JsonPrimitive)?.booleanOrNull == true

        private fun schema(vararg p: Pair<String, JsonObject>, required: List<String> = emptyList()) = buildJsonObject {
            put("type", "object"); putJsonObject("properties") { p.forEach { (k, v) -> put(k, v) } }
            if (required.isNotEmpty()) putJsonArray("required") { required.forEach { add(it) } }
            put("additionalProperties", false)
        }
        private fun field(type: String, text: String, more: JsonObject = JsonObject(emptyMap())) = JsonObject(mapOf("type" to JsonPrimitive(type), "description" to JsonPrimitive(text)) + more)
        private fun oneOf(text: String, vararg values: String) = field("string", text, buildJsonObject { put("enum", JsonArray(values.map(::JsonPrimitive))) })
        private fun within(text: String, low: Int, high: Int, type: String = "number") = field(type, text, buildJsonObject { put("minimum", low); put("maximum", high) })

        private val WISHES = arrayOf(
            "link" to field("string", "A StoreScore link or its query, for example from make_link. Other wishes given beside it change it."),
            "style" to field("string", "A style id from find_music, or words in English or Hebrew: \"calm piano\"."),
            "instruments" to field("array", "One to eight players instead of the style's own: ids or names, such as oud, ney, violin.", buildJsonObject { put("items", buildJsonObject { put("type", "string") }); put("maxItems", 8) }),
            "scale" to field("string", "A scale from music_options, such as major, dorian, hijaz. Leave it out unless asked for."),
            "rhythm" to field("string", "A rhythm from music_options, such as bossa, waltz, maqsum, or none for no drums."),
            "bpm" to within("Tempo in beats a minute.", 40, 200),
            "energy" to within("From 0 (calm) to 1 (lively).", 0, 1),
            "minutes" to within("Length of a piece. 3.5 without it.", 1, 240),
            "seed" to field("string", "A number or a word: another one gives other pieces of the same kind."),
            "track" to within("Which piece of the endless list of this music, from 1.", 1, 100_000, "integer"),
        )

        val TOOLS = listOf(
            Tool("find_music", "Find music", "Finds styles and instruments for everyday words in English or Hebrew, such as \"calm oud cafe\". The best come first, with tempo, scale, players and moods.",
                schema("words" to field("string", "What the music should be like, or an instrument."), "limit" to within("How many styles, 12 without it.", 1, 50, "integer"), required = listOf("words")), reads = true, alone = true),
            Tool("music_options", "All options", "All scales, rhythms, kinds of music and ready mixes that can be asked for, and the limits.", schema(), reads = true, alone = true),
            Tool("make_link", "Make a link", "Tells what these wishes give: title, players, tempo, scale, and a link that opens exactly this piece in any browser. Nothing plays.", schema(*WISHES), reads = true, alone = true),
            Tool("get_state", "What plays", "What plays now, the volume, the sleep timer, whether a day program runs, and the last file that was made.", schema(), reads = true),
            Tool("list_saved_music", "Saved music", "The names and ids of the person's saved pieces, mixes and playlists, and the hours of their day program.", schema(), reads = true),
            Tool("play_music", "Play music", "Plays music on this device now, in place of what plays: by wishes or a link, or something saved by its id, or the person's day program. Similar pieces follow by themselves.",
                schema(*WISHES, "saved" to field("string", "The id of a saved piece, mix or playlist from list_saved_music."), "day_program" to field("boolean", "True to start the person's own day program.")), reads = false),
            Tool("control_playback", "Control playback", "Plays on, pauses, goes to the next piece or stops; sets the volume, the place in the piece or the sleep timer.",
                schema("action" to oneOf("What to do.", "play", "pause", "next", "stop"), "volume_percent" to within("StoreScore's own volume.", 0, 100), "position_seconds" to within("The place in the piece that plays.", 0, 14_400), "sleep_timer_minutes" to within("Stop after so many minutes; 0 takes the timer away.", 0, 1440, "integer")), reads = false),
            Tool("save_music", "Save a piece", "Keeps a piece under \"Mine\": the one that plays, or the one that a link or wishes name.", schema(*WISHES, "title" to field("string", "A name for it; its own title without this.")), reads = false),
            Tool("save_file", "Save as a file", "Makes an MP3 or WAV file of a piece in the person's music folder: of the one that plays, or of the one that a link or wishes name. A minute of music takes some seconds; for a long one ask get_state later.",
                schema(*WISHES, "format" to oneOf("mp3 without it.", "mp3", "wav"), "certificate" to field("boolean", "Also write the certificate of origin and licence, in English and Hebrew.")), reads = false),
            Tool("propose_day_program", "Propose a day program", "Shows the person a program for their business in the StoreScore window: which music plays at which hour. It is used only if they agree there.",
                schema("day" to field("string", "Every day: hour and music, the last time is the closing hour. Example: 08:00-bossa-cafe,12:00-oud cafe,17:00-soft-jazz,20:00. Styles, words or ready mixes."),
                    *listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun").map { it to field("string", "This day instead of \"day\", in the same way, or closed.") }.toTypedArray(), "name" to field("string", "A name for the program.")), reads = false),
        )
    }
}
