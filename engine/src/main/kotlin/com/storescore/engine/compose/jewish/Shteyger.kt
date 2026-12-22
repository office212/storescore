package com.storescore.engine.compose.jewish

import com.storescore.engine.model.ScaleId

/**
 * The prayer modes and their secular cousins. A shteyger is not a scale but a way of moving: which steps change by register,
 * which chords a band puts under it, how it closes and where it likes to wander. Degrees count from 0 (the tonic); 7 is the octave.
 */
internal enum class Shteyger(private vararg val steps: Int) {
    /** Minor with the leading note only where the dominant asks for it. */
    MINOR(0, 2, 3, 5, 7, 8, 10),
    /** Minor whose seventh is a leading note by habit. */
    HARMONIC(0, 2, 3, 5, 7, 8, 11),
    /** Magen Avot: plain natural minor, no leading note, rests on the fourth and slips into the relative major. */
    MAGEN_AVOT(0, 2, 3, 5, 7, 8, 10),
    DORIAN(0, 2, 3, 5, 7, 9, 10),
    PHRYGIAN(0, 1, 3, 5, 7, 8, 10),
    /** Ahava Rabbah. Below the tonic the sixth is natural, so the approach from beneath is 5, 6, flat 7, 1. */
    FREYGISH(0, 1, 4, 5, 7, 8, 10),
    /** Mi Sheberach, the raised fourth that sighs down to the minor third. */
    MI_SHEBERACH(0, 2, 3, 6, 7, 9, 10),
    MAJOR(0, 2, 4, 5, 7, 9, 11),
    /** Adonai Malach: major with a flat seventh above, a leading note below the tonic and a minor tenth. */
    MALACH(0, 2, 4, 5, 7, 9, 10);

    val minorThird get() = steps[2] == 3
    val isMinor get() = this == MINOR || this == HARMONIC || this == MAGEN_AVOT || this == DORIAN || this == PHRYGIAN

    /** Semitones above the tonic, without regard to harmony. */
    fun plain(degree: Int): Int {
        val o = Math.floorDiv(degree, 7); val i = Math.floorMod(degree, 7)
        val s = when {
            this == FREYGISH && o < 0 && i == 5 -> 9
            this == MALACH && o < 0 && i == 6 -> 11
            this == MALACH && o >= 1 && i == 2 -> 3
            else -> steps[i]
        }
        return s + 12 * o
    }

    companion object {
        fun of(scale: ScaleId): Shteyger = when (scale) {
            ScaleId.MAJOR, ScaleId.LYDIAN, ScaleId.MAJOR_PENTATONIC, ScaleId.WHOLE_TONE -> MAJOR
            ScaleId.MIXOLYDIAN, ScaleId.ADONAI_MALACH -> MALACH
            ScaleId.HARMONIC_MINOR, ScaleId.MELODIC_MINOR -> HARMONIC
            ScaleId.DORIAN -> DORIAN
            ScaleId.PHRYGIAN -> PHRYGIAN
            ScaleId.AHAVA_RABA, ScaleId.PHRYGIAN_DOMINANT, ScaleId.DOUBLE_HARMONIC -> FREYGISH
            ScaleId.MI_SHEBERACH -> MI_SHEBERACH
            ScaleId.MAGEN_AVOT, ScaleId.MINOR_PENTATONIC -> MAGEN_AVOT
            else -> MINOR
        }
    }
}

/** [root] in semitones above the home tonic, 0..11. */
internal class Chord(@JvmField val root: Int, @JvmField val minor: Boolean, @JvmField val seventh: Boolean) {
    val third get() = (root + if (minor) 3 else 4) % 12
    val fifth get() = (root + 7) % 12
    fun has(sem: Int): Boolean { val p = Math.floorMod(sem, 12); return p == root || p == third || p == fifth || seventh && p == (root + 10) % 12 }
    fun same(o: Chord) = root == o.root && minor == o.minor
}

/** One bar of the harmony: the centre the tune is thinking in, its mode, and one chord or two halves. */
internal class Bar(@JvmField val centre: Int, @JvmField val mode: Shteyger, @JvmField val chords: Array<Chord>) {
    fun chord(at: Int, units: Int): Chord = if (chords.size == 1 || at * 2 < units) chords[0] else chords[1]

    /** Pitch of a degree of the local mode in semitones above the home tonic, bent to the chord where players bend it. */
    fun sem(degree: Int, chord: Chord = chords[0]): Int {
        var s = mode.plain(degree)
        val i = Math.floorMod(degree, 7)
        val dominant = !chord.minor && chord.root == (centre + 7) % 12
        if (i == 6 && mode.isMinor && dominant) s = 11 + 12 * Math.floorDiv(degree, 7)
        // Away from the dominant the leading note relaxes, or it would fight the relative major.
        if (i == 6 && mode == Shteyger.HARMONIC && !dominant && !(degree < 0 && chord.root == centre)) s = 10 + 12 * Math.floorDiv(degree, 7)
        if (i == 6 && mode == Shteyger.MALACH && dominant) s = 11 + 12 * Math.floorDiv(degree, 7)
        return s + centre
    }

    /** The degree of the local mode nearest to a pitch. */
    fun degree(sem: Int): Int {
        val guess = Math.floorDiv((sem - centre) * 7, 12)
        return (guess - 1..guess + 2).minBy { Math.abs(sem(it) - sem) * 4 + Math.abs(it - guess) }
    }
}

/** Chord schemes as bands play them, one per eight bars, and four-bar versions for slow songs. Bar seven leads home, bar eight is home. */
internal object Schemes {
    /** "+3MAJOR:" moves the centre up three semitones; chords are scale steps of the centre: 1m, 4m, 5, b7, b2 ... */
    fun parse(text: String, home: Shteyger): List<Bar> {
        var centre = 0; var mode = home
        val out = ArrayList<Bar>()
        for (w in text.split(' ')) {
            if (w.isEmpty()) continue
            if (w.endsWith(':')) {
                val n = w.dropLast(1).takeWhile { it in "+-0123456789" }
                centre = Math.floorMod(n.toInt(), 12); mode = w.dropLast(1).drop(n.length).let { if (it.isEmpty()) home else Shteyger.valueOf(it) }
                continue
            }
            out.add(Bar(centre, mode, w.split('.').map { chord(it, centre) }.toTypedArray()))
        }
        return out
    }

    private val major = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    fun chord(t: String, centre: Int): Chord {
        val flat = t[0] == 'b'; val d = if (flat) t[1] else t[0]
        val rest = t.drop(if (flat) 2 else 1)
        return Chord(Math.floorMod(major[d - '1'] - (if (flat) 1 else 0) + centre, 12), 'm' in rest, '7' in rest)
    }

    private class Book(val a: List<String>, val b: List<String>, val c: List<String>, val short: List<String>, val shortB: List<String>)

    private val minor = Book(
        listOf(
            "1m 1m 1m 5 5 5 5 1m", "1m 1m 4m 1m 1m 4m 5 1m", "1m 1m 5 1m 4m 1m 5 1m", "1m 4m 1m 5 1m 4m 5 1m",
            "1m 1m 4m 4m 1m 1m 5 1m", "1m 1m b7 b3 4m 1m 5 1m", "1m 1m 1m 4m 4m 1m 5 1m", "1m 5 1m 1m 4m 1m 5 1m",
            "1m 1m 1m 1m b6 b3 5 1m", "1m 4m 5 1m 1m b6 4m.5 1m", "1m 1m 5 5 1m 4m 1m.5 1m", "1m b7 b3 5 1m b7 b3.5 1m", "1m 1m 4m 5 b3 b7 4m.5 1m", "1m 5 1m 4m b7 b3 5 1m",
        ),
        listOf(
            "+3MAJOR: 1 1 5 1 +0: 4m 1m 5 1m", "+3MAJOR: 1 5 5 1 +0: 5 1m 5 1m", "4m 4m 1m 1m 4m 1m 5 1m", "+3MAJOR: 1 1 4 1 +0: 4m 1m 5 1m",
            "b7 b7 b3 b3 4m 1m 5 1m", "+5MINOR: 1m 5 1m 1m +0: 5 1m 5 1m", "+3MAJOR: 1 1 5 5 +0: 5 1m 5 1m",
            "+3MAJOR: 1 5 1 5 1 5 +0: 5 1m", "b6 b6 b3 b3 b7 b3 5 1m", "4m b7 b3 5 1m 4m 1m.5 1m", "+3MAJOR: 1 4 5 1 +0: 5 1m 4m.5 1m", "4m 1m 5 1m b6 b3 5 1m", "+7MINOR: 1m 1m 5 1m +0: 4m b3 5 1m",
        ),
        listOf(
            "1m 1m 4m 1m b6 b3 5 1m", "4m b7 b3 b6 4m 1m 5 1m", "+3MAJOR: 1 1 1 5 +0: 4m 1m 5 1m", "1m 1m b7 b7 b6 4m 5 1m",
            "4m 4m b3 b3 4m 1m 5 1m", "1m 1m b3 b3 b6 1m 5 1m",
            "b3 b7 1m 5 b3 b7 4m.5 1m", "+3MAJOR: 1 5 4 1 +0: b6 1m 5 1m", "b6 b7 b3 b3 4m b3 5 1m", "+5MINOR: 1m 1m b7 b3 +0: 1m b6 5 1m", "1m 1m 5 5 b6 b3 4m.5 1m",
        ),
        listOf("1m 4m 5 1m", "1m 1m 5 1m", "1m 4m.1m 5 1m", "1m b6 4m.5 1m", "1m b7.b3 4m.5 1m"),
        listOf("+3MAJOR: 1 5.1 +0: 4m.5 1m", "4m 1m 5 1m", "b3 b7 4m.5 1m", "4m.b7 b3 5 1m", "b6 b3 4m.5 1m"),
    )
    private val natural = Book(
        listOf(
            "1m 1m b7 1m 4m 1m b7 1m", "1m 4m 1m b7 b3 4m 5m 1m", "1m 1m 4m 1m b3 b7 5m 1m", "1m b7 1m 4m 1m b7 5m 1m", "1m 1m b3 b7 4m 1m b7 1m", "1m 1m 5m 1m b6 b3 b7 1m", "1m b3 4m 1m b3 4m.5m b7 1m", "1m b7 b6 b7 1m b3 5m 1m",
        ),
        listOf(
            "+3MAJOR: 1 1 5 1 +0: 4m 1m b7 1m", "4m 4m 1m 1m b3 b7 5m 1m", "+3MAJOR: 1 4 1 5 +0: 4m 1m 5m 1m", "b7 b7 b3 b3 4m 1m b7 1m", "b3 b3 b7 b7 b6 b3 b7 1m", "+3MAJOR: 1 5 6m 4 +0: b3 b6 b7 1m", "+3MAJOR: 1 1 2m 5 +0: b3 b7 5m 1m",
        ),
        listOf("4m b7 b3 b6 4m 1m b7 1m", "b6 b6 b3 b3 4m 1m 5m 1m", "1m 1m b3 b7 b6 4m 5m 1m", "+5MAGEN_AVOT: 1m 1m b7 1m +0: b3 1m b7 1m"),
        listOf("1m 4m b7 1m", "1m b3.b7 5m 1m", "1m b7 4m.5m 1m", "1m b6 b7 1m"),
        listOf("+3MAJOR: 1 5 +0: 4m.b7 1m", "4m 1m b7 1m", "b6 b3 b7 1m", "b3 b7 4m.5m 1m"),
    )
    private val freygish = Book(
        listOf(
            "1 1 b7m 1 4m 1 b7m 1", "1 1 4m 1 1 4m b7m 1", "1 4m 1 b7m 1 4m b7m 1", "1 1 b2 1 4m 1 b7m 1", "1 1 1 b7m b7m b7m b7m 1",
            "1 1 4m 4m 1 1 b7m 1", "1 1 1 4m 4m b2 b7m 1",
            "1 1 b2 b2 b7m b7m 1 1", "1 b2 1 4m 1 b2 1.b7m 1", "1 1 4m b7m 1 4m b2 1", "1 b7m 1 1 b2 1 4m.b7m 1", "1 1 1 1 4m 4m b7m 1", "1 4m b7m 1 b2 4m b7m 1",
        ),
        listOf(
            "+5MINOR: 1m 1m 5 1m +0: 4m 1 b7m 1", "+10MALACH: 1 1 4 1 +0: 4m 1 b7m 1", "4m 4m 1 1 b7m 1 b7m 1", "+5MINOR: 1m 4m 1m 5 +0: 1 4m b7m 1",
            "b2 b2 1 1 4m 1 b7m 1", "+5MINOR: 1m 1m b7 b3 +0: 4m 1 b7m 1", "+10MALACH: 1 5m 4 1 +0: b7m 1 b7m 1",
            "+5MINOR: 1m 5 1m 4m 1m 5 +0: b7m 1", "4m b7m 1 4m b2 1 b7m 1", "+8MAJOR: 1 5 1 1 +0: 4m b2 b7m 1", "+10MALACH: 1 4 1 1 +0: b2 1 4m.b7m 1", "b7m b7m b2 b2 1 4m b7m 1",
        ),
        listOf(
            // To the major on the fourth, freygish on the fifth, and home: the turn cantors know from Sim Shalom.
            "+5MAJOR: 1 5 1 1 +7FREYGISH: 1 1 +0: b7m 1", "+5MINOR: 1m 1m 4m 1m +0: 4m 1 b7m 1", "4m 4m b7m b7m b2 1 b7m 1", "+5MINOR: 1m b7 b3 5 +0: 1 4m b7m 1",
            "+10MALACH: 1 1 4 4 +0: 4m 1 b7m 1", "+8MAJOR: 1 1 5 1 +0: 4m 1 b7m 1", "+5MINOR: 1m 4m 5 1m +0: b2 1 b7m 1", "+5MAJOR: 1 1 4 1 +7FREYGISH: 1 1 +0: b7m 1",
        ),
        listOf("1 4m b7m 1", "1 1 b7m 1", "1 b2 b7m 1", "1 4m.1 b7m 1"),
        listOf("+5MINOR: 1m 5.1m +0: b7m 1", "4m 1 b7m 1", "+10MALACH: 1 4 +0: b7m 1", "+5MINOR: 1m b3 +0: b7m 1"),
    )
    private val misheberach = Book(
        listOf(
            "1m 1m 1m 5m 1m 1m 5m 1m", "1m 1m 2 1m 1m 2 5m 1m", "1m 1m 1m 1m b7 1m 5m 1m", "1m 1m b7 1m 1m b7 5m 1m", "1m 2 1m 5m 1m 2 5m 1m", "1m 1m 2 2 1m 1m 5m 1m", "1m 1m 1m 2 2 1m 5m 1m", "1m 5m 1m 2 b7 1m 5m 1m", "1m 1m 2 1m b3 b7 5m 1m", "1m 2 1m 1m 5m 1m 2.5m 1m",
        ),
        listOf(
            "+0MAJOR: 1 4 5 1 +0: 1m 1m 5m 1m", "+10MAJOR: 1 1 4 1 +0: 1m 2 5m 1m", "+7MINOR: 1m 4m 1m 1m +0: 1m 1m 5m 1m", "+3MAJOR: 1 1 5 1 +0: b7 1m 5m 1m",
            "+10MAJOR: 1 5 5 1 +0: 5m 1m 5m 1m", "+0MAJOR: 1 1 5 1 +0: b7 1m 5m 1m", "b3 b3 2 1m b3 b7 5m 1m", "+7MINOR: 1m 1m b7 b3 +0: 2 1m 5m 1m", "+3MAJOR: 1 4 5 1 +0: 2 1m 5m 1m",
        ),
        listOf(
            "+7MINOR: 1m 1m 4m 1m +0: 2 1m 5m 1m", "1m 1m b3 b3 b7 1m 5m 1m", "+3MAJOR: 1 1 5 5 +0: b7 1m 5m 1m", "+0MAJOR: 1 1 4 1 +0: 1m 2 5m 1m",
        ),
        listOf("1m 2 5m 1m", "1m 1m 5m 1m", "1m b7 5m 1m", "1m 1m.2 5m 1m"),
        listOf("+0MAJOR: 1 5.1 +0: 5m 1m", "+10MAJOR: 1 4.1 +0: 5m 1m", "+7MINOR: 1m 4m.1m +0: 5m 1m", "b3 b7 5m 1m"),
    )
    private val majorBook = Book(
        listOf(
            "1 1 1 5 5 5 5 1", "1 1 4 1 1 4 5 1", "1 4 1 5 1 4 5 1", "1 1 5 1 4 1 5 1", "1 6m 2m 5 1 4 5 1", "1 1 4 4 1 1 5 1", "1 5 1 4 1 2m 5 1", "1 1 1 4 5 5 5 1", "1 4 5 1 6m 2m 5 1", "1 5 6m 3m 4 1 5 1", "1 1 2m 5 5 1 4.5 1", "1 1 6m 6m 2m 5 5 1",
        ),
        listOf(
            "+9MINOR: 1m 5 1m 1m +0: 4 1 5 1", "4 4 1 1 2m 1 5 1", "+7MAJOR: 1 5 1 1 +0: 4 1 5 1", "5 5 1 1 4 1 5 1", "+9MINOR: 1m 4m 5 1m +0: 2m 1 5 1", "4 5 1 6m 4 1 5 1",
            "6m 6m 3m 3m 4 1 5 1", "+5MAJOR: 1 5 1 1 +0: 5 1 2m.5 1", "2m 5 1 6m 2m 5 5 1", "+9MINOR: 1m 1m 5 1m +0: 4 5 5 1",
        ),
        listOf(
            "+9MINOR: 1m 4m 5 1m +0: 4 1 5 1", "4 1 4 1 2m 1 5 1", "6m 3m 4 1 4 1 5 1", "4 4 1 6m 2m 1 5 1", "+5MAJOR: 1 1 5 1 +0: 4 1 5 1",
        ),
        listOf("1 4 5 1", "1 1 5 1", "1 6m 2m.5 1", "1 4.1 5 1"),
        listOf("+9MINOR: 1m 5.1m +0: 4.5 1", "4 1 5 1", "6m 4 5 1", "+7MAJOR: 1 5.1 +0: 5 1"),
    )
    private val malach = Book(
        listOf("1 1 b7 1 4 1 5 1", "1 1 5m 1 1 4 5 1", "1 17 4 1 1 2m 5 1", "1 1 4 1 b7 1 5 1", "1 5m 4 1 b7 1 5 1", "1 1 b7 b7 4 1 5 1", "1 b7 1 5m 17 4 5 1", "1 2m 5m 1 4 1 2m.5 1", "1 1 17 4 b7 4 5 1"),
        listOf("+5MAJOR: 1 5 1 1 +0: b7 1 5 1", "4 4 1 1 b7 1 5 1", "+2MINOR: 1m 5 1m 1m +0: 4 1 5 1", "+5MAJOR: 1 1 4 1 +0: 5m 1 5 1", "b7 4 1 1 b7 4 5 1", "+9MINOR: 1m 1m 5 1m +0: b7 1 5 1", "5m 17 4 4 b7 1 5 1"),
        listOf("+7MINOR: 1m 1m 4m 1m +0: 4 1 5 1", "+5MAJOR: 1 1 5 1 +0: b7 1 5 1", "17 4 17 4 b7 1 5 1", "+9MINOR: 1m 4m 5 1m +0: 4 1 5 1"),
        listOf("1 b7 5 1", "1 4 5 1", "1 17.4 5 1", "1 5m.4 5 1"),
        listOf("+5MAJOR: 1 5.1 +0: 5 1", "4 1 5 1", "b7 4 5 1", "+2MINOR: 1m 5.1m +0: 5 1"),
    )
    private val phrygian = Book(
        listOf("1m 1m b7m 1m 4m 1m b7m 1m", "1m b2 1m b7m 1m 4m b7m 1m", "1m 1m b2 1m 4m 1m b2 1m"),
        listOf("+3MAJOR: 1 5 1 1 +0: 4m 1m b7m 1m", "4m 4m 1m 1m b2 1m b7m 1m"),
        listOf("b6 b6 b3 b3 4m 1m b2 1m", "+5MINOR: 1m 1m b7 b3 +0: b2 1m b7m 1m"),
        listOf("1m b2 b7m 1m", "1m 4m b2 1m"), listOf("4m b3 b2 1m", "b6 b3 b7m 1m"),
    )
    /** Four chords going round, for wedding pop. Bars seven and eight still close. */
    private val popMinor = listOf("1m b6 b3 b7 1m b6 5 1m", "1m b7 b6 5 1m b7 5 1m", "1m 4m b7 b3 b6 4m 5 1m", "1m b3 b7 4m 1m b6 5 1m", "1m 1m b6 b7 1m b6 b7 1m")
    private val popMinorB = listOf("b6 b7 1m 1m b6 b7 5 1m", "b3 b7 4m 1m b3 b7 5 1m", "b6 b3 b7 1m b6 4m 5 1m", "4m b7 b3 b6 4m b6 5 1m")
    private val popMajor = listOf("1 5 6m 4 1 4 5 1", "1 3m 4 5 6m 4 5 1", "1 6m 4 5 1 2m 5 1", "1 1 4 5 6m 4 5 1")
    private val popMajorB = listOf("4 5 1 6m 4 2m 5 1", "6m 4 1 5 6m 4 5 1", "4 1 5 6m 4 1 5 1")

    fun choices(mode: Shteyger, letter: Char, bars: Int, pop: Boolean): List<String> {
        if (pop && bars == 8 && (mode == Shteyger.MINOR || mode == Shteyger.HARMONIC || mode == Shteyger.DORIAN || mode == Shteyger.MAGEN_AVOT)) return if (letter == 'A') popMinor else popMinorB
        if (pop && bars == 8 && mode == Shteyger.MAJOR) return if (letter == 'A') popMajor else popMajorB
        val b = when (mode) {
            Shteyger.MINOR, Shteyger.HARMONIC -> minor
            Shteyger.MAGEN_AVOT, Shteyger.DORIAN -> natural
            Shteyger.FREYGISH -> freygish
            Shteyger.MI_SHEBERACH -> misheberach
            Shteyger.MAJOR -> majorBook
            Shteyger.MALACH -> malach
            Shteyger.PHRYGIAN -> phrygian
        }
        return if (bars == 4) (if (letter == 'A') b.short else b.shortB) else when (letter) { 'A' -> b.a; 'B' -> b.b; else -> b.c }
    }
    val everything: List<Pair<Shteyger, String>> get() = Shteyger.entries.flatMap { m -> "ABC".flatMap { l -> listOf(4, 8).flatMap { n -> listOf(false, true).flatMap { p -> choices(m, l, n, p).map { m to it } } } } }

    /** Ways to walk home: degrees of the bar before the final tonic, by number of notes. The tonic itself follows. */
    fun closes(mode: Shteyger, notes: Int): List<IntArray> = (when (mode) {
        Shteyger.FREYGISH, Shteyger.PHRYGIAN -> freygishCloses
        Shteyger.MI_SHEBERACH -> sheberachCloses
        Shteyger.MAJOR, Shteyger.MALACH -> majorCloses
        Shteyger.MAGEN_AVOT, Shteyger.DORIAN -> naturalCloses
        else -> minorCloses
    })[notes.coerceIn(1, 8)]

    private fun book(vararg s: String): List<List<IntArray>> {
        val all = s.flatMap { it.split(',') }.map { p -> p.trim().split(' ').map { it.toInt() }.toIntArray() }
        return List(9) { n -> all.filter { it.size == n }.also { check(n == 0 || it.isNotEmpty()) { "no close of $n" } } }
    }
    private val freygishCloses = book(
        "1, -1", "2 1, 1 -1, 3 1", "3 2 1, 2 1 -1, 1 2 1, 4 3 1, -3 -2 -1", "4 3 2 1, 3 2 1 -1, 2 3 2 1, 1 2 1 -1, 3 3 2 1, 5 4 3 1, 4 2 1 -1",
        "4 3 2 2 1, 2 3 2 1 1, 3 4 3 2 1, 1 2 3 2 1, 2 2 1 -1 1", "4 3 2 3 2 1, 2 3 4 3 2 1, 5 4 3 2 1 -1, 1 1 2 3 2 1, 3 2 3 2 1 -1",
        "4 5 4 3 2 1 1, 2 3 4 3 2 1 -1", "4 5 4 3 2 3 2 1, 6 5 4 3 4 3 2 1, 2 3 4 3 2 1 0 -1, 3 3 4 3 2 2 1 -1",
    )
    private val minorCloses = book(
        "1, -1", "2 1, 1 -1, 4 1", "3 2 1, 2 1 -1, 1 2 1, 0 1 -1, 4 3 1", "4 3 2 1, 2 1 0 -1, 3 2 1 -1, 1 2 1 -1, 4 4 3 1, 1 3 2 1, 5 4 3 1",
        "4 3 2 2 1, 1 1 2 1 -1, 3 4 3 2 1, 4 5 4 3 1, 1 0 -1 0 1", "4 3 2 3 2 1, 2 3 4 3 2 1, 5 4 3 2 1 -1, 1 2 3 2 1 -1, 4 4 5 4 3 1",
        "4 5 4 3 2 1 -1, 1 2 3 4 3 2 1", "4 5 4 3 2 3 2 1, 6 5 4 3 4 3 2 1, 1 2 3 4 3 2 1 -1, 4 3 2 1 2 1 0 -1",
    )
    private val naturalCloses = book(
        "1, -1", "2 1, 1 -1, 3 1", "3 2 1, 2 1 -1, 1 2 1, 4 3 1", "4 3 2 1, 3 2 1 -1, 2 3 2 1, 3 3 2 1, 1 2 1 -1, -3 -2 -1 -1",
        "4 3 2 2 1, 2 3 2 1 -1, 3 4 3 2 1", "4 3 2 3 2 1, 2 3 4 3 2 1, 3 2 1 2 1 -1", "4 5 4 3 2 1 1, 2 3 4 3 2 1 -1", "4 5 4 3 2 3 2 1, 3 4 3 2 1 2 1 -1",
    )
    private val sheberachCloses = book(
        "1, -1", "2 1, 1 -1, 4 1", "3 2 1, 2 1 -1, 4 2 1", "4 3 2 1, 2 3 2 1, 2 1 0 -1, 4 4 2 1, 3 3 2 1",
        "4 3 2 2 1, 3 4 3 2 1, 2 2 1 0 -1", "4 3 2 3 2 1, 2 3 4 3 2 1, 5 4 3 2 1 -1, 4 4 3 2 2 1", "4 5 4 3 2 1 1, 2 3 4 3 2 1 -1", "4 5 4 3 2 3 2 1, 6 5 4 3 4 3 2 1, 4 3 2 1 2 1 0 -1",
    )
    private val majorCloses = book(
        "1, -1", "2 1, 1 -1, 4 1", "3 2 1, 2 1 -1, 1 2 1, 4 3 1, -3 -2 -1", "4 3 2 1, 2 1 0 -1, 1 2 1 -1, 4 4 3 1, -3 -3 -2 -1, 4 5 4 1",
        "4 3 2 2 1, 3 4 3 2 1, 1 1 2 1 -1, 4 5 4 3 1", "4 3 2 3 2 1, 2 3 4 3 2 1, 1 2 3 2 1 -1, 4 4 5 4 3 1", "4 5 4 3 2 1 -1, 1 2 3 4 3 2 1", "4 5 4 3 2 3 2 1, 1 2 3 4 3 2 1 -1, 4 3 2 1 2 1 0 -1",
    )
}
