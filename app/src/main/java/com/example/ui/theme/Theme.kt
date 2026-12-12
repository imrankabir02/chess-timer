package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import com.example.ui.design.Depth

/** The night-room palette from [Depth], so Material parts (switches, sliders, dialogs) match. */
private val GeometricColorScheme = darkColorScheme(
  primary = Depth.Cyan,
  onPrimary = Depth.Ink,
  secondary = Depth.Violet,
  onSecondary = Depth.Ink,
  tertiary = Depth.Gold,
  background = Depth.Night,
  onBackground = Depth.TextHigh,
  surface = Depth.Slab,
  onSurface = Depth.TextHigh,
  surfaceVariant = Depth.SlabHigh,
  onSurfaceVariant = Depth.TextMid,
  outline = Depth.TextLow
)

private val DarkColorScheme =
  darkColorScheme(primary = Purple80, secondary = PurpleGrey80, tertiary = Pink80)

private val LightColorScheme =
  lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40,
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Default to true for chess clock dark immersion
  dynamicColor: Boolean = false, // Use our strict theme colors by default
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    else -> GeometricColorScheme
  }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
