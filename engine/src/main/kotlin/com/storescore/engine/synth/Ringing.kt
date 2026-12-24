package com.storescore.engine.synth

import kotlin.math.abs

/**
 * Single strokes in the recordings die long before the notes beside them: a finger still on the string, a hard stroke that is mostly attack.
 * In a tune that is a hole. Such a take is left out when another take of the note, or a note close by, can stand in; smaller faults are mended by
 * raising the take's own tail to most of what the notes beside it ring. Works on the level curves in the pack's directory, so nothing is decoded.
 */
internal object Ringing {
    /** Frames between two points of a level curve. */
    const val STEP = 4096
    /** Notes within a fifth are compared. */
    private const val NEAR = 7
    /** A take is played this many semitones up and down as well, see REACH in RecVoice. */
    private const val HEARD = 3
    /** Further behind than this is a stroke that went wrong; another take of the same note is better than mending it. */
    private const val WRONG_DB = 12f
    /** The most a tail is raised; a stroke that needs more is replaced by whatever is nearest. */
    private const val MOST_DB = 24f
    private const val STAND_IN = 4.1f
    /** How long a note rings: until it has fallen this far for good. Several, as soft and loud notes are lost at different ones. */
    private val RING_DB = floatArrayOf(-20f, -24f, -28f)
    /** Shorter than this share of what is usual around it: the take died early. */
    private const val SHORT = 0.55f
    /** The level is known once per step only, which matters for sounds a few steps long. */
    private const val COARSE = 0.4f
    /** What such a take is brought to. */
    private const val SHARE = 0.7f
    private const val ROUNDS = 5
    private const val LOST = 99f

    /** [curve] gives a take's level in dB under its loudest moment. */
    fun even(takes: List<Take>, curve: (Take) -> FloatArray): List<Take> {
        val n = takes.size; if (n < 4) return takes
        val t = takes.toTypedArray()
        for (i in 1 until n) { val x = t[i]; var j = i; while (j > 0 && (t[j - 1].vel > x.vel || t[j - 1].vel == x.vel && t[j - 1].key > x.key)) { t[j] = t[j - 1]; j-- }; t[j] = x }
        val curves = Array(n) { fromPeak(curve(t[it])) }; val ups = Array(n) { FloatArray(curves[it].size) }
        val now = FloatArray(2 * NEAR + 1); val ring = FloatArray(n); val live = BooleanArray(n) { true }
        val key = FloatArray(n) { t[it].key }; val vel = IntArray(n) { t[it].vel }; val near = arrayOfNulls<Array<IntArray>>(n); var dropped = true
        // Again with the mended takes and without the dropped ones: where several notes in a row went wrong, the first round sees too few good ones.
        for (round in 0 until ROUNDS) {
            // Who stands beside whom changes only when somebody leaves. A round that changes nothing is the last, as the next would see the same.
            if (dropped) { val left = live.count { it }.let { c -> var j = 0; IntArray(c) { while (!live[j]) j++; j++ } }; for (i in 0 until n) near[i] = if (live[i]) Array(3) { beside(key, vel, left, i, (it - 1) * HEARD) } else null }
            dropped = false; var mended = false; val fault = FloatArray(n)
            // Only a take that really dies early is touched. The rest stay as recorded.
            val steps = IntArray(RING_DB.size * n); val short = BooleanArray(n)
            for ((q, line) in RING_DB.withIndex()) {
                for (i in 0 until n) ring[i] = ring(curves[i], ups[i], line)
                for (i in 0 until n) {
                    var usual = 0f
                    near[i]?.let { for (c in it) if (c.size >= 3) { for (k in c.indices) now[k] = ring[c[k]]; now.sort(0, c.size); usual = maxOf(usual, now[c.size / 2]) } }
                    steps[q * n + i] = kotlin.math.ceil(usual * SHARE).toInt(); if (ring[i] < usual * SHORT + COARSE) short[i] = true
                }
            }
            for (i in 0 until n) if (short[i]) {
                val was = ups[i].copyOf()
                for ((q, line) in RING_DB.withIndex()) fault[i] = maxOf(fault[i], tilt(curves[i], ups[i], steps[q * n + i], line))
                if (!was.contentEquals(ups[i])) mended = true
            }
            for (i in 0 until n) ring[i] = ring(curves[i], ups[i], RING_DB[1])
            for (i in 0 until n) if (live[i] && fault[i] > WRONG_DB) for (j in 0 until n) if (j != i && live[j]) {
                val far = abs(t[j].key - t[i].key); val twin = far < 0.5f && t[j].vel == t[i].vel
                // Mending is not enough: whatever is nearest and rings longer.
                val stand = fault[i] > MOST_DB && ring[j] > ring[i] * 1.2f && (far < 0.5f || far < STAND_IN && t[j].vel == t[i].vel)
                if (twin && fault[j] <= WRONG_DB || stand) { live[i] = false; dropped = true }
            }
            if (!mended && !dropped) break
        }
        val out = ArrayList<Take>(n)
        for (i in 0 until n) if (live[i]) { if (ups[i].any { it >= 1f }) t[i].lift = gains(curves[i], ups[i]); out += t[i] }
        return out
    }

    /** Level under the loudest moment, from the first point on; before that moment it counts as full. */
    private fun fromPeak(c: FloatArray): FloatArray {
        var b = 0; for (i in 0 until minOf(8, c.size)) if (c[i] > c[b]) b = i
        for (i in 0 until b) c[i] = 0f
        return c
    }

    /** For every semitone within a fifth of the note [off] semitones from take [i], the one of the takes [left] that plays it at this strength, other notes only. */
    private fun beside(key: FloatArray, vel: IntArray, left: IntArray, i: Int, off: Int): IntArray {
        val near = IntArray(2 * NEAR + 1); var c = 0; val low = key.min() - 0.5f; val high = key.max() + 0.5f
        for (p in -NEAR..NEAR) {
            val at = key[i] + off + p; if (at < low || at > high) continue
            var best = -1; var least = Float.MAX_VALUE; var same = 0
            for (j in left) {
                // The strength next to it stands in where a note lacks this one.
                val far = abs(key[j] - at) + abs(vel[j] - vel[i]) * 0.01f
                if (best >= 0 && vel[j] == vel[best] && abs(key[j] - key[best]) < 0.5f) { same++; if ((p + NEAR) % same == 0) best = j; least = minOf(least, far) }
                else if (far < least) { least = far; best = j; same = 1 }
            }
            if (abs(key[best] - key[i]) >= 0.5f) near[c++] = best
        }
        return near.copyOf(c)
    }

    /** Steps until the level is under [line] for good. */
    private fun ring(c: FloatArray, up: FloatArray, line: Float): Float {
        for (k in c.indices.reversed()) { val v = c[k] + up[k]; if (v > line) return if (k + 1 < c.size) k + (v - line) / maxOf(0.5f, v - c[k + 1] - up[k + 1]) else k + 1f }
        return 0.5f
    }

    /**
     * Lets the take fall in one straight line (in dB) that meets [line] after [steps]. Right after the stroke the change comes in gradually,
     * and wherever the recording is above that line it stays as it is. Tells how much was needed.
     */
    private fun tilt(c: FloatArray, up: FloatArray, steps: Int, line: Float): Float {
        if (steps < 1) return 0f
        if (steps >= c.size) return LOST
        val whole = line + 0.5f - c[steps] - up[steps]; if (whole <= 0) return 0f
        val needed = up[steps] + whole
        for (k in c.indices) {
            var more = (line + 0.5f) * k / steps - c[k] - up[k]; if (k < steps) more = minOf(more, whole * k / steps)
            if (more > 0) up[k] = minOf(up[k] + more, MOST_DB)
        }
        // No string grows louder again: a dip before the raised part is filled to its level.
        var next = c[steps] + up[steps]
        for (k in steps - 1 downTo 1) { if (c[k] + up[k] < next) up[k] = minOf(next - c[k], MOST_DB); next = maxOf(next, c[k] + up[k]) }
        return needed
    }

    private fun gains(c: FloatArray, up: FloatArray): FloatArray {
        var before = 0.0; var after = 0.0
        for (k in 0 until minOf(6, c.size)) { before += power(c[k]); after += power(c[k] + up[k]) }
        // The first half second is what the takes were levelled by; it stays as loud as it was.
        val less = (10 * StrictMath.log10(before / after)).toFloat()
        return FloatArray(up.size) { db((up[it] + less).toDouble()).toFloat() }
    }

    private fun power(d: Float) = StrictMath.pow(10.0, d / 10.0)
}
