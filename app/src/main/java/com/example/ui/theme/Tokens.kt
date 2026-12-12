package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** The 8dp grid. [xs] is the only half step, for tight icon-to-text gaps. */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 16.dp
    val l = 24.dp
    val xl = 32.dp
    val xxl = 48.dp

    /** Smallest size of anything a finger can press. */
    val touch = 48.dp
}

object AppShapes {
    val card = RoundedCornerShape(16.dp)
    val control = RoundedCornerShape(16.dp)
    val chip = RoundedCornerShape(12.dp)
    val board = RoundedCornerShape(8.dp)
    val sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
}

/** Durations in milliseconds. Every animation goes through [Motion.duration]. */
object Motion {
    const val PIECE = 200
    const val CAPTURE_FADE = 150
    const val DICE = 450
    const val LUDO_STEP = 90
    const val PRESS = 100
    const val SHEET = 250
    const val LOW_TIME_PULSE = 1000

    /** 0 when the player asked for reduced motion, so the change is instant instead of animated. */
    fun duration(ms: Int, reduced: Boolean): Int = if (reduced) 0 else ms
}

/** True when the "Reduce motion" setting is on. */
val LocalReducedMotion = staticCompositionLocalOf { false }
