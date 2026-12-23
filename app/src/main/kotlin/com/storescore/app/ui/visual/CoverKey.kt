package com.storescore.app.ui.visual

import androidx.compose.runtime.Immutable
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleCategory

/** Identity of a cover. The category decides the window, the seed how its light falls. Same key, same picture, always. */
@Immutable
data class CoverKey(val category: StyleCategory, val seed: Long) {
    /** For things known by a stable id, such as a style or a preset. */
    constructor(category: StyleCategory, id: String) : this(category, Rng.derive(0x53746F7265L, id))
}
