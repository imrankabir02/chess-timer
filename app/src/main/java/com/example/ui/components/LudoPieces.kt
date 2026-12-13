package com.example.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.border
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ludo.LudoColor
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.LudoShape
import com.example.ui.theme.Motion
import com.example.ui.theme.Spacing
import com.example.ui.theme.style

/**
 * A Ludo token: a glossy disc in the seat colour with a white shape mark (circle, triangle, square,
 * diamond), so colour-blind players can still tell seats apart. A stack shows one token with a
 * count badge. [movable] adds a white ring edged in dark ink so the player sees which tokens can move on any square.
 */
@Composable
fun LudoTokenView(
    color: LudoColor,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    stack: Int = 1,
    movable: Boolean = false,
) {
    val style = color.style()
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val centre = Offset(r, r)
            drawCircle(Color.Black.copy(alpha = 0.28f), radius = r * 0.92f, center = centre + Offset(0f, r * 0.10f))
            drawCircle(
                Brush.radialGradient(
                    listOf(lerpWhite(style.color, 0.35f), style.color, darken(style.color, 0.25f)),
                    center = centre - Offset(r * 0.30f, r * 0.35f), radius = r * 1.3f,
                ),
                radius = r * 0.88f, center = centre,
            )
            drawCircle(darken(style.color, 0.45f), radius = r * 0.88f, center = centre, style = Stroke(r * 0.08f))
            drawMark(style.shape, centre, r * 0.36f, markInk(style.color))
            drawCircle(Color.White.copy(alpha = 0.35f), radius = r * 0.18f, center = centre - Offset(r * 0.38f, r * 0.42f))
            if (movable) {
                // A dark ring with a white core, so it reads on white yard slots and coloured squares.
                drawCircle(Color(0xFF0F1420), radius = r * 1.06f, center = centre, style = Stroke(r * 0.20f))
                drawCircle(Color.White, radius = r * 1.06f, center = centre, style = Stroke(r * 0.10f))
            }
        }
        if (stack > 1) {
            // The count scales with the token, so it stays readable on a small fanned-out token too.
            val badge = maxOf(size * 0.5f, 12.dp)
            val density = LocalDensity.current
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = badge * 0.3f, y = -badge * 0.3f)
                    .size(badge)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0xFF0F1420), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$stack",
                    color = Color(0xFF0F1420),
                    fontSize = with(density) { (badge * 0.72f).toSp() },
                    fontWeight = FontWeight.Bold,
                    lineHeight = with(density) { (badge * 0.8f).toSp() },
                    maxLines = 1,
                )
            }
        }
    }
}

/** Draws one of the four seat marks, centred on [c] with half-size [h]. */
fun DrawScope.drawMark(shape: LudoShape, c: Offset, h: Float, color: Color) {
    when (shape) {
        LudoShape.CIRCLE -> drawCircle(color, radius = h * 0.9f, center = c)
        LudoShape.SQUARE -> drawRect(color, topLeft = c - Offset(h * 0.8f, h * 0.8f),
            size = androidx.compose.ui.geometry.Size(h * 1.6f, h * 1.6f))
        LudoShape.TRIANGLE -> drawPath(Path().apply {
            moveTo(c.x, c.y - h); lineTo(c.x + h, c.y + h * 0.8f); lineTo(c.x - h, c.y + h * 0.8f); close()
        }, color)
        LudoShape.DIAMOND -> drawPath(Path().apply {
            moveTo(c.x, c.y - h); lineTo(c.x + h, c.y); lineTo(c.x, c.y + h); lineTo(c.x - h, c.y); close()
        }, color)
    }
}

/**
 * The die. Pips on a white cube with a soft shadow. While [rolling] it wobbles briefly (no wobble
 * when motion is reduced). The button reads "Roll the die" or "Rolled 4" for TalkBack.
 */
@Composable
fun LudoDie(
    value: Int?,
    rolling: Boolean,
    onRoll: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 56.dp,
    rim: Color? = null,
) {
    val reduced = AppTheme.reducedMotion
    val wobble = if (rolling && !reduced) {
        val t = rememberInfiniteTransition(label = "dieRoll")
        val a by t.animateFloat(-14f, 14f, infiniteRepeatable(tween(Motion.DICE / 3), androidx.compose.animation.core.RepeatMode.Reverse), label = "dieAngle")
        a
    } else 0f
    val spoken = when {
        rolling -> "Rolling"
        value != null -> "Rolled $value"
        else -> "Roll the die"
    }
    Surface(
        onClick = onRoll,
        enabled = enabled && !rolling,
        shape = RoundedCornerShape(size * 0.22f),
        color = Color.White,
        shadowElevation = 4.dp,
        border = rim?.let { BorderStroke(3.dp, it) },
        modifier = modifier.size(maxOf(size, Spacing.touch)).rotate(wobble)
            .semantics { contentDescription = spoken; this.role = Role.Button },
    ) {
        val face = value ?: 0
        Canvas(Modifier.padding(size * 0.18f).testTag("dice_face_$face")) {
            val s = this.size.minDimension
            val pip = s * 0.11f
            fun dot(x: Float, y: Float) = drawCircle(Color(0xFF141A26), pip, Offset(x * s, y * s))
            val lo = 0.18f; val mid = 0.5f; val hi = 0.82f
            if (face in setOf(1, 3, 5)) dot(mid, mid)
            if (face >= 2) { dot(lo, lo); dot(hi, hi) }
            if (face >= 4) { dot(hi, lo); dot(lo, hi) }
            if (face == 6) { dot(lo, mid); dot(hi, mid) }
        }
    }
}

/**
 * One seat's corner panel: colour name, who plays it and a short status, with a slot for the die
 * on the outer side ([dieOnStart] for the left-hand corners). Only the seat whose turn it is gets
 * a raised fill, a coloured outline and the die, so the turn is obvious from across the table.
 */
@Composable
fun LudoSeatPanel(
    color: LudoColor,
    name: String,
    status: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    isComputer: Boolean = false,
    dieOnStart: Boolean = false,
    die: @Composable () -> Unit = {},
) {
    val c = AppTheme.colors
    val style = color.style()
    Surface(
        shape = AppShapes.card,
        color = if (isActive) c.raised else c.surface,
        border = BorderStroke(if (isActive) 2.dp else 1.dp, if (isActive) style.color else c.outline),
        shadowElevation = if (isActive) 4.dp else 0.dp,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = buildString {
                append("${color.displayName} ${style.shapeName}, $name")
                if (isComputer) append(", computer")
                append(", $status")
                if (isActive) append(", their turn")
            }
        },
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            if (isActive && dieOnStart) die()
            // The die carries the seat colour while it is shown, so the mark steps aside for it.
            if (!isActive) LudoTokenView(color, size = 24.dp)
            Column(Modifier.weight(1f)) {
                Text(name, style = AppTheme.type.label, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    status,
                    style = AppTheme.type.caption,
                    color = if (isActive) c.text else c.muted,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (isActive && !dieOnStart) die()
        }
    }
}

/** White marks on dark seats, a dark mark on yellow, so the shape always stands out. */
fun markInk(seat: Color): Color = if (seat.luminance() > 0.45f) Color(0xFF1A2133) else Color.White

private fun lerpWhite(c: Color, t: Float) = Color(c.red + (1 - c.red) * t, c.green + (1 - c.green) * t, c.blue + (1 - c.blue) * t, c.alpha)
private fun darken(c: Color, t: Float) = Color(c.red * (1 - t), c.green * (1 - t), c.blue * (1 - t), c.alpha)
