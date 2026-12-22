package com.storescore.engine.compose.jewish

import com.storescore.engine.model.*
import kotlin.math.abs

/** The people behind the tune: sekund, tsimbl, bass and poyk, or their modern relatives. */
internal object Band {
    fun accompany(s: Scene) {
        val roles = s.sec.roles; val leader = s.outline.leader
        for (r in listOf(Role.CHORDS, Role.ARP, Role.PAD, Role.BASS)) if (r in roles && r != leader && r != s.helper) when (r) {
            Role.CHORDS -> harmony(s, r, s.style.accomp)
            Role.ARP -> harmony(s, r, if (s.style.accomp in FIGURES && Role.CHORDS !in s.style.instruments) s.style.accomp else AccompId.ARP_WAVE)
            Role.PAD -> held(s, r, 0.34, Articulation.NORMAL)
            else -> bass(s)
        }
        for (r in listOf(Role.DRUMS, Role.PERC)) if (r in roles) Poyk.play(s, r)
    }

    /** Under free song there is no beat to keep: a chord that breathes, a rolled tsimbl, a bowed or struck tonic. */
    fun free(s: Scene, leader: Role?) {
        for (r in listOf(Role.CHORDS, Role.PAD, Role.ARP)) if (r in s.sec.roles && r != leader) {
            val p = s.player(r)
            if (!p.decays) held(s, r, 0.36, if (s.style.accomp == AccompId.TREMOLO_BED) Articulation.TREMOLO else Articulation.NORMAL)
            else {
                val c = centre(p)
                for ((i, b) in s.bars.withIndex()) for (h in b.chords.indices) {
                    val at = i * s.barQ + h * s.barQ / b.chords.size; val len = s.barQ / b.chords.size
                    if (i > 0 && h == 0 && same(s, i) && i % 2 == 1) continue
                    // Rolled upwards, then left to ring.
                    val v = voicing(b.chords[h], s.sec.tonic, c, p.stops)
                    for ((k, y) in (v + (v[0] + 12)).withIndex()) if (y <= p.hi + 1) s.add(r, at, len * 1.9, y, 0.36 - 0.02 * k, if (p.tremolo && k == 0) Articulation.TREMOLO else Articulation.NORMAL, late = 0.05 * k)
                }
            }
        }
        if (Role.BASS in s.sec.roles && leader != Role.BASS) bass(s, BassId.PEDAL)
        // Drums wait for the dance; a frame drum may mark the breath.
        for (r in listOf(Role.DRUMS, Role.PERC)) if (r in s.sec.roles) for (h in 0..1) Poyk.stroke(s.style.instruments.getValue(r), 'B', 0)?.let { s.add(r, h * s.sec.quarters / 2, 1.0, it.ordinal.toDouble(), 0.3) }
    }

    private val FIGURES = setOf(AccompId.ARP_UP, AccompId.ARP_WAVE, AccompId.ALBERTI, AccompId.BROKEN_TENTHS, AccompId.FINGERPICK, AccompId.OSTINATO, AccompId.MUSIC_BOX_FIGURE)

    /** Close position with its middle nearest to [centre]; the next chord then moves by the shortest way. */
    fun voicing(ch: Chord, tonic: Int, centre: Double, n: Int): List<Double> {
        val tones = arrayListOf(ch.root, ch.third, ch.fifth); if (ch.seventh && n > 3) tones.add((ch.root + 10) % 12)
        val pcs = tones.map { Math.floorMod(tonic + it, 12) }.let { if (n >= 3) it else if (n == 2) listOf(it[1], it[2]) else listOf(it[1]) }
        var best: List<Double> = emptyList(); var x = Double.MAX_VALUE
        val low = (centre - 12).toInt()
        for (start in low..low + 14) if (start % 12 in pcs) {
            val v = ArrayList<Double>(); var p = start
            while (v.size < pcs.size) { if (p % 12 in pcs) v.add(p.toDouble()); p++ }
            val c = abs(v.average() - centre)
            if (c < x) { x = c; best = v }
        }
        return best
    }

    /** The last chord stands on its root. */
    fun rooted(ch: Chord, tonic: Int, centre: Double, n: Int): List<Double> {
        val low = (centre - 5).toInt().let { it + Math.floorMod(tonic + ch.root - it, 12) }.toDouble()
        val third = Math.floorMod(ch.third - ch.root, 12)
        return when (n) { 1 -> listOf(low); 2 -> listOf(low, low + third); else -> listOf(low, low + third, low + 7) }
    }

    /** Harmony stays under the tune and out of the bass. */
    private fun centre(p: Player): Double = if (p.lo >= 64) p.lo + 6 else minOf(maxOf(59.5, p.lo + 6), p.hi - 5)

    /** Chord strokes per bar: digits are strength, position in the string is position in the bar. */
    private fun strokes(s: Scene, a: AccompId, r: Rng): List<String> {
        val g = s.genre
        return when (s.meter.units) {
            8 -> when {
                g == Genre.TERKISH -> listOf("..5.6.5.", "..5.6.55")
                g == Genre.TANGO -> listOf("7...6...7...6.5.", "7...6...7.....66")
                g == Genre.KHOSIDL -> listOf("..7...6.", "..7..46.", "..7...65")
                a == AccompId.OOM_PAH || a == AccompId.SKANK -> if (g == Genre.BULGAR) listOf("..7...6.", "..7..56.") else listOf("..7...6.", "..7...6.", "..7..45.")
                g == Genre.SIMCHA -> listOf("..6...6...6...6.", "7.....6.....7...", "..6...6...6..66.")
                a == AccompId.HOUSE_STABS || a == AccompId.FUNK_STABS || a == AccompId.MONTUNO -> listOf("7.....6.....5...", "..6..6....6..6..")
                g == Genre.HORA -> if (a == AccompId.STRUM_FOLK || a == AccompId.STRUM_POP) listOf("5.6.5.65", "5.65.565") else listOf("..7...6.", "..7..66.", "..7...66")
                g == Genre.BULGAR -> listOf("6..5..6.", "..6...6.")
                a == AccompId.STRUM_FOLK || a == AccompId.STRUM_POP || a == AccompId.RASGUEADO -> listOf("6..55.45", "6...5.45", "6..5.545")
                a == AccompId.BLOCK_RHYTHMIC -> listOf("..6...55", "6..5..5.")
                a == AccompId.JAZZ_COMP || a == AccompId.STRIDE -> listOf("..6...6.", "...5..6.")
                g == Genre.TISH && s.level > 0.5 -> listOf("5...5...", "5...4.4.")
                else -> listOf("5...4...", "5.......")
            }
            6 -> when {
                g == Genre.ZHOK -> listOf("....7.", "....7.", "....65")
                s.meter.groups.size == 2 && s.meter.groups[0] == 3 -> if (a == AccompId.STRUM_FOLK) listOf("6.45.4") else listOf("..5..5", "5..4.4")
                a == AccompId.OOM_PAH || a == AccompId.BLOCK_RHYTHMIC || a == AccompId.STRUM_FOLK || a == AccompId.STRUM_POP -> listOf("..6.5.", "..6.5.", "..6.54")
                else -> listOf("5.....", "5...4.")
            }
            7 -> listOf("..6.5.5", ".56.5.5")
            else -> { val x = StringBuilder(); for (n in s.meter.groups) { x.append(if (n == 1) "5" else "." + "6" + ".".repeat(n - 2)) }; listOf(x.toString()) }
        }.let { if (r.chance(0.7f)) it else it.reversed() }
    }

    private fun harmony(s: Scene, role: Role, a: AccompId) {
        val slowSection = s.sec.texture == Texture.ALONE && s.genre.mood == Mood.SLOW
        when {
            a in FIGURES || slowSection && s.player(role).chordal && s.player(role).decays -> figure(s, role, a)
            a == AccompId.SUSTAINED || a == AccompId.DRONE -> if (s.player(role).decays) figure(s, role, AccompId.BROKEN_TENTHS) else held(s, role, 0.42, Articulation.NORMAL)
            a == AccompId.TREMOLO_BED -> held(s, role, 0.38, Articulation.TREMOLO)
            s.genre == Genre.DVEYKES -> if (s.player(role).decays) figure(s, role, AccompId.BROKEN_TENTHS) else held(s, role, 0.42, Articulation.NORMAL)
            else -> rhythm(s, role, a)
        }
    }

    /** Bars in which the tune is moving; there the band keeps to the plain step, and speaks when the tune holds. */
    private fun busy(s: Scene): BooleanArray {
        val out = BooleanArray(s.bars.size)
        if (s.sec.part != Part.STRAIN && s.sec.part != Part.TAG) return out
        val u = s.meter.units; val n = IntArray(out.size)
        for (t in TunePlayers.tones(s)) { val b = t.at / u; if (b in n.indices) { n[b]++; if (t.dur * 2 >= u && t.at % u >= u / 4) n[b] -= 2 } }
        for (i in out.indices) out[i] = n[i] >= 4
        return out
    }

    private fun rhythm(s: Scene, role: Role, a: AccompId) {
        val p = s.player(role); val r = s.rng("sekund-$role"); val c = centre(p)
        val pats = strokes(s, a, r); val main = pats[0]
        val soft = main.startsWith("5....") || main.startsWith("5...4")
        val strum = p.family == Family.PLUCK; val busy = busy(s)
        for ((i, b) in s.bars.withIndex()) {
            val pat = if (s.twist == Twist.HALF) (if (main.length == 16) "6.......5......." else "6" + ".".repeat(main.length - 1)) else if (busy[i]) main else if (pats.size > 1 && (i % 4 == 3 || r.chance(0.3f))) pats[1 + r.nextInt(pats.size - 1)] else main
            var down = true
            for ((k, x) in pat.withIndex()) if (x != '.') {
                val at = k * s.meter.units / pat.length.toDouble()
                val ch = b.chord((at + 1e-6).toInt(), s.meter.units)
                val v = voicing(ch, s.sec.tonic, c, p.stops)
                var next = k + 1; while (next < pat.length && pat[next] == '.') next++
                val len = (next - k) * s.barQ / pat.length
                val short = if (soft) len * 0.95 else if (strum) minOf(len, 1.2) else minOf(len, 0.30 / s.qSec * (if (s.genre.mood == Mood.DANCE) 0.55 else 0.9))
                val vel = 0.17 + 0.055 * (x - '0') + 0.08 * s.level - (if (busy[i]) 0.03 else 0.0)
                val order = if (down) v else v.reversed()
                for ((j, y) in order.withIndex()) s.add(role, i * s.barQ + at * s.unitQ, short, y, vel * (if (down) 1.0 else 0.88), if (!soft && !p.decays) Articulation.STACCATO else Articulation.NORMAL, late = if (strum) j * 0.011 else 0.0)
                down = if (strum) !down || at % 2 == 1.0 else true
            }
        }
    }

    private fun held(s: Scene, role: Role, vel: Double, art: Articulation) {
        val p = s.player(role); val c = centre(p) - (if (role == Role.PAD) 1.5 else 0.0)
        var i = 0
        while (i < s.bars.size) {
            val b = s.bars[i]
            for (h in b.chords.indices) {
                val ch = b.chords[h]; var n = 1
                // The same chord is held on, for a breath's length.
                if (b.chords.size == 1) while (i + n < s.bars.size && s.bars[i + n].chords.size == 1 && s.bars[i + n].chords[0].same(ch) && (n + 1) * s.barQ * s.qSec < 6.0) n++
                val at = i * s.barQ + h * s.barQ / b.chords.size; val len = if (b.chords.size == 1) n * s.barQ else s.barQ / b.chords.size
                // A quiet strain gets two voices, and the bow is lifted where the singer breathes.
                val voices = if (s.level < 0.55 && s.sec.part != Part.INTRO) 2 else 3; val gap = if ((i + n) % 4 == 0 && h == b.chords.size - 1) 0.90 else 0.97
                val swell = 0.07 * kotlin.math.sin(Math.PI * ((i % 4) + 0.5) / 4)
                val v = voicing(ch, s.sec.tonic, c, p.stops.coerceAtMost(3)); val slow = s.genre.mood == Mood.SLOW && s.strain != null
                // Under a slow song: rising and falling with it, never over it, and moving where it stands still.
                val follow = if (slow) 0.06 * height(s, at, len) - 0.13 + 0.16 * (s.level - 0.45) else 0.0
                val still = if (slow && v.size > voices) resting(s, at, len) else Double.NaN
                for ((k, y) in v.take(voices).withIndex()) {
                    val loud = vel + swell + follow + 0.12 * s.level - 0.05 - 0.02 * k
                    if (k == voices - 1 && !still.isNaN()) { s.add(role, at, still - at, y, loud, art); s.add(role, still, at + len * gap - still, v[voices], loud + 0.03, Articulation.LEGATO) }
                    else s.add(role, at, len * gap, y, loud, art)
                }
                if (h == b.chords.size - 1) i += n
            }
        }
    }

    /** Where the tune lies in its own compass during a chord, 0 to 1. */
    private fun height(s: Scene, at: Double, len: Double): Double {
        val all = s.strain!!.tones; val off = s.sec.fromBar * s.barQ; val lo = all.minOf { it.sem }; val hi = all.maxOf { it.sem }
        val mine = all.filter { it.at * s.unitQ - off in at - 1e-6..at + len - 1e-6 }.ifEmpty { return 0.5 }
        return (mine.sumOf { it.sem * it.dur }.toDouble() / mine.sumOf { it.dur } - lo) / maxOf(1, hi - lo)
    }

    /** The middle of a tone the tune holds for half a bar or longer within this chord, on the grid; NaN if it never rests. */
    private fun resting(s: Scene, at: Double, len: Double): Double {
        val off = s.sec.fromBar * s.barQ
        for (t in s.strain!!.tones) { val from = t.at * s.unitQ - off; val q = t.dur * s.unitQ
            if (t.dur * 2 >= s.meter.units && from >= at - 1e-6 && from + q <= at + len + 1e-6) return from + Math.ceil(t.dur / 2.0) * s.unitQ }
        return Double.NaN
    }

    /** Broken chords, the piano's left hand, the guitar's fingers or the tsimbl's hammers. */
    private fun figure(s: Scene, role: Role, a: AccompId) {
        val p = s.player(role); val r = s.rng("figure-$role")
        val low = maxOf(p.lo - (if (p.lo > 50) 9 else 0), 45.0).coerceAtMost(p.hi - 17)
        val fastUnits = s.unitQ * s.qSec < 0.16
        val u = s.meter.units
        val shape = when (a) {
            AccompId.FINGERPICK -> if (u == 6) listOf("0.2313", "0.2132") else if (u == 7) listOf("0.21323") else listOf("0.231.23", "0.213.21", "02131213")
            AccompId.BROKEN_TENTHS -> if (u == 6) listOf("0.2.4.", "0.2.42") else if (u == 7) listOf("0.24.2.") else listOf("0.2.4.2.", "0.2.4...", "0.2.4.52")
            AccompId.ALBERTI -> if (u == 6) listOf("021212") else listOf("02120212")
            AccompId.ARP_UP -> if (u == 6) listOf("012345", "012343") else listOf("01234.32", "0123.432")
            AccompId.OSTINATO, AccompId.MUSIC_BOX_FIGURE -> if (u == 6) listOf("2.4.3.") else listOf("2.3.4.3.")
            else -> if (u == 6) listOf("012432", "0.2432") else if (u == 7) listOf("012.323") else listOf("01243.21", "0.243.21", "012.4.32")
        }
        val pat = r.pick(shape).let { x -> if (x.length == u) x else (x + x + x).take(u) }
        val busy = busy(s)
        for ((i, b) in s.bars.withIndex()) {
            // At a phrase end the hand opens and waits.
            val rest = i % 4 == 3 && s.genre.mood == Mood.SLOW
            for ((k, x) in pat.withIndex()) if (x != '.') {
                if (rest && k > u * 5 / 8) continue
                if ((fastUnits || busy[i] && a != AccompId.ALBERTI) && k % 2 == 1) continue
                val ch = b.chord(k, u)
                val root = low + Math.floorMod(s.sec.tonic + ch.root - low.toInt(), 12)
                val third = Math.floorMod(ch.third - ch.root, 12).toDouble()
                val y = root + when (x) { '0' -> 0.0; '1' -> third; '2' -> 7.0; '3' -> 12.0; '4' -> 12 + third; else -> 19.0 }
                var pitch = y; while (pitch > p.hi + 1) pitch -= 12
                val ring = if (p.decays) minOf(u - k, 4) * s.unitQ else s.unitQ * 1.05
                s.add(role, i * s.barQ + k * s.unitQ, ring, pitch, 0.32 + 0.12 * s.level + (if (k == 0) 0.05 else 0.0) - 0.02 * abs(k - u / 2) / u)
            }
        }
    }

    // ---- bass ----

    private fun bass(s: Scene, id: BassId = s.style.bass) {
        val p = s.player(Role.BASS); val r = s.rng("bass"); val u = s.meter.units
        // Written where the bass speaks, not where it growls.
        val low = if (p.lo < 36) 31 else p.lo.toInt().coerceAtMost(45)
        fun at(sem: Int): Int { val x = low + Math.floorMod(s.sec.tonic + sem - low, 12); return x }
        for ((i, b) in s.bars.withIndex()) {
            val q = i * s.barQ; val ch = b.chords[0]; val root = at(ch.root)
            val fifth = (root + 7).let { if (it > low + 13) it - 12 else it }
            val last = i == s.bars.size - 1; val nextRoot = at((if (last) s.next?.takeIf { it.part == Part.STRAIN && it.tune === s.sec.tune }?.let { s.tune.strains.getValue(it.letter).bars[0].chords[0].root } ?: 0 else s.bars[i + 1].chords[0].root))
            fun hit(x: Double, d: Double, pitch: Int, v: Double) = s.add(Role.BASS, q + x * s.unitQ, d * s.unitQ, pitch.toDouble(), v + 0.12 * s.level)
            if (b.chords.size == 2) {
                val r2 = at(b.chords[1].root)
                hit(0.0, u * 0.46, root, 0.56); hit(u / 2.0, u * 0.44, r2, 0.52); continue
            }
            val walk = (last || i % 4 == 3 && r.chance(0.35f)) && s.level > 0.35 && u >= 6 && s.genre.mood != Mood.SLOW && id != BassId.PEDAL && id != BassId.ROOTS_LONG
            // A run into the next strain, by step, landing on its root.
            fun run(from: Int, notes: Int) {
                val len = (u - from) / notes.toDouble()
                val up = nextRoot - 5 >= low - 2 && r.chance(0.7f)
                val target = if (up || nextRoot + 7 > low + 17) nextRoot else nextRoot
                for (k in 0 until notes) {
                    val left = notes - k
                    val g = b.degree(target - s.sec.tonic) + (if (up) -left else left)
                    hit(from + k * len, len * 0.85, s.sec.tonic + b.sem(g, ch), 0.46 + 0.02 * k)
                }
            }
            when {
                s.twist == Twist.HALF -> hit(0.0, u * 0.9, root, 0.55)
                id == BassId.PEDAL -> if (i % 2 == 0 || !same(s, i)) hit(0.0, u * (if (i + 1 < s.bars.size && same(s, i + 1)) 1.95 else 0.96), if (s.genre.mood == Mood.SLOW && i < 2 && b.centre == 0) at(0) else root, 0.44)
                id == BassId.ROOTS_LONG || id == BassId.ARCO_LINE || id == BassId.SUB_SPARSE -> {
                    val pass = id == BassId.ARCO_LINE || r.chance(0.35f)
                    hit(0.0, if (pass) u * 0.7 else u * 0.95, root, 0.48)
                    if (pass) { val g = b.degree(nextRoot - s.sec.tonic) + (if (nextRoot > root) -1 else 1); hit(u * 0.75, u * 0.23, s.sec.tonic + b.sem(g, ch), 0.40) }
                }
                walk && u == 8 -> { hit(0.0, 1.7, root, 0.60); if (s.unitQ * s.qSec < 0.14) run(4, 2) else if (r.chance(0.5f)) run(4, 4) else { hit(2.0, 1.5, fifth, 0.48); run(4, 2) } }
                walk && u == 6 -> { hit(0.0, 1.8, root, 0.58); run(2, 2) }
                s.genre == Genre.TERKISH -> { hit(0.0, 2.4, root, 0.62); hit(3.0, 0.8, root, 0.44); hit(4.0, 1.7, fifth, 0.54); hit(6.0, 1.7, root, 0.50) }
                id == BassId.OCTAVES || s.genre == Genre.SIMCHA && id != BassId.POP_EIGHTHS && id != BassId.HOUSE_OFFBEAT -> for (k in 0 until u) hit(k.toDouble(), 0.8, if (k % 2 == 0) root else if (root + 12 <= low + 19) root + 12 else root, if (k % 4 == 0) 0.58 else 0.48)
                id == BassId.HOUSE_OFFBEAT -> for (k in 0 until u / 2) hit(k * 2 + 1.0, 0.9, root, 0.56)
                id == BassId.POP_EIGHTHS -> for (k in 0 until u) if (k != 1 || s.level > 0.5) hit(k.toDouble(), 0.88, if (k == u - 1 && !last) root + (if (nextRoot > root) 2 else if (nextRoot < root) -2 else 0) else root, if (k % 4 == 0) 0.56 else 0.44)
                id == BassId.WALKING -> { val steps = if (u == 6) 3 else 4; for (k in 0 until steps) hit(k * u / steps.toDouble(), u / steps * 0.92, when (k) { 0 -> root; steps - 1 -> nextRoot + (if (nextRoot > root) -1 else 1) * (if (nextRoot == root) 5 else 2); 1 -> at(ch.third); else -> fifth }, 0.5) }
                id == BassId.SYNCOPATED || id == BassId.EASTERN_OSTINATO || id == BassId.TUMBAO -> if (u == 8) { hit(0.0, 2.4, root, 0.58); hit(3.0, 2.4, root, 0.48); hit(6.0, 1.7, fifth, 0.52) } else { hit(0.0, u * 0.45, root, 0.56); hit(u - 2.0, 1.7, fifth, 0.48) }
                u == 8 -> { hit(0.0, if (s.genre.mood == Mood.DANCE) 2.0 else 3.2, root, 0.60); hit(4.0, if (s.genre.mood == Mood.DANCE) 1.9 else 3.0, fifth, 0.53) }
                u == 6 && s.meter.groups[0] == 3 -> { hit(0.0, 2.6, root, 0.56); hit(3.0, 2.4, fifth, 0.46) }
                u == 6 -> hit(0.0, if (s.genre == Genre.ZHOK) 3.2 else 2.0, if (i % 2 == 1 && same(s, i)) fifth else root, 0.58)
                else -> { var x = 0; for ((k, g) in s.meter.groups.withIndex()) { hit(x.toDouble(), g * 0.8, if (k % 2 == 0) root else fifth, if (k == 0) 0.58 else 0.48); x += g } }
            }
        }
    }

    private fun same(s: Scene, i: Int) = i > 0 && s.bars[i].chords.size == 1 && s.bars[i - 1].chords.last().same(s.bars[i].chords[0])
}

/** The drum, large or modern. Strokes are named by what they do and translated for the kit that plays them. */
internal object Poyk {
    /** B bass stroke, A answering stroke, L light stroke, J jingle or hat, O open cymbal, C crash. A digit is strength, 9 the strongest. */
    private class Beat(val plain: String, val busy: String, val soft: String, val fill: String)

    private val beats: Map<Genre, Beat> = mapOf(
        Genre.RIKUD to Beat("B 9...8...;A ..7...7.;J 5.4.5.4.", "B 9...8..5;A ..7..47.;O ..5...5.", "B 7...6...;A ..5...5.", "B 9...8...;A 5.6.6777"),
        Genre.FREYLEKHS to Beat("B 9...8...;O ..6...6.;L ...3...3", "B 9..68...;O ..6...6.;A ......45", "B 7...6...;O ..4...4.", "A 5.556.67;B 9...8..."),
        Genre.SHER to Beat("B 8...6...;L ..5..55.;J 4...4...", "B 8...6...;L ..55.55.;O ..4...4.", "B 6...5...;L ..4...4.", "A 6.55.665;B 8...7..."),
        Genre.BULGAR to Beat("B 9..8..7.;O ..5...5.;L .3..3..3", "B 9..8..7.;A ..5..6.6;O ..4...4.", "B 7..6..5.;J 3.3.3.3.", "A 6.56.567;B 9..8...."),
        Genre.KHOSIDL to Beat("B 9...7...;O ..6...5.", "B 9...7..5;O ..6...6.;L ...33..3", "B 7...5...;L ..4...4.", "B 9...7...;A ..5.5566"),
        Genre.TERKISH to Beat("B 9..57.6.;L ..4..4.4", "B 9..57.6.;A ..5.....;J 4.4.4.4.", "B 7..45.5.", "B 9..57...;A .....567"),
        Genre.ZHOK to Beat("B 8.....;L ....6.", "B 8.....;L ....65;J 3..3..", "B 6.....;L ....4.", "B 8.....;A ..5.66"),
        Genre.WALTZ to Beat("B 7.....;L ..5.4.", "B 7.....;L ..5.54;J 3.3.3.", "B 5.....;L ..3.3.", "B 7.....;A ..4.55"),
        Genre.MARCH to Beat("B 9...7...;A ..6...6.", "B 9.......8.......;A 5...6.335...6.55", "B 7...5...;L ..4...4.", "B 9.......8.......;A 6.336.336.666777"),
        Genre.HORA to Beat("B 9..58...;A ..7...7.;J 4.4.4.4.", "B 9..58..5;A ..7...77;O ..4...4.", "B 7...6...;L ..5...5.", "B 9...8...;A ..6.6777"),
        Genre.POLKA to Beat("B 9...8...;A ..7...7.", "B 9...8...;A ..7..57.;O ..5...5.", "B 6...5...;L ..4...4.", "B 9...8...;A 5.6.6667"),
        Genre.TISH to Beat("B 7...5...;L ..4...4.", "B 7...6...;L ..4..44.;J ..3...3.", "B 6.......;L ....3...", "B 7...5...;L ..5.555."),
        Genre.SIMCHA to Beat("B 9...9...9...9...;A ....8.......8...;O ..6...6...6...6.", "B 9...9...9...9...;A ....8.......8..5;O ..6...6...6...6.;J 4.4.4.4.4.4.4.4.", "B 7.......7.......;J ..4...4...4...4.", "B 9...9...9...9...;A 5...7...6.6.7777"),
        Genre.POP to Beat("B 8.....6.7.......;A ....7.......7...;J 5.4.5.4.5.4.5.4.", "B 8.....6.7.6.....;A ....7.......7..4;J 5.4.5.4.5.4.5.4.", "B 6.......5.......;L ....4.......4...;J 3...3...3...3...", "B 8.....6.7.......;A ....7...5.6.6677"),
        Genre.TANGO to Beat("B 7...5...6...5...;L ..............4.", "B 7...5...6...5...;L ......4.....4.4.", "B 6...4...5...4...", "B 7...5...6...;A ........4.4.5555"),
        Genre.LADINO to Beat("B 7.....;L ..4.4.;A ...5..", "B 7...4.;L ..4..4;A ...5..;J 3.3.3.", "B 5.....;L ...4..", "B 7.....;A ..45.5"),
        Genre.SEVEN to Beat("B 9..7.6.;A ..5.5.5", "B 9..7.6.;A ..5.5.5;J 44444.4", "B 7..5.5.;L ..3.3.3", "B 9..7...;A ..5.677"),
        Genre.STEP to Beat("B 8...6...;A ..6..5..;L ...3...3", "B 8..56...;A ..6...6.;L .3.3.3.3", "B 7.......;L ..4..4..", "B 8...6...;A ..6.5566"),
        Genre.OTHER to Beat("B 8...6...;A ..5...6.", "B 8...6..4;A ..5...6.;J 4.4.4.4.", "B 6...4...;L ..4...4.", "B 8...6...;A ..5.5566"),
    )

    fun play(s: Scene, role: Role) {
        val id = s.style.instruments.getValue(role); val r = s.rng("poyk-$role")
        var g = s.genre
        if (s.style.rhythm == RhythmId.NONE || s.style.rhythm == RhythmId.NONE_3 || s.style.rhythm == RhythmId.RUBATO) if (g != Genre.KHOSIDL && g != Genre.FREYLEKHS) g = if (s.meter.units == 6) Genre.WALTZ else Genre.TISH
        val b = beats[g]
        val both = Role.DRUMS in s.sec.roles && role == Role.PERC
        val scale = (0.55 + 0.5 * s.level) * (if (both) 0.8 else 1.0) * (if (s.sec.texture == Texture.BREAK) 1.08 else 1.0)
        for (i in s.bars.indices) {
            val lastBar = i == s.bars.size - 1
            val half = s.twist == Twist.HALF && !(lastBar && s.level > 0.45)
            val text = when {
                half && s.meter.units != 8 -> (if (i % 2 == 0) "B 8" else "A 7") + ".".repeat(s.meter.units - 1)
                half -> if (i % 2 == 0) "B 8.......;L ......3." else "B 5.....4.;A 7......."
                s.twist == Twist.CLAP && s.meter.units == 8 && !lastBar -> "B 9...7...;K ..8...8."
                s.twist == Twist.CLAP && s.meter.units == 6 && !lastBar -> "B 8.....;K ..7.7."
                b == null || s.meter.units !in intArrayOf(8, 6, 7) || s.meter.units != unitsOf(b.plain) && unitsOf(b.plain) != 16 -> groups(s.meter)
                s.sec.part == Part.INTRO && i == 0 && s.sec.bars > 1 && s.level < 0.5 -> b.soft
                lastBar && (s.level > 0.45 || r.chance(0.5f)) && s.sec.part != Part.TAG -> b.fill
                s.level < 0.42 -> b.soft
                i % 4 == 3 && r.chance(0.6f) || s.level > 0.72 && s.sec.statement % 2 == 1 -> b.busy
                else -> b.plain
            }
            for (l in text.split(';')) {
                val kind = l[0]; val pat = l.substring(2)
                for ((k, x) in pat.withIndex()) if (x != '.') {
                    // Two drummers do not double each other stroke for stroke.
                    if (both && kind == 'B' && k > 0) continue
                    stroke(id, kind, k)?.let { s.add(role, i * s.barQ + k * s.barQ / pat.length, 0.24, it.ordinal.toDouble(), ((x - '0') / 9.0 * 0.86 + 0.05) * scale) }
                }
            }
            if (i == 0 && s.sec.part == Part.STRAIN && s.sec.statement % 2 == 0 && s.level > 0.66 && r.chance(0.7f)) stroke(id, 'C', 0)?.let { s.add(role, 0.0, 2.0, it.ordinal.toDouble(), 0.62 * scale) }
        }
    }

    private fun unitsOf(p: String) = p.substringBefore(';').length - 2
    private fun groups(m: Meter): String {
        val b = StringBuilder(); val a = StringBuilder()
        for ((i, n) in m.groups.withIndex()) { b.append(if (i == 0) "8" else "6").append(".".repeat(n - 1)); a.append(if (n == 1) "." else "." + ".".repeat(n - 2) + "5") }
        return "B $b;L $a"
    }

    fun stroke(kit: String, k: Char, at: Int): DrumSound? = when {
        k == 'K' -> DrumSound.CLAP
        "darbuka" in kit || "riq" in kit || "doumbek" in kit || "tar" in kit || "eastern" in kit || "zarb" in kit || "tombak" in kit -> when (k) { 'B' -> DrumSound.DUM; 'A' -> DrumSound.TEK; 'L' -> if (at % 2 == 0) DrumSound.TEK else DrumSound.KA; 'J', 'O' -> DrumSound.RIQ_JINGLE; else -> null }
        "frame" in kit || "daf" in kit || "bendir" in kit -> when (k) { 'B' -> DrumSound.BENDIR_DUM; 'A', 'O' -> DrumSound.BENDIR_TAK; 'L' -> DrumSound.KA; 'J' -> null; else -> DrumSound.DAF_DUM }
        "davul" in kit || "tapan" in kit -> when (k) { 'B' -> DrumSound.DAVUL_DUM; 'A', 'O' -> DrumSound.DAVUL_TEK; 'L' -> DrumSound.DAVUL_TEK; else -> null }
        "cajon" in kit -> when (k) { 'B' -> DrumSound.CAJON_BASS; 'A', 'O' -> DrumSound.CAJON_SLAP; 'L' -> DrumSound.SHAKER; 'J' -> DrumSound.SHAKER; else -> null }
        "soft_perc" in kit || "shaker" in kit -> when (k) { 'B' -> DrumSound.KICK_SOFT; 'A', 'O' -> DrumSound.TAMBOURINE; 'L', 'J' -> DrumSound.SHAKER; else -> DrumSound.TRIANGLE }
        "brush" in kit -> when (k) { 'B' -> DrumSound.KICK_SOFT; 'A', 'L' -> DrumSound.BRUSH_TAP; 'J' -> DrumSound.HAT_PEDAL; 'O' -> DrumSound.HAT_CLOSED; else -> null }
        "latin" in kit -> when (k) { 'B' -> DrumSound.CONGA_LOW; 'A' -> DrumSound.CONGA_SLAP; 'L' -> DrumSound.CONGA_HIGH; 'J', 'O' -> DrumSound.SHAKER; else -> null }
        else -> when (k) { 'B' -> DrumSound.KICK; 'A' -> DrumSound.SNARE; 'L' -> DrumSound.SNARE_GHOST; 'J' -> DrumSound.HAT_CLOSED; 'O' -> DrumSound.HAT_OPEN; else -> DrumSound.CRASH }
    }
}
