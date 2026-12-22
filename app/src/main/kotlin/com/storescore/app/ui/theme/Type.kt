package com.storescore.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.storescore.app.R

@OptIn(ExperimentalTextApi::class)
private fun heebo(weight: FontWeight) =
    Font(R.font.heebo, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

/** Heebo draws Hebrew and Latin as one design, so mixed lines keep one colour and one rhythm. */
val Heebo = FontFamily(heebo(FontWeight.Normal), heebo(FontWeight.Medium), heebo(FontWeight.SemiBold), heebo(FontWeight.Bold))

/**
 * One scale for both scripts. Hierarchy comes from size and weight only: Hebrew has no capitals, and
 * letter-spacing harms both scripts, so neither is used anywhere. Heebo digits are already equal width.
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
    fontFamily = Heebo, fontWeight = weight, fontSize = (size * k).sp, lineHeight = (line * k).sp, letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

internal fun storeType(k: Float = 1f) = StoreType(
    display = style(40f, 46f, FontWeight.SemiBold, k),
    headline = style(28f, 34f, FontWeight.SemiBold, k),
    title = style(20f, 26f, FontWeight.SemiBold, k),
    titleSmall = style(16f, 22f, FontWeight.SemiBold, k),
    body = style(16f, 24f, FontWeight.Normal, k),
    bodySmall = style(14f, 20f, FontWeight.Normal, k),
    label = style(14f, 18f, FontWeight.Medium, k),
    caption = style(12f, 16f, FontWeight.Medium, k),
)

internal fun StoreType.toMaterial() = Typography(
    displayLarge = display, displayMedium = display, displaySmall = display,
    headlineLarge = headline, headlineMedium = headline, headlineSmall = headline,
    titleLarge = title, titleMedium = titleSmall, titleSmall = titleSmall,
    bodyLarge = body, bodyMedium = bodySmall, bodySmall = caption,
    labelLarge = label, labelMedium = caption, labelSmall = caption,
)
