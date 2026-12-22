package com.storescore.engine.compose

import com.storescore.engine.model.NoteEvent
import com.storescore.engine.model.Piece
import com.storescore.engine.model.Role
import kotlin.math.ln
import kotlin.math.roundToInt

/** Transposition- and tempo-independent description of the tune, for finding recognisable repeats within and between pieces. */
object Fingerprint {
    /** One token per pair of successive tune notes: interval in quarter tones and the ratio of their spacing to the previous one, coarsely rounded. */
    fun tokens(events: List<NoteEvent>, role: Role = Role.LEAD): IntArray {
        val line = ArrayList<NoteEvent>()
        for (e in events) if (e.role == role) {
            val l = line.lastOrNull()
            // Chords and strums count as their top note.
            if (l != null && e.start - l.start < 1500) { if (e.pitch > l.pitch) line[line.size - 1] = e } else line.add(e)
        }
        if (line.size < 3) return IntArray(0)
        return IntArray(line.size - 2) { i ->
            val a = line[i]; val b = line[i + 1]; val c = line[i + 2]
            val iv = ((c.pitch - b.pitch) * 2).roundToInt().coerceIn(-60, 60)
            val ratio = ((ln((c.start - b.start).toDouble() / (b.start - a.start)) / ln(2.0)) * 1.5).roundToInt().coerceIn(-6, 6)
            (iv + 64) * 16 + ratio + 7
        }
    }

    fun tokens(piece: Piece, role: Role = Role.LEAD, sections: IntRange = piece.sections.indices): IntArray = tokens(sections.flatMap { piece.events(it) }, role)

    fun ngrams(tokens: IntArray, n: Int): List<Long> {
        if (tokens.size < n) return emptyList()
        return List(tokens.size - n + 1) { i -> var h = 1125899906842597L; for (k in i until i + n) h = h * 1000003 + tokens[k]; h }
    }

    fun fingerprint(piece: Piece, n: Int = 6): Set<Long> = ngrams(tokens(piece), n).toHashSet()

    /** Share of the smaller tune's n-grams that also occur in the other one: 0 unrelated, 1 identical. */
    fun overlap(a: Set<Long>, b: Set<Long>): Double = if (a.isEmpty() || b.isEmpty()) 0.0 else a.count { it in b } / minOf(a.size, b.size).toDouble()

    /** Length in notes of the longest passage that occurs twice, note for note, in the same tune. */
    fun longestRepeat(tokens: IntArray, limit: Int = 200): Int {
        var lo = 0; var hi = minOf(limit, tokens.size)
        fun repeats(n: Int): Boolean { if (n == 0) return true; val seen = HashMap<Long, Int>(); ngrams(tokens, n).forEachIndexed { i, h -> val p = seen.putIfAbsent(h, i); if (p != null && i - p >= n) return true }; return false }
        while (lo < hi) { val m = (lo + hi + 1) / 2; if (repeats(m)) lo = m else hi = m - 1 }
        return lo
    }
}
