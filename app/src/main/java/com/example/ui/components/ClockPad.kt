package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Motion
import com.example.ui.theme.Spacing

enum class PadTone { BLUE, ORANGE }

/**
 * One half of the physical-board clock. The running side is a solid brand fill with dark digits;
 * the waiting side is a dark surface with a coloured outline. Under the low-time threshold a red
 * rim pulses (a steady rim when motion is reduced) and a "LOW TIME" label appears.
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
    rotated: Boolean = false,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    val brand = if (tone == PadTone.BLUE) c.blue else c.orange
    val reduced = AppTheme.reducedMotion
    val pulse = if (lowTime && !isRunning && !reduced) {
        val t = rememberInfiniteTransition(label = "lowTime")
        val a by t.animateFloat(0.4f, 1f, infiniteRepeatable(tween(Motion.LOW_TIME_PULSE / 2), RepeatMode.Reverse), label = "lowTimeAlpha")
        a
    } else 1f
    // A running clock in low time turns fully red; a waiting one gets a pulsing red rim.
    val fill = when {
        isRunning && lowTime -> c.danger
        isRunning -> brand
        else -> c.surface
    }
    val border = when {
        lowTime && !isRunning -> BorderStroke(6.dp, c.danger.copy(alpha = pulse))
        isRunning -> null
        else -> BorderStroke(2.dp, brand.copy(alpha = 0.6f))
    }
    val spoken = buildString {
        append("$playerLabel clock, $timeText")
        if (isRunning) append(", running")
        if (lowTime) append(", low time")
        if (isRunning) append(". Tap to end your turn")
    }
    Surface(
        onClick = onTap,
        enabled = enabled,
        shape = AppShapes.card,
        color = fill,
        contentColor = if (isRunning) (if (lowTime) c.onDanger else c.onBrand) else c.text,
        border = border,
        modifier = modifier.semantics { contentDescription = spoken; role = Role.Button },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().rotate(if (rotated) 180f else 0f).padding(Spacing.m),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(playerLabel, style = AppTheme.type.label)
            Text(timeText, style = AppTheme.type.clockHuge, textAlign = TextAlign.Center, maxLines = 1)
            when {
                lowTime -> Text("LOW TIME", style = AppTheme.type.label, color = if (isRunning) c.onDanger else c.danger)
                detail != null -> Text(detail, style = AppTheme.type.caption)
            }
        }
    }
}
