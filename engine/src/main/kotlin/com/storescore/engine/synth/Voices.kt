package com.storescore.engine.synth

import com.storescore.engine.model.Articulation
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val BLOCK = 64

/** A note ready to be played: tremolos on plucked instruments are already split into strokes. */
internal class Note(
    @JvmField val part: Part,
    @JvmField val start: Long, @JvmField val frames: Int,
    @JvmField val pitch: Float, @JvmField val velocity: Float,
    @JvmField val art: Articulation, @JvmField val glideFrom: Float,
    /** Unique within the piece and independent of where rendering began. */
    @JvmField val order: Long, @JvmField val seed: Int,
    /** Round-robin index. */
    @JvmField val turn: Int = 0,
    /** Not a note but the moment the note with this [order] is let go. */
    @JvmField val off: Boolean = false,
)

internal class Part(@JvmField val role: Int, @JvmField val instrument: Instrument, gain: Float, pan: Float, reverb: Float) {
    @JvmField val patch = instrument.patch
    @JvmField val left = FloatArray(BLOCK); @JvmField val right = FloatArray(BLOCK)
    val gainL: Float; val gainR: Float
    val gainSum: Float get() = gainL + gainR
    val send = reverb.coerceIn(0f, 1f)
    private val width = patch.width
    private val delay = if (width > 0) FloatArray(1024) else null
    // 7 to 11 ms, different per role so that several widened parts do not comb at the same frequencies.
    private val lag = 310 + 23 * role
    private val body = patch.body
    private val z = FloatArray(body.size * 4 + 1)

    init {
        val a = (pan.coerceIn(-1f, 1f) + 1) * Math.PI / 4
        val g = gain * instrument.calibration(patch) * 1.41421356f
        gainL = g * cs(a).toFloat(); gainR = g * sn(a).toFloat()
    }

    /** Part effects, then mix into the main and reverb-send buses. */
    fun mix(frame: Long, outL: FloatArray, outR: FloatArray, sendL: FloatArray, sendR: FloatArray) {
        val l = left; val r = right
        for ((i, b) in body.withIndex()) { b.run(l, 0, BLOCK, z, i * 4); b.run(r, 0, BLOCK, z, i * 4 + 2) }
        val d = delay
        if (d != null) {
            val p = (frame and 1023).toInt()
            for (i in 0 until BLOCK) {
                val m = (l[i] + r[i]) * 0.5f
                d[(p + i) and 1023] = m
                val e = d[(p + i - lag) and 1023] * width
                l[i] += e; r[i] -= e
            }
        }
        var ga = gainL; var gb = gainR; var ea = ga; var eb = gb
        val mo = patch.motion
        if (mo != null) {
            val s0 = Lut.sin(frame * mo.hz / SR); val s1 = Lut.sin((frame + BLOCK) * mo.hz / SR)
            ga *= (1 - mo.depth * (0.5f + 0.5f * s0)) * (1 + mo.pan * s0); ea *= (1 - mo.depth * (0.5f + 0.5f * s1)) * (1 + mo.pan * s1)
            gb *= (1 - mo.depth * (0.5f + 0.5f * s0)) * (1 - mo.pan * s0); eb *= (1 - mo.depth * (0.5f + 0.5f * s1)) * (1 - mo.pan * s1)
        }
        val da = (ea - ga) / BLOCK; val db = (eb - gb) / BLOCK
        val sd = send
        for (i in 0 until BLOCK) {
            val a = l[i] * ga; val b = r[i] * gb
            ga += da; gb += db
            outL[i] += a; outR[i] += b
            sendL[i] += a * sd; sendR[i] += b * sd
            l[i] = 0f; r[i] = 0f
        }
    }
}

internal abstract class Voice {
    @JvmField var part: Part? = null
    @JvmField var order = 0L
    @JvmField var start = 0L
    @JvmField var end = 0L
    @JvmField var pitch = 0f
    @JvmField var dying = false
    protected var fadeGain = 1f

    val active: Boolean get() = part != null
    /** Rough loudness now, for choosing whom to silence when there are too many voices. */
    abstract fun loudness(now: Long): Float
    /** Renders [n] frames at [off] of the part buffers, or only moves time forward when [audio] is false. */
    abstract fun block(now: Long, off: Int, n: Int, audio: Boolean)
    fun kill() { dying = true }
    fun free() { part = null }
}

internal class SampleVoice : Voice() {
    private var sample: LazySample? = null
    private var pos = 0L
    private var gain = 0f; private var fadeIn = 1f
    private var release = 1f; private var target = 0.0; private var bend = 0.0; private var bendK = 0.0
    private var anchor = 0.0; private var vib = 0.0; private var vibHz = 0.0; private var wow = 0.0; private var seed = 0
    private var panL = 1f; private var panR = 1f
    private var level = 0f; private var decay = 0f

    fun start(n: Note) {
        val p = n.part
        part = p; order = n.order; start = n.start; pitch = n.pitch; dying = false; fadeGain = 1f; seed = n.seed
        var v = n.velocity
        var frames = n.frames
        when (n.art) {
            Articulation.ACCENT -> v = minOf(1f, v * 1.18f)
            Articulation.STACCATO -> frames = (frames * 0.45f).toInt()
            else -> {}
        }
        val patch = p.patch
        val quick = if (n.art == Articulation.STACCATO) 0.45 else 1.0
        bend = 0.0; vib = 0.0; wow = 0.0; fadeIn = 1f; pos = 0L
        if (patch is KitPatch) {
            val s = SoundCache.drum(p.instrument, patch, n.pitch.toInt(), SoundCache.layerOf(v, Kit.LAYERS), n.turn % Kit.VARIANTS)
            sample = s; anchor = 0.0
            target = Lut.noise[n.seed and 65535] * 0.12
            end = Long.MAX_VALUE; release = 1f
            val place = Kit.place(n.pitch.toInt())
            panL = minOf(1f, 1f - place); panR = minOf(1f, 1f + place)
        } else {
            patch as StruckPatch
            anchor = ((n.pitch / patch.step).roundToInt() * patch.step).toDouble()
            sample = SoundCache.struck(p.instrument, patch, anchor.toInt(), SoundCache.layerOf(v, patch.layers))
            target = n.pitch.toDouble()
            release = StrictMath.pow(10.0, -3.0 * BLOCK / (patch.releaseMs * quick / 1000 * SR)).toFloat()
            end = n.start + maxOf(frames, 1500)
            if (!n.glideFrom.isNaN()) {
                bend = (n.glideFrom - n.pitch).toDouble().coerceIn(-12.0, 12.0)
                bendK = StrictMath.exp(-BLOCK / (patch.glideMs / 1000 / 2.5 * SR))
            }
            if (n.art == Articulation.LEGATO) {
                // Hammer-on: no new pick attack, just the string taking over.
                pos = (SR * 0.012).toLong() shl 32; fadeIn = 0f; v *= 0.9f
            }
            vib = patch.vibCents / 100; vibHz = patch.vibHz * (1 + 0.08 * Lut.noise[(n.seed + 5) and 65535]); wow = patch.wowCents / 100
            // Low strings a little left, high strings a little right, as seen by the player.
            val place = ((n.pitch - 60) / 48f).coerceIn(-1f, 1f) * p.patch.width * 0.7f
            panL = 1f - place; panR = 1f + place
        }
        gain = velocityGain(v)
        level = gain; decay = 60f / sample!!.length
    }

    override fun loudness(now: Long): Float =
        level * Lut.exp2(-(now - start) * decay * 0.12).toFloat() * (if (now > end) 0.25f else 1f)

    override fun block(now: Long, off: Int, n: Int, audio: Boolean) {
        val s = sample!!; val p = part!!
        var semis = target - anchor
        if (bend != 0.0) { semis += bend; bend *= bendK; if (abs(bend) < 0.002) bend = 0.0 }
        val age = now - start
        if (vib > 0 && age > 14000) semis += vib * minOf(1.0, (age - 14000) / 22000.0) * Lut.sin(age * vibHz / SR)
        if (wow > 0) semis += wow * (Lut.sin(now * 0.55 / SR) + 0.35 * Lut.sin(now * 5.3 / SR))
        val inc = (Lut.exp2(semis / 12) * 4294967296.0).toLong()
        val g0 = gain * fadeGain * fadeIn
        if (fadeIn < 1f) fadeIn = minOf(1f, fadeIn + 0.25f)
        if (now + n > end) gain *= release
        if (dying) fadeGain = maxOf(0f, fadeGain - 0.125f)
        val g1 = gain * fadeGain * fadeIn
        val endPos = pos + inc * n
        if (audio) {
            s.ensure((endPos ushr 32).toInt() + 4)
            mix(s.data, s.length, pos, inc, p.left, p.right, off, n, g0 * s.scale, (g1 - g0) * s.scale / n)
        }
        pos = endPos
        if ((pos ushr 32) >= s.length || g1 < 3e-5f) { part = null; sample = null }
    }

    private fun mix(d: ShortArray, length: Int, start: Long, inc: Long, l: FloatArray, r: FloatArray, off: Int, n: Int, gain: Float, step: Float) {
        var g = gain; var p = start
        val a = panL; val b = panR
        val room = length - 3 - (start ushr 32)
        // Never read past the recording: its last frames are silent anyway.
        val count = if (inc * n ushr 32 < room) n else if (room <= 0) 0 else minOf(n.toLong(), (room shl 32) / inc).toInt()
        if (inc == 4294967296L && (start and 0xFFFFFFFFL) == 0L) {
            var i = (start ushr 32).toInt()
            for (o in off until off + count) { val x = d[i++] * g; g += step; l[o] += x * a; r[o] += x * b }
            return
        }
        for (o in off until off + count) {
            val i = (p ushr 32).toInt()
            val f = (p and 0xFFFFFFFFL).toFloat() * 2.3283064e-10f
            p += inc
            val x0 = (if (i > 0) d[i - 1] else 0).toFloat(); val x1 = d[i].toFloat(); val x2 = d[i + 1].toFloat(); val x3 = d[i + 2].toFloat()
            // Four-point Hermite
            val c1 = 0.5f * (x2 - x0)
            val c2 = x0 - 2.5f * x1 + 2f * x2 - 0.5f * x3
            val c3 = 0.5f * (x3 - x0) + 1.5f * (x1 - x2)
            val x = (((c3 * f + c2) * f + c1) * f + x1) * g
            g += step
            l[o] += x * a; r[o] += x * b
        }
    }
}

internal fun velocityGain(v: Float): Float = StrictMath.pow(maxOf(v, 0.02f) / 0.8, 1.35).toFloat()

internal class SustainVoice : Voice() {
    private var p: SusPatch? = null
    private var zone = 0; private var tables: TableSet? = null
    private val phase = IntArray(MAX); private val inc = IntArray(MAX)
    private val det = FloatArray(MAX); private val panL = FloatArray(MAX); private val panR = FloatArray(MAX)
    private var layers = 1
    private var seed = 0
    /** Attack time runs from [start]; the voice itself may be older when legato notes chain. */
    private var born = 0L
    private var env1 = 0f; private var env2 = 0f; private var gainL = 0f; private var b = 0f
    private var amp = 0f; private var vel = 0f
    private var base = 0.0; private var glideK = 0.0; private var trill = 0.0; private var trillStep = 0.0
    private var kAtk = 0f; private var kRel = 0f
    private var decEnv = 1f; private var decK = 1f; private var chiff = 0f; private var chiffK = 0f; private var scoop = 0.0; private var scoopK = 0.0
    private var burst = 0f; private var burstK = 0f
    private var art = Articulation.NORMAL
    private var noiseGain = 0f; private var s1 = 0f; private var s2 = 0f
    private var tremPhase = 0.0

    fun start(n: Note) {
        val part = n.part; val p = part.patch as SusPatch
        this.part = part; this.p = p; order = n.order; born = n.start; seed = n.seed; dying = false; fadeGain = 1f
        layers = p.voices
        for (i in 0 until layers) {
            phase[i] = (Lut.noise[(seed + 17 * i) and 65535] * 2147483647f).toInt()
            val x = if (layers == 1) 0f else 2f * i / (layers - 1) - 1f
            det[i] = (x * p.detune * (1 + 0.15 * Lut.noise[(seed + 31 * i + 3) and 65535])).toFloat()
            // Alternate sides, so low and high detunings are not left and right.
            val pan = x * p.spread * (if (i % 2 == 0) 1f else -1f)
            val g = StrictMath.sqrt(1.0 / layers).toFloat()
            panL[i] = g * (1f - pan); panR[i] = g * (1f + pan)
        }
        env1 = 0f; env2 = 0f; gainL = 0f; s1 = 0f; s2 = 0f; noiseGain = 0f; tremPhase = 0.0; trill = 0.0
        amp = velocityGain(velocity(n)); vel = velocity(n); b = brightness(vel)
        base = if (n.glideFrom.isNaN()) n.pitch.toDouble() else n.glideFrom.toDouble().coerceIn(n.pitch - 12.0, n.pitch + 12.0)
        scoop = p.scoop / 100 * (0.7 + 0.5 * abs(Lut.noise[(seed + 9) and 65535])); chiff = p.chiff.toFloat() * (0.4f + 0.75f * vel)
        zone = zoneOf(p, base); tables = null
        settle(n, p, false)
    }

    /** Continues the sounding tone into the next note: same breath, same bow. */
    fun legato(n: Note) {
        val p = p!!
        order = n.order
        if (!n.glideFrom.isNaN() && abs(n.glideFrom - base) > 0.6) base = n.glideFrom.toDouble()
        vel += (velocity(n) - vel) * 0.8f
        settle(n, p, true)
    }

    private fun velocity(n: Note) = if (n.art == Articulation.ACCENT) minOf(1f, n.velocity * 1.18f) else n.velocity
    private fun brightness(v: Float): Float { val p = p!!; return (p.bright + p.brightVel * (v - 0.7)).toFloat() }
    private fun zoneOf(p: SusPatch, pitch: Double): Int { val w = if (p.pad > 0) 3 else 2; return Math.round(pitch / w).toInt() * w }

    private fun settle(n: Note, p: SusPatch, tied: Boolean) {
        start = n.start; pitch = n.pitch; art = n.art
        var frames = n.frames
        if (art == Articulation.STACCATO) frames = maxOf((frames * 0.5f).toInt(), 2400)
        end = n.start + frames
        val glide = if (n.glideFrom.isNaN() && tied) minOf(30.0, p.glideMs) else p.glideMs
        glideK = 1 - StrictMath.exp(-BLOCK / (glide / 1000 / 2.6 * SR))
        val sharp = when (art) { Articulation.ACCENT -> 0.55; Articulation.STACCATO -> 0.6; Articulation.TRILL -> 0.8; else -> 1.0 } * (1.35 - 0.5 * n.velocity)
        kAtk = pole(p.attackMs * (if (tied) 0.7 else sharp) / 3.0)
        kRel = pole(p.releaseMs * (if (art == Articulation.STACCATO) 0.5 else 1.0) / 4.5)
        if (!tied || p.sustain < 0.5) decEnv = 1f
        decK = StrictMath.exp(-BLOCK / (p.decayMs / 1000 / 2.3 * SR)).toFloat()
        chiffK = StrictMath.exp(-BLOCK / (p.chiffMs / 1000 * SR)).toFloat()
        scoopK = StrictMath.exp(-BLOCK / (p.scoopMs / 1000 * SR))
        if (!tied) burst = 1f
        burstK = StrictMath.exp(-BLOCK / (p.brightMs / 1000 * SR)).toFloat()
        // Trills go to the glide note when the composer names one, else to a whole tone above.
        trillStep = if (art != Articulation.TRILL) 0.0 else if (!n.glideFrom.isNaN() && abs(n.glideFrom - n.pitch) in 0.4..3.1) (n.glideFrom - n.pitch).toDouble() else 2.0
        if (trillStep != 0.0 && !tied) base = n.pitch.toDouble()
    }

    private fun pole(ms: Double): Float = (1 - StrictMath.exp(-BLOCK / (maxOf(0.3, ms) / 1000 * SR))).toFloat()

    override fun loudness(now: Long): Float = amp * env2 * (if (now > end) 0.4f else 1f)

    override fun block(now: Long, off: Int, n: Int, audio: Boolean) {
        val p = p!!; val part = part!!
        val since = now - start; val age = now - born
        val part1 = n.toFloat() / BLOCK
        val on = now + n <= end
        // Envelope: two poles in series give a rounded attack and a rounded release.
        decEnv *= decK
        val target = if (on) (p.sustain + (1 - p.sustain) * decEnv).toFloat() else 0f
        val k = (if (on) kAtk else kRel) * part1
        env1 += (target - env1) * k; env2 += (env1 - env2) * k
        amp += (velocityGain(vel) - amp) * 0.06f
        burst *= burstK
        // Pitch
        base += (pitch - base) * glideK
        if (trillStep != 0.0) {
            val hz = 6.2 + 2.0 * minOf(1.0, since / 30000.0)
            val up = Lut.sin(since * hz / SR) > 0 && since > 2600
            trill += ((if (up) trillStep else 0.0) - trill) * 0.22
        } else trill *= 0.8
        val vibIn = ((since - p.vibDelayMs * 44.1) / 16000.0).coerceIn(0.0, 1.0)
        val clock = if (p.sharedVib) now else age
        val wobble = 1 + 0.07 * Lut.drift(seed, age, 14)
        val depth = if (p.sharedVib) p.vibCents else p.vibCents * vibIn * (1 + 0.3 * Lut.drift(seed + 77, age, 14))
        val vibPhase = clock * p.vibHz / SR + (if (p.sharedVib) 0.0 else 0.9 * (wobble - 1) + 1)
        val lfo = Lut.sin(vibPhase)
        scoop *= scoopK
        val semis = base + trill + scoop + p.driftCents * 0.0055 * Lut.drift(seed + 211, age, 13)
        // Level
        var g = amp * env2 * (1f + (p.driftAmp * Lut.drift(seed + 503, age, 12)).toFloat() + (p.vibAmp * lfo * (if (p.vibCents > 0) depth / p.vibCents else vibIn)).toFloat())
        if (art == Articulation.TREMOLO) {
            tremPhase += n * p.tremoloHz * (1 + 0.18 * Lut.drift(seed + 900, age, 12)) / SR
            val x = abs(Lut.sin(tremPhase * 0.5))
            g *= 0.38f + 0.72f * StrictMath.sqrt(x.toDouble()).toFloat()
            if (x < 0.25f) chiff = maxOf(chiff, p.chiff.toFloat() * 0.45f)
        }
        if (dying) fadeGain = maxOf(0f, fadeGain - 0.125f)
        g *= fadeGain
        // Colour: louder is brighter, and a tone is always darker while it starts and ends.
        val steps = 1f / (if (p.pad > 0) 1 else 3)
        var bt = brightness(vel) + (p.brightEnv * burst + p.brightDrift * Lut.drift(seed + 1301, age, 13) + p.brightLfo * Lut.sin(now * p.brightLfoHz / SR + 0.13 * (seed and 7))).toFloat() - 0.30f * (1f - minOf(1f, env2 * 1.1f))
        bt = b + (bt - b) * 0.25f
        if (bt < 0f) bt = 0f else if (bt > 1f) bt = 1f
        // Stay inside one pair of tables per block; crossing a border waits for the next block.
        var lo = (b / steps).toInt()
        if (bt < b && lo > 0 && lo * steps >= b) lo--
        lo = minOf(lo, if (p.pad > 0) 0 else 2)
        bt = bt.coerceIn(lo * steps, (lo + 1) * steps)

        val hz = 440.0 * Lut.exp2((semis - 69) / 12)
        val z = if (p.pad > 0) zone else if (abs(semis - zone) > 1.35) zoneOf(p, semis) else zone
        val old = if (z != zone) tables else null
        if (z != zone || tables == null) { zone = z; tables = null }
        val perHz = if (p.pad > 0) TableBuilder.padIncPerHz(midiHz0(zone)) else 4294967296.0 / SR
        for (i in 0 until layers) {
            val c = det[i] + (if (layers > 1 && !p.sharedVib && p.vibCents > 0) depth * Lut.sin(vibPhase * (1 + 0.013 * i) + i * 0.37) else depth * lfo)
            inc[i] = (hz * Lut.exp2(c / 1200) * perHz).toInt()
        }
        if (audio) {
            var t = tables
            if (t == null) { t = SoundCache.tables(part.instrument, p, zone); tables = t }
            val f0 = (b / steps - lo); val df = ((bt - b) / steps) / n
            if (old != null) {
                for (i in 0 until layers) {
                    osc(old, lo, phase[i], inc[i], f0, df, part.left, part.right, off, n, gainL * panL[i], -gainL * panL[i] / n, gainL * panR[i], -gainL * panR[i] / n)
                    osc(t, lo, phase[i], inc[i], f0, df, part.left, part.right, off, n, 0f, g * panL[i] / n, 0f, g * panR[i] / n)
                }
            } else for (i in 0 until layers)
                osc(t, lo, phase[i], inc[i], f0, df, part.left, part.right, off, n, gainL * panL[i], (g - gainL) * panL[i] / n, gainL * panR[i], (g - gainL) * panR[i] / n)
        }
        for (i in 0 until layers) phase[i] += inc[i] * n
        chiff *= chiffK
        if (p.noise > 0 || p.chiff > 0) {
            val ng = (p.noise * g + chiff * amp * fadeGain * minOf(1f, age / 200f) * (if (on) 1f else env2)).toFloat()
            if (audio) breath(p, hz, age, part, off, n, noiseGain, (ng - noiseGain) / n)
            noiseGain = ng
        }
        gainL = g; b = bt
        if ((!on && env2 < 2e-4f) || (dying && fadeGain <= 0f) || (p.sustain == 0.0 && decEnv < 2e-4f && env2 < 3e-4f)) free()
    }

    private fun midiHz0(z: Int) = 440.0 * Lut.exp2((z - 69) / 12.0)

    private fun osc(t: TableSet, lo: Int, ph: Int, inc: Int, f0: Float, df: Float, l: FloatArray, r: FloatArray, off: Int, n: Int, ga: Float, da: Float, gb: Float, db: Float) {
        val d = t.pairs[lo]
        val shift = t.shift; val mask = (1 shl shift) - 1; val fs = 1f / (1 shl shift)
        var p = ph; var f = f0; var a = ga; var b = gb
        for (o in off until off + n) {
            val i = (p ushr shift) * 2
            val x = (p and mask) * fs
            p += inc
            val a0 = d[i]; val b0 = d[i + 1]
            val u = a0 + (d[i + 2] - a0) * x
            val v = b0 + (d[i + 3] - b0) * x
            val y = u + (v - u) * f
            f += df
            l[o] += y * a; r[o] += y * b
            a += da; b += db
        }
    }

    /** Breath, bow hair, key clatter: noise through one resonance that can follow the pitch. */
    private fun breath(p: SusPatch, hz: Double, age: Long, part: Part, off: Int, n: Int, gain: Float, step: Float) {
        val fc = if (p.noiseHz > 0) p.noiseHz else minOf(hz * p.noiseMul, 9000.0)
        val w = (Math.PI * fc / SR); val gg = (w + w * w * w / 3).toFloat(); val k = (1 / p.noiseQ).toFloat()
        val a1 = 1 / (1 + gg * (gg + k)); val a2 = gg * a1; val a3 = gg * a2
        val norm = (k / Math.sqrt(Math.PI * fc / p.noiseQ / SR / 3)).toFloat()
        var x1 = s1; var x2 = s2; var g = gain * norm; val dg = step * norm
        val nt = Lut.noise; var ix = seed * 31 + age.toInt()
        val l = part.left; val r = part.right
        for (o in off until off + n) {
            val v3 = nt[ix++ and 65535] - x2
            val v1 = a1 * x1 + a2 * v3; val v2 = x2 + a2 * x1 + a3 * v3
            x1 = 2 * v1 - x1; x2 = 2 * v2 - x2
            val y = v1 * g; g += dg
            l[o] += y; r[o] += y
        }
        s1 = x1; s2 = x2
    }

    companion object { const val MAX = 6 }
}
