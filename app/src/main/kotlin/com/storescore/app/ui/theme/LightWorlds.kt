package com.storescore.app.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.storescore.app.R
import com.storescore.engine.model.StyleCategory

/** Four colours make one light. By night a lamp on a dark wall, by day the sun on plaster. */
@Immutable
class LightPalette internal constructor(
    /** The wall where no light falls. */
    val shade: Color,
    /** The light close to its window. */
    val light: Color,
    /** The same light far away, and its warm edges. */
    val glow: Color,
    /** By night the wall next to the light; by day the clean plaster that text stands on. */
    val bounce: Color,
)

/**
 * Every genre has a window of its own, whose light falls into the shop. The window decides shapes and colours of all pictures of the genre,
 * and of the room around them.
 */
@Immutable
class LightWorld internal constructor(
    /** Chooses the special effects in the light program: water, curtain folds, coloured panes. */
    internal val kind: Int,
    /** The window as a distance field, made by docs/design/windows.py. */
    @DrawableRes internal val window: Int,
    val night: LightPalette,
    val day: LightPalette,
)

val StyleCategory.world: LightWorld get() = Worlds[ordinal]

private fun world(kind: Int, window: Int, vararg c: Long) = LightWorld(
    kind, window, LightPalette(Color(c[0]), Color(c[1]), Color(c[2]), Color(c[3])), LightPalette(Color(c[4]), Color(c[5]), Color(c[6]), Color(c[7])),
)

private val Worlds: List<LightWorld> = StyleCategory.entries.map { c ->
    when (c) {
        StyleCategory.CAFE -> world(0, R.drawable.light_cafe, 0xFF151B2A, 0xFFFFC98C, 0xFFF0813F, 0xFF543A3E,
            0xFF8FABE0, 0xFFFFFBEE, 0xFFFFAF55, 0xFFF5F1EA)
        StyleCategory.RETAIL -> world(1, R.drawable.light_retail, 0xFF1D1128, 0xFFFFC2CC, 0xFFF2587E, 0xFF57224A,
            0xFFEE8FA6, 0xFFFFFDFB, 0xFFFFD0B0, 0xFFFCF0EF)
        StyleCategory.SPA -> world(2, R.drawable.light_spa, 0xFF052A33, 0xFFD2FFF2, 0xFF3FC3B4, 0xFF0B4F56,
            0xFF5FC4C4, 0xFFFDFFFC, 0xFFC9F7D8, 0xFFECF8F5)
        StyleCategory.HOTEL -> world(3, R.drawable.light_hotel, 0xFF101C2C, 0xFFFFE2A6, 0xFFDE9A45, 0xFF33404F,
            0xFFD9AE66, 0xFFFFFEF6, 0xFFFFD98C, 0xFFFAF3E4)
        StyleCategory.OFFICE -> world(4, R.drawable.light_office, 0xFF0D2138, 0xFFE9F4FF, 0xFF6FB2EE, 0xFF1E4A70,
            0xFF5C98DA, 0xFFFFFFFF, 0xFFBFE2FF, 0xFFEDF4FA)
        StyleCategory.KIDS -> world(5, R.drawable.light_kids, 0xFF1A2150, 0xFFFFD84D, 0xFFFF6F61, 0xFF34408A,
            0xFF8FB0FF, 0xFFFFC814, 0xFFFF6A55, 0xFFEEF3FF)
        StyleCategory.MIDDLE_EASTERN -> world(6, R.drawable.light_middle_eastern, 0xFF0A1D38, 0xFFFFD59A, 0xFFE8743B, 0xFF1C4C66,
            0xFF46AFC2, 0xFFFFFAE8, 0xFFFFA145, 0xFFF6F2E6)
        StyleCategory.HASIDIC -> world(7, R.drawable.light_hasidic, 0xFF22100E, 0xFFFFE3A8, 0xFFF08A2C, 0xFF642C18,
            0xFFE3A458, 0xFFFFFEF4, 0xFFFFD37E, 0xFFFBF3E3)
        StyleCategory.MEDITERRANEAN -> world(8, R.drawable.light_mediterranean, 0xFF082A56, 0xFFFFF4D2, 0xFFFFC24B, 0xFF155CA0,
            0xFF62AEF5, 0xFFFFFFFB, 0xFFFFE27E, 0xFFEFF6FC)
        StyleCategory.JAZZ -> world(9, R.drawable.light_jazz, 0xFF0D0F2E, 0xFFFFC872, 0xFFD8493E, 0xFF332567,
            0xFF988EE4, 0xFFFFFBEF, 0xFFFFB377, 0xFFF3F0FB)
        StyleCategory.CLASSICAL -> world(10, R.drawable.light_classical, 0xFF2B0B16, 0xFFFFE0CB, 0xFFC4475A, 0xFF6B1A2E,
            0xFFE07F80, 0xFFFFFCF6, 0xFFFFC3A6, 0xFFFBEFEA)
        StyleCategory.LOFI -> world(11, R.drawable.light_lofi, 0xFF281636, 0xFFFFB690, 0xFFF0607A, 0xFF5F2F62,
            0xFFBE8DDA, 0xFFFFFBF5, 0xFFFFB49A, 0xFFF8EFF7)
        StyleCategory.ELECTRONIC -> world(12, R.drawable.light_electronic, 0xFF07112C, 0xFFC4DEFF, 0xFF4C6CFF, 0xFF1C2E84,
            0xFF7F8FF7, 0xFFFFFFFF, 0xFFA9D0FF, 0xFFEFF1FF)
        StyleCategory.ACOUSTIC -> world(13, R.drawable.light_acoustic, 0xFF10261A, 0xFFFAF3AE, 0xFFA4C24A, 0xFF2A522D,
            0xFF7CBB62, 0xFFFFFFF4, 0xFFF0F48C, 0xFFF1F7E8)
        StyleCategory.WORLD -> world(14, R.drawable.light_world, 0xFF2A130C, 0xFFFFD086, 0xFFE0572C, 0xFF742E18,
            0xFFEA8A50, 0xFFFFFCEF, 0xFFFFC67A, 0xFFFCF0E2)
        StyleCategory.SEASONAL -> world(15, R.drawable.light_seasonal, 0xFF0A2130, 0xFFFFE3A0, 0xFFF0564A, 0xFF1C4C52,
            0xFF6DBBC4, 0xFFFFD36A, 0xFFFF7A66, 0xFFEDF6F5)
    }
}
