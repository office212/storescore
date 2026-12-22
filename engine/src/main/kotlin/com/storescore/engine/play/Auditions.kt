package com.storescore.engine.play

import com.storescore.engine.master.MasterConfig
import com.storescore.engine.master.Mastering
import com.storescore.engine.model.*

/** A short, finished piece of audio. */
class Sample internal constructor(val source: AudioSource, val frames: Long)

/** Samples of styles and single instruments. The same id always gives the same sample. */
class Auditions(private val parts: EngineParts, private val bank: InstrumentBank) {

    /** 15 seconds from where the tune comes in; intros have none. */
    fun style(styleId: String): Sample {
        val (_, piece) = parts.pieceOrSubstitute(PieceRequest(styleId, Rng.derive(SEED, styleId), 150))
        val start = interestingSpot(piece)
        return sample(piece, start, frames(SECONDS))
    }

    fun instrument(instrumentId: String): Sample {
        val piece = Phrase(bank.info(instrumentId))
        return sample(piece, 0, piece.totalFrames)
    }

    private fun sample(piece: Piece, start: Long, length: Long): Sample {
        val n = minOf(length, piece.totalFrames - start)
        val mastered = Mastering(parts.renderers.create(piece, MixerState(), start), MasterConfig(startFrame = start, initialLookaheadSec = 1.2))
        // Taken out of the middle of a piece, so both ends are softened.
        return Sample(Edges(mastered, n, frames(if (start == 0L) 0.003 else 0.06), frames(1.2)), n)
    }

    companion object {
        const val SECONDS = 15.0
        private const val SEED = 0x5AA2D1E0L

        internal fun interestingSpot(piece: Piece): Long {
            val last = piece.totalFrames - frames(SECONDS + 5)
            val sections = piece.sections.filter { it.startFrame <= last && !it.label.startsWith("Intro") && !it.label.startsWith("Ending") }
            for (s in sections) {
                val tune = piece.events(s.index).firstOrNull { it.role == Role.LEAD } ?: continue
                // A late entry is prepared by a moment of accompaniment, not by eight bars of it.
                return if (tune.start - s.startFrame > frames(4.0)) minOf(tune.start - frames(2.0), last) else s.startFrame
            }
            // Some calm styles have no tune at all: where they first play with all they have.
            val peak = sections.maxOfOrNull { it.energy } ?: return 0
            return sections.first { it.energy >= 0.8f * peak }.startFrame
        }
    }
}

private class Edges(private val source: AudioSource, private val length: Long, private val fadeIn: Long, private val fadeOut: Long) : AudioSource {
    private var at = 0L
    override fun render(out: FloatArray, offset: Int, frames: Int): Int {
        val n = source.render(out, offset, minOf(frames.toLong(), length - at).toInt())
        for (i in 0 until n) {
            val t = at + i
            val g = minOf(t.toFloat() / fadeIn, (length - t).toFloat() / fadeOut)
            if (g < 1f) { val s = g * g * (3 - 2 * g); out[2 * (offset + i)] *= s; out[2 * (offset + i) + 1] *= s }
        }
        at += n
        return n
    }
}

/** A few bars that show one instrument in its own range and manner of playing. */
internal class Phrase(private val info: InstrumentInfo) : Piece {
    override val request = PieceRequest("phrase", 0, 11)
    override val title = info.name
    override val totalFrames = frames(11.0)
    private val role = when {
        info.kit -> if (info.category == InstrumentCategory.EASTERN_PERCUSSION) Role.PERC else Role.DRUMS
        info.category == InstrumentCategory.BASS -> Role.BASS
        info.category in BEDS -> Role.PAD
        else -> Role.LEAD
    }
    override val parts = listOf(PartSpec(role, info.id, 0f, 0f, if (info.category == InstrumentCategory.BASS) 0.08f else 0.3f))
    override val space = 0.35f
    override val sections = listOf(SectionInfo(0, 0, totalFrames, 0, "A", BPM, 0.6f, 60))

    private val beat = 60.0 / BPM
    private val notes = ArrayList<NoteEvent>()

    override fun events(index: Int): List<NoteEvent> = notes

    private fun hit(at: Double, sound: DrumSound, velocity: Float) {
        notes += NoteEvent(role, frames(at * beat), frames(0.3).toInt(), sound.ordinal.toFloat(), velocity)
    }

    private fun play(at: Double, beats: Double, midi: Float, velocity: Float, how: Articulation = Articulation.NORMAL, from: Float = Float.NaN) {
        val start = frames(at * beat)
        val length = minOf(frames(beats * beat * if (how == Articulation.LEGATO) 1.03 else 0.94), totalFrames - frames(0.6) - start).toInt()
        notes += NoteEvent(role, start, length, midi.coerceIn(info.low.toFloat(), info.high.toFloat()), velocity, how, from)
    }

    init {
        if (info.kit) if (role == Role.PERC) easternGroove() else groove()
        else when {
            role == Role.BASS -> bassLine()
            role == Role.PAD -> chords()
            info.category == InstrumentCategory.EASTERN_STRINGS || info.id in EASTERN_WINDS -> rast()
            info.sustained -> song()
            else -> arpeggios()
        }
        notes.sortBy { it.start }
    }

    /** The highest C-to-C octave start that leaves the phrase [span] semitones, close to the middle of the range. */
    private fun tonic(span: Int, pitchClass: Int = 0): Int {
        val ideal = (info.low + info.high - span) / 2
        var t = ideal - Math.floorMod(ideal - pitchClass, 12)
        if (ideal - t > 6 && t + 12 + span <= info.high) t += 12
        return if (t < info.low) info.low else t
    }

    private fun groove() {
        for (bar in 0 until 3) {
            val b = bar * 4.0
            for (k in 0 until 8) hit(b + k * 0.5, if (bar == 1 && k == 7) DrumSound.HAT_OPEN else DrumSound.HAT_CLOSED, if (k % 2 == 0) 0.55f else 0.38f)
            hit(b, DrumSound.KICK, 0.85f); hit(b + 2.5, DrumSound.KICK, 0.7f)
            hit(b + 1, DrumSound.SNARE, 0.75f); hit(b + 3, DrumSound.SNARE, 0.8f)
        }
        hit(12.0, DrumSound.TOM_HIGH, 0.6f); hit(12.5, DrumSound.TOM_MID, 0.65f); hit(13.0, DrumSound.TOM_LOW, 0.7f)
        hit(14.0, DrumSound.KICK, 0.8f); hit(14.0, DrumSound.CRASH, 0.5f)
    }

    /** Maqsum: dum tek - tek dum - tek -, with ka in the gaps. */
    private fun easternGroove() {
        for (bar in 0 until 3) {
            val b = bar * 4.0
            hit(b, DrumSound.DUM, 0.9f); hit(b + 0.5, DrumSound.TEK, 0.75f); hit(b + 1.5, DrumSound.TEK, 0.8f)
            hit(b + 2, DrumSound.DUM, 0.85f); hit(b + 3, DrumSound.TEK, 0.8f)
            if (bar > 0) for (k in doubleArrayOf(1.0, 1.25, 2.5, 2.75, 3.5, 3.75)) hit(b + k, DrumSound.KA, 0.4f)
        }
        hit(12.0, DrumSound.DUM, 0.9f); hit(12.5, DrumSound.SAK, 0.8f); hit(13.0, DrumSound.ROLL, 0.6f); hit(14.0, DrumSound.DUM, 0.95f)
    }

    private fun bassLine() {
        val t = tonic(19)
        val line = intArrayOf(0, 7, 12, 7, 9, 4, 5, 7, 0, 7, 12, 16, 14, 7)
        for ((i, s) in line.withIndex()) play(i.toDouble(), 1.0, (t + s).toFloat(), if (i % 2 == 0) 0.8f else 0.65f)
        play(14.0, 2.0, t.toFloat(), 0.8f)
    }

    private fun chords() {
        val t = tonic(16)
        for ((i, c) in listOf(intArrayOf(0, 7, 12, 16), intArrayOf(-3, 4, 12, 16), intArrayOf(-7, 5, 9, 12), intArrayOf(0, 7, 12, 16)).withIndex())
            for (s in c) play(i * 3.5, 3.6, (t + s).toFloat(), 0.6f, Articulation.LEGATO)
    }

    private fun arpeggios() {
        val t = tonic(19)
        for ((bar, c) in listOf(intArrayOf(0, 4, 7, 12), intArrayOf(-3, 4, 9, 12), intArrayOf(5, 9, 12, 17)).withIndex()) {
            for (k in 0 until 8) play(bar * 4 + k * 0.5, 1.2, (t + c[intArrayOf(0, 1, 2, 3, 2, 3, 1, 2)[k]]).toFloat(), if (k == 0) 0.8f else 0.58f)
            play(bar * 4 + 2.0, 1.8, (t + c[3] + 4).toFloat(), 0.75f)
        }
        for ((k, s) in intArrayOf(0, 7, 12, 16, 19).withIndex()) play(12 + k * 0.08, 3.0, (t + s).toFloat(), 0.72f)
    }

    private fun song() {
        val t = tonic(14)
        val tune = arrayOf(0.0 to 0, 1.5 to 4, 2.0 to 7, 4.0 to 9, 5.0 to 7, 6.0 to 4, 7.0 to 5, 8.0 to 7, 9.5 to 12, 10.0 to 11, 11.0 to 7, 12.0 to 9, 12.5 to 7, 13.0 to 2, 13.5 to 0)
        for ((i, n) in tune.withIndex()) {
            val until = tune.getOrNull(i + 1)?.first ?: 16.0
            play(n.first, until - n.first, (t + n.second).toFloat(), 0.62f + 0.02f * n.second.coerceAtMost(12), Articulation.LEGATO)
        }
    }

    /** Maqam Rast on C: the third and the seventh lie a quarter tone below major. */
    private fun rast() {
        val t = tonic(14)
        val tune = arrayOf(0.0 to 0f, 1.0 to 2f, 1.5 to 3.5f, 2.5 to 5f, 3.0 to 3.5f, 4.0 to 7f, 5.5 to 9f, 6.0 to 7f, 6.5 to 5f, 7.0 to 3.5f, 8.0 to 7f, 9.0 to 10.5f, 9.5 to 12f, 11.0 to 10f, 11.5 to 9f, 12.0 to 7f, 12.5 to 5f, 13.0 to 3.5f, 13.5 to 2f, 14.0 to 0f)
        for ((i, n) in tune.withIndex()) {
            val until = tune.getOrNull(i + 1)?.first ?: 16.0
            val how = if (i == 5 || i == 12) Articulation.TRILL else if (info.sustained) Articulation.LEGATO else Articulation.NORMAL
            play(n.first, until - n.first, t + n.second, 0.7f, how, if (info.sustained && i % 5 == 2) t + tune[i - 1].second else Float.NaN)
        }
    }

    private companion object {
        const val BPM = 92f
        val BEDS = setOf(InstrumentCategory.SYNTH_PADS, InstrumentCategory.CHOIR)
        val EASTERN_WINDS = setOf(Core.NEY, Core.DUDUK)
    }
}
