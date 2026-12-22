package com.storescore.engine.compose.maqam

import com.storescore.engine.model.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A note as a player means it, in quarters from the start of his section. [late] is a deliberate delay in seconds. */
internal class N(val role: Role, val q: Double, var dur: Double, val pitch: Double, var vel: Double, val art: Articulation = Articulation.NORMAL, val glide: Double = Double.NaN, val late: Double = 0.0)

/**
 * The takht: a few players and one tune. Nobody accompanies with chords; each plays the melody in the manner of his instrument, a little
 * ahead or behind, or keeps a pedal, or answers in the rests. What each does here follows from his [Hand].
 */
internal class Takht(private val band: Band, private val s: Sec, private val themes: (Idea) -> Theme) {
    private val style = band.style
    private val out = ArrayList<N>()
    private fun rng(label: String) = Rng(Rng.derive(s.seed, label))
    private val sec = 1 / s.qSec // quarters in a second
    private val dyn = 0.74 + 0.34 * s.level
    private val orn = style.ornament.toDouble()
    private val voices = band.voices
    private val unitQ = s.iqa.unitEighths * 0.5

    private fun base(p: Player) = s.tonic + p.octave(s.tonic - 4, s.tonic + 13)
    private fun pitch(p: Player, cents: Int): Double { var x = base(p) + cents / 100.0; while (x < p.low - 0.6) x += 12; while (x > p.high + 3 && x - 12 >= p.low) x -= 12; return x }

    fun write(): List<N> {
        when (s.part) {
            Part.TUNE, Part.EXCHANGE -> tune()
            Part.VAMP -> vamp(0.0, s.quarters)
            Part.SOLO_DRUMS -> underDrums()
            Part.TAQSIM, Part.FLOURISH, Part.GROOVE_TAQSIM -> taqsim()
        }
        stepBack()
        fillGaps()
        if (s.last) finish()
        return out
    }

    /** Who has the tune in this section, or at least a version of it. */
    private val singing = HashSet<Role>()

    /** Under somebody else's tune a player who also leads verses touches the strings lightly; so does the leader under theirs. */
    private fun stepBack() {
        // Out of time the soft strokes of the others are the floor the soloist stands on, not something in his way.
        if (singing.isEmpty() || s.part == Part.TAQSIM || s.part == Part.FLOURISH) return
        for (n in out) if (n.role !in singing && voices.any { it.role == n.role }) n.vel *= if (n.role == voices[0].role) 0.62 else 0.7
    }

    /** Where nothing would ring for the better part of a second, a hand falls on the low open string, as every solo player's does. */
    private fun fillGaps() {
        if (band.all.isEmpty()) {
            // Drums alone: a soft stroke of the kind just played keeps a long rest from sounding like a stop.
            val hits = out.sortedBy { it.q }
            for ((a, b) in hits.zipWithNext()) { val gap = b.q - a.q; if (gap > 1.1 * sec) out.add(N(a.role, a.q + if (gap >= 1.99) 1.0 else gap / 2, 0.25, a.pitch, a.vel * 0.45)) }
            return
        }
        val p = band.all.firstOrNull { it.hand == Hand.PLUCK || it.hand == Hand.KEYS || it.hand == Hand.QANUN } ?: band.all.firstOrNull() ?: return
        val y = low(p, 0); val step = min(1.5 * sec, rings(N(p.role, 0.0, 1.5 * sec, y, 0.4)) + 0.1 * sec)
        val free = s.part == Part.TAQSIM || s.part == Part.FLOURISH
        val most = 0.4 * sec; var sound = 0.0; val add = ArrayList<N>()
        fun close(to: Double) { if (to - sound > (if (sound == 0.0) most / 2 else most)) { var q = if (sound == 0.0) 0.0 else Math.ceil(sound * 2 - 1e-6) / 2; if (q - sound > 0.3 * sec) q = sound + 0.05 * sec; while (q < to - 0.15 * sec) { val d = min(to - q, step); add.add(N(p.role, q, d, y, (if (free) 0.46 else 0.34) * dyn)); q += d } } }
        // Out of time no drum covers a pause: there a bass is too low to fill a room, and a softly touched string is gone sooner than a played one.
        for (n in out.filter { it.role != Role.DRUMS && it.role != Role.PERC && !(free && band.all.size > 1 && it.role == Role.BASS) }.sortedBy { it.q }) {
            close(n.q); sound = max(sound, n.q + rings(n) * (if (!free) 1.0 else if (n.role in singing) 0.85 else 0.55))
        }
        close(s.quarters)
        out.addAll(add)
    }
    /** How long a note really carries: a plucked string dies long before its written end. */
    private fun rings(n: N): Double { val r = com.storescore.engine.compose.Ring.of(style.instruments.getValue(n.role), n.pitch) * 0.9 * sec; return if (n.art == Articulation.TREMOLO) n.dur else min(n.dur, r) }
    private fun low(p: Player, degree: Int): Double { var y = base(p) - 12 + s.stations[0].cents(degree, false) / 100.0; while (y < p.low - 6) y += 12; return y }

    // ---- the tune and those around it

    private enum class Job { LEAD, SHADOW, ANSWER, PEDAL, OSTINATO, DRONE, CHORDS, REST }

    private fun tune() {
        val th = themes(s.idea!!)
        val r = rng("jobs")
        val lead = voices.getOrNull(if (s.tutti) 0 else s.leader)
        val exchange = s.part == Part.EXCHANGE
        val jobs = LinkedHashMap<Player, Job>()
        for (p in band.all) {
            if (p === band.bass) continue
            jobs[p] = when {
                p === lead -> Job.LEAD
                band.chordal && p.role in setOf(Role.CHORDS, Role.ARP, Role.PAD) && style.accomp != AccompId.HETEROPHONY -> Job.CHORDS
                p.hand == Hand.PAD || p.role == Role.PAD -> Job.DRONE
                p.id == lead?.id -> Job.PEDAL
                s.tutti || exchange -> when { style.accomp == AccompId.DRONE && p.role == Role.CHORDS && s.level < 0.55 -> Job.DRONE; style.accomp == AccompId.OSTINATO && p.role == Role.CHORDS && s.level < 0.72 -> Job.OSTINATO; else -> Job.SHADOW }
                style.accomp == AccompId.DRONE && p.role == Role.CHORDS -> if (r.chance(0.7f)) Job.DRONE else Job.SHADOW
                style.accomp == AccompId.OSTINATO && p.role == Role.CHORDS -> if (r.chance(0.7f)) Job.OSTINATO else Job.SHADOW
                else -> Job.SHADOW
            }
        }
        // In a verse one of the others steps back and only answers.
        val free = jobs.filter { it.value == Job.SHADOW }.keys.toList()
        if (!s.tutti && !exchange && free.isNotEmpty() && (free.size > 1 || r.chance(0.55f))) jobs[free[r.nextInt(free.size)]] = Job.ANSWER
        // Not everybody plays in every verse; the refrain and the ending are for all.
        val thin = !s.tutti && !s.first && !s.last && !exchange
        if (thin) for (p in jobs.keys.toList()) if (jobs[p] == Job.SHADOW && jobs.values.count { it != Job.REST } > 2 && r.chance(0.4f)) jobs[p] = Job.REST
        val both = Role.DRUMS in style.instruments && Role.PERC in style.instruments
        val off = if (thin && both && r.chance(0.5f)) (if (s.level < 0.62 && r.chance(0.45f)) Role.DRUMS else Role.PERC) else null
        val noBass = thin && band.drums && s.level < 0.65 && jobs.values.count { it != Job.REST } > 1 && r.chance(0.2f)
        val chords = if (band.chordal) Harmony.of(th, s) else null
        val grounds = Ground.of(th, s)
        val solo = r.nextInt(max(1, voices.size))
        fun soloist(q: Double): Player? = if (!exchange) lead else { val k = (q / (2 * unitQ) + 1e-6).toInt(); if (k % 2 == 0) voices.getOrNull((solo + k / 2) % max(1, voices.size)) else null }
        for ((p, j) in jobs) if (exchange && p in voices || j == Job.LEAD || j == Job.SHADOW) singing.add(p.role)
        for ((p, j) in jobs) when (j) {
            Job.LEAD, Job.SHADOW, Job.ANSWER -> {
                val mine = if (!exchange) (if (j == Job.ANSWER) emptyList() else th.notes) else th.notes.filter { n -> soloist(n.at).let { it == null || it === p } }
                val leading = if (exchange) p === voices[0] || soloist(0.0) === p else j == Job.LEAD
                sing(p, mine, leading, rng("play-${p.role}"))
            }
            Job.PEDAL -> pedal(p, grounds, chordless = true)
            Job.OSTINATO -> ostinato(p, 0.0, s.quarters, 0.62)
            Job.DRONE -> hold(p, grounds, 0.5)
            Job.CHORDS -> Harmony.play(p, chords!!, s, style, rng("chords-${p.role}"), out)
            Job.REST -> {}
        }
        // One player alone keeps his own low string going.
        if (band.bass == null && lead != null && jobs.values.none { it == Job.PEDAL || it == Job.OSTINATO || it == Job.CHORDS } && lead.hand in setOf(Hand.PLUCK, Hand.KEYS, Hand.QANUN) && (jobs.size <= 2 || !s.tutti)) ownPedal(lead, th, grounds)
        answers(th, jobs, lead)
        if (!noBass) band.bass?.let { Bass.play(it, grounds, chords, s, style, rng("bass"), out, th.slots) }
        Drummers(band, s, out, off).play()
    }

    private fun roleVel(p: Player, leading: Boolean) = (if (leading) 0.62 else if (p.hand == Hand.SECTION) 0.44 else 0.46) * dyn

    /** The tune in one player's manner. Those who shadow play a plainer or a busier version, not a copy. */
    private fun sing(p: Player, line: List<Tn>, leading: Boolean, r: Rng) {
        if (line.isEmpty()) return
        val v0 = roleVel(p, leading)
        val delay = if (leading) 0.0 else 0.008 + 0.014 * r.nextDouble() + (if (p.sustained) 0.008 else 0.0)
        val plain = !leading && (p.hand == Hand.SECTION || p.hand == Hand.WIND || r.chance(0.35f))
        val under = !leading && p.hand != Hand.SECTION && r.chance(0.3f) && base(p) - 12 >= p.low - 1
        val doubled = p.hand == Hand.QANUN && (!leading || s.tutti || r.chance(0.4f)) || p.hand == Hand.KEYS && s.tutti
        var prev: Tn? = null
        // The octave that suits most of this tune on this instrument.
        val all = line.map { base(p) + it.cents / 100.0 }
        val home = listOf(0.0, -12.0, 12.0).minBy { o -> all.sumOf { max(0.0, p.low - 0.5 - it - o) * 1.2 + max(0.0, it + o - p.high - 1.5) } + abs(o) * 0.05 * all.size }
        // A unit whose notes would leave the instrument is moved as a whole, never note by note.
        val shifts = HashMap<Int, Double>()
        fun shift(n: Tn): Double = shifts.getOrPut((n.at / unitQ + 1e-6).toInt()) {
            val u = (n.at / unitQ + 1e-6).toInt(); val g = line.filter { (it.at / unitQ + 1e-6).toInt() == u }
            val lo = g.minOf { base(p) + home + it.cents / 100.0 }; val hi = g.maxOf { base(p) + home + it.cents / 100.0 }
            home + if (hi > p.high + 2.5 && lo - 12 >= p.low - 1.5) -12.0 else if (lo < p.low - 1.5) 12.0 else 0.0
        }
        for ((k, n) in line.withIndex()) {
            val next = line.getOrNull(k + 1)
            val joined = next != null && next.at - (n.at + n.dur) < 0.02
            val begins = prev == null || n.at - (prev.at + prev.dur) > 0.2
            if (plain && n.weight <= 1 && n.dur <= 0.51 && prev != null && next != null && !begins && abs(next.cents - prev.cents) < 420) { continue }
            // Somebody who leaves notes out holds the one before.
            val stop = if (plain && next != null) line.drop(k + 1).take(2).firstOrNull { it.weight > 1 || it.dur > 0.51 }?.at?.takeIf { it <= n.at + n.dur + 0.51 } ?: (n.at + n.dur) else n.at + n.dur
            val dur = max(n.dur, stop - n.at)
            val x = base(p) + n.cents / 100.0 + shift(n) - (if (under) 12 else 0)
            val arch = 0.05 * ((n.degree - n.station.root).coerceIn(-3, 7)) / 7
            val vel = (v0 * (0.84 + 0.024 * n.weight) + arch).coerceIn(0.08, 0.95)
            val step = { d: Int -> base(p) + n.station.cents(n.degree + d, d > 0) / 100.0 + shift(n) - (if (under) 12 else 0) }
            val long = dur * s.qSec
            // A step or a neighbour put in between, different each time a tune comes round.
            if (next != null && joined && abs(dur - n.dur) < 0.01 && dur in 0.5..1.01 && long > 0.32 && r.chance((0.01 + 0.22 * orn).toFloat() * (if (plain) 0.3f else 1f))) {
                val way = next.degree - n.degree; val y = step(if (way != 0) Integer.signum(way) else if (r.chance(0.7f)) 1 else -1)
                if (abs(y - x) < 3.2) {
                    val h = dur / 2; val art = if (p.sustained) Articulation.LEGATO else Articulation.NORMAL
                    out.add(N(p.role, n.at, h, x, vel, if (begins) Articulation.NORMAL else art, late = delay)); out.add(N(p.role, n.at + h, h, y, vel * 0.8, art, late = delay)); prev = n; continue
                }
            }
            when (p.hand) {
                Hand.BOW, Hand.WIND, Hand.REED, Hand.SECTION -> bowed(p, n, x, dur, vel, begins, joined, prev, long, delay, r, step, leading)
                else -> plucked(p, n, x, dur, vel, begins, long, delay, r, step, leading, doubled)
            }
            prev = n
        }
    }

    private fun bowed(p: Player, n: Tn, x: Double, dur: Double, vel: Double, begins: Boolean, joined: Boolean, prev: Tn?, long: Double, late: Double, r: Rng, step: (Int) -> Double, leading: Boolean) {
        val art = if (begins) Articulation.NORMAL else Articulation.LEGATO
        val hold = if (joined) dur + 0.03 * sec else min(dur, dur - 0.05 * sec + (if (p.hand == Hand.SECTION) 0.06 * sec else 0.0))
        // Slides: into a phrase from just below, and across a leap; a finger, not a siren.
        val glide = if (!p.slides || p.hand == Hand.SECTION) Double.NaN else if (begins && long > 0.3 && r.chance(0.25f + 0.4f * orn.toFloat())) step(-1).coerceAtLeast(x - 2.0) else if (prev != null && !begins && abs(prev.cents - n.cents) in 250..720 && long > 0.22) x + (prev.cents - n.cents).coerceIn(-300, 300) / 100.0 else Double.NaN
        if (leading && long > 0.42 && n.weight >= 4 && r.chance((0.04 + 0.62 * orn).toFloat())) {
            when (r.weighted(floatArrayOf(3f, if (long > 0.55) 2.2f else 0f, 1.6f))) {
                // Mordent: the note, its upper neighbour, the note.
                0 -> { val g = 0.075 * sec; out.add(N(p.role, n.at, g, x, vel, art, glide, late)); out.add(N(p.role, n.at + g, g, step(1), vel * 0.85, Articulation.LEGATO, late = late)); out.add(N(p.role, n.at + 2 * g, hold - 2 * g, x, vel * 0.95, Articulation.LEGATO, late = late)); return }
                1 -> { val t = min(hold * 0.55, 0.5 * sec); out.add(N(p.role, n.at, t, x, vel, Articulation.TRILL, step(1).coerceIn(x + 0.45, x + 3.0), late)); out.add(N(p.role, n.at + t, hold - t, x, vel * 0.92, Articulation.LEGATO, late = late)); return }
                // Turn through both neighbours at the end of a long note.
                else -> if (dur >= 0.99) { val g = min(0.085 * sec, dur / 8); val a = hold - 3 * g; out.add(N(p.role, n.at, a, x, vel, art, glide, late)); out.add(N(p.role, n.at + a, g, step(1), vel * 0.8, Articulation.LEGATO, late = late)); out.add(N(p.role, n.at + a + g, g, x, vel * 0.8, Articulation.LEGATO, late = late)); out.add(N(p.role, n.at + a + 2 * g, g, step(-1), vel * 0.8, Articulation.LEGATO, late = late)); return }
            }
        }
        out.add(N(p.role, n.at, hold, x, vel, art, glide, late))
    }

    private fun plucked(p: Player, n: Tn, x: Double, dur: Double, vel: Double, begins: Boolean, long: Double, late: Double, r: Rng, step: (Int) -> Double, leading: Boolean, doubled: Boolean) {
        val oct = if (doubled && x - 12 >= p.low - 2) x - 12 else Double.NaN
        fun hit(q: Double, d: Double, y: Double, v: Double, art: Articulation = Articulation.NORMAL) { out.add(N(p.role, q, d, y, v, art, late = late)); if (!oct.isNaN()) out.add(N(p.role, q, d, y - 12, v * 0.62, art, late = late + 0.006)) }
        val q = n.at
        // The qanun runs up to an important note.
        if (p.hand == Hand.QANUN && begins && q > 0.6 && n.weight >= 4 && r.chance((0.1 + 0.4 * orn).toFloat())) { val c = r.range(3, 5); val g = 0.055 * sec; for (i in c downTo 1) out.add(N(p.role, q - i * g, g * 1.6, step(-i), vel * (0.62 - 0.05 * i), late = late)) }
        when {
            long > 0.62 && p.tremolo && (n.weight >= 3) && r.chance((0.4 + 0.1 * orn).toFloat()) -> hit(q, dur * 0.94, x, vel * 0.9, Articulation.TREMOLO)
            // A held note is kept alive with the pick: struck again in eighths or sixteenths, softer, some of them an octave down.
            long > 0.62 && p.hand != Hand.KEYS && r.chance(0.85f) -> {
                // An oud has lost 20 dB after about 0.4 s: where the eighths are slower than that, only sixteenths keep it singing.
                val slow = 0.5 * s.qSec > 0.42 && com.storescore.engine.compose.Ring.of(p.id, x) < 0.75
                val g = if (0.25 * s.qSec > 0.12 && (slow || p.hand == Hand.QANUN || r.chance(0.35f))) 0.25 else 0.5
                val c = (dur / g + 1e-6).toInt().coerceAtLeast(1); val drop = r.chance(0.5f) && x - 12 >= p.low - 5
                for (i in 0 until c) { val back = i % 2 == 1; if (i > 0 && r.chance(0.12f)) continue; hit(q + i * g, if (i == 0) g * 1.6 else g, if (drop && back) x - 12 else x, vel * (if (i == 0) 1.0 else if (back) 0.5 else 0.66)) }
            }
            dur in 0.45..1.01 && long > 0.24 && n.weight >= 3 && r.chance((0.02 + 0.45 * orn).toFloat() * (if (leading) 1f else 0.6f)) -> {
                val g = 0.065 * sec
                if (r.chance(0.55f)) { hit(q, g, x, vel); out.add(N(p.role, q + g, g, step(1), vel * 0.66, late = late)); hit(q + 2 * g, dur - 2 * g, x, vel * 0.85) }
                else { out.add(N(p.role, q, g, step(if (r.chance(0.7f)) 1 else -1), vel * 0.7, late = late)); hit(q + g, dur - g, x, vel) }
            }
            // The double stroke of the pick on an eighth.
            abs(dur - 0.5) < 0.01 && long > 0.26 && r.chance((if (leading) 0.24 else 0.34).toFloat() * (0.1f + orn.toFloat())) -> { hit(q, 0.25, x, vel); hit(q + 0.25, 0.25, x, vel * 0.6) }
            else -> hit(q, dur * (if (p.hand == Hand.KEYS) 1.0 else 1.05), x, vel)
        }
    }

    /** Lazmat: while the tune rests on its landing, somebody else leads over to the next phrase. */
    private fun answers(th: Theme, jobs: Map<Player, Job>, lead: Player?) {
        val r = rng("answers"); val fixed = Rng(Rng.derive(s.themeSeed, "lazma"))
        val able = jobs.filter { it.value == Job.ANSWER }.keys.toList().ifEmpty { jobs.filter { it.value == Job.SHADOW && it.key.hand != Hand.PAD }.keys.toList() }.ifEmpty { listOfNotNull(lead) }
        if (able.isEmpty()) return
        val g = if (0.25 * s.qSec >= 0.13) 0.25 else 0.5
        for ((k, slot) in th.slots.withIndex()) {
            val shape = Rng(Rng.derive(fixed.nextLong(), k.toLong()))
            if (slot.final && s.last) continue
            val open = slot.to - slot.from
            val room = min(open - 0.5, if (shape.chance(0.5f)) 1.5 else 2.0)
            if (room < 0.9) continue
            val n = (room / g + 1e-6).toInt()
            val begin = slot.to - n * g
            val d = fill(shape, slot.degree, slot.next, n)
            val who = if (r.chance(0.7f)) able.take(1) else able.take(2)
            for (p in who) {
                // Keep out of the way of one's own held note.
                out.filter { it.role == p.role && it.q < begin && it.q + it.dur > begin - 0.05 }.forEach { it.dur = max(0.1, begin - it.q - 0.05) }
                for (i in 0 until n) {
                    if (d[i] == Int.MIN_VALUE) continue
                    var e = i + 1; while (e < n && d[e] == Int.MIN_VALUE) e++
                    val up = i + 1 < n && d.drop(i + 1).firstOrNull { it != Int.MIN_VALUE }.let { it != null && it > d[i] }
                    out.add(N(p.role, begin + i * g, (e - i) * g * (if (p.sustained) 1.03 else 1.0), pitch(p, slot.station.cents(d[i], up)), roleVel(p, false) * 1.12 * (if (i % 2 == 0) 1.0 else 0.86), if (p.sustained && i > 0) Articulation.LEGATO else Articulation.NORMAL))
                }
            }
        }
    }

    /** A short flourish from one degree to the next: a run where the way is long, a turn where it is short. MIN_VALUE lengthens the note before. */
    private fun fill(r: Rng, from: Int, to: Int, n: Int): IntArray {
        val o = IntArray(n)
        val figures = when {
            to - from >= 3 -> listOf("0 1 2 3 4 5 6 7", "0 1 0 1 2 3 4 5")
            from - to >= 3 -> listOf("0 -1 -2 -3 -4 -5 -6 -7", "1 0 -1 0 -1 -2 -3 -4")
            else -> listOf("1 2 1 0 -1 0 1 0", "0 1 2 1 2 1 0 1", "2 1 0 -1 0 1 0 -1", "0 -1 0 1 2 1 0 -1", "3 2 1 0 1 0 -1 0", "-1 0 1 0 1 2 1 0")
        }
        val f = r.pick(figures).split(" ").map { it.toInt() }
        for (i in 0 until n) o[i] = from + f[i % 8]
        // Arrive next door to the coming phrase.
        val door = to + if (o[n - 1] <= to) -1 else 1
        var x = door; var i = n - 1
        while (i >= 1 && o[i] != x && abs(o[i] - x) > 0) { o[i] = x; if (abs(o[i - 1] - x) <= 1) break; x += Integer.signum(o[i - 1] - x); i-- }
        if (n >= 4 && r.chance(0.45f)) o[1] = Int.MIN_VALUE
        return o
    }

    // ---- ground: pedals, drones, the riff of the rhythm section

    /** Low open string on the dums, for a player whose twin has the tune. */
    private fun pedal(p: Player, g: List<Int>, chordless: Boolean) {
        val r = rng("pedal-${p.role}")
        val st = s.stations[0]
        for (c in 0 until (s.quarters / s.iqa.quarters + 1e-6).toInt()) for ((k, d) in s.iqa.dums.withIndex()) {
            if (k > 1 && !r.chance(0.6f)) continue
            var y = base(p) - 12 + st.cents(g.getOrElse(c) { 0 }, false) / 100.0; while (y < p.low - 5) y += 12
            out.add(N(p.role, c * s.iqa.quarters + d, 1.0, y, 0.4 * dyn)); if (chordless && k == 0 && p.hand != Hand.PAD) out.add(N(p.role, c * s.iqa.quarters + d + 0.5, 0.5, y + 12, 0.27 * dyn))
        }
    }

    private fun ownPedal(p: Player, th: Theme, g: List<Int>) {
        val r = rng("own")
        val st = s.stations[0]
        for (c in 0 until (s.quarters / s.iqa.quarters + 1e-6).toInt()) for ((k, d) in s.iqa.dums.withIndex()) {
            val q = c * s.iqa.quarters + d
            if (k > 0 && r.chance(0.4f)) continue
            var y = base(p) - 12 + st.cents(g.getOrElse(c) { 0 }, false) / 100.0; if (y < p.low - 7) y += 12
            // Not under a note it would rub against.
            val over = th.notes.lastOrNull { it.at <= q + 0.01 } ?: continue
            if (abs(base(p) + over.cents / 100.0 - y) < 4) continue
            out.add(N(p.role, q, 1.2, y, 0.36 * dyn, late = 0.004))
        }
    }

    /** Tonic and its fifth or fourth, renewed as the ground moves. */
    private fun hold(p: Player, g: List<Int>, v: Double) {
        val cyc = s.iqa.quarters; var c = 0
        val limit = max(1, (9.0 / (cyc * s.qSec)).toInt())
        while (c < g.size) { var e = c + 1; while (e < g.size && g[e] == g[c] && e - c < limit) e++; tones(p, c * cyc, (e - c) * cyc, g[c], v); c = e }
    }

    private fun tones(p: Player, q: Double, d: Double, degree: Int, v: Double) {
        val st = s.stations[0]
        val root = st.cents(degree, false); val fifth = Ground.fifth(st, degree)
        val lo = if (p.hand == Hand.PAD) max(p.low, 43.0) else p.low
        var y = base(p) + root / 100.0; while (y - 12 >= lo) y -= 12; while (y < lo - 0.5) y += 12
        if (p.sustained) {
            out.add(N(p.role, q, d, y, v * dyn, Articulation.LEGATO))
            if (p.hand != Hand.WIND && p.hand != Hand.BOW) out.add(N(p.role, q, d, if (fifth == null) y + 12 else y + (st.cents(fifth, false) - root) / 100.0, v * 0.8 * dyn, Articulation.LEGATO))
        } else {
            // Struck strings repeat their drone in the pulse of the rhythm.
            val step = if (s.part == Part.TAQSIM || s.part == Part.FLOURISH) 1.7 * sec else 1.0
            var x = 0.0; var k = 0
            while (x < d - 0.05) { out.add(N(p.role, q + x, step * 1.3, if (k % 2 == 1 && fifth != null) y + (st.cents(fifth, false) - root) / 100.0 else if (k % 4 == 2) y + 12 else y, v * (if (k % 4 == 0) 0.85 else 0.62) * dyn)); x += step; k++ }
        }
    }

    private fun drone(from: Double, to: Double, v: Double) {
        val able = band.all.filter { it !== band.bass && (it !== voices.getOrNull(s.leader) || band.all.size == 1) }
        val who = able.filter { it.hand == Hand.PAD || it.hand == Hand.SECTION }.ifEmpty { able.filter { it.role == Role.CHORDS || it.role == Role.PAD || it.role == Role.ARP } }.ifEmpty { able.takeLast(1) }
        val piece = max(2.0, 8.0 * sec)
        for (p in who.take(2)) { var q = from; while (q < to - 0.05) { val d = if (to - q < piece * 1.4) to - q else piece; tones(p, q, d, 0, v * (if (p.hand == Hand.PAD) 1.0 else 0.72)); q += d } }
        band.bass?.let { b -> var q = from; val st = s.stations[0]; while (q < to - 0.05) { val d = if (to - q < piece * 1.4) to - q else piece; out.add(N(Role.BASS, q, d, Bass.low(b, s.tonic + st.cents(0, false) / 100.0), 0.5 * dyn)); q += d } }
    }

    /** The drummer's turn: one hand keeps a small figure going softly beneath him, pads and bass hold, and the rest come in for the hand-over. */
    private fun underDrums() {
        val end = if (s.quarters > unitQ * 1.5) s.quarters - unitQ else s.quarters
        val keeper = band.all.filter { it !== band.bass && !it.sustained }.let { l -> l.lastOrNull { it.role != Role.LEAD } ?: l.lastOrNull() } ?: band.all.lastOrNull { it !== band.bass && it.hand != Hand.PAD && it.hand != Hand.WIND }
        if (keeper != null) ostinato(keeper, 0.0, end, 0.44)
        val pads = band.all.filter { it.hand == Hand.PAD && it !== band.bass }
        if (keeper == null && pads.isEmpty()) drone(0.0, end, 0.5) else for (p in pads) tones(p, 0.0, end, 0, 0.42)
        band.bass?.let { b -> val y = Bass.low(b, s.tonic + s.stations[0].cents(0, false) / 100.0); var q = 0.0; while (q < end - 0.05) { out.add(N(Role.BASS, q, min(end - q, s.iqa.quarters * 0.9), y, 0.5 * dyn)); q += s.iqa.quarters } }
        if (end < s.quarters) vamp(end, s.quarters, false)
        Drummers(band, s, out).play()
    }

    /** The figure that carries a rhythm when nobody sings: a short turn around the tonic, the same every time, everybody together. */
    private fun riff(): Pair<Cell, IntArray> {
        val r = Rng(Rng.derive(s.themeSeed, "riff"))
        val m = Cells.of(s.iqa.unitEighths, s.iqa.ternary)
        val c = m.body.filter { it.size in 3..6 && it.at[0] == 0.0 && it.dur.min() >= 0.5 }.ifEmpty { m.end }.let { r.pick(it) }
        val f = r.pick(listOf("0 0 1 0 -1 0", "0 2 1 0 -1 0", "0 1 0 -1 0 0", "0 0 -1 0 1 0", "0 1 2 1 0 -1", "0 -1 0 1 2 1", "0 0 2 1 0 -1")).split(" ").map { it.toInt() }
        return c to IntArray(c.size) { f[it % 6] }
    }

    private fun ostinato(p: Player, from: Double, to: Double, v: Double) {
        val (c, plain) = riff(); val st = s.stations[0]
        val r = rng("ostinato-${p.role}")
        var q = from
        while (q < to - unitQ + 0.01) {
            // Now and then its last notes turn another way.
            val d = plain.copyOf(); if (r.chance(0.45f)) { val k = d.size - 1 - r.nextInt(2); d[k] += if (d[k] >= 1) -1 else 1 }
            for (k in 0 until c.size) { var y = base(p) + st.cents(d[k], k + 1 < d.size && d[k + 1] > d[k]) / 100.0; if (p.role != Role.LEAD && y - 12 >= p.low - 1 && p !== voices.getOrNull(0)) y -= 12
            out.add(N(p.role, q + c.at[k], c.dur[k], y, v * dyn * (0.72 + 0.03 * Cells.of(s.iqa.unitEighths, s.iqa.ternary).weight(c.at[k])), if (p.sustained && k > 0) Articulation.LEGATO else Articulation.NORMAL)) }; q += unitQ }
    }

    private fun vamp(from: Double, to: Double, drums: Boolean = true) {
        val who = band.all.filter { it !== band.bass && it.hand != Hand.PAD }
        // They come in one after the other.
        val some = who.filter { it.hand != Hand.WIND }.ifEmpty { who }.let { l -> if (s.first && l.size > 1) l.takeLast(2) else l }
        for (p in some) ostinato(p, from, to, 0.62)
        for (p in band.all.filter { it.hand == Hand.PAD && it !== band.bass }) tones(p, from, to - from, 0, 0.5)
        band.bass?.let { b -> val (c, d) = riff(); val st = s.stations[0]; var q = from; while (q < to - unitQ + 0.01) { for (k in 0 until c.size) out.add(N(Role.BASS, q + c.at[k], c.dur[k] * 0.95, Bass.low(b, s.tonic + st.cents(d[k], false) / 100.0), 0.66 * dyn)); q += unitQ } }
        if (drums) Drummers(band, s, out).play()
    }

    // ---- taqsim

    private fun taqsim() {
        val metered = s.part == Part.GROOVE_TAQSIM
        val p = voices.getOrNull(s.leader) ?: run { if (metered) Drummers(band, s, out).play() else Drummers(band, s, out).free(); return }
        singing.add(p.role)
        val end = s.quarters - (if (s.part == Part.FLOURISH) 0.0 else 0.0)
        if (metered) {
            val g = List((s.quarters / s.iqa.quarters + 1e-6).toInt()) { 0 }
            for (o in band.all) if (o !== band.bass && o !== p) if (o.hand == Hand.PAD || o.hand == Hand.SECTION || o.role == Role.PAD) hold(o, g, 0.45) else if (o.id != p.id) ostinato(o, 0.0, s.quarters, 0.46)
            band.bass?.let { b -> val th = Theme(s.quarters, unitQ, emptyList(), emptyList(), s.stations, ""); Bass.play(b, Ground.of(th, s), null, s, style, rng("bass"), out, emptyList()) }
            Drummers(band, s, out).play()
        } else if (s.quarters * s.qSec < 0.9) { drone(0.0, end, 0.45); return } else drone(0.0, end, 0.5)
        // Whoever is not holding the drone listens, and answers.
        val busy = out.map { it.role }.toSet()
        val echo = voices.filter { it !== p && it.role !in busy }.let { l -> if (l.isEmpty() || s.part == Part.FLOURISH) null else l[s.index % l.size] }
        Improviser(s, band, p, base(p), rng("taqsim"), metered, orn, dyn, band.all.size == 1, echo).play(out)
    }

    /** Everybody on the tonic with the last dum. */
    private fun finish() {
        val q = s.quarters
        for (p in band.all) {
            if (p === band.bass) { out.add(N(Role.BASS, q, 2.4 * sec, Bass.low(p, s.tonic), 0.72 * dyn, Articulation.ACCENT)); continue }
            var y = base(p); if (p.hand == Hand.PAD) while (y - 12 >= 43) y -= 12
            out.add(N(p.role, q, 2.4 * sec, y, 0.66 * dyn))
            if (!p.sustained && y - 12 >= p.low - 5) out.add(N(p.role, q, 2.4 * sec, y - 12, 0.55 * dyn, late = 0.012))
        }
        Drummers(band, s, out).last(q)
    }
}

/** Slow notes under the tune: which degree supports it in each cycle of the rhythm. */
internal object Ground {
    fun fifth(st: Station, d: Int): Int? = (d + 1..d + 5).firstOrNull { abs(st.cents(it, false) - st.cents(d, false) - 702) < 25 } ?: (d + 1..d + 5).firstOrNull { abs(st.cents(it, false) - st.cents(d, false) - 498) < 25 }

    fun consonance(cents: Int): Double { val c = Math.floorMod(cents, 1200); return when { c < 30 || c > 1170 -> 1.0; abs(c - 702) < 30 -> 0.75; abs(c - 498) < 30 -> 0.35; c in 280..410 -> 0.45; c in 780..920 -> 0.25; else -> -0.55 } }

    fun of(th: Theme, s: Sec): List<Int> {
        val cyc = s.iqa.quarters; val n = (s.quarters / cyc + 1e-6).toInt()
        val o = ArrayList<Int>()
        for (c in 0 until n) {
            val a = c * cyc
            val u = (a / th.unitQ + 1e-6).toInt()
            val st = if (th.stations.isEmpty()) s.stations[0] else if (th.scheme.isEmpty()) th.stations[(u * th.stations.size / max(1, (s.quarters / th.unitQ).toInt())).coerceAtMost(th.stations.size - 1)] else th.stations[u.coerceAtMost(th.stations.size - 1)]
            val notes = th.notes.filter { it.at >= a - 0.01 && it.at < a + cyc }
            // The tonic of the maqam, that of the present jins, or its resting note; anything else would be harmony.
            val r7 = Math.floorMod(st.root, st.maqam.steps)
            val choice = linkedSetOf(0, r7, Math.floorMod(st.rest, st.maqam.steps))
            o.add(choice.maxByOrNull { d ->
                var x = if (d == 0) 0.32 else if (d == r7) 0.24 else 0.0
                if (o.isNotEmpty() && o.last() == d) x += 0.08
                val t = notes.sumOf { it.dur }.coerceAtLeast(0.5)
                for (m in notes) x += m.dur / t * consonance(m.cents - st.cents(d, false)) * (if (m.weight >= 5) 1.4 else 0.8)
                x
            }!!)
        }
        // Verses come home.
        if (o.isNotEmpty() && (th.scheme.endsWith("Q"))) o[o.size - 1] = 0
        return o
    }
}

/** The bass walks with the drummer: tonic on the dum, the fifth or octave with the tak, and a step or two into every new ground. */
internal object Bass {
    private fun floor(p: Player) = if ("sub" in p.id) 28.0 else if ("cello" in p.id || p.hand != Hand.PLUCK && "bass" !in p.id && p.hand != Hand.PAD) 36.0 else 31.0

    fun low(p: Player, pitch: Double): Double {
        val lo = floor(p)
        var x = pitch; while (x >= lo + 12) x -= 12; while (x < lo) x += 12; return x
    }

    fun play(p: Player, g: List<Int>, chords: List<Triad>?, s: Sec, style: StyleSpec, r: Rng, out: MutableList<N>, slots: List<Slot>) {
        val st = s.stations[0]; val cyc = s.iqa.quarters
        val theme = Rng(Rng.derive(s.themeSeed, "bass"))
        val v = 0.62 * (0.78 + 0.3 * s.level)
        val kind = style.bass
        val still = kind == BassId.PEDAL || kind == BassId.ROOTS_LONG || kind == BassId.SUB_SPARSE || kind == BassId.ARCO_LINE || s.level < 0.4
        val dums = s.iqa.dums; val taks = s.iqa.taks
        val lastTak = taks.lastOrNull() ?: 0.0
        val pick = theme.nextInt(3)
        fun y(d: Int) = low(p, s.tonic + st.cents(d, false) / 100.0)
        val floor = floor(p)
        fun near(d: Int, to: Double): Double { var x = s.tonic + st.cents(d, false) / 100.0; while (x - to > 6.5) x -= 12; while (to - x > 6.5) x += 12; if (x < floor) x += 12; return x }
        val n = (s.quarters / cyc + 1e-6).toInt()
        for (c in 0 until n) {
            val q = c * cyc
            val d = chords?.lastOrNull { it.at <= q + 0.01 }?.degree ?: g.getOrElse(c) { 0 }
            val nextQ = q + cyc
            val nd = if (c + 1 < n) chords?.lastOrNull { it.at <= nextQ + 0.01 }?.degree ?: g[c + 1] else 0
            val root = y(d)
            val fifth = Ground.fifth(st, d)?.let { near(it, root) } ?: (root + 12)
            // Longer cycles ask for the root again at every later dum; short ones for one stroke each.
            val hits = ArrayList<Triple<Double, Double, Double>>() // at, pitch, velocity
            hits.add(Triple(0.0, root, 1.0))
            for ((k, x) in dums.drop(1).withIndex()) {
                val main = k == dums.size - 2
                val mid = chords?.lastOrNull { it.at <= q + x + 0.01 }?.degree?.let { y(it) } ?: root
                if (still) { if (main && cyc > 2.5) hits.add(Triple(x, if (s.level > 0.5 && pick > 0) fifth else mid, 0.86)) }
                else hits.add(Triple(x, if (mid != root) mid else if (main && pick == 1 && dums.size > 2) fifth else mid, 0.9))
            }
            if (!still) {
                val first = taks.firstOrNull { it > 0.6 }
                if (first != null && first < (dums.drop(1).lastOrNull() ?: cyc) && pick != 2 && cyc > 2.5) hits.add(Triple(first, if (pick == 0) fifth else root, 0.7))
                if (lastTak > (dums.lastOrNull() ?: 0.0)) hits.add(Triple(lastTak, if (kind == BassId.OCTAVES) root + 12 else fifth, 0.8))
            }
            // Into a new ground by step, on the last eighths of the bar.
            if ((nd != d || c % 4 == 3) && s.level > 0.35 && cyc >= 2) {
                val goal = y(nd); val from = if (nd != d && abs(goal - root) < 2.2) null else nd + (if (theme.chance(0.65f)) -1 else 1)
                if (from != null) { hits.removeAll { it.first > cyc - 0.76 && it.first != 0.0 }; if (!still && cyc >= 4) hits.add(Triple(cyc - 1.0, near(from + (from - nd), goal), 0.7)); hits.add(Triple(cyc - 0.5, near(from, goal), 0.72)) }
            }
            val list = hits.sortedBy { it.first }.distinctBy { it.first }
            for ((k, h) in list.withIndex()) {
                val e = list.getOrNull(k + 1)?.first ?: cyc
                out.add(N(Role.BASS, q + h.first, (e - h.first) * (if (still) 0.98 else 0.86), if ("sub" in p.id && h.second > 48) h.second - 12 else h.second, v * h.third * (0.96 + 0.08 * r.nextDouble())))
            }
        }
    }
}
