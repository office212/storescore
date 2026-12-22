package com.storescore.engine.compose

import com.storescore.engine.model.*
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** How the players share a section. In a small band this is the only orchestration there is, so it has to do the work of a full one. */
internal enum class Texture {
    /** The style's own way of playing. */ OWN,
    /** One player, nobody else. */ ALONE,
    /** Two single lines. */ DUET,
    /** Slow block harmony under a broad tune. */ CHORALE,
    /** Harmony dissolved into running notes. */ ARPEGGIO,
    /** One short figure that does not let go. */ OSTINATO,
    /** The tune doubled at the octave over full harmony. */ OCTAVES,
    /** The accompanist has the tune, the leader rests. */ HANDED,
}

/** What kind of piece a movement is: its form, how it is played, and how it behaves in the whole. */
internal enum class Character(val weight: Double, val level: Double, /** 0 slow end of the style, 1 fast end. */ val tempo: Double, /** Speed of the tune against the beat. */ val pace: Double) {
    SONG(1.1, 0.55, 0.5, 1.0),
    VARIATIONS(1.3, 0.52, 0.45, 1.0),
    CHORALE(0.7, 0.28, 0.08, 0.62),
    PERPETUAL(0.85, 0.6, 0.8, 0.75),
    DIALOGUE(0.95, 0.45, 0.4, 1.0),
    FANTASIA(0.8, 0.4, 0.25, 0.85),
    DANCE(0.75, 0.74, 0.95, 1.15),
    /** The still centre: next to nothing, close together, slow. */
    SOLILOQUY(0.62, 0.12, 0.05, 0.5),
    /** The summit: everybody, over the whole compass. */
    SUMMIT(1.25, 0.95, 0.85, 1.1),
    CODA(0.75, 0.42, 0.3, 0.9),
}

internal class Cast(val character: Character, val seconds: Double)

/** Casts a long piece: which movements, how long, and where the still centre and the summit lie. */
internal object Movements {
    /** Nobody remembers a movement much shorter than this, and nobody follows one much longer. */
    const val SHORTEST = 155.0
    const val LONGEST = 535.0

    fun cast(style: StyleSpec, rng: Rng, music: Double): List<Cast> {
        val n = if (music < 780) 3 else (music / rng.range(290f, 360f)).roundToInt().coerceAtLeast(4).coerceAtMost(maxOf(4, (music / 290).roundToInt()))
        val calm = style.melody == MelodyId.AMBIENT_TONES || style.energy < 0.22f
        val pool = listOf(Character.SONG, Character.VARIATIONS, Character.CHORALE, Character.PERPETUAL, Character.DIALOGUE, Character.FANTASIA) + (if (calm) emptyList() else listOf(Character.DANCE))
        val summit = if (n == 3) 2 else if (n <= 5) n - 2 else ((n - 1) * 0.72).roundToInt()
        val still = if (n <= 5) summit - 1 else summit - 1 - rng.nextInt(2)
        val out = arrayOfNulls<Character>(n)
        out[0] = if (rng.chance(0.35f)) Character.VARIATIONS else Character.SONG
        out[n - 1] = Character.CODA; out[summit] = Character.SUMMIT; out[still] = Character.SOLILOQUY
        // Every kind is heard once before any comes back, and never twice running.
        val bag = ArrayList<Character>()
        for (i in 0 until n) {
            if (out[i] != null) { bag.remove(out[i]); continue }
            fun fits(c: Character) = c != out[i - 1] && c != out.getOrNull(i + 1) && !(c == Character.CHORALE && (i == still - 1 || i == still + 1))
            if (bag.none(::fits)) bag += pool
            val c = rng.pick(bag.filter(::fits)); out[i] = c; bag.remove(c)
        }
        val w = DoubleArray(n) { out[it]!!.weight * rng.range(0.78f, 1.25f) }
        var sec = lengths(w, music)
        // The summit belongs in the third quarter of the hour, whatever lengths were drawn.
        for (k in 0 until 40) {
            val centre = (sec.take(summit).sum() + sec[summit] / 2) / music
            val even = sec.max() < sec.min() * (if (n <= 4) 1.45 else 1.75)
            if (!even && (n == 3 || centre in 0.63..0.77)) break
            // Lengths drawn too much alike are pulled apart.
            if (even) { val mean = w.average(); for (i in 0 until n) w[i] = mean * (w[i] / mean).pow(1.12) }
            for (i in 0 until n) if (i < summit && n > 3 && centre !in 0.63..0.77) w[i] *= if (centre < 0.63) 1.05 else 0.95
            sec = lengths(w, music)
        }
        return List(n) { Cast(out[it]!!, sec[it]) }
    }

    private fun lengths(w: DoubleArray, music: Double): DoubleArray {
        var unit = music / w.sum()
        repeat(30) { val s = w.sumOf { (it * unit).coerceIn(SHORTEST, LONGEST) }; unit *= music / s }
        return DoubleArray(w.size) { (w[it] * unit).coerceIn(SHORTEST, LONGEST) }
    }

    /** One place in a movement's form. */
    class Slot(val label: String, val kind: Kind, val theme: Char, val texture: Texture, val broad: Boolean = false)

    private fun s(label: String, theme: Char, texture: Texture = Texture.OWN, kind: Kind = Kind.THEME, broad: Boolean = false) = Slot(label, kind, theme, texture, broad)

    /** The form as an endless plan; a movement takes as much of it as its length allows. Null where the style's own form is meant. */
    fun form(style: StyleSpec, character: Character, /** Which of its forms: every return of a character takes the next one. */ turn: Int, rng: Rng): ((Int) -> Slot)? {
        val monodic = harmonicWorld(style.harmony, style.scale) == HarmonicWorld.MONODIC
        fun cycle(first: List<Slot>, then: List<Slot>): (Int) -> Slot = { i -> if (i < first.size) first[i] else then[(i - first.size) % then.size] }
        fun shuffled(l: List<Texture>): List<Texture> { val a = l.toMutableList(); for (i in a.size - 1 downTo 1) { val j = rng.nextInt(i + 1); val x = a[i]; a[i] = a[j]; a[j] = x }; return a }
        fun <X> turnTo(l: List<X>): X = l[turn % l.size]
        val T = Texture.OWN
        return when (character) {
            Character.SONG -> null
            Character.VARIATIONS -> {
                val order = shuffled(listOf(Texture.DUET, Texture.ARPEGGIO, Texture.HANDED, Texture.OCTAVES, Texture.CHORALE, Texture.OSTINATO, Texture.ALONE))
                val solo = 2 + rng.nextInt(4);
                { i -> if (i == 0) s("Theme", 'A') else s("Variation", 'A', order[(i - 1) % order.size], if (i % 7 == solo) Kind.SOLO else Kind.THEME) }
            }
            Character.CHORALE -> {
                val c = Texture.CHORALE; val h = Texture.HANDED
                val parts = turnTo(listOf(listOf(s("Chorale", 'A', c), s("B", 'B', c), s("Chorale", 'A', h), s("Interlude", 'A', c, Kind.INTERLUDE)), listOf(s("Chorale", 'A', c), s("Chorale", 'A', h), s("B", 'B', Texture.DUET), s("C", 'C', c)), listOf(s("Chorale", 'A', h), s("Chorale", 'A', c), s("B", 'B', h), s("Chorale", 'A', c), s("C", 'C', Texture.ALONE))))
                cycle(emptyList(), parts)
            }
            Character.PERPETUAL -> {
                val o = Texture.OSTINATO; val a = Texture.ARPEGGIO
                val parts = turnTo(listOf(listOf(s("A", 'A', o), s("B", 'B', o), s("A", 'A', a), s("C", 'C', o), s("Break", 'B', o, Kind.BREAK)), listOf(s("A", 'A', a), s("B", 'B', a), s("C", 'C', o), s("D", 'D', a), s("Interlude", 'A', o, Kind.INTERLUDE)), listOf(s("A", 'A', o), s("A", 'A', o), s("B", 'B', a), s("Break", 'A', a, Kind.BREAK), s("C", 'C', a)), listOf(s("A", 'A', a), s("B", 'B', o), s("B", 'B', a), s("Break", 'A', o, Kind.BREAK), s("A", 'A', o), s("D", 'D', a))))
                cycle(listOf(s("Groove", 'A', o, Kind.INTERLUDE)), parts)
            }
            Character.DIALOGUE -> {
                val h = Texture.HANDED
                val parts = turnTo(listOf(listOf(s("Call", 'A'), s("Answer", 'A', h), s("Call", 'B'), s("Answer", 'B', h), s("Together", 'A', Texture.DUET)), listOf(s("Call", 'A', Texture.ALONE), s("Answer", 'A', h), s("Together", 'B', Texture.DUET), s("Call", 'C'), s("Answer", 'C', h)), listOf(s("Call", 'A', h), s("Answer", 'A'), s("Call", 'B', h), s("Answer", 'B'), s("Together", 'B', Texture.OCTAVES))))
                cycle(emptyList(), parts)
            }
            Character.FANTASIA -> {
                val free = if (monodic) s("Taqsim", 'T', Texture.ALONE, Kind.TAQSIM) else null
                val order = shuffled(listOf(Texture.ALONE, Texture.ARPEGGIO, Texture.CHORALE, Texture.DUET, T));
                { i -> if (i % 3 == 0 && free != null) free else ('A' + i % 9).let { s("$it", it, if (i == 0 && order[0] == T) Texture.ALONE else order[i % order.size]) } }
            }
            Character.DANCE -> {
                val parts = turnTo(listOf("ABAC", "AABB", "ABCB", "AABACA", "ABBCA")).map { s("$it", it, if (it == 'A') T else if (it == 'B') Texture.OCTAVES else Texture.HANDED) }
                val full = parts + s("Break", 'B', T, Kind.BREAK)
                cycle(if (rng.chance(0.5f)) listOf(s("Groove", 'A', T, Kind.INTERLUDE)) else emptyList(), full)
            }
            Character.SOLILOQUY -> cycle(emptyList(), turnTo(listOf(
                listOf(s("Alone", 'A', Texture.ALONE), s("Echo", 'A', Texture.CHORALE), s("B", 'B', Texture.ALONE), s("Echo", 'A', Texture.CHORALE)),
                listOf(s("Alone", 'A', Texture.CHORALE), s("Alone", 'B', Texture.ALONE), s("Alone", 'A', Texture.ALONE)),
                listOf(s("Alone", 'A', Texture.ALONE), s("Alone", 'A', Texture.ALONE), s("Echo", 'B', Texture.CHORALE)),
            )))
            Character.SUMMIT -> {
                val o = Texture.OCTAVES; val a = Texture.ARPEGGIO
                val solo = s("Solo", 'A', a, Kind.SOLO)
                val parts = turnTo(listOf(listOf(s("A", 'A', o), s("B", 'B', a), solo, s("A", 'A', o), s("C", 'C', o)), listOf(s("A", 'A', a), s("A", 'A', o), s("B", 'B', o), solo), listOf(s("B", 'B', a), s("A", 'A', o), solo, s("C", 'C', a), s("A", 'A', o))))
                cycle(emptyList(), parts)
            }
            Character.CODA -> {
                val back = s("Return", 'A', rng.pick(listOfNotNull(Texture.CHORALE, Texture.ARPEGGIO.takeIf { style.instruments.size < 5 }, Texture.HANDED)), broad = true)
                cycle(listOf(back, s("Return", 'A', T, broad = true)), listOf(s("Interlude", 'B', Texture.DUET, Kind.INTERLUDE), s("Reprise", 'A', T), s("Farewell", 'B', Texture.CHORALE), s("Reprise", 'A', Texture.DUET)))
            }
        }
    }

    /** Which of the style's players a texture leaves standing. */
    fun roles(style: StyleSpec, texture: Texture, character: Character, usual: Set<Role>): Set<Role> {
        val have = style.instruments.keys
        val drums = setOf(Role.DRUMS, Role.PERC)
        val harmony = listOf(Role.CHORDS, Role.PAD, Role.ARP).filter { it in have }
        val partner = harmony.firstOrNull() ?: Role.COUNTER.takeIf { it in have } ?: Role.BASS.takeIf { it in have }
        if (character == Character.SOLILOQUY) {
            // A plucked line cannot fill the room by itself; if somebody can hold a tone behind it, he does. Otherwise the player is alone.
            val holder = harmony.firstOrNull { !Ranges.voice(style.instruments.getValue(it)).decays }
            val lead = listOf(Role.LEAD, Role.COUNTER).firstOrNull { it in have }?.let { Ranges.voice(style.instruments.getValue(it)) }
            if (texture == Texture.ALONE) return if (lead?.decays == true && holder != null) setOf(holder) else emptySet()
            return setOfNotNull(listOf(Role.PAD, Role.CHORDS, Role.ARP).firstOrNull { it in have } ?: partner)
        }
        return when (texture) {
            Texture.ALONE -> emptySet()
            Texture.DUET -> setOfNotNull(Role.CHORDS.takeIf { it in have } ?: partner)
            Texture.CHORALE -> (usual - drums - Role.ARP + setOfNotNull(partner)).let { if (character == Character.CHORALE && Role.BASS in it && harmony.isNotEmpty()) it - Role.COUNTER else it }
            Texture.ARPEGGIO, Texture.OSTINATO -> usual + setOfNotNull(harmony.firstOrNull { it != Role.PAD })
            Texture.OCTAVES -> usual + setOfNotNull(partner)
            Texture.HANDED -> usual - Role.LEAD
            Texture.OWN -> usual
        }.let { if (character == Character.SUMMIT) have.filter { r -> r != Role.LEAD }.toSet() else it }
    }

    /** Who takes the tune from the leader, if anyone can. */
    fun second(style: StyleSpec): Role? = listOf(Role.COUNTER, Role.CHORDS, Role.ARP, Role.PAD).firstOrNull { it in style.instruments }

    /** The opening of a movement as a listener could retell it. */
    fun plan(sections: List<String>): List<String> = sections.take(7)

    fun differs(a: List<String>, b: List<String>) = a.take(8) != b.take(8)
}

/** Finishing touches a texture asks for once all the notes are there. */
internal object Textures {
    /** Doubles the tune at the octave: a keyboard or plucked player with the other hand, anyone else with the help of the accompanist. */
    fun octaves(c: SectionContext, notes: MutableList<Note>) {
        val r = c.plan.tune ?: return
        val v = c.voice(r)
        val by = if (v.decays) r else listOf(Role.CHORDS, Role.ARP).firstOrNull { it in c.plan.roles && it != r && c.voice(it).decays } ?: return
        val w = Ranges.voice(c.style.instruments.getValue(by))
        val tune = c.tune.filter { it.dur * c.qSec > 0.14 && it.at < c.bodyQ - 1e-6 }
        if (tune.isEmpty()) return
        val mean = tune.sumOf { it.pitch } / tune.size
        val up = by == r && mean + 12 <= w.hi + 1
        for (n in tune) { val p = n.pitch + (if (up) 12 else -12); if (p >= w.lo - 5 && p <= w.hi + 3) notes.add(Note(by, n.at, n.dur, p, n.vel * 0.66, n.art, shift = n.shift + 0.006, free = n.free)) }
    }

    /** Low octaves under a full section when there is no bassist to play them. */
    fun ground(c: SectionContext, notes: MutableList<Note>) {
        if (Role.BASS in c.plan.roles) return
        val r = listOf(Role.CHORDS, Role.ARP, Role.PAD).firstOrNull { it in c.plan.roles && it != c.plan.tune } ?: return
        val v = c.voice(r)
        val lo = maxOf(33.0, v.lo - 16); val hi = maxOf(45.0, v.lo - 4)
        for (b in 0 until c.plan.bars) for ((i, s) in Profiles.segments(c.groove, b * c.barQ, (b + 1) * c.barQ).withIndex()) {
            if (i > 0 && (s.second - s.first) * c.qSec < 0.6) continue
            val p = fold(c.plan.tonic + c.harmony.at(s.first).bass / 100.0, lo, hi)
            val len = (s.second - s.first) * 0.95
            notes.add(Note(r, s.first, len, p, (if (i == 0) 0.46 else 0.38) * c.dynamic))
            if (i == 0 && v.decays) notes.add(Note(r, s.first, len, if (p - 12 >= lo) p - 12 else p + 12, 0.34 * c.dynamic))
        }
    }

    /** The summit uses the whole compass: the bass goes down where it can, a second voice becomes a descant. */
    fun open(c: SectionContext, notes: MutableList<Note>) {
        for (n in notes) when {
            n.at >= c.bodyQ - 1e-6 -> {}
            n.role == Role.BASS -> { val v = c.voice(Role.BASS); val w = Ranges.voice(c.style.instruments.getValue(Role.BASS)); if (n.pitch - 12 >= maxOf(v.lo - 2, w.lo - 5, 28.0)) n.pitch -= 12 }
            n.role == Role.COUNTER && c.plan.tune != Role.COUNTER -> if (n.pitch + 12 <= Ranges.voice(c.style.instruments.getValue(Role.COUNTER)).hi + 1) { n.pitch += 12; n.vel *= 0.86 }
        }
    }

    /** The still centre keeps everything within a hand's reach of the tune. */
    fun close(c: SectionContext, notes: MutableList<Note>) {
        val own = c.tune.map { it.pitch }.sorted()
        val mid = if (own.isEmpty()) c.voice(notes.firstOrNull()?.role ?: return).let { (it.lo + it.hi) / 2 } else own[own.size / 2]
        for (n in notes) if (n.role != c.plan.tune && n.role != Role.DRUMS && n.role != Role.PERC) {
            val v = Ranges.voice(c.style.instruments.getValue(n.role))
            var p = n.pitch
            while (p < mid - 8 && p + 12 <= v.hi + 2) p += 12
            while (p > mid + 2 && p - 12 >= v.lo - 3) p -= 12
            n.pitch = p
        }
        // Folding may land two voices on one key, or a semitone apart.
        val kept = ArrayList<Note>()
        for (n in notes.sortedBy { it.at }) if (n.role == c.plan.tune || kept.none { it.role == n.role && abs(it.at - n.at) < 1e-6 && abs(it.pitch - n.pitch) < 2.1 }) kept.add(n)
        notes.clear(); notes += kept
    }
}
