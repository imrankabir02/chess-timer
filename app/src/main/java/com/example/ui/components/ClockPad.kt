package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Motion
import com.example.ui.theme.Spacing

enum class PadTone { BLUE, ORANGE }

/** Largest size of the clock digits. They never grow past this with the system font size. */
private val MaxDigitSize = 88.dp

/**
 * One half of the physical-board clock. The running side is a solid brand fill with dark digits;
 * the waiting side is a dark surface with a coloured outline. Under the low-time threshold a red
 * rim pulses (a steady rim when motion is reduced) and a "LOW TIME" label appears, so the warning
 * never relies on colour alone. A side whose flag fell turns red and says "TIME IS UP".
 *
 * The digits shrink to fit the pad's width, so an hour-long control on a small phone stays on one
 * line. They are sized in dp, so a large system font enlarges the labels but not the digits.
 */
@Composable
fun ClockPad(
    timeText: String,
    tone: PadTone,
    isRunning: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    playerLabel: String = if (tone == PadTone.BLUE) "Blue" else "Orange",
    detail: String? = null,
    lowTime: Boolean = false,
    flagged: Boolean = false,
    rotated: Boolean = false,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    val brand = if (tone == PadTone.BLUE) c.blue else c.orange
    val reduced = AppTheme.reducedMotion
    val warn = lowTime && !flagged
    val pulse = if (warn && !isRunning && !reduced) {
        val t = rememberInfiniteTransition(label = "lowTime")
        val a by t.animateFloat(0.4f, 1f, infiniteRepeatable(tween(Motion.LOW_TIME_PULSE / 2), RepeatMode.Reverse), label = "lowTimeAlpha")
        a
    } else 1f
    // A running clock in low time turns fully red; a waiting one gets a pulsing red rim.
    val red = flagged || (isRunning && warn)
    val fill = when {
        red -> c.danger
        isRunning -> brand
        else -> c.surface
    }
    val onFill = when {
        red -> c.onDanger
        isRunning -> c.onBrand
        else -> c.text
    }
    val border = when {
        red || isRunning -> null
        warn -> BorderStroke(6.dp, c.danger.copy(alpha = pulse))
        else -> BorderStroke(2.dp, brand.copy(alpha = 0.6f))
    }
    val status = when {
        flagged -> "TIME IS UP"
        warn -> "LOW TIME"
        else -> null
    }
    val spoken = buildString {
        append("$playerLabel clock, $timeText")
        if (isRunning) append(", running")
        if (flagged) append(", time is up") else if (warn) append(", low time")
        if (detail != null) append(". $detail")
        if (isRunning) append(". Tap to end your turn")
    }
    Surface(
        onClick = onTap,
        enabled = enabled,
        shape = AppShapes.card,
        color = fill,
        contentColor = onFill,
        border = border,
        modifier = modifier.semantics { contentDescription = spoken; role = Role.Button },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().rotate(if (rotated) 180f else 0f).padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(playerLabel, style = AppTheme.type.label, maxLines = 1)
            ClockDigits(timeText)
            if (status != null) {
                Text(status, style = AppTheme.type.label, color = if (red) onFill else c.danger, maxLines = 1)
            }
            if (detail != null) {
                Text(detail, style = AppTheme.type.caption, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

/** The clock reading, as large as fits the width, up to [MaxDigitSize]. */
@Composable
private fun ClockDigits(timeText: String) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val sp = with(LocalDensity.current) { digitSize(maxWidth, timeText.length).toSp() }
        Text(
            timeText,
            style = AppTheme.type.clockHuge.copy(fontSize = sp, lineHeight = sp * 1.1f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Tabular digits are a little over half the font size wide; leave room for every character. */
internal fun digitSize(width: Dp, characters: Int): Dp =
    minOf(MaxDigitSize, width / (characters.coerceAtLeast(4) * 0.64f))
