package com.storescore.engine.share

import com.storescore.engine.catalog.MusicTerms
import com.storescore.engine.catalog.StyleSearch
import com.storescore.engine.catalog.Voices
import com.storescore.engine.model.InstrumentInfo
import com.storescore.engine.model.L10n
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.ScaleId
import com.storescore.engine.synth.SynthBank

/** Finds what somebody means who does not know our ids. */
internal object Naming {
    private class Named<T>(val it: T, val id: List<String>, names: List<L10n>) { val names = names.flatMap { listOf(StyleSearch.normalize(it.en), StyleSearch.normalize(it.he)) } }

    private val instruments by lazy { SynthBank.all.map { i -> Named(i, words(i.id), listOfNotNull(Voices.known(i.id)?.run { L10n(shortEn, shortHe) }, i.name, Voices.known(i.id)?.run { L10n(en, he) })) } }
    private val scales by lazy { ScaleId.entries.map { Named(it, words(it.name), listOf(MusicTerms.scale(it))) } }
    private val rhythms by lazy { RhythmId.entries.map { Named(it, words(it.name), listOf(MusicTerms.rhythm(it))) } }

    fun instrument(text: String): String? = best(instruments, text)?.id
    fun scale(text: String): ScaleId? = best(scales, text, setOf("maqam", "scale", "mode", "מקאמ", "סולמ"))
    fun rhythm(text: String): RhythmId? = best(rhythms, text, setOf("rhythm", "beat", "מקצב"))

    /** All instruments whose name has these words, the best first. */
    fun instruments(text: String): List<InstrumentInfo> = words(text).let { w -> instruments.map { it to rate(it, w) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first.it } }

    private fun words(text: String) = StyleSearch.normalize(text.replace('_', ' '))

    private fun <T> best(all: List<Named<T>>, text: String, idle: Set<String> = emptySet()): T? {
        val w = words(text).let { w -> w.filter { it !in idle }.ifEmpty { w } }; if (w.isEmpty()) return null
        return all.maxByOrNull { rate(it, w) }?.takeIf { rate(it, w) > 0 }?.it
    }

    /** The id itself, then a whole name, then a name with these words in it, the shorter the better; at last the beginnings of words. */
    private fun rate(n: Named<*>, w: List<String>): Int = when {
        n.id == w -> 1000
        w in n.names -> 900 - n.id.size
        else -> maxOf(n.names.maxOf { name -> part(name, w) }, part(n.id, w))
    }
    private fun part(name: List<String>, w: List<String>): Int =
        if (name.containsAll(w)) 500 - 10 * name.size else if (w.all { q -> q.length > 2 && name.any { it.startsWith(q) } }) 300 - 10 * name.size else 0
}
