package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The "Calm tabletop" palette. Screens read colours from here (through [AppTheme.colors]) instead
 * of hard-coding them, so the light theme and any later tweak only touch this file.
 *
 * Brand fills ([blue], [orange]) always carry dark text ([onBrand]): white on them fails 4.5:1.
 * [blueText] and [orangeText] are the versions that are safe as text on [background] and [surface].
 */
@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val outline: Color,
    val text: Color,
    val muted: Color,
    val blue: Color,
    val orange: Color,
    val blueText: Color,
    val orangeText: Color,
    val onBrand: Color,
    val danger: Color,
    val onDanger: Color,
    val success: Color,
    val scrim: Color,
    val isDark: Boolean,
)

val DarkAppColors = AppColors(
    background = Color(0xFF0F1420),
    surface = Color(0xFF1A2133),
    raised = Color(0xFF242D43),
    outline = Color(0xFF2E3852),
    text = Color(0xFFF5F7FA),
    muted = Color(0xFF9AA5BD),
    blue = Color(0xFF3DA9FC),
    orange = Color(0xFFFF9F43),
    blueText = Color(0xFF3DA9FC),
    orangeText = Color(0xFFFF9F43),
    onBrand = Color(0xFF0F1420),
    danger = Color(0xFFFF5D5D),
    onDanger = Color(0xFF0F1420),
    success = Color(0xFF4CC38A),
    scrim = Color(0x99000000),
    isDark = true,
)

val LightAppColors = AppColors(
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    raised = Color(0xFFE9EDF4),
    outline = Color(0xFFD5DBE6),
    text = Color(0xFF141A26),
    muted = Color(0xFF5B6478),
    blue = Color(0xFF3DA9FC),
    orange = Color(0xFFFF9F43),
    blueText = Color(0xFF1769AA),
    orangeText = Color(0xFFB85C00),
    onBrand = Color(0xFF0F1420),
    danger = Color(0xFFD32F2F),
    onDanger = Color(0xFFFFFFFF),
    success = Color(0xFF1E8E5A),
    scrim = Color(0x66000000),
    isDark = false,
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }
