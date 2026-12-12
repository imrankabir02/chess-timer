package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.ludo.LudoColor

/** The three chess board looks a player can pick in Settings. */
enum class BoardTheme(
    val label: String,
    val light: Color,
    val dark: Color,
    val frame: Color,
) {
    WOOD("Wood", Color(0xFFE9CFA4), Color(0xFFB4835A), Color(0xFF6B4A2F)),
    GREEN("Green", Color(0xFFE4E9CF), Color(0xFF6E8E5B), Color(0xFF3F5235)),
    SLATE("Slate", Color(0xFFDCE2EB), Color(0xFF7889A2), Color(0xFF3A4559)),
}

/** Marks drawn on top of the squares. They are the same for every board theme. */
object BoardOverlay {
    val selected = Color(0x733DA9FC)
    val lastMove = Color(0x80F2D46B)
    val hint = Color(0x470F1420)
    val check = Color(0xFFFF5D5D)
}

/** Piece fills and outlines. Detail lines use the opposite tone so they stay visible. */
object PieceInk {
    val whiteFill = Color(0xFFF7F4EE)
    val whiteLine = Color(0xFF1B1F2A)
    val blackFill = Color(0xFF2A303E)
    val blackLine = Color(0xFF0B0E15)
    val blackDetail = Color(0xFFC9CFDB)
}

/** Ludo seat colours, each paired with a shape so a seat never depends on colour alone. */
enum class LudoShape { CIRCLE, TRIANGLE, SQUARE, DIAMOND }

data class LudoSeatStyle(val color: Color, val shape: LudoShape, val shapeName: String)

fun LudoColor.style(): LudoSeatStyle = when (this) {
    LudoColor.RED -> LudoSeatStyle(Color(0xFFE5484D), LudoShape.CIRCLE, "circle")
    LudoColor.GREEN -> LudoSeatStyle(Color(0xFF30A46C), LudoShape.TRIANGLE, "triangle")
    LudoColor.YELLOW -> LudoSeatStyle(Color(0xFFF5C518), LudoShape.SQUARE, "square")
    LudoColor.BLUE -> LudoSeatStyle(Color(0xFF3E8BFF), LudoShape.DIAMOND, "diamond")
}

val LocalBoardTheme = staticCompositionLocalOf { BoardTheme.WOOD }
