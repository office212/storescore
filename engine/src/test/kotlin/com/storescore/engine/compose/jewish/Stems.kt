package com.storescore.engine.compose.jewish

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.*
import com.storescore.engine.recipe.EnsembleRenderers
import com.storescore.engine.synth.SynthRendererFactory
import com.storescore.engine.tools.mastered
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Every part of a piece on its own, before mastering, for weighing the tune against its band. */
internal object Stems {
    /** outDir seconds style:seed[:ROLE=instrument,...] ... ; "mix" as the third part of a name is the mastered whole. */
    @JvmStatic fun main(a: Array<String>) {
        for (x in a.drop(2)) {
            val f = x.split(':'); var s = Styles.get(f[0])
            if (f.size > 2) s = s.copy(instruments = s.instruments + f[2].split(',').associate { Role.valueOf(it.substringBefore('=')) to it.substringAfter('=') })
            val tag = f[0] + "-" + f[1] + (if (f.size > 2) "-" + s.instruments[Role.LEAD] else "")
            for (r in s.instruments.keys) {
                val p = ProceduralComposer.compose(s, PieceRequest(s.id, f[1].toLong(), a[1].toInt(), MixerState(mapOf(r to PartMix(null, 1f, false, true)))))
                write(EnsembleRenderers(SynthRendererFactory).create(p, p.request.mixer), p.totalFrames, File(a[0], "$tag-$r-${s.instruments[r]}.f32"))
            }
            val p = ProceduralComposer.compose(s, PieceRequest(s.id, f[1].toLong(), a[1].toInt()))
            write(mastered(p), p.totalFrames, File(a[0], "$tag-ALL-mix.f32"))
        }
    }

    private fun write(src: AudioSource, frames: Long, f: File) {
        f.parentFile.mkdirs(); val x = FloatArray(8192); val b = ByteBuffer.allocate(32768).order(ByteOrder.LITTLE_ENDIAN); var done = 0L
        f.outputStream().buffered().use { o -> while (done < frames) { val n = src.render(x, 0, minOf(4096L, frames - done).toInt()); if (n <= 0) break; b.clear(); for (i in 0 until 2 * n) b.putFloat(x[i]); o.write(b.array(), 0, 8 * n); done += n } }
    }
}
