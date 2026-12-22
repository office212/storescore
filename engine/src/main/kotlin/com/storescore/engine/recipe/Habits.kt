package com.storescore.engine.recipe

import com.storescore.engine.model.*

/**
 * What goes together, learnt from the catalog: which accompaniments its arrangers use with a rhythm, which harmony with a scale, how fast a
 * dance is taken. Whatever a listener combines is brought in line with that instead of with a second, hand-kept set of rules.
 */
internal class Habits(styles: List<StyleSpec>) {
    /** Share of the styles with a given [K] that use a given [V]. */
    class Share<K, V>(styles: List<StyleSpec>, key: (StyleSpec) -> K, value: (StyleSpec) -> V) {
        private val table: Map<K, Map<V, Float>> = styles.groupBy(key).mapValues { (_, l) -> l.groupingBy(value).eachCount().mapValues { it.value / l.size.toFloat() } }
        fun of(k: K, v: V): Float = table[k]?.get(v) ?: 0f
        fun known(k: K): Map<V, Float> = table[k].orEmpty()
    }

    /** One quality of a style against everything it should agree with. */
    inner class Fit<V>(styles: List<StyleSpec>, value: (StyleSpec) -> V) {
        val category = Share(styles, { it.category }, value)
        val harmony = Share(styles, { it.harmony }, value)
        val rhythm = Share(styles, { it.rhythm }, value)
    }

    val melody = Fit(styles) { it.melody }
    val form = Fit(styles) { it.form }
    val accomp = Fit(styles) { it.accomp }
    val bass = Fit(styles) { it.bass }
    val rhythms = Share(styles, { it.category }, { it.rhythm })
    val rhythmsByHarmony = Share(styles, { it.harmony }, { it.rhythm })
    val harmony = Share(styles, { it.scale }, { it.harmony })
    val harmonyByCategory = Share(styles, { it.category }, { it.harmony })
    val scalesByHarmony = Share(styles, { it.harmony }, { it.scale })
    val scales = Share(styles, { it.category }, { it.scale })
    val swing: Map<RhythmId, Float> = styles.groupBy { it.rhythm }.mapValues { (_, l) -> l.map { it.swing }.average().toFloat() }
    /** The tempi at which a rhythm is usually played, extremes left out. */
    val tempo: Map<RhythmId, IntRange> = styles.groupBy { it.rhythm }.mapValues { (_, l) ->
        val m = l.map { (it.bpmLow + it.bpmHigh) / 2 }.sorted()
        m[m.size / 10]..m[m.size - 1 - m.size / 10]
    }
}

internal val RhythmId.still get() = this == RhythmId.NONE || this == RhythmId.NONE_3 || this == RhythmId.RUBATO
/** Three beats, felt or real: decides which accompaniment and which substitute rhythm fits. */
internal val RhythmId.inThree get() = beats == 3 || unit == 8 && beats % 3 == 0 && this != RhythmId.KARSILAMA
/** Hand-drum rhythms, whose main player is a darbuka or frame drum rather than a kit. */
internal val RhythmId.eastern get() = this in RhythmId.MAQSUM..RhythmId.FRAME_DRUM_SLOW || this == RhythmId.YEMENITE_STEP
