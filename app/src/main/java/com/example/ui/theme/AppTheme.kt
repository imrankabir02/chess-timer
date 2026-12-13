package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * The "Calm tabletop" theme. It hands out [AppColors], [AppType], the chosen [BoardTheme] and the
 * reduced-motion flag, and sets Material's colours and type to match so stock Material parts fit in.
 */
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    boardTheme: BoardTheme = BoardTheme.WOOD,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkAppColors else LightAppColors
    val type = DefaultAppType
    CompositionLocalProvider(
        LocalAppColors provides colors,
        LocalAppType provides type,
        LocalBoardTheme provides boardTheme,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(colorScheme = colors.toMaterial(), typography = type.toMaterial(), content = content)
    }
}

/** Shorthand for reading the theme, in the style of [MaterialTheme]. */
object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
    val type: AppType
        @Composable @ReadOnlyComposable get() = LocalAppType.current
    val board: BoardTheme
        @Composable @ReadOnlyComposable get() = LocalBoardTheme.current
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}

private fun AppColors.toMaterial() = if (isDark) {
    darkColorScheme(
        primary = blue, onPrimary = onBrand,
        secondary = orange, onSecondary = onBrand,
        error = danger, onError = onDanger,
        background = background, onBackground = text,
        surface = surface, onSurface = text,
        surfaceVariant = raised, onSurfaceVariant = muted,
        surfaceContainer = surface, surfaceContainerHigh = raised, surfaceContainerLow = surface,
        outline = outline, outlineVariant = outline, scrim = scrim,
    )
} else {
    lightColorScheme(
        primary = blueText, onPrimary = surface,
        secondary = orangeText, onSecondary = surface,
        error = danger, onError = onDanger,
        background = background, onBackground = text,
        surface = surface, onSurface = text,
        surfaceVariant = raised, onSurfaceVariant = muted,
        surfaceContainer = surface, surfaceContainerHigh = raised, surfaceContainerLow = surface,
        outline = outline, outlineVariant = outline, scrim = scrim,
    )
}
