package com.storescore.engine.synth

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.MixerState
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
        val seconds = 12; var named = 0L; var whole = 0L
        for ((i, id) in listOf("bossa-cafe", "gulf-evening_qanun_in-rast", "string-quartet_clarinet_staccato", "wedding-joy_two-step", "sephardi-piyut_ney_in-rast").withIndex()) {
            SoundPacks.source = real
            val style = Styles.find(id) ?: Styles.all[i * 700]
            val piece = ProceduralComposer.compose(style, PieceRequest(style.id, 7L + i, 150))
            // From the start, and from the middle, where a session goes on.
            for (from in longArrayOf(0L, piece.totalFrames / 2)) {
                val frames = seconds * SAMPLE_RATE
                val full = FloatArray(2 * frames); EnsembleRenderers(SynthRendererFactory).create(piece, MixerState(), from).render(full, 0, frames)
                val need = HashMap<String, ArrayList<Pair<Int, Int>>>()
                // The scout itself gets the directories and nothing behind them, so reading a recording would be an error.
                SoundPacks.source = PackSource { name -> real.open(name)!!.let { it.order(ByteOrder.LITTLE_ENDIAN).limit(it.getInt(4)); it.slice() } }
                val scout = EnsembleRenderers(Scouts { p, at, n -> need.getOrPut(p) { ArrayList() } += at to n }).create(piece, MixerState(), from)
                scout.render(FloatArray(2 * frames), 0, frames)
                assertTrue("${style.id} needs recordings", need.isNotEmpty())

                SoundPacks.source = PackSource { name ->
                    val all = real.open(name)!!.order(ByteOrder.LITTLE_ENDIAN); val some = ByteArray(all.capacity())
                    fun copy(at: Int, n: Int) { val m = minOf(n, some.size - at); all.position(at); all.get(some, at, m) }
                    copy(0, all.getInt(4)); whole += some.size
                    for ((at, n) in need[name].orEmpty()) { copy(at, n); named += n }
                    ByteBuffer.wrap(some)
                }
                val part = FloatArray(2 * frames); EnsembleRenderers(SynthRendererFactory).create(piece, MixerState(), from).render(part, 0, frames)
                SoundPacks.source = real
                assertArrayEquals("${style.id} from $from", full, part, 0f)
            }
        }
        println("named ${named / 1000} KB of ${whole / 1000} KB")
        assertTrue("only a small part is needed", named < whole / 4)
    }
}
