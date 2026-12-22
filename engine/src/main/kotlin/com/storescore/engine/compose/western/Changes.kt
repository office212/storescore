package com.storescore.engine.compose.western

import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Mode
import com.storescore.engine.compose.Mood
import com.storescore.engine.compose.Progressions
import com.storescore.engine.compose.Roman
import com.storescore.engine.compose.harmonicWorld
import com.storescore.engine.compose.mod
import com.storescore.engine.compose.moodOf
import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.HarmonyId.*
import com.storescore.engine.model.Rng
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.StyleSpec

/** One chord in time, in quarters from the start of whatever holds it. */
internal class Span(@JvmField val at: Double, @JvmField val dur: Double, @JvmField val chord: Chord) { val end get() = at + dur }

internal class Chart(val spans: List<Span>) {
    fun index(q: Double): Int {
        var lo = 0; var hi = spans.size - 1
        while (lo < hi) { val m = (lo + hi + 1) / 2; if (spans[m].at <= q + 1e-6) lo = m else hi = m - 1 }
        return lo
    }
    fun at(q: Double): Chord = spans[index(q)].chord
    fun next(q: Double): Chord? = spans.getOrNull(index(q) + 1)?.chord
}

/**
 * The changes of a theme, written once with it and then kept, so that a tune is always met on its own harmony.
 * The first half leaves home, the second half brings it back; bridges start elsewhere and end on the way home.
 */
internal object Changes {
    /** Whole eight-slot plans for the genres that live by their harmony: first half | second half. */
    private fun plans(vararg s: String) = s.map { it.split(" | ") }

    private val jazzMaj = plans(
        "IM7 ii7.V7 IM7 v7.V7/IV | IVM7 iv7.bVII7 ii7.V7 I6", "IM7.vi7 ii7.V7 iii7.V7/ii ii7.V7 | IM7.V7/IV IV.#ivo7 ii7.V7 I6",
        "I6 #io7 ii7 V7 | I6.V7/IV IVM7.iv6 I6^5.V7 I6", "IM7 V7/ii ii7 V7 | iii7.V7/ii ii7.V7 I6 I6", "ii7 V7 IM7 vi7 | ii7 V7 IM7 I6",
        "IM7 viih7.V7/vi vi7.V7/V v7.V7/IV | IVM7.iv7 iii7.V7/ii ii7.V7 I6", "IM7 IM7 V7/V V7/V | ii7 V7 IM7 I6", "vi7 ii7 V7 IM7 | IVM7 ii7.V7 IM7 I6",
        "IM7.IVM7 iii7.V7/ii ii7 V7 | IM7.v7 IVM7.iv7 ii7.V7 I6",
    )
    private val jazzMajB = plans(
        "v7 V7/IV IVM7 IVM7 | vi7 V7/V ii7 V7", "V7/vi V7/vi V7/ii V7/ii | V7/V V7/V ii7 V7", "iv7 bVII7 IM7 IM7 | vi7 V7/V ii7 V7", "IVM7 iv6 iii7 V7/ii | V7/V V7/V ii7 V7", "viih7 V7/vi vi7 vi7 | vi7 V7/V ii7 V7",
    )
    private val jazzMin = plans(
        "i6 iih7.V7b9 i6 v7.V7/iv | iv7 bVII7.bIIIM7 iih7.V7b9 i6", "i7 iv7 iih7 V7b9 | i7 iv7 iih7.V7b9 i6", "iv7 bVII7 bIIIM7 bVIM7 | iih7 V7b9 i6 i6", "i6 i6 V7b9 V7b9 | iih7 V7b9 i6 i6", "i7 bVIM7 iih7 V7b9 | i7 bVIM7 iih7.V7b9 i6",
    )
    private val jazzMinB = plans("iv7 bVII7 bIIIM7 bVIM7 | iih7 V7/V iih7 V7b9", "V7/iv V7/iv iv7 iv7 | bVII7 bIIIM7 iih7 V7b9", "bVIM7 bVIM7 bIIIM7 bIIIM7 | iv7 iv7 iih7 V7b9")
    private val bossaMaj = plans(
        "IM9 IM9 V9/V V9/V | ii9 bII7 IM9 IM9", "IM9 #io7 ii9 V13 | iii7 biiio7 ii9.V13 I6", "IM9 IM9 iv7 bVII13 | iii7 V7/ii ii9.V13 I6", "IM9 iih7/ii.V7/ii ii9 iv6 | iii7.biiio7 ii9.V13 IM9 I6",
        "IM9 vi9 ii9 V13 | iii7.V7/ii ii9.V13 IM9 I6", "ii9 V13 iii7 vi9 | ii9 V13 IM9 IM9", "I6 I6 bIIM7 bIIM7 | I6.vi9 ii9.bII7 IM9 IM9",
    )
    private val bossaMajB = plans("iv9 iv9 bVII13 bVII13 | bIIIM7 bIIIM7 ii9 V7b9", "IVM7 iv6 iii7 V7/ii | V9/V V9/V ii9 V7b9", "v9 V7/IV IVM7 iv6 | iii7 V7/ii ii9 V13", "bVIM7 bVIM7 IM9 IM9 | vi9 V9/V ii9 V13")
    private val bossaMin = plans(
        "i9 i9 iv9 iv9 | iih7 V7b9 i9 i6", "i9 v7.V7/iv iv9 bVII13 | bIIIM7.bVIM7 iih7.V7b9 i9 i6", "i6 i6 bVIM7 V7b9 | i6 bVIM7.V7b9 i6 i6", "iv9 bVII13 bIIIM7 bVIM7 | iih7 V7b9 i9 i9", "i9 bIIM7 i9 bVIM7 | iv9 iih7.V7b9 i9 i6",
    )
    private val bossaMinB = plans("iv9 bVII13 bIIIM7 bIIIM7 | bVIM7 bVIM7 iih7 V7b9", "V7/iv V7/iv iv9 iv9 | bVII13 bIIIM7 iih7 V7b9")
    private val popMaj = plans(
        "I V^3 vi IV | I V^3 IV.V I", "I iii IV V | vi IV ii.V I", "I IV^5 I V | I IV ii.V I", "I vi IV V | I vi IV.V I", "I V^3 vi iii | IV I^3 ii.V I", "I I^3 IV V | vi iii IV.V I", "vi IV I V | vi IV V I", "I ii I^3 IV | ii.I^3 IV.V I I",
    )
    private val popMajB = plans("vi iii IV I | vi iii IV V", "IV V iii vi | ii I^3 IV V", "IV I^3 IV V | vi IV ii V", "ii V iii vi | IV IV V V")
    private val soulMaj = plans(
        "IM7 iii7 IVM7 V7s | IM7 iii7.vi7 ii7.V7s I6", "IM7 vi7 ii7 V7s | iii7.vi7 ii7.V7s IM7 IM7", "IM7 I7 IVM7 iv6 | iii7.vi7 ii7.V7s IM7 I6", "IVM7 iii7 ii7 IM7 | IVM7 iii7.vi7 ii7.V7s IM7", "ii7 iii7 IVM7 V7s | ii7 iii7.vi7 ii7.V7s IM7",
    )
    private val classMaj = plans(
        "I V7^5 V7^3 I | I^3 IV I^5.V7 I", "I IV^5.I V7^5 I^3.V | I IV^5.I ii^3.V7 I", "I viio^3.I^3 IV V | I viio^3.I^3 ii^3.V7 I", "I ii^3 V7^3 I | vi ii^3 I^5.V7 I", "I V7 V7 I | IV I^3 ii^3.V7 I", "I.V7^5 I^3.IV I^5 V | I.V7^5 I^3.IV I^5.V7 I", "I vi ii^3 V | I V7^3/IV.IV I^5.V7 I",
        "I I^3 V7^5 V | I^3 IV.ii^3 I^5.V7 I",
    )
    private val classMajB = plans("V V7^3/V V I | V V7^3/V V V7", "vi iii IV I^3 | vi V7/V V V7", "V7/vi vi V7/V V | V7/IV IV V7/V V7", "ii vi^3 V7/V V | V7 I V7^5/V V7")
    private val classMin = plans("i V7^3 i iv^3.V | i^3 iv i^5.V7 i", "i iih7^3 V7 i | bVI iv^3 i^5.V7 i", "i iv^5.i V7^5 i^3.V | i iv^5.i iih7^3.V7 i", "i bVII^3 bVI V | i bVII^3 bVI.V7 i")
    private val classMinB = plans("bIII bVII^3 bIII bIII | iv i^3 V7/V V7", "bVI bIII iv V | bVI bIII iih7^3 V7", "V7/iv iv V7/bIII bIII | iv i^3 iih7^3 V7")
    private val romMaj = plans(
        "I V7/vi vi I7^7 | IV.iv I^5 ii7.V7 I", "I vi iv6 V7 | I I7 IV.iv I", "I I+ I6 V7/ii | ii7 V7 I I", "I iii IV iv | I^5 V7/ii ii7.V7 I", "I^3 biiio7 ii7 V7 | I^3 V7/ii ii7.V7 I", "I V7^3 vi vi7^7 | IV I^3 ii7.V7 I",
    )
    private val romMin = plans(
        "i iv V7 i | bVI iv6 i^5.V7 i", "i i7^7 bVI bII^3.V7 | i V7/iv iv.V7 i", "i bVII^3 bVI V7 | iv i^3 iih7.V7b9 i", "i V7^3 i7^7 IV^3 | bVI i^5.V7 i i", "iv bVII7 bIII bVI | iih7 V7b9 i i",
    )
    private val folkMaj = plans("I IV I V | I IV V I", "I I IV I | I V V7 I", "I V vi IV | I V IV.V I", "I vi IV V | I IV.V I I", "I IV^5 I V | IV I^3 ii.V I", "I V I IV | I V I I")
    private val folkMin = plans("i bVII i v | i bVII bVI.bVII i", "i bVII bIII bVII | i bVII.v i i", "i iv i v | bIII bVII iv.v i", "i bVI bVII i | i bVI bVII i")
    private val lofiMaj = plans("IM9 vi9 ii9 V13 | IM9 vi9 ii9 V7b9", "IVM9 iii7 ii9 IM9 | IVM9 iii7 ii9.V13 IM9", "ii9 V13 IM9 IVM9 | ii9 V7b9 IM9 vi9", "IVM9 V7/vi vi9 v9.V7/IV | IVM9 V7/vi vi9 vi9")
    private val lofiMin = plans("i9 iv9 bVIIs4 bIIIM9 | bVIM9 iv9 V7b9 i9", "bVIM9 v7 i9 i9 | bVIM9 v7 i9 i9", "iv9 v7 i9 bVIM9 | iv9 v7 i9 i9", "i9 bVIM9 iih7 V7b9 | i9 bVIM9 iih7.V7b9 i9")

    private fun curated(h: HarmonyId, mood: Mood, bridge: Boolean): List<List<String>>? {
        val maj = mood == Mood.MAJOR; val min = mood == Mood.MINOR
        if (!maj && !min) return null
        return when (h) {
            JAZZ_FUNCTIONAL -> if (maj) (if (bridge) jazzMajB else jazzMaj) else if (bridge) jazzMinB else jazzMin
            BOSSA -> if (maj) (if (bridge) bossaMajB else bossaMaj) else if (bridge) bossaMinB else bossaMin
            POP_DIATONIC -> if (maj) (if (bridge) popMajB else popMaj) else null
            SOUL_7THS -> if (maj && !bridge) soulMaj else null
            CLASSICAL_FUNCTIONAL -> if (maj) (if (bridge) classMajB else classMaj) else if (bridge) classMinB else classMin
            ROMANTIC -> if (bridge) null else if (maj) romMaj else romMin
            FOLK_SIMPLE, COUNTRY -> if (bridge) null else if (maj) folkMaj else folkMin
            LOFI_LOOP -> if (bridge) null else if (maj) lofiMaj else lofiMin
            HOLIDAY -> if (maj && !bridge) popMaj.take(5) else null
            else -> null
        }
    }

    fun minorTonic(h: HarmonyId, s: ScaleId): Boolean = when (moodOf(s)) {
        Mood.MINOR, Mood.DORIAN, Mood.PHRYGIAN, Mood.UKRAINIAN, Mood.MAGEN -> true
        Mood.BLUES -> h == POP_MINOR
        else -> false
    }

    fun looping(h: HarmonyId) = Progressions.family(h).loops

    /** Slots for a theme: [phrases] times four symbols. [contrast] asks for a bridge. */
    private fun symbols(style: StyleSpec, contrast: Boolean, phrases: Int, rng: Rng): List<List<String>> {
        val h = style.harmony; val mood = moodOf(style.scale); val minor = minorTonic(h, style.scale)
        val cells = Progressions.cells(h, mood)
        curated(h, mood, contrast)?.takeIf { rng.chance(if (contrast) 0.6f else 0.72f) }?.let { val p = rng.pick(it); return List(phrases) { i -> p[i % 2].split(" ") } }
        val f = Progressions.family(h)
        return if (contrast) {
            val b = rng.pick(cells.bridge); val e = rng.pick(cells.half)
            List(phrases) { i -> (if (i % 2 == 0) b else e).split(" ") }
        } else if (f.loops && cells.loop.isNotEmpty()) {
            val l = rng.pick(cells.loop); val turn = rng.chance(0.4f); val e = rng.pick(cells.close)
            List(phrases) { i -> (if (i % 2 == 1 && (turn && !minor || h !in circles)) e else l).split(" ") }
        } else {
            val o = rng.pick(cells.open); val c = rng.pick(cells.close); val m = rng.pick(cells.half)
            List(phrases) { i -> (if (i % 2 == 1) c else if (i == 2) m else o).split(" ") }
        }
    }

    /** Music that goes round and round may stay open; everything else is told to its end. */
    private val circles = setOf(LOFI_LOOP, HOUSE_VAMP, FUNK_VAMP, SYNTHWAVE, AMBIENT_FLOAT, MODAL_DRONE, MINIMALIST, REGGAE, JAZZ_MODAL)
    /** Genres in which a tune never begins anywhere but at home. */
    private val rooted = setOf(FOLK_SIMPLE, COUNTRY, CELTIC, CLASSICAL_FUNCTIONAL, BAROQUE_SEQUENCE, POP_DIATONIC, HOLIDAY, ITALIAN, GREEK, ROMANTIC, POP_MINOR, BLUES_12, GOSPEL)

    private fun atHome(sym: String) = Roman.parse(sym.substringBefore('.')).root == 0

    /**
     * A first theme tells the listener where home is: it begins there, or in the freer genres now and then with a two-five that lands at once.
     * Its second half comes home for good and stays for the last note.
     */
    private fun settled(style: StyleSpec, draw: () -> List<List<String>>, rng: Rng): List<List<String>> {
        val h = style.harmony; val minor = minorTonic(h, style.scale)
        val rare = h !in rooted && rng.chance(0.15f)
        fun opens(s: List<List<String>>) = s[0][0].let { atHome(it) || rare && s[0][0].contains('.') && atHome(s[0][1]) }
        fun closes(s: List<List<String>>) = h in circles || atHome(s.last()[3].substringAfterLast('.')) && !s.last()[3].contains("7/")
        // Borrowed chords are a light on the tune, not its path: two at most, and never the key a semitone up.
        fun calm(s: List<List<String>>) = h != IMPRESSIONIST || s.flatten().let { l -> l.none { it.startsWith("bII") && !it.startsWith("bIII") } && l.count { Roman.parse(it.substringBefore('.')).pcs.any { p -> !Mode(style.scale, 0.0).inScale(p) } } <= 2 }
        var s = draw()
        var k = 0
        while (k++ < (if (h == IMPRESSIONIST) 30 else 12) && !(opens(s) && closes(s) && calm(s))) s = draw()
        val seventh = Progressions.family(h).colourBase >= 1.0
        val one = if (minor) (if (seventh) "i7" else "i") else if (seventh && moodOf(style.scale) == Mood.MAJOR) "IM7" else "I"
        val out = s.map { it.toMutableList() }
        if (!opens(s)) out[0][0] = one
        if (!closes(s)) { out.last()[3] = one; if (atHome(out.last()[2])) out.last()[2] = if (minor) "V7" else "ii.V7" }
        return out
    }

    /** Harmony of a theme of [units] units laid out on [clock]; [fast] fits two slots into each unit. */
    fun theme(style: StyleSpec, clock: Clock, units: Int, contrast: Boolean, blues: Boolean, rng: Rng): Chart {
        val world = harmonicWorld(style.harmony, style.scale)
        val spans = ArrayList<Span>()
        fun lay(slots: List<List<Chord>>) {
            val len = units * clock.unitQ / slots.size
            for ((i, s) in slots.withIndex()) {
                val a = i * len
                if (s.size == 1) spans.add(Span(a, len, s[0])) else { val mid = splitOf(clock, len); spans.add(Span(a, mid, s[0])); spans.add(Span(a + mid, len - mid, s[1])) }
            }
        }
        when (world) {
            HarmonicWorld.TRIADIC -> {
                if (blues) {
                    val minor = minorTonic(style.harmony, style.scale)
                    val sym = List(3) { t -> Progressions.blues(minor, t, rng, false).split(" ") }.flatten()
                    lay(sym.map { sl -> sl.split(".").map { colour(it, style) } })
                } else {
                    val phrases = maxOf(1, units / clock.phraseUnits)
                    val h = style.harmony
                    val still = h in setOf(AMBIENT_FLOAT, MINIMALIST, JAZZ_MODAL, IMPRESSIONIST, HOUSE_VAMP, FUNK_VAMP, MODAL_DRONE)
                    val quick = clock.phraseUnits == 4 && clock.unitSec > (if (h == CLASSICAL_FUNCTIONAL || h == BAROQUE_SEQUENCE || h == POP_DIATONIC || h == POP_MINOR || h == SYNTHWAVE || h == REGGAE || h == LATIN_MONTUNO) 3.1 else 4.3) && !still && !clock.swung && rng.chance(0.55f)
                    // A theme of one phrase sets out like the first half and comes home like the second.
                    val draw = {
                        if (quick || phrases > 1) symbols(style, contrast, if (quick) phrases * 2 else phrases, rng)
                        else symbols(style, contrast, 2, rng).let { val q = it[0][3]; listOf(listOf(it[0][0], if (q == it[1][2] || q == it[0][0]) it[0][1] else q) + it[1].takeLast(2)) }
                    }
                    var slots = if (contrast) draw() else settled(style, draw, rng)
                    if (quick && !contrast && !looping(h)) slots = slots.mapIndexed { i, x -> if (i == 1) openEnd(x, minorTonic(h, style.scale)) else x }
                    if (clock.phraseUnits == 2) slots = slots.map { x -> listOf(x[0].substringBefore('.') + "." + x[1].substringBefore('.'), x[2].substringBefore('.') + "." + x[3].substringAfter('.')) }
                    // So short a theme needs its whole last unit to arrive in.
                    if (!contrast && slots.size == 1 && clock.phraseUnits == 4) slots = slots.map { x -> if ('.' in x[3]) listOf(x[0], x[1], x[2].substringBefore('.') + "." + x[3].substringBefore('.'), x[3].substringAfter('.')) else x }
                    if (clock.phraseUnits == 4 && units < 4) slots = slots.map { x -> if (units == 3) listOf(x[0], x[1], x[3]) else listOf(x[0], x[2].substringAfterLast('.') + "." + x[3].substringBefore('.')) }
                    lay(slots.flatten().map { sl -> sl.split(".").map { colour(it, style) } })
                }
            }
            HarmonicWorld.STACKED -> lay(stacked(style, maxOf(1, units / 2), contrast, rng).map { listOf(it) })
            HarmonicWorld.MONODIC -> lay(drones(style, maxOf(1, units / 2), contrast, rng).map { listOf(it) })
        }
        return Chart(merge(spans))
    }

    /** Turns a closing phrase into an open one by stopping on the dominant. */
    private fun openEnd(s: List<String>, minor: Boolean): List<String> = if (s[3].last().isDigit().not() && (s[3] == "I" || s[3] == "i") || s[3].startsWith("I6") || s[3].startsWith("IM") || s[3].startsWith("i")) s.dropLast(1) + "V" else s

    /** Where a second chord enters: on a bar line if there is one, else on the metre's own middle. */
    fun splitOf(clock: Clock, len: Double): Double {
        val bars = len / clock.barQ
        return if (bars >= 1.99) Math.round(bars / 2) * clock.barQ else if (bars > 0.99) clock.groove.split else maxOf(1.0, Math.floor(len / 2)).coerceAtMost(len - 0.5)
    }

    fun merge(raw: List<Span>): List<Span> {
        val out = ArrayList<Span>()
        for (s in raw) { val l = out.lastOrNull(); if (l != null && l.chord.sym == s.chord.sym && l.chord.bass == s.chord.bass) out[out.size - 1] = Span(l.at, l.dur + s.dur, l.chord) else out.add(s) }
        return out
    }

    /** Dresses a plain symbol with the sevenths and ninths the style's colour asks for. Always the same way within a style. */
    fun colour(sym: String, style: StyleSpec): Chord {
        val ch = Roman.parse(sym)
        val f = Progressions.family(style.harmony)
        val level = f.colourBase + f.colourSpan * style.color
        val mode = Mode(style.scale, 0.0)
        val tones = ch.tones.toMutableList()
        val sus = ch.third == null || 600 in tones || 800 in tones
        if (sus) return ch
        var changed = false
        if (level > 0.75 && ch.seventh == null && tones.size == 3) {
            val seventh = if (mode.inScale(mod(ch.root + 1100, 1200))) 1100 else 1000
            if (400 in tones && seventh == 1100 && f.colourBase < 0.5) { tones.add(200); changed = true }
            else if (!(400 in tones && seventh == 1000 && ch.root == 0)) { tones.add(seventh); changed = true }
        }
        if (level > 1.5 && tones.size == 4 && 200 !in tones && 100 !in tones && ch.seventh != null && ch.root != 400 && ch.root != 1100) {
            if (mode.inScale(mod(ch.root + 200, 1200)) && (!ch.dominant || !minorTonic(style.harmony, style.scale))) { tones.add(200); changed = true }
        }
        return if (changed) Chord(ch.sym + "+", ch.root, tones.toIntArray(), ch.bass) else ch
    }

    /** The chord of rest. */
    fun home(style: StyleSpec): Chord = when (harmonicWorld(style.harmony, style.scale)) {
        HarmonicWorld.MONODIC -> drone(style, 0)
        HarmonicWorld.STACKED -> stack(style.scale, 0, 3)
        HarmonicWorld.TRIADIC -> {
            val minor = minorTonic(style.harmony, style.scale)
            val f = Progressions.family(style.harmony); val level = f.colourBase + f.colourSpan * style.color
            val major7 = moodOf(style.scale) == Mood.MAJOR || moodOf(style.scale) == Mood.LYDIAN
            Roman.parse(when {
                style.harmony == BLUES_12 || style.harmony == FUNK_VAMP -> if (minor) "i7" else "I9"
                level < 0.9 -> if (minor) "i" else "I"
                style.harmony == JAZZ_FUNCTIONAL -> if (minor) "i6" else "I6"
                level < 1.5 -> if (minor) "i7" else if (major7) "IM7" else "I"
                else -> if (minor) "i9" else if (major7) "IM9" else "Ia9"
            })
        }
    }

    /** The chord that leads home in this style, for turnarounds and endings. */
    fun dominant(style: StyleSpec): List<Chord> {
        val world = harmonicWorld(style.harmony, style.scale)
        if (world == HarmonicWorld.MONODIC) return listOf(drone(style, 0))
        if (world == HarmonicWorld.STACKED) return listOf(stack(style.scale, style.scale.dominant, 3))
        val h = style.harmony; val minor = minorTonic(h, style.scale)
        val sym = when (moodOf(style.scale)) {
            Mood.MAJOR -> when (h) { JAZZ_FUNCTIONAL, LOFI_LOOP, BOSSA, SOUL_7THS, GOSPEL -> if (h == SOUL_7THS || h == GOSPEL) "ii7.V7s" else "ii9.V13"; AMBIENT_FLOAT, IMPRESSIONIST, MINIMALIST -> "IV.V7s"; CINEMATIC -> "IV.V"; BAROQUE_SEQUENCE, CLASSICAL_FUNCTIONAL, ROMANTIC -> "ii^3.V7"; else -> "IV.V" }
            Mood.MINOR -> when (h) { JAZZ_FUNCTIONAL, LOFI_LOOP, BOSSA, SOUL_7THS -> "iih7.V7b9"; AMBIENT_FLOAT, MINIMALIST, HOUSE_VAMP, SYNTHWAVE -> "bVI.v"; else -> "iv.V7" }
            Mood.DORIAN -> if (h == JAZZ_MODAL || h == SOUL_7THS || h == LOFI_LOOP) "iv7.v7" else "bVII.v"
            Mood.PHRYGIAN -> "bvii.bII"; Mood.LYDIAN -> "II.V"; Mood.MIXOLYDIAN -> "bVII.v"
            Mood.FREYGISH -> "bvii.bII"; Mood.UKRAINIAN -> "II.v"; Mood.ADONAI -> "bVII.v7"; Mood.MAGEN -> "bVII.v"
            Mood.BLUES -> "IV7.V7"
        }
        return sym.split(".").map { colour(it, style) }.let { if (minor && it.isEmpty()) listOf(home(style)) else it }
    }

    /** Stacks of the scale's own notes, for scales that know no triads. */
    fun stack(scale: ScaleId, degree: Int, voices: Int): Chord {
        val c = scale.cents; val n = c.size
        fun at(i: Int) = c[mod(degree + i, n)] + 1200 * Math.floorDiv(degree + i, n)
        val root = at(0)
        val picks = ArrayList<Int>().apply { add(0) }
        for (i in 1 until n) { val d = at(i) - root; if (picks.size < voices && d - picks.last() >= 250) picks.add(d) }
        return Chord("s$degree", mod(root, 1200), picks.toIntArray())
    }

    private fun stacked(style: StyleSpec, slots: Int, contrast: Boolean, rng: Rng): List<Chord> {
        val n = style.scale.cents.size; val d = style.scale.dominant; val v = if (style.color > 0.5f) 4 else 3
        val w = if (contrast) rng.pick(listOf(listOf(d, d, 2, 0), listOf(2, d, 1, 0), listOf(d, 1, d, 0))) else rng.pick(listOf(listOf(0, 0, d, 0), listOf(0, 2, d, 0), listOf(0, n - 1, d, 0), listOf(0, d, 1, 0)))
        return List(slots) { stack(style.scale, w[it * 4 / maxOf(4, slots) % 4].let { x -> x }, v) }
    }

    /** Tonic (or another degree) with its fifth, or with whatever stable note the scale has instead of a fifth. */
    fun drone(style: StyleSpec, degree: Int): Chord {
        val c = style.scale.cents; val root = c[mod(degree, c.size)]
        fun has(x: Int) = c.any { Math.abs(it - mod(root + x, 1200)) < 5 }
        val second = when { has(700) -> 700; has(500) -> 500; else -> { val s = c[style.scale.dominant]; if (s > root) s - root else 1200 } }
        // A sitar or a kora player lets one more open string ring if the mode has it.
        val third = if (style.color > 0.35f) listOf(200, 1000, 500).firstOrNull { has(it) && it != second && !(it == 500 && second == 700) } else null
        return Chord("d$degree", root, listOfNotNull(0, second, third).toIntArray())
    }

    private fun drones(style: StyleSpec, slots: Int, contrast: Boolean, rng: Rng): List<Chord> {
        val c = style.scale.cents
        val under = c.indices.filter { it > 0 && (c.any { x -> x == mod(c[it] + 700, 1200) }) }
        val away = if (under.isEmpty()) 0 else rng.pick(under)
        val moves = rng.chance(0.25f + 0.5f * style.color)
        return List(slots) { i -> drone(style, if (contrast && (i == 0 || i == 1 && slots > 3)) away else if (moves && slots > 2 && i == slots - 2) away else 0) }
    }
}
