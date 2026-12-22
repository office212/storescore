package com.storescore.engine.compose

import com.storescore.engine.model.*

/**
 * Composes original music from a recipe, a seed and a length. The outline is laid out at once; each section is written on demand from
 * its plan alone, so sections may be asked for in any order, from any thread, and always come out the same.
 */
object ProceduralComposer : Composer {
    /** Music with rules of its own has its own composer, from form to ornament. The first that claims a style writes it. */
    private val traditions: List<Tradition> = listOf(com.storescore.engine.compose.jewish.JewishTradition)

    override fun compose(style: StyleSpec, request: PieceRequest): Piece {
        require(request.durationSec in 1..MAX_PIECE_SEC * 2) { "duration ${request.durationSec}" }
        traditions.firstOrNull { it.plays(style) }?.let { return it.compose(style, request) }
        val outline = Form.plan(style, Rng.derive(request.seed, style.id), request.durationSec)
        return ComposedPiece(request, style, outline)
    }
}

/** The composer of one musical tradition. The same rules hold as for [Piece]: pure, any section on its own, exact length. */
internal interface Tradition {
    fun plays(style: StyleSpec): Boolean
    fun compose(style: StyleSpec, request: PieceRequest): Piece
}

internal class ComposedPiece(override val request: PieceRequest, style: StyleSpec, val outline: Outline) : Piece {
    override val title: L10n = Titles.make(style, outline.seed)
    override val totalFrames: Long = outline.totalFrames
    override val parts: List<PartSpec> = Balance.parts(style)
    override val space: Float = style.space
    override val sections: List<SectionInfo> = outline.sections.map {
        SectionInfo(it.index, it.startFrame, it.endFrame, it.movement, it.label, it.qpm.toFloat(), it.energy, Math.round(it.tonic).toInt())
    }
    override fun events(index: Int): List<NoteEvent> = SectionWriter.write(outline, outline.sections[index])
}
