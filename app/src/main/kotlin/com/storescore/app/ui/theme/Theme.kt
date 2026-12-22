package com.storescore.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode { System, Light, Dark, Counter }

val LocalStoreColors = staticCompositionLocalOf { LightStoreColors }
val LocalStoreType = staticCompositionLocalOf { storeType() }

/** Shorthand for the tokens: `StoreTheme.colors.ink`, `StoreTheme.type.title`. */
object StoreTheme {
    val colors: StoreColors @Composable @ReadOnlyComposable get() = LocalStoreColors.current
    val type: StoreType @Composable @ReadOnlyComposable get() = LocalStoreType.current
}

@Composable
fun StoreScoreTheme(mode: ThemeMode = ThemeMode.System, reducedMotion: Boolean = systemReducedMotion(), content: @Composable () -> Unit) {
    val colors = when (mode) {
        ThemeMode.System -> if (isSystemInDarkTheme()) DarkStoreColors else LightStoreColors
        ThemeMode.Light -> LightStoreColors
        ThemeMode.Dark -> DarkStoreColors
        ThemeMode.Counter -> CounterStoreColors
    }
    // Counter mode is read from the other side of the counter, so the whole scale grows.
    val type = remember(colors.isCounter) { storeType(if (colors.isCounter) 1.2f else 1f) }

    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        view.context.activity()?.window?.let {
            val bars = WindowCompat.getInsetsController(it, view)
            bars.isAppearanceLightStatusBars = !colors.isDark
            bars.isAppearanceLightNavigationBars = !colors.isDark
        }
    }

    MaterialTheme(colorScheme = remember(colors) { colors.toMaterial() }, typography = remember(type) { type.toMaterial() }, shapes = MaterialShapes) {
        CompositionLocalProvider(
            LocalStoreColors provides colors,
            LocalStoreType provides type,
            LocalReducedMotion provides reducedMotion,
            LocalContentColor provides colors.ink,
            LocalTextStyle provides type.body,
            content = content,
        )
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private fun StoreColors.toMaterial(): ColorScheme = (if (isDark) darkColorScheme() else lightColorScheme()).copy(
    primary = primary, onPrimary = onPrimary, primaryContainer = primarySoft, onPrimaryContainer = onPrimarySoft, inversePrimary = metal,
    secondary = primary, onSecondary = onPrimary, secondaryContainer = primarySoft, onSecondaryContainer = onPrimarySoft,
    tertiary = accent, onTertiary = background, tertiaryContainer = warningSoft, onTertiaryContainer = onWarningSoft,
    background = background, onBackground = ink, surface = background, onSurface = ink,
    surfaceVariant = recessed, onSurfaceVariant = inkMuted, surfaceTint = primary,
    inverseSurface = ink, inverseOnSurface = background,
    error = danger, onError = onDanger, errorContainer = warningSoft, onErrorContainer = onWarningSoft,
    outline = edge, outlineVariant = seam, scrim = scrim,
    surfaceBright = raised, surfaceDim = background, surfaceContainerLowest = background, surfaceContainerLow = surface,
    surfaceContainer = surface, surfaceContainerHigh = raised, surfaceContainerHighest = raised,
)
