package com.example.ui.theme

import androidx.compose.runtime.Composable

/**
 * The app's outer theme. It is now the Calm tabletop [AppTheme]; the name stays so older tests and
 * entry points keep working. Dark by default, as before.
 */
@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  AppTheme(darkTheme = darkTheme, content = content)
}
