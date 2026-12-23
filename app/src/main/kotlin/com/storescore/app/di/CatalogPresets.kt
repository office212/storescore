package com.storescore.app.di

import com.storescore.engine.catalog.Presets
import com.storescore.engine.session.PresetSource
import com.storescore.engine.session.WeightedStyle

/** The presets of the catalog, in the form the planner wants. */
object CatalogPresets : PresetSource {
    override fun styles(presetId: String) = Presets.find(presetId)?.styles?.map { WeightedStyle(it.styleId, it.weight.toFloat()) }.orEmpty()
    override val fallbackStyleId: String by lazy { Presets.beginner.first().styles.first().styleId }
}
