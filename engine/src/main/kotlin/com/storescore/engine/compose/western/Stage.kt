package com.storescore.engine.compose.western

import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.Feel
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Kind
import com.storescore.engine.compose.Mode
import com.storescore.engine.compose.Note
import com.storescore.engine.compose.Roman
import com.storescore.engine.compose.mod
import com.storescore.engine.model.*
import kotlin.math.abs

/** One section on stage: its time, its harmony and, once written, its tune, for everybody to listen to. */
internal class Stage(val plan: Plan, val s: Sec) {
    /** Below this a tune no longer floats above the chords but sings among them; only close neighbours disturb it then. */
    companion object { const val LOW = 59.5 }

    val style = plan.style; val clock = plan.clock; val groove = clock.groove; val band = plan.band
    val barQ = clock.barQ; val unitQ = clock.unitQ
    val introQ = s.extraBars * barQ
    val bodyQ = introQ + s.units * unitQ
    val qSec = 60 / s.qpm
    val mode = Mode(style.scale, s.tonic)
    val theme: Theme = plan.theme(s.theme, s.owner)
    /** The tune at half speed; not over a blues, whose twelve bars are sacred. */
    val broad = s.manner == Manner.BROAD && !plan.blues && s.units % 2 == 0 && s.units >= 4 && !s.final && clock.unitSec * 2 < 16
    val level = s.level
    val dynamic = (0.76 + 0.24 * level) * (0.94 + 0.12 * style.energy)
    val dance = groove.feel == Feel.DANCE || groove.feel == Feel.TIGHT
    val home: Chord = Changes.home(style)
    val chart: Chart = harmony()
    var tune: List<Note> = emptyList()
        set(x) {
            field = x
            val p = x.filter { it.dur * qSec > 0.12 }.map { it.pitch }.sorted()
            tuneLow = if (p.isEmpty()) null else p[p.size / 6]; tuneHigh = if (p.isEmpty()) null else p[p.size - 1 - p.size / 8]
            over = p.isNotEmpty() && (p[p.size / 2] < 63 || plan.small && tuneLow!! - 3 < band.of(band.harmonist!!).let { it.floor + (if (it.tuning != null) 17 else 9) })
        }
    /** The tune doubled by its own player. */
    var echo: List<Note> = emptyList()
    var tuneLow: Double? = null; private set
    var tuneHigh: Double? = null; private set
    /** A cello or a tenor sings below its company: the chords sit above it, not on it. */
    var over = false; private set
    fun tuneIn(a: Double, b: Double): Double? = tune.filter { it.dur * qSec > 0.12 && it.at < b - 0.1 && it.at + it.dur > a + 0.1 }.minOfOrNull { it.pitch }

    /** A bass and nobody else who plays notes. */
    val lone = plan.lone

    fun rng(label: String) = Rng(Rng.derive(s.seed, label))
    fun themeRng(label: String) = Rng(Rng.derive(plan.themeSeed(s.theme, s.owner), label))
    fun has(r: Role) = r in s.roles
    fun from(r: Role): Double = s.enters[r]?.let { introQ + it * unitQ } ?: 0.0

    /** First unit of the theme this section sings. */
    fun firstUnit(): Int = if (broad) (if (s.occurrence % 2 == 0) 0 else theme.units / 2) else if (s.units >= theme.units) 0 else if (s.cut == Cut.NONE && s.kind != Kind.INTERLUDE) 0 else theme.units - s.units

    private fun harmony(): Chart {
        val out = ArrayList<Span>()
        val loops = Changes.looping(style.harmony) || plan.world != HarmonicWorld.TRIADIC
        val dom = Changes.dominant(style)
        if (introQ > 0) {
            // A bar of vamp before things begin.
            if (s.units == 0 && dom.isNotEmpty() && !s.final) { val h = maxOf(barQ, introQ - barQ).coerceAtMost(introQ); val at = if (h < introQ) h else clock.groove.split.coerceAtMost(introQ - 0.5); out.add(Span(0.0, at, home)); out.add(Span(at, introQ - at, dom.last())) }
            else out.add(Span(0.0, introQ, home))
        }
        val k = if (broad) 2.0 else 1.0
        val opening = s.kind == Kind.INTRO && !loops
        if (opening && s.units > 0) {
            val r = rng("opening")
            if (s.units == 1) { val at = Changes.splitOf(clock, unitQ); out.add(Span(introQ, at, home)); out.add(Span(introQ + at, unitQ - at, dom.last())) }
            else if (r.chance(0.5f)) { out.add(Span(introQ, (s.units - 1) * unitQ, home)); val at = Changes.splitOf(clock, unitQ); val a = bodyQ - unitQ; if (dom.size > 1) { out.add(Span(a, at, dom[0])); out.add(Span(a + at, unitQ - at, dom.last())) } else out.add(Span(a, unitQ, dom[0])) }
            else cut(out, theme.units - s.units, 1.0)
        } else if (s.units > 0) {
            var left = s.units; var at = 0
            // An interlude longer than the theme goes round.
            while (left > 0) { val n = minOf(left, if (broad) theme.units / 2 * 2 else theme.units); cut(out, if (at == 0) firstUnit() else 0, k, introQ + at * unitQ, n); left -= n; at += n }
        }
        if (s.manner == Manner.PARAPHRASED && s.kind == Kind.THEME && !broad && !loops && !plan.blues && s.units >= clock.phraseUnits) reharmonise(out)
        if (s.final && bodyQ > 0) ending(out, dom) else if (s.units > 0) turnaround(out, dom)
        return Chart(Changes.merge(out))
    }

    private fun cut(out: MutableList<Span>, first: Int, k: Double, at: Double = introQ, units: Int = s.units) {
        val a = first * unitQ; val b = a + units * unitQ / k
        for (x in theme.chart.spans) { val f = maxOf(a, x.at); val t = minOf(b, x.end); if (t > f + 1e-6) out.add(Span(at + (f - a) * k, (t - f) * k, x.chord)) }
    }

    /** Told again, the same tune may stand on other chords: relatives, and dominants that lead into the next one. Only where every note that matters belongs to them. */
    private fun reharmonise(out: MutableList<Span>) {
        val r = rng("reharmonise")
        val rich = style.harmony in setOf(HarmonyId.JAZZ_FUNCTIONAL, HarmonyId.BOSSA, HarmonyId.SOUL_7THS, HarmonyId.GOSPEL, HarmonyId.ROMANTIC, HarmonyId.HOLIDAY, HarmonyId.IMPRESSIONIST)
        val most = if (rich) 0.55f else if (style.harmony == HarmonyId.CLASSICAL_FUNCTIONAL || style.harmony == HarmonyId.BAROQUE_SEQUENCE) 0.2f else 0.32f
        val back = firstUnit() * unitQ - introQ
        fun fits(ch: Chord, a: Double, b: Double): Boolean = theme.tones.all { t ->
            val from = maxOf(a, t.at - back); val to = minOf(b, t.end - back)
            if (to - from < 0.3) return@all true
            val pc = mod(t.cents, 1200)
            if (ch.has(pc)) return@all true
            if (ch.pcs.any { val d = mod(pc - it, 1200); d in 60..140 }) return@all false
            val at = from - introQ
            to - from < 0.8 && clock.strength(at - Math.floor(at / unitQ + 1e-6) * unitQ) < 0.6 || rich && mod(pc - ch.root, 1200) == 200
        }
        val chroma = style.scale.cents.toSet()
        fun diatonic(pc: Int): Boolean = mod(pc, 1200) in chroma
        fun minor(root: Int) = Chord("rel", mod(root, 1200), if (rich) intArrayOf(0, 300, 700, 1000) else intArrayOf(0, 300, 700))
        fun major(root: Int) = Chord("rel", mod(root, 1200), if (rich) intArrayOf(0, 400, 700, 1100) else intArrayOf(0, 400, 700))
        val src = out.toList(); out.clear()
        for ((i, x) in src.withIndex()) {
            val next = src.getOrNull(i + 1)?.chord
            // The opening and the arrival stay where the listener knows them.
            if (i == 0 || i >= src.size - 1 || x.at < introQ - 1e-6 || !r.chance(most)) { out.add(x); continue }
            val c = x.chord
            val options = ArrayList<List<Span>>()
            if (!c.dominant) {
                val swap = if (400 in c.tones) listOf(minor(c.root - 300), minor(c.root + 400)) else if (300 in c.tones && 700 in c.tones) listOf(major(c.root + 300), major(c.root - 400)) else emptyList()
                for (y in swap) if (y.pcs.all(::diatonic) && y.root != next?.root && y.root != src[i - 1].chord.root && fits(y, x.at, x.end)) options.add(listOf(Span(x.at, x.dur, y)))
            }
            if (next != null && next.root != c.root && x.dur >= 1.9 && !next.dominant && 600 !in next.tones && diatonic(next.root)) {
                val half = x.dur / 2
                val lead = listOf(Chord("V7/", mod(next.root + 700, 1200), intArrayOf(0, 400, 700, 1000))) + if (rich) listOf(Chord("bII7/", mod(next.root + 100, 1200), intArrayOf(0, 400, 700, 1000))) else emptyList()
                for (y in lead) if (y.root != c.root && fits(y, x.at + half, x.end)) options.add(listOf(Span(x.at, half, c), Span(x.at + half, half, y)))
            }
            if (options.isEmpty()) out.add(x) else out.addAll(r.pick(options))
        }
    }

    private fun trim(out: MutableList<Span>, q: Double) {
        while (out.isNotEmpty() && out.last().at >= q - 1e-6) out.removeAt(out.size - 1)
        out.lastOrNull()?.let { if (it.end > q + 1e-6) out[out.size - 1] = Span(it.at, q - it.at, it.chord) }
    }

    /** Before the last chord something has to want it. */
    private fun ending(out: MutableList<Span>, dom: List<Chord>) {
        val len = minOf(unitQ, bodyQ)
        val a = bodyQ - len
        val before = out.lastOrNull { it.at < a - 1e-6 }?.chord
        trim(out, a)
        if (dom.last().root == 0) { out.add(Span(a, len, dom.last())); return }
        if (dom.size < 2 || before?.root == dom.last().root) { out.add(Span(a, len, dom.last())); return }
        val at = if (len >= unitQ - 1e-6) Changes.splitOf(clock, len) else len / 2
        out.add(Span(a, at, dom[0])); out.add(Span(a + at, len - at, dom.last()))
    }

    /** Where the tune has landed the band turns round and leads into what follows. */
    private fun turnaround(out: MutableList<Span>, dom: List<Chord>) {
        if (plan.world != HarmonicWorld.TRIADIC) return
        val next = s.next ?: return
        if (abs(next.tonic - s.tonic) > 0.1) {
            val shift = Math.round((next.tonic - s.tonic) * 100).toInt()
            val v = Roman.parse(if (Changes.minorTonic(style.harmony, style.scale)) "V7" else "V7")
            val len = Math.max(unitQ / 4, 1.0)
            trim(out, bodyQ - len)
            out.add(Span(bodyQ - len, len, Chord("pivot", mod(v.root + shift, 1200), v.tones)))
            return
        }
        if (out.last().chord.root != 0 || Changes.looping(style.harmony) || next.cut == Cut.NONE || s.kind == Kind.INTRO) return
        val warm = style.harmony in setOf(HarmonyId.JAZZ_FUNCTIONAL, HarmonyId.BOSSA, HarmonyId.SOUL_7THS, HarmonyId.GOSPEL, HarmonyId.BLUES_12, HarmonyId.LATIN_MONTUNO)
        val last = out.last()
        if (!warm || last.dur < unitQ * 0.7 || dom.size < 2) return
        // The resting tonic is the seventh of the supertonic chord, so the tune may keep it.
        trim(out, bodyQ - unitQ / 2)
        out.add(Span(bodyQ - unitQ / 2, unitQ / 4, dom[0])); out.add(Span(bodyQ - unitQ / 4, unitQ / 4, dom.last()))
    }

    /** Scale step of a pitch in cents above the tonic, as heard over [ch]. */
    fun step(cents: Int, ch: Chord): Int {
        val g = Math.floorDiv(cents * mode.size, 1200)
        return (g - 2..g + 2).minBy { abs(mode.cents(it, ch) - cents) }
    }
}

/** The tune of a section: the theme as this statement tells it, on the instrument that has it. */
internal object Singer {
    fun tones(c: Stage): List<Tone> {
        val s = c.s
        if (s.tune == null) return emptyList()
        val theme = if (s.manner != Manner.SOLO) c.theme else if (c.plan.speech in Improviser.speaks && c.plan.world == HarmonicWorld.TRIADIC && c.style.scale.cents.all { it % 100 == 0 }) Theme(Improviser.solo(c), c.theme.chart, c.theme.units, c.unitQ, c.theme.phrase, "solo", 0.0, c.theme.motif) else solo(c)
        val k = if (c.broad) 2.0 else 1.0
        val out = ArrayList<Tone>()
        var done = 0
        while (done < s.units) {
            val n = minOf(s.units - done, if (c.broad) c.theme.units / 2 * 2 else c.theme.units)
            val first = if (done == 0) c.firstUnit() else 0
            val a = first * c.unitQ; val b = a + n * c.unitQ / k
            for (t in theme.tones) if (t.at >= a - 1e-6 && t.at < b - 1e-6) out.add(Tone(c.introQ + done * c.unitQ + (t.at - a) * k, t.dur * k, t.cents, t.weight, done + ((t.at - a) * k / c.unitQ).toInt(), t.close))
            done += n
        }
        var line: List<Tone> = out
        val r = c.rng("telling")
        when (s.manner) {
            Manner.ORNAMENTED -> line = decorate(c, line, r, 0.22 + 0.4 * c.style.ornament)
            Manner.PARAPHRASED -> line = decorate(c, lean(c, line, r), r, 0.4 + 0.4 * c.style.ornament)
            Manner.PLAIN -> if (c.style.ornament > 0.45) line = decorate(c, line, r, 0.25 * c.style.ornament)
            else -> {}
        }
        if (s.final) line = farewell(c, line) else line = clear(c, line)
        return line
    }

    private fun solo(c: Stage): Theme {
        val w = ThemeWriter(c.style, c.clock, c.plan.speech)
        return w.write(c.theme.units, false, c.plan.blues, Rng.derive(c.s.seed, "solo"), c.theme, 5, c.theme.chart, 1.3)
    }

    /** Extra notes a player adds the second time: passing notes into gaps, neighbours on repeated notes. */
    private fun decorate(c: Stage, line: List<Tone>, r: Rng, amount: Double): List<Tone> {
        val g = c.clock.step
        if (c.plan.speech == Speech.AMBIENT) return line
        if (c.plan.speech == Speech.MINIMAL && amount < 0.4) return process(c, line, r)
        val out = ArrayList<Tone>()
        for ((i, t) in line.withIndex()) {
            val n = line.getOrNull(i + 1)
            if (n == null || t.close || n.at - t.end > 1e-6 || t.dur < 2 * g - 1e-6 || g * c.qSec < 0.11 || !r.chance(amount.toFloat())) { out.add(t); continue }
            val ch = c.chart.at(t.at); val nx = c.chart.at(n.at)
            val a = c.step(t.cents, ch); val b = c.step(n.cents, nx); val d = b - a
            val last = t.at + t.dur - g
            when {
                abs(d) == 2 -> { out.add(t.with(dur = t.dur - g)); out.add(Tone(last, g, c.mode.cents(a + d / 2, ch), 0.1, t.unit)) }
                abs(d) == 3 && t.dur >= 3 * g -> { out.add(t.with(dur = t.dur - 2 * g)); out.add(Tone(last - g, g, c.mode.cents(a + d / 3, ch), 0.1, t.unit)); out.add(Tone(last, g, c.mode.cents(a + 2 * d / 3, ch), 0.1, t.unit)) }
                d == 0 -> { out.add(t.with(dur = t.dur - g)); out.add(Tone(last, g, c.mode.cents(a + (if (r.chance(0.6f)) 1 else -1), ch), 0.1, t.unit)) }
                abs(d) == 1 && t.dur >= 4 * g -> { // turn round the goal
                    out.add(t.with(dur = t.dur - 2 * g)); out.add(Tone(last - g, g, c.mode.cents(b + d, ch), 0.1, t.unit)); out.add(Tone(last, g, c.mode.cents(a, ch), 0.1, t.unit)) }
                else -> out.add(t)
            }
        }
        return out
    }

    /** Minimal music does not ornament, it lets the pattern drift: in every unit one light note moves to a neighbour that the harmony owns. */
    private fun process(c: Stage, line: List<Tone>, r: Rng): List<Tone> {
        val out = line.toMutableList()
        for (l in line.indices.groupBy { line[it].unit }.values) {
            val i = l.filter { !line[it].close && line[it].weight < 0.75 }.ifEmpty { continue }.let { it[r.nextInt(it.size)] }; val t = line[i]; val ch = c.chart.at(t.at + 0.01)
            val to = listOf(1, -1, 2, -2).map { c.mode.cents(c.step(t.cents, ch) + it, ch) }.filter { ch.has(mod(it, 1200)) && it != line.getOrNull(i - 1)?.cents && it != line.getOrNull(i + 1)?.cents }
            if (to.isNotEmpty()) out[i] = t.with(cents = to[r.nextInt(to.size)])
        }
        return out
    }

    /** Tells the same tune in the player's own time: some notes come early, some late, a repeated one is left out. */
    private fun lean(c: Stage, line: List<Tone>, r: Rng): List<Tone> {
        val g = c.clock.step
        if (c.plan.speech == Speech.AMBIENT || c.clock.metre == Metre.COMPOUND || c.clock.metre == Metre.ODD) return line
        val out = ArrayList<Tone>()
        val pushy = c.plan.speech !in setOf(Speech.CLASSIC, Speech.BAROQUE, Speech.REEL, Speech.FOLK, Speech.PLAY)
        for ((i, t) in line.withIndex()) {
            val p = out.lastOrNull()
            if (p != null && !t.close && p.cents == t.cents && p.end >= t.at - 1e-6 && r.chance(0.4f)) { out[out.size - 1] = p.with(dur = t.end - p.at); continue }
            if (pushy && p != null && p.dur >= 2 * g && p.end >= t.at - 1e-6 && t.dur >= 2 * g && r.chance(0.3f)) { out[out.size - 1] = p.with(dur = p.dur - g); out.add(t.with(at = t.at - g, dur = t.dur + g)); continue }
            if (pushy && !t.close && t.dur >= 3 * g && i > 0 && r.chance(0.16f)) { out.add(t.with(at = t.at + g, dur = t.dur - g)); continue }
            out.add(t)
        }
        return out
    }

    /** Nothing may be held into a chord that contradicts it. */
    private fun clear(c: Stage, line: List<Tone>): List<Tone> = line.map { t ->
        var end = t.end
        for (i in c.chart.index(t.at) + 1 until c.chart.spans.size) {
            val x = c.chart.spans[i]; if (x.at >= t.end - 0.1) break
            val pc = mod(t.cents, 1200)
            if (!x.chord.has(pc) && x.chord.pcs.any { val d = mod(pc - it, 1200); d in 60..140 || d in 1060..1140 }) { end = maxOf(t.at + minOf(t.dur, 0.5), x.at); break }
        }
        if (end < t.end - 1e-6) t.with(dur = end - t.at) else t
    }.filter { it.at < c.bodyQ - 1e-6 }

    /** The last phrase broadens: its final bar hangs on the dominant and the tonic comes with the closing chord. */
    private fun farewell(c: Stage, line: List<Tone>): List<Tone> {
        val a = c.bodyQ - minOf(c.unitQ, c.bodyQ)
        val head = line.filter { it.at < a - 1e-6 }.map { if (it.end > a) it.with(dur = a - it.at) else it }
        val tail = line.filter { it.at >= a - 1e-6 }
        val from = head.lastOrNull()?.cents ?: tail.firstOrNull()?.cents ?: 0
        // From the fifth a tune falls home; only from above it does it climb.
        val key = Math.round((from - 160) / 1200.0).toInt() * 1200
        val on = tail.map { it.at }.ifEmpty { listOf(a, a + c.unitQ / 2) }.let { if (it.size > 4) listOf(it[0]) + it.takeLast(3) else it }
        val out = ArrayList<Tone>(head)
        var step = c.step(from, c.chart.at(a - 0.01))
        val goal = c.step(key, c.home)
        for ((i, q) in on.withIndex()) {
            val ch = c.chart.at(q)
            val left = on.size - i
            // Walk towards the note above (or below) the tonic, on chord notes where the beat asks for them.
            val aim = if (left == 1) (if (step >= goal) goal + 1 else goal - 1) else step + Integer.signum(goal + 1 - step)
            val fit = (aim - 1..aim + 1).filter { left > 1 || it != goal }.minBy { abs(it - aim) * 0.8 + (if (ch.has(mod(c.mode.cents(it, ch), 1200))) 0.0 else 1.0) + (if (it == step) (if (i == 0) 0.4 else 1.7) else 0.0) }
            step = fit
            out.add(Tone(q, (on.getOrNull(i + 1) ?: c.bodyQ) - q, c.mode.cents(fit, ch), 0.6, c.s.units - 1))
        }
        return out
    }

    /** Puts the line on its instrument. */
    fun play(c: Stage, role: Role, line: List<Tone>, soft: Double = 1.0, centre: Double = c.band.sweet(role)): List<Note> {
        if (line.isEmpty()) return emptyList()
        val p = c.band.of(role); val v = p.voice
        val r = c.rng("play-$role")
        // One or two notes above the comfortable frets are no reason to move a tune, or to break it.
        val roof = v.hi + (if (p.hands == Hands.FRETS) 3.1 else 1.6)
        // Every statement of a theme is weighed as the whole theme, or a refrain would come back an octave from where it was.
        val told = c.s.manner != Manner.SOLO && c.theme.tones.isNotEmpty()
        val low = if (told) c.theme.low / 100.0 else line.minOf { it.cents } / 100.0; val high = if (told) c.theme.high / 100.0 else line.maxOf { it.cents } / 100.0
        // The last phrase alone is still that tune, and stays in the register where the listener met it.
        val mean = if (c.s.manner == Manner.SOLO) line.sumOf { it.cents * it.dur } / line.sumOf { it.dur } / 100.0 else c.theme.centre / 100.0
        // Another statement may lie an octave away, where the instrument has the room. Better the whole tune there than a line broken over two registers.
        val shift = (-2..4).map { it * 12.0 }.minBy { o -> val a = c.s.tonic + o + low; val b = c.s.tonic + o + high; maxOf(0.0, v.lo - a) * 1.5 + maxOf(0.0, b - v.hi) * 1.5 + (if (b > roof || a < v.lo - 2.1) 5.0 else 0.0) + maxOf(0.0, b - 81) * 0.7 * (if (v.lo >= 65) 0.0 else 1.0) + abs(c.s.tonic + o + mean - centre) * 0.45 }
        // What does not fit goes an octave away phrase by phrase, never in the middle of one.
        val octave = DoubleArray(line.size); var g0 = 0
        for (i in 1..line.size) if (i == line.size || line[i - 1].close) {
            val hi = (g0 until i).maxOf { line[it].cents } / 100.0 + c.s.tonic + shift; val lo = (g0 until i).minOf { line[it].cents } / 100.0 + c.s.tonic + shift
            val o = if (hi > roof && lo - 12 >= v.lo - 2.1) -12.0 else if (lo < v.lo - 2.1 && hi + 12 <= roof) 12.0 else 0.0
            for (k in g0 until i) octave[k] = o
            g0 = i
        }
        val out = ArrayList<Note>()
        val short = c.plan.speech == Speech.PLAY || c.plan.speech == Speech.FUNK || c.plan.speech == Speech.ISLAND
        val singing = !v.decays
        val shake = v.tremolo && (c.style.harmony == HarmonyId.ITALIAN || c.style.harmony == HarmonyId.GREEK || c.style.category == StyleCategory.MEDITERRANEAN)
        val top = line.maxOf { it.cents }
        for ((i, t) in line.withIndex()) {
            var x = c.s.tonic + shift + octave[i] + t.cents / 100.0
            while (x > roof + 2) x -= 12
            while (x < v.lo - 2.1 && x + 12 <= roof) x += 12
            val n = line.getOrNull(i + 1); val prev = line.getOrNull(i - 1)
            val joined = prev != null && t.at - prev.end < 0.02
            val unit = Math.floor((t.at - c.introQ) / c.unitQ + 1e-6)
            val phrase = ((t.at - c.introQ) / (c.unitQ * c.clock.phraseUnits)).let { it - Math.floor(it) }
            var dur = t.dur
            val rest = n == null || n.at - t.end > 0.02
            // Players breathe where the phrase does.
            if (v.breathes || singing) { if (t.close || rest) dur -= minOf(0.18 / c.qSec, dur * 0.25) else if (n != null && Math.floor((n.at - c.introQ) / c.unitQ + 1e-6) > unit) dur -= minOf(0.12 / c.qSec, dur * 0.3) }
            else if (v.decays && !short) dur = if (rest) dur * 1.1 else dur
            val sec = dur * c.qSec
            val beat = c.clock.strength(((t.at - c.introQ) % c.unitQ + c.unitQ) % c.unitQ)
            var vel = 0.56 + 0.13 * beat + 0.09 * Math.sin(Math.PI * minOf(1.0, phrase * 1.15)) + 0.05 * (if (t.cents == top) 1 else 0) - (if (t.close) 0.06 else 0.0) - (if (sec < 0.2) 0.05 else 0.0)
            vel *= soft * c.dynamic
            val art = when {
                shake && sec > 0.85 -> Articulation.TREMOLO
                singing && joined && prev!!.cents != t.cents && abs(prev.cents - t.cents) <= 900 && !prev.close && (beat < 0.71 || r.chance(0.45f)) -> Articulation.LEGATO
                short && sec < 0.3 && !joined && r.chance(0.5f) -> Articulation.STACCATO
                c.plan.speech == Speech.FUNK && beat > 0.7 -> Articulation.ACCENT
                else -> Articulation.NORMAL
            }
            // A grace note or a slide belongs to the style's manner, and only where there is time for it.
            val grace = !t.grace && sec > 0.34 && c.style.ornament > 0.12 && r.chance((c.style.ornament * (if (beat > 0.7) 0.34 else 0.14)).toFloat()) && c.plan.speech != Speech.AMBIENT
            var glide = Double.NaN
            if (grace) {
                val ch = c.chart.at(t.at); val st = c.step(t.cents, ch)
                val from = c.s.tonic + shift + octave[i] + c.mode.cents(if (r.chance(0.65f)) st + 1 else st - 1, ch) / 100.0
                val slides = singing && c.plan.speech in setOf(Speech.SWING, Speech.BLUES, Speech.BOSSA, Speech.FUNK, Speech.LAID, Speech.LYRIC) || p.hands == Hands.FRETS && c.plan.speech == Speech.BLUES
                if (slides && r.chance(0.6f)) glide = x - 1.0
                else if (abs(from - x) in 0.9..3.1 && from <= v.hi + 0.6 && from >= v.lo - 0.6) out.add(Note(role, t.at, 0.09 / c.qSec, from, vel * 0.72, shift = -0.075))
            }
            out.add(Note(role, t.at, dur, x, vel, art, glide))
        }
        return out
    }
}
