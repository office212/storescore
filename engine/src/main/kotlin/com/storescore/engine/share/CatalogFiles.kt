package com.storescore.engine.share

import com.storescore.engine.catalog.Mood
import com.storescore.engine.catalog.MusicTerms
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.synth.SynthBank

/** The catalog as text, for assistants that read the repository and run nothing: skills/storescore/catalog. Written by `cli catalog`, and a test keeps it up to date. */
object CatalogFiles {
    private const val NOTE = "Written by `./gradlew :engine:cli --args=\"catalog <folder>\"`; do not edit by hand.\n"

    /** Name of the file to its text. */
    fun all(): Map<String, String> = mapOf("styles.md" to styles(), "instruments.md" to instruments(), "options.md" to options(), "families.md" to "# Families of styles\n\n$NOTE\n${families()}\n")

    /** Every family by its id: short enough for the README, where an assistant finds it first. */
    fun families(): String = StyleCategory.entries.joinToString("\n") { c -> "- ${c.title.en}: " + Styles.all.filter { it.category == c }.map { it.id.substringBefore('_') }.distinct().joinToString(" ") { "`$it`" } }

    private fun styles() = buildString {
        val groups = Styles.all.groupBy { it.id.substringBefore('_') }
        append("# Styles\n\n$NOTE\n")
        append("${Styles.all.size} styles in ${groups.size} families. Each line: `id` name / Hebrew name; tempo in beats a minute; scale; rhythm; energy from 0 (calm) to 1 (lively); who plays; moods.\n")
        append("Put the `id` behind `style=`. A family has variants, for example with another lead instrument: they are listed under it and are added to the id with `_`. ")
        append("Plain words work as well (`style=calm oud cafe`), and `with=`, `scale=`, `rhythm=`, `bpm=` and `energy=` change any style, so a variant is seldom needed.\n")
        for (c in StyleCategory.entries) {
            val here = groups.values.filter { it[0].category == c }; if (here.isEmpty()) continue
            append("\n## ${c.title.en} / ${c.title.he}\n\n")
            for (g in here) {
                val s = g.firstOrNull { '_' !in it.id } ?: g[0]
                append("- `${s.id}` ${s.name.en} / ${s.name.he}; ${s.bpmLow}-${s.bpmHigh}; ${Link.idOf(s.scale)}; ${Link.idOf(s.rhythm)}; ${"%.2f".format(java.util.Locale.ROOT, s.energy)}; ${s.instruments.values.distinct().joinToString(", ")}")
                val moods = s.tags.mapNotNull { Mood.of(it) }.distinct(); if (moods.isNotEmpty()) append("; ${moods.joinToString(", ") { it.title.en.lowercase() }}")
                append('\n')
                val more = g.filter { it !== s }.map { it.id.substringAfter('_') }; if (more.isNotEmpty()) append("  - ${more.joinToString(" ")}\n")
            }
        }
    }

    private fun instruments() = buildString {
        append("# Instruments\n\n$NOTE\nPut one to eight of them behind `with=`, separated by commas: `with=oud,ney`. Ids, English and Hebrew names all work. Without `with=` the style brings its own players.\n")
        for (c in InstrumentCategory.entries) {
            val here = SynthBank.all.filter { it.category == c }; if (here.isEmpty()) continue
            append("\n## ${c.title.en} / ${c.title.he}\n\n"); here.forEach { append("- `${it.id}` ${it.name.en} / ${it.name.he}\n") }
        }
    }

    private fun options() = buildString {
        append("# Scales, rhythms, ready mixes\n\n$NOTE\n## Scales and modes, for `scale=`\n\n"); ScaleId.entries.forEach { MusicTerms.scale(it).let { t -> append("- `${Link.idOf(it)}` ${t.en} / ${t.he}\n") } }
        append("\n## Rhythms, for `rhythm=`\n\n"); RhythmId.entries.forEach { MusicTerms.rhythm(it).let { t -> append("- `${Link.idOf(it)}` ${t.en} / ${t.he}\n") } }
        append("\n## Ready mixes, for the hours of a day: `day=08:00-morning-cafe,20:00`\n\n"); Presets.all.forEach { append("- `${it.id}` ${it.name.en} / ${it.name.he}\n") }
    }
}
