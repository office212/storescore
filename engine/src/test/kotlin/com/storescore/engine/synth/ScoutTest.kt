package com.storescore.engine.synth

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.recipe.EnsembleRenderers
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A browser fetches only what [Scouts] names. Everything else is missing here, and the music has to be the same to the last bit. */
class ScoutTest {
    private val real = SoundPacks.source
    @After fun back() { SoundPacks.source = real }

    @Test fun theNamedBytesAreEnough() {
        var named = 0L; var whole = 0L
        for ((i, id) in listOf("bossa-cafe", "gulf-evening_qanun_in-rast", "string-quartet_clarinet_staccato", "wedding-joy_two-step", "sephardi-piyut_ney_in-rast").withIndex()) {
            SoundPacks.source = real
            val style = Styles.find(id) ?: Styles.all[i * 700]
            val piece = ProceduralComposer.compose(style, PieceRequest(style.id, 7L + i, 150))
            // From the start, and from the middle, where a session goes on.
            for (from in longArrayOf(0L, piece.totalFrames / 2)) same(piece, from, 12.0).let { (n, w) -> named += n; whole += w }
        }
        println("named ${named / 1000} KB of ${whole / 1000} KB")
        assertTrue("only a small part is needed", named < whole / 4)
    }

    /** A long tone turns in a loop. Whoever starts in the middle of one needs its beginning only on the next turn, and it was forgotten. */
    @Test fun alsoWhereMusicStartsInsideALongTone() {
        val style = Styles.find("string-quartet_clarinet_staccato")!!; val piece = ProceduralComposer.compose(style, PieceRequest(style.id, 3830845375384409614L, 100))
        same(piece, piece.totalFrames * 3 / 4, 2.6)
    }

    /** Fails unless what is named for [seconds] from [from] on is enough. Returns how many bytes that are, and of how many. */
    private fun same(piece: Piece, from: Long, seconds: Double): Pair<Long, Long> {
        var named = 0L; var whole = 0L; val frames = (seconds * SAMPLE_RATE).toInt(); SoundPacks.source = real
        val full = FloatArray(2 * frames); EnsembleRenderers(SynthRendererFactory).create(piece, MixerState(), from).render(full, 0, frames)
        val need = HashMap<String, ArrayList<Pair<Int, Int>>>()
        // The scout itself gets the directories and nothing behind them, so reading a recording would be an error.
        SoundPacks.source = PackSource { name -> real.open(name)!!.let { it.order(ByteOrder.LITTLE_ENDIAN).limit(it.getInt(4)); it.slice() } }
        val scout = EnsembleRenderers(Scouts { p, at, n -> need.getOrPut(p) { ArrayList() } += at to n }).create(piece, MixerState(), from)
        scout.render(FloatArray(2 * frames), 0, frames)
        assertTrue("${piece.request.styleId} needs recordings", need.isNotEmpty())

        SoundPacks.source = PackSource { name ->
            val all = real.open(name)!!.order(ByteOrder.LITTLE_ENDIAN); val some = ByteArray(all.capacity())
            fun copy(at: Int, n: Int) { val m = minOf(n, some.size - at); all.position(at); all.get(some, at, m) }
            copy(0, all.getInt(4)); whole += some.size
            for ((at, n) in need[name].orEmpty()) { copy(at, n); named += n }
            ByteBuffer.wrap(some)
        }
        val part = FloatArray(2 * frames); EnsembleRenderers(SynthRendererFactory).create(piece, MixerState(), from).render(part, 0, frames)
        SoundPacks.source = real
        assertArrayEquals("${piece.request.styleId} from $from", full, part, 0f)
        return named to whole
    }
}
