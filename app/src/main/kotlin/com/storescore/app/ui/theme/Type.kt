package com.storescore.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.storescore.app.R

/** IBM Plex Sans Hebrew draws Hebrew and Latin as one design: upright, exact and calm, and light enough to be set very large. */
val Plex = FontFamily(
    Font(R.font.plex_light, FontWeight.Light), Font(R.font.plex_regular, FontWeight.Normal), Font(R.font.plex_medium, FontWeight.Medium),
    Font(R.font.plex_semibold, FontWeight.SemiBold), Font(R.font.plex_bold, FontWeight.Bold),
)

/**
 * One scale for both scripts. Large is light, small is firm: Hebrew has no capitals, and
 * letter-spacing harms both scripts, so neither is used. All digits are equally wide in every weight.
 */
@Immutable
data class StoreType(
    val display: TextStyle,
    val headline: TextStyle,
    val title: TextStyle,
    val titleSmall: TextStyle,
    val body: TextStyle,
    val bodySmall: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
)

private fun style(size: Float, line: Float, weight: FontWeight, k: Float) = TextStyle(
    fontFamily = Plex, fontWeight = weight, fontSize = (size * k).sp, lineHeight = (line * k).sp, letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

internal fun storeType(k: Float = 1f) = StoreType(
    display = style(54f, 56f, FontWeight.Light, k),
    headline = style(32f, 38f, FontWeight.Light, k),
    title = style(20f, 26f, FontWeight.Medium, k),
    titleSmall = style(17f, 23f, FontWeight.Medium, k),
    body = style(16f, 24f, FontWeight.Normal, k),
    bodySmall = style(14f, 20f, FontWeight.Normal, k),
    label = style(14f, 18f, FontWeight.SemiBold, k),
    caption = style(12.5f, 16f, FontWeight.Medium, k),
)

internal fun StoreType.toMaterial() = Typography(
    displayLarge = display, displayMedium = display, displaySmall = display,
    headlineLarge = headline, headlineMedium = headline, headlineSmall = headline,
    titleLarge = title, titleMedium = titleSmall, titleSmall = titleSmall,
    bodyLarge = body, bodyMedium = bodySmall, bodySmall = caption,
    labelLarge = label, labelMedium = caption, labelSmall = caption,
)
