package com.storescore.engine.compose.maqam

import com.storescore.engine.model.*
import com.storescore.engine.model.DrumSound.*
import kotlin.math.max

/** One or two drummers. The first keeps the iqa' and dresses it; the second, if there is one, adds jingles and answers between the strokes. */
internal class Drummers(private val band: Band, private val s: Sec, private val out: MutableList<N>, off: Role? = null) {
    private enum class Skin { DARBUKA, RIQ, FRAME, DAVUL, KIT }
    private val style = band.style
    private val roles = listOf(Role.DRUMS, Role.PERC).filter { it in style.instruments && it != off }
    private fun skin(r: Role): Skin { val id = style.instruments.getValue(r); return when {
        "riq" in id -> Skin.RIQ; "frame" in id || "daf" in id || "bendir" in id -> Skin.FRAME; "davul" in id -> Skin.DAVUL
        listOf("darbuka", "tabla", "doumbek", "dholak", "zarb", "tombak", "hand").any { it in id } -> Skin.DARBUKA; else -> Skin.KIT } }
    /** Whoever has real eastern drums leads; a drum kit joins him. */
    private val main: Role? = roles.firstOrNull { skin(it) == Skin.DARBUKA } ?: roles.firstOrNull { skin(it) == Skin.FRAME || skin(it) == Skin.DAVUL } ?: roles.firstOrNull { skin(it) == Skin.RIQ } ?: roles.firstOrNull()
    private val dyn = 0.7 + 0.4 * s.level

    fun play() {
        if (main == null) return
        for (r in roles) if (skin(r) == Skin.KIT) kit(r, r == main) else if (r == main) { if (s.part == Part.SOLO_DRUMS) solo(r) else lead(r) } else second(r)
    }

    private fun hit(r: Role, q: Double, d: DrumSound, v: Double) { if (q < s.quarters - 1e-6) out.add(N(r, q, when (d) { DUM, BENDIR_DUM, DAVUL_DUM, DAF_DUM, KICK -> 0.8; ROLL -> 0.9; SAGAT, DAF_RING -> 1.0; else -> 0.3 }, d.ordinal.toDouble(), (v * dyn).coerceIn(0.04, 1.0))) }

    private fun lead(role: Role) {
        val r = Rng(Rng.derive(s.seed, "drum")); val i = s.iqa
        val n = (s.quarters / i.quarters + 1e-6).toInt()
        val group = if (i.quarters <= 2) 8 else if (i.quarters >= 5) 2 else 4
        // One way of playing it per section, so that it grooves; the dress changes at the ends of phrases.
        val own = r.pick(if (band.voices.isEmpty()) i.dressed else i.plain); val fancy = r.pick(i.dressed); val solo = s.part == Part.SOLO_DRUMS || band.voices.isEmpty() && !s.tutti
        val k = skin(role)
        for (c in 0 until n) {
            val pos = c % group; val last = c == n - 1
            val ending = last && s.fill && !s.last || last && solo
            val dress = solo && c % 2 == 1 || pos == group - 1 && s.level > 0.35 || s.level > 0.62 && pos % 2 == 1 || s.level > 0.8
            val p = if (ending) r.pick(i.fills) else if (dress) (if (solo) r.pick(i.dressed) else fancy) else own
            for (x in 0 until i.steps) {
                val q = c * i.quarters + x * 0.25; val g = 0.93 + 0.14 * r.nextDouble()
                val first = x * 0.25 == i.dums.firstOrNull()
                when (p[x]) {
                    'D' -> hit(role, q, dum(k), (if (first) 0.86 else 0.74) * g)
                    'T' -> hit(role, q, tak(k), (if (x * 0.25 == i.taks.lastOrNull()) 0.68 else 0.6) * g)
                    'S' -> hit(role, q, if (k == Skin.DARBUKA) SAK else tak(k), 0.74 * g)
                    'R' -> hit(role, q, if (k == Skin.DARBUKA || k == Skin.RIQ) ROLL else tak(k), 0.5 * g)
                    'd' -> hit(role, q, dum(k), 0.5 * g)
                    // The weak hand whispers, and in quiet verses leaves most of it out.
                    't' -> if (s.level > 0.45 || r.chance(0.6f)) hit(role, q, tak(k), 0.4 * g)
                    'k' -> if (s.level > 0.45 || r.chance(0.45f)) hit(role, q, ka(k), (if (x % 2 == 0) 0.32 else 0.25) * g)
                }
            }
            if (k == Skin.RIQ && s.level > 0.4) for (x in 0 until i.steps / 2) if (p[x * 2] == '.') hit(role, c * i.quarters + x * 0.5, RIQ_JINGLE, 0.22 * (0.8 + 0.4 * r.nextDouble()))
        }
        // Finger cymbals greet the refrain.
        if (s.tutti && s.level > 0.55 && roles.size == 1 && k == Skin.DARBUKA) for (c in 0 until n) if (c % group == 0) hit(role, c * i.quarters, SAGAT, 0.3)
    }

    /**
     * The drummer's own turn, built as such solos are: a call in the cycle and its answer, the call again with the weak hand running
     * under it, strings of ka and tak that crowd towards the end, and a figure that hands back to the band. Never bare strokes with rests.
     */
    private fun solo(role: Role) {
        val r = Rng(Rng.derive(s.seed, "solo")); val i = s.iqa; val k = skin(role)
        val n = (s.quarters / i.quarters + 1e-6).toInt()
        val call = r.pick(i.dressed); val roll = if (k == Skin.DARBUKA || k == Skin.RIQ) ROLL else tak(k)
        // At a quick pace the running hand takes eighths, or it would be a rattle no wrist can play.
        val grid = if (s.qSec / 4 > 0.105) 1 else 2
        for (c in 0 until n) {
            val last = c == n - 1; val way = c.toDouble() / max(1, n - 1)
            val answer = c % 2 == 1; val half = i.steps / 2
            val p = if (last) r.pick(i.fills) else call
            // Where the answer leaves the call: a run of the hands, or a roll into a slap.
            val burst = if (answer && !last) (if (r.chance(0.5f)) half else i.steps * 3 / 4) else Int.MAX_VALUE
            val rolled = r.chance(0.4f)
            for (x in 0 until i.steps) {
                val q = c * i.quarters + x * 0.25; val g = 0.93 + 0.14 * r.nextDouble()
                if (x >= burst) {
                    if (rolled) { if (x == burst) hit(role, q, roll, 0.66 * g) else if (x == i.steps - 1) hit(role, q, if (k == Skin.DARBUKA) SAK else tak(k), 0.86) }
                    else if (x % grid == 0) { val z = (x - burst) / grid; hit(role, q, if (z % 4 == 0 || z % 4 == 3) tak(k) else ka(k), (0.46 + 0.34 * (x - burst) / max(1, i.steps - burst)) * g) }
                    continue
                }
                when (p[x]) {
                    'D' -> hit(role, q, dum(k), (if (x == 0) 0.95 else 0.82) * g)
                    'T' -> hit(role, q, tak(k), 0.74 * g)
                    'S' -> hit(role, q, if (k == Skin.DARBUKA) SAK else tak(k), 0.84 * g)
                    'R' -> hit(role, q, roll, 0.6 * g)
                    'd' -> hit(role, q, dum(k), 0.6 * g)
                    't' -> hit(role, q, tak(k), 0.5 * g)
                    'k' -> hit(role, q, ka(k), 0.42 * g)
                    else -> if (x % 2 == 0) hit(role, q, ka(k), (0.3 + 0.12 * way) * g) else if (grid == 1 && (way > 0.4 || r.chance(0.45f))) hit(role, q, if (x % 4 == 3) tak(k) else ka(k), (0.22 + 0.14 * way) * g)
                }
            }
        }
    }

    /** Out of time, before the rhythm begins: single strokes, then quicker and quicker, a roll, a slap. */
    fun free() {
        val role = main ?: return; val k = skin(role); val r = Rng(Rng.derive(s.seed, "free")); val sec = 1 / s.qSec
        var q = 0.0; val total = s.quarters
        while (q < total - 0.05) {
            val len = minOf(total - q, sec * r.range(2.6f, 4.2f)).let { if (total - q - it < 1.2 * sec) total - q else it }
            var x = 0.0; var gap = 0.52 * sec; var n = 0
            while (x < len - 0.3 * sec) {
                hit(role, q + x, if (n == 0 || n % 4 == 0 && r.chance(0.6f)) dum(k) else if (n % 2 == 1) tak(k) else ka(k), (if (n == 0) 0.8 else 0.42 + 0.25 * x / len) * (0.92 + 0.16 * r.nextDouble()))
                x += gap; gap = maxOf(0.1 * sec, gap * (if (n < 2) 0.95 else 0.8)); n++
            }
            if (len > 0.9 * sec) hit(role, q + len - 0.28 * sec, if (k == Skin.DARBUKA) SAK else tak(k), 0.74)
            q += len
        }
        for (o in roles) if (o != role && skin(o) != Skin.KIT) { hit(o, 0.0, dum(skin(o)), 0.5); if (s.quarters > 2) hit(o, s.quarters / 2, if (skin(o) == Skin.RIQ) RIQ_JINGLE else tak(skin(o)), 0.4) }
    }

    private fun dum(k: Skin) = when (k) { Skin.FRAME -> BENDIR_DUM; Skin.DAVUL -> DAVUL_DUM; else -> DUM }
    private fun tak(k: Skin) = when (k) { Skin.FRAME -> BENDIR_TAK; Skin.DAVUL -> DAVUL_TEK; else -> TEK }
    private fun ka(k: Skin) = when (k) { Skin.FRAME -> KA; Skin.DAVUL -> DAVUL_TEK; Skin.RIQ -> RIQ_JINGLE; else -> KA }

    private fun second(role: Role) {
        val r = Rng(Rng.derive(s.seed, "drum2")); val i = s.iqa; val k = skin(role)
        if (s.level < 0.35 && !s.first) return
        val n = (s.quarters / i.quarters + 1e-6).toInt()
        for (c in 0 until n) for (x in 0 until i.steps) {
            val q = c * i.quarters + x * 0.25
            when (i.plain[0][x]) {
                'D' -> if (x == 0) hit(role, q, dum(k), 0.5)
                'T' -> hit(role, q, if (k == Skin.RIQ) RIQ_JINGLE else tak(k), 0.42)
                else -> if (x % 2 == 0 && (i.answer.replace(" ", "")[x] == 'k' || s.level > 0.6)) hit(role, q, if (k == Skin.RIQ) RIQ_JINGLE else ka(k), 0.24 * (0.85 + 0.3 * r.nextDouble()))
            }
        }
    }

    /** A drum kit or machine speaks the same iqa' in its own words: kick for dum, a dry knock for tak, a quiet hat for the pulse. */
    private fun kit(role: Role, alone: Boolean) {
        val r = Rng(Rng.derive(s.seed, "kit")); val i = s.iqa; val id = style.instruments.getValue(role)
        val soft = "lofi" in id || "brush" in id || s.level < 0.45
        val n = (s.quarters / i.quarters + 1e-6).toInt()
        val four = style.rhythm == RhythmId.DEEP_HOUSE || style.rhythm == RhythmId.HOUSE
        for (c in 0 until n) {
            val last = c == n - 1 && s.fill && !s.last
            val p = if (alone && last) r.pick(i.fills) else i.plain[0]
            for (x in 0 until i.steps) {
                val q = c * i.quarters + x * 0.25; val g = 0.94 + 0.12 * r.nextDouble()
                when (p[x]) {
                    'D' -> if (!four) hit(role, q, if (soft) KICK_SOFT else KICK, (if (x == 0) 0.8 else 0.66) * g)
                    'T' -> if (alone || x * 0.25 == i.taks.last()) hit(role, q, if (soft) RIM else CLAP, (if (x * 0.25 == i.taks.last()) 0.6 else 0.36) * g)
                    'S' -> hit(role, q, SNARE, 0.6 * g)
                }
                if (four && x % 4 == 0) hit(role, q, KICK, 0.74 * g)
                if (x % 2 == 0 && !(s.level < 0.4 && x % 4 != 2)) hit(role, q, if (four && x % 4 == 2 && s.level > 0.55) HAT_OPEN else HAT_CLOSED, (if (x % 4 == 2) 0.36 else 0.24) * g)
            }
        }
    }

    /** The last stroke of the piece. */
    fun last(q: Double) {
        for (r in roles) { val k = skin(r); if (k == Skin.KIT) { out.add(N(r, q, 1.0, KICK.ordinal.toDouble(), 0.7 * dyn)); out.add(N(r, q, 2.0, CRASH.ordinal.toDouble(), 0.22 * dyn)) }
            else { out.add(N(r, q, 1.0, dum(k).ordinal.toDouble(), 0.85 * dyn)); if (r == main && s.level > 0.5) out.add(N(r, q, 1.0, SAGAT.ordinal.toDouble(), 0.26 * dyn, late = 0.004)) } }
    }
}
