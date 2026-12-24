package com.storescore.engine.synth

import com.storescore.engine.model.*
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.roundToInt

object SynthRendererFactory : ScoreRendererFactory {
    override fun create(piece: Piece, mixer: MixerState, startFrame: Long): AudioSource = SynthRenderer(piece, mixer, startFrame, true)

    /** For a player with a single thread: the way to a start in the middle can take a slow device a second, and [between] is called now and then on it. */
    fun create(piece: Piece, mixer: MixerState, startFrame: Long, between: () -> Unit): AudioSource = SynthRenderer(piece, mixer, startFrame, true, between = between)
}

/** Blocks that are really rendered before a start in the middle, so that filters and reverb have settled. */
internal const val WARM_BLOCKS = 64

/**
 * Renders a piece in 64-frame blocks on a fixed grid, so output never depends on how much the caller asks for.
 * Starting in the middle replays the preceding notes with all oscillators merely counted forward, not computed;
 * the state that results is the one a full render would have had.
 */
internal class SynthRenderer(
    private val piece: Piece, mixer: MixerState, startFrame: Long, reverb: Boolean, private val watch: Watch? = null, private val between: (() -> Unit)? = null,
) : AudioSource {
    private val parts = arrayOfNulls<Part>(Role.entries.size)
    private val shift = IntArray(Role.entries.size)
    private val folded = BooleanArray(Role.entries.size)
    private val spec = piece.parts.associateBy { it.role }
    private val verb = if (reverb) Reverb(piece.space) else null
    private val samples = Array(POOL) { SampleVoice() }
    private val tones = Array(POOL) { SustainVoice() }
    private val takes = Array(POOL) { RecVoice(watch) }
    private val voices: Array<Voice> = Array(POOL * 3) { i -> if (i < POOL) samples[i] else if (i < 2 * POOL) tones[i - POOL] else takes[i - 2 * POOL] }
    private val queue = PriorityQueue<Note>(256) { a, b -> if (a.start != b.start) a.start.compareTo(b.start) else a.order.compareTo(b.order) }

    private val busL = FloatArray(BLOCK); private val busR = FloatArray(BLOCK)
    private val sendL = FloatArray(BLOCK); private val sendR = FloatArray(BLOCK)
    private val lowCut = Biquad.highpass(28.0, 0.7071)
    private val z = FloatArray(4)
    private val total = piece.totalFrames
    private var block = 0L
    private var nextSection = 0
    /** Position of the next frame to hand out, and how much of the current block has been taken. */
    private var frame = startFrame.coerceIn(0, piece.totalFrames)
    private var taken = BLOCK

    init {
        for (p in piece.parts) {
            val g = mixer.gain(p.role)
            if (g <= 0f) continue
            between?.invoke() // an instrument that was not played before opens its pack
            val override = mixer.of(p.role).instrumentId?.takeIf { SynthBank.has(it) }
            val own = SynthBank.instrument(p.instrumentId) ?: SynthBank.instrument(fallback(p.role))!!
            val ins = if (override != null) SynthBank.instrument(override)!! else own
            val r = p.role.ordinal
            parts[r] = Part(r, ins, db(p.gainDb.toDouble()).toFloat() * g, p.pan, p.reverb)
            if (ins !== own && !ins.info.kit && !own.info.kit) {
                // Move the whole part by the same octaves first, so its melodic shape survives.
                val a = (own.info.low + own.info.high) / 2.0; val b = (ins.info.low + ins.info.high) / 2.0
                shift[r] = 12 * ((b - a) / 12).roundToInt()
                folded[r] = true
            }
        }
        seek()
    }

    private fun fallback(role: Role) = when (role) {
        Role.DRUMS -> Core.KIT_SOFT_PERC; Role.PERC -> Core.KIT_LATIN; Role.BASS -> Core.UPRIGHT_BASS; Role.PAD -> Core.WARM_PAD; else -> Core.GRAND_PIANO
    }

    private fun seek() {
        val sections = piece.sections
        val target = frame / BLOCK * BLOCK
        if (target == 0L || sections.isEmpty()) return
        // Everything that can still sound here started at most MEMORY earlier, or in the previous section.
        val here = sections.indexOfLast { it.startFrame <= frame }.coerceAtLeast(0)
        var s = maxOf(0, here - 1)
        while (s > 0 && sections[s].startFrame > frame - MEMORY) s--
        nextSection = s
        block = sections[s].startFrame / BLOCK * BLOCK
        val warm = target - WARM_BLOCKS * BLOCK
        // Whoever only wants to know what will be read must not read it.
        while (block < target) { if (between != null && block % (512 * BLOCK) == 0L) between.invoke(); advance(block >= warm && watch == null) }
    }

    override fun render(out: FloatArray, offset: Int, frames: Int): Int {
        val want = minOf(frames.toLong(), total - frame).toInt()
        if (want <= 0) return 0
        var done = 0
        while (done < want) {
            if (taken == BLOCK) {
                advance(true)
                taken = (frame - (block - BLOCK)).toInt()
            }
            val n = minOf(want - done, BLOCK - taken)
            var o = (offset + done) * 2
            for (i in taken until taken + n) { out[o++] = busL[i]; out[o++] = busR[i] }
            // The piece writes its own ending; this only guarantees that the last frames reach zero.
            if (frame + n > total - END_FADE) {
                o = (offset + done) * 2
                for (i in 0 until n) {
                    val t = ((total - frame - i).toFloat() / END_FADE).coerceIn(0f, 1f); val g = t * t * (3 - 2 * t)
                    out[o++] *= g; out[o++] *= g
                }
            }
            taken += n; done += n; frame += n
        }
        return done
    }

    /** Goes on without making a sound, up to frame [to]. */
    internal fun pass(to: Long) { while (block < to && block < total) advance(false) }

    private fun advance(audio: Boolean) {
        val now = block; val until = now + BLOCK
        load(until + LOOKAHEAD)
        while (true) {
            val n = queue.peek() ?: break
            if (n.start >= until) break
            queue.poll()
            begin(n, now)
        }
        var count = 0
        for (v in voices) if (v.active) { if (!v.dying) count++; run(v, now, audio) }
        if (count > MAX_VOICES) for (i in 0 until count - MAX_VOICES) steal(until)
        block = until
        if (!audio) return
        java.util.Arrays.fill(busL, 0f); java.util.Arrays.fill(busR, 0f)
        for (p in parts) p?.mix(now, busL, busR, sendL, sendR)
        if (verb != null) verb.process(now, sendL, sendR, busL, busR)
        else { java.util.Arrays.fill(sendL, 0f); java.util.Arrays.fill(sendR, 0f) }
        lowCut.run(busL, 0, BLOCK, z, 0); lowCut.run(busR, 0, BLOCK, z, 2)
    }

    private fun run(v: Voice, now: Long, audio: Boolean) {
        val late = if (v.start > now) (v.start - now).toInt() else 0
        v.block(now + late, late, BLOCK - late, audio)
    }

    private fun steal(now: Long) {
        var worst: Voice? = null; var least = Float.MAX_VALUE
        for (v in voices) {
            if (!v.active || v.dying) continue
            // The tune and the bass line are what people notice.
            val keep = when (v.part!!.role) { LEAD -> 6f; BASS -> 4f; COUNTER -> 2f; else -> 1f }
            val x = v.loudness(now) * v.part!!.gainSum * keep
            if (x < least) { least = x; worst = v }
        }
        worst?.kill()
    }

    private fun begin(n: Note, now: Long) {
        val p = n.part.patch
        if (p is RecPatch) recorded(n, p, now)
        else if (p is RecKitPatch) {
            val h = p.hits[n.pitch.toInt()]
            // The two cymbals of a hi-hat cannot ring on once they are closed.
            if (n.pitch.toInt() in RecVoice.HATS) for (v in takes) if (v.active && v.part === n.part && v.sound == RecVoice.OPEN_HAT) v.choke()
            free(takes, now)?.hit(n, h, SoundPacks.get(h.pack)!!, Kit.level(n.pitch.toInt()), Kit.place(n.pitch.toInt()))
        } else if (p is SusPatch) {
            if (n.art == Articulation.LEGATO && p.pad == 0.0 && p.sustain > 0.0) {
                var best: SustainVoice? = null; var d = 12.5f
                for (v in tones) if (v.active && !v.dying && v.part === n.part && v.start < n.start - 900 && v.end > n.start - 4400) {
                    val x = abs(v.pitch - n.pitch) + (if (v.end > n.start + 4400) 6f else 0f)
                    if (x < d) { d = x; best = v }
                }
                if (best != null) { best.legato(n); return }
            }
            free(tones, now)?.start(n)
        } else {
            // A string that is plucked again stops its previous vibration.
            if (n.part.patch is StruckPatch) for (v in samples) if (v.active && !v.dying && v.part === n.part && v.pitch == n.pitch) v.kill()
            free(samples, now)?.start(n)
        }
    }

    private fun recorded(n: Note, p: RecPatch, now: Long) {
        val k = SoundPacks.get(p.pack)!!
        if (n.off) {
            for (v in takes) if (v.active && v.note == n.order && v.part === n.part && !v.dying) { free(takes, now)?.letGo(n, k, v); return }
            return
        }
        var tie: RecVoice? = null
        if (p.held && n.art == Articulation.LEGATO) {
            var d = 12.5f
            for (v in takes) if (v.canTie(n)) {
                val x = abs(v.pitch - n.pitch) + (if (v.end > n.start + 4400) 6f else 0f)
                if (x < d) { d = x; tie = v }
            }
        } else if (!p.held) for (v in takes) if (v.active && !v.dying && v.part === n.part && v.pitch == n.pitch) v.kill()
        val v = free(takes, now) ?: return
        val end = v.start(n, p, k, tie, false)
        if (tie != null) { val of = tie.note; for (o in takes) if (o.active && o !== v && o.part === n.part && o.note == of) o.handOver(n, k.legatoMs, p.glideMs != 0f) }
        if (p.double > 0) free(takes, now)?.start(n, p, k, tie, true)
        if (end >= 0) queue += Note(n.part, end, 0, n.pitch, n.velocity, n.art, Float.NaN, n.order, n.seed, n.turn, true)
    }

    private fun <V : Voice> free(pool: Array<V>, now: Long): V? {
        for (v in pool) if (!v.active) return v
        // Only reachable with absurd scores; reuse the quietest.
        return pool.minByOrNull { it.loudness(now) }?.also { it.free() }
    }

    /** Composes the coming section a little before it is needed and turns its events into playable notes. */
    private fun load(until: Long) {
        val sections = piece.sections
        while (nextSection < sections.size && sections[nextSection].startFrame <= until) {
            val index = nextSection++
            // Drum sounds first, then one counter per part for the takes of its notes.
            val turns = IntArray(DrumSound.entries.size + Role.entries.size)
            for ((i, e) in piece.events(index).withIndex()) {
                val part = parts[e.role.ordinal] ?: continue
                if (e.velocity <= 0f || e.frames <= 0) continue
                add(e, part, sections[index], (index.toLong() shl 40) or (i.toLong() shl 8), turns)
            }
        }
    }

    private fun add(e: NoteEvent, part: Part, section: SectionInfo, order: Long, turns: IntArray) {
        val seed = (Rng.derive(0x9E37, order) ushr 33).toInt() and 0x3FFFFFFF
        val r = part.role; val info = part.instrument.info
        val drumPart = SynthBank.instrument(spec.getValue(e.role).instrumentId)?.info?.kit ?: (e.role == Role.DRUMS || e.role == Role.PERC)
        if (info.kit) {
            val sound = if (drumPart) Math.floorMod(e.pitch.toInt(), DrumSound.entries.size) else strokeFor(e.pitch, section.rootMidi)
            val turn = turns[sound]++ + section.index * 3
            queue += Note(part, e.start, e.frames, sound.toFloat(), e.velocity, if (e.articulation == Articulation.ACCENT) Articulation.ACCENT else Articulation.NORMAL, Float.NaN, order, seed, turn)
            return
        }
        var pitch = e.pitch; var from = e.glideFrom; var frames = e.frames; var vel = e.velocity
        if (drumPart) {
            val sound = DrumSound.entries[Math.floorMod(e.pitch.toInt(), DrumSound.entries.size)]
            pitch = noteFor(sound, section.rootMidi) ?: return
            from = Float.NaN; frames = maxOf(frames, 5000); vel *= 0.8f
        }
        if (folded[r] || drumPart) {
            val before = pitch
            pitch += shift[r]
            while (pitch > info.high) pitch -= 12
            while (pitch < info.low) pitch += 12
            from += pitch - before
        }
        pitch = pitch.coerceIn(12f, 118f)
        val p = part.patch
        val turn = turns[DrumSound.entries.size + r]++ + section.index * 7
        // Plucked and struck instruments repeat the stroke, unless a real tremolo was recorded.
        val strokesHz = when (p) {
            is StruckPatch -> p.tremoloHz
            is RecPatch -> { val k = SoundPacks.get(p.pack)!!; if (p.held || (e.articulation == Articulation.TREMOLO && "tremolo" in k.arts)) 0.0 else (if (p.tremoloHz > 0) p.tremoloHz else k.tremoloHz).toDouble() }
            else -> 0.0
        }
        if (strokesHz > 0 && (e.articulation == Articulation.TREMOLO || e.articulation == Articulation.TRILL) && frames > 9000) strokes(e, part, strokesHz, pitch, from, frames, vel, order, seed)
        else queue += Note(part, e.start, frames, pitch, vel, e.articulation, from, order, seed, turn)
    }

    /** Plucked and struck instruments hold a long note by repeating it; a trill alternates with the upper note. */
    private fun strokes(e: NoteEvent, part: Part, hz: Double, pitch: Float, from: Float, frames: Int, vel: Float, order: Long, seed: Int) {
        val rng = Rng(seed.toLong())
        val trill = e.articulation == Articulation.TRILL
        val upper = if (!from.isNaN() && abs(from - pitch) in 0.4f..3.1f) from else pitch + 2f
        val gap = SR / (if (trill) 8.5 else hz)
        val n = (frames / gap).toInt().coerceIn(2, 250)
        var at = 0.0
        for (i in 0 until n) {
            val x = i.toFloat() / n
            val v = vel * (if (i == 0) 0.95f else 0.62f + 0.22f * (if (x < 0.5f) x else 1 - x) + 0.05f * rng.gaussian() + (if (i % 2 == 0) 0.05f else 0f))
            val hi = trill && i % 2 == 1
            // Two alternating strokes a hair apart in pitch, so the restrike rule does not choke the ring.
            val q = (if (hi) upper else pitch) + (if (!trill && i % 2 == 1) 0.012f else 0f)
            queue += Note(part, e.start + at.toLong(), (gap * 1.15).toInt(), q, v.coerceIn(0.05f, 1f), if (hi) Articulation.LEGATO else Articulation.NORMAL, if (i == 0 && !trill) from else Float.NaN, order + i, (seed + i * 101) and 0x3FFFFFFF, i)
            at += gap * (1 + 0.035 * rng.gaussian())
            if (at > frames) break
        }
    }

    /** A melody sent to a drum kit becomes a rhythm that keeps its contour: low, middle, high strokes. */
    private fun strokeFor(pitch: Float, root: Int): Int {
        val d = Math.floorMod((pitch - root).roundToInt(), 12)
        return (if (pitch < 48 || d == 0) DrumSound.DUM else if (d < 6) DrumSound.KA else DrumSound.TEK).ordinal
    }

    /** A drum pattern sent to a pitched instrument becomes a quiet ostinato on the root, fifth and octave. */
    private fun noteFor(s: DrumSound, root: Int): Float? {
        val low = 36f + Math.floorMod(root, 12)
        return when (s) {
            DrumSound.KICK, DrumSound.KICK_SOFT, DrumSound.DUM, DrumSound.CAJON_BASS, DrumSound.DAF_DUM, DrumSound.BENDIR_DUM, DrumSound.DAVUL_DUM, DrumSound.TOM_LOW, DrumSound.CONGA_LOW -> low
            DrumSound.SNARE, DrumSound.CLAP, DrumSound.TEK, DrumSound.CAJON_SLAP, DrumSound.CONGA_SLAP, DrumSound.TOM_MID, DrumSound.CONGA_HIGH, DrumSound.DAVUL_TEK, DrumSound.BENDIR_TAK, DrumSound.SAK -> low + 19
            DrumSound.RIM, DrumSound.CLAVE, DrumSound.WOODBLOCK, DrumSound.COWBELL, DrumSound.TOM_HIGH, DrumSound.BONGO_HIGH, DrumSound.BONGO_LOW, DrumSound.KA -> low + 24
            // Hats, shakers and jingles have no useful pitched meaning.
            else -> null
        }
    }

    private companion object {
        const val POOL = 80
        const val MAX_VOICES = 48
        const val MEMORY = 25L * SAMPLE_RATE
        const val LOOKAHEAD = SAMPLE_RATE / 2
        const val END_FADE = SAMPLE_RATE / 5
        val LEAD = Role.LEAD.ordinal; val BASS = Role.BASS.ordinal; val COUNTER = Role.COUNTER.ordinal
    }
}
