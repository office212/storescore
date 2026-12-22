package com.storescore.engine.compose.western

import com.storescore.engine.compose.Character
import com.storescore.engine.compose.Feel
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Kind
import com.storescore.engine.compose.Movements
import com.storescore.engine.compose.Texture
import com.storescore.engine.compose.harmonicWorld
import com.storescore.engine.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Which part of a theme a section sings. */
internal enum class Cut { WHOLE, SECOND, LAST, NONE }

/** How a statement treats its theme. */
internal enum class Manner { PLAIN, ORNAMENTED, PARAPHRASED, SOLO, BROAD }

/** One section, with everything needed to write it without looking at any other. */
internal class Sec(
    val index: Int, val movement: Int, val label: String, val kind: Kind, val theme: Char, val owner: Int, val cut: Cut, val units: Int, val extraBars: Int, val occurrence: Int,
    val tonic: Double, val level: Double, val roles: Set<Role>, val tune: Role?, val manner: Manner, val texture: Texture, val seed: Long, val lastOfMovement: Boolean, val final: Boolean,
) {
    var qpm = 0.0; var startFrame = 0L; var endFrame = 0L
    /** Where the closing chord of the piece falls; only in the last section. */
    var closeFrame = -1L
    var ritard = 0.0
    var energy = 0f
    var character: Character? = null
    /** Unit from which a role plays; absent means from the start. */
    var enters: Map<Role, Int> = emptyMap()
    /** The next section, for turnarounds, pickups and pivots. */
    var next: Sec? = null
    val still get() = character == Character.SOLILOQUY
    val summit get() = character == Character.SUMMIT
}

internal class Plan(val style: StyleSpec, val seed: Long, val clock: Clock, val band: Band, val totalFrames: Long) {
    /** The tonic of the piece. Chosen once the first theme is known, so that it lies well for its player. */
    var home = 48.0
    lateinit var sections: List<Sec>
    val speech = Cells.speech(style)
    val blues = WesternForm.blues(style, clock)
    val world = harmonicWorld(style.harmony, style.scale)
    /** Chords on a ukulele, a mandolin or a vibraphone have nowhere to go but among the notes of the tune. */
    val small = band.harmonist?.let { it != band.leader && band.of(it).floor >= 50 && band.of(it).polyphonic } == true
    val lone = band.pitched.size == 1 && band.leader?.let { band.of(it).hands == Hands.LOW && it != Role.BASS } == true
    private val themes = HashMap<Long, Theme>()
    /** Themes that never get more room than a phrase are written that short, with a beginning and an end; a listener must not enter in the middle of a tune. */
    private val short = HashMap<Long, Int>()
    private fun key(letter: Char, owner: Int) = owner * 1000L + letter.code
    fun shorten(letter: Char, owner: Int, units: Int) = synchronized(themes) { short[key(letter, owner)] = units; themes.clear() }
    /** With the key given, the tune has to be written for the compass of whoever plays it; otherwise the key follows the tune. */
    private val reach: ClosedFloatingPointRange<Double>? = band.leader?.takeIf { style.tonics.size == 1 }?.let { r ->
        val v = band.of(r).voice; val sweet = band.sweet(r)
        val t = (0..8).map { style.tonics[0] % 12 + 12.0 * it }.minBy { abs(it + 7 - sweet) + (if (maxOf(v.lo - 2, sweet - 12) - it > -1) 20 else 0) + (if (minOf(v.hi + 1.6, sweet + 9) - it < 7) 20 else 0) }
        (maxOf(v.lo - 2, sweet - 12) - t)..(minOf(v.hi + 1.6, sweet + 9) - t)
    }

    fun themeSeed(letter: Char, owner: Int) = Rng.derive(seed, 37, owner.toLong(), letter.code.toLong())

    /** Themes are written when first needed and belong to this piece alone. */
    fun theme(letter: Char, owner: Int): Theme = synchronized(themes) {
        themes.getOrPut(key(letter, owner)) {
            val w = ThemeWriter(style, clock, speech, reach)
            // The refrain of a song is a tune of its own; a bridge is there to lead away and back.
            val contrast = letter == 'C' || letter == 'B' && style.form != FormId.VERSE_CHORUS && style.form != FormId.NIGUN_PARTS
            w.write(if (blues) WesternForm.bluesUnits(clock) else short[key(letter, owner)] ?: (clock.phraseUnits * 2), contrast && !blues, blues, themeSeed(letter, owner), if (letter == 'A') null else theme('A', owner))
        }
    }
}

/** Lays out a piece: which themes, in which order, who plays, how full, and the exact length. */
internal object WesternForm {
    const val SHORT = 600

    fun blues(style: StyleSpec, clock: Clock) = style.harmony == HarmonyId.BLUES_12 && clock.metre != Metre.ODD && harmonicWorld(style.harmony, style.scale) == HarmonicWorld.TRIADIC
    fun bluesUnits(clock: Clock) = if (clock.metre == Metre.QUAD && clock.unitBars == 1) 12 else 6

    private class Draft(val label: String, val kind: Kind, val theme: Char, val cut: Cut, val units: Int, val extra: Int = 0, val texture: Texture = Texture.OWN, val broad: Boolean = false) {
        fun copy(label: String = this.label, units: Int = this.units, extra: Int = this.extra, kind: Kind = this.kind, theme: Char = this.theme) = Draft(label, kind, theme, cut, units, extra, texture, broad)
    }
    private class Mov(val index: Int, val qpm: Double, val bars: Int, val tonic: Double, val character: Character?, val turn: Int, val again: Int, val omit: Role?)

    fun plan(style: StyleSpec, seed: Long, durationSec: Int): Plan {
        val rng = Rng(Rng.derive(seed, "form"))
        val lo = minOf(style.bpmLow, style.bpmHigh).toDouble(); val hi = maxOf(style.bpmLow, style.bpmHigh).toDouble()
        val base = lo + (hi - lo) * (0.03 + 0.94 * rng.nextDouble())
        val clock = Clock(style, base)
        val band = Band(style, rng.pick(listOf(-2.0, -0.5, 1.0, 2.5, 4.0)))
        val total = durationSec.toLong() * SAMPLE_RATE
        val long = durationSec >= SHORT
        fun barSec(q: Double) = clock.barQ * 60 / q

        // Length first. Whole bars, then the tempo within the style's own range, then the ring of the last chord make it exact.
        val ringLow = 3.0 + 0.8 * style.space; val ringHigh = ringLow + 2.6
        val rit = if (steady(style)) 0.0 else minOf(clock.barQ, 4.0) * 0.24
        val cast = if (long) Movements.cast(style, Rng(rng.nextLong()), durationSec - ringLow - 1.0) else null
        val n = cast?.size ?: 1
        val qpms = DoubleArray(n) { i -> if (cast == null) base else lo + (hi - lo) * (0.1 + 0.8 * (cast[i].character.tempo + (rng.nextDouble() - 0.5) * 0.16).coerceIn(0.0, 1.0)) }
        val bars = IntArray(n)
        var used = 0.0
        for (i in 0 until n) {
            val share = if (i == n - 1) durationSec - (ringLow + ringHigh) / 2 - rit * 60 / qpms[i] - used else cast!![i].seconds
            val whole = clock.phraseUnits * clock.unitBars
            bars[i] = if (i == n - 1) maxOf(1, (share / barSec(qpms[i])).roundToInt()) else maxOf(whole * 2, (share / barSec(qpms[i]) / whole).roundToInt() * whole)
            used += bars[i] * barSec(qpms[i]) + (if (i < n - 1) rit * 0.5 * 60 / qpms[i] else 0.0)
        }
        fun music(k: Int) = (0 until n).sumOf { (if (it == n - 1) k else bars[it]) * barSec(qpms[it]) + (if (it < n - 1) rit * 0.5 else rit) * 60 / qpms[it] }
        var ring = 0.0; var scale = 1.0
        val start = bars[n - 1]
        for (k in listOf(start, start + 1, start - 1, start - 2)) {
            if (k < 1) continue
            val m = music(k)
            ring = (durationSec - m).coerceIn(ringLow, ringHigh)
            scale = m / (durationSec - ring) // above one plays faster
            val fits = qpms.all { it * scale in (if (hi - lo < 0.5) lo - 0.001 else lo * 0.99)..(if (hi - lo < 0.5) hi + 0.001 else hi * 1.01) }
            bars[n - 1] = k
            if (fits) break
            if (k == start - 2 || k == 1) { scale = 1.0; ring = durationSec - m; if (ring < ringLow && k > 1) continue; break }
        }
        if (ring < 1.2) { while (bars[n - 1] > 1 && durationSec - music(bars[n - 1]) < ringLow) bars[n - 1]--; scale = 1.0; ring = durationSec - music(bars[n - 1]) }
        // Even an audition too short for a single slow bar gets one, played as fast as it takes.
        if (ring < 1.2) { ring = minOf(2.0, durationSec * 0.3); scale = music(bars[n - 1]) / (durationSec - ring) }

        val plan = Plan(style, seed, clock, band, total)
        val home = homeKey(plan, rng); plan.home = home
        val movs = ArrayList<Mov>()
        val turns = IntArray(Character.entries.size) { rng.nextInt(6) }
        val rest = listOf(Role.PAD, Role.PERC, Role.COUNTER, Role.DRUMS, Role.ARP, Role.BASS).filter { it in style.instruments && style.instruments.size >= 4 }
        var key = 0; var lastOmit: Role? = null
        for (i in 0 until n) {
            val ch = cast?.get(i)?.character
            key = if (i == 0 || i == n - 1) 0 else if (style.tonics.size == 1) 0 else if (style.tonics.size > 1) Math.floorMod(rng.pick(style.tonics) - plan.homePc(), 12).let { if (it > 6) it - 12 else it }
            else (key + rng.pick(listOf(5, -5, 2, -2, 3, -3, 7, 5))).let { if (it > 5) it - 12 else if (it < -6) it + 12 else it }
            val omit = if (n == 1 || i == 0 || ch == Character.SUMMIT || rest.isEmpty() || rng.chance(0.15f)) null else rest.filter { it != lastOmit }.let { if (it.isEmpty()) null else rng.pick(it) }
            lastOmit = omit
            movs.add(Mov(i, qpms[i] * scale, bars[i], home + key, ch, if (ch == null) 0 else turns[ch.ordinal] + cast.take(i).count { it.character == ch }, cast?.take(i)?.count { it.character == ch } ?: 0, omit))
        }

        val drafts = ArrayList<Pair<Mov, Draft>>()
        var before: List<String> = emptyList(); val seen = HashSet<List<String>>()
        for (m in movs) {
            fun lay(attempt: Int) = layout(plan, m, attempt, n, Rng(Rng.derive(seed, 11, m.index.toLong(), attempt.toLong())))
            var d = lay(0)
            if (n > 1 && (!Movements.differs(d.map { it.label }, before) || Movements.plan(d.map { it.label }) in seen)) {
                val o = (1..6).map(::lay).filter { Movements.differs(it.map { x -> x.label }, before) }
                d = o.firstOrNull { Movements.plan(it.map { x -> x.label }) !in seen } ?: o.firstOrNull() ?: d
            }
            before = d.map { it.label }; seen += Movements.plan(before)
            for (x in d) drafts.add(m to x)
        }

        // Two minutes or fewer often leave a theme only a phrase. Then it is composed for that phrase.
        var moved = 0.0
        if (!plan.blues) {
            val block = clock.phraseUnits * 2
            for ((k, l) in drafts.filter { it.second.cut != Cut.NONE }.groupBy { it.first.index to it.second.theme }) {
                if (l.any { (m, d) -> d.broad || m.character == Character.CHORALE || m.character == Character.SOLILOQUY }) continue
                val most = l.maxOf { it.second.units }
                if (most in 2 until block) plan.shorten(k.second, k.first, most)
                if (most in 2 until block && n == 1 && k.second == 'A') { plan.home = homeKey(plan, Rng(Rng.derive(seed, "home"))); moved = plan.home - home }
            }
        }

        val out = ArrayList<Sec>(); val counts = HashMap<String, Int>()
        val sizes = drafts.groupingBy { it.first.index }.eachCount(); val firsts = HashMap<Int, Int>()
        var t = 0.0; var prior: Set<Role> = emptySet()
        for ((i, pd) in drafts.withIndex()) {
            val (m, d) = pd
            val at = i - firsts.getOrPut(m.index) { i }; val size = sizes.getValue(m.index)
            val recall = m.index > 0 && d.theme == 'A' && (m.character == Character.CODA || m.character == Character.SUMMIT)
            val owner = if (recall) 0 else m.index
            val ck = "${m.index}${d.theme}"
            val occ = counts.getOrDefault(ck, 0) + (if (recall) 5 else 0)
            if (d.kind == Kind.THEME || d.kind == Kind.SOLO || d.kind == Kind.ENDING) counts[ck] = counts.getOrDefault(ck, 0) + 1
            val sr = Rng(Rng.derive(seed, 21, i.toLong()))
            val x = i / maxOf(1.0, drafts.size - 1.0); val mx = at / maxOf(1.0, size - 1.0)
            val shape = level(style, d.kind, d.theme, x, mx, n, sr)
            val lv = if (m.character == null) shape else (m.character.level + 0.25 * (shape - 0.55) + 0.12 * (sin(PI * mx) - 0.6)).coerceIn(0.05, 1.0)
            // A contrasting middle section of a longer form moves to the subdominant and comes back.
            val visit = if (d.theme == 'C' && d.kind == Kind.THEME && plan.world == HarmonicWorld.TRIADIC && !plan.blues && style.tonics.size != 1 && !Changes.looping(style.harmony) && Rng(Rng.derive(seed, 23, m.index.toLong())).chance(0.55f)) (if (Changes.minorTonic(style.harmony, style.scale)) 5.0 else -7.0).let { if (m.tonic + it > 60) it - 12 else if (m.tonic + it < 43) it + 12 else it } else 0.0
            val final = i == drafts.size - 1
            val tune = whoSings(plan, m, d, occ, sr)
            var roles = who(plan, d, lv, m, sr, final, prior, tune)
            if (tune != null) roles = roles + tune
            prior = roles
            val manner = when {
                d.kind == Kind.SOLO -> Manner.SOLO
                d.broad || m.character == Character.CHORALE || m.character == Character.SOLILOQUY -> Manner.BROAD
                occ == 0 || d.kind == Kind.ENDING && occ < 2 -> Manner.PLAIN
                occ % 3 == 1 -> Manner.ORNAMENTED
                occ % 3 == 2 -> Manner.PARAPHRASED
                else -> Manner.ORNAMENTED
            }
            val s = Sec(i, m.index, d.label, d.kind, d.theme, owner, d.cut, d.units, d.extra, occ, m.tonic + moved + visit, lv, roles, tune, manner, if (d.texture == Texture.ARPEGGIO && style.instruments.size >= 5) Texture.OWN else d.texture, Rng.derive(seed, 31, i.toLong()), at == size - 1 && !final, final)
            s.character = m.character
            s.qpm = m.qpm
            s.energy = (style.energy * 0.6f + 0.4f * lv.toFloat()).coerceIn(0f, 1f)
            s.startFrame = (t * SAMPLE_RATE).toLong()
            t += (d.units * clock.unitQ + d.extra * clock.barQ) * 60 / s.qpm
            if (final) { s.ritard = rit; t += rit * 60 / s.qpm; s.closeFrame = minOf((t * SAMPLE_RATE).toLong(), total - SAMPLE_RATE * 6L / 5) }
            else if (at == size - 1) { s.ritard = rit * 0.5; t += rit * 0.5 * 60 / s.qpm }
            s.endFrame = if (final) total else (t * SAMPLE_RATE).toLong()
            out.add(s)
        }
        for (i in 0 until out.size - 1) out[i].next = out[i + 1]
        entrances(plan, out)
        plan.sections = out
        return plan
    }

    private fun Plan.homePc() = Math.floorMod(home.roundToInt(), 12)

    /** Beats that never slow down. */
    fun steady(s: StyleSpec) = s.rhythm in setOf(RhythmId.HOUSE, RhythmId.DEEP_HOUSE, RhythmId.DISCO, RhythmId.SYNTHWAVE, RhythmId.FUNK, RhythmId.LOFI_SWUNG, RhythmId.HIPHOP_CHILL, RhythmId.TRIPHOP, RhythmId.BREAKBEAT_SOFT, RhythmId.REGGAE_ONE_DROP, RhythmId.SKA)

    /** A key the leading instrument likes and in which the first theme lies in its best register. */
    private fun homeKey(plan: Plan, rng: Rng): Double {
        val style = plan.style; val band = plan.band
        val lead = band.leader ?: return 48.0
        val p = band.of(lead)
        val liked = when {
            style.tonics.isNotEmpty() -> style.tonics
            Role.entries.any { band.has(it) && it != Role.DRUMS && it != Role.PERC && it != Role.BASS && band.of(it).hands == Hands.FRETS } -> if (Changes.minorTonic(style.harmony, style.scale)) listOf(9, 4, 2, 11) else listOf(7, 0, 2, 9, 4)
            p.breathes -> listOf(5, 10, 3, 0, 7, 8)
            p.hands == Hands.BOW -> listOf(7, 2, 9, 0, 5)
            else -> listOf(0, 5, 7, 2, 3, 10, 8)
        }.distinct()
        val draft = plan.theme('A', 0)
        val sweet = band.sweet(lead); val v = p.voice
        return liked.map { pc -> val t = (if (pc > 8) 36 else 48) + pc; val mid = t + (draft.low + draft.high) / 200.0; t.toDouble() to (0..4).minOf { o -> (mid - 12 + o * 12 - sweet).let { if (it < 0) -1.7 * it else it } + 3 * maxOf(0.0, v.lo - 2 - (t - 12 + o * 12 + draft.low / 100.0)) + 3 * maxOf(0.0, t - 12 + o * 12 + draft.high / 100.0 - v.hi - 1.6) } + 2.4 * rng.nextDouble() }.minBy { it.second }.first
    }

    private fun level(style: StyleSpec, kind: Kind, theme: Char, x: Double, mx: Double, movements: Int, rng: Rng): Double {
        fun curve(t: Double): Double = when (style.curve) {
            EnergyCurve.STEADY -> 0.6
            EnergyCurve.GENTLE_ARCH -> 0.38 + 0.45 * sin(PI * (0.12 + 0.76 * t))
            EnergyCurve.SLOW_BUILD -> if (t > 0.95) 0.6 else 0.3 + 0.62 * t
            EnergyCurve.WAVES -> 0.58 + 0.28 * sin(2 * PI * (t * 1.8) - 0.6)
            EnergyCurve.DESCENDING -> 0.88 - 0.5 * t
            EnergyCurve.SPARSE_TO_FULL -> 0.25 + 0.7 * minOf(1.0, t * 1.5)
        }
        val c = if (movements == 1) curve(x) else 0.4 * curve(x) + 0.6 * curve(mx)
        val k = when (kind) { Kind.INTRO -> -0.15; Kind.SOLO -> 0.05; Kind.INTERLUDE -> -0.2; Kind.BREAK -> -0.25; Kind.ENDING -> -0.12; else -> if (theme == 'B' && style.form == FormId.VERSE_CHORUS) 0.12 else if (theme == 'B') -0.05 else 0.0 }
        return (c + k + (rng.nextDouble() - 0.5) * 0.08).coerceIn(0.05, 1.0)
    }

    /** Sections of one movement. They add up exactly to its bars. */
    private fun layout(plan: Plan, m: Mov, attempt: Int, movements: Int, rng: Rng): List<Draft> {
        val style = plan.style; val clock = plan.clock
        val sec = clock.unitQ * 60 / m.qpm
        val last = m.index == movements - 1
        val block = if (plan.blues) bluesUnits(clock) else clock.phraseUnits * 2
        val grain = if (plan.blues) block else clock.phraseUnits
        val n = m.bars / clock.unitBars; val odd = m.bars % clock.unitBars
        val out = ArrayList<Draft>()
        val hasBand = plan.band.pitched.size > 1 || plan.band.harmonist == plan.band.leader && plan.band.harmonist != null
        if (n < grain) { // an audition: the end of the tune, which is a tune in itself
            if (n == 0) return listOf(Draft("Ending", Kind.ENDING, 'A', Cut.NONE, 0, odd))
            return listOf(Draft("Theme", Kind.THEME, 'A', Cut.LAST, n, odd))
        }
        var spare = n % grain
        val patience = if (movements > 1) 16.0 else 7.6
        val room = minOf(4, maxOf(1, (patience / sec).toInt()))
        // An opening and a farewell are worth a phrase if the piece can afford one.
        if (hasBand && last && spare <= 1 && n >= grain * 3 && !plan.blues && rng.chance(0.75f)) spare += grain
        var intro = if (!hasBand && plan.band.pitched.isNotEmpty() && spare > 0) 0 else if (m.index > 0 && rng.chance(0.5f)) 0 else minOf(spare, room).let { if (it >= 3) (if (rng.chance(0.5f)) 2 else it) else it }
        while (movements == 1 && intro > 0 && intro * sec + odd * sec / clock.unitBars > 8.0) intro--
        var tag = minOf(spare - intro, if (last || movements > 1) minOf(4, clock.phraseUnits) else 0)
        
        val middle = spare - intro - tag
        var body = n - spare
        if (intro > 0) out.add(Draft("Intro", Kind.INTRO, 'A', Cut.NONE, intro, odd))
        else if (odd > 0) out.add(Draft("Intro", Kind.INTRO, 'A', Cut.NONE, 0, odd))
        val at = out.size
        val bridge = if (plan.blues) block else if (clock.phraseUnits * sec >= 11) grain else block

        val slots = m.character?.let { Movements.form(style, it, m.turn + attempt, rng) }
        if (slots != null) {
            var i = 0
            // Where units fly by, one statement is over before it has said anything.
            while (body > 0) {
                val s = slots(i++)
                val broad = s.broad || m.character == Character.CHORALE || m.character == Character.SOLILOQUY
                val size = minOf(body, if (s.kind == Kind.INTERLUDE) grain else block)
                out.add(Draft(s.label, if (s.kind == Kind.TAQSIM) Kind.THEME else s.kind, if (s.theme == 'T') 'A' else if (s.theme > 'D') 'A' + (s.theme - 'A') % 4 else s.theme, if (s.kind == Kind.INTERLUDE || s.kind == Kind.BREAK) Cut.NONE else if (size == block || broad) Cut.WHOLE else Cut.SECOND, size, 0, s.texture, broad)); body -= size
            }
        } else {
            val cycle = cycle(style, body / block, m.again + attempt, rng)
            var i = 0
            while (body > 0) {
                val (label, c, kind) = cycle(i++)
                if (body <= block) {
                    // Whatever the form, it ends with its first tune, or a song with its refrain.
                    val end = if (style.form == FormId.VERSE_CHORUS && out.any { it.theme == 'B' }) 'B' to "Chorus" else 'A' to (if (out.size > at) out[at].label else label)
                    out.add(Draft(end.second, Kind.THEME, end.first, if (body == block) Cut.WHOLE else Cut.SECOND, body)); body = 0
                } else {
                    val size = minOf(body - grain, if (kind == Kind.INTERLUDE || kind == Kind.BREAK) minOf(grain, bridge) else if (c == 'B' && style.form != FormId.VERSE_CHORUS && style.form != FormId.NIGUN_PARTS || c == 'C') bridge else block)
                    out.add(Draft(label, kind, c, if (kind == Kind.INTERLUDE || kind == Kind.BREAK) Cut.NONE else if (size == block) Cut.WHOLE else Cut.SECOND, size)); body -= size
                }
            }
        }
        // Told three times, a tune needs something else in between.
        val told = out.indices.filter { out[it].kind == Kind.THEME }
        if (movements == 1 && told.size >= 3 && !plan.blues && told.all { out[it].theme == 'A' }) { val k = told[told.size - 2]; out[k] = out[k].copy(label = if (style.form == FormId.STROPHIC_VARIATIONS || clock.metre == Metre.TRIPLE) "Trio" else "B", theme = 'B') }
        // Bass alone: a tune, then a chorus of walking.
        if (plan.lone && told.size >= 2) for (k in told.dropLast(1).filterIndexed { j, _ -> j % 2 == 1 }.ifEmpty { if (told.size == 2) listOf(told[1]) else emptyList() }) out[k] = out[k].copy(label = "Walk", kind = Kind.SOLO)
        // After the only statement, or before the last of several.
        if (middle > 0) out.add(if (out.size - at <= 1) out.size else out.size - 1, if (plan.blues && middle >= 4) Draft("Solo", Kind.SOLO, 'A', Cut.LAST, middle) else Draft("Interlude", Kind.INTERLUDE, 'A', Cut.NONE, middle))
        if (tag > 0) out.add(Draft(if (last) "Ending" else "Tag", Kind.ENDING, out.last().theme, Cut.LAST, tag))
        return out
    }

    /** The order of themes: label, theme, kind. Endless; a piece takes as much as fits. */
    private fun cycle(style: StyleSpec, blocks: Int, turn: Int, rng: Rng): (Int) -> Triple<String, Char, Kind> {
        fun t(c: Char, l: String = "$c") = Triple(l, c, Kind.THEME)
        fun solo(c: Char = 'A') = Triple("Solo", c, Kind.SOLO)
        val rest = Triple("Interlude", 'A', Kind.INTERLUDE); val stop = Triple("Break", 'A', Kind.BREAK)
        val form = if (turn == 0) style.form else listOf(FormId.RONDO, FormId.SONG_AABA, FormId.VERSE_CHORUS, FormId.TERNARY, FormId.STROPHIC_VARIATIONS).filter { it != style.form }.let { it[(turn - 1) % it.size] }
        val a = when (form) {
            FormId.SONG_AABA -> if (blocks <= 3) rng.pick(listOf(listOf(t('A'), t('B', "Bridge")), listOf(t('A'), t('A'), t('B', "Bridge")), listOf(t('A'), t('B', "Bridge"), t('A'), solo()), listOf(t('A'), solo(), t('B', "Bridge")))) else listOf(t('A'), t('A'), t('B', "Bridge"), t('A'), solo(), t('B', "Bridge"), t('A'), rest, t('C'), t('A'), solo())
            FormId.VERSE_CHORUS -> if (blocks <= 5) rng.pick(listOf(listOf(t('A', "Verse"), t('B', "Chorus")), listOf(t('A', "Verse"), t('A', "Verse"), t('B', "Chorus")), listOf(t('A', "Verse"), t('B', "Chorus"), t('C', "Bridge"), t('B', "Chorus")), listOf(t('A', "Verse"), t('B', "Chorus"), solo(), t('B', "Chorus")))) else listOf(t('A', "Verse"), t('B', "Chorus"), t('A', "Verse"), t('B', "Chorus"), t('C', "Bridge"), t('B', "Chorus"), rest, solo(), t('B', "Chorus"))
            FormId.STROPHIC_VARIATIONS -> if (rng.chance(0.5f)) listOf(t('A', "Theme"), t('A', "Variation"), solo(), t('B'), t('A', "Variation"), rest) else listOf(t('A', "Theme"), t('B'), t('A', "Variation"), solo(), t('A', "Variation"), rest)
            FormId.TERNARY -> if (blocks <= 4) rng.pick(listOf(listOf(t('A'), t('B'), t('A')), listOf(t('A'), t('A'), t('B')), listOf(t('A'), t('B'), t('B')))) else listOf(t('A'), t('A'), t('B'), t('C'), rest, t('A'), solo())
            FormId.RONDO -> if (blocks <= 4) rng.pick(listOf(listOf(t('A'), t('B')), listOf(t('A'), t('A'), t('B')), listOf(t('A'), t('B'), t('A'), t('C')))) else if (rng.chance(0.5f)) listOf(t('A'), t('B'), t('A'), t('C'), t('A'), solo(), rest) else listOf(t('A'), t('A'), t('B'), t('A'), t('C'), t('A'), solo())
            FormId.THROUGH_COMPOSED -> listOf(t('A'), t('B'), t('C'), t('A'), t('D'), rest)
            FormId.JAZZ_HEAD_SOLOS -> if (style.harmony == HarmonyId.BLUES_12) listOf(t('A', "Head"), t('A', "Head"), solo(), solo(), solo()) else if (blocks <= 4) rng.pick(listOf(listOf(t('A', "Head"), solo()), listOf(t('A', "Head"), t('B', "Bridge"), solo()), listOf(t('A', "Head"), solo(), solo()))) else listOf(t('A', "Head"), t('A', "Head"), t('B', "Bridge"), t('A', "Head"), solo(), solo(), solo('B'), solo())
            FormId.GROOVE_LAYERS -> rng.pick(listOf(listOf(t('A'), t('A'), t('B'), stop, t('A'), solo()), listOf(t('A'), t('B'), stop, t('A'), t('A'), t('C')), listOf(t('A'), stop, t('A'), t('B'), solo(), t('A'))))
            FormId.AMBIENT_ARC -> listOf(t('A'), t('B'), rest.copy(first = "Drift"), t('A'), t('C'), rest.copy(first = "Drift"))
            FormId.NIGUN_PARTS -> if (blocks <= 3) listOf(t('A'), t('B')) else listOf(t('A'), t('A'), t('B'), t('B'), t('D'), t('B'))
            FormId.TAQSIM_THEN_TUNE -> listOf(t('A'), t('B'), t('A'), solo())
        }
        return { i -> a[i % a.size] }
    }

    private fun whoSings(plan: Plan, m: Mov, d: Draft, occ: Int, rng: Rng): Role? {
        val b = plan.band; val lead = b.leader ?: return null
        if (lead == Role.BASS) return null
        // One player alone is always playing the tune or something like it.
        val alone = b.harmonist == null || b.pitched.size == 1 && b.harmonist != lead
        if ((d.cut == Cut.NONE) && !alone) return null
        val other = b.second
        if (d.texture == Texture.HANDED) return other ?: lead
        if (other == null || d.kind == Kind.INTRO) return lead
        if (d.kind == Kind.ENDING) return lead
        if (d.kind == Kind.SOLO) return if (rng.chance(if (occ % 2 == 1) 0.6f else 0.25f)) other else lead
        val same = b.has(Role.COUNTER) && other == Role.COUNTER
        if (d.theme == 'B' && rng.chance(if (same) 0.45f else 0.2f)) return other
        if (d.theme == 'A' && occ in 1..4 && rng.chance(if (same) 0.3f else 0.12f)) return other
        return lead
    }

    /** Who is on stage. Fuller towards the summit, thinner in intros and rests, and never the same twice for long. */
    private fun who(plan: Plan, d: Draft, level: Double, m: Mov, rng: Rng, final: Boolean, prior: Set<Role>, tune: Role?): Set<Role> {
        val style = plan.style; val have = style.instruments.keys
        var set: Set<Role>
        val dance = plan.clock.groove.feel == Feel.DANCE || plan.clock.groove.feel == Feel.TIGHT || style.form == FormId.GROOVE_LAYERS
        val harmony = plan.band.harmonist
        if (have.size <= 2) set = have.toSet()
        else {
            val order = ArrayList<Role>()
            fun put(r: Role) { if (r in have && r !in order) order.add(r) }
            harmony?.let(::put)
            if (dance) { put(Role.DRUMS); put(Role.BASS) } else { put(Role.BASS); put(Role.DRUMS) }
            for (r in listOf(Role.COUNTER, Role.PAD, Role.PERC, Role.ARP, Role.CHORDS).sortedBy { rng.nextDouble() * 0.6 + (if (it == Role.CHORDS) -1 else if (it == Role.COUNTER) 0 else if (it == Role.PAD) 0 else 0) }) put(r)
            val others = order.size
            val count = when (d.kind) {
                Kind.INTRO -> 1 + (level * others * 0.9).toInt()
                Kind.BREAK, Kind.INTERLUDE -> 2 + (level * others * 0.6).toInt()
                else -> maxOf(2, Math.ceil(others * (0.42 + 0.75 * level)).toInt())
            }.coerceAtMost(others)
            set = order.take(count).toSet()
            if (d.kind != Kind.INTRO && d.kind != Kind.INTERLUDE && d.kind != Kind.BREAK && m.index == 0 && d.theme == 'A' && m.character == null) set = set + setOfNotNull(Role.DRUMS.takeIf { it in have && style.energy > 0.3f })
            if (tune != Role.LEAD && Role.LEAD in have && d.cut != Cut.NONE && d.texture != Texture.HANDED && rng.chance(0.6f)) set = set + Role.LEAD
            if (d.kind == Kind.BREAK && Role.DRUMS in have && rng.chance(0.5f)) set = set - Role.DRUMS
            if (m.omit != null && !final) set = set - m.omit
            if (set == prior && set.size > 2 && d.kind == Kind.THEME && m.character != null) set = set - (set.filter { it != harmony && it != tune && it != Role.BASS }.let { if (it.isEmpty()) Role.LEAD else rng.pick(it) })
        }
        if (m.character != null) {
            set = if (m.character == Character.SOLILOQUY) (if (d.texture == Texture.ALONE && plan.band.leader?.let { !plan.band.of(it).decays || plan.band.of(it).complete } == true) emptySet() else setOfNotNull(listOf(Role.PAD, Role.CHORDS, Role.ARP).firstOrNull { it in have } ?: Role.BASS.takeIf { it in have }))
            else if (m.character == Character.SUMMIT) (if (d.texture == Texture.HANDED) have - Role.LEAD else have.toSet())
            else when (d.texture) {
                Texture.ALONE -> emptySet()
                Texture.DUET -> setOfNotNull(harmony ?: Role.BASS.takeIf { it in have } ?: Role.COUNTER.takeIf { it in have })
                Texture.CHORALE -> set - Role.DRUMS - Role.PERC - Role.ARP + setOfNotNull(harmony)
                Texture.HANDED -> set - Role.LEAD
                else -> set + setOfNotNull(harmony)
            }
        }
        if (set.none { it != Role.DRUMS && it != Role.PERC } && tune == null) set = set + setOfNotNull(harmony ?: plan.band.leader)
        if (set.isEmpty() && tune == null) set = have.toSet()
        return set
    }

    /** In the first statement the band gathers phrase by phrase, and everyone the listener chose has been heard within the first three quarters of a minute. */
    private fun entrances(plan: Plan, out: List<Sec>) {
        val have = plan.style.instruments.keys
        val early = out.filter { it.startFrame < 30L * SAMPLE_RATE && !it.final || it.index == 0 }
        val missing = have.filter { r -> early.none { r in it.roles } }
        for (s in early) {
            val full = s.kind == Kind.THEME || s.final
            if (!full && s !== early.last()) continue
            val join = missing.filter { it !in s.roles }
            val late = HashMap<Role, Int>()
            val half = if (s.units >= plan.clock.phraseUnits * 2) minOf(s.units / 2, (14 / (plan.clock.unitQ * 60 / s.qpm)).toInt().coerceAtLeast(1)) else if (s.units > 2) s.units / 2 else 0
            for (r in s.roles + join) if (r != s.tune && r != plan.band.harmonist && r != Role.BASS && (r in join || r == Role.PAD || r == Role.COUNTER || r == Role.PERC) && s.index <= 1 && half > 0) late[r] = half
            if (join.isNotEmpty()) out[s.index].let { o -> (out as ArrayList<Sec>)[s.index] = copy(o, o.roles + join) }
            out[s.index].enters = late
            if (s.index > 0) out[s.index - 1].next = out[s.index]
            break
        }
    }

    private fun copy(s: Sec, roles: Set<Role>) = Sec(s.index, s.movement, s.label, s.kind, s.theme, s.owner, s.cut, s.units, s.extraBars, s.occurrence, s.tonic, s.level, roles, s.tune, s.manner, s.texture, s.seed, s.lastOfMovement, s.final).also {
        it.qpm = s.qpm; it.startFrame = s.startFrame; it.endFrame = s.endFrame; it.closeFrame = s.closeFrame; it.ritard = s.ritard; it.energy = s.energy; it.character = s.character; it.next = s.next
    }
}
