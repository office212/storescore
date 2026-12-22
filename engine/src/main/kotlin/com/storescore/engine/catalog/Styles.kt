package com.storescore.engine.catalog

import com.storescore.engine.model.StyleCatalog
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec

/**
 * Every style the app offers. Recipes are written by hand in the Books files; each one lists the ensembles and feels that
 * suit it, and every combination is a complete [StyleSpec] of its own. Tests hold any two of them to at least two audible differences.
 *
 * Tempo convention: bpm counts quarter notes in every meter, see [pulseBpm].
 */
object Styles : StyleCatalog {
    /** Recipes with their variations, in catalog order; the UI can show a family as one card. */
    val families: List<StyleFamily>
    override val all: List<StyleSpec>

    init {
        val specs = ArrayList<StyleSpec>(4096)
        val fams = ArrayList<StyleFamily>(256)
        for (c in StyleCategory.entries) with(CategoryBook(c, specs, fams)) {
            when (c) {
                StyleCategory.CAFE -> cafe()
                StyleCategory.RETAIL -> retail()
                StyleCategory.SPA -> spa()
                StyleCategory.HOTEL -> hotel()
                StyleCategory.OFFICE -> office()
                StyleCategory.KIDS -> kids()
                StyleCategory.MIDDLE_EASTERN -> middleEastern()
                StyleCategory.HASIDIC -> hasidic()
                StyleCategory.MEDITERRANEAN -> mediterranean()
                StyleCategory.JAZZ -> jazz()
                StyleCategory.CLASSICAL -> classical()
                StyleCategory.LOFI -> lofi()
                StyleCategory.ELECTRONIC -> electronic()
                StyleCategory.ACOUSTIC -> acoustic()
                StyleCategory.WORLD -> world()
                StyleCategory.SEASONAL -> seasonal()
            }
        }
        specs.trimToSize()
        all = specs
        families = fams
    }

    private val byId: Map<String, StyleSpec> = HashMap<String, StyleSpec>(all.size * 2).apply { for (s in all) put(s.id, s) }
    private val familyById: Map<String, StyleFamily> = families.associateBy { it.id }
    private val byCategory: Map<StyleCategory, List<StyleSpec>> = all.groupBy { it.category }

    override fun find(id: String): StyleSpec? = byId[id]
    override fun get(id: String): StyleSpec = byId[id] ?: throw NoSuchElementException("Unknown style: $id")

    fun inCategory(category: StyleCategory): List<StyleSpec> = byCategory[category].orEmpty()
    val countByCategory: Map<StyleCategory, Int> = byCategory.mapValues { it.value.size }

    fun family(id: String): StyleFamily? = familyById[id]
    fun familyOf(styleId: String): StyleFamily? = familyById[styleId.substringBefore('_')]

    /** Ranked search; an empty query returns the filtered catalog in its own order. */
    fun search(query: String, hebrew: Boolean = false, filters: StyleFilters = StyleFilters(), limit: Int = Int.MAX_VALUE): List<StyleSpec> =
        StyleSearch.search(query, hebrew, filters, limit)

    /** Builds the search index ahead of the first keystroke. Safe to call from a background thread. */
    fun warmUpSearch() { StyleSearch.search("a", false, StyleFilters(), 1) }
}
