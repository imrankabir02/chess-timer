package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/** Inter, bundled under res/font (SIL Open Font License 1.1, see THIRD_PARTY_NOTICES.md). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Tabular digits, so a running clock does not jitter as its numbers change width. */
private const val TABULAR = "tnum"

@Immutable
data class AppType(
    val clockHuge: TextStyle,
    val clock: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
)

val DefaultAppType = AppType(
    clockHuge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 88.sp,
        lineHeight = 96.sp, letterSpacing = (-1).sp, fontFeatureSettings = TABULAR),
    clock = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 28.sp,
        lineHeight = 34.sp, fontFeatureSettings = TABULAR),
    title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    heading = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
)

/** The same scale mapped onto Material's slots, so Material dialogs and fields use Inter too. */
fun AppType.toMaterial(): Typography = Typography(
    displayLarge = clockHuge,
    headlineMedium = title,
    titleLarge = title,
    titleMedium = heading,
    titleSmall = label,
    bodyLarge = body,
    bodyMedium = body.copy(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = caption,
    labelLarge = label,
    labelMedium = caption.copy(fontWeight = FontWeight.Medium),
    labelSmall = caption,
)

val LocalAppType = staticCompositionLocalOf { DefaultAppType }
