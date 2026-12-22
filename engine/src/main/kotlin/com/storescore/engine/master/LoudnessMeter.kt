package com.storescore.engine.master

import com.storescore.engine.model.SAMPLE_RATE
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.tan

/** 100 ms: the step of BS.1770 gating blocks, and the control step of the whole mastering chain. */
internal const val HOP = SAMPLE_RATE / 10

internal fun energyToLufs(meanSquare: Double): Double = if (meanSquare <= 1e-15) -150.0 else -0.691 + 10.0 * log10(meanSquare)
internal fun lufsToEnergy(lufs: Double): Double = 10.0.pow((lufs + 0.691) / 10.0)
internal fun dbToGain(db: Double): Double = 10.0.pow(db / 20.0)

/** The BS.1770 K weighting (shelf, then high pass) for one interleaved stereo stream. */
internal class KWeighting {
    private val b0: Double; private val b1: Double; private val b2: Double; private val a1: Double; private val a2: Double
    private val c1: Double; private val c2: Double
    private val z = DoubleArray(8)

    init {
        // The standard only lists 48 kHz coefficients; these are the analogue prototypes behind them.
        var k = tan(PI * 1681.974450955533 / SAMPLE_RATE)
        var q = 0.7071752369554196
        val vh = 10.0.pow(3.999843853973347 / 20.0)
        val vb = vh.pow(0.4996667741545416)
        var a0 = 1.0 + k / q + k * k
        b0 = (vh + vb * k / q + k * k) / a0
        b1 = 2.0 * (k * k - vh) / a0
        b2 = (vh - vb * k / q + k * k) / a0
        a1 = 2.0 * (k * k - 1.0) / a0
        a2 = (1.0 - k / q + k * k) / a0
        k = tan(PI * 38.13547087602444 / SAMPLE_RATE)
        q = 0.5003270373238773
        a0 = 1.0 + k / q + k * k
        c1 = 2.0 * (k * k - 1.0) / a0
        c2 = (1.0 - k / q + k * k) / a0
    }

    /** Sum over both channels of the squared weighted signal. */
    fun energy(buf: FloatArray, offset: Int, frames: Int): Double = channel(buf, 2 * offset, frames, 0) + channel(buf, 2 * offset + 1, frames, 4)

    private fun channel(buf: FloatArray, start: Int, frames: Int, zi: Int): Double {
        var z0 = z[zi]; var z1 = z[zi + 1]; var z2 = z[zi + 2]; var z3 = z[zi + 3]
        val b0 = b0; val b1 = b1; val b2 = b2; val a1 = a1; val a2 = a2; val c1 = c1; val c2 = c2
        var sum = 0.0
        var i = start
        for (n in 0 until frames) {
            val x = buf[i].toDouble()
            i += 2
            val s = b0 * x + z0
            z0 = b1 * x - a1 * s + z1
            z1 = b2 * x - a2 * s
            val y = s + z2
            z2 = -2.0 * s - c1 * y + z3
            z3 = s - c2 * y
            sum += y * y
        }
        // Denormals make x86 and some ARM cores crawl during long silences.
        z[zi] = flush(z0); z[zi + 1] = flush(z1); z[zi + 2] = flush(z2); z[zi + 3] = flush(z3)
        return sum
    }

    private fun flush(v: Double) = if (v < 1e-25 && v > -1e-25) 0.0 else v

    fun reset() = z.fill(0.0)
}

@Serializable
data class GateState(val bins: List<Int> = emptyList(), val counts: List<Long> = emptyList(), val energies: List<Double> = emptyList())

/**
 * Gated mean over any number of 400 ms blocks in constant memory: blocks are sorted into 0.1 LU bins that keep their exact energy.
 * Only the decision at the relative gate is quantised, which moves the result by less than 0.01 LU on real programme.
 */
internal class GatedLoudness {
    private val counts = LongArray(BINS)
    private val energy = DoubleArray(BINS)
    private var total = 0L
    private var totalEnergy = 0.0

    fun add(meanSquare: Double) {
        val l = energyToLufs(meanSquare)
        if (l <= -70.0) return
        val b = ((l + 70.0) * 10.0).toInt().coerceIn(0, BINS - 1)
        counts[b]++
        energy[b] += meanSquare
        total++
        totalEnergy += meanSquare
    }

    /** Number and summed energy of the blocks above the relative gate, from the last [integrated] call. */
    var gatedCount = 0L; private set
    var gatedEnergy = 0.0; private set

    fun integrated(): Double {
        gatedCount = 0; gatedEnergy = 0.0
        if (total == 0L) return Double.NEGATIVE_INFINITY
        val gate = totalEnergy / total * 0.1
        var b = BINS - 1
        while (b >= 0) {
            val c = counts[b]
            if (c > 0L) {
                if (energy[b] / c <= gate) break
                gatedCount += c
                gatedEnergy += energy[b]
            }
            b--
        }
        return energyToLufs(gatedEnergy / gatedCount)
    }

    fun export(): GateState {
        val used = (0 until BINS).filter { counts[it] > 0 }
        return GateState(used, used.map { counts[it] }, used.map { energy[it] })
    }

    fun import(s: GateState) {
        reset()
        for (i in s.bins.indices) {
            counts[s.bins[i]] = s.counts[i]; energy[s.bins[i]] = s.energies[i]
            total += s.counts[i]; totalEnergy += s.energies[i]
        }
    }

    fun reset() { counts.fill(0); energy.fill(0.0); total = 0; totalEnergy = 0.0 }

    private companion object { const val BINS = 800 }
}

/** ITU-R BS.1770-4 / EBU R128 loudness of an interleaved 44.1 kHz stereo stream. */
class LoudnessMeter {
    private val filter = KWeighting()
    private val gate = GatedLoudness()
    private val hops = DoubleArray(30)
    private var hopCount = 0L
    private var filled = 0
    private var acc = 0.0

    /** Loudest short-term value so far. */
    var maxShortTerm = Double.NEGATIVE_INFINITY; private set

    fun process(buf: FloatArray, offset: Int, frames: Int) {
        var o = offset
        var left = frames
        while (left > 0) {
            val n = minOf(left, HOP - filled)
            acc += filter.energy(buf, o, n)
            o += n; left -= n; filled += n
            if (filled == HOP) {
                hops[(hopCount % 30).toInt()] = acc / HOP
                hopCount++
                acc = 0.0; filled = 0
                if (hopCount >= 4) gate.add(mean(4))
                if (hopCount >= 30) maxShortTerm = maxOf(maxShortTerm, shortTerm)
            }
        }
    }

    private fun mean(n: Int): Double {
        var s = 0.0
        for (i in 1..n) if (hopCount - i >= 0) s += hops[((hopCount - i) % 30).toInt()]
        return s / n
    }

    /** 400 ms window, updated every 100 ms. */
    val momentary: Double get() = energyToLufs(mean(4))
    /** 3 s window, updated every 100 ms. */
    val shortTerm: Double get() = energyToLufs(mean(30))
    /** Gated programme loudness; negative infinity while nothing passed the absolute gate. */
    val integrated: Double get() = gate.integrated()

    fun reset() {
        filter.reset(); gate.reset(); hops.fill(0.0); hopCount = 0; filled = 0; acc = 0.0
        maxShortTerm = Double.NEGATIVE_INFINITY
    }
}
