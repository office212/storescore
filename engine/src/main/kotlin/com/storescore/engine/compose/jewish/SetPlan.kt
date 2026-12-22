package com.storescore.engine.compose.jewish

import com.storescore.engine.compose.Ranges
import com.storescore.engine.compose.Ring
import com.storescore.engine.model.*
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

internal enum class Part { INTRO, STRAIN, TAG, BRIDGE, FREE, ENDING }

/** Who carries the tune in a section, and what the second voice does. */
internal enum class Second { REST, ANSWER, THIRDS, TENOR, SHADOW, UNISON, LEADS, TRADES }

/** What is different when a strain comes round the third time, so that nobody has to be told. */
internal enum class Twist { NONE, /** The leader goes up or down an octave. */ OCTAVE, /** Thirds or sixths under the tune. */ THIRDS, /** Tune, bass and clapping hands. */ CLAP, /** The band at half the pace under the same tune. */ HALF }

internal enum class Texture { FULL, LIGHT, /** Tune over drums or bass alone, the way a band drops out before it comes back. */ BREAK, /** The tune by itself with one accompanist. */ ALONE }

/** One tune of the set: its key, tempo and shape. [seed] is shared when the opening tune comes home at the end. */
internal class TunePlan(
    val index: Int, val genre: Genre, val meter: Meter, val mode: Shteyger, val tonic: Int, val compass: Compass, val form: String, val bars: Int,
    var bpm: Double, val seed: Long, val share: Double, val level: Double, val still: Boolean, val free: Genre?, val lead: Int, val intro: Int,
) {
    val barSec get() = meter.barQ * 60 / bpm
}

internal class Sec(
    val index: Int, val part: Part, val tune: TunePlan, val letter: Char, /** How often this strain has been heard in this tune. */ val statement: Int,
    val first: Boolean, val fromBar: Int, val bars: Int, val seed: Long,
) {
    var bpm = 0.0
    var startSec = 0.0
    var seconds = 0.0
    var startFrame = 0L
    var endFrame = 0L
    var level = 0.5
    var texture = Texture.FULL
    var second = Second.REST
    var roles: Set<Role> = emptySet()
    var lift = 0
    var twist = Twist.NONE
    /** The strain was first heard in thirds, so thirds are no news here. */
    var knowsThirds = false
    val meter get() = tune.meter
    val quarters get() = bars * meter.barQ
    val tonic get() = tune.tonic + lift
}

internal class Outline(val style: StyleSpec, val sections: List<Sec>, val tunes: List<TunePlan>, val totalFrames: Long, val seed: Long, val leader: Role?, val solo: Boolean)

/** Lays out a set: which tunes, in which keys and speeds, how often round, and exactly how long. */
internal object SetPlan {
    private val melodic = listOf(Role.LEAD, Role.COUNTER, Role.CHORDS, Role.ARP, Role.PAD, Role.BASS)
    private class Item(val part: Part, val letter: Char, val statement: Int, val first: Boolean, val fromBar: Int, val bars: Int)

    fun plan(style: StyleSpec, seed: Long, durationSec: Int, turn: Long = seed): Outline {
        val rng = Rng(Rng.derive(seed, "set"))
        val leader = melodic.firstOrNull { it in style.instruments }
        val solo = leader != null && melodic.count { it in style.instruments } == 1
        val exact = style.bpmLow == style.bpmHigh
        val total = durationSec.toDouble()
        val tailLow = if (style.energy > 0.6f) 2.4 else 3.0; val tailHigh = tailLow + 2.2
        val tunes = tunes(style, rng, seed, total - tailLow, leader, turn)

        val items = ArrayList<Pair<TunePlan, Item>>()
        var used = 0.0
        var due = 0.0
        for (t in tunes.dropLast(1)) {
            // Measured against the set so far, so that half-strains rounded up do not add up over an evening.
            due += t.share; var here = 0.0
            val opening = opening(t, t.index == 0)
            for (x in opening) { items.add(t to x); here += x.bars * t.barSec }
            val list = strains(t, 60)
            var k = 0
            val unit = t.bars * t.barSec
            // Whole pairs: nobody stops a dance after half a strain.
            val pair = if (paired(t.form)) 2 else 1
            while (k + pair <= list.size && (k < t.form.length.coerceAtMost(2) || used + here + unit * pair * 0.5 < due)) { for (j in 0 until pair) items.add(t to list[k + j]); k += pair; here += unit * pair }
            used += here
        }
        // The last tune takes what is left. Bars of introduction, a refrain and the ring of the last chord make it come out to the second.
        val t = tunes.last()
        val rest = total - used
        val end = endingBars(t)
        val list = strains(t, 80)
        val unit = t.bars * t.barSec
        val free = if (t.free != null) opening(t, t.index == 0) else null
        var best = Double.MAX_VALUE; var bestK = 0; var bestIntro = 0; var bestTag = false; var stretch = 1.0; var freeTake = 0
        val introMax = if (t.index == 0) (7.6 / t.barSec).toInt().coerceIn(1, 8) else 2
        for (f in (if (free == null) 0..0 else 1..free.size)) {
            val before = if (free == null) 0.0 else free.take(f).sumOf { it.bars } * t.barSec
            for (k in 1..list.size) for (intro in (if (free != null) 0..1 else (if (t.index == 0) 1 else 0)..introMax)) for (tag in listOf(false, true)) {
                val music = before + (k * t.bars + intro + end + (if (tag) tagBars(t) else 0)) * t.barSec
                val tail = (rest - music).coerceIn(if (exact) 1.6 else tailLow, tailHigh)
                val s = (rest - tail) / music
                if (s < 0.7 && !(k == 1 && !tag)) continue
                var x = abs(ln(s)) * (if (!exact) 28 else if (s < 1) 4000 else 400) + (if (abs(ln(s)) > 0.03) 3.0 else 0.0)
                x += abs(intro - t.intro) * maxOf(0.22, 0.16 * t.barSec) + (if (tag) 0.25 else 0.0)
                if (paired(t.form) && k % 2 == 1) x += 0.9
                val tempo = t.bpm / s
                if (!exact && (tempo > style.bpmHigh * 1.01 || tempo < style.bpmLow * 0.99)) x += 8
                if (list[k - 1].letter == 'C') x += 0.5
                if (free != null) x += abs(before / (before + k * unit) - (if (style.form == FormId.THROUGH_COMPOSED) 0.55 else 0.42)) * 4
                if (x < best) { best = x; bestK = k; bestIntro = intro; bestTag = tag; stretch = s; freeTake = f }
            }
        }
        if (free != null) for (x in free.take(freeTake)) items.add(t to x)
        if (bestIntro > 0) items.add(t to Item(if (t.index == 0 && free == null) Part.INTRO else Part.BRIDGE, 'I', 0, false, 0, bestIntro))
        for (j in 0 until bestK) items.add(t to list[j])
        if (bestTag) items.add(t to Item(Part.TAG, list[bestK - 1].letter, list[bestK - 1].statement + 1, false, t.bars - tagBars(t), tagBars(t)))
        items.add(t to Item(Part.ENDING, 'E', 0, false, 0, end))
        val last = ((free?.take(freeTake)?.sumOf { it.bars } ?: 0) + bestK * t.bars + bestIntro + end + (if (bestTag) tagBars(t) else 0)) * t.barSec
        // With a tempo set by hand the clock does not bend; the last chord rings a little longer or shorter instead.
        val all = if (exact) 1.0 else (used + last * stretch) / (used + last)

        val frames = durationSec.toLong() * SAMPLE_RATE
        val out = ArrayList<Sec>()
        fun gather(tp: TunePlan, i: Int): Double {
            if (exact) return 1.0
            val first = items.indexOfFirst { it.first === tp }; val siblings = items.count { it.first === tp }
            return 1 + tp.genre.gather * ((i - first) / maxOf(1.0, siblings - 1.0) - 0.5)
        }
        val speed = DoubleArray(items.size) { gather(items[it].first, it) }
        // Slow bars weigh more than quick ones; over a night of dances that would eat the last chord.
        val even = items.indices.sumOf { items[it].second.bars * items[it].first.barSec / speed[it] } / items.sumOf { it.second.bars * it.first.barSec }
        var at = 0.0
        for ((i, p) in items.withIndex()) {
            val (tp, x) = p
            val s = Sec(i, x.part, tp, x.letter, x.statement, x.first, x.fromBar, x.bars, Rng.derive(seed, 31, i.toLong()))
            s.bpm = tp.bpm / all * speed[i] * even
            s.startSec = at; s.seconds = s.quarters * 60 / s.bpm
            at += s.seconds
            out.add(s)
        }
        for (s in out) { s.startFrame = (s.startSec * SAMPLE_RATE).toLong(); s.endFrame = ((s.startSec + s.seconds) * SAMPLE_RATE).toLong() }
        out.last().endFrame = frames
        if (out.last().startFrame > frames - SAMPLE_RATE) { // Only for absurdly short pieces.
            val scale = (frames - 2.0 * SAMPLE_RATE) / out.last().startFrame.coerceAtLeast(1)
            if (scale > 0) for (s in out) { s.startFrame = (s.startFrame * scale).toLong(); if (s !== out.last()) s.endFrame = (s.endFrame * scale).toLong(); s.seconds *= scale; s.startSec *= scale; s.bpm /= scale }
        }
        Arranger.arrange(style, out, leader, seed)
        return Outline(style, out, tunes, frames, seed, leader, solo)
    }

    private fun tagBars(t: TunePlan) = minOf(4, t.bars / 2)
    private fun paired(form: String) = form.length >= 4 && form[0] == form[1] && form[2] == form[3]
    private fun endingBars(t: TunePlan) = if (t.genre.mood == Mood.DANCE || t.genre == Genre.SIMCHA || t.genre == Genre.MARCH) (if (t.barSec > 2.4) 1 else 2) else 1

    private fun opening(t: TunePlan, start: Boolean): List<Item> = when {
        t.free != null -> List(if (t.free == Genre.DOINA) 4 else 5) { Item(Part.FREE, 'a' + it, it, false, 0, 32 / t.meter.barQ.roundToInt() / 2) }
        start -> listOf(Item(Part.INTRO, 'I', 0, false, 0, t.intro))
        t.intro > 0 -> listOf(Item(Part.BRIDGE, 'I', 0, false, 0, t.intro.coerceAtMost(2)))
        else -> emptyList()
    }

    private fun strains(t: TunePlan, n: Int): List<Item> {
        val count = HashMap<Char, Int>()
        return List(n) { i ->
            val f = t.form; val c = f[i % f.length]
            val next = f[(i + 1) % f.length]; val before = if (i == 0) ' ' else f[(i - 1) % f.length]
            val st = count.getOrDefault(c, 0); count[c] = st + 1
            Item(Part.STRAIN, c, st, next == c && before != c, 0, t.bars)
        }
    }

    private fun tunes(style: StyleSpec, rng: Rng, seed: Long, music: Double, leader: Role?, turn: Long): List<TunePlan> {
        // Neighbouring proposals should not share a tempo or a key: steps of the golden ratio spread them over the whole range.
        val base = Rng(Rng.derive(0, style.id)); val phase = base.nextDouble(); val phase2 = base.nextDouble(); val n0 = Math.floorMod(turn, 100_003L)
        val spreadTempo = (phase + n0 * 0.6180339887) % 1.0; val spreadKey = (phase2 + n0 * 0.4142135623) % 1.0
        val lo = style.bpmLow.toDouble(); val hi = style.bpmHigh.toDouble().coerceAtLeast(lo)
        val home = Shteyger.of(style.scale)
        val g0 = Genre.of(style, Rng(Rng.derive(seed, "genre")), 0)
        val freeKind = Genre.free(style)
        val target = when (g0.mood) { Mood.DANCE -> 92.0; Mood.WALK -> 125.0; Mood.POP -> 150.0; Mood.SLOW -> 185.0; Mood.FREE -> 200.0 } * (if (freeKind != null) 1.15 else 1.0)
        val n = if (music < target * 1.5) 1 else (music / target).roundToInt().coerceAtLeast(2)
        val weights = DoubleArray(n) { 0.72 + 0.56 * rng.nextDouble() }.also { if (n > 2) { it[0] *= 1.1 } }
        val sum = weights.sum()
        val voice = leader?.let { Ranges.voice(style.instruments.getValue(it)) }
        val vlo = voice?.lo?.toInt() ?: 57; val vhi = voice?.hi?.toInt() ?: 79
        val keyed = style.tonics.isNotEmpty()
        fun choose(r: Rng, near: Int?): Int {
            var best = 60; var x = Double.MAX_VALUE
            if (near == null && !keyed) {
                // Every key in which the tune sits in the voice, not only the most comfortable one.
                val all = (vlo + 2..vhi - 11).filter { it - vlo in 2..maxOf(4, vhi - vlo - 11) }.ifEmpty { listOf(vlo + 2) }
                return all.sortedBy { (it * 7) % 12 }[(spreadKey * all.size).toInt().coerceAtMost(all.size - 1)]
            }
            for (t in vlo..vhi - 8) {
                val pc = t % 12
                if (keyed && pc !in style.tonics.map { it % 12 }) continue
                var c = maxOf(0, vlo + 4 - t) * 0.8 + maxOf(0, t + 14 - vhi) * 0.8 + r.nextDouble() * 3.4
                if (t - vlo < 2) c += 2.0
                if (pc !in GOOD_KEYS) c += 0.7
                if (near != null) c += when (abs(t - near)) { 0 -> 1.2; 5, 7 -> 0.0; 2, 3 -> 0.2; 4, 9, 10 -> 0.8; else -> 2.0 }
                if (c < x) { x = c; best = t }
            }
            return best
        }
        val out = ArrayList<TunePlan>()
        val summit = if (n >= 4) (n * 0.72).toInt().coerceAtMost(n - 2) else -1
        for (i in 0 until n) {
            val r = Rng(Rng.derive(seed, 41, i.toLong()))
            val genre = if (freeKind != null) (if (style.form == FormId.TAQSIM_THEN_TUNE) (if (i % 2 == 0) Genre.KHOSIDL else if (home == Shteyger.MAJOR) Genre.KHOSIDL else Genre.FREYLEKHS) else Genre.DVEYKES) else if (i == 0) g0 else Genre.of(style, r, i)
            val meter = if (freeKind != null && genre != Genre.DVEYKES) Meter(8, 2.0, 4, 4) else Genre.meter(style)
            val back = i == n - 1 && n >= 3
            val from = if (back) out[0] else null
            val mode = if (back) out[0].mode else if (i == 0 || r.chance(0.55f)) near(home, r) else r.pick(related(home))
            val tonic = if (from != null) from.tonic else if (i == 0) choose(r, null) else choose(r, out.last().tonic)
            // A set warms up in waves of a few tunes; the still ones let the room breathe.
            val still = n >= 5 && i in 2..n - 3 && i != summit && (i - 2) % 5 == 1
            val wave = (i % 5) / 4.0
            val place = if (n == 1) spreadTempo else if (i == 0) spreadTempo * 0.6 else (0.15 + 0.6 * wave + 0.25 * r.nextDouble() - (if (still) 0.3 else 0.0)).coerceIn(0.06, 0.94)
            // Room is left for the tune to gather speed and for the clock to be met.
            val bpm = if (lo == hi) lo else {
                // Room for the dance to gather speed inside the range asked for.
                val room = minOf(lo * genre.gather / 2, (hi - lo) * 0.3)
                lo + room + (hi - lo - 2 * room) * (0.06 + 0.84 * place)
            }
            val barSec = meter.barQ * 60 / bpm
            val bars = if (barSec > 2.9 && (music < 100 || barSec > 5)) 4 else if (barSec < 2.3 && music * weights[i] / sum > 100 && meter.units <= 8 && r.chance(0.22f)) 16 else 8
            val form = from?.form ?: form(style, genre, bars * barSec, r)
            val level = when { i == summit -> 0.95; still -> 0.25; n == 1 -> 0.6; else -> when (style.curve) { EnergyCurve.DESCENDING -> 0.75 - 0.4 * i / n; EnergyCurve.STEADY -> 0.6; else -> 0.45 + 0.35 * wave } }
            val intro = if (i == 0) (if (barSec > 3) 1 else if (barSec > 1.5) r.pick(listOf(2, 2, 4)) else 4).coerceAtMost((7.6 / barSec).toInt().coerceAtLeast(1)) else if (tonic != out.last().tonic || r.chance(0.4f)) (if (barSec > 2.5) 1 else 2) else 0
            val compass = Compass((vlo - tonic).coerceIn(-5, -2), (vhi - tonic).coerceIn(10, if (genre.mood == Mood.SLOW) 14 else 16))
            out.add(TunePlan(i, genre, meter, mode, tonic, compass, form, from?.bars ?: bars, bpm, from?.seed ?: Rng.derive(seed, 43, i.toLong()), music * weights[i] / sum, level, still, if (i % 2 == 0 || style.form == FormId.THROUGH_COMPOSED) freeKind else null, r.nextInt(4), intro))
        }
        return out
    }

    private val GOOD_KEYS = setOf(2, 7, 0, 9, 4, 5)

    /** Minor on the sleeve can be sung with a leading note, without one, or resting on the fourth. */
    private fun near(m: Shteyger, r: Rng) = if (m == Shteyger.MINOR) r.pick(listOf(Shteyger.MINOR, Shteyger.HARMONIC, Shteyger.HARMONIC, Shteyger.MAGEN_AVOT)) else m

    private fun related(m: Shteyger): List<Shteyger> = when (m) {
        Shteyger.MINOR, Shteyger.HARMONIC -> listOf(Shteyger.FREYGISH, Shteyger.FREYGISH, Shteyger.MAJOR, Shteyger.MI_SHEBERACH, Shteyger.MAGEN_AVOT)
        Shteyger.MAGEN_AVOT, Shteyger.DORIAN, Shteyger.PHRYGIAN -> listOf(Shteyger.MINOR, Shteyger.FREYGISH, Shteyger.MALACH)
        Shteyger.FREYGISH -> listOf(Shteyger.HARMONIC, Shteyger.MI_SHEBERACH, Shteyger.MALACH)
        Shteyger.MI_SHEBERACH -> listOf(Shteyger.FREYGISH, Shteyger.MAJOR, Shteyger.HARMONIC)
        Shteyger.MAJOR -> listOf(Shteyger.HARMONIC, Shteyger.MALACH, Shteyger.MALACH)
        Shteyger.MALACH -> listOf(Shteyger.MAJOR, Shteyger.MAGEN_AVOT, Shteyger.HARMONIC)
    }

    private fun form(style: StyleSpec, g: Genre, strain: Double, r: Rng): String {
        val quick = strain < 13.5
        return when (style.form) {
            FormId.RONDO -> if (quick) r.pick(listOf("AABBAACC", "AABBCCAA")) else r.pick(listOf("ABAC", "ABACAB"))
            FormId.SONG_AABA -> "AABA"
            FormId.TERNARY -> if (quick) "AABBAA" else r.pick(listOf("ABA", "ABAC"))
            FormId.VERSE_CHORUS -> if (quick) r.pick(listOf("AABBAABBCCBB", "AABBCCBB")) else r.pick(listOf("ABABCB", "AABB", "ABCB"))
            FormId.STROPHIC_VARIATIONS -> if (quick) "AABB" else r.pick(listOf("AB", "AABB"))
            else -> if (quick) r.pick(listOf("AABBCCBB", "AABBCC", "AABBCCBB", "AABBCCAA", "ABCB", "AABB", "AABBCCDDBB", "ABCDB")) else r.pick(listOf("ABCB", "ABCB", "AABB", "ABCA", "ABCDB", "AABA"))
        }
    }
}

/** Who plays when. A small band changes colour by who leads, who answers and who falls silent. */
internal object Arranger {
    private val drums = setOf(Role.DRUMS, Role.PERC)

    fun arrange(style: StyleSpec, secs: List<Sec>, leader: Role?, seed: Long) {
        val all = style.instruments.keys
        val hasSecond = Role.COUNTER in all && leader == Role.LEAD
        val lastTune = secs.last().tune.index
        val simcha = style.tonics.isEmpty() && (style.rhythm == RhythmId.HASIDIC_DANCE || style.rhythm == RhythmId.DISCO || style.rhythm == RhythmId.HORA)
        val lastStrains = secs.filter { it.tune.index == lastTune && it.part == Part.STRAIN }
        val liftFrom = if (simcha && lastStrains.size >= 5 && lastStrains[0].tune.compass.high >= 14 && Rng(Rng.derive(seed, "lift")).chance(0.45f)) lastStrains[lastStrains.size - 2].index else Int.MAX_VALUE
        var broke = -9
        for (s in secs) {
            val r = Rng(Rng.derive(s.seed, "arrange"))
            val x = s.index / maxOf(1.0, secs.size - 1.0)
            val early = s.startSec < 40
            val curve = when (style.curve) {
                EnergyCurve.STEADY -> 0.0; EnergyCurve.GENTLE_ARCH -> 0.2 * kotlin.math.sin(Math.PI * x) - 0.08; EnergyCurve.SLOW_BUILD -> 0.3 * x - 0.12
                EnergyCurve.WAVES -> 0.12 * kotlin.math.sin(2 * Math.PI * x * 1.5); EnergyCurve.DESCENDING -> 0.12 - 0.3 * x; EnergyCurve.SPARSE_TO_FULL -> 0.32 * x - 0.12
            }
            val byStrain = when (s.letter) { 'B' -> 0.06; 'C' -> 0.12; 'D' -> 0.08; else -> 0.0 }
            s.level = (s.tune.level * 0.6 + style.energy * 0.4 + curve + byStrain + (if (s.statement > 0) 0.05 else 0.0)).coerceIn(0.1, 1.0)
            if (s.index >= liftFrom) s.lift = 2
            // Everyone is introduced before anyone is sent away again.
            if (s.part == Part.STRAIN && !early && all.size > 2 && s.index - broke > 3 && s.index < secs.size - 3 && r.chance(0.3f)) {
                s.texture = if (all.any { it in drums } && r.chance(0.5f)) Texture.BREAK else Texture.LIGHT; broke = s.index
            }
            if (s.tune.still && s.part == Part.STRAIN) s.texture = if (s.statement == 0) Texture.ALONE else Texture.LIGHT
            // A slow nigun begins with the singer over a drone, and the room joins him strain by strain.
            if (s.part == Part.STRAIN && s.tune.genre == Genre.DVEYKES && s.statement == 0 && s.letter == 'A') s.texture = Texture.ALONE
            if (s.part == Part.TAG && s.tune.genre.mood == Mood.SLOW) s.texture = Texture.LIGHT
            s.second = when {
                !hasSecond -> Second.REST
                s.part == Part.FREE -> if (s.statement % 2 == 1) Second.LEADS else Second.REST
                s.part == Part.TAG -> Second.UNISON
                s.part != Part.STRAIN -> Second.REST
                s.texture == Texture.ALONE -> Second.REST
                s.letter == 'A' && s.statement == 0 -> if (s.first || s.seconds < 14) Second.REST else Second.ANSWER
                else -> when (s.tune.lead) {
                    0 -> when (s.letter) { 'A' -> r.pick(listOf(Second.ANSWER, Second.TENOR)); 'B' -> r.pick(listOf(Second.THIRDS, Second.TENOR)); else -> Second.UNISON }
                    1 -> if (s.letter == 'B') Second.LEADS else r.pick(listOf(Second.ANSWER, Second.SHADOW))
                    2 -> if (s.letter == 'C' || s.letter == 'B' && s.statement > 1) Second.TRADES else r.pick(listOf(Second.ANSWER, Second.THIRDS, Second.TENOR))
                    else -> if (s.statement % 2 == 1) r.pick(listOf(Second.SHADOW, Second.UNISON)) else r.pick(listOf(Second.TENOR, Second.LEADS))
                }
            }
            // The third hearing, and every other one after it.
            if (s.part == Part.STRAIN && s.statement >= 2 && !s.tune.still) {
                val round = if (s.tune.form.let { it.length > 1 && it[0] == it[1] }) s.statement / 2 else s.statement - 1
                if (round >= 1) {
                    val deck = ArrayList<Twist>(listOf(Twist.OCTAVE, Twist.THIRDS))
                    if (s.tune.genre.mood == Mood.DANCE || s.tune.genre.mood == Mood.POP || s.tune.genre == Genre.MARCH) { if (all.any { it in drums }) { deck.add(Twist.CLAP); deck.add(Twist.CLAP) }; deck.add(Twist.HALF) } else deck.add(Twist.THIRDS)
                    // What the strain began with is no news now.
                    val before = secs.filter { it.tune === s.tune && it.letter == s.letter && it.part == Part.STRAIN && it.statement < 2 }
                    s.knowsThirds = before.any { it.second == Second.THIRDS }
                    if (s.knowsThirds) deck.removeAll(listOf(Twist.THIRDS))
                    if (before.any { it.texture == Texture.BREAK }) deck.removeAll(listOf(Twist.CLAP))
                    s.twist = deck[((Rng(Rng.derive(s.tune.seed, "twist")).nextInt(deck.size) + round + s.letter.code) % deck.size)]
                    if (s.twist == Twist.THIRDS && hasSecond) s.second = Second.THIRDS else if (s.twist == Twist.OCTAVE && s.second == Second.LEADS) s.second = Second.ANSWER
                    if (s.twist != Twist.NONE) s.texture = if (s.twist == Twist.CLAP) Texture.BREAK else Texture.FULL
                }
            }
            // By forty seconds, or the first refrain, every chosen instrument has been heard.
            val roles = HashSet(all)
            val harmony = listOf(Role.CHORDS, Role.ARP, Role.PAD).filter { it in all }
            when (s.texture) {
                Texture.FULL -> {}
                Texture.LIGHT -> { roles.removeAll(drums); if (harmony.size > 1) roles.remove(harmony.last()) }
                Texture.BREAK -> { roles.removeAll(harmony.toSet()); if (roles.none { it in drums } && Role.BASS !in roles) roles.addAll(harmony.take(1)) }
                Texture.ALONE -> { roles.clear(); leader?.let { roles.add(it) }; if (s.tune.genre == Genre.DVEYKES && Role.BASS in all && leader != Role.BASS && Ring.of(style.instruments.getValue(Role.BASS), 45.0).isInfinite()) roles.add(Role.BASS) else harmony.firstOrNull()?.let { roles.add(it) } ?: run { if (Role.BASS in all) roles.add(Role.BASS) } }
            }
            if (s.part == Part.STRAIN && s.index <= 2 && s.level < 0.55 && early && s.statement == 0 && s.letter == 'A') { roles.remove(Role.PAD); if (Role.DRUMS in roles && s.tune.genre.mood != Mood.DANCE) roles.remove(Role.PERC) }
            if (roles.isEmpty()) roles.addAll(all)
            s.roles = roles
        }
        // A piece too short for a slow entrance has none.
        val heard = secs.filter { it.startSec < 30 && it.part != Part.INTRO }.flatMap { it.roles }.toSet()
        for (s in secs) if (s.startSec < 30 && s.part != Part.INTRO && s.index <= 3) s.roles = s.roles + (all - heard)
        if (hasSecond) {
            val soon = secs.filter { it.startSec < 32 && it.part != Part.INTRO && it.part != Part.ENDING }
            // Answers alone may find no gap to speak in.
            if (soon.none { it.second != Second.REST && it.second != Second.ANSWER && Role.COUNTER in it.roles }) soon.lastOrNull()?.let { it.roles = it.roles + Role.COUNTER; it.second = if (it.part == Part.FREE) Second.LEADS else Second.TENOR }
        }
    }
}
