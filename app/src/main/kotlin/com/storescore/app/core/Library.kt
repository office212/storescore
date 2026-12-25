package com.storescore.app.core

import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Proposal
import com.storescore.engine.recipe.sameMusic
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.WeekProgram
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable enum class ThemeChoice { SYSTEM, LIGHT, DARK }
@Serializable enum class LanguageChoice { SYSTEM, ENGLISH, HEBREW }

@Serializable
data class Settings(
    val theme: ThemeChoice = ThemeChoice.DARK,
    val language: LanguageChoice = LanguageChoice.SYSTEM,
    /** BusinessType name, null until onboarding is done. */
    val businessType: String? = null,
    val businessName: String = "",
    /** Start the week program by itself at opening time. */
    val autoStartProgram: Boolean = true,
    /** Without a program: carry on with the last music when the phone is switched on. */
    val startOnBoot: Boolean = false,
    /** Lower the music instead of pausing it when another app speaks. */
    val duck: Boolean = true,
    val crossfadeSec: Int = 6,
    val counterModeBrightness: Float = 0.35f,
    val counterModeAuto: Boolean = false,
    val reliabilityAsked: Boolean = false,
    /** AI assistants on this computer may play and save music here. Only the computer program has them. */
    val assistants: Boolean = false,
)

@Serializable
data class SavedPiece(
    val id: String, val title: String, val request: PieceRequest, val savedAtEpochMs: Long, val longForm: Boolean = false,
    val favorite: Boolean = false,
    /** False when a heart is all that keeps it here. */
    val kept: Boolean = true,
)

/** A recipe the owner gave a name to. */
@Serializable
data class SavedRecipe(val id: String, val name: String, val recipe: MusicRecipe, val savedAtEpochMs: Long)

/** Where the owner was in the stream of proposals. */
@Serializable
data class StudioMemory(val recipe: MusicRecipe? = null, val seed: Long = 0, val like: PieceRequest? = null, val lengthSec: Int = 210, val keepGoing: Boolean = true)

@Serializable
data class LibraryData(
    val version: Int = 1,
    val settings: Settings = Settings(),
    val favoriteStyles: List<String> = emptyList(),
    val favoritePresets: List<String> = emptyList(),
    /** Newest first, at most 30. */
    val recentStyles: List<String> = emptyList(),
    val favoriteInstruments: List<String> = emptyList(),
    val pieces: List<SavedPiece> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val programs: List<DayProgram> = emptyList(),
    val week: WeekProgram? = null,
    /** Newest first. */
    val recipes: List<SavedRecipe> = emptyList(),
    /** Played lately, newest first, at most 20. */
    val recentRecipes: List<MusicRecipe> = emptyList(),
    val studio: StudioMemory = StudioMemory(),
)

/** All user data, one JSON file on the device, written atomically. */
interface Library {
    val data: StateFlow<LibraryData>
    /** [change] must be pure; it may run more than once. */
    fun update(change: (LibraryData) -> LibraryData)
}

/** For "undo": this one is as it was [before] again, at its old place. What was done to the others since then stays. */
fun <T> List<T>.restored(before: List<T>, same: (T) -> Boolean): List<T> {
    val at = before.indexOfFirst(same); val rest = filterNot(same)
    return if (at < 0) rest else rest.take(at) + before[at] + rest.drop(at)
}

fun LibraryData.saved(request: PieceRequest): SavedPiece? = pieces.firstOrNull { it.request.sameMusic(request) }
fun LibraryData.isFavorite(request: PieceRequest): Boolean = saved(request)?.favorite == true

/** For "undo" after saving, removing or deleting this piece: it is as it was [before], except for a heart that was given or taken since. */
fun LibraryData.restored(request: PieceRequest, before: List<SavedPiece>): LibraryData {
    fun same(p: SavedPiece) = p.request.sameMusic(request)
    val now = saved(request); val was = before.firstOrNull(::same)
    val piece = when { was == null -> now?.copy(kept = false); now == null -> was; else -> was.copy(favorite = now.favorite) }?.takeIf { it.kept || it.favorite }
    return copy(pieces = pieces.restored((if (was == null) pieces else before).mapNotNull { if (same(it)) piece else it }, ::same))
}

fun Library.toggleFavorite(p: Proposal, he: Boolean) = toggleFavorite(p.request, p.title.get(he))

/** A second tap takes the heart away, and the piece too unless it was also saved. */
fun Library.toggleFavorite(request: PieceRequest, title: String) {
    val id = UUID.randomUUID().toString(); val now = System.currentTimeMillis()
    update { d ->
        val old = d.saved(request)
        when {
            old == null -> d.copy(pieces = listOf(SavedPiece(id, title, request, now, request.long, favorite = true, kept = false)) + d.pieces)
            old.favorite && !old.kept -> d.copy(pieces = d.pieces - old)
            else -> d.copy(pieces = d.pieces.map { if (it.id == old.id) it.copy(favorite = !it.favorite) else it })
        }
    }
}

fun Library.save(p: Proposal, title: String) = save(p.request, title)

/** Saving again only gives it the new title. */
fun Library.save(request: PieceRequest, title: String) {
    val id = UUID.randomUUID().toString(); val now = System.currentTimeMillis()
    update { d ->
        val old = d.saved(request)
        if (old == null) d.copy(pieces = listOf(SavedPiece(id, title, request, now, request.long)) + d.pieces)
        else d.copy(pieces = d.pieces.map { if (it.id == old.id) it.copy(title = title, kept = true) else it })
    }
}

fun Library.saveRecipe(recipe: MusicRecipe, name: String) {
    val new = SavedRecipe(UUID.randomUUID().toString(), name, recipe, System.currentTimeMillis())
    update { d -> d.copy(recipes = listOf(new) + d.recipes.filter { it.recipe != recipe }) }
}

fun Library.removeRecipe(id: String) = update { d -> d.copy(recipes = d.recipes.filter { it.id != id }) }

private val PieceRequest.long get() = durationSec > 600
