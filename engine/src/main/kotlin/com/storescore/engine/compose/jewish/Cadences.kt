package com.storescore.engine.compose.jewish

/**
 * Ways to come home and ways to stop halfway. A formula is written "degree:length", lengths in eighths of the bar (sixths in triple time),
 * "-" for a rest. The walk home fills the bar before the last; the arrival fills the last bar. A tune never uses one twice.
 */
internal object Cadences {
    class Formula(val text: String, val degrees: IntArray, /** Negative lengths are rests. */ val lengths: IntArray) {
        /** The last two steps, which is what the ear remembers of a cadence. */
        val gait = degrees.takeLast(2).toString()
    }

    private fun f(t: String): Formula {
        val d = ArrayList<Int>(); val l = ArrayList<Int>()
        for (w in t.trim().split(' ')) { val (a, b) = w.split(':'); if (a == "-") l.add(-b.toInt()) else { d.add(a.toInt()); l.add(b.toInt()) } }
        return Formula(t.trim(), d.toIntArray(), l.toIntArray())
    }
    private fun list(vararg s: String) = s.flatMap { it.split(',') }.map(::f)

    // ---- the walk home, four and two to the bar ----
    private val walk8 = list(
        // From above, plain, turned, dotted and in pairs.
        "4:2 3:2 2:2 1:2, 4:1 3:1 2:1 1:1 2:2 1:2, 4:3 3:1 2:3 1:1, 3:3 2:1 1:4, 4:4 3:1 2:1 1:2, 4:1 4:1 3:1 3:1 2:1 2:1 1:2, 4:1 5:1 4:1 3:1 2:1 3:1 1:2, 2:4 1:4",
        "3:2 2:2 1:4, 5:2 4:2 3:2 1:2, 2:2 3:1 2:1 1:4, 4:2 4:1 3:1 2:2 1:2, 7:2 6:1 5:1 4:2 1:2, 1:1 2:1 3:1 2:1 1:4, 1:2 3:2 2:2 1:2",
        // Held second, held fifth and the jump from it.
        "1:6 1:2, 1:3 2:1 1:4, 4:6 4:2, 4:8, 4:4 1:4, 4:6 1:2, 1:8, 1:2 1:2 1:4, 4:2 4:2 4:4",
        // From below.
        "2:2 1:2 -1:4, 1:4 -1:4, -1:4 1:4, -3:2 -3:2 -1:4, -3:2 -1:2 1:4, -3:6 -1:2, -3:4 -3:2 -1:2, 1:3 1:1 -1:4, 2:3 1:1 -1:2 1:2, 1:2 2:1 1:1 -1:4, 2:1 1:1 -1:2 1:2 -1:2, -1:6 -1:2",
        // Broken chord.
        // Down through the octave, from the height of a last strain.
        "8:2 6:2 4:2 1:2, 7:2 4:2 3:2 1:2, 7:1 6:1 5:1 4:1 3:1 2:1 1:2, 8:1 7:1 6:1 5:1 4:2 1:2, 6:2 5:1 4:1 3:2 1:2, 8:3 6:1 4:4, 7:3 6:1 4:2 1:2, 6:6 4:2, 8:4 6:2 4:2, 8:2 7:1 6:1 4:4, 6:1 7:1 6:1 5:1 4:2 1:2, 8:4 4:4, 8:2 8:1 7:1 6:2 4:2, 6:3 5:1 4:3 1:1",
        "4:2 1:2 -1:4, -1:2 1:2 4:4, -1:2 1:2 3:2 1:2, 6:2 5:2 3:2 1:2, 4:4 1:2 -1:2, 1:2 4:2 3:2 1:2, 6:4 4:2 1:2",
    )
    private val walk8Low = list("-3:2 -2:2 -1:4, -3:1 -2:1 -1:2 1:4, -3:3 -2:1 -1:4, -1:4 -2:2 -1:2, -1:2 -2:1 -1:1 1:4")
    /** Freygish leans on the flat second and on the seventh below. */
    private val walk8Freygish = list("4:4 1:3 -1:1, 3:2 2:2 1:2 -1:2, 3:4 2:2 1:2, 2:2 1:2 2:2 1:2, 3:1 2:1 1:1 2:1 1:2 -1:2, 1:6 -1:2, 3:3 2:1 1:3 -1:1, 3:6 1:2, 3:8, 3:2 1:2 -1:4, 2:1 1:1 2:1 1:1 2:2 1:2, 3:2 3:2 2:1 1:1 -1:2, 5:3 4:1 3:2 1:2")
    /** Mi Sheberach sighs from the raised fourth. */
    private val walk8Sheberach = list("3:4 2:2 1:2, 3:3 2:1 3:3 2:1, 4:1 3:1 2:1 3:1 2:2 1:2, 3:1 2:1 3:1 2:1 1:4, 4:4 3:2 2:2, 5:1 4:1 3:1 2:1 3:2 1:2, 4:2 2:2 1:4, 3:2 4:1 3:1 2:2 1:2")

    private val walk6 = list(
        "4:2 3:2 1:2, 4:2 2:2 1:2, 3:2 2:2 1:2, 4:1 3:1 2:2 1:2, 4:4 3:1 1:1, 4:3 3:1 2:1 1:1, 2:4 1:2, 1:1 2:1 3:1 2:1 1:2, 5:2 4:2 1:2, 4:1 3:1 2:1 1:1 2:1 1:1, 1:2 3:2 1:2",
        "1:6, 1:4 1:2, 4:6, 4:4 1:2, 4:4 4:2, 1:3 2:1 1:2, 1:2 2:2 1:2, 1:2 1:2 1:2, 4:2 4:2 1:2",
        "1:4 -1:2, 2:2 1:2 -1:2, -3:2 -1:2 1:2, -1:4 1:2, -3:4 -1:2, 2:1 1:1 -1:2 1:2, 1:3 1:1 -1:2, -3:2 -3:2 -1:2",
        "4:2 1:2 -1:2, -1:2 1:2 4:2, 6:2 3:2 1:2, 6:2 4:2 1:2, 7:2 4:2 1:2",
        "8:2 6:2 4:2, 7:2 6:1 5:1 4:2, 8:4 4:2, 6:4 4:2, 6:1 5:1 4:2 1:2, 8:2 6:2 3:2, 7:1 6:1 5:1 4:1 2:1 1:1, 8:3 6:3, 8:2 6:1 4:3, 7:2 6:1 5:1 4:1 1:1, 6:2 5:1 4:3",
        // Two threes to the bar.
        "4:3 1:3, 1:3 -1:3, 2:2 1:1 -1:3, 3:2 2:1 1:3, 4:2 3:1 2:2 1:1, 1:2 2:1 1:3, -3:2 -3:1 -1:3, 4:1 3:1 2:1 1:3, 4:3 2:2 1:1, 2:1 1:1 2:1 1:3, 1:5 1:1, 4:5 4:1, 4:2 4:1 1:3, -1:3 1:3, 6:2 5:1 3:2 1:1",
    )
    private val walk6Low = list("-3:2 -2:2 -1:2, -1:3 -2:1 -1:2, -3:1 -2:1 -1:4, -3:2 -2:1 -1:3, -3:3 -2:1 -1:2")
    private val walk6Freygish = list("3:4 1:2, 3:2 1:2 -1:2, 2:2 1:2 -1:2, 1:5 -1:1, 3:3 2:1 1:2, 3:6, 2:1 1:1 2:2 1:2, 3:3 2:2 1:1, 2:2 1:1 2:2 1:1, 5:2 3:2 1:2")
    private val walk6Sheberach = list("3:4 2:2, 3:3 2:1 1:2, 4:2 3:1 2:1 1:2, 3:1 2:1 3:1 2:1 1:2, 3:3 2:2 1:1, 3:2 2:1 1:3, 4:1 3:1 2:4")

    /** Said twice, the second time for the walls: both bars go from dominant to tonic. */
    private val echo8 = list("2:2 1:2 0:4, 4:1 3:1 2:1 1:1 0:4, 1:2 -1:2 0:4, 2:1 1:1 -1:2 0:4, 1:3 1:1 0:4, 4:2 1:2 0:4, 1:2 2:1 1:1 0:4, -1:2 1:2 0:4")
    private val echo6 = list("2:2 1:1 0:3, 1:1 2:1 1:1 0:3, 4:1 2:1 1:1 0:3, -1:2 1:1 0:3")

    // ---- arrival ----
    private val home8 = list("0:6 -:2, 0:8, 0:4 -:4, 1:2 0:6, 2:1 1:1 0:6")
    private val homeDance8 = list("0:4 -:4, 0:2 0:2 0:4, 0:2 0:2 0:2 -:2, 0:4 0:4, 0:2 -3:2 0:4, 0:3 0:1 0:4, 0:2 4:2 0:4, 0:1 1:1 0:2 0:4, 0:6 -:2, 0:2 0:1 0:1 0:4")
    private val home6 = list("0:6, 0:5 -:1, 0:4 -:2, 1:2 0:4, 2:1 1:1 0:4")
    private val homeDance6 = list("0:4 -:2, 0:2 0:2 -:2, 0:2 -3:2 0:2, 0:5 -:1, 0:2 0:4")
    private val homeThree = list("0:6, 0:5 -:1, 0:3 -:3, 1:1 0:5, 0:3 0:3")

    // ---- half closes, counted from the tone they stop on ----
    private val half8 = list("0:8, 0:6 -:2, 2:1 1:1 0:6, 1:2 0:6, -2:2 -1:2 0:4, -1:1 -2:1 -1:2 0:4, 0:2 0:2 0:4, 0:4 0:4, 0:2 1:1 0:1 0:4, 3:1 2:1 1:2 0:4, 0:4 -:4, -3:2 -1:2 0:4, 1:3 -1:1 0:4, 2:2 1:2 0:4, 0:1 1:1 0:6, -2:4 0:4, 1:1 2:1 1:1 0:5, 0:3 1:1 0:4, 0:1 -1:1 0:2 0:4, 4:2 2:2 0:4")
    private val half6 = list("0:6, 0:5 -:1, 1:2 0:4, 2:1 1:1 0:4, -2:1 -1:1 0:4, 0:2 0:4, -1:2 0:4, 0:4 -:2, 1:1 0:5, 2:2 0:4, 0:1 1:1 0:4")
    private val halfThree = list("0:6, 0:5 -:1, 2:1 1:1 0:4, 2:1 1:1 1:1 0:3, 0:2 1:1 0:3, 1:2 -1:1 0:3, 0:3 0:3, -2:1 -1:1 -1:1 0:3, 0:3 -:3, 3:1 2:1 1:1 0:3")

    fun walks(m: Shteyger, meter: Meter): List<Formula> {
        val six = meter.units == 6
        val low = m == Shteyger.MAJOR || m == Shteyger.MALACH || m == Shteyger.FREYGISH || m == Shteyger.PHRYGIAN || m == Shteyger.MAGEN_AVOT || m == Shteyger.DORIAN
        val all = (if (six) walk6 else walk8) + (if (low) (if (six) walk6Low else walk8Low) else emptyList()) + when (m) {
            Shteyger.FREYGISH, Shteyger.PHRYGIAN -> if (six) walk6Freygish else walk8Freygish
            Shteyger.MI_SHEBERACH -> if (six) walk6Sheberach else walk8Sheberach
            else -> emptyList()
        }
        return threes(all, meter)
    }
    fun echoes(meter: Meter): List<Formula> = when { meter.units == 8 && meter.groups.size == 2 -> echo8; meter.units == 6 && meter.groups[0] == 3 -> echo6; else -> emptyList() }
    fun homes(meter: Meter, dance: Boolean): List<Formula> = when { meter.units != 6 -> if (dance) homeDance8 else home8; meter.groups[0] == 3 -> homeThree; else -> if (dance) homeDance6 else home6 }
    fun halves(meter: Meter): List<Formula> = when { meter.units != 6 -> half8; meter.groups[0] == 3 -> halfThree; else -> half6 }

    /** In two threes something has to fall on the second one. In a bar of three beats nothing should pretend there are two. */
    private fun threes(l: List<Formula>, m: Meter): List<Formula> {
        if (m.units != 6) return l
        val two = m.groups[0] == 3
        return l.filter { x -> var at = 0; var third = false; for (u in x.lengths) { if (at == 3) third = true; at += Math.abs(u) }; if (two) third || x.lengths.size == 1 else !third || x.lengths.size >= 4 }
    }
    val everything get() = listOf(walk8, walk8Low, walk8Freygish, walk8Sheberach, home8, homeDance8, half8, echo8).flatten().map { it to 8 } + listOf(walk6, walk6Low, walk6Freygish, walk6Sheberach, home6, homeDance6, homeThree, half6, halfThree, echo6).flatten().map { it to 6 }
}
