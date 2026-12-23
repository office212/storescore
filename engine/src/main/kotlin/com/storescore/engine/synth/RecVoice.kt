package com.storescore.engine.synth

import com.storescore.engine.model.Articulation
import com.storescore.engine.model.DrumSound
import kotlin.math.abs
import kotlin.math.roundToInt

/** Plays one take: picks layer and round robin, bends, swells, ties and releases it the way a player would. */
internal class RecVoice(watch: Watch? = null) : Voice() {
    private val reader = TakeReader(watch)
    private var pack: Pack? = null
    private var take: Take? = null
    private var held = false
    /** Turns up when a tied note takes over; counts as one voice with it. */
    private var gain = 0f; private var last = 0f
    private var fadeIn = 1f; private var fadeInStep = 0f
    private var fadeStep = 0.125f
    private var release = 1f; private var relK = 1f; private var damp = 1f
    private var bend = 0.0; private var bendK = 0.0
    private var vib = 0.0; private var vibHz = 0.0; private var vibDelay = 0.0; private var vibAmp = 0f
    private var detune = 0.0
    private var trill = 0.0; private var trillStep = 0.0
    private var scoop = 0.0
    private var art = Articulation.NORMAL
    private var tremble = false; private var tremHz = 0.0; private var tremPhase = 0.0
    private var seed = 0
    private var swell = 0f; private var span = 1f
    private var tilt = 0f; private var tiltNow = 0f
    private var panL = 1f; private var panR = 1f
    private val z = FloatArray(2)
    /** The note this voice belongs to; its key-off sound asks for it. */
    @JvmField var note = -1L
    /** Drum sound, or -1. */
    @JvmField var sound = -1

    /** Where the pitch is at this moment. */
    val sounding: Float get() = (pitch + bend).toFloat()

    private fun begin(n: Note, k: Pack, t: Take, at: Int) {
        part = n.part; order = n.order; note = n.order; start = n.start; pitch = n.pitch; seed = n.seed; art = n.art
        pack = k; take = t; dying = false; fadeGain = 1f; fadeStep = 0.125f; fadeIn = 1f; fadeInStep = 0f; release = 1f; relK = 1f; damp = 1f
        bend = 0.0; vib = 0.0; vibAmp = 0f; trill = 0.0; trillStep = 0.0; scoop = 0.0; detune = 0.0; tremble = false; tremPhase = 0.0
        swell = 0f; span = 1f; tilt = 0f; panL = 1f; panR = 1f; z[0] = 0f; z[1] = 0f; sound = -1; held = false; last = 0f
        reader.open(k, t, at)
    }

    /** [from] is the voice this note is tied to, or null. Returns the frame at which the note is let go, for the key-off sound, or -1. */
    fun start(n: Note, p: RecPatch, k: Pack, from: RecVoice?, second: Boolean): Long {
        val short = n.art == Articulation.STACCATO || (p.held && n.frames < QUICK && from == null)
        val a = k.arts
        val takes = (p.only?.let { a[it] }) ?: when {
            n.art == Articulation.TREMOLO && "tremolo" in a -> a["tremolo"]
            p.held && short && "staccato" in a -> a["staccato"]
            !p.held && n.art == Articulation.STACCATO && "mute" in a -> a["mute"]
            !p.held -> a["pluck"]
            "vibrato" in a && (n.frames > 20000 || "sustain" !in a) && n.art != Articulation.TRILL -> a["vibrato"]
            else -> a["sustain"]
        } ?: a["sustain"] ?: a["vibrato"] ?: a["pluck"] ?: a.values.first()
        var v = if (n.art == Articulation.ACCENT) minOf(1f, n.velocity * 1.18f) else n.velocity
        // Composed parts lie between 0.3 (chords) and 0.75 (the peaks of a tune): that span has to reach every recorded dynamic.
        val touch = p.soft + (p.loud - p.soft) * ((v - 0.28f) / 0.47f).coerceIn(0f, 1f)
        val want = n.pitch + p.bigger
        val zone = takes.zone(want)
        val t = choose(takes, zone, want, touch, n.turn + (if (second) 1 else 0))
        val tied = from != null
        val looped = t.loop >= 0
        begin(n, k, t, if (tied && looped) t.attack + (abs(Lut.noise[n.seed and 65535]) * 0.05 * SR).toInt().coerceAtMost(maxOf(0, t.loop - t.attack)) else 0)
        held = looped
        val layers = takes.top + 1
        // A recorded dynamic already has its own brightness. Only a touch softer than the recording takes a little off, which leaves no step from layer to layer.
        val inside = if (layers == 1) (1 - touch) * 0.2f else ((touch * (layers - 1)).roundToInt() - touch * (layers - 1)).coerceIn(0f, 0.5f) * 0.20f
        tilt = 1 - (1 - p.dark) * (1 - inside); tiltNow = tilt
        var frames = n.frames
        if (n.art == Articulation.STACCATO) frames = if (looped) maxOf(frames / 2, 2600) else maxOf((frames * 0.55f).toInt(), 2200)
        end = n.start + maxOf(frames, if (held) 1200 else 1500)
        val hasRelease = "release" in a
        val ms = (if (p.releaseMs >= 0) p.releaseMs else k.releaseMs) * (if (n.art == Articulation.STACCATO) 0.6f else 1f) * (if (held && hasRelease) 0.75f else 1f)
        relK = fall(ms)
        if (p.damp > 0) damp = StrictMath.pow(10.0, -p.damp * BLOCK / SR / 20).toFloat()
        val attack = if (p.attackMs >= 0) p.attackMs else k.attackMs
        when {
            tied -> { fadeIn = 0f; fadeInStep = (BLOCK / (k.legatoMs / 1000 * SR)).toFloat(); if (!n.glideFrom.isNaN()) slide(n.glideFrom, p, k) else if (p.glideMs != 0f && abs(from!!.sounding - n.pitch) < 5.1f) { bend = (from.sounding - n.pitch) * 0.6; bendK = decay(22.0) } }
            n.art == Articulation.LEGATO && !held -> { reader.skip(4294967296L, (0.010 * SR).toInt()); fadeIn = 0f; fadeInStep = 0.2f; v *= 0.9f; slide(n.glideFrom, p, k) }
            else -> { if (attack > 0) { fadeIn = 0f; fadeInStep = (BLOCK / (attack / 1000 * SR)).toFloat() }; slide(n.glideFrom, p, k) }
        }
        if (n.art == Articulation.TRILL && held) {
            // To the glide note when the composer names one, else to a whole tone above.
            trillStep = if (!n.glideFrom.isNaN() && abs(n.glideFrom - n.pitch) in 0.4f..3.1f) (n.glideFrom - n.pitch).toDouble() else 2.0
            bend = 0.0
        }
        if (takes !== a["vibrato"] && takes !== a["tremolo"]) {
            vib = (if (p.vibCents >= 0) p.vibCents else k.vibCents) / 100.0; vibHz = (if (p.vibHz > 0) p.vibHz else k.vibHz) * (1 + 0.07 * Lut.noise[(n.seed + 5) and 65535]); vibDelay = k.vibDelayMs * 44.1; vibAmp = k.vibAmp
        }
        if (n.art == Articulation.TREMOLO && held && takes !== a["tremolo"]) { tremble = true; tremHz = (if (p.tremoloHz > 0) p.tremoloHz else k.tremoloHz).toDouble() }
        val from0 = if (p.scoopCents != 0f) p.scoopCents else k.scoopCents
        if (held && !tied && from0 != 0f) scoop = from0 / 100.0 * (0.6 + 0.6 * abs(Lut.noise[(n.seed + 9) and 65535]))
        // Nobody plays two notes exactly alike.
        val chance = Lut.noise[(n.seed + 21) and 65535]
        detune = 0.012 * chance + (if (p.double > 0) p.double / 100.0 * (if (second) 0.5 else -0.5) else 0.0)
        gain = velocityGain(v) * t.gain * (1f + 0.035f * Lut.noise[(n.seed + 33) and 65535]) * (if (p.double > 0) 0.72f else 1f)
        if (held && n.frames > 30000) { swell = 0.17f * k.swell; span = n.frames.toFloat() }
        if (!t.stereo) { val place = ((n.pitch - 60) / 48f).coerceIn(-1f, 1f) * p.width * 0.7f; panL = 1f - place; panR = 1f + place }
        else if (p.double > 0) { panL = if (second) 0.75f else 1.25f; panR = 2f - panL }
        return if (hasRelease && !second) end else -1
    }

    private fun choose(takes: Takes, zone: Int, want: Float, touch: Float, turn: Int): Take {
        // Some notes lack a dynamic; the nearest one they have stands in, not the one with the same number.
        fun layer(z: Int): Array<Take> {
            val l = takes.at[z]; val want = touch * takes.top; var best = l[0]
            for (r in l) if (abs(r[0].vel - want) < abs(best[0].vel - want)) best = r
            return best
        }
        val own = layer(zone)
        if (own.size >= 3) return own[Math.floorMod(turn, own.size)]
        // Too few takes of this note: its neighbours, retuned, are further takes.
        val low = zone > 0 && want - takes.keys[zone - 1] < REACH; val high = zone + 1 < takes.keys.size && takes.keys[zone + 1] - want < REACH
        val i = Math.floorMod(turn, own.size + (if (low) 1 else 0) + (if (high) 1 else 0))
        if (i < own.size) return own[i]
        val other = layer(if (low && i == own.size) zone - 1 else zone + 1)
        return other[Math.floorMod(turn / 2, other.size)]
    }

    private fun slide(from: Float, p: RecPatch, k: Pack) {
        if (from.isNaN() || p.glideMs == 0f) return
        bend = (from - pitch).toDouble().coerceIn(-12.0, 12.0); bendK = decay((if (p.glideMs > 0) p.glideMs else k.glideMs) / 2.5)
    }

    fun hit(n: Note, h: RecHit, k: Pack, level: Float, place: Float) {
        val takes = k.arts[h.sound] ?: k.arts.values.first()
        val v = if (n.art == Articulation.ACCENT) minOf(1f, n.velocity * 1.18f) else n.velocity
        val l = takes.at[0]; val touch = ((v - 0.25f) / 0.52f).coerceIn(0f, 1f) * (l.size - 1)
        val layer = l[touch.roundToInt()]
        val t = layer[Math.floorMod(n.turn, layer.size)]
        begin(n, k, t, 0)
        sound = n.pitch.toInt(); end = Long.MAX_VALUE
        pitch = t.key + h.semis; detune = 0.10 * Lut.noise[n.seed and 65535]
        tilt = 1 - (1 - h.dark) * (1 - (touch.roundToInt() - touch).coerceIn(0f, 0.5f) * 0.15f); tiltNow = tilt
        gain = velocityGain(v) * t.gain * level * db(h.gainDb.toDouble()).toFloat() * (1f + 0.05f * Lut.noise[(n.seed + 33) and 65535])
        if (h.ring > 0) damp = fall(h.ring)
        val at = if (t.pan != 0f) t.pan else if (t.stereo) 0f else place
        panL = minOf(1f, 1f - at); panR = minOf(1f, 1f + at)
    }

    /** The key-off: the damper falling, the last of the breath, the room after the bow has left the string. */
    fun letGo(n: Note, k: Pack, of: RecVoice) {
        val takes = k.arts["release"]!!; val src = of.take!!
        val z = takes.zone(src.key); val l = takes.at[z]
        // Same dynamic as the note it ends.
        val row = l.firstOrNull { it[0].vel == src.vel } ?: l[minOf(l.size - 1, src.vel)]
        val t = row[Math.floorMod(n.turn, row.size)]
        val now = of.gain / src.gain * (if (of.held) of.last / maxOf(of.gain, 1e-9f) else k.level(src, of.reader.frame) * src.lifted(of.reader.frame) * of.release)
        val semis = of.pitch + of.detune
        begin(n, k, t, 0)
        note = -1; pitch = semis.toFloat(); end = Long.MAX_VALUE
        gain = now * t.gain; tilt = of.tilt; tiltNow = tilt; panL = of.panL; panR = of.panR
        if (gain < 2e-5f) part = null
    }

    /** Another note takes over: same bow, same breath. */
    fun handOver(to: Note, ms: Float, bends: Boolean) {
        dying = true; note = -1; fadeStep = (BLOCK / (ms / 1000 * SR)).toFloat()
        if (bends && abs(to.pitch - sounding) < 5.1f && to.glideFrom.isNaN()) { bend -= to.pitch - pitch; pitch = to.pitch; bendK = decay(22.0) }
    }

    fun choke() { dying = true; fadeStep = 0.05f }

    /** A note may be tied to this one: it still sounds, or has only just ended. */
    fun canTie(n: Note) = active && !dying && held && part === n.part && note >= 0 && start < n.start - 900 && end > n.start - 4400

    override fun loudness(now: Long): Float { val t = take ?: return 0f; return gain / t.gain * release * fadeGain * pack!!.level(t, reader.frame) * t.lifted(reader.frame) * (if (now > end) 0.3f else 1f) }

    override fun block(now: Long, off: Int, n: Int, audio: Boolean) {
        val t = take!!; val p = part!!
        val since = now - start
        var semis = pitch - t.key + detune
        if (bend != 0.0) { semis += bend; bend *= bendK; if (abs(bend) < 0.002) bend = 0.0 }
        if (scoop != 0.0) { semis += scoop; scoop *= 0.965; if (abs(scoop) < 0.002) scoop = 0.0 }
        var g = gain
        if (vib > 0) {
            val x = ((since - vibDelay) / 15000.0).coerceIn(0.0, 1.0) * (1 + 0.25 * Lut.drift(seed + 77, since, 14))
            val s = Lut.sin(since * vibHz / SR + 1)
            semis += vib * x * s; g *= 1f + (vibAmp * x * s).toFloat()
        }
        if (trillStep != 0.0) {
            val up = Lut.sin(since * (6.2 + 2.0 * minOf(1.0, since / 30000.0)) / SR) > 0 && since > 2600
            trill += ((if (up) trillStep else 0.0) - trill) * 0.22; semis += trill
        }
        if (tremble) { tremPhase += n * tremHz * (1 + 0.18 * Lut.drift(seed + 900, since, 12)) / SR; g *= 0.40f + 0.70f * StrictMath.sqrt(abs(Lut.sin(tremPhase * 0.5)).toDouble()).toFloat() }
        var dark = tilt
        if (swell > 0) {
            val x = minOf(1f, since / span); val s = 1f - Lut.sin(0.5 * minOf(0.9999f, (x * 0.92f + 0.08f)).toDouble())
            g *= 1f - swell * s + 0.03f * Lut.drift(seed + 503, since, 13); dark += (1 - dark) * 0.14f * s
        }
        tiltNow += (dark - tiltNow) * 0.2f
        if (fadeIn < 1f) fadeIn = minOf(1f, fadeIn + fadeInStep)
        if (now + n > end) release *= relK
        release *= damp
        if (dying) fadeGain = maxOf(0f, fadeGain - fadeStep)
        // Equal power where two notes overlap.
        val fi = if (fadeIn < 1f) Lut.sin(fadeIn * 0.25) else 1f; val fo = if (fadeGain < 1f) Lut.sin(fadeGain * 0.25) else 1f
        g *= release * fi * fo * t.lifted(reader.frame)
        val inc = (Lut.exp2(semis / 12) * 4294967296.0).toLong()
        val g0 = if (since <= 0 && fadeInStep == 0f) g else last
        if (audio) reader.mix(inc, p.left, p.right, off, n, g0 * panL, (g - g0) * panL / n, g0 * panR, (g - g0) * panR / n, tiltNow, z)
        else reader.skip(inc, n)
        last = g
        if (reader.done || (dying && fadeGain <= 0f) || g < gain * 3e-4f && since > 3000 && (now > end || !held) || gain == 0f) { part = null; reader.close(); take = null; pack = null }
    }

    private fun fall(ms: Float) = StrictMath.pow(10.0, -3.0 * BLOCK / (ms / 1000.0 * SR)).toFloat()
    private fun decay(ms: Double) = StrictMath.exp(-BLOCK / (ms / 1000 * SR))

    companion object {
        /** Below this length bowed and blown notes are played short, not drawn. */
        const val QUICK = 7200
        const val REACH = 3.7f
        val HATS = setOf(DrumSound.HAT_CLOSED.ordinal, DrumSound.HAT_PEDAL.ordinal)
        val OPEN_HAT = DrumSound.HAT_OPEN.ordinal
    }
}
