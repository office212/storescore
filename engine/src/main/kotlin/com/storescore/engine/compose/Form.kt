package com.storescore.engine.compose

import com.storescore.engine.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class Kind { INTRO, THEME, SOLO, INTERLUDE, BREAK, TAQSIM, ENDING }

/** Everything section [index] needs to be written without looking at any other section. */
internal class SectionPlan(
    val index: Int, val movement: Int, val label: String, val kind: Kind,
    /** Letter of the thematic material, and the movement that owns it (a finale recalls the first movement's theme). */
    val theme: Char, val themeMovement: Int, val occurrence: Int,
    val phrases: Int, val phraseBars: Int, val extraBars: Int,
    val scale: ScaleId, val tonic: Double,
    val level: Double, val roles: Set<Role>, val tune: Role?, val counter: CounterMode,
    /** 0 low jins, 1 around the ghammaz, 2 upper register, 3 descending home. */
    val stage: Int,
    val seed: Long, val themeSeed: Long,
    val lastOfMovement: Boolean, val final: Boolean, val fillAtEnd: Boolean,
) {
    var qpm = 0.0
    var startFrame = 0L
    var endFrame = 0L
    var energy = 0f
    /** Key of the following section, for pivots; null when nothing changes. */
    var nextTonic: Double? = null
    var nextScale: ScaleId? = null
    /** Start frame of the closing chord; only for the final section. */
    var closeFrame = -1L
    var ritard = 0.0
    /** The opening of a shorter piece: nobody should wait for the tune, so its first motif enters part way through. */
    var hint = false
    /** Long pieces only: what the movement is and how this section of it is played. */
    var character: Character? = null
    var texture = Texture.OWN
    /** The tune at half speed. */
    var broad = false
    /** Tempo at which the theme was first heard, so its rhythm is the same rhythm when it returns. */
    var themeQpm = 0.0
    val still get() = character == Character.SOLILOQUY
    val summit get() = character == Character.SUMMIT
    val bars get() = phrases * phraseBars + extraBars
}

internal enum class CounterMode { NONE, ANSWERS, LONG_TONES, PARALLEL, HETEROPHONY, ECHO }

internal class Outline(
    val style: StyleSpec, val groove: Groove, val world: HarmonicWorld, val sections: List<SectionPlan>, val totalFrames: Long, val seed: Long, val tailSec: Double,
) {
    val brief get() = totalFrames < Form.SHORT * SAMPLE_RATE.toLong()
}

internal object Form {
    private class Draft(val label: String, val kind: Kind, val theme: Char, val phrases: Int, val extra: Int = 0, val texture: Texture = Texture.OWN, val broad: Boolean = false)
    private class MovementPlan(val index: Int, val tonic: Double, val scale: ScaleId, val qpm: Double, val phrases: Int, val extra: Int, val omit: Role?, /** Lifts or thins the whole movement: a long piece has a quiet centre and a summit. */ val weight: Double, val character: Character? = null, val turn: Int = 0, /** How often this character has been heard before. */ val again: Int = 0)

    fun plan(style: StyleSpec, seed: Long, durationSec: Int): Outline {
        val rng = Rng(Rng.derive(seed, "form"))
        val groove = Grooves.of(style.rhythm)
        val world = harmonicWorld(style.harmony, style.scale)
        val total = durationSec.toLong() * SAMPLE_RATE

        val lo = min(style.bpmLow, style.bpmHigh).toDouble(); val hi = maxOf(style.bpmLow, style.bpmHigh).toDouble()
        val base = (lo + (hi - lo) * (0.2 + 0.6 * rng.nextDouble()))
        fun barSec(qpm: Double) = groove.barQ * 60 / qpm
        val b0 = barSec(base)
        var phraseBars = if (b0 < 1.35) 8 else if (b0 < 3.7) 4 else 2
        // Twelve-bar blues only exists in four-bar phrases.
        if (style.harmony == HarmonyId.BLUES_12) phraseBars = 4

        val tailMin = 3.4 + 0.8 * style.space; val tailMax = tailMin + 2.2
        val movements = planMovements(style, rng, groove, world, durationSec - tailMin, durationSec >= SHORT, base, lo, hi, phraseBars)

        val drafts = ArrayList<Pair<MovementPlan, Draft>>()
        var before: List<String> = emptyList()
        val seen = HashSet<List<String>>()
        for (m in movements) {
            fun draft(attempt: Long) = draftMovement(style, m, m.index == movements.size - 1, phraseBars, barSec(m.qpm), durationSec < SHORT, attempt.toInt(), Rng(if (attempt == 0L) Rng.derive(seed, 11, m.index.toLong()) else Rng.derive(seed, 11, m.index.toLong(), attempt)))
            var d = draft(0)
            // Every movement looks for a plan of its own; when the forms run out in a very long piece, at least the neighbours differ.
            if (m.character != null && !Movements.differs(d.map { it.label }, before) || Movements.plan(d.map { it.label }) in seen) {
                val others = (1L..6L).map(::draft).filter { Movements.differs(it.map { x -> x.label }, before) }
                d = others.firstOrNull { Movements.plan(it.map { x -> x.label }) !in seen } ?: others.firstOrNull() ?: d
            }
            before = d.map { it.label }; if (m.character != null) seen += Movements.plan(d.map { it.label })
            for (x in d) drafts.add(m to x)
        }

        // Exact length: whole bars first, then the ring-out absorbs what it can, then an inaudible tempo correction.
        val ritard = if (noRitard(style)) 0.0 else min(groove.barQ, 4.0) * 0.22
        val lastQpm = drafts.last().first.qpm
        // Movements breathe out before the next one starts; dance floors do not.
        val breath = ritard * 0.5
        var music = drafts.sumOf { (m, d) -> (d.phrases * phraseBars + d.extra) * barSec(m.qpm) } + ritard * 60 / lastQpm + movements.dropLast(1).sumOf { breath * 60 / it.qpm }
        val tail = (durationSec - music).coerceIn(tailMin, tailMax)
        val stretch = (durationSec - tail) / music
        music *= stretch

        val out = ArrayList<SectionPlan>()
        val counts = HashMap<String, Int>()
        var t = 0.0
        val firstOfMovement = HashMap<Int, Int>()
        val movementSize = drafts.groupingBy { it.first.index }.eachCount()
        var previousRoles: Set<Role> = emptySet()
        // A wedding band goes up a tone for the last round.
        val liftAt = if (isSimcha(style) && !style.scale.hasQuarterTones) drafts.indices.firstOrNull { it >= drafts.size * 0.6 && it >= 3 && drafts[it].first.index == movements.size - 1 && drafts[it].second.kind == Kind.THEME && drafts[it].second.theme == 'A' && it <= drafts.size - 2 } ?: (if (drafts.size >= 5) drafts.size - 2 else Int.MAX_VALUE) else Int.MAX_VALUE
        val lift = if (rng.chance(0.7f)) 2.0 else 1.0
        for ((i, pair) in drafts.withIndex()) {
            val (m, d) = pair
            firstOfMovement.getOrPut(m.index) { i }
            val posInMovement = i - firstOfMovement.getValue(m.index)
            val size = movementSize.getValue(m.index)
            // The first theme comes home in the last movement, and is met once on the way in another key, so an hour stays one piece.
            val recall = if (m.character != null) d.theme == 'A' && m.scale == movements[0].scale && (m.character == Character.CODA || m.character == Character.SUMMIT) else m.index > 0 && (m.index == movements.size - 1 || movements.size >= 5 && m.index == movements.size / 2) && d.theme == 'A' && m.scale == movements[0].scale
            val owner = if (recall) 0 else m.index
            val occKey = "${m.index}${d.theme}"
            val occ = counts.getOrDefault(occKey, 0) + (if (recall) 5 else 0)
            // The intro only hints at the theme; the first full section is its first statement.
            if (d.kind == Kind.THEME || d.kind == Kind.SOLO || d.kind == Kind.ENDING) counts[occKey] = counts.getOrDefault(occKey, 0) + 1
            val sr = Rng(Rng.derive(seed, 21, i.toLong()))
            val x = i / maxOf(1.0, drafts.size - 1.0)
            val mx = posInMovement / maxOf(1.0, size - 1.0)
            val level = if (m.character == null) (level(style, d.kind, x, mx, movements.size, sr) + m.weight).coerceIn(0.05, 1.0)
            else (m.character.level + 0.25 * (level(style, d.kind, x, mx, movements.size, sr) - 0.55) + (if (m.character == Character.SUMMIT) 0.1 else 0.16) * (sin(PI * mx) - 0.6)).coerceIn(0.05, 1.0)
            var (scale, tonic) = m.scale to m.tonic
            // Contrasting sections visit a related key or jins; everything else stays home.
            if ((d.theme == 'B' || d.theme == 'C') && d.kind == Kind.THEME && d.phrases >= 2) {
                val kr = Rng(Rng.derive(seed, 23, m.index.toLong(), d.theme.code.toLong()))
                if (world == HarmonicWorld.MONODIC && style.harmony != HarmonyId.MODAL_DRONE && kr.chance(0.75f)) {
                    val mv = kr.pick(Maqam.moves(m.scale)); scale = mv.to; tonic = m.tonic + mv.shift / 100.0
                } else if (world == HarmonicWorld.TRIADIC && !Progressions.family(style.harmony).loops && d.theme == 'C' && kr.chance(0.6f)) {
                    val mv = Maqam.moves(m.scale).firstOrNull { it.shift != 0 && !it.to.hasQuarterTones }
                    if (mv != null) { scale = mv.to; tonic = m.tonic + mv.shift / 100.0 }
                }
                if (tonic - m.tonic > 6.5) tonic -= 12
            }
            if (i >= liftAt) tonic += lift
            val lastOfMovement = posInMovement == size - 1
            val final = i == drafts.size - 1
            var roles = Orchestration.roles(style, d.kind, level, m.omit, sr, previousRoles, final)
            var tune = Orchestration.tune(style, d.kind, roles, occ, sr)
            if (m.character != null) {
                roles = Movements.roles(style, d.texture, m.character, roles)
                if (d.texture == Texture.HANDED) Movements.second(style)?.let { tune = it }
                if (tune == null && roles.none { it != Role.DRUMS && it != Role.PERC }) tune = Orchestration.tune(style, Kind.THEME, roles, 0, sr)
                // A leader who only accompanies does not exist; whoever has the tune is in the section.
                if (tune != null) roles = roles + tune
            }
            val hint = i == 0 && tune == null && durationSec < SHORT
            if (hint) tune = Role.LEAD.takeIf { it in style.instruments } ?: Role.COUNTER.takeIf { it in style.instruments }
            if (tune != null) roles = roles + tune
            previousRoles = roles
            val stage = if (d.kind == Kind.TAQSIM || world == HarmonicWorld.MONODIC || style.melody == MelodyId.NIGUN) when {
                final || (lastOfMovement && size > 3) -> 3
                d.theme == 'A' -> if (occ % 3 == 2) 1 else 0
                d.theme == 'B' -> if (occ % 2 == 0) 1 else 2
                else -> 2
            } else if (d.theme == 'B' || d.theme == 'C') 1 else 0
            val s = SectionPlan(
                i, m.index, d.label, d.kind, d.theme, owner, occ, d.phrases, phraseBars, d.extra, scale, tonic, level, roles, tune,
                Orchestration.counter(style, world, roles, tune, sr), stage, Rng.derive(seed, 31, i.toLong()), Rng.derive(seed, 37, owner.toLong(), d.theme.code.toLong()),
                lastOfMovement && !final, final, sr.chance((0.35 + 0.6 * level).toFloat()) || lastOfMovement || isSimcha(style),
            )
            s.hint = hint && tune != null
            s.qpm = m.qpm / stretch
            s.character = m.character; s.texture = if (d.texture == Texture.ARPEGGIO && style.instruments.size >= 5) Texture.OWN else d.texture; s.broad = d.broad && recall
            s.themeQpm = movements[owner].qpm / stretch
            s.energy = (style.energy * 0.6f + 0.4f * level.toFloat()).coerceIn(0f, 1f)
            s.startFrame = (t * SAMPLE_RATE).toLong()
            t += s.bars * groove.barQ * 60 / s.qpm
            if (final) { s.ritard = ritard; t += ritard * 60 / s.qpm; s.closeFrame = min((t * SAMPLE_RATE).toLong(), total - SAMPLE_RATE * 2L) }
            else if (lastOfMovement) { s.ritard = breath; t += breath * 60 / s.qpm }
            s.endFrame = if (final) total else (t * SAMPLE_RATE).toLong()
            out.add(s)
        }
        for (i in 0 until out.size - 1) if (abs(out[i + 1].tonic - out[i].tonic) > 0.01 || out[i + 1].scale != out[i].scale) { out[i].nextTonic = out[i + 1].tonic; out[i].nextScale = out[i + 1].scale }
        return Outline(style, groove, world, out, total, seed, tail)
    }

    /** Pieces under ten minutes show their tune at once; longer ones may take their time. */
    const val SHORT = 600

    private fun noRitard(s: StyleSpec) = s.rhythm in setOf(RhythmId.HOUSE, RhythmId.DEEP_HOUSE, RhythmId.DISCO, RhythmId.SYNTHWAVE, RhythmId.FUNK, RhythmId.LOFI_SWUNG, RhythmId.HIPHOP_CHILL, RhythmId.TRIPHOP, RhythmId.BREAKBEAT_SOFT, RhythmId.REGGAE_ONE_DROP, RhythmId.SKA)

    private fun planMovements(style: StyleSpec, rng: Rng, groove: Groove, world: HarmonicWorld, music: Double, long: Boolean, base: Double, lo: Double, hi: Double, phraseBars: Int): List<MovementPlan> {
        val cast = if (!long) null else Movements.cast(style, Rng(rng.nextLong()), music)
        val n = cast?.size ?: if (music < 400) 1 else (music / 285).roundToInt().coerceAtLeast(2)
        val turns = if (cast == null) IntArray(0) else IntArray(Character.entries.size) { rng.nextInt(6) }
        val weights = DoubleArray(n) { 0.78 + 0.5 * rng.nextDouble() }
        val sum = weights.sum()
        val lead = Ranges.forRole(style, if (Role.LEAD in style.instruments) Role.LEAD else style.instruments.keys.firstOrNull { it != Role.DRUMS && it != Role.PERC } ?: Role.LEAD)
        val traditional = Maqam.homeTonic(style.scale, style.tonics, rng)
        // Without a preference, take a key whose tonic sits in the lower third of the lead's range.
        val homePc = traditional ?: ((lead.lo + 2 + rng.nextInt(7)) % 12)
        var home = 48 + homePc
        if (home > 55.6) home -= 12
        val omitPool = listOf(Role.PAD, Role.PERC, Role.COUNTER, Role.DRUMS, Role.ARP, Role.BASS).filter { it in style.instruments && style.instruments.size >= 4 }
        val out = ArrayList<MovementPlan>()
        var key = 0
        var used = 0.0
        var lastOmit: Role? = null
        for (i in 0 until n) {
            var scale = style.scale
            var shift = 0
            if (i > 0 && i < n - 1) {
                val moves = Maqam.moves(style.scale)
                if (rng.chance(if (world == HarmonicWorld.MONODIC) 0.35f else 0.28f)) {
                    // A movement in a sister mode on the same or a near tonic.
                    val mv = rng.pick(moves)
                    if (harmonicWorld(style.harmony, mv.to) == world) { scale = mv.to; shift = mv.shift }
                    key = 0
                } else {
                    val options = if (world == HarmonicWorld.MONODIC) intArrayOf(0, 0, -5, 5, 2) else intArrayOf(5, -5, 2, -2, 3, -3, 7, 0)
                    key = (key + options[rng.nextInt(options.size)]).let { if (it > 5) it - 12 else if (it < -6) it + 12 else it }
                    if (style.tonics.size > 1 && scale == style.scale && !scale.hasQuarterTones) key = ((style.tonics[rng.nextInt(style.tonics.size)] - homePc).toInt()).let { if (it > 6) it - 12 else if (it < -6) it + 12 else it }
                }
            } else key = 0
            var tonic = home + key + shift / 100.0
            while (tonic > 56.1) tonic -= 12
            while (tonic < 43.9) tonic += 12
            val summit = if (n >= 3) ((n - 1) * 0.72).roundToInt() else -1
            val weight = if (i == summit) 0.25 else if (n >= 4 && i == summit - 1) -0.3 else 0.0
            val ratio = if (weight < 0) 0.92 else if (weight > 0) 1.06 else if (i == 0 || i == n - 1) 1.0 else doubleArrayOf(1.0, 0.94, 1.05, 0.9, 1.08, 0.97)[rng.nextInt(6)]
            val character = cast?.get(i)?.character
            val qpm = if (character != null) lo + (hi - lo) * (0.08 + 0.84 * (character.tempo + (rng.nextDouble() - 0.5) * 0.12).coerceIn(0.0, 1.0)) else (base * ratio).coerceIn(lo + (hi - lo) * 0.05, hi - (hi - lo) * 0.05)
            val barSec = groove.barQ * 60 / qpm
            val share = if (i == n - 1) music - used else cast?.get(i)?.seconds ?: (music * weights[i] / sum)
            // The final movement takes whatever is left, rounded down: the ring-out and the tempo correction cover less than one bar.
            val bars = maxOf(phraseBars, if (i == n - 1) (share / barSec).toInt() else (share / barSec).roundToInt() / phraseBars * phraseBars)
            used += bars * barSec
            val omit = if (n == 1 || i == 0) null else (omitPool.filter { it != lastOmit }).let { if (it.isEmpty() || rng.chance(0.15f)) null else rng.pick(it) }
            lastOmit = omit
            out.add(MovementPlan(i, tonic, scale, qpm, bars / phraseBars, bars % phraseBars, if (weight > 0 || character == Character.SUMMIT) null else omit, weight, character, if (character == null) 0 else turns[character.ordinal] + cast.take(i).count { it.character == character }, cast?.take(i)?.count { it.character == character } ?: 0))
        }
        return out
    }

    /** Lays a movement's phrases out in the style's own form. The phrases always add up exactly. */
    private fun draftMovement(style: StyleSpec, m: MovementPlan, lastMovement: Boolean, phraseBars: Int, barSec: Double, short: Boolean, attempt: Int, rng: Rng): List<Draft> {
        val n = m.phrases
        val blues = style.harmony == HarmonyId.BLUES_12
        val out = ArrayList<Draft>()
        val hasHarmony = style.instruments.keys.any { it == Role.CHORDS || it == Role.ARP || it == Role.PAD || it == Role.BASS || it == Role.DRUMS || it == Role.PERC }
        val slots = m.character?.let { Movements.form(style, it, m.turn + attempt, rng) }
        // A layered groove already begins with its own bare layer.
        val intro = if (n >= 5 && hasHarmony && style.form != FormId.GROOVE_LAYERS && slots == null && (m.index == 0 || m.character == null || rng.chance(0.4f))) (if (n >= 26 && rng.chance(0.3f) && (m.character == null || phraseBars * barSec < 9)) 2 else 1) else 0
        val ending = if (lastMovement) (if (n >= 3) 1 else 0) else 0
        var body = n - intro - ending
        // The odd bars that make the length exact may stretch the opening a little; more than that and nobody hears a tune for too long.
        val opening = if (short) 0 else min(m.extra, (3.5 / barSec).toInt())
        val spare = m.extra - opening
        if (intro > 0) out.add(Draft("Intro", Kind.INTRO, 'A', intro, opening))
        var extra = if (intro > 0) 0 else opening
        if (body <= 0) { out.add(Draft("Ending", Kind.ENDING, 'A', n - intro, extra + spare)); return out }

        val unit = if (blues) 3 else 2
        fun add(label: String, kind: Kind, theme: Char, size: Int) { out.add(Draft(label, kind, theme, size, extra)); extra = 0; body -= size }
        fun size(): Int = if (body <= unit) body else if (body - unit == 1) unit + 1 else unit
        val roomy = body > 16

        if (slots != null) {
            // Where phrases fly by, a section of two would be over before it has said anything.
            val block = if (unit * phraseBars * barSec < 17 && m.character != Character.DIALOGUE) unit * 2 else unit
            var i = 0
            while (body > 0) {
                val s = slots(i++)
                val size = if (body <= block + 1) body else block
                out.add(Draft(s.label, s.kind, s.theme, size, extra, s.texture, s.broad)); extra = 0; body -= size
            }
        } else when (if (m.again == 0) style.form else listOf(FormId.RONDO, FormId.SONG_AABA, FormId.VERSE_CHORUS, FormId.TERNARY).filter { it != style.form }.let { it[(m.again + attempt) % it.size] }) {
            FormId.SONG_AABA -> {
                val cycle = listOf('A', 'A', 'B', 'A')
                var i = 0; var round = 0
                while (body > 0) {
                    val c = cycle[i % 4]
                    if (roomy && i > 0 && i % 4 == 0 && round % 2 == 1 && body > 4) add("Interlude", Kind.INTERLUDE, 'A', size())
                    if (body <= 0) break
                    if (round % 3 == 1 && c == 'A' && i % 4 == 0) add("Solo", Kind.SOLO, 'A', size()) else add(if (c == 'B') "Bridge" else "A", Kind.THEME, c, size())
                    i++; if (i % 4 == 0) round++
                }
            }
            FormId.VERSE_CHORUS -> {
                val cycle = listOf('A', 'B', 'A', 'B', 'C', 'B')
                var i = 0
                while (body > 0) {
                    val c = cycle[i % 6]
                    if (roomy && i > 0 && i % 6 == 0 && body > 4) add("Interlude", Kind.INTERLUDE, 'A', size())
                    if (body <= 0) break
                    add(when (c) { 'A' -> "Verse"; 'B' -> "Chorus"; else -> "Bridge" }, Kind.THEME, c, size()); i++
                }
            }
            FormId.STROPHIC_VARIATIONS -> {
                // Where the solo and the breathing space fall differs from movement to movement.
                val turn = rng.nextInt(3)
                var i = 0
                while (body > 0) {
                    if (i > 1 && (i + turn) % 5 == 4 && body > 3) add("Interlude", Kind.INTERLUDE, 'B', size())
                    else add(if (i == 0) "Theme" else "Variation", if (i > 0 && (i + turn) % 5 == 3) Kind.SOLO else Kind.THEME, 'A', size())
                    i++
                }
            }
            FormId.TERNARY -> {
                val whole = body
                while (body > 0) {
                    val x = 1.0 - body / whole.toDouble()
                    when {
                        x < 0.36 -> { add("A", Kind.THEME, if (out.count { it.kind == Kind.THEME } % 3 == 2) 'D' else 'A', size()) }
                        x < 0.62 -> add("B", Kind.THEME, if (x > 0.5 && roomy) 'C' else 'B', size())
                        x < 0.68 && roomy -> add("Interlude", Kind.INTERLUDE, 'A', size())
                        else -> add("A", Kind.THEME, 'A', size())
                    }
                }
            }
            FormId.RONDO -> {
                var i = 0
                while (body > 0) {
                    if (i % 2 == 0) add("A", Kind.THEME, 'A', size()) else { val c = 'B' + (i / 2) % 4; add("$c", if (c == 'D') Kind.SOLO else Kind.THEME, c, size()) }
                    i++
                }
            }
            FormId.THROUGH_COMPOSED -> {
                var i = 0
                while (body > 0) {
                    val c = 'A' + minOf(i, 20)
                    if (i % 4 == 3 && body > 3) add("Interlude", Kind.INTERLUDE, c, size()) else add("$c", Kind.THEME, c, size())
                    i++
                }
            }
            FormId.JAZZ_HEAD_SOLOS -> {
                val head = if (blues) listOf('A', 'A') else listOf('A', 'A', 'B', 'A')
                val whole = body
                val headSize = head.size * unit
                val twoHeads = whole >= headSize * 2 + unit
                var i = 0
                while (body > 0) {
                    val done = whole - body
                    val c = head[i % head.size]
                    val out1 = twoHeads && body <= headSize + 1
                    when {
                        done < headSize || !twoHeads || out1 -> add(if (c == 'B') "Bridge" else "Head", Kind.THEME, c, size())
                        roomy && i % 7 == 6 -> add("Break", Kind.BREAK, c, size())
                        else -> add("Solo", Kind.SOLO, c, size())
                    }
                    i++
                }
            }
            FormId.NIGUN_PARTS -> {
                val cycle = listOf('A', 'A', 'B', 'B', 'C', 'B')
                var i = 0
                while (body > 0) {
                    if (roomy && i % 7 == 6 && body > 3) add("Interlude", Kind.INTERLUDE, 'A', size())
                    val c = cycle[i % 6]
                    if (body > 0) add("$c", Kind.THEME, c, size()); i++
                }
            }
            FormId.TAQSIM_THEN_TUNE -> {
                if (body >= 3) add("Taqsim", Kind.TAQSIM, 'T', if (body > 12) 2 else 1)
                var i = 0
                val cycle = listOf('A', 'A', 'B', 'A', 'C', 'A')
                while (body > 0) {
                    if (roomy && i % 6 == 5 && body > 4) add("Taqsim", Kind.TAQSIM, 'T', 2)
                    val c = cycle[i % 6]
                    if (body > 0) add("$c", Kind.THEME, c, size()); i++
                }
            }
            FormId.GROOVE_LAYERS -> {
                var i = 0
                while (body > 0) {
                    when (i % 6) {
                        0 -> add("Groove", Kind.INTERLUDE, 'A', if (i == 0) 1 else size())
                        1, 2 -> add("A", Kind.THEME, 'A', size())
                        3 -> add("B", Kind.THEME, 'B', size())
                        4 -> add("Break", Kind.BREAK, 'B', size())
                        else -> add("A", Kind.THEME, 'A', size())
                    }
                    i++
                }
            }
            FormId.AMBIENT_ARC -> {
                var i = 0
                while (body > 0) {
                    val c = 'A' + (i / 2) % 5
                    if (i % 3 == 2) add("Drift", Kind.INTERLUDE, c, size()) else add("$c", Kind.THEME, c, size())
                    i++
                }
            }
        }
        if (ending > 0) out.add(Draft("Ending", Kind.ENDING, 'A', ending, extra))
        else if (lastMovement) { val last = out.removeAt(out.size - 1); out.add(Draft("Ending", Kind.ENDING, last.theme, last.phrases, last.extra)) }
        if (spare > 0) {
            // The rest becomes a breathing space before a later section: an interlude if there is one, else the last.
            val at = out.indices.lastOrNull { it > 0 && (out[it].kind == Kind.INTERLUDE || out[it].kind == Kind.BREAK) } ?: (out.size - 1)
            val d = out[at]; out[at] = Draft(d.label, d.kind, d.theme, d.phrases, d.extra + spare, d.texture, d.broad)
        }
        return out
    }

    /** 0..1 fullness at a point of the piece, from the style's curve, the shape of the movement and the job of the section. */
    private fun level(style: StyleSpec, kind: Kind, x: Double, mx: Double, movements: Int, rng: Rng): Double {
        fun curve(t: Double): Double = when (style.curve) {
            EnergyCurve.STEADY -> 0.62
            EnergyCurve.GENTLE_ARCH -> 0.25 + 0.65 * sin(PI * t)
            EnergyCurve.SLOW_BUILD -> if (t > 0.95) 0.5 else 0.18 + 0.78 * t
            EnergyCurve.WAVES -> 0.55 + 0.38 * sin(2 * PI * (t * 2.0) - 0.8)
            EnergyCurve.DESCENDING -> 0.95 - 0.72 * t
            EnergyCurve.SPARSE_TO_FULL -> (0.05 + 0.95 * t.pow(0.6)).coerceAtMost(1.0)
        }
        val c = if (movements == 1) curve(x) else 0.4 * curve(x) + 0.6 * curve(mx)
        val k = when (kind) { Kind.INTRO -> -0.25; Kind.THEME -> 0.0; Kind.SOLO -> 0.03; Kind.INTERLUDE -> -0.2; Kind.BREAK -> -0.12; Kind.TAQSIM -> -0.35; Kind.ENDING -> -0.08 }
        return (c + k + (rng.nextDouble() - 0.5) * 0.12).coerceIn(0.05, 1.0)
    }
}

/** Who plays, who carries the tune. This is where a long piece gets its light and shade. */
internal object Orchestration {
    private val harmonic = listOf(Role.CHORDS, Role.ARP, Role.PAD)
    private fun danceable(r: RhythmId) = Grooves.of(r).feel.let { it == Feel.DANCE || it == Feel.TIGHT }

    fun roles(style: StyleSpec, kind: Kind, level: Double, omit: Role?, rng: Rng, previous: Set<Role>, final: Boolean): Set<Role> {
        val have = Role.entries.filter { it in style.instruments }
        val h = harmonic.filter { it in have }
        val ground = h.firstOrNull { it != omit } ?: h.firstOrNull()
        if (have.size <= 2) return have.toSet().let { if (kind == Kind.INTRO && ground != null) it - Role.LEAD else it }
        // Instruments enter in this order as the level rises.
        val order = ArrayList<Role>()
        fun put(r: Role?) { if (r != null && r in have && r !in order && (r != omit || final)) order.add(r) }
        put(ground)
        if (danceable(style.rhythm) || style.energy > 0.6f) { put(Role.DRUMS); put(Role.BASS) } else { put(Role.BASS); put(Role.DRUMS) }
        val rest = listOf(Role.PERC, Role.PAD, Role.ARP, Role.COUNTER, Role.CHORDS).filter { it !in order }.toMutableList()
        while (rest.isNotEmpty()) put(rest.removeAt(rng.nextInt(rest.size)))
        val accompaniment = order.filter { it != Role.LEAD }
        val fullness = when (kind) {
            Kind.INTRO -> 0.45
            Kind.INTERLUDE -> 0.4
            Kind.BREAK -> 0.5
            Kind.TAQSIM -> 0.2
            Kind.ENDING -> 0.9
            else -> 0.32 + 0.86 * level
        }
        var n = ceil(accompaniment.size * fullness).toInt().coerceIn(1, accompaniment.size.coerceAtLeast(1))
        var set = accompaniment.take(n).toMutableSet()
        when (kind) {
            Kind.BREAK -> { // rhythm section alone, or nothing but harmony when there is no rhythm section
                val rhythm = listOf(Role.DRUMS, Role.PERC, Role.BASS).filter { it in have }
                if (rhythm.size >= 2) { set = rhythm.toMutableSet(); if (ground != null && rng.chance(0.6f)) set.add(ground) }
            }
            Kind.INTERLUDE -> if (rng.chance(0.5f)) { set.remove(Role.DRUMS); set.remove(Role.PERC); if (rng.chance(0.5f)) set.remove(Role.BASS); ground?.let { set.add(it) }; h.forEach { if (rng.chance(0.7f)) set.add(it) } }
            Kind.TAQSIM -> { set.clear(); (listOf(Role.PAD, Role.CHORDS, Role.BASS).firstOrNull { it in have } ?: ground)?.let { set.add(it) } }
            else -> {}
        }
        // The same band twice in a row is dull: change one colour if there is a colour to change.
        if ((kind == Kind.THEME || kind == Kind.SOLO) && set == previous - Role.LEAD && accompaniment.size > 3) {
            val swap = listOf(Role.PAD, Role.PERC, Role.COUNTER, Role.ARP).filter { it in accompaniment && it != ground }
            if (swap.isNotEmpty()) { val r = rng.pick(swap); if (r in set) set.remove(r) else set.add(r) }
        }
        // Now and then a verse is left to the tune and one companion; the full band means more afterwards.
        if (kind == Kind.THEME && !final && set.size > 1 && ground != null && rng.chance(if (danceable(style.rhythm)) 0.07f else 0.2f)) set = mutableSetOf(ground)
        if (set.none { it != Role.DRUMS && it != Role.PERC }) (ground ?: Role.BASS.takeIf { it in have })?.let { set.add(it) }
        return set
    }

    fun tune(style: StyleSpec, kind: Kind, roles: Set<Role>, occurrence: Int, rng: Rng): Role? {
        val have = style.instruments.keys
        val lead = Role.LEAD.takeIf { it in have }
        val second = Role.COUNTER.takeIf { it in have }
        val third = listOf(Role.CHORDS, Role.ARP).firstOrNull { it in have && it in roles }
        val any = lead ?: second ?: third ?: have.firstOrNull { it != Role.DRUMS && it != Role.PERC }
        return when (kind) {
            Kind.INTRO, Kind.BREAK -> if (roles.any { it != Role.DRUMS && it != Role.PERC }) null else any
            Kind.INTERLUDE -> if (rng.chance(0.55f) && roles.any { it != Role.DRUMS && it != Role.PERC && it != Role.BASS }) null else second ?: third ?: any
            Kind.TAQSIM, Kind.ENDING -> any
            Kind.SOLO -> if (second != null && occurrence % 2 == 1) second else if (third != null && lead != null && rng.chance(0.3f)) third else any
            Kind.THEME -> if (lead != null && second != null && occurrence > 0 && rng.chance(0.22f)) second else any
        }
    }

    fun counter(style: StyleSpec, world: HarmonicWorld, roles: Set<Role>, tune: Role?, rng: Rng): CounterMode {
        if (Role.COUNTER !in roles || tune == Role.COUNTER) return CounterMode.NONE
        if (tune == null) return CounterMode.LONG_TONES
        if (style.melody == MelodyId.CALL_RESPONSE) return CounterMode.ECHO
        if (world == HarmonicWorld.MONODIC) return if (rng.chance(0.6f)) CounterMode.HETEROPHONY else CounterMode.ANSWERS
        val parallel = style.harmony in setOf(HarmonyId.GREEK, HarmonyId.ITALIAN, HarmonyId.COUNTRY, HarmonyId.LATIN_MONTUNO, HarmonyId.HASIDIC_MINOR, HarmonyId.HASIDIC_MAJOR, HarmonyId.HASIDIC_FREYGISH, HarmonyId.KLEZMER, HarmonyId.FOLK_SIMPLE, HarmonyId.CELTIC, HarmonyId.HOLIDAY, HarmonyId.ANDALUSIAN)
        val w = if (parallel) floatArrayOf(0.25f, 0.2f, 0.55f) else floatArrayOf(0.42f, 0.5f, 0.08f)
        return listOf(CounterMode.ANSWERS, CounterMode.LONG_TONES, CounterMode.PARALLEL)[rng.weighted(w)]
    }
}
