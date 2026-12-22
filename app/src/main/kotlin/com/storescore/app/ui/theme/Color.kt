package com.storescore.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.storescore.engine.model.StyleCategory

/** Semantic colours. Components read these, never a hex value. */
@Immutable
data class StoreColors(
    val isDark: Boolean,
    val isCounter: Boolean,
    /** The wall: behind everything. */
    val background: Color,
    /** Panels on the wall. */
    val surface: Color,
    /** Sheets, dialogs, the mini player: things above the cards. */
    val raised: Color,
    /** Recessed parts: search field, slider groove, unselected chips. */
    val recessed: Color,
    val ink: Color,
    val inkMuted: Color,
    /** Hairline between pieces. Decorative only. */
    val seam: Color,
    /** Edge of an interactive control, at least 3:1 on background. */
    val edge: Color,
    val primary: Color,
    val onPrimary: Color,
    /** Something the light falls on: chosen rows, the block that plays now. */
    val primarySoft: Color,
    val onPrimarySoft: Color,
    /** The light of the room as text or icon: "now", playing, favourites. */
    val accent: Color,
    /** The light itself, for lines and marks. Not for text. */
    val metal: Color,
    val warning: Color,
    val warningSoft: Color,
    val onWarningSoft: Color,
    val danger: Color,
    val onDanger: Color,
    val success: Color,
    val scrim: Color,
)

/** Contrast as WCAG measures it. */
internal fun contrast(a: Color, b: Color): Float { val x = a.luminance() + 0.05f; val y = b.luminance() + 0.05f; return maxOf(x, y) / minOf(x, y) }

/** Moves [c] towards [ink] just far enough to be read on every one of [grounds]. */
private fun legible(c: Color, ink: Color, atLeast: Float, grounds: List<Color>): Color {
    for (i in 0..20) { val t = lerp(c, ink, i / 20f); if (grounds.all { contrast(t, it) >= atLeast }) return t }
    return ink
}

/** The room by night: the unlit wall of this light, with ink like lamplit paper. */
private fun night(p: LightPalette): StoreColors {
    val background = lerp(p.shade, Color.Black, 0.12f)
    val surface = lerp(p.shade, p.bounce, 0.30f); val raised = lerp(p.shade, p.bounce, 0.52f); val recessed = lerp(lerp(p.shade, p.bounce, 0.45f), Color.White, 0.055f)
    val ink = Color(0xFFF8F3EA)
    val soft = lerp(raised, p.light, 0.16f)
    return StoreColors(
        isDark = true, isCounter = false, background = background, surface = surface, raised = raised, recessed = recessed,
        ink = ink, inkMuted = legible(lerp(ink, p.shade, 0.24f), ink, 7f, listOf(background, surface, raised, recessed)),
        seam = lerp(raised, ink, 0.13f), edge = legible(lerp(p.bounce, ink, 0.40f), ink, 3.2f, listOf(background, surface, raised)),
        primary = ink, onPrimary = lerp(p.shade, Color.Black, 0.25f), primarySoft = soft, onPrimarySoft = ink,
        accent = legible(p.light, ink, 4.7f, listOf(background, surface, raised, recessed, soft)), metal = lerp(p.light, p.glow, 0.35f),
        warning = Color(0xFFFFC56B), warningSoft = Color(0xFF45300F), onWarningSoft = Color(0xFFFFE6BE),
        danger = Color(0xFFFFAFA3), onDanger = Color(0xFF3F0A06), success = Color(0xFFA6E3BB), scrim = Color(0xB3000000),
    )
}

/** The room by day: clean plaster, and ink in the colour of a deep shadow. */
private fun day(p: LightPalette): StoreColors {
    val background = p.bounce; val surface = lerp(p.bounce, Color.White, 0.62f); val raised = Color.White; val recessed = lerp(p.bounce, p.shade, 0.17f)
    val ink = lerp(p.shade, Color(0xFF0B0E16), 0.90f)
    val soft = lerp(p.bounce, p.shade, 0.32f)
    return StoreColors(
        isDark = false, isCounter = false, background = background, surface = surface, raised = raised, recessed = recessed,
        ink = ink, inkMuted = legible(lerp(ink, p.shade, 0.42f), ink, 5f, listOf(background, surface, recessed, soft, p.shade)),
        seam = lerp(p.bounce, p.shade, 0.30f), edge = legible(p.shade, ink, 3.2f, listOf(background, surface, raised)),
        primary = ink, onPrimary = lerp(p.bounce, Color.White, 0.6f), primarySoft = soft, onPrimarySoft = ink,
        accent = legible(lerp(p.shade, p.glow, 0.12f), ink, 4.8f, listOf(background, surface, raised, recessed, soft)), metal = legible(p.shade, ink, 2.2f, listOf(background, surface)),
        warning = Color(0xFF8A4B00), warningSoft = Color(0xFFFFE7BF), onWarningSoft = Color(0xFF4A2A00),
        danger = Color(0xFFA3261F), onDanger = Color.White, success = Color(0xFF1B6B43), scrim = Color(0x8C0B0E16),
    )
}

private val Nights by lazy { StyleCategory.entries.map { night(it.world.night) } }
private val Days by lazy { StyleCategory.entries.map { day(it.world.day) } }

/** Every colour of the room follows from the light that falls into it. */
fun roomColors(category: StyleCategory, dark: Boolean): StoreColors = (if (dark) Nights else Days)[category.ordinal]

/** The light the shop starts with, also used where Android draws without us. */
val HouseLight = StyleCategory.CAFE
val LightStoreColors get() = roomColors(HouseLight, false)
val DarkStoreColors get() = roomColors(HouseLight, true)

/** True black, so unlit pixels stay off; every lit colour is dim and warm, like the last lamp in the shop, so nothing glares or wears unevenly. */
val CounterStoreColors = StoreColors(
    isDark = true, isCounter = true,
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    raised = Color(0xFF0E0D0B),
    recessed = Color(0xFF1A1814),
    ink = Color(0xFFB5A78B),
    inkMuted = Color(0xFF8F846E),
    seam = Color(0xFF231F19),
    edge = Color(0xFF6E6553),
    primary = Color(0xFF9C7D47),
    onPrimary = Color(0xFF000000),
    primarySoft = Color(0xFF241D11),
    onPrimarySoft = Color(0xFFBBA06C),
    accent = Color(0xFFA98A50),
    metal = Color(0xFF8A6E3D),
    warning = Color(0xFFB98A48),
    warningSoft = Color(0xFF241A0C),
    onWarningSoft = Color(0xFFC0A06A),
    danger = Color(0xFFB87067),
    onDanger = Color(0xFF000000),
    success = Color(0xFF6E9A7F),
    scrim = Color(0xCC000000),
)
