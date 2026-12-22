package com.storescore.engine.compose.jewish

import com.storescore.engine.compose.Ranges
import com.storescore.engine.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** How an instrument speaks; ornaments belong to hands and lungs, not to notes on paper. */
internal enum class Family { REED, FLUTE, BOW, VOICE, BRASS, PLUCK, KEYS, BELLOWS, MALLET, PAD }

internal class Player(val id: String) {
    private val v = Ranges.voice(id)
    val lo = v.lo; val hi = v.hi
    val decays = v.decays
    val tremolo = v.tremolo || "cimbalom" in id || "santur" in id
    val family: Family = when {
        has("voice", "choir", "vocal", "humm") -> Family.VOICE
        has("accordion", "organ", "harmonium", "melodica", "bandoneon", "harmonica") -> Family.BELLOWS
        has("pad", "drone", "synth_lead", "soft_lead") -> Family.PAD
        has("flute", "recorder", "whistle", "ney", "shakuhachi", "piccolo", "ocarina") -> Family.FLUTE
        has("clarinet", "sax", "oboe", "bassoon", "duduk", "horn_english", "english_horn", "zurna", "mey") -> Family.REED
        has("trumpet", "trombone", "tuba", "horn", "brass", "cornet", "euphonium") -> Family.BRASS
        has("pizz") -> Family.PLUCK
        has("violin", "viola", "cello", "strings", "string_ens", "erhu", "kemenche", "rebab", "contrabass", "fiddle", "gamba") -> Family.BOW
        has("piano", "rhodes", "wurli", "harpsi", "clav", "celesta") -> Family.KEYS
        has("vibra", "marimba", "xylo", "glock", "bell", "music_box", "kalimba", "steel_pan", "handpan", "bowl") -> Family.MALLET
        else -> if (v.decays) Family.PLUCK else if (v.breathes) Family.REED else Family.BOW
    }
    /** Several notes at once. One fiddle manages two. */
    val chordal = family == Family.KEYS || family == Family.BELLOWS || family == Family.PAD || family == Family.PLUCK || family == Family.MALLET || has("ensemble", "strings", "section", "choir", "quartet", "orchestra")
    val stops = if (chordal) 4 else if (family == Family.BOW) 2 else 1
    private fun has(vararg k: String) = k.any { it in id }
}

/** A note on its way to being played: [at] and [dur] in quarters from the start of the section, [late] in seconds. */
internal class Hit(@JvmField val role: Role, @JvmField val at: Double, @JvmField var dur: Double, @JvmField val pitch: Double, @JvmField val vel: Double, @JvmField val art: Articulation = Articulation.NORMAL, @JvmField val glide: Double = Double.NaN, @JvmField val late: Double = 0.0)

/** Everything one section needs from the set. */
internal class Scene(val outline: Outline, val sec: Sec, val next: Sec?, val book: (TunePlan) -> Tune) {
    val style = outline.style
    val meter = sec.meter
    val genre = sec.tune.genre
    val tune = book(sec.tune)
    val qSec = 60 / sec.bpm
    val barQ = meter.barQ
    val unitQ = meter.unitQ
    val hits = ArrayList<Hit>()
    val level = sec.level
    val strain: Strain? = tune.strains[sec.letter]
    /** The harmony of the section, bar by bar. */
    val bars: List<Bar> = when (sec.part) {
        Part.STRAIN, Part.TAG -> List(sec.bars) { strain!!.at(sec.fromBar + it, sec.first) }
        Part.INTRO, Part.BRIDGE -> List(sec.bars) { i -> val a = tune.strains.getValue('A').bars; if (sec.part == Part.INTRO && introducesTune) a[a.size - sec.bars + i] else home(if (i == sec.bars - 1 && sec.bars > 1) dominant() else tonicChord()) }
        Part.ENDING -> List(sec.bars) { home(tonicChord()) }
        Part.FREE -> FreeSong.harmony(this)
    }
    val introducesTune: Boolean get() = sec.bars <= tune.strains.getValue('A').bars.size && sec.bars >= 2 && Rng(Rng.derive(sec.seed, "intro")).chance(0.5f)
    private val hasSecond = Role.COUNTER in sec.roles && outline.leader == Role.LEAD
    /** What was planned for a third hearing, or what these players can do instead. */
    val twist: Twist = run {
        val l = outline.leader
        if (l == null || strain == null || sec.twist != Twist.OCTAVE && sec.twist != Twist.THIRDS) sec.twist
        else if (sec.twist == Twist.OCTAVE && TunePlayers.shift(this, l, strain.tones) != 0) Twist.OCTAVE
        else if (sec.knowsThirds) Twist.HALF
        else if (hasSecond || harmonist() != null || player(l).stops > 1) Twist.THIRDS else Twist.HALF
    }
    /** Without a second fiddle the accordionist leaves his chords and plays the second voice. */
    val helper: Role? = if (twist == Twist.THIRDS && !hasSecond) harmonist() else null
    private fun harmonist() = listOf(Role.CHORDS, Role.ARP, Role.PAD).firstOrNull { it in sec.roles && it != outline.leader && player(it).stops > 1 }
    fun rng(label: String) = Rng(Rng.derive(sec.seed, label))
    fun home(chord: String) = Schemes.parse(chord, sec.tune.mode)[0]
    fun tonicChord() = if (sec.tune.mode.minorThird) "1m" else "1"
    fun dominant() = when (sec.tune.mode) { Shteyger.FREYGISH -> "b7m"; Shteyger.MAGEN_AVOT, Shteyger.DORIAN -> "b7"; Shteyger.MI_SHEBERACH -> "5m"; Shteyger.PHRYGIAN -> "b2"; else -> "5" }
    fun player(r: Role) = Player(style.instruments.getValue(r))
    fun chordAt(q: Double): Chord { val i = (q / barQ + 1e-6).toInt().coerceIn(0, bars.size - 1); return bars[i].chord(((q - i * barQ) / unitQ + 1e-6).toInt(), meter.units) }
    fun add(r: Role, at: Double, dur: Double, pitch: Double, vel: Double, art: Articulation = Articulation.NORMAL, glide: Double = Double.NaN, late: Double = 0.0) {
        if (dur > 0 && at < sec.quarters + 1e-9) hits.add(Hit(r, at, dur, pitch, vel, art, glide, late))
    }
}

/** Plays a section: the parts are written by the players below, then put on the clock together. */
internal object Performer {
    fun play(outline: Outline, index: Int, book: (TunePlan) -> Tune): List<NoteEvent> {
        val sec = outline.sections[index]
        val s = Scene(outline, sec, outline.sections.getOrNull(index + 1), book)
        val leader = outline.leader
        when (sec.part) {
            Part.STRAIN, Part.TAG -> { if (leader != null) TunePlayers.strain(s, leader); Band.accompany(s) }
            Part.FREE -> FreeSong.play(s, leader)
            Part.INTRO, Part.BRIDGE -> { if (leader != null) TunePlayers.intro(s, leader); Band.accompany(s) }
            Part.ENDING -> Endings.play(s, leader)
        }
        Breath.keep(s) { warp(s, it) * s.qSec }
        return clock(s, outline)
    }

    /** Everyone breathes together: song lingers at phrase ends, dance keeps step. */
    private fun warp(s: Scene, q: Double): Double {
        var x = q
        val depth = when (s.genre) { Genre.DVEYKES -> 0.30; Genre.SONG -> 0.14; Genre.LADINO, Genre.WALTZ -> 0.06; Genre.TISH -> 0.05; else -> 0.0 }
        if (depth > 0 && s.sec.part != Part.ENDING && s.sec.part != Part.FREE) {
            val p = minOf(4, s.sec.bars) * s.barQ; val k = q / p
            if (k <= s.sec.bars / 4.0) x += depth * sin(2 * PI * (k - Math.floor(k)))
        }
        if (s.style.swing > 0.05f) {
            val beat = if (s.barQ / s.meter.units <= 0.25) 0.5 else 1.0
            val f = x / beat - Math.floor(x / beat)
            val turn = 0.5 + s.style.swing / 6.0
            x = (Math.floor(x / beat) + if (f < 0.5) f / 0.5 * turn else turn + (f - 0.5) / 0.5 * (1 - turn)) * beat
        }
        if (s.sec.part == Part.ENDING && Endings.slow(s)) x += 0.22 * q * q / s.sec.quarters
        return x
    }

    private val looseness = mapOf(Role.DRUMS to 0.003, Role.PERC to 0.004, Role.BASS to 0.004, Role.CHORDS to 0.006, Role.ARP to 0.006, Role.PAD to 0.01, Role.LEAD to 0.007, Role.COUNTER to 0.008)

    private fun clock(s: Scene, o: Outline): List<NoteEvent> {
        val out = ArrayList<NoteEvent>(s.hits.size)
        val span = s.sec.endFrame - s.sec.startFrame
        val ending = s.sec.part == Part.ENDING
        // The bar line of the next section stays where the plan put it; only the ending may stretch into its own ring.
        val scale = if (ending) 1.0 else span / SAMPLE_RATE.toDouble() / (s.sec.quarters * s.qSec)
        // The last chord is struck together, and is written with the tonic last.
        val last = if (ending) s.hits.maxOfOrNull { it.at } ?: 0.0 else Double.MAX_VALUE
        for (r in Role.entries) {
            val mine = s.hits.filter { it.role == r }.sortedWith(compareBy({ it.at }, { it.pitch }))
            val rng = s.rng("hands-$r"); val wide = looseness.getValue(r) * (if (s.genre.mood == Mood.POP) 0.5 else 1.0)
            var drift = 0.0; var before = -1.0; var noise = 0.0
            for (h in mine) {
                if (h.at != before) { drift = drift * 0.75 + rng.gaussian() * wide * 0.6; noise = rng.gaussian() * wide * 0.4; before = h.at }
                if (h.at > last - 0.6) { drift = 0.0; noise = 0.0 }
                val t0 = warp(s, h.at) * s.qSec * scale; val t1 = warp(s, h.at + h.dur) * s.qSec * scale
                val f = s.sec.startFrame + ((t0 + drift + noise + h.late).coerceAtLeast(0.0) * SAMPLE_RATE).toLong().coerceIn(0, maxOf(0, span - 1))
                var end = f + (maxOf(0.045, t1 - t0) * SAMPLE_RATE).toLong()
                end = minOf(end, o.totalFrames - (0.7 * SAMPLE_RATE).toLong())
                if (end - f < 700) { if (o.totalFrames - f < SAMPLE_RATE) continue; end = minOf(f + 1200, o.totalFrames) }
                val vel = (h.vel * (1 + rng.gaussian() * 0.045)).coerceIn(0.03, 1.0)
                out.add(NoteEvent(r, f, (end - f).toInt(), h.pitch.toFloat(), vel.toFloat(), h.art, h.glide.toFloat()))
            }
        }
        out.sortWith(compareBy({ it.start }, { ending && it.role != Role.DRUMS && it.role != Role.PERC && Math.floorMod(Math.round(it.pitch) - s.sec.tonic, 12) == 0 }, { it.role.ordinal }, { it.pitch }))
        return out
    }
}

/** The tune and its second voice. */
internal object TunePlayers {
    /** Octave in which a player takes a line whose home tonic is [tonic]. */
    fun octave(p: Player, tonic: Int, tones: List<Tone>): Double {
        if (tones.isEmpty()) return tonic.toDouble()
        val lo = tones.minOf { it.sem }; val hi = tones.maxOf { it.sem }; val mid = tones.sumOf { it.sem * it.dur } / tones.sumOf { it.dur }.toDouble()
        var best = tonic.toDouble(); var x = Double.MAX_VALUE
        for (k in -3..3) {
            val t = tonic + 12.0 * k
            val c = maxOf(0.0, p.lo - (t + lo)) * 3 + maxOf(0.0, t + hi - p.hi) * 3 + abs(t + mid - (p.lo + p.hi) / 2) * 0.35 + abs(k) * 0.4
            if (c < x) { x = c; best = t }
        }
        return best
    }

    private fun fit(p: Player, x: Double): Double { var y = x; while (y < p.lo - 3 && y + 12 <= p.hi + 3) y += 12; while (y > p.hi + 3 && y - 12 >= p.lo - 3) y -= 12; return y }

    /** The strain as sung this time: right ending, upbeat of what follows, small changes on a repeat. */
    fun tones(s: Scene): List<Tone> {
        val st = s.strain!!; val u = s.meter.units
        var list = st.tones
        if (s.sec.first && st.open != null) list = list.filter { it.bar < st.bars.size - 1 } + st.open
        if (s.sec.part == Part.TAG) list = list.filter { it.bar >= s.sec.fromBar }.map { Tone(it.at - s.sec.fromBar * u, it.dur, it.degree, it.sem, it.bar - s.sec.fromBar) }
        val len = s.sec.bars * u
        val n = s.next
        val up = if (n != null && n.part == Part.STRAIN && n.tune === s.sec.tune) s.book(n.tune).strains.getValue(n.letter).pickup else emptyList()
        if (up.isEmpty()) return list
        val from = len + up.first().at
        val out = ArrayList<Tone>()
        for (t in list) if (t.at < from) out.add(if (t.at + t.dur > from) Tone(t.at, from - t.at, t.degree, t.sem, t.bar) else t)
        for (t in up) out.add(Tone(len + t.at, t.dur, t.degree, t.sem, s.sec.bars - 1))
        return out
    }

    private fun seat(s: Scene, p: Player, role: Role, whole: List<Tone>) = if (role == Role.LEAD) s.sec.tonic.toDouble() else octave(p, s.sec.tonic, whole)

    /** An octave up if the instrument has it, else down, else none. */
    fun shift(s: Scene, role: Role, whole: List<Tone>): Int {
        val p = s.player(role); val base = seat(s, p, role, whole)
        return if (base + 12 + whole.maxOf { it.sem } <= p.hi + 1) 12 else if (base - 12 + whole.minOf { it.sem } >= p.lo - 1) -12 else 0
    }

    fun strain(s: Scene, leader: Role) {
        val sec = s.sec; val all = tones(s)
        val varied = if (sec.statement > 0) vary(s, all) else all
        val second = Role.COUNTER.takeIf { it in sec.roles && leader == Role.LEAD }
        val bright = sec.letter == 'C' || sec.level > 0.7
        when (if (second == null) Second.REST else if (s.twist == Twist.THIRDS) Second.THIRDS else sec.second) {
            Second.LEADS -> { line(s, second!!, varied, 0.09, true); answers(s, leader, varied, 0.0) }
            Second.TRADES -> {
                val half = sec.bars / 2 * s.meter.units
                val a = varied.filter { it.at < half }; val b = varied.filter { it.at >= half }
                line(s, leader, a, 0.0, true, a + b); line(s, second!!, b, 0.09, true, a + b)
            }
            Second.THIRDS -> { line(s, leader, varied, 0.0, true); line(s, second!!, thirds(s, varied), -0.04, false) }
            Second.UNISON -> { line(s, leader, varied, 0.0, true); line(s, second!!, all, -0.02, false) }
            Second.SHADOW -> { line(s, leader, varied, 0.0, true); line(s, second!!, shadow(s, all), -0.05, false) }
            Second.TENOR -> { line(s, leader, varied, 0.0, true); tenor(s, second!!) }
            Second.ANSWER -> { line(s, leader, varied, 0.0, true); answers(s, second!!, varied, 0.0) }
            Second.REST -> {
                line(s, leader, varied, if (bright) 0.02 else 0.0, true)
                // A player of many strings answers for the missing second fiddle.
                if (s.helper != null) line(s, s.helper, thirds(s, varied), -0.03, false)
                else if (s.twist == Twist.THIRDS && s.player(leader).stops > 1) line(s, leader, thirds(s, varied).filter { it.dur * s.unitQ * s.qSec > 0.2 }, -0.12, false)
            }
        }
        if (s.outline.solo) LeftHand.play(s, leader)
    }

    /** What the pitch a step away would be, in the mode of the moment. */
    private fun step(s: Scene, t: Tone, by: Int): Int { val b = s.bars[t.bar.coerceIn(0, s.bars.size - 1)]; return b.sem(t.degree + by, b.chord(t.at % s.meter.units, s.meter.units)) }

    private fun vary(s: Scene, list: List<Tone>): List<Tone> {
        val r = s.rng("vary"); val u = s.meter.units; val out = ArrayList<Tone>()
        val busy = 0.10 + 0.22 * s.style.ornament + 0.10 * s.style.density + 0.03 * s.sec.statement.coerceAtMost(4)
        for ((i, t) in list.withIndex()) {
            val n = list.getOrNull(i + 1); val bar = t.at / u
            val close = bar % 4 == 3
            val unitSec = s.unitQ * s.qSec
            if (!close && n != null && t.dur in 2..4 && unitSec > 0.095 && r.chance(busy.toFloat()) && n.at == t.at + t.dur) {
                val gap = n.degree - t.degree
                val half = t.dur / 2
                if (t.dur == 2 || t.dur == 4) {
                    // Filled in by step where the tune skips, by the upper neighbour where it stays.
                    val d = if (gap in 2..3) t.degree + 1 else if (gap in -3..-2) t.degree - 1 else if (gap == 0 || gap == -1) t.degree + 1 else t.degree - 1
                    val b = s.bars[t.bar.coerceIn(0, s.bars.size - 1)]; val x = b.sem(d, b.chord((t.at + half) % u, u))
                    if (abs(x - t.sem) <= 3) { out.add(Tone(t.at, half, t.degree, t.sem, t.bar)); out.add(Tone(t.at + half, t.dur - half, d, x, t.bar)); continue }
                }
            }
            out.add(t)
        }
        return out
    }

    /** Second voice below in thirds and sixths, moving to the chord where the third would grate. */
    private fun thirds(s: Scene, list: List<Tone>): List<Tone> = list.map { t ->
        val b = s.bars[t.bar.coerceIn(0, s.bars.size - 1)]; val at = t.at % s.meter.units; val ch = b.chord(at, s.meter.units)
        var d = t.degree - 2
        if (s.meter.strong[at] || t.dur > 2) { val options = listOf(-2, -3, -5, -4); d = t.degree + (options.firstOrNull { ch.has(b.sem(t.degree + it, ch)) } ?: -2) }
        Tone(t.at, t.dur, d, b.sem(d, ch), t.bar)
    }

    /** The same tune as another player remembers it: fewer notes, joined where the leader divides. */
    private fun shadow(s: Scene, list: List<Tone>): List<Tone> {
        val r = s.rng("shadow"); val out = ArrayList<Tone>()
        for (t in list) {
            val at = t.at % s.meter.units
            if (out.isNotEmpty() && !s.meter.strong[at] && t.dur <= 2 && at % 2 == 1 && out.last().at + out.last().dur == t.at && r.chance(0.6f)) { val p = out.removeAt(out.size - 1); out.add(Tone(p.at, p.dur + t.dur, p.degree, p.sem, p.bar)) } else out.add(t)
        }
        return out
    }

    /** A long line through the chords, the trombone's or the cello's. */
    private fun tenor(s: Scene, role: Role) {
        val p = s.player(role); val u = s.meter.units; val list = ArrayList<Tone>()
        val centre = 0
        var last = 7
        for (i in s.bars.indices) {
            val b = s.bars[i]
            val slots = if (b.chords.size == 2) listOf(0 to u / 2, u / 2 to u - u / 2) else if (i % 4 == 3 && u == 8) listOf(0 to 4, 4 to 2, 6 to 2) else listOf(0 to u)
            for ((k, x) in slots.withIndex()) {
                val ch = b.chord(x.first, u)
                val near = (b.degree(last - 7)..b.degree(last + 7)).filter { ch.has(b.sem(it, ch)) }.minByOrNull { val q = b.sem(it, ch); abs(q - last) + (if (Math.floorMod(q, 12) == ch.root) 1.5 else 0.0) + abs(q - centre - 5) * 0.2 } ?: b.degree(last)
                // On the way out of a phrase it walks.
                val d = if (slots.size == 3 && k == 2) near + (if (last > 6) -1 else 1) else near
                last = b.sem(d, ch)
                if (list.isNotEmpty() && list.last().sem == last && list.last().at + list.last().dur == i * u + x.first && list.last().dur < u) { val y = list.removeAt(list.size - 1); list.add(Tone(y.at, y.dur + x.second, y.degree, y.sem, y.bar)) } else list.add(Tone(i * u + x.first, x.second, d, last, i))
            }
        }
        line(s, role, list, -0.10, false)
    }

    /** Where the tune holds its breath, somebody has something to say about it. */
    private fun answers(s: Scene, role: Role, list: List<Tone>, extra: Double) {
        val r = s.rng("answers-$role"); val u = s.meter.units
        val out = ArrayList<Tone>()
        for (i in 0 until s.sec.bars) {
            val inBar = list.filter { it.at / u == i }
            val hold = inBar.lastOrNull() ?: continue
            val room = (i + 1) * u - hold.at
            val phrase = i % 4 == 3
            if (room < u / 2 || !(phrase || r.chance(0.4f)) || i == s.sec.bars - 1 && s.next?.part == Part.ENDING) continue
            val later = list.firstOrNull { it.at >= (i + 1) * u }
            // Pickup notes are the leader's; the answer is out of the way by then.
            val stop = if (inBar.size > 1 && hold.at - inBar[inBar.size - 2].at <= 2 && room < u / 2) continue else (i + 1) * u
            val from = maxOf(hold.at + (if (u == 8) 2 else 2), i * u + u / 2 - (if (room >= u) 2 else 0)).coerceAtMost(stop - 2)
            val b = s.bars[i]; val ch = b.chord(u - 1, u)
            val target = later?.sem ?: hold.sem
            val fast = s.unitQ * s.qSec < 0.17 || s.genre.mood == Mood.SLOW && s.unitQ * s.qSec < 0.4
            val n = if (fast || r.chance(0.4f)) stop - from else (stop - from + 1) / 2
            if (n < 2) continue
            val len = (stop - from) / n
            val goal = (b.degree(target) - 1..b.degree(target) + 5).filter { ch.has(b.sem(it, ch)) }.let { if (it.isEmpty()) b.degree(target) else r.pick(it) }
            val dir = if (r.chance(0.6f)) 1 else -1
            for (k in 0 until n) { val d = goal - dir * (n - 1 - k); out.add(Tone(from + k * len, len, d, b.sem(d, ch), i)) }
        }
        if (out.isNotEmpty()) line(s, role, out, -0.03 + extra, false)
    }

    /**
     * Puts a line into one player's hands: octave, slurs, accents, and the ornaments that instrument makes. Krekhts is the sob after the
     * note: the tone stops short and a quick, half-swallowed upper note breaks off it.
     */
    fun line(s: Scene, role: Role, list: List<Tone>, louder: Double, leads: Boolean, whole: List<Tone> = list) {
        if (list.isEmpty()) return
        val p = s.player(role); val r = s.rng("line-$role"); val u = s.meter.units
        val base = (if (leads) seat(s, p, role, whole) else octave(p, s.sec.tonic, whole)) + (if (leads && s.twist == Twist.OCTAVE && role == s.outline.leader) shift(s, role, s.strain!!.tones) else 0)
        val orn = if (leads) (s.style.ornament + 0.06 * s.sec.statement.coerceAtMost(3)).coerceAtMost(0.95) else s.style.ornament * 0.5
        val slow = s.genre.mood == Mood.SLOW || s.genre.mood == Mood.WALK && s.genre != Genre.MARCH && s.genre != Genre.TERKISH
        val old = s.genre.klezmer || s.genre == Genre.DVEYKES || s.genre == Genre.TISH
        val hi = list.maxOf { it.sem }; val low = list.minOf { it.sem }
        var slurred = 0; var adorned = -99; var graced = -99
        for ((i, t) in list.withIndex()) {
            val n = list.getOrNull(i + 1); val b = list.getOrNull(i - 1)
            val at = t.at * s.unitQ; val q = t.dur * s.unitQ; val sec = q * s.qSec
            val x = t.at % u; val bar = t.at / u
            val joined = n != null && n.at == t.at + t.dur
            val song = s.genre.mood == Mood.SLOW
            // A slow phrase of two bars is one breath.
            val end = !joined || (if (song) bar % 2 == 1 && t.at % u + t.dur >= u && t.dur * 4 >= u else bar % 4 == 3 && t.dur >= u / 2)
            val pitch = fit(p, base + t.sem)
            // Phrases swell to their middle; the first beat leans; the summit rings.
            val arch = sin(PI * ((t.at % (4 * u)) + 0.5) / (4.0 * u))
            var v = 0.50 + 0.17 * s.level + 0.07 * arch + louder
            // Alone with a slow line, a singer grows as it climbs and gives way as it sinks.
            if (song) v += 0.22 * (s.level - 0.5) + 0.09 * (arch - 0.5) + 0.16 * ((t.sem - low).toDouble() / maxOf(5, hi - low) - 0.45)
            if (x == 0) v += if (song) 0.03 else 0.07 else if (s.meter.strong[x]) v += 0.035 else v -= 0.03
            if (t.sem == hi && t.dur >= 2) v += 0.04
            if (end) v -= 0.03
            val from = if (b != null && b.at + b.dur == t.at) base + b.sem else Double.NaN
            val rise = if (b != null) t.sem - b.sem else 0
            var glide = Double.NaN
            val sings = p.family == Family.VOICE || p.family == Family.BOW || p.family == Family.REED || p.family == Family.PAD && p.id.contains("lead")
            if (sings && sec > 0.3 && (x == 0 || s.meter.strong[x]) && r.chance((0.08 + 0.35 * orn).toFloat())) glide = pitch - (if (rise >= 3 && r.chance(0.4f)) 2.0 else 1.0)
            else if (sings && old && !from.isNaN() && rise in -7..-3 && sec > 0.25 && r.chance((0.4 * orn).toFloat())) glide = pitch - rise.toDouble().coerceIn(-5.0, -1.0)

            // In a slow song the voice carries itself over to the next tone, mostly into the longer one.
            else if (song && sings && !from.isNaN() && b!!.sem != t.sem && abs(rise) <= 5 && sec > 0.35 && r.chance(if (p.chordal) 0.2f else if (t.dur > b.dur) 0.6f else 0.3f)) glide = pitch - rise

            // Tonguing: running notes go in slurred pairs, repeated notes and dance beats are separated, song is joined.
            val same = b != null && b.sem == t.sem
            val short = t.dur == 1 && !slow
            val art: Articulation
            if (short) { slurred = if (b != null && b.dur == 1 && !same) slurred + 1 else 0; art = if (slurred % 2 == 1) Articulation.LEGATO else Articulation.NORMAL } else { slurred = 0; art = if (slow && joinedBack(b, t) && !same) Articulation.LEGATO else if (!slow && x == 0 && s.level > 0.6 && t.dur >= 2) Articulation.ACCENT else Articulation.NORMAL }
            val gate = when { end -> if (sec > 1.2) 0.9 else 0.82; slow -> if (n != null && n.sem == t.sem) 0.88 else 1.0; short -> if (slurred % 2 == 0 && joined) 1.0 else 0.8; t.dur == 2 -> if (s.genre.mood == Mood.DANCE) 0.72 else 0.86; else -> 0.86 }

            val up = pitch + (step(s, t, 1) - t.sem); val down = pitch + (step(s, t, -1) - t.sem)
            val falls = n != null && n.sem < t.sem
            fun sec(x: Double) = x / s.qSec
            val sustained = !p.decays && p.family != Family.PAD
            val agile = p.family != Family.VOICE && p.family != Family.PAD
            // One sob to a phrase half, one turn to a bar: more than that is a mannerism.
            val free = t.at - adorned >= 2 * u; val light = t.at - graced >= u && t.at != adorned
            when {
                // The held tone.
                free && sec > 1.0 && sustained && agile && old && r.chance((0.10 + 0.45 * orn).toFloat()) -> {
                    adorned = t.at
                    val hold = q * gate * 0.55
                    s.add(role, at, hold, pitch, v, art, glide)
                    s.add(role, at + hold, q * gate - hold, pitch, v * 0.95, Articulation.TRILL, up)
                }
                free && sec > 0.42 && old && sings && !(p.family == Family.VOICE && p.chordal) && (falls || end) && r.chance((0.10 + 0.5 * orn).toFloat()) -> { adorned = t.at; krekhts(s, role, at, q * gate, pitch, up, v, art, glide) }
                sec > 0.9 && p.tremolo -> s.add(role, at, q * 0.95, pitch, v, Articulation.TREMOLO, glide)
                // Dreydl: the note is spun over its upper neighbour on the way in.
                light && sec > 0.19 && agile && (x == 0 || s.meter.strong[x]) && r.chance((if (s.genre.klezmer) 0.34 * orn else 0.16 * orn).toFloat()) -> {
                    graced = t.at
                    val g = sec(minOf(0.075, sec * 0.22))
                    s.add(role, at, g, pitch, v * 0.95, art, Double.NaN)
                    s.add(role, at + g, g, up, v * 0.8, Articulation.LEGATO)
                    s.add(role, at + 2 * g, maxOf(g, q * gate - 2 * g), pitch, v, Articulation.LEGATO)
                }
                // Grace note, crushed from above in old music and from below at a rise.
                light && sec > 0.17 && agile && r.chance((0.30 * orn).toFloat()) -> {
                    graced = t.at
                    val g = sec(minOf(0.055, sec * 0.2))
                    s.add(role, at, g, if (rise > 0 && r.chance(0.6f)) down else up, v * 0.7, art)
                    s.add(role, at + g, q * gate - g, pitch, v, if (p.decays) Articulation.NORMAL else Articulation.LEGATO)
                }
                else -> s.add(role, at, q * gate, pitch, v, art, glide)
            }
        }
    }

    private fun joinedBack(b: Tone?, t: Tone) = b != null && b.at + b.dur == t.at

    fun krekhts(s: Scene, role: Role, at: Double, q: Double, pitch: Double, up: Double, v: Double, art: Articulation, glide: Double) {
        val sob = 0.085 / s.qSec
        val main = (q * 0.8).coerceAtMost(q - 1.6 * sob)
        s.add(role, at, main, pitch, v, art, glide)
        s.add(role, at + main, sob, up, v * 0.62, Articulation.LEGATO, pitch)
    }

    fun intro(s: Scene, leader: Role) {
        val r = s.rng("lead-in"); val u = s.meter.units
        val unaccompanied = s.sec.roles.none { it != leader && it != Role.DRUMS && it != Role.PERC && it != Role.COUNTER }
        if (s.sec.part == Part.BRIDGE || unaccompanied && !s.introducesTune) {
            // With nobody to fill the gap the player holds the fifth until the tune comes round.
            if (unaccompanied) { val b = s.bars[0]; val d = b.degree(7); line(s, leader, join(s, List(s.sec.bars) { i -> Tone(i * u, u, d - 3 * (i % 2), b.sem(d - 3 * (i % 2)), i) }, pickup(s)), -0.08, true); if (s.outline.solo) LeftHand.play(s, leader) } else upbeat(s, leader)
            return
        }
        if (s.introducesTune) {
            // The last phrase of the tune, by whoever does not lead it, so the ear already knows where home is.
            val a = s.tune.strains.getValue('A'); val from = a.bars.size - s.sec.bars
            val list = a.tones.filter { it.bar >= from }.map { Tone(it.at - from * u, it.dur, it.degree, it.sem, it.bar - from) }
            val who = if (Role.COUNTER in s.sec.roles && r.chance(0.6f)) Role.COUNTER else leader
            val lead = pickup(s)
            line(s, who, if (who == leader) join(s, list, lead) else list, -0.05, who == leader)
            if (who != leader) upbeat(s, leader)
            if (s.outline.solo) LeftHand.play(s, leader)
            return
        }
        if (s.genre.klezmer && s.genre.mood == Mood.DANCE && s.sec.bars >= 2 && !s.player(leader).decays) {
            // The clarinet calls the dancers: a long trilled fifth and a run into the tune.
            val b = s.bars[0]; val p = s.player(leader); val d = 4
            val pitch = fit(p, s.sec.tonic + b.sem(d).toDouble()); val hold = (s.sec.bars - 1) * s.barQ
            s.add(leader, 0.0, hold * 0.4, pitch, 0.6, Articulation.NORMAL, pitch - 2)
            s.add(leader, hold * 0.4, hold * 0.6, pitch, 0.64, Articulation.TRILL, pitch + b.sem(d + 1) - b.sem(d))
            val run = List(u / 2) { k -> val g = d - k; Tone((s.sec.bars - 1) * u + k, 1, g, b.sem(g), s.sec.bars - 1) }
            line(s, leader, join(s, run, pickup(s)), 0.0, true)
        } else upbeat(s, leader)
        if (s.outline.solo) LeftHand.play(s, leader)
    }

    private fun pickup(s: Scene): List<Tone> { val n = s.next ?: return emptyList(); return if (n.part == Part.STRAIN) s.book(n.tune).strains.getValue(n.letter).pickup else emptyList() }

    private fun join(s: Scene, list: List<Tone>, up: List<Tone>): List<Tone> {
        if (up.isEmpty()) return list
        val len = s.sec.bars * s.meter.units
        val from = len + up.first().at
        return list.filter { it.at < from }.map { if (it.at + it.dur > from) Tone(it.at, from - it.at, it.degree, it.sem, it.bar) else it } + up.map { Tone(len + it.at, it.dur, it.degree, it.sem, s.sec.bars - 1) }
    }

    private fun upbeat(s: Scene, leader: Role) {
        val n = s.next ?: return
        val up = pickup(s); if (up.isEmpty() || leader !in s.sec.roles && leader !in n.roles) return
        val len = s.sec.bars * s.meter.units
        val p = s.player(leader)
        for ((i, t) in up.withIndex()) s.add(leader, (len + t.at) * s.unitQ, t.dur * s.unitQ * 0.9, fit(p, n.tonic + t.sem.toDouble()), 0.5 + 0.03 * i, if (i > 0 && s.genre.mood != Mood.DANCE) Articulation.LEGATO else Articulation.NORMAL)
    }
}

/** When one keyboard, guitar or accordion is the whole band, its other hand keeps the time. */
internal object LeftHand {
    fun play(s: Scene, role: Role) {
        val p = s.player(role); if (!p.chordal) return
        val dance = s.genre.mood == Mood.DANCE || s.genre == Genre.MARCH
        val low = maxOf(36.0, minOf(p.lo - 14, 45.0))
        for ((i, b) in s.bars.withIndex()) for (half in b.chords.indices) {
            val ch = b.chords[half]; val at = i * s.barQ + half * s.barQ / 2; val len = s.barQ / b.chords.size
            val root = low + Math.floorMod(s.sec.tonic + ch.root - low.toInt(), 12)
            val upper = Band.voicing(ch, s.sec.tonic, root + 11, 3)
            if (dance) {
                s.add(role, at, len * 0.22, root, 0.42); for (x in upper) s.add(role, at + len * 0.25, len * 0.15, x, 0.28)
                if (len >= s.barQ - 0.01) { s.add(role, at + len * 0.5, len * 0.2, if (root + 7 > low + 13) root - 5 else root + 7, 0.38); for (x in upper) s.add(role, at + len * 0.75, len * 0.15, x, 0.27) }
            } else {
                s.add(role, at, len * 0.95, root, 0.38)
                val steps = if (len / 0.5 > 5) listOf(1 to root + 7, 2 to upper[1], 3 to upper[2], 4 to upper[1], 6 to upper[0]) else listOf(1 to root + 7, 2 to upper[1], 3 to upper[2])
                for ((k, x) in steps) if (k * 0.5 < len) s.add(role, at + k * 0.5, minOf(len - k * 0.5, 1.5), x, 0.26)
            }
        }
    }
}
