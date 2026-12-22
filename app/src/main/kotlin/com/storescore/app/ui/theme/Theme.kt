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
import com.storescore.engine.model.StyleCategory

enum class ThemeMode { System, Light, Dark, Counter }

val LocalStoreColors = staticCompositionLocalOf { LightStoreColors }
/** Whose light falls into the room here. */
val LocalLight = staticCompositionLocalOf { HouseLight }
val LocalStoreType = staticCompositionLocalOf { storeType() }

/** Shorthand for the tokens: `StoreTheme.colors.ink`, `StoreTheme.type.title`. */
object StoreTheme {
    val colors: StoreColors @Composable @ReadOnlyComposable get() = LocalStoreColors.current
    val type: StoreType @Composable @ReadOnlyComposable get() = LocalStoreType.current
}

@Composable
fun StoreScoreTheme(mode: ThemeMode = ThemeMode.System, reducedMotion: Boolean = systemReducedMotion(), light: StyleCategory = HouseLight, content: @Composable () -> Unit) {
    val colors = when (mode) {
        ThemeMode.System -> roomColors(light, isSystemInDarkTheme())
        ThemeMode.Light -> roomColors(light, false)
        ThemeMode.Dark -> roomColors(light, true)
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
            LocalLight provides light,
            LocalStoreType provides type,
            LocalReducedMotion provides reducedMotion,
            LocalContentColor provides colors.ink,
            LocalTextStyle provides type.body,
            content = content,
        )
    }
}

/** A page that stands in another light than the rest of the app: a style, a recipe, the music that plays. Counter mode stays as it is. */
@Composable
fun InLight(category: StyleCategory?, content: @Composable () -> Unit) {
    val now = StoreTheme.colors
    val colors = if (category == null || now.isCounter) now else roomColors(category, now.isDark)
    MaterialTheme(colorScheme = remember(colors) { colors.toMaterial() }, typography = MaterialTheme.typography, shapes = MaterialShapes) {
        CompositionLocalProvider(LocalStoreColors provides colors, LocalLight provides (category ?: LocalLight.current), LocalContentColor provides colors.ink, content = content)
    }
}

/** For words on a picture: pictures always show the light of [category] by night. */
@Composable
fun Lamplit(category: StyleCategory, content: @Composable () -> Unit) {
    val now = StoreTheme.colors
    CompositionLocalProvider(LocalStoreColors provides if (now.isCounter) now else roomColors(category, true), LocalContentColor provides DarkStoreColors.ink, content = content)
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
