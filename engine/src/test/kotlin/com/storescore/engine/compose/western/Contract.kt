package com.storescore.engine.compose.western

import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Ring
import com.storescore.engine.model.*
import kotlin.math.abs

/** What every piece owes its listener, checked on the notes. Returns complaints, empty when all is well. */
internal object Contract {
    fun of(s: StyleSpec, seed: Long, sec: Int) = WesternComposer.compose(s, PieceRequest(s.id, seed, sec)) as WesternPiece

    fun check(p: WesternPiece): List<String> {
        val bad = ArrayList<String>(); val style = p.plan.style
        fun need(ok: Boolean, what: () -> String) { if (!ok) bad += what() }
        need(p.totalFrames == p.request.durationSec.toLong() * SAMPLE_RATE && p.sections.last().endFrame == p.totalFrames && p.sections[0].startFrame == 0L) { "length" }
        val quietDrums = setOf(DrumSound.HAT_CLOSED.ordinal, DrumSound.SNARE_GHOST.ordinal, DrumSound.TAMBOURINE.ordinal)
        val sounds = ArrayList<LongArray>(); var first = Long.MAX_VALUE; var end = 0L
        var lastAt = 0L; var lastPitch = 0f; val pitched = style.instruments.keys.any { it != Role.DRUMS && it != Role.PERC }
        val heard = HashMap<Role, Long>()
        for (x in p.sections) {
            if (x.index > 0) need(p.sections[x.index - 1].endFrame == x.startFrame) { "join ${x.index}" }
            val ev = p.events(x.index); need(ev.isNotEmpty()) { "section ${x.index} ${x.label} empty" }
            val bpm = x.bpm; need(if (style.bpmLow == style.bpmHigh && p.request.durationSec >= 45) abs(bpm - style.bpmLow) < 0.06 else p.request.durationSec < 45 || bpm >= style.bpmLow * 0.985 && bpm <= style.bpmHigh * 1.015) { "tempo $bpm for ${style.bpmLow}..${style.bpmHigh}" }
            var prev = 0L
            for (e in ev) {
                need(e.role in style.instruments) { "role ${e.role}" }
                need(e.start >= prev && e.start >= x.startFrame && e.start < x.endFrame && e.end <= p.totalFrames && e.frames > 0) { "event time in ${x.index} ${e.role}" }; prev = e.start
                need(e.velocity in 0.02f..1f) { "velocity ${e.velocity}" }
                heard.putIfAbsent(e.role, e.start); first = minOf(first, e.start)
                if (e.role == Role.DRUMS || e.role == Role.PERC) { need(e.pitch.toInt() in DrumSound.entries.indices) { "drum" }; if (e.role == Role.DRUMS && e.velocity > 0.28 && (style.energy > 0.5f || e.pitch.toInt() !in quietDrums)) sounds.add(longArrayOf(e.start, e.start + SAMPLE_RATE * 16 / 100)); end = maxOf(end, e.end); continue }
                need(e.pitch in 24f..102f) { "pitch ${e.role} ${e.pitch}" }
                need(e.frames < SAMPLE_RATE * 20) { "held ${e.frames / SAMPLE_RATE}s" }
                if (e.start >= lastAt) { lastAt = e.start; lastPitch = e.pitch }
                end = maxOf(end, e.end)
                val held = e.frames.toDouble() / SAMPLE_RATE * (if (e.articulation == Articulation.STACCATO) 0.55 else 1.0)
                val ring = if (e.articulation == Articulation.TREMOLO) held else minOf(held + 0.05, Ring.of(style.instruments.getValue(e.role), e.pitch.toDouble()) * (0.65 + 0.8 * e.velocity).coerceAtMost(1.15))
                sounds.add(longArrayOf(e.start, e.start + (ring * SAMPLE_RATE).toLong()))
            }
        }
        need(first < SAMPLE_RATE / 2) { "starts after ${first / 44100.0}s" }
        if (pitched) {
            val pc = Math.floorMod(Math.round((lastPitch - p.plan.sections.last().tonic) * 100).toInt(), 1200); need(pc < 5 || pc > 1195) { "ends on $lastPitch, tonic ${p.plan.sections.last().tonic}" }
            need(p.totalFrames - end in SAMPLE_RATE / 3..SAMPLE_RATE * 3L) { "last sound %.2f s before the end".format((p.totalFrames - end) / 44100.0) }
            sounds.sortBy { it[0] }; var e = 0L; var worst = 0L; var at = 0L; val close = p.plan.sections.last().closeFrame
            for (s in sounds) { if (s[0] - e > worst && s[0] <= close + 2000) { worst = s[0] - e; at = e }; e = maxOf(e, s[1]) }
            need(worst <= SAMPLE_RATE * 0.55) { "silence %.2f s at %.1f".format(worst / 44100.0, at / 44100.0) }
        }
        if (p.request.durationSec >= 60) for (r in style.instruments.keys) {
            val refrain = p.sections.firstOrNull { it.label == "Chorus" }?.endFrame ?: 0L
            need((heard[r] ?: Long.MAX_VALUE) <= maxOf(45L * SAMPLE_RATE, refrain)) { "$r first heard at ${heard[r]?.let { it / SAMPLE_RATE }}" }
        }
        if (p.request.durationSec in 15..599) p.plan.band.leader?.takeIf { it != Role.BASS }?.let {
            val t = p.plan.sections.filter { x -> x.tune != null }.minOfOrNull { x -> val r = x.tune; p.events(x.index).firstOrNull { it.role == r }?.start ?: Long.MAX_VALUE } ?: Long.MAX_VALUE
            need(t <= SAMPLE_RATE * 10L) { "tune after ${t / SAMPLE_RATE}s" }
        }
        return bad
    }

    @JvmStatic fun main(a: Array<String>) {
        val n = a[0].toInt(); val secs = a[1].split(",").map { it.toInt() }
        val tally = HashMap<String, Int>(); var total = 0; val shown = HashMap<String, Int>(); val t0 = System.nanoTime()
        for ((i, s) in com.storescore.engine.catalog.Styles.all.withIndex()) if (i % n == 0 && s.category != StyleCategory.MIDDLE_EASTERN && s.category != StyleCategory.HASIDIC) for (d in secs) {
            total++
            val c = try { check(of(s, 100L + i, d)) } catch (t: Throwable) { listOf("threw $t ${t.stackTrace.take(3)}") }
            for (x in c.map { it.replace(Regex("[-0-9.]+"), "#").take(60) }.distinct()) tally.merge(x, 1, Int::plus)
            for (x in c) { val k = x.replace(Regex("[-0-9.]+"), "#").take(40); if (shown.merge(k, 1, Int::plus)!! <= 4) println("${s.id} seed ${100 + i} $d: $x") }
        }
        println("$total pieces in ${(System.nanoTime() - t0) / 1000000} ms"); tally.entries.sortedByDescending { it.value }.take(40).forEach { println("${it.value} ${it.key}") }
    }
}
