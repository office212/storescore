package com.storescore.engine.synth

import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Piece
import com.storescore.engine.model.ScoreRendererFactory

/** Told which bytes of a pack are about to be read. Answers whether it took note. */
internal fun interface Watch { fun reads(pack: Pack, at: Int, count: Int): Boolean }

/**
 * Renderers that walk through a piece in silence and name the stretches of the recordings it needs. In a browser the recordings lie on a server,
 * and this is how they get here before they are heard. [need] gets the pack, the position in its file and a number of bytes. [between]: see
 * [SynthRendererFactory].
 */
class Scouts(private val between: (() -> Unit)? = null, private val need: (pack: String, at: Int, count: Int) -> Unit) : ScoreRendererFactory {
    override fun create(piece: Piece, mixer: MixerState, startFrame: Long): AudioSource {
        // What sounds before the start is walked through as well, but nobody is going to hear it, except for the moment in which a renderer warms up.
        var open = false
        val walker = SynthRenderer(piece, mixer, maxOf(0, startFrame - (WARM_BLOCKS + 1) * BLOCK), false, { p, at, n -> if (open) need(p.name, p.place(at), n); open }, between)
        open = true
        var frame = startFrame.coerceIn(0, piece.totalFrames)
        return object : AudioSource {
            override fun render(out: FloatArray, offset: Int, frames: Int): Int {
                val n = minOf(frames.toLong(), piece.totalFrames - frame).toInt(); if (n <= 0) return 0
                frame += n; walker.pass(frame); return n
            }
        }
    }
}
