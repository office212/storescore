package com.storescore.engine.compose

import com.storescore.engine.model.Piece

/** Everything the composer decided, one line per section and per note. Two builds of the engine compose alike when these texts are equal. */
fun notes(p: Piece): String = buildString {
    append(p.title.en).append(' ').append(p.totalFrames).append('\n')
    for (x in p.parts) append(x).append('\n')
    for (s in p.sections) { append(s).append('\n'); for (e in p.events(s.index)) append("${e.role} ${e.start} ${e.frames} ${e.pitch.toRawBits()} ${e.velocity.toRawBits()} ${e.articulation} ${e.glideFrom.toRawBits()}\n") }
}
