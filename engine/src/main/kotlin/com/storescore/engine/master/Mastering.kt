package com.storescore.engine.master

import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.model.TARGET_LUFS
import kotlinx.serialization.Serializable
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * What a mastering chain needs to go on at the same level after a restart or a mixer change.
 * A few kilobytes of JSON at most.
 */
@Serializable
data class MasterState(
    /** Output frame this state belongs to, on the axis of [MasterConfig.startFrame]. */
    val frame: Long,
    val gainDb: Double,
    val overshootDb: Double,
    /** Loudness lost in compression and limiting, which the leveler makes up for. */
    val lossDb: Double,
    val control: List<Double>,
    /** Weighted energies of the last six seconds of input. */
    val recent: List<Double>,
    val input: GateState,
    val output: GateState,
    /** Energies over the last minute with and without the turning down of loud entries, see [Mastering]. */
    val caught: List<Double> = emptyList(),
)

data class MasterConfig(
    val targetLufs: Double = TARGET_LUFS,
    /** 0.3 dB under the promise, for meters with other filters and for lossy encoding. */
    val ceilingDbtp: Double = -1.3,
    /** Total length on the axis of [startFrame], when known. Lets the chain leave the ending alone and land on target in time. */
    val totalFrames: Long? = null,
    /** Integrated loudness of the un-mastered piece, if the caller measured a few excerpts. Makes sparse intros start at the right level. */
    val expectedInputLufs: Double? = null,
    /** Input rendered before the first output frame. */
    val initialLookaheadSec: Double = 2.0,
    /** The look-ahead then grows to this while playing. */
    val maxLookaheadSec: Double = 8.0,
    /** Position of the first frame of the source within the piece. */
    val startFrame: Long = 0,
)

/**
 * Streaming master: slow loudness leveler, soft peak compression, true-peak limiter.
 *
 * The leveler decides one gain per 100 ms from the loudness of the input around the playhead (past six seconds plus look-ahead)
 * and corrects itself with the measured loudness of what it already emitted. It keeps up to 3 dB of the difference
 * between a section and the piece, moves at most 0.5 dB/s (1 dB/s when it is off by many dB), and never turns up a passage that is dying away.
 *
 * Works in fixed 100 ms hops internally, so the output does not depend on the block sizes the caller asks for.
 */
class Mastering(
    private val source: AudioSource,
    private val config: MasterConfig = MasterConfig(),
    resume: MasterState? = null,
) : AudioSource {
    private val initialLook = (config.initialLookaheadSec * 10).toInt().coerceIn(6, MAX_LOOK)
    private val maxLook = (config.maxLookaheadSec * 10).toInt().coerceIn(initialLook, MAX_LOOK)
    private val target = config.targetLufs

    // Audio ring, in hops.
    private val ringHops = maxLook + 5
    private val ring = FloatArray(ringHops * 2 * HOP)
    private val peaks = FloatArray(ringHops * BLOCKS)
    private val blockEnergy = FloatArray(ringHops * BLOCKS)
    private var loaded = 0
    private var inputFrames = 0L
    private var ended = false

    // Per-hop control data, indexed by hop and wrapped at SIZE. Hops before zero hold resumed history.
    private val energy = DoubleArray(SIZE)
    private val moment = DoubleArray(SIZE)
    private val level = DoubleArray(SIZE)
    private val over = DoubleArray(SIZE)
    private val expected = DoubleArray(SIZE)
    private val emitted = DoubleArray(SIZE)

    private val scanner = BlockPeaks()
    private val control = PeakControl(config.ceilingDbtp, true)
    private val gains = DoubleArray(2 * BLOCKS + 1)
    private val inFilter = KWeighting()
    private val outFilter = KWeighting()
    private val inGate = GatedLoudness()
    private val outGate = GatedLoudness()

    private var planned = 0
    private var loss = 0.0
    private var lossSeed = 0.0
    private var lossSeedWeight = 0.0
    private var resumed = false
    private var level60 = 0.0
    private var caught60 = 0.0
    /** Loudness that catching loud entries took away, over the last minute. */
    private var caught = 0.0

    private val out = FloatArray(2 * HOP)
    private var outPos = HOP
    private var outAvail = HOP
    private var hop = 0

    private val snapshots = ArrayDeque<MasterState>()

    init {
        resume?.let { s ->
            level[0] = s.gainDb; over[0] = s.overshootDb
            lossSeed = s.lossDb; loss = s.lossDb; lossSeedWeight = 50.0
            control.import(s.control)
            inGate.import(s.input); outGate.import(s.output)
            for (i in s.recent.indices) { val h = i - s.recent.size; moment[at(h)] = s.recent[i]; energy[at(h)] = s.recent[i] }
            if (s.caught.size == 2) { level60 = s.caught[0]; caught60 = s.caught[1]; measureCaught() }
            resumed = true
        }
    }

    private fun at(h: Int) = h and (SIZE - 1)

    override fun render(out: FloatArray, offset: Int, frames: Int): Int {
        var done = 0
        while (done < frames) {
            if (outPos == outAvail) {
                if (outAvail < HOP) break
                nextHop()
                if (outAvail == 0) break
            }
            val n = min(frames - done, outAvail - outPos)
            System.arraycopy(this.out, 2 * outPos, out, 2 * (offset + done), 2 * n)
            outPos += n; done += n
        }
        return done
    }

    /** Integrated loudness of everything emitted so far, including what a resumed state brought in. */
    val integratedLufs: Double get() = outGate.integrated()

    /** The newest stored state at or before [frame] (axis of [MasterConfig.startFrame]); one is kept per second for the last two minutes. */
    @Synchronized
    fun stateAt(frame: Long): MasterState? = snapshots.lastOrNull { it.frame <= frame } ?: snapshots.firstOrNull()

    @Synchronized
    private fun store(s: MasterState) {
        if (snapshots.size >= 130) snapshots.removeFirst()
        snapshots.addLast(s)
    }

    private fun load() {
        val h = loaded
        val base = (h % ringHops) * HOP
        var got = 0
        while (!ended && got < HOP) {
            val n = source.render(ring, base + got, HOP - got)
            got += n
            if (n == 0) ended = true
        }
        if (got < HOP) ring.fill(0f, 2 * (base + got), 2 * (base + HOP))
        inputFrames += got
        val block = (h % ringHops) * BLOCKS
        var sum = 0.0
        for (b in 0 until BLOCKS) {
            val e = inFilter.energy(ring, base + b * BLOCK, BLOCK)
            blockEnergy[block + b] = e.toFloat()
            sum += e
        }
        energy[at(h)] = sum / HOP
        // History before the first hop is silence unless resumed; average only over what exists.
        var m = 0.0; var c = 0
        for (k in 0..3) { if (h - k >= 0 || resumed) { m += energy[at(h - k)]; c++ } }
        moment[at(h)] = m / c
        scanner.scan(ring, base, peaks, block)
        loaded = h + 1
    }

    private fun nextHop() {
        outPos = 0
        // One and a half hops of look-ahead growth per emitted hop spreads the extra rendering.
        val look = min(maxLook, initialLook + hop / 2)
        while (loaded < hop + 2 + look && !(ended && loaded >= hop + 3)) load()
        val left = inputFrames - hop.toLong() * HOP
        outAvail = if (ended) left.coerceIn(0, HOP.toLong()).toInt() else HOP
        if (outAvail == 0) return
        while (planned <= hop + 1) plan(planned++)

        if (hop % 10 == 0) store(snapshot())
        emit()
        hop++
    }

    private fun total(h: Int) = level[at(h)] + over[at(h)]

    /**
     * Strings and pads would hold the last chord as loud as the music and then stop. Players let it sink. Only ever turns down, so the peak control
     * before it still holds.
     */
    private fun farewell(h: Int): Double {
        val end = config.totalFrames ?: return 0.0
        val x = 1 - (end - config.startFrame - h.toLong() * HOP) / (FAREWELL_SEC * SAMPLE_RATE)
        return if (x <= 0) 0.0 else -FAREWELL_DB * minOf(x, 1.0) * sqrt(minOf(x, 1.0))
    }

    private fun emit() {
        val src = (hop % ringHops) * HOP
        val g0 = total(hop) + farewell(hop); val g1 = total(hop + 1) + farewell(hop + 1)
        var from = dbToGainF(g0 + gains[0])
        for (b in 0 until BLOCKS) {
            val to = dbToGainF(g0 + (g1 - g0) * (b + 1) / BLOCKS + gains[b + 1])
            ramp(ring, src + b * BLOCK, out, b * BLOCK, BLOCK, from, to)
            from = to
        }
        emitted[at(hop)] = outFilter.energy(out, 0, HOP) / HOP
        val mid = dbToGain((g0 + g1) / 2)
        expected[at(hop)] = energy[at(hop)] * mid * mid
        if (hop >= 3 || resumed) {
            var e = 0.0
            for (k in 0..3) e += emitted[at(hop - k)]
            if (hop >= 3) { outGate.add(e / 4); inGate.add(moment[at(hop)]) }
        }
        measureLoss()
        val full = dbToGain((level[at(hop)] + level[at(hop + 1)]) / 2)
        level60 = level60 * MINUTE + energy[at(hop)] * full * full
        caught60 = caught60 * MINUTE + expected[at(hop)]
        measureCaught()
    }

    /**
     * Where single loud notes stand over quiet ones, [overshoot] holds them down again and again, and the piece ends short of the target unless
     * the leveler knows. A whole minute counts, so this is a slow shift of everything and follows no single note.
     */
    private fun measureCaught() {
        // As if a few seconds at target had passed untouched before: the first loud entry alone must not lift what follows it.
        val calm = lufsToEnergy(target) * CALM
        caught = (10 * log10((level60 + calm) / (caught60 + calm))).coerceIn(0.0, MAX_CAUGHT)
    }

    private fun measureLoss() {
        var sumIn = 0.0; var sumOut = 0.0; var n = 0
        val gate = lufsToEnergy(target - 10)
        for (k in 0 until 100) {
            val h = hop - k
            if (h < 0) break
            if (expected[at(h)] < gate) continue
            sumIn += expected[at(h)]; sumOut += emitted[at(h)]; n++
        }
        if (n == 0) return
        val measured = 10 * log10(sumIn / max(sumOut, 1e-12))
        loss = ((lossSeed * lossSeedWeight + measured * n) / (lossSeedWeight + n)).coerceIn(0.0, MAX_LOSS)
        if (lossSeedWeight > 0) lossSeedWeight -= 1.0
    }

    /** Mean energy of the 400 ms blocks in from..to that are within 10 LU of their own average; -1 when all is silence. */
    private fun gatedMean(from: Int, to: Int): Double {
        var s = 0.0; var n = 0
        for (h in from..to) { val m = moment[at(h)]; if (m > SILENCE) { s += m; n++ } }
        if (n == 0) return -1.0
        val gate = s / n * 0.1
        s = 0.0; n = 0
        for (h in from..to) { val m = moment[at(h)]; if (m > SILENCE && m > gate) { s += m; n++ } }
        return s / n
    }

    private fun programmeLufs(from: Int, to: Int): Double {
        inGate.integrated()
        var e = inGate.gatedEnergy; var n = inGate.gatedCount.toDouble()
        val gate = if (n > 0) e / n * 0.1 else 0.0
        for (h in from..to) { val m = moment[at(h)]; if (m > SILENCE && m > gate) { e += m; n++ } }
        config.expectedInputLufs?.let { e += lufsToEnergy(it) * HINT_WEIGHT; n += HINT_WEIGHT }
        return energyToLufs(e / n)
    }

    /** Decides the gain at the end of hop [p] and runs the peak control across it. */
    private fun plan(p: Int) {
        val last = if (ended) min(loaded - 1, ((inputFrames - 1) / HOP).toInt().coerceAtLeast(0)) else loaded - 1
        val first = if (resumed) p - 60 else max(0, p - 60)
        val local = gatedMean(first, max(p, last))
        if (!resumed && p > 0 && over[at(p)] == 0.0 && outGate.integrated() == Double.NEGATIVE_INFINITY && moment[at(max(0, p - 1))] <= SILENCE && local > 0) {
            // Nothing audible was emitted yet, so the first sound still gets a free choice of gain.
            level[at(p)] = startLevel(local, p, last)
        } else if (p == 0 && !resumed) {
            level[0] = if (local > 0) startLevel(local, 0, last) else 0.0
        }
        val g = level[at(p)]
        var next = g
        if (local > 0) {
            val wanted = wantedLevel(energyToLufs(local), p, last)
            val step = wanted - g
            next = if (step > 0) {
                if (mayRise(p, last, local)) g + min(step, if (step > 6) 2 * UP_PER_HOP else UP_PER_HOP) else g
            } else g + max(step, if (step < -4) -2 * UP_PER_HOP else -UP_PER_HOP)
        }
        next = next.coerceIn(-40.0, 50.0)
        level[at(p + 1)] = next
        over[at(p + 1)] = overshoot(p, last, next)

        System.arraycopy(gains, BLOCKS, gains, 0, KEEP)
        val base = (p % ringHops) * BLOCKS
        val g0 = total(p); val g1 = total(p + 1)
        for (b in 0 until BLOCKS) gains[KEEP + b] = control.push(peaks[base + b], g0 + (g1 - g0) * b / BLOCKS)
    }

    private fun startLevel(local: Double, p: Int, last: Int): Double {
        val l = energyToLufs(local)
        var g = wantedLevel(l, p, last)
        // The loss depends on the gain and the gain on the loss; a few rounds settle it.
        repeat(8) {
            lossSeed = predictLoss(p, last, g)
            loss = lossSeed
            g = wantedLevel(l, p, last)
        }
        lossSeedWeight = 30.0
        return g
    }

    /** Runs the peak stage over the look-ahead at gain [g] to see how much loudness it would take away. */
    private fun predictLoss(p: Int, last: Int, g: Double): Double {
        val trial = PeakControl(config.ceilingDbtp, true)
        var before = 0.0; var after = 0.0
        val first = p * BLOCKS
        for (k in first until (last + 1) * BLOCKS) {
            val r = trial.push(peaks[k % peaks.size], g)
            val block = k - 1 - PeakControl.LOOK
            if (block < first) continue
            val e = blockEnergy[block % peaks.size]
            before += e
            after += e * dbToGain(2 * r)
        }
        return if (after <= 0.0) 0.0 else min(MAX_LOSS, 10 * log10(before / after))
    }

    private fun wantedLevel(local: Double, p: Int, last: Int): Double {
        val contrast = local - programmeLufs(max(0, hop), last)
        return target + 3 * tanh(contrast / 5) - local + loss + caught + correction(p)
    }

    /** Offset that brings the integrated loudness back to target within a horizon that grows with the piece. */
    private fun correction(p: Int): Double {
        outGate.integrated()
        val n = outGate.gatedCount.toDouble()
        if (n < 10) return 0.0
        var horizon = max(80.0, n / 6)
        val total = config.totalFrames?.minus(config.startFrame) ?: if (ended) inputFrames else null
        if (total != null) horizon = min(horizon, total.toDouble() / HOP - p - TAIL).coerceAtLeast(30.0)
        val want = lufsToEnergy(target)
        val need = (want * (n + horizon) - outGate.gatedEnergy) / horizon
        return if (need <= 0) -4.5 else (10 * log10(need / want)).coerceIn(-4.5, 4.5)
    }

    private fun mayRise(p: Int, last: Int, local: Double): Boolean {
        val total = config.totalFrames?.minus(config.startFrame) ?: if (ended) inputFrames else Long.MAX_VALUE
        if (total - p.toLong() * HOP < TAIL.toLong() * HOP) return false
        val now = peakMoment(p - 10, p)
        if (now < local * 0.16) return false // 8 LU under the surroundings: a rest or a ring-out
        val ahead = peakMoment(p + 1, min(last, p + 20))
        if (last > p && ahead < now * 0.4) return false
        val first = if (resumed) -60 else 0
        return !(p - 40 >= first && now < peakMoment(p - 40, p - 25) * 0.56)
    }

    private fun peakMoment(from: Int, to: Int): Double {
        var m = 0.0
        for (h in from..to) if (h >= 0 || resumed) m = max(m, moment[at(h)])
        return m
    }

    /**
     * Catches a section that enters far louder than the leveler can follow at its slow pace:
     * one-second loudness more than 3 LU over target is turned down, ahead of time, and released at 1.5 dB/s.
     */
    private fun overshoot(p: Int, last: Int, g: Double): Double {
        var worst = 0.0
        for (c in p - 2..min(p + 5, last)) {
            var s = 0.0; var n = 0
            for (h in c - 4..min(c + 5, last)) if (h >= 0 || resumed) { s += energy[at(h)]; n++ }
            if (n > 0) worst = max(worst, s / n)
        }
        val excess = energyToLufs(worst) + g - loss - caught - (target + 2.0)
        val want = when { excess <= 0 -> 0.0; excess < 2 -> -excess * excess / 4; else -> -(excess - 1) }
        val r = over[at(p)]
        return if (want < r) max(want, r - 1.2) else min(want, r + 0.15)
    }

    private fun snapshot() = MasterState(
        frame = config.startFrame + hop.toLong() * HOP,
        gainDb = level[at(hop)], overshootDb = over[at(hop)], lossDb = loss,
        control = control.export().toList(),
        recent = (hop - 60 until hop).filter { it >= 0 || resumed }.map { moment[at(it)] },
        input = inGate.export(), output = outGate.export(), caught = listOf(level60, caught60),
    )

    /** State after the last emitted hop, for persisting. */
    fun exportState(): MasterState = snapshot()

    private companion object {
        const val SIZE = 512
        const val FAREWELL_SEC = 4.5
        const val FAREWELL_DB = 20.0
        const val MAX_LOOK = 120
        const val KEEP = BLOCKS - PeakControl.LOOK - 1
        const val UP_PER_HOP = 0.05
        const val MAX_LOSS = 12.0
        const val MAX_CAUGHT = 3.0
        /** Per hop; a minute ago counts a third. */
        const val MINUTE = 1 - 1.0 / 600
        const val CALM = 100
        const val SILENCE = 1.17e-7 // -70 LUFS
        /** Hops before the end in which nothing is turned up any more. */
        const val TAIL = 80
        /** A measured expectation counts like this many blocks (20 s) of programme. */
        const val HINT_WEIGHT = 200.0
    }
}
