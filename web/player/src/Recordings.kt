package com.storescore.web.player

import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.model.ScoreRendererFactory
import com.storescore.engine.play.EngineParts
import com.storescore.engine.synth.PackSource
import com.storescore.engine.synth.Scouts
import com.storescore.engine.synth.SynthRendererFactory
import kotlinx.coroutines.CompletableDeferred
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.Bytes

/** Packs on the server, of which only the pieces that are played get here. */
object ServerPacks : PackSource {
    /** For files: rather none at all than one that lacks an instrument somewhere. */
    var strict = false
    override fun open(name: String): ByteBuffer? {
        val size = size(name); if (size < 0) return null
        return ByteBuffer(object : Bytes {
            override val size get() = size
            override val here = headSize(name)
            override fun read(at: Int, into: ByteArray, offset: Int, length: Int) { if (!readInto(name, at, into, offset, length) && strict) throw IOException("recordings") }
        })
    }
}

/** Something asked of the server. */
class Delivery(private val id: Int) {
    val done = CompletableDeferred<Boolean>()
    val here get() = done.isCompleted
    companion object {
        private var next = 0
        private val open = HashMap<Int, Delivery>()
        fun of(need: List<String>): Delivery? {
            if (need.isEmpty()) return null
            val d = Delivery(next++)
            open[d.id] = d
            if (want(d.id, need.joinToString("|"))) { open.remove(d.id); return null }
            return d
        }
        fun arrived(id: Int, ok: Boolean) { open.remove(id)?.done?.complete(ok) }
        /** Somebody waits for these, so they go before what is only sent for in advance. */
        fun sooner(all: List<Delivery>) { if (all.isNotEmpty()) sooner(all.joinToString("|") { it.id.toString() }) }
    }
}

/**
 * Renders like the engine's own renderers, while a silent twin walks [AHEAD] seconds in front and has the recordings sent. Whoever drives the engine asks
 * [ready] before each step and waits if something is still on its way.
 */
object Fetching : ScoreRendererFactory {
    private const val STEP = 2 * SAMPLE_RATE
    private const val AHEAD = 24L * SAMPLE_RATE
    /** How far the next step of work reaches as a rule. */
    private const val REACH = 1L * SAMPLE_RATE
    /** Little finished music is left. Then only what the very next step needs is waited for, else everything ahead: a piece is left in one long step. */
    var hurry = false

    /** Called between small steps of rendering and of walking ahead. Some steps of the engine take seconds, and the speaker must not wait for them. */
    var between: () -> Unit = {}

    private val scratch = FloatArray(2 * STEP)
    private val need = ArrayList<String>()
    private val scouts = Scouts({ between() }) { pack, at, n -> need += pack; need += at.toString(); need += n.toString() }

    class Source(piece: Piece, mixer: MixerState, start: Long) : AudioSource {
        private val sound by lazy { SynthRendererFactory.create(piece, mixer, start) { between() } }
        private val scout = scouts.create(piece, mixer, start)
        private val total = piece.totalFrames
        private var walked = start
        private var frame = start
        /** Up to which frame each delivery reaches, in order. */
        private val coming = ArrayDeque<Pair<Long, Delivery>>()

        private fun walk(to: Long) {
            while (walked < minOf(to, total)) {
                between(); need.clear(); val n = scout.render(scratch, 0, STEP); if (n == 0) { walked = total; break }
                val from = walked; walked += n
                Delivery.of(need)?.let { coming.addLast(from to it) }
            }
        }
        /** What is missing for the music up to [seconds] from here. */
        fun missing(seconds: Double): List<Delivery> { val to = frame + (seconds * SAMPLE_RATE).toLong(); walk(to); return coming.filter { it.first < to && !it.second.here }.map { it.second } }
        internal fun missing(): Delivery? {
            while (coming.isNotEmpty() && coming.first().second.here) coming.removeFirst()
            return coming.firstOrNull()?.takeIf { it.first < frame + if (hurry) REACH else AHEAD }?.second
        }

        override fun render(out: FloatArray, offset: Int, frames: Int): Int {
            active += this
            walk(frame + AHEAD)
            between()
            val n = sound.render(out, offset, frames); frame += n; return n
        }
    }

    /** Those that made the last step of music. One that nobody plays any more must not hold up the rest. */
    private val active = LinkedHashSet<Source>()
    fun missing(): Delivery? { for (s in active) s.missing()?.let { return it }; return null }
    fun step() = active.clear()

    override fun create(piece: Piece, mixer: MixerState, startFrame: Long): AudioSource = Source(piece, mixer, startFrame).also { made += it }

    private var made = ArrayList<Source>()
    /** The renderers that [make] creates, before they have made a sound. */
    fun <T> watching(make: () -> T): Pair<T, List<Source>> { val before = made; val mine = ArrayList<Source>(); made = mine; try { return make() to mine } finally { made = before; before.clear() } }
}

/** Sends for [seconds] of a piece from [at] on, and if it is going to be [measured], for the places where the engine listens how loud it is. Returns what is not here yet. */
suspend fun EngineParts.order(request: PieceRequest, mixer: MixerState, at: Long, seconds: Double, measured: Boolean = false): List<Delivery> =
    places(request, at, seconds, measured).flatMap { (from, long) -> breath(); missing(request, mixer, from, long) }

/** The same in one step. */
fun EngineParts.missing(request: PieceRequest, mixer: MixerState, at: Long, seconds: Double, measured: Boolean): List<Delivery> =
    places(request, at, seconds, measured).flatMap { (from, long) -> missing(request, mixer, from, long) }

private fun EngineParts.places(request: PieceRequest, at: Long, seconds: Double, measured: Boolean) =
    listOf(at to seconds) + if (measured) excerpts(pieceOrSubstitute(request).second).map { it to EngineParts.EXCERPT_HOPS / 10.0 + 0.1 } else emptyList()

private fun EngineParts.missing(request: PieceRequest, mixer: MixerState, at: Long, seconds: Double): List<Delivery> {
    val piece = pieceOrSubstitute(request).second
    return Fetching.watching { renderers.create(piece, mixer, at.coerceIn(0, piece.totalFrames)) }.second.flatMap { it.missing(seconds) }
}
