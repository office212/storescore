package com.storescore.engine.compose.western

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.Balance
import com.storescore.engine.master.LoudnessMeter
import com.storescore.engine.model.*
import com.storescore.engine.synth.SynthRendererFactory
import java.util.concurrent.Executors
import kotlin.math.log10
import kotlin.math.pow

/**
 * Levels of the parts, measured on the unmastered sound of every role alone, in windows of 0.4 s.
 * `levels`: how loud each instrument comes out when it plays what is written for a role, for the table in Balance.
 * `check [every] [seconds] [ids]`: whoever has the tune against everybody else, while he sounds (within 15 dB of his loudest).
 */
internal object BalanceTool {
    private const val HOP = SAMPLE_RATE / 10

    /** Momentary loudness every 100 ms of one role alone. */
    private fun curve(p: Piece, role: Role): DoubleArray {
        val a = SynthRendererFactory.create(p, MixerState(Role.entries.filter { it != role }.associateWith { PartMix(mute = true) }), 0)
        val meter = LoudnessMeter(); val b = FloatArray(2 * HOP)
        return DoubleArray((p.totalFrames / HOP).toInt()) { var n = 0; while (n < HOP) { val g = a.render(b, n, HOP - n); if (g <= 0) break; n += g }; b.fill(0f, 2 * n); meter.process(b, 0, HOP); meter.momentary }
    }
    private fun power(x: Double) = 10.0.pow(x / 10)
    private fun List<Double>.at(q: Double) = sorted().let { it[(it.size * q).toInt().coerceAtMost(it.size - 1)] }
    /** Mean loudness while it sounds, without the gain the mix gives it. */
    private fun level(x: DoubleArray, gain: Float): Double? { val top = x.max(); if (top < -80) return null; return 10 * log10(x.filter { it > top - 15 }.map(::power).average()) - gain }

    private fun <T> parallel(l: List<T>, f: (T) -> String?) {
        val pool = Executors.newFixedThreadPool(2); val r = l.map { x -> pool.submit<String?> { try { f(x) } catch (t: Throwable) { "FAILED $x $t" } } }; r.forEach { it.get()?.let(::println) }; pool.shutdown()
    }

    private val western = Styles.all.filter { it.category != StyleCategory.MIDDLE_EASTERN && it.category != StyleCategory.HASIDIC }

    private fun levels() {
        val info = com.storescore.engine.synth.SynthBank.all.filter { !it.kit }
        val bases = listOf("cafe-morning", "bossa-cafe", "campfire", "lobby-piano", "window-house", "quiet-strings", "sunday-loop", "vienna-waltz").mapNotNull { id -> western.firstOrNull { it.id == id } }
        println("bases ${bases.map { it.id }}")
        val jobs = listOf(Role.LEAD, Role.CHORDS, Role.BASS, Role.PAD).flatMap { r -> info.map { r to it } }.filter { (r, i) -> when (r) { Role.BASS -> i.low <= 40; Role.CHORDS -> Player(i.id).polyphonic; Role.PAD -> i.sustained && Player(i.id).polyphonic; else -> true } }
        parallel(jobs) { (r, i) ->
            val l = bases.filter { r in it.instruments }.take(if (r == Role.LEAD) 4 else 3).mapIndexedNotNull { k, s ->
                val t = s.copy(id = s.id + "-" + i.id, instruments = s.instruments + (r to i.id)); val p = Contract.of(t, 3L + k, 40)
                level(curve(p, r), p.parts.first { it.role == r }.gainDb)
            }
            if (l.isEmpty()) null else "%s %s %.1f  %s".format(r, i.id, l.average(), l.joinToString(" ") { "%.0f".format(it) })
        }
    }

    private fun check(every: Int, sec: Int, ids: List<String>) {
        val l = if (ids.isEmpty()) western.filter { it.instruments.keys.any { r -> r != Role.LEAD } && it.instruments.keys.any { r -> r == Role.LEAD } }.filterIndexed { i, _ -> i % every == every / 3 } else ids.map(Styles::get)
        val med = java.util.Collections.synchronizedList(ArrayList<Double>()); val all = java.util.Collections.synchronizedList(ArrayList<Double>()); val other = java.util.Collections.synchronizedList(ArrayList<Double>())
        parallel(l) { s ->
            val p = Contract.of(s, 1, sec); val c = s.instruments.keys.associateWith { curve(p, it) }
            val d = ArrayList<Double>()
            for (r in c.keys) {
                val mine = p.plan.sections.filter { it.tune == r }; if (mine.isEmpty()) continue
                val on = c.getValue(r).indices.filter { i -> mine.any { (i - 3L) * HOP >= it.startFrame && (i + 1L) * HOP <= it.endFrame } }; if (on.isEmpty()) continue
                val top = on.maxOf { c.getValue(r)[it] }
                val here = on.filter { c.getValue(r)[it] > top - 15 }.map { i -> c.getValue(r)[i] - 10 * log10(1e-9 + c.entries.sumOf { (k, v) -> if (k == r) 0.0 else power(v[i]) }) }.filter { it < 60 }
                d += here; if (r != Role.LEAD) other += here
            }
            if (d.size < 20) null else { med += d.at(0.5); all += d; "%6.1f %6.1f  %s %s".format(d.at(0.5), d.at(0.1), s.id, c.entries.joinToString(" ") { (r, v) -> "$r=${s.instruments[r]}%.1f".format(level(v, 0f) ?: -99.0) }) + " | ${s.accomp} ${s.bass} ${s.rhythm} ${s.melody} ${s.energy} " + p.parts.joinToString(" ") { "${it.role}:%.1f".format(it.gainDb) } }
        }
        println("%d styles, middle: median %.1f, lowest tenth %.1f, highest tenth %.1f; all windows: lowest tenth %.1f".format(med.size, med.at(0.5), med.at(0.1), med.at(0.9), all.at(0.1)))
        if (other.isNotEmpty()) println("while another than LEAD has the tune: median %.1f, lowest tenth %.1f".format(other.at(0.5), other.at(0.1)))
    }

    /** The quietest half seconds of a finished, mastered piece, as DropoutHeavyTest hears it: `quiet id seed seconds [id seed seconds ...]`. */
    private fun quiet(l: List<List<String>>) = parallel(l) { (id, seed, sec) ->
        val p = Contract.of(Styles.get(id), seed.toLong(), sec.toInt()); val src = com.storescore.engine.tools.mastered(p); val hop = SAMPLE_RATE / 20; val b = FloatArray(2 * hop)
        val e = DoubleArray((p.totalFrames / hop).toInt()) { var n = 0; while (n < hop) { val g = src.render(b, n, hop - n); if (g <= 0) break; n += g }; var s = 0.0; for (x in b) s += x * x; s / b.size }
        val close = (p.events(p.sections.lastIndex).maxOf { it.start } / hop).toInt() - 10
        val w = (20 until close).map { i -> i to 10 * log10((0 until 10).sumOf { e[i + it] } / 10 + 1e-12) }.sortedBy { it.second }
        val picks = ArrayList<Pair<Int, Double>>(); for (x in w) { if (picks.none { kotlin.math.abs(it.first - x.first) < 40 }) picks += x; if (picks.size == 4) break }
        "$id $seed $sec: " + picks.joinToString("; ") { (i, db) -> "%.1f dB at %.1f s (%s)".format(db, i / 20.0, p.sections.last { it.startFrame <= i.toLong() * hop }.let { it.label + " " + p.plan.sections[it.index].texture + " " + p.plan.sections[it.index].roles }) } +
            "\n   around the first: " + p.sections.flatMap { p.events(it.index) }.filter { it.start / hop in picks[0].first - 80..picks[0].first + 20 }.joinToString(" ") { "${it.role}@%.2f:%.0f/%.1fs v%.2f".format(it.start / 44100.0, it.pitch, it.frames / 44100.0, it.velocity) }
    }

    /** One held note of every third pitch: loudest 0.1 s, and seconds until it has fallen below -45 dBFS, at three strengths. */
    private fun ring(ids: List<String>) = parallel(ids) { id ->
        val v = com.storescore.engine.compose.Ranges.voice(id)
        "$id " + (v.lo.toInt()..v.hi.toInt() step 3).joinToString(" ") { pitch -> "$pitch:" + listOf(0.25f, 0.45f, 0.65f).joinToString("/") { vel ->
            val piece = object : Piece {
                override val request = PieceRequest("x", 1, 7); override val title = L10n("", ""); override val totalFrames = 7L * SAMPLE_RATE
                override val parts = listOf(PartSpec(Role.LEAD, id, 0f, 0f, 0f)); override val space = 0f
                override val sections = listOf(SectionInfo(0, 0, totalFrames, 0, "A", 80f, 0.5f, 60))
                override fun events(index: Int) = listOf(NoteEvent(Role.LEAD, 0, 6 * SAMPLE_RATE, pitch.toFloat(), vel))
            }
            val src = SynthRendererFactory.create(piece, MixerState(), 0); val b = FloatArray(2 * HOP)
            var last = 0
            for (k in 0 until 60) { var f = 0; while (f < HOP) { val n = src.render(b, f, HOP - f); if (n == 0) break; f += n }; if (10 * log10(b.sumOf { (it * it).toDouble() } / b.size + 1e-12) > -45) last = k + 1 }
            "%.1f".format(last / 10.0)
        } }
    }

    @JvmStatic fun main(a: Array<String>) { if (a[0] == "ring") ring(a.drop(1)) else if (a[0] == "quiet") quiet(a.drop(1).chunked(3)) else if (a[0] == "levels") levels() else check(a.getOrElse(1) { "41" }.toInt(), a.getOrElse(2) { "60" }.toInt(), a.getOrNull(3)?.split(",").orEmpty()); System.exit(0) }
}
