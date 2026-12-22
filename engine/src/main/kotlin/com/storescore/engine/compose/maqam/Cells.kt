package com.storescore.engine.compose.maqam

import com.storescore.engine.model.Rng

/**
 * Rhythm of the tune, one unit at a time, one sign per eighth: x a note, - hold it, . rest, d two sixteenths, h hold and a sixteenth at the end.
 * A unit is as long as a singer's half phrase: one bar of four, two of two, half a bar of eight, a whole samai.
 */
internal class Cell(val text: String) {
    val at: DoubleArray; val dur: DoubleArray
    init {
        val a = ArrayList<Double>(); val d = ArrayList<Double>()
        fun close(q: Double) { if (a.isNotEmpty() && d.size < a.size) d.add(q - a.last()) }
        for ((i, c) in text.withIndex()) { val q = i * 0.5; when (c) {
            'x' -> { close(q); a.add(q) }
            'd' -> { close(q); a.add(q); close(q + 0.25); a.add(q + 0.25) }
            'h' -> { close(q + 0.25); a.add(q + 0.25) }
            '.' -> close(q)
            else -> {}
        } }
        close(text.length * 0.5)
        at = a.toDoubleArray(); dur = d.toDoubleArray()
    }
    val size get() = at.size
    /** Strokes of the drum it meets, less those it passes over in silence or holds across. */
    fun with(accents: String): Int { var x = 0; for (k in accents.indices) if (accents[k] == 'x' && k < text.length) x += if (text[k] == 'x' || text[k] == 'd') 1 else if (text[k] == '-' || k == 0) 0 else -1; return x }
    val quarters get() = text.length * 0.5
}

/** What a meter offers the tune: cells to speak in, cells to end with, and how much weight each eighth carries. */
internal class Metre(val eighths: Int, body: String, end: String, weight: String) {
    val body = body.trim().split(" ").map { Cell(it) }
    /** The last note is where the phrase lands; after it there is room for an answer. */
    val end = end.trim().split(" ").map { Cell(it) }
    val upbeat = this.body.filter { it.at[0] > 0 }.ifEmpty { this.body }; val onbeat = this.body.filter { it.at[0] == 0.0 }.ifEmpty { this.body }
    /** Few and long notes, with room after them. */
    val hold = run { val h = (eighths + 1) / 2; val r = eighths - h
        listOf("x" + "-".repeat(h - 1) + ".".repeat(r), "x" + "-".repeat(eighths - 1), "x-" + "x" + "-".repeat(maxOf(0, h - 3)) + ".".repeat(eighths - maxOf(3, h)), "xxx" + "-".repeat(maxOf(0, h - 2)) + ".".repeat(maxOf(0, eighths - 3 - maxOf(0, h - 2))), "x" + "-".repeat(h - 1) + "x" + "-".repeat(maxOf(0, r - 1)))
            .filter { it.length == eighths }.distinct().map { Cell(it) } }
    private val weights = weight.map { it - '0' }.toIntArray()
    fun weight(q: Double): Int { val e = q * 2; val i = e.toInt(); return if (e - i > 0.1) 0 else weights[i % weights.size] }
    init { for (c in this.body + this.end) require(c.text.length == eighths) { "${c.text} in $eighths" } }
}

internal object Cells {
    private val four = Metre(8,
        "x-xxx-x- xxxxx-x- .xxxx-x- x-x-xxx- x--xx-x- xxx-xxx- x-dxx-x- x-xxxxx- .xxxxxx- xxxxxxx- dxdxx-x- x-xxxxxx xxxxxxxx x---x-x- x-x-x-x- x-x-xx-x xdx-xdx- xh.xx-x- x-xhx-x- xdxdxdx- ddx-xxx- dddxx-x- .xx-xxx- x--xxxx- xx-xx-x- xxx-x-xx x---xxx- .x-xx-x- x-dxxdx- ddddx-x- dxdxdxdx x---xxx- x-xx---x x--dx-x- x---x-xx .-xxx-x- ..xxx-x- .xxx-xx- ..x-xxxx .-x-xxx- ...xxxx- x-xx--x- xx-x--x- x--x--x- .xxx--x- ..xxxxxx .-xx-xx- .x--xxx- ..dxx-x- .-x-x-xx x-x--xx- xxxx--x-",
        "xxx-x--- xxxxx--- .xxxx--- x-x-x--- dxxxx--- x-xxx--- xdxxx--- x-xxxx-- xxxxxxx. x--xx--- x---x--- x-dxx--- .xx-x--- xxxxx-x- x------- dxdxx--- xhxxx--- xx-xx--- xx-x---- x-x----- xxxx--.. x-xxx-x- .x-xxx-- xxxx-xx- .-xxx--- ..xxx--- .xxx-x-- x--x---- xxx--... ..xx-x-- x-xx--.. .-xxxx-- xxxxxx--", "91426252")
    // 3 + 2 + 2 + 3, with the weight where samai thaqil has its strokes
    private val ten = Metre(10,
        "x-xx-x-x-x xxxx-x-xxx x--x-xxx-x x-xx-xxx-- xxxx-xxx-x x-xxxxxx-x x-xxxx-x-- xxxxxxxx-- x--x-x-x-- xxxx-x-x-- x-dxxx-xxx x-xdxx-x-- xxxxxxxxxx .xxx-xxx-x x--xxx-xxx x-xxxx-xxx x--x---x-x x-xx---xxx x---xxxx-- x-x-x-xxx- x--dx-x-x- .-xxx-x-xx ..x-xxx-x- ...xx-xxx- .xxxx-x-x- .-x-xxx-x- ..xxxx-xx- x--x-xx-x- .xx-x---xx",
        "x-xx-x---- xxxx-x---- xxxxxxxx-- x-xxxx-x-- x--x-x---- .xxxxx---- xxxxxx---- x-dxxx---- x--x-x-x-- xxxx-x-x-- xxx-x----. .-xxx-x--- ..xxxxx--- xx-x-x---- x-xxx----. .xxxx-x---", "9126162624")
    private val nine = Metre(9,
        "x-x-x-xxx x-xxx-x-x xxxxxxx-x x-xxx-xxx x-x-x-x-- xxx-xxx-- x-x-xxx-x x-xxxxx-- xxxxx-xxx x-dxx-x-x xdxdxdx-- .-x-x-xxx ..xxx-xxx .xxx--xxx x-xx--xxx .-xxx-x-x",
        "x-xxx-x-- xxxxxxx-- x-x-x-x-- xxx-x---- x-xxx---- xxxxx---- xxx-xx--- .-x-xx--- xx-x-x--- ..xxx----", "915151534")
    private val six = Metre(6,
        "xxxxxx x-xx-x x-xxxx xxxx-x x--x-x xxxx-- x-xx-- x--xxx xxxxx- .xxx-x x-x-x- xdxx-x dxxx-- ..xxxx .xx-xx .-xxxx x-x--x ...xxx .xxx--", "xxxx-- x-xx-- x----- x--x-- xxxxx- xdxx-- x-xx-- xx-x-- .xxx-- ..xx-- x--x-- x-x---", "912513")
    private val three = Metre(6, "x-xxx- x-x-xx xxxxx- x---x- x-xxxx x--xxx x-x-x- x-xdx- xxx-x- .xxxx- xhxxx- ..xxx- .-x-xx .x-xx- ..x-xx x--x-- .xxx-x", "x-x--- xxx--- x----- xxxxx- .xx--- x--xx- xdx--- xx---- .xxx-- ..xx-- x-xx-- xxxx--", "914242")
    private val seven = Metre(7, "x-xx-x- xxxx-x- x--x-xx xxxxxxx x-xx-xx x-xxxxx x--xxx- xxxx-xx x--x-x- .-xx-x- ..xxxx- .xx-xxx x-x--x- ..x-x-x", "x-xx--- xxxx--- x--x--- xxxxxx- x-xxxx- x--x-x- xx-x--- .xxx--- ..xx--- x-x-x--", "9125151")

    private val pairs = java.util.concurrent.ConcurrentHashMap<Int, Metre>()

    fun of(eighths: Int, ternary: Boolean): Metre = when (eighths) {
        8 -> four; 10 -> ten; 9 -> nine; 7 -> seven
        6 -> if (ternary) six else three
        12 -> pairs.getOrPut(if (ternary) 12 else 112) { joined(if (ternary) listOf(six, six) else listOf(three, three)) }
        18 -> pairs.getOrPut(18) { joined(listOf(four, ten)) }
        else -> pairs.getOrPut(1000 + eighths) { joined(generateSequence(eighths) { it - 2 }.takeWhile { it > 0 }.map { small(minOf(2, it)) }.toList()) }
    }

    private fun small(n: Int) = Metre(n, if (n == 1) "x" else "x- xx", if (n == 1) "x" else "x-", if (n == 1) "3" else "52")

    /** Longer units out of shorter ones; a landing gets the whole second half to ring. */
    private fun joined(parts: List<Metre>): Metre {
        val rng = Rng(77)
        val body = LinkedHashSet<String>(); val end = LinkedHashSet<String>()
        repeat(60) { if (body.size < 24) body.add(parts.joinToString("") { rng.pick(it.body).text }) }
        repeat(40) { if (end.size < 12) end.add(parts.withIndex().joinToString("") { (i, p) -> if (i < parts.size - 1) rng.pick(p.body).text else rng.pick(p.end).text }) }
        val w = parts.joinToString("") { p -> (0 until p.eighths).joinToString("") { p.weight(it * 0.5).toString() } }
        return Metre(parts.sumOf { it.eighths }, body.joinToString(" "), end.joinToString(" "), w)
    }
}
