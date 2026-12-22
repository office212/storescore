package com.storescore.engine.session

import com.storescore.engine.model.MAX_CROSSFADE_SEC
import com.storescore.engine.model.MIN_CROSSFADE_SEC
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val DEFAULT_CROSSFADE_SEC = 6

/** Generated tracks last three to six minutes. The one track that has to meet a block boundary may be 1 to 7 minutes. */
const val MIN_TRACK_SEC = 180
const val MAX_TRACK_SEC = 360

const val MAX_ITEM_MINUTES = 24 * 60
const val MAX_ITEM_TRACKS = 500

/** How much music an item contributes. */
@Serializable
sealed interface ItemLimit {
    /** Exactly this much time, from the start of the item's first track to the end of its last one. */
    @Serializable @SerialName("minutes") data class Minutes(val minutes: Int) : ItemLimit
    @Serializable @SerialName("tracks") data class Tracks(val count: Int) : ItemLimit
    @Serializable @SerialName("endless") data object Endless : ItemLimit
}

/**
 * One entry of a playlist. [Generated] items describe a kind of music and yield new tracks;
 * [Fixed] items are one particular piece, always the same.
 */
@Serializable
sealed interface PlayItem {
    val id: String
    val seed: Long
    val mixer: MixerState
    val title: String?

    sealed interface Generated : PlayItem {
        val limit: ItemLimit
        /** Same music, stopping after [limit]. */
        fun limited(limit: ItemLimit): Generated
        fun reseeded(seed: Long, id: String = this.id): Generated
        fun remixed(mixer: MixerState): Generated
    }

    sealed interface Fixed : PlayItem {
        val request: PieceRequest
        // The request already holds these; a second copy could contradict it.
        override val seed: Long get() = request.seed
        override val mixer: MixerState get() = request.mixer
    }

    @Serializable @SerialName("style")
    data class Style(
        override val id: String,
        val styleId: String,
        override val seed: Long,
        override val limit: ItemLimit = ItemLimit.Endless,
        override val mixer: MixerState = MixerState(),
        override val title: String? = null,
    ) : Generated {
        override fun limited(limit: ItemLimit) = copy(limit = limit)
        override fun reseeded(seed: Long, id: String) = copy(seed = seed, id = id)
        override fun remixed(mixer: MixerState) = copy(mixer = mixer)
    }

    @Serializable @SerialName("preset")
    data class Preset(
        override val id: String,
        val presetId: String,
        override val seed: Long,
        override val limit: ItemLimit = ItemLimit.Endless,
        override val mixer: MixerState = MixerState(),
        override val title: String? = null,
    ) : Generated {
        override fun limited(limit: ItemLimit) = copy(limit = limit)
        override fun reseeded(seed: Long, id: String) = copy(seed = seed, id = id)
        override fun remixed(mixer: MixerState) = copy(mixer = mixer)
    }

    /**
     * The proposals of a recipe one after the other, starting with number [from] of the stream [seed].
     * With [trackSec] every track has that length, as the stream shows them; otherwise lengths vary as for styles.
     * [like] is the seed of a proposal that all of them resemble.
     */
    @Serializable @SerialName("recipe")
    data class Recipe(
        override val id: String,
        val recipe: MusicRecipe,
        override val seed: Long,
        override val limit: ItemLimit = ItemLimit.Endless,
        override val mixer: MixerState = MixerState(),
        override val title: String? = null,
        val from: Int = 0,
        val trackSec: Int? = null,
        val like: Long? = null,
    ) : Generated {
        override fun limited(limit: ItemLimit) = copy(limit = limit)
        override fun reseeded(seed: Long, id: String) = copy(seed = seed, id = id, from = 0)
        override fun remixed(mixer: MixerState) = copy(mixer = mixer)
    }

    @Serializable @SerialName("saved")
    data class SavedTrack(override val id: String, override val request: PieceRequest, override val title: String) : Fixed

    @Serializable @SerialName("long")
    data class LongForm(override val id: String, override val request: PieceRequest, override val title: String? = null) : Fixed
}

@Serializable
enum class RepeatRule { OFF, ALL, ONE }

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    @Serializable(TolerantItems::class) val items: List<PlayItem> = emptyList(),
    val crossfadeSec: Int = DEFAULT_CROSSFADE_SEC,
    val shuffle: Boolean = false,
    val repeat: RepeatRule = RepeatRule.OFF,
    val template: Boolean = false,
) {
    /** What the listener will get, overlaps included. */
    fun runtime(): Runtime =
        if (items.isNotEmpty() && repeat != RepeatRule.OFF) Runtime.Endless else singlePass()

    /** One pass through the items, ignoring the repeat rule. */
    fun singlePass(): Runtime = ItemSequence(items, safeFade(crossfadeSec), repeat = false).totalSec
        ?.let { Runtime.Exact(it) } ?: Runtime.Endless
}

sealed interface Runtime {
    data class Exact(val seconds: Long) : Runtime
    data object Endless : Runtime
}

internal fun safeFade(sec: Int) = sec.coerceIn(MIN_CROSSFADE_SEC.toInt(), MAX_CROSSFADE_SEC.toInt())

/** Source of ids and seeds for new objects. The caller supplies the entropy once (for example from SecureRandom), so edits stay pure and testable. */
class Ids(seed: Long) {
    private val rng = Rng(seed)
    fun id(): String = rng.nextLong().toULong().toString(16).padStart(16, '0')
    fun seed(): Long = rng.nextLong()
}
