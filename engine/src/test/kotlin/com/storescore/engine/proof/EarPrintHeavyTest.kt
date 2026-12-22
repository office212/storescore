package com.storescore.engine.proof

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.synth.SynthRendererFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import java.util.stream.IntStream
import kotlin.math.sin

/** Finds out what an ear distance means, so the threshold of the catalog proof is measured and not guessed. */
class EarPrintHeavyTest {
    private val frames = 20 * SAMPLE_RATE

    private fun render(id: String, seed: Long): FloatArray {
        val piece = ProceduralComposer.compose(Styles.get(id), PieceRequest(id, seed, 60))
        val pcm = FloatArray(frames * 2)
        val src = SynthRendererFactory.create(piece, piece.request.mixer, 20L * SAMPLE_RATE)
        var done = 0
        while (done < frames) { val n = src.render(pcm, done, minOf(4096, frames - done)); if (n == 0) break; done += n }
        return pcm
    }

    /** Changes that leave the music the same: overall level, a slight tone control tilt, a shift in time, a trace of noise. */
    private fun trivialChanges(x: FloatArray): Map<String, FloatArray> {
        val tilt = FloatArray(x.size)
        var l = 0f; var r = 0f
        for (i in 0 until frames) { l += 0.15f * (x[2 * i] - l); r += 0.15f * (x[2 * i + 1] - r); tilt[2 * i] = x[2 * i] * 0.9f + l * 0.1f; tilt[2 * i + 1] = x[2 * i + 1] * 0.9f + r * 0.1f }
        val shift = 3000 * 2
        return mapOf(
            "level" to FloatArray(x.size) { x[it] * 0.8f },
            "tilt" to tilt,
            "shift" to FloatArray(x.size) { if (it >= shift) x[it - shift] else 0f },
            "tremble" to FloatArray(x.size) { x[it] * (1f + 0.05f * sin(it / 2f / SAMPLE_RATE * 3.1f)) },
        )
    }

    @Test fun thresholdSitsAboveTrivialChanges() {
        val ids = Styles.all.filterIndexed { i, _ -> i % 60 == 0 }.map { it.id }
        val rows = IntStream.range(0, ids.size).parallel().mapToObj { i ->
            val x = render(ids[i], 1); val a = EarPrint.of(x)
            trivialChanges(x).mapValues { a.distance(EarPrint.of(it.value)) } + ("other seed" to a.distance(EarPrint.of(render(ids[i], 2))))
        }.collect(Collectors.toList())
        for (k in rows[0].keys) rows.map { it.getValue(k) }.sorted().let { d -> println("EAR %-10s median %.2f  95%% %.2f  max %.2f".format(k, d[d.size / 2], d[d.size * 95 / 100], d.last())) }
        val worst = rows.flatMap { r -> r.filterKeys { it != "other seed" }.values }.max()
        assertTrue("a trivial change scores $worst, above the threshold ${EarPrint.AUDIBLE}", worst < EarPrint.AUDIBLE)
    }
}
