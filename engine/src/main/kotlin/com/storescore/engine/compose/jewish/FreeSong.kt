package com.storescore.engine.compose.jewish

import com.storescore.engine.model.*

/**
 * Music without a beat: the klezmer doina and the cantor's recitative. Sixteen quarters hold two breaths. Each breath is a call, a stretch
 * of running or reciting notes and a sigh onto a resting tone, and the resting tones make the form: fifth, fourth or third, then home.
 */
internal object FreeSong {
    /** Notes are "degree:quarters" with s = slid into, t = trilled, k = krekhts after it, v = held and swelling; r is a rest. */
    private fun p(vararg x: String) = x.toList()

    /** Where the song begins: low, near home, waking up. */
    private val opening = p(
        "0:1s 2:.5 1:.25 2:.25 3:.5 4:1.5v", "0:.25 1:.25 2:.25 3:.25 4:2.5s 5:.25 4:.25", "-3:.5 0:2.5s 1:.25 2:.25 1:.5", "0:.5 1:.25 2:.25 4:2.5s 3:.5", "4:3v 5:.25 4:.25 3:.25 4:.75k", "0:2v 2:.33 1:.33 0:.34 2:1k",
        "0:.75 -1:.25 0:.5 2:.25 1:.25 2:2s",
    )
    /** Telling: a reciting tone on the fifth, circled and leaned upon. */
    private val telling = p(
        "4:2.5s 5:.25 4:.25 3:.25 4:.75k", "4:.5 4:.25 4:.25 4:.5 5:.5 4:.5 3:.25 4:.25 5:1k", "2:.5 2:.25 2:.25 3:.5 4:1.25s 4:.25 5:.25 4:1k", "4:1.5s 5:.25 6:.25 5:.5k 5:.25 4:.25 4:1k", "4:.33 3:.33 4:.34 5:1.5s 4:.25 3:.25 4:1.25",
        "3:.25 4:.25 3:.25 4:.25 3:.25 4:2t 5:.25 4:.5", "4:.75 6:.25 5:.5k 5:.25 4:.25 3:.25 4:1.75v", "2:1s 4:.25 3:.25 2:.25 3:.25 4:2v",
    )
    /** Up to the octave, by run or by leap. */
    private val climbing = p(
        "0:.25 1:.25 2:.25 3:.25 4:.25 5:.25 6:.25 7:2.25t", "4:.5 7:2.5s 8:.25 7:.25 6:.5", "4:.33 5:.33 6:.34 7:2t 6:.25 5:.25 4:.5", "4:.25 5:.25 6:.25 7:.25 6:.25 7:2.25v 6:.5k", "0:.5 4:.5 7:2.5s 6:.25 5:.25", "2:.25 3:.25 4:.5 6:.25 5:.25 6:.25 7:2.25t",
    )
    /** Above it, where the voice is thinnest, and falling. */
    private val summit = p(
        "7:2.25s 6:.25 5:.25 6:.25 5:.25 4:.75k", "7:.5 8:.25 9:1.75s 8:.25 7:.25 8:.25 7:.75k", "9:2v 8:.25 7:.25 6:.25 7:.25 6:.5 5:.5", "7:.25 8:.25 7:.25 8:.25 9:2t 8:.25 7:.25 6:.5", "8:1.5s 7:.25 8:.25 7:.5k 6:.5 5:.5 6:.5", "7:.5 7:.25 7:.25 7:.5 8:.5 7:1k 6:.25 5:.25 6:.5",
    )
    /** The cantor speaks where the clarinet runs. */
    private val reciting = p(
        "4:1.5s 4:.5 4:.5 5:.5 4:1v", "0:.75 0:.25 2:.5 2:.5 3:.5 4:1.5v", "4:.5 4:.5 4:.25 5:.25 4:.25 3:.25 4:2v", "2:1s 3:.5 4:.5 5:1k 4:1", "0:.5 0:.5 0:.5 1:.5 2:1k 1:1", "4:.5 4:.25 4:.25 5:.5 4:.5 3:.5 4:1.5v", "3:.75 3:.25 4:.5 3:.5 2:.5k 3:1.5v",
    )
    private val recitingHigh = p("7:2s 6:.5 5:.5 4:1k", "4:.5 5:.25 6:.25 7:2v 6:.25 5:.25 4:.5", "7:.5 7:.5 7:.5 8:.5 7:1.5v 6:.5k", "4:1 7:2s 8:.5 7:.5", "7:1s 8:.5 9:1v 8:.5 7:1k")
    /** By the degree they come to rest on. */
    private val tails = mapOf(
        4 to p("5:.25 6:.25 5:.25 4:.25 3:.5 4:2.25t", "3:.25 4:.25 5:.25 6:.25 5:.25 4:.25 5:.25 3:.25 4:2k", "6:.5k 5:.25 4:.25 5:.25 4:.25 3:.25 4:2v", "2:.25 3:.25 4:.5 5:.5k 4:2.25v"),
        3 to p("5:.5 4:.25 3:.25 4:.25 3:.25 2:.25 3:2v", "4:.5k 3:.25 2:.25 4:.25 3:.5 3:2.25v"),
        2 to p("4:.25 3:.25 4:.25 5:.25 4:.25 3:.25 2:.5k 2:1.75", "3:.5k 4:.25 3:.25 2:.25 3:.25 1:.25 2:2.25v", "6:.25 5:.25 4:.25 3:.25 5:.25 4:.25 3:.25 2:.25 2:2t"),
        0 to p("3:.5 2:.25 3:.25 2:.25 1:.25 2:.5k 1:.5 0:1.75v", "4:.25 3:.25 2:.25 1:.25 3:.25 2:.25 1:.25 0:.25 1:.5k 0:1.75v", "2:.75k 1:.25 2:.25 1:.25 0:.25 -1:.25 0:2.25v", "5:.25 4:.25 3:.25 2:.25 4:.25 3:.25 2:.25 1:.25 1:.5 0:1.75v", "4:.5k 3:.25 2:.25 1:.75k -1:.25 0:2.25v"),
    )

    /** The arc: opening, telling, climbing, summit, home. The last section before the beat always closes. */
    private fun stage(s: Scene): Int = if (s.next?.part != Part.FREE) (if (s.sec.statement < 2) 3 else 4) else minOf(s.sec.statement, 3)
    /** Rests of the two breaths. */
    private fun goals(s: Scene): IntArray {
        val r = s.rng("goals")
        return when (stage(s)) { 0 -> intArrayOf(4, if (r.chance(0.6f)) 0 else 2); 1 -> intArrayOf(if (r.chance(0.5f)) 3 else 2, 4); 2 -> intArrayOf(4, if (r.chance(0.5f)) 4 else 3); 3 -> intArrayOf(3, if (s.next?.part != Part.FREE) 0 else 2); else -> intArrayOf(2, 0) }
    }
    /** The kinds of beginning for the two breaths of each stage. */
    private fun pool(s: Scene, h: Int, sings: Boolean): List<String> {
        val high = if (sings) recitingHigh else summit; val tell = if (sings) reciting + telling.take(4) else telling
        return when (stage(s) * 2 + h) { 0 -> if (sings) reciting + opening.take(2) else opening; 1, 2 -> tell; 3, 4 -> if (sings) recitingHigh + climbing.take(2) else climbing; 5, 6 -> high; 7 -> if (sings) tell else climbing + telling; 8 -> high; else -> tell }
    }
    /** A deck, not dice: nothing is said twice before everything has been said once. */
    private fun deal(s: Scene, list: List<String>, turn: Int, label: String): String {
        val r = Rng(Rng.derive(s.sec.tune.seed, label)); val d = list.toMutableList()
        for (i in d.size - 1 downTo 1) { val k = r.nextInt(i + 1); val x = d[i]; d[i] = d[k]; d[k] = x }
        return d[turn % d.size]
    }

    fun harmony(s: Scene): List<Bar> {
        val g = goals(s); val mode = s.sec.tune.mode
        val major = !mode.minorThird
        fun chord(goal: Int, end: Boolean): String = when (goal) { 3 -> if (mode == Shteyger.MAJOR || mode == Shteyger.MALACH) "4" else if (mode == Shteyger.MI_SHEBERACH) "1m" else "4m"; 2 -> if (major) "1" else if (end) "b3" else "1m"; else -> s.tonicChord() }
        // Home, away with the phrase, and back: each breath is half of the section.
        val list = ArrayList<Bar>()
        val half = s.sec.bars / 2
        for (h in 0 until 2) for (i in 0 until (if (h == 0) half else s.sec.bars - half)) {
            val closing = g[h] == 0 && i == (if (h == 0) half else s.sec.bars - half) - 1
            list.add(s.home(if (closing) "${s.dominant()}.${s.tonicChord()}" else if (i == 0) s.tonicChord() else chord(g[h], true)))
        }
        return list
    }

    fun play(s: Scene, leader: Role?) {
        val g = goals(s); val total = s.sec.quarters; val breath = total / 2
        val sings = s.sec.tune.free == Genre.KHAZONES
        if (leader != null) {
            val who = if (s.sec.second == Second.LEADS && Role.COUNTER in s.sec.roles) Role.COUNTER else leader
            val r = s.rng("free")
            val p = s.player(who)
            for (h in 0 until 2) {
                val turn = s.sec.statement * 2 + h
                sing(s, who, p, h * breath, breath, deal(s, pool(s, h, sings), turn, "head") + " " + deal(s, tails.getValue(g[h]), turn, "tail${g[h]}"), r)
            }
            if (s.outline.solo) LeftHand.play(s, leader)
        }
        Band.free(s, leader)
    }

    private fun sing(s: Scene, role: Role, p: Player, from: Double, room: Double, text: String, r: Rng) {
        val notes = text.split(' ')
        class N(val d: Int, val q: Double, val f: Char)
        val list = notes.map { n -> val (d, x) = n.split(':'); val f = if (x.last().isLetter()) x.last() else ' '; N(d.toInt(), x.trimEnd('s', 't', 'k', 'v').toDouble(), f) }
        // Eight quarters are written; the room may be another size, and a breath is left at the end.
        // The band is left alone for a moment before the next one.
        val air = if (s.genre == Genre.KHAZONES || room > 7) 0.55 + 0.5 * r.nextDouble() else 0.45
        val scale = (room - air) / list.sumOf { it.q }
        var at = from + (if (from == 0.0) 0.0 else 0.15)
        val tones = list.map { n -> val b = s.bars[((at - from + from) / s.barQ).toInt().coerceIn(0, s.bars.size - 1)]; Tone(0, 1, n.d, b.sem(n.d, s.home(s.tonicChord()).chords[0]), 0) }
        val base = if (role == Role.LEAD) s.sec.tonic.toDouble() else TunePlayers.octave(p, s.sec.tonic, tones)
        val slow = p.family == Family.VOICE
        for ((i, n) in list.withIndex()) {
            // Short notes hurry together, long ones wait: that is what makes it speech.
            val bend = if (n.q <= 0.34) 0.90 + 0.12 * r.nextDouble() else 1.0 + 0.10 * r.nextDouble()
            val q = n.q * scale * bend
            if (at + 0.05 >= from + room) break
            val dur = minOf(q, from + room - at)
            var pitch = base + tones[i].sem
            while (pitch > p.hi + 3) pitch -= 12.0; while (pitch < p.lo - 4) pitch += 12.0
            val bar = s.bars[(at / s.barQ).toInt().coerceIn(0, s.bars.size - 1)]
            val up = pitch + bar.sem(n.d + 1) - bar.sem(n.d)
            val v = 0.56 + 0.14 * s.level + (if (n.q >= 1.5) 0.05 else 0.0) + 0.04 * r.nextDouble() - (if (i > list.size - 3) 0.05 else 0.0)
            val art = if (i > 0 && list[i - 1].d != n.d && list[i - 1].f != 'k') Articulation.LEGATO else Articulation.NORMAL
            val secs = dur * s.qSec
            when {
                p.tremolo && secs > 0.8 -> s.add(role, at, dur * 0.97, pitch, v, Articulation.TREMOLO, if (n.f == 's') pitch - 1 else Double.NaN)
                n.f == 't' && !slow && !p.decays -> { s.add(role, at, dur * 0.35, pitch, v, art, pitch - 1); s.add(role, at + dur * 0.35, dur * 0.62, pitch, v, Articulation.TRILL, up) }
                n.f == 'k' && secs > 0.3 && !p.decays -> TunePlayers.krekhts(s, role, at, dur, pitch, up, v, art, Double.NaN)
                n.f == 's' && !p.decays -> s.add(role, at, dur, pitch, v, Articulation.NORMAL, pitch - (if (r.chance(0.5f)) 2 else 1))
                slow && secs < 0.13 -> { at += q; continue }
                else -> s.add(role, at, dur, pitch, v, if (p.decays) Articulation.NORMAL else art)
            }
            at += q
        }
    }
}

/** Last bars: the run and the two final strokes of a dance, or a song that comes to rest. */
internal object Endings {
    fun slow(s: Scene) = !(s.genre.mood == Mood.DANCE || s.genre == Genre.SIMCHA || s.genre == Genre.MARCH)

    fun play(s: Scene, leader: Role?) {
        val tonic = s.home(s.tonicChord()); val dom = s.home(s.dominant()).chords[0]; val u = s.meter.units; val total = s.outline.totalFrames
        // The tune ended on the tonic a bar ago; this is the farewell.
        val close = if (slow(s)) (if (u == 6) 0.0 else s.barQ / 2) else s.sec.quarters - s.barQ / 2
        val end = (total - s.sec.startFrame) / SAMPLE_RATE.toDouble() / s.qSec
        val ring = end - close
        val roles = s.outline.style.instruments.keys
        if (!slow(s)) {
            // Up the scale from the fifth below and home: five, one.
            val run = u.coerceAtMost(8)
            for (r in listOfNotNull(leader, Role.COUNTER.takeIf { it in roles && it != leader })) {
                val p = s.player(r); val first = if (s.sec.tune.compass.high >= 12) 0 else -3
                val n = minOf(run, 7); val len = s.sec.quarters - s.barQ / 2 - s.barQ / 4
                val tones = List(n) { k -> val g = first + k; Tone(k, 1, g, tonic.sem(g, dom), 0) }
                val base = if (r == Role.LEAD) s.sec.tonic.toDouble() else TunePlayers.octave(p, s.sec.tonic, tones)
                val step = minOf(len / n, 0.5)
                val from = len - step * n
                if (from > 0.2) s.add(r, 0.0, from * 0.8, base + tonic.sem(first), 0.6)
                for ((k, t) in tones.withIndex()) s.add(r, from + k * step, step * 0.9, base + t.sem, 0.56 + 0.025 * k, if (k % 2 == 1 && !p.decays) Articulation.LEGATO else Articulation.NORMAL)
                s.add(r, len, s.barQ / 4 * 0.7, base + tonic.sem(first + 4, dom), 0.7, Articulation.ACCENT)
                s.add(r, close, ring, base + tonic.sem(first + 7).let { if (first < 0) tonic.sem(0) else it }, 0.76, Articulation.ACCENT)
            }
            for (r in listOf(Role.CHORDS, Role.ARP, Role.PAD)) if (r in roles && r != leader) {
                val p = s.player(r); val c = minOf(maxOf(60.0, p.lo + 6), p.hi - 5)
                for (x in Band.voicing(tonic.chords[0], s.sec.tonic, c, p.stops)) s.add(r, 0.0, s.barQ * 0.2, x, 0.5)
                for (x in Band.rooted(tonic.chords[0], s.sec.tonic, c, p.stops)) s.add(r, close, ring, x, 0.5)
                for (x in Band.voicing(dom, s.sec.tonic, c, p.stops)) s.add(r, close - s.barQ / 4, s.barQ * 0.17, x, 0.5)
            }
            if (Role.BASS in roles && leader != Role.BASS) { val b = low(s); s.add(Role.BASS, 0.0, s.barQ * 0.3, b, 0.66); s.add(Role.BASS, close - s.barQ / 4, s.barQ * 0.2, b + (if (b > 38) -5 else 7), 0.66); s.add(Role.BASS, close, ring, b, 0.72) }
            for (r in listOf(Role.DRUMS, Role.PERC)) if (r in roles) {
                val id = s.style.instruments.getValue(r)
                fun hit(k: Char, at: Double, v: Double) { Poyk.stroke(id, k, 0)?.let { s.add(r, at, 0.5, it.ordinal.toDouble(), v) } }
                hit('B', 0.0, 0.8)
                val n = ((close - s.barQ / 4) / 0.25).toInt()
                for (k in 2 until n) hit(if (k % 4 == 0) 'B' else 'A', k * 0.25, 0.3 + 0.35 * k / n)
                hit('A', close - s.barQ / 4, 0.75); hit('B', close - s.barQ / 4, 0.75); hit('B', close, 0.85); hit('C', close, 0.7)
            }
            return
        }
        for (r in Role.entries) if (r in roles && r != Role.DRUMS && r != Role.PERC) {
            val p = s.player(r)
            when {
                r == leader || r == Role.COUNTER -> {
                    val tones = listOf(Tone(0, 1, 0, 0, 0))
                    val base = if (r == Role.LEAD) s.sec.tonic.toDouble() else TunePlayers.octave(p, s.sec.tonic, tones)
                    val soft = 0.44 + 0.1 * s.level
                    if (close > 0) { s.add(r, 0.0, close * 0.5, base + tonic.sem(if (r == leader) 1 else -3, dom), soft, Articulation.NORMAL); s.add(r, close * 0.5, close * 0.5, base + tonic.sem(-1, dom), soft - 0.02, if (p.decays) Articulation.NORMAL else Articulation.LEGATO) }
                    s.add(r, close, ring, base, soft, if (p.decays || close == 0.0) Articulation.NORMAL else Articulation.LEGATO)
                    if (r == leader && s.outline.solo && p.chordal) { s.add(r, close, ring, low(s) + 12, 0.36); for (x in Band.rooted(tonic.chords[0], s.sec.tonic, base - 9, 3)) s.add(r, close, ring, x, 0.28) }
                }
                r == Role.BASS -> { val b = low(s); if (close > 0) s.add(r, 0.0, close * 0.95, b + (if (b > 38) -5 else 7), 0.5); s.add(r, close, ring, b, 0.52) }
                else -> {
                    val c = minOf(maxOf(59.0, p.lo + 6), p.hi - 5)
                    if (close > 0) for (x in Band.voicing(dom, s.sec.tonic, c, p.stops)) s.add(r, 0.0, close * 0.97, x, 0.36)
                    val v = Band.rooted(tonic.chords[0], s.sec.tonic, c, p.stops)
                    // Struck strings roll the chord and leave the home tone on top.
                    val home = v.last() + Math.floorMod(s.sec.tonic - v.last().toInt(), 12)
                    val all = if (!p.decays || home == v.last()) v else if (home <= p.hi + 2) v + home else v.filter { it <= home - 12 }.ifEmpty { listOf(home - 12) }
                    for ((k, x) in all.withIndex()) s.add(r, close + (if (p.decays) 0.10 * k else 0.0), ring, x, 0.36)
                }
            }
        }
        for (r in listOf(Role.DRUMS, Role.PERC)) if (r in roles) Poyk.stroke(s.style.instruments.getValue(r), 'B', 0)?.let { s.add(r, close, 0.5, it.ordinal.toDouble(), 0.4) }
    }

    private fun low(s: Scene): Double { val lo = if (Role.BASS in s.style.instruments) s.player(Role.BASS).lo.let { if (it < 36) 31.0 else minOf(it, 45.0) } else 38.0; return lo + Math.floorMod(s.sec.tonic - lo.toInt(), 12) }
}
