package com.storescore.app.core

import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Proposal
import com.storescore.engine.model.Rng
import com.storescore.engine.recipe.ProposalFeed
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.recipe.sameMusic
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.SessionSource
import com.storescore.engine.share.Shared
import com.storescore.engine.share.feed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class StudioState(
    /** Null until a recipe was opened. After a restart of the app the last stream is there again. */
    val feed: ProposalFeed? = null,
    val lengthSec: Int = 210,
    /** When a proposal ends, the following ones play on, endlessly. Counts from the next one played. */
    val keepGoing: Boolean = true,
    /** Whether [Studio.back] leads to an earlier stream. */
    val canGoBack: Boolean = false,
    /** The proposal that is shown first: a link may mean one further down. */
    val first: Int = 0,
)

/** The recipe and its stream of proposals. For the main thread; returns at once. Only [play] touches the music that is playing. */
interface Studio {
    val state: StateFlow<StudioState>
    /** Names, ranges and suggestions for the recipe screen. */
    val recipes: Recipes
    /** Goes to this recipe with a fresh stream. */
    fun open(recipe: MusicRecipe)
    /** Goes to the very stream that a link names, with pieces of the length it names. */
    fun open(music: Shared.Music)
    /** One change to the recipe: new proposals at once, the running track goes on. Taking the change back brings the old proposals back. */
    fun change(edit: (MusicRecipe) -> MusicRecipe)
    /** Same recipe, other proposals. */
    fun refresh()
    fun moreLikeThis(p: Proposal)
    fun back()
    fun setLength(seconds: Int)
    fun setKeepGoing(on: Boolean)
    /** Proposal [index] came into view: it and the next ones are made ready, so that a tap or a swipe answers at once. */
    fun look(index: Int)
    fun play(p: Proposal)
}

class RealStudio(
    private val library: Library, private val player: Player, override val recipes: Recipes,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newSeed: () -> Long = { UUID.randomUUID().mostSignificantBits },
) : Studio {
    private val earlier = ArrayDeque<ProposalFeed>()
    private var changedAt = 0L
    private var asked: PieceRequest? = null
    private var askedAt = 0L
    private val states = MutableStateFlow(library.data.value.studio.let { m ->
        StudioState(m.recipe?.let { recipes.feed(it, m.seed, m.lengthSec, m.like) }, m.lengthSec, m.keepGoing)
    })
    override val state: StateFlow<StudioState> = states.asStateFlow()

    override fun open(recipe: MusicRecipe) = show(recipes.feed(recipe, newSeed(), states.value.lengthSec))

    override fun open(music: Shared.Music) {
        val feed = recipes.feed(music); val now = states.value.feed
        states.value = states.value.copy(lengthSec = music.lengthSec)
        // A page that is loaded again opens its link again, and what is there already is no news.
        if (now != null && now.recipe == feed.recipe && now.seed == feed.seed && now.like?.seed == feed.like?.seed) show(now.ofLength(music.lengthSec), false, music.index) else show(feed, first = music.index)
    }

    override fun change(edit: (MusicRecipe) -> MusicRecipe) {
        val feed = states.value.feed ?: return
        val recipe = edit(feed.recipe)
        if (recipe == feed.recipe) return
        // Dragging a slider is one change, not fifty.
        val now = clock(); val same = now - changedAt < 2000
        changedAt = now
        show(recipes.feed(recipe, feed.seed, states.value.lengthSec), remember = !same)
    }

    override fun refresh() { states.value.feed?.let { show(recipes.feed(it.recipe, Rng.derive(it.seed, "refresh"), it.lengthSec, it.like)) } }

    override fun moreLikeThis(p: Proposal) {
        val feed = states.value.feed
        show((feed ?: recipes.feed(p.request.recipe ?: return, p.request.seed, states.value.lengthSec)).moreLikeThis(p))
    }

    override fun back() { earlier.removeLastOrNull()?.let { show(it.ofLength(states.value.lengthSec), remember = false) } }

    override fun setLength(seconds: Int) {
        val sec = seconds.coerceIn(MIN_PIECE_SEC, MAX_PIECE_SEC)
        states.value = states.value.copy(lengthSec = sec)
        states.value.feed?.let { show(it.ofLength(sec), remember = false) } ?: keep()
    }

    override fun setKeepGoing(on: Boolean) { states.value = states.value.copy(keepGoing = on); keep() }

    override fun look(index: Int) {
        val feed = states.value.feed ?: return
        // Just after a tap the player still reports what was there before. What is about to sound needs no preparation any more.
        val sounding = asked?.takeIf { clock() - askedAt < 5000 } ?: player.state.value.now?.request
        player.expect((index..index + 3).map(feed::request).filter { !it.sameMusic(sounding) }.take(3))
    }

    override fun play(p: Proposal) {
        val recipe = p.request.recipe ?: return
        val title = recipes.name(recipe)
        // The card may still be from a stream that has just been replaced.
        val feed = (listOfNotNull(states.value.feed) + earlier.reversed()).firstOrNull { f -> f.request(p.index).let { it.seed == p.request.seed && it.recipe == recipe } }
        val id = "proposal-${p.request.seed}"
        val source = if (feed != null && states.value.keepGoing)
            SessionSource.Endless(PlayItem.Recipe(id, recipe, feed.seed, from = p.index, trackSec = p.request.durationSec, like = feed.like?.seed))
        else SessionSource.OfPlaylist(Playlist(id, p.title.en, listOf(PlayItem.LongForm(id, p.request))))
        player.play(source, title)
        asked = p.request; askedAt = clock()
        // Whoever tapped this one is likely to try the one below it next.
        if (feed != null && feed === states.value.feed) look(p.index)
        library.update { d -> d.copy(recentRecipes = (listOf(recipe) + d.recentRecipes.filter { it != recipe }).take(20)) }
    }

    private fun show(feed: ProposalFeed, remember: Boolean = true, first: Int = 0) {
        val old = states.value.feed
        if (remember && old != null) { earlier.addLast(old); if (earlier.size > 20) earlier.removeFirst() }
        states.value = states.value.copy(feed = feed, canGoBack = earlier.isNotEmpty(), first = first)
        keep()
        look(first)
    }

    private fun keep() {
        val s = states.value
        library.update { it.copy(studio = StudioMemory(s.feed?.recipe, s.feed?.seed ?: 0, s.feed?.like, s.lengthSec, s.keepGoing)) }
    }
}
