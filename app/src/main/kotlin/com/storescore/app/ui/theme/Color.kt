package com.storescore.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The veneers: a fixed box of materials every picture in the app is cut from.
 * Used by covers, the flow field and the logo. Never used for text.
 */
object Veneer {
    val Ebony = Color(0xFF1C1B1A)
    val Walnut = Color(0xFF5A3D2E)
    val Rosewood = Color(0xFF7A2F2C)
    val Chestnut = Color(0xFFA8623A)
    val Maple = Color(0xFFE0C49A)
    val Brass = Color(0xFFC6973F)
    val Saffron = Color(0xFFDD9F2E)
    val Bone = Color(0xFFF0EBDF)
    val Malachite = Color(0xFF1B6455)
    val Verdigris = Color(0xFF6FA696)
    val Sage = Color(0xFFA3B59A)
    val Lapis = Color(0xFF274A73)
    val Mist = Color(0xFFAAC1CA)
    val Slate = Color(0xFF45565E)
    val Plum = Color(0xFF5B3147)
    val Rose = Color(0xFFD7A298)
    val Coral = Color(0xFFCF6B4E)
}

/** Semantic colours. Components read these, never a hex value. */
@Immutable
data class StoreColors(
    val isDark: Boolean,
    val isCounter: Boolean,
    /** The room: behind everything. */
    val background: Color,
    /** Cards and rows lying on the room. */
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
    /** Quiet primary fill: selected chip, active nav item. */
    val primarySoft: Color,
    val onPrimarySoft: Color,
    /** Brass as text or icon: "now", playing, favourites. */
    val accent: Color,
    /** Brass as metal: fader caps, the ring of the play button. */
    val metal: Color,
    val warning: Color,
    val warningSoft: Color,
    val onWarningSoft: Color,
    val danger: Color,
    val onDanger: Color,
    val success: Color,
    val scrim: Color,
)

val LightStoreColors = StoreColors(
    isDark = false, isCounter = false,
    background = Color(0xFFE9EDE9),
    surface = Color(0xFFF7F9F6),
    raised = Color(0xFFFFFFFF),
    recessed = Color(0xFFDCE2DD),
    ink = Color(0xFF16211D),
    inkMuted = Color(0xFF4C5A54),
    seam = Color(0xFFCAD3CD),
    edge = Color(0xFF76857E),
    primary = Color(0xFF14574A),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFC9DED5),
    onPrimarySoft = Color(0xFF0B3B32),
    accent = Color(0xFF835400),
    metal = Color(0xFFB98A33),
    warning = Color(0xFF8A4B00),
    warningSoft = Color(0xFFF5E2BC),
    onWarningSoft = Color(0xFF4A2A00),
    danger = Color(0xFF9E2B25),
    onDanger = Color(0xFFFFFFFF),
    success = Color(0xFF1C6A45),
    scrim = Color(0x8C0E1613),
)

val DarkStoreColors = StoreColors(
    isDark = true, isCounter = false,
    background = Color(0xFF111513),
    surface = Color(0xFF1C2320),
    raised = Color(0xFF262E2A),
    recessed = Color(0xFF2B332F),
    ink = Color(0xFFEDEFEA),
    inkMuted = Color(0xFFAAB5AF),
    seam = Color(0xFF313A35),
    edge = Color(0xFF75827B),
    primary = Color(0xFFE0B665),
    onPrimary = Color(0xFF221704),
    primarySoft = Color(0xFF423822),
    onPrimarySoft = Color(0xFFF2D9A4),
    accent = Color(0xFFE0B665),
    metal = Color(0xFFD0A550),
    warning = Color(0xFFF0B45C),
    warningSoft = Color(0xFF41301A),
    onWarningSoft = Color(0xFFF8DFB4),
    danger = Color(0xFFF19A8E),
    onDanger = Color(0xFF3F0A06),
    success = Color(0xFF85CBA4),
    scrim = Color(0xA6000000),
)

/** True black, so unlit pixels stay off; every lit colour is dim and warm, so nothing glares or wears unevenly. */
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
