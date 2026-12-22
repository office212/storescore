package com.storescore.engine.compose.western

import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.Ranges
import com.storescore.engine.compose.Voice
import com.storescore.engine.compose.mod
import com.storescore.engine.model.Role
import com.storescore.engine.model.StyleSpec
import kotlin.math.abs

/** How an instrument makes harmony. */
internal enum class Hands { KEYS, ORGAN, FRETS, HARP, MALLETS, ENSEMBLE, BOW, SINGLE, LOW }

/** What a player can do with the instrument in hand. */
internal class Player(val id: String) {
    val voice: Voice = Ranges.voice(id)
    val decays get() = voice.decays
    val breathes get() = voice.breathes
    private fun any(vararg k: String) = k.any { it in id }
    val tuning: IntArray? = when {
        any("ukulele_baritone") -> intArrayOf(50, 55, 59, 64)
        any("ukulele") -> intArrayOf(67, 60, 64, 69)
        any("bass", "guitarron") -> null
        any("guitar", "clean_electric", "steel_fingers", "steel_muted", "nylon", "twelve_string", "lute") -> intArrayOf(40, 45, 50, 55, 59, 64)
        any("mandola") -> intArrayOf(48, 55, 62, 69)
        any("mandolin") -> intArrayOf(55, 62, 69, 76)
        any("banjo") -> intArrayOf(50, 55, 59, 62)
        any("bouzouki", "buzuq", "saz") -> intArrayOf(48, 53, 57, 62)
        any("cuatro", "charango") -> intArrayOf(57, 62, 66, 71)
        any("balalaika") -> intArrayOf(52, 57, 64, 69)
        else -> null
    }
    val hands: Hands = when {
        any("bass", "contrabass", "tuba", "deep_808", "guitarron", "gimbri") && !any("clarinet", "flute", "recorder", "bassoon", "marimba") -> Hands.LOW
        tuning != null -> Hands.FRETS
        any("organ", "accordion", "harmonium", "melodica") -> Hands.ORGAN
        any("ensemble", "strings", "choir", "voices", "section", "pad", "cloud", "synth_brass", "brass_soft", "brass_mizrahi", "trombones", "shimmer", "drone", "glass_harp", "poly_keys") && !any("pizz", "legno") -> Hands.ENSEMBLE
        any("piano", "rhodes", "wurli", "clav", "harpsichord", "celesta", "electric_grand", "honky", "keys", "stab", "music_box") -> Hands.KEYS
        any("harp", "koto", "guzheng", "kora", "qanun", "zither", "santur", "cimbalom", "psaltery", "pluck", "pizz", "handpan", "tongue", "kalimba", "mbira", "oud", "sitar", "tanpura", "sarod", "tar", "tanbur", "pipa", "shamisen", "ngoni", "rubab", "legno") -> Hands.HARP
        any("vibra", "marimba", "xylo", "glock", "balafon", "bell", "bowl", "steel_pan", "gamelan", "gong", "chimes", "seq", "blocks", "timpani", "rototoms") -> Hands.MALLETS
        any("violin", "viola", "cello", "fiddle", "erhu", "kemenche", "rebab", "nyckel", "sarangi", "kamancheh", "joza", "yayli") -> Hands.BOW
        else -> Hands.SINGLE
    }
    /** Notes it can sound together comfortably. */
    val voices = when (hands) { Hands.KEYS, Hands.ORGAN, Hands.ENSEMBLE, Hands.HARP -> 4; Hands.FRETS -> tuning!!.size; Hands.MALLETS -> 3; Hands.BOW -> 2; else -> 1 }
    val polyphonic get() = voices >= 3
    /** Can carry melody, harmony and bass on its own. */
    val complete get() = hands == Hands.KEYS && voice.lo < 64 || hands == Hands.FRETS && tuning!![0] <= 50 || hands == Hands.HARP && voice.lo <= 57 || hands == Hands.ORGAN || hands == Hands.MALLETS && voice.lo <= 58

    /** Lowest string or key a composer may ask for in an accompaniment. */
    val floor = when { any("celesta", "music_box", "toy_piano") -> 60; any("vibraphone") -> 53; any("cello") && hands == Hands.BOW -> 36; hands == Hands.ENSEMBLE && "string" in id && "pizz" !in id -> 43; hands == Hands.ENSEMBLE && any("pad", "synth", "poly", "cloud", "choir", "brass") -> 48; any("synth_pluck", "marimba") -> 48; any("steel_pan") -> 55; tuning != null -> tuning.min(); hands == Hands.KEYS || hands == Hands.ORGAN -> maxOf(38, voice.lo.toInt() - 24); hands == Hands.HARP && "harp" in id -> 40; else -> voice.lo.toInt() }
}

/** Finds chord shapes a left hand can really hold: one note a string, within four frets, open strings where they belong to the chord. */
internal class Fretboard(private val tuning: IntArray, private val tonic: Double) {
    private var place = -1

    fun shape(chord: Chord, bass: Boolean, hi: Double): DoubleArray {
        val top = (hi + 0.5).toInt()
        var best: IntArray? = null; var bestCost = 1e9; var bestPos = 0
        val t = Math.round(tonic).toInt()
        val root = mod(t + chord.bass / 100, 12)
        val want = chord.pcs.map { mod(t + Math.round(it / 100.0).toInt(), 12) }.distinct()
        val need = chord.tones.filter { it in 270..430 || it in 880..1130 || it == 500 || it == 200 && chord.third == null }.map { mod(t + (chord.root + it) / 100, 12) }
        val n = tuning.size
        val got = IntArray(n)
        // Once with the easiest finger on each string, once reaching for the notes that are still missing.
        for (eager in 0..1) for (pos in 0..8) {
            var c = pos * 0.12 + (if (place >= 0) abs(pos - place) * 0.22 else 0.0)
            java.util.Arrays.fill(got, -1)
            var started = !bass || n == 4 && tuning[0] > tuning[1]
            var last = -1; var fretted = 0
            for (s in 0 until n) {
                var pick = -1; var pickCost = 1e9
                for (f in intArrayOf(0, pos, pos + 1, pos + 2, pos + 3)) {
                    if (f == 0 && pos > 4 && tuning[s] % 12 != root) continue
                    val p = tuning[s] + f; val pc = p % 12
                    if (pc !in want || p > top) continue
                    if (!started && pc != root) continue
                    if (s > 0 && tuning[s] > tuning[s - 1] && last >= 0 && p <= last) continue
                    var x = f * 0.05
                    if (eager == 1 && got.none { it >= 0 && it % 12 == pc }) x -= if (pc in need) 1.0 else 0.4
                    if (got.any { it >= 0 && it % 12 == pc }) x += if (pc in need) 1.2 else 0.7
                    if (last >= 0 && p - last > 9) x += 0.6
                    // Close intervals in the low strings are mud; the string is better left out.
                    if (last in 0..44 && p - last < 5 || last in 45..51 && p - last < 3) continue
                    if (x < pickCost) { pickCost = x; pick = p }
                }
                if (pick >= 0) { got[s] = pick; last = pick; started = true; if (pick != tuning[s]) fretted++ }
            }
            val pcs = got.filter { it >= 0 }.map { it % 12 }.toSet()
            c += need.count { it !in pcs } * 3.0 + want.count { it !in pcs } * 0.9
            c -= got.count { it >= 0 } * 0.35
            if (bass && got.firstOrNull { it >= 0 }?.rem(12) != root) c += 1.5
            if (c < bestCost) { bestCost = c; best = got.copyOf(); bestPos = pos }
        }
        place = bestPos
        val off = tonic - t
        return best!!.filter { it >= 0 }.map { it + off }.toDoubleArray()
    }
}

/** The band of a style: who holds which role and in which register everybody plays. */
internal class Band(val style: StyleSpec, /** Some pieces are told darker, some brighter. */ private val lift: Double = 0.0) {
    private val players = HashMap<Role, Player>()
    init { for ((r, id) in style.instruments) players[r] = Player(id) }
    fun of(r: Role): Player = players.getValue(r)
    fun has(r: Role) = r in players
    val pitched = Role.entries.filter { it != Role.DRUMS && it != Role.PERC && it in players }
    /** Whoever carries the tune first. */
    val leader: Role? = listOf(Role.LEAD, Role.COUNTER, Role.CHORDS, Role.ARP, Role.PAD, Role.BASS).firstOrNull { it in players }
    /** Whoever can take it over. */
    val second: Role? = listOf(Role.COUNTER, Role.CHORDS, Role.ARP).firstOrNull { it in players && it != leader && of(it).let { p -> p.hands != Hands.LOW && !(p.hands == Hands.ENSEMBLE && it == Role.CHORDS) && p.id != leader?.let { l -> of(l).id } } }
    /** Whoever plays chords; a lone pianist or guitarist does it himself. */
    val harmonist: Role? = listOf(Role.CHORDS, Role.ARP, Role.PAD).firstOrNull { it in players } ?: leader?.takeIf { of(it).complete }
    val alone = pitched.size == 1

    private val leadSpan: Voice? = leader?.let { of(it).voice }

    fun register(r: Role): Voice {
        val p = of(r); val v = p.voice
        fun span(lo: Double, hi: Double) = Voice(lo, hi, v.breathes, v.decays, v.tremolo)
        return when (r) {
            Role.LEAD, Role.COUNTER -> v
            Role.CHORDS, Role.ARP, Role.PAD -> {
                val lo = if (p.voice.lo >= 60) p.floor.toDouble().coerceAtMost(v.lo) else maxOf(48.0, minOf(v.lo, 55.0))
                val hi = if (v.lo >= 60 && p.hands != Hands.KEYS) minOf(v.hi, lo + 20) else maxOf(lo + 15, minOf(v.hi, if (r == Role.ARP) 77.0 else 72.0))
                if (p.hands == Hands.KEYS && v.lo >= 57 && p.floor < 50) span(50.0, if (r == Role.ARP) 77.0 else 71.0) else span(lo, hi)
            }
            Role.BASS -> when {
                v.lo < 36 -> span(28.0, 46.0)
                p.floor in 34..38 && p.hands == Hands.BOW -> span(36.0, 52.0)
                p.hands == Hands.KEYS || p.hands == Hands.ORGAN -> span(36.0, 52.0)
                p.floor < 44 && v.lo > 44 -> span(p.floor.toDouble(), p.floor + 14.0)
                v.lo > 50 -> span(v.lo, v.lo + 14)
                else -> span(maxOf(36.0, v.lo), maxOf(36.0, v.lo) + 14)
            }
            else -> v
        }
    }

    /** Where the tune sits best: the warm middle of its instrument, never higher than is pleasant for hours. */
    fun sweet(r: Role): Double {
        val v = of(r).voice
        val mid = v.lo + 0.5 * (v.hi - v.lo)
        // A low voice sings in its upper half, or the band has no room under it.
        val h = of(r).hands
        // Whoever plays his own chords needs both hands: the tune goes to the right one, above the middle of the keyboard.
        val own = (h == Hands.KEYS || h == Hands.HARP || h == Hands.ORGAN) && (alone || listOf(Role.CHORDS, Role.ARP).any { it != r && it in players && of(it).id == of(r).id })
        val low = if (own) 73.0 else if (h == Hands.KEYS) 71.0 else if (h == Hands.FRETS || h == Hands.HARP) 69.0 else if (h == Hands.ENSEMBLE || h == Hands.BOW) 70.0 else 65.0
        return (if (v.lo >= 65) mid - 2 else minOf(maxOf(mid, minOf(low, v.hi - 9)), maxOf(70.0, low))) + (if (v.hi - v.lo > 20) lift else 0.0)
    }
    init { require(leadSpan == null || leadSpan.hi > leadSpan.lo) }
}
