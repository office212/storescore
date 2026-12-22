package com.storescore.engine.compose

import com.storescore.engine.model.*
import kotlin.math.abs

/** Harmony instruments. Every [AccompId] is its own way of moving a chord through the metre, in any metre. */
internal class Accompaniment(private val c: SectionContext, private val role: Role) {
    private val v = c.voice(role)
    private val g = c.groove
    private val rng = c.rng("accomp-$role")
    private val theme = c.themeRng("accomp-$role")
    private val out = ArrayList<Note>()
    /** Somebody else has the ground, or the section does without one. */
    private val hasBass = c.has(Role.BASS) || c.plan.still
    private val classical = c.style.harmony in setOf(HarmonyId.CLASSICAL_FUNCTIONAL, HarmonyId.BAROQUE_SEQUENCE, HarmonyId.ROMANTIC, HarmonyId.HOLIDAY, HarmonyId.ITALIAN)
    private val rich = c.harmony.spans.any { it.chord.tones.size >= 4 }
    private val jazzy = c.style.harmony in setOf(HarmonyId.JAZZ_FUNCTIONAL, HarmonyId.JAZZ_MODAL, HarmonyId.BOSSA, HarmonyId.LOFI_LOOP, HarmonyId.SOUL_7THS, HarmonyId.GOSPEL, HarmonyId.FUNK_VAMP, HarmonyId.HOUSE_VAMP)
    private val guitar = c.style.instruments[role].orEmpty().let { it.contains("guitar") || it.contains("ukulele") || it.contains("oud") || it.contains("bouzouki") || it.contains("banjo") || it.contains("mandolin") }
    private val voices = if (c.plan.still) 2 else if (c.world == HarmonicWorld.MONODIC) 3 else if (role == Role.PAD) (if (rich) 4 else 3) else if (guitar) 4 else if (rich) 4 else 3
    private val book: List<DoubleArray> = Voicer(c.plan.tonic, v.lo, v.hi, classical, open = role == Role.PAD).let { vo -> c.harmony.spans.map { vo.next(it.chord, voices, hasBass && jazzy) } }
    private val base = (if (role == Role.PAD) 0.4 else if (role == Role.ARP) 0.44 else 0.48) * c.dynamic * (if (c.tune.isEmpty()) 1.12 else 1.0)
    private val sync = c.style.harmony in setOf(HarmonyId.BOSSA, HarmonyId.JAZZ_FUNCTIONAL, HarmonyId.LATIN_MONTUNO, HarmonyId.FUNK_VAMP, HarmonyId.HOUSE_VAMP, HarmonyId.SOUL_7THS, HarmonyId.POP_DIATONIC, HarmonyId.GOSPEL)

    /** The voicing sounding at [q]; an off-beat hit just before a change already plays the coming chord in syncopated styles. */
    private fun at(q: Double): DoubleArray {
        val i = c.harmony.index(q)
        val s = c.harmony.spans[i]
        if (sync && i + 1 < book.size && s.end - q <= 0.5 + 1e-6 && q - Math.floor(q) > 0.2) return book[i + 1]
        return book[i]
    }

    private fun hit(q: Double, dur: Double, notes: DoubleArray, vel: Double, strum: Double = 0.0, art: Articulation = Articulation.NORMAL) {
        if (q >= c.bodyQ - 1e-6 || q < 0) return
        val n = notes.size
        for (i in 0 until n) {
            val order = if (strum >= 0) i else n - 1 - i
            // Outer voices speak, inner voices support.
            val weight = if (i == n - 1) 1.0 else if (i == 0) 0.94 else 0.85
            out.add(Note(role, q, dur, notes[i], vel * weight, art, shift = order * abs(strum)))
        }
    }

    private fun one(q: Double, dur: Double, pitch: Double, vel: Double, art: Articulation = Articulation.NORMAL) { if (q < c.bodyQ - 1e-6 && q >= 0) out.add(Note(role, q, dur, pitch, vel, art)) }

    private val roll = if (v.decays) (if (guitar) 0.018 else 0.007) else 0.0

    /** A low root for players who have no bassist. */
    private fun low(q: Double, fifth: Boolean = false): Double {
        val ch = c.harmony.at(q)
        val pc = if (fifth && ch.has(ch.root + 700)) ch.root + 700 else ch.bass
        return fold(c.plan.tonic + pc / 100.0, maxOf(36.0, v.lo - 12), maxOf(47.0, v.lo + 1))
    }

    fun write(): List<Note> {
        val style = c.style
        val own = c.accomp
        if (c.plan.texture == Texture.DUET && c.tune.isNotEmpty() && c.world != HarmonicWorld.MONODIC && !c.plan.still) { line(); return finish() }
        val figural = own in setOf(AccompId.ARP_UP, AccompId.ARP_WAVE, AccompId.ALBERTI, AccompId.BROKEN_TENTHS, AccompId.FINGERPICK, AccompId.MUSIC_BOX_FIGURE, AccompId.OSTINATO, AccompId.MONTUNO)
        val id = when (role) {
            Role.PAD -> if (c.plan.still) own else if (own == AccompId.TREMOLO_BED && Role.CHORDS !in style.instruments) own else if (c.world == HarmonicWorld.MONODIC) AccompId.DRONE else AccompId.SUSTAINED
            Role.ARP -> if (figural) own else when {
                c.world == HarmonicWorld.MONODIC -> AccompId.OSTINATO
                g.compound || g.barQ == 3.0 -> AccompId.ARP_WAVE
                style.harmony == HarmonyId.MINIMALIST || style.harmony == HarmonyId.SYNTHWAVE || style.harmony == HarmonyId.HOUSE_VAMP -> AccompId.OSTINATO
                style.harmony == HarmonyId.CLASSICAL_FUNCTIONAL -> AccompId.ALBERTI
                style.harmony == HarmonyId.COUNTRY || style.harmony == HarmonyId.FOLK_SIMPLE -> AccompId.FINGERPICK
                else -> if (theme.chance(0.5f)) AccompId.ARP_UP else AccompId.ARP_WAVE
            }
            // When a separate part already carries the figure, chords step back and hold.
            else -> if (figural && c.has(Role.ARP)) (if (v.decays) AccompId.BLOCK_SOFT else AccompId.SUSTAINED) else own
        }
        play(id)
        return finish()
    }

    /** Just enough harmony under a tune played on the same instrument. */
    fun shell(): List<Note> {
        for ((i, s) in c.harmony.spans.withIndex()) {
            var q = s.start
            while (q < s.end - 0.4) {
                val end = minOf(s.end, nextBar(q))
                if (!hasBass) one(q, end - q, low(q), base * 0.8)
                val ch = book[i].let { if (it.size > 2) it.copyOf(it.size - 1) else it }
                val top = c.tune.filter { it.at < end && it.at + it.dur > q }.minOfOrNull { it.pitch } ?: 200.0
                val under = ch.filter { it < top - 2 }.toDoubleArray()
                if (under.isNotEmpty()) hit(q + (if (hasBass || g.groups.size < 2) 0.0 else g.starts[1].coerceAtMost(1.0)), (end - q) * 0.8, under, base * 0.7, roll)
                q = end
            }
        }
        return finish()
    }

    private fun nextBar(q: Double) = (Math.floor(q / c.barQ + 1e-6) + 1) * c.barQ

    private fun finish(): List<Note> {
        // One string or key sounds one note: a restrike ends the old one.
        out.sortBy { it.at }
        val sounding = HashMap<Int, Note>()
        for (n in out) {
            val k = Math.round(n.pitch * 4).toInt()
            sounding[k]?.let { if (it.at + it.dur > n.at) it.dur = maxOf(0.05, n.at - it.at - 0.01) }
            sounding[k] = n
        }
        return out.filter { it.dur > 0.06 }
    }

    private inline fun bars(f: (bar: Int, start: Double) -> Unit) { for (b in 0 until c.plan.bars) f(b, b * c.barQ) }
    private inline fun groups(f: (bar: Int, start: Double, len: Double, index: Int) -> Unit) = bars { b, st -> Profiles.segments(g, st, st + c.barQ).forEachIndexed { i, s -> f(b, s.first, s.second - s.first, i) } }

    /** Note value of running figures: whatever comes out at three to five notes a second. */
    private val unit: Double get() = if (g.id.unit == 8) 0.5 else if (c.qSec * 0.5 > (if (c.plan.summit) 0.34 else 0.42)) 0.25 else if (c.qSec * 0.5 < 0.165) 1.0 else 0.5

    private fun sustained(vel: Double, art: Articulation = Articulation.NORMAL) {
        val maxHold = (if (v.decays) 3.4 else 9.0) / c.qSec
        val held = HashMap<Int, Note>()
        for ((i, s) in c.harmony.spans.withIndex()) {
            var q = s.start
            while (q < s.end - 0.3) {
                val end = if (s.end - q > maxHold) minOf(s.end, maxOf(nextBar(q), Math.floor((q + maxHold) / c.barQ) * c.barQ)) else s.end
                val now = HashMap<Int, Note>()
                val soft = if (q > s.start) 0.85 else 1.0
                book[i].forEachIndexed { k, p ->
                    val key = Math.round(p * 4).toInt()
                    val old = held[key]
                    // Common tones are held through the change, which is what makes a pad breathe instead of pump.
                    if (old != null && !v.decays && (old.dur + end - q) < maxHold && abs(old.at + old.dur - q) < 1e-6) { old.dur += end - q; now[key] = old }
                    else { val n = Note(role, q, end - q, p, vel * soft * (if (k == 0) 0.95 else if (k == book[i].size - 1) 1.0 else 0.86), art, shift = k * (if (v.decays) 0.012 else 0.02)); out.add(n); now[key] = n }
                }
                held.clear(); held.putAll(now)
                q = end
            }
        }
    }

    private fun play(id: AccompId) {
        val thin = c.plan.level < 0.3
        when (id) {
            // Harmony is only hinted: one quiet open sonority at each phrase and each new chord on a bar line of it.
            AccompId.NONE -> for (p in 0 until c.plan.phrases) { val q = c.phraseStart(p); hit(q, minOf(c.phraseQ, 4 / c.qSec), book[c.harmony.index(q)].let { doubleArrayOf(it.first(), it.last()) }, base * 0.7, 0.03) }
            AccompId.SUSTAINED -> { sustained(base * 0.92); if (role == Role.CHORDS && !hasBass && v.decays) lowRoots() }
            AccompId.DRONE -> drone()
            AccompId.TREMOLO_BED -> sustained(base * 0.85, Articulation.TREMOLO)
            AccompId.BLOCK_SOFT -> {
                val second = theme.chance(0.6f)
                bars { b, st ->
                    val seg = Profiles.segments(g, st, st + c.barQ)
                    if (!hasBass) one(st, c.barQ * 0.95, low(st), base * 0.85)
                    val changes = c.harmony.spans.filter { it.start > st + 1e-6 && it.start < st + c.barQ - 1e-6 }.map { it.start }
                    val hits = (listOf(st) + changes + (if (second && !thin && changes.isEmpty() && c.barQ * c.qSec > 1.7) listOf(seg.getOrNull(1)?.first ?: (st + g.split)) else emptyList())).distinct().sorted()
                    for ((i, q) in hits.withIndex()) { val end = hits.getOrNull(i + 1) ?: (st + c.barQ); hit(q, (end - q) * 0.96, at(q), base * (if (i == 0) 0.95 else 0.78) * (if (b % 2 == 0) 1.0 else 0.95), roll * 1.5) }
                }
            }
            AccompId.BLOCK_RHYTHMIC -> bars { b, st ->
                if (!hasBass) one(st, c.barQ * 0.6, low(st), base * 0.9)
                val idx = g.comp.indices.filter { g.comp[it] > 0 }
                for ((i, k) in idx.withIndex()) {
                    if (thin && i > 1) break
                    if (g.comp[k] <= 5 && rng.chance(0.12f)) continue
                    val next = (idx.getOrNull(i + 1) ?: g.steps) - k
                    hit(st + k * 0.25, minOf(next * 0.25 * 0.8, 1.3), at(st + k * 0.25), base * (0.6 + g.comp[k] * 0.06), if (i % 2 == 0) roll else -roll, if (next <= 2) Articulation.STACCATO else Articulation.NORMAL)
                }
                // Every fourth bar pushes into the next with one extra off-beat.
                if (b % 4 == 3 && !thin && rng.chance(0.5f)) hit(st + c.barQ - 0.5, 0.35, at(st + c.barQ - 0.5), base * 0.75, roll, Articulation.STACCATO)
            }
            AccompId.ARP_UP -> arpeggio(up = true, thin = thin)
            AccompId.ARP_WAVE -> arpeggio(up = false, thin = thin)
            AccompId.ALBERTI -> groups { _, st, len, _ ->
                val u = if (len == 1.5 || len == 3.0) 0.5 else unit.coerceAtMost(0.5)
                val n = Math.round(len / u).toInt()
                val figure = if (n % 3 == 0 && u == 0.5) intArrayOf(0, 1, 2) else intArrayOf(0, 2, 1, 2)
                for (i in 0 until n) { val q = st + i * u; val ch = at(q); one(q, u * (if (i % figure.size == 0) 2.0 else 1.1), ch[figure[i % figure.size].coerceAtMost(ch.size - 1)], base * (if (i == 0) 0.95 else if (figure[i % figure.size] == 0) 0.82 else 0.66)) }
            }
            AccompId.BROKEN_TENTHS -> groups { _, st, len, i ->
                val ch = c.harmony.at(st); val root = low(st)
                val third = ch.third ?: 700
                val tones = doubleArrayOf(root, root + 7.0.let { f -> if (ch.has(ch.root + 700)) f else if (ch.has(ch.root + 600)) 6.0 else 12.0 }, root + 12 + third / 100.0, root + 12 + (if (ch.has(ch.root + 700)) 7 else 12))
                val u = if (len % 1.5 == 0.0) 0.5 else if (len * c.qSec / 4 > 0.2) len / 4 else len / 2
                val order = if (i % 2 == 0) intArrayOf(0, 1, 2, 1, 2, 1) else intArrayOf(1, 2, 3, 2, 1, 2)
                var k = 0; var q = st
                while (q < st + len - 1e-6) { val o = order[k % 6]; if (!(hasBass && o == 0 && role == Role.CHORDS && i > 0)) one(q, st + len - q + (if (k < 2) 0.4 else 0.0), tones[o], base * (if (k == 0) 0.95 else 0.7 + 0.05 * o)); q += u; k++ }
            }
            AccompId.STRUM_FOLK -> bars { b, st ->
                var i = 0
                for ((a, e) in Profiles.segments(g, st, st + c.barQ)) {
                    one(a, 1.0, if (hasBass) at(a)[0] - (if (at(a)[0] - 12 >= 40) 12 else 0) else low(a, i % 2 == 1), base * 0.95)
                    var q = a + (if (e - a == 1.5) 0.5 else 1.0)
                    while (q < e - 1e-6) {
                        hit(q, 0.8, at(q), base * 0.9, 0.012)
                        if (!thin && e - a != 1.5 && (b + i) % 2 == 0 || c.plan.level > 0.6) hit(q + 0.5, 0.45, at(q + 0.5).let { it.copyOfRange(it.size / 2, it.size) }, base * 0.62, -0.01)
                        q += 1.0
                    }
                    i++
                }
            }
            AccompId.STRUM_POP -> {
                val pat = theme.pick(listOf(intArrayOf(0, 4, 6, 10, 12, 14), intArrayOf(0, 6, 8, 12, 14), intArrayOf(0, 3, 6, 8, 11, 14), intArrayOf(0, 4, 7, 10, 12)))
                bars { b, st ->
                    if (!hasBass) one(st, 1.0, low(st), base * 0.85)
                    for ((i, k) in pat.withIndex()) { val q = st + k * 0.25; if (q >= st + c.barQ - 1e-6 || (thin && i % 2 == 1) || (i > 1 && rng.chance(0.08f))) continue; hit(q, 0.9, at(q), base * (if (k % 8 == 0) 0.98 else if (k % 4 == 0) 0.86 else 0.68), if (k % 4 < 2) 0.011 else -0.009) }
                    if (b % 4 == 3) hit(st + c.barQ - 0.25, 0.25, at(st + c.barQ - 0.25), base * 0.55, -0.008)
                }
            }
            AccompId.FINGERPICK -> {
                val fingers = theme.pick(listOf(intArrayOf(3, 2, 3, 1), intArrayOf(2, 3, 1, 3), intArrayOf(1, 3, 2, 3), intArrayOf(3, 1, 2, 1)))
                bars { b, st ->
                    var i = 0; var q = st
                    val thumb = if (g.id.unit == 8) 1.5 else 1.0
                    while (q < st + c.barQ - 1e-6) {
                        val ch = at(q)
                        one(q, thumb * 1.1, low(q, i % 2 == 1).let { if (hasBass) it + (if (it + 12 < ch[0]) 12 else 0) else it }, base * (if (i == 0) 0.92 else 0.76))
                        if (thumb == 1.5) { one(q + 0.5, 1.0, ch[1.coerceAtMost(ch.size - 1)], base * 0.68); one(q + 1.0, 0.8, ch.last(), base * 0.75) }
                        else { if (!thin || i % 2 == 0) one(q + 0.5, 1.2, ch[fingers[(i + b) % 4].coerceAtMost(ch.size - 1)], base * 0.74); if (i % 4 == 0 || (i % 4 == 2 && rng.chance(0.3f))) one(q, 1.4, ch.last(), base * 0.85) }
                        q += thumb; i++
                    }
                }
            }
            AccompId.JAZZ_COMP -> {
                val vocab = arrayOf(
                    doubleArrayOf(0.0, 0.7, 1.5, 0.4), doubleArrayOf(1.5, 0.5, 3.5, 0.9), doubleArrayOf(0.0, 2.6), doubleArrayOf(1.0, 0.35, 2.5, 0.6), doubleArrayOf(0.5, 0.4, 2.0, 1.2),
                    doubleArrayOf(0.0, 1.2, 2.5, 0.35), doubleArrayOf(2.0, 0.4, 3.5, 0.8), doubleArrayOf(1.5, 1.8), doubleArrayOf(), doubleArrayOf(0.0, 0.4, 1.5, 0.4, 3.0, 0.6),
                )
                var prevIdx = -1
                bars { b, st ->
                    var k = if (b % 4 == 0) intArrayOf(0, 2, 5)[rng.nextInt(3)] else rng.nextInt(if (thin) 9 else 10)
                    if (k == prevIdx) k = (k + 1) % 8
                    if (k == 8 && !hasBass && !c.has(Role.PAD)) k = 2
                    prevIdx = k
                    if (!hasBass) one(st, 1.6, low(st), base * 0.75)
                    val pat = vocab[k]
                    var i = 0
                    while (i < pat.size) { if (pat[i] < c.barQ) { val q = st + pat[i]; hit(q, pat[i + 1], at(q), base * rng.range(0.78f, 1.0f), 0.006, if (pat[i + 1] <= 0.4) Articulation.STACCATO else Articulation.NORMAL) }; i += 2 }
                    for (s in c.harmony.spans) if (s.start > st + 0.1 && s.start < st + c.barQ - 0.1 && pat.isNotEmpty() && (0 until pat.size step 2).none { abs(st + pat[it] - s.start) < 0.6 }) hit(s.start, 0.8, at(s.start), base * 0.85, 0.006)
                }
            }
            AccompId.STRIDE -> bars { _, st ->
                var i = 0
                for ((a, e) in Profiles.segments(g, st, st + c.barQ)) {
                    one(a, 0.9, low(a, i % 2 == 1), base * (if (hasBass) 0.6 else 1.0))
                    var q = a + (if (e - a == 1.5) 0.5 else 1.0)
                    while (q < e - 1e-6) { hit(q, 0.55, at(q), base * 0.78, 0.004, Articulation.STACCATO); q += if (e - a == 1.5) 0.5 else 1.0 }
                    i++
                }
            }
            AccompId.BOSSA_GUITAR -> {
                val pats = listOf(doubleArrayOf(0.0, 1.5, 2.5, 4.0, 5.0, 6.5), doubleArrayOf(0.5, 1.5, 3.0, 4.5, 5.5, 7.0), doubleArrayOf(0.0, 1.0, 2.5, 3.5, 5.0, 6.5))
                val pat = theme.pick(pats)
                bars { b, st ->
                    if (!hasBass) { one(st, 1.4, low(st), base * 0.95); if (c.barQ >= 4) one(st + 2, 1.4, low(st + 2, true), base * 0.85) }
                    for (x in pat) { val local = if (c.barQ == 4.0) x - (b % 2) * 4.0 else x * c.barQ / 8.0 * 2 - (b % 2) * c.barQ; if (local < 0 || local >= c.barQ - 1e-6) continue; val q = st + Math.round(local * 2) / 2.0; if (rng.chance(0.07f)) continue; hit(q, 0.7, at(q).let { if (it.size > 3) it.copyOfRange(it.size - 3, it.size) else it }, base * (if (local % 1.0 < 0.1) 0.82 else 0.92), 0.004) }
                }
            }
            AccompId.SKANK -> groups { _, st, len, i ->
                var q = st + (if (len == 1.5) 1.0 else if (len == 1.0) 0.5 else 1.0)
                while (q < st + len - 1e-6) { hit(q, 0.22, at(q), base * (if (i % 2 == 0) 0.95 else 1.02), 0.006, Articulation.STACCATO); if (c.style.energy > 0.55f && len >= 2 && rng.chance(0.4f)) hit(q + 0.25, 0.15, at(q), base * 0.55, -0.005, Articulation.STACCATO); q += 2.0 }
            }
            AccompId.MONTUNO -> {
                // Two bars: one on the beat, then everything lands between them.
                val a = doubleArrayOf(0.0, 1.0, 1.5, 2.5, 3.5, 4.5, 5.5, 6.5, 7.5)
                bars { b, st -> for ((i, x) in a.withIndex()) {
                    val local = x - (b % 2) * 4.0
                    if (local < 0 || local >= c.barQ - 1e-6 || (thin && i % 2 == 1)) continue
                    val q = st + local; val ch = at(q)
                    val p = ch[(if (i % 2 == 0) ch.size - 1 else (i / 2) % ch.size)]
                    one(q, 0.42, p, base * (if (i % 2 == 0) 0.95 else 0.75), Articulation.STACCATO)
                    if (i % 2 == 0) one(q, 0.42, if (p + 12 <= v.hi + 5) p + 12 else p - 12, base * 0.8, Articulation.STACCATO)
                    if (c.barQ > 4 && local + 4 < c.barQ && b % 2 == 0) one(q + 4, 0.4, ch[i % ch.size], base * 0.7, Articulation.STACCATO)
                } }
            }
            AccompId.FUNK_STABS -> {
                val pats = listOf(intArrayOf(3, 6, 14), intArrayOf(2, 5, 10), intArrayOf(6, 7, 14), intArrayOf(0, 3, 11))
                val p1 = theme.pick(pats); val p2 = theme.pick(pats)
                bars { b, st -> for (k in if (b % 2 == 0) p1 else p2) { if (k >= g.steps || (thin && k % 2 == 1)) continue; val q = st + k * 0.25; hit(q, 0.2, at(q), base * (0.85 + 0.03 * (k % 4)), 0.003, Articulation.STACCATO) }; if (b % 4 == 3) hit(st + c.barQ - 1.0, 0.7, at(st + c.barQ - 1.0), base * 0.8, 0.004) }
            }
            AccompId.OOM_PAH -> bars { b, st ->
                val seg = Profiles.segments(g, st, st + c.barQ)
                for ((i, s) in seg.withIndex()) {
                    val len = s.second - s.first
                    if (!hasBass) one(s.first, 0.8, low(s.first, (if (seg.size == 1) b else i) % 2 == 1), base * 1.0)
                    val fast = len == 2.0 && c.groove.id.beats == 2
                    if (len == 1.5) hit(s.first + 1.0, 0.35, at(s.first + 1.0), base * 0.85, 0.004, Articulation.STACCATO)
                    else if (len == 3.0) { hit(s.first + 1, 0.6, at(s.first + 1), base * 0.86, 0.004, Articulation.STACCATO); hit(s.first + 2, 0.5, at(s.first + 2), base * 0.76, 0.004, Articulation.STACCATO) }
                    else if (fast) { hit(s.first + 0.5, 0.3, at(s.first + 0.5), base * 0.88, 0.003, Articulation.STACCATO); hit(s.first + 1.5, 0.3, at(s.first + 1.5), base * 0.8, 0.003, Articulation.STACCATO) }
                    else hit(s.first + len / 2, 0.5, at(s.first + len / 2), base * 0.86, 0.004, Articulation.STACCATO)
                }
            }
            AccompId.HOUSE_STABS -> {
                val pat = theme.pick(listOf(intArrayOf(2, 6, 10, 14), intArrayOf(3, 6, 11, 14), intArrayOf(0, 3, 6, 10), intArrayOf(2, 5, 8, 11, 14)))
                bars { b, st -> for (k in pat) if (k < g.steps && !(thin && k > 7)) { val q = st + k * 0.25; hit(q, if (b % 4 == 3) 0.5 else 0.3, at(q), base * (0.82 + 0.12 * ((k + b) % 3) / 2.0), 0.0, Articulation.STACCATO) } }
            }
            AccompId.RASGUEADO -> bars { b, st ->
                val seg = Profiles.segments(g, st, st + c.barQ)
                if (!hasBass) one(st, c.barQ * 0.7, low(st), base * 0.95)
                for ((i, s) in seg.withIndex()) {
                    val len = s.second - s.first
                    hit(s.first, len * 0.5, at(s.first), base * (if (i == 0) 0.98 else 0.88), 0.012)
                    if (len >= 1.5) {
                        val q = s.first + len - (if (len == 1.5) 0.5 else 0.75)
                        // Four finger strokes in a row, the last one accented.
                        if ((b + i) % 2 == 1 || c.plan.level > 0.6) for (k in 0..3) hit(q + k * 0.75 / 4, 0.18, at(q), base * (0.55 + 0.11 * k), if (k % 2 == 0) 0.006 else -0.006)
                        else hit(s.first + len / 2, 0.5, at(s.first + len / 2), base * 0.72, -0.01)
                    }
                }
            }
            AccompId.OSTINATO -> {
                val u = unit
                val len = if (g.id.unit == 8) Math.round(c.barQ / 0.5).toInt() else 8
                val figure = IntArray(len) { if (it == 0) 0 else if (theme.chance(0.22f)) -1 else theme.nextInt(4) }
                var q = 0.0; var i = 0
                while (q < c.bodyQ - 1e-6) { val f = figure[i % len]; if (f >= 0 && !(thin && i % 2 == 1)) { val ch = at(q); one(q, u * 0.9, ch[f % ch.size] + (if (f >= ch.size && ch.last() + 12 < v.hi) 12 else 0), base * (if (i % len == 0) 0.95 else 0.72 + 0.06 * (f % 2))) }; q += u; i++ }
            }
            AccompId.HETEROPHONY -> {
                val source = c.tune.filter { it.role != role && it.dur * c.qSec > 0.13 }
                if (source.isEmpty()) drone() else {
                    // The same tune through another player's hands: an octave away, simpler, never quite together.
                    val oct = if (source.map { it.pitch }.average() > (v.lo + v.hi) / 2 + 3) -12.0 else 0.0
                    for (n in source) if (g.strength(n.at % c.barQ) > 0.2 || rng.chance(0.6f)) one(n.at, n.dur, fold(n.pitch + oct, v.lo - 3, v.hi + 3), base * 0.95, if (v.tremolo && n.dur * c.qSec > 0.7) Articulation.TREMOLO else Articulation.NORMAL)
                    out.forEach { it.shift = 0.012 + 0.02 * rng.nextDouble() }
                    val first = source.first().at; val lastEnd = source.last().let { it.at + it.dur }
                    for (p in 0 until c.plan.phrases) { val q = c.phraseStart(p); if (!hasBass || q < first || q > lastEnd) hit(q, 3.0, book[c.harmony.index(q)].let { doubleArrayOf(it[0], it.last()) }, base * 0.7, 0.03) }
                }
            }
            AccompId.MUSIC_BOX_FIGURE -> {
                val fig = theme.pick(listOf(intArrayOf(0, 2, 1, 2, 3, 2, 1, 2), intArrayOf(3, 1, 2, 1, 3, 0, 2, 1), intArrayOf(0, 1, 2, 3, 2, 3, 1, 2)))
                val up = if (v.lo >= 60) 0.0 else 12.0
                val u = if (g.id.unit == 8 || g.barQ == 3.0) 0.5 else unit
                var q = 0.0; var i = 0
                while (q < c.bodyQ - 1e-6) { val ch = at(q); val k = fig[i % 8]; val p = (if (k < ch.size) ch[k] else ch[k - ch.size] + 12) + up; if (!(thin && i % 2 == 1) && !(i % 8 > 0 && rng.chance(0.08f))) one(q, u * 2.2, p, base * (if (q % c.barQ < 1e-6) 0.92 else 0.7)); q += u; i++ }
            }
        }
    }

    /** A single second line under the tune: chord tones on the beats, a passing note between them, moving against the tune where it can. */
    private fun line() {
        val u = if (c.qSec * 1.0 > 0.75) 0.5 else if (c.qSec < 0.36) 2.0 else 1.0
        var prev = (v.lo + v.hi) / 2 - 3; var q = 0.0; var dir = -1.0; var k = 0
        val lo = maxOf(v.lo - 5, 43.0); val hi = maxOf(lo + 14, v.hi - 5)
        while (q < c.bodyQ - 1e-6) {
            val i = c.harmony.index(q); val ch = c.harmony.at(q)
            val strong = k % 2 == 0 || q == c.harmony.spans[i].start
            val a = c.tune.lastOrNull { it.at <= q - u }?.pitch; val b = c.tune.lastOrNull { it.at <= q + 1e-6 }?.pitch
            if (a != null && b != null && a != b) dir = if (b > a) -1.0 else 1.0
            if (prev > hi - 2) dir = -1.0 else if (prev < lo + 2) dir = 1.0
            val here = c.mode.nearestStep(prev)
            val p = (-4..4).map { c.mode.pitch(here + it, ch) }.filter { it in lo..hi && (!strong || ch.has(c.mode.centsOf(it))) }
                .minByOrNull { abs(it - (prev + dir * (if (strong) 2.0 else 1.6))) + (if (abs(it - prev) < 0.5) 2.0 else 0.0) + (if (q == 0.0 && mod(c.mode.centsOf(it) - ch.bass, 1200) != 0) 1.0 else 0.0) } ?: fold(c.plan.tonic + ch.bass / 100.0, lo, hi)
            if (!(k % 8 == 7 && rng.chance(0.4f))) one(q, u * (if (v.decays) 1.5 else 0.96), p, base * (if (strong) 1.05 else 0.88), Articulation.LEGATO)
            prev = p; q += u; k++
        }
    }

    private fun lowRoots() { for (s in c.harmony.spans) { var q = s.start; while (q < s.end - 0.4) { val e = minOf(nextBar(q), s.end); one(q, e - q, low(q), base * 0.85); q = e } } }

    /** Tonic (or current ground) with its fifth and octave, re-struck irregularly so it lives. */
    private fun drone() {
        val hold = (if (v.decays) 2.6 else 7.5) / c.qSec
        for ((i, s) in c.harmony.spans.withIndex()) {
            var q = s.start; var k = 0
            while (q < s.end - 0.25) {
                var e = minOf(s.end, Math.ceil((q + hold) / c.barQ - 1e-6) * c.barQ)
                if (v.decays && g.barQ * c.qSec > 2.6) e = minOf(e, q + g.split)
                val ch = book[i]
                if (v.decays && k % 2 == 1) { one(q, e - q, ch[0], base * 0.75); if (ch.size > 1) one(q + minOf(1.0, (e - q) / 2), (e - q) / 2, ch[1], base * 0.62) }
                else hit(q, (e - q) * 1.0, ch, base * 0.85, if (v.decays) 0.03 else 0.05)
                q = e; k++
            }
        }
    }

    private fun arpeggio(up: Boolean, thin: Boolean) {
        val u = unit
        val rotate = theme.nextInt(2)
        // Figures ring on; the hand spans the chord and its octave, and turns in time with the metre.
        for (b in 0 until c.plan.bars) {
            val st = b * c.barQ
            if (!hasBass && role == Role.CHORDS) one(st, c.barQ * 0.9, low(st), base * 0.95)
            val n = Math.round(c.barQ / u).toInt()
            for (i in 0 until n) {
                val q = st + i * u
                val ch = at(q)
                val ladder = DoubleArray(ch.size * 2) { if (it < ch.size) ch[it] else ch[it - ch.size] + 12 }.filter { it <= v.hi + 4 }
                val size = ladder.size
                val k = if (up) {
                    var a = 0; for (x in g.starts) if (x <= i * u + 1e-6) a = Math.round(x / u).toInt()
                    if (g.barQ == 4.0 && u == 0.5) i else i - a
                } else i + (b % 2) * rotate
                val idx = if (up) k % size else { val per = maxOf(1, 2 * (size - 1)); val m = k % per; if (m < size) m else per - m }
                if (thin && i % 2 == 1) continue
                if (i % 4 != 0 && rng.chance(0.05f)) continue
                one(q, u * (if (v.decays) 2.4 else 1.0), ladder[idx], base * (if (i == 0) 0.98 else 0.68 + 0.18 * idx / size))
            }
        }
    }
}
