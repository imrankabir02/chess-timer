package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ludo.BoardPoint
import com.example.ludo.Cell
import com.example.ludo.LudoBoard
import com.example.ludo.LudoColor
import com.example.ludo.LudoToken
import com.example.model.LudoUiState
import com.example.ui.components.LudoTokenView
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BoardOverlay
import com.example.ui.theme.Motion
import com.example.ui.theme.style
import kotlin.math.cos
import kotlin.math.sin

/** The seat colour, from the shared Ludo palette. */
val LudoColor.brand: Color
    get() = style().color

/** The quiet board colours: a warm paper base, soft lines, and seat colours only where they mean something. */
private object LudoInk {
    val frame = Color(0xFF3A3F4E)
    val paper = Color(0xFFF6F1E7)
    val line = Color(0x2E1A2133)
    val star = Color(0x591A2133)
    val slot = Color(0xFFFFFFFF)
}

/**
 * The board: a 15x15 grid painted in one pass, with the tokens laid over the top so they can be
 * tapped and animated one by one. Tokens of one colour on one square show as a single token with
 * a count, and mixed squares fan out so every colour stays visible.
 */
@Composable
fun LudoBoardView(
    state: LudoUiState,
    modifier: Modifier = Modifier,
    onTokenClick: (LudoColor, Int) -> Unit = { _, _ -> },
) {
    val active = state.currentColor.takeUnless { state.game.isOver }
    val lastCell = state.lastMove?.let { LudoBoard.cellOf(it.color, it.to) }
    Box(
        modifier = modifier
            .clip(AppShapes.board)
            .background(LudoInk.frame)
            .padding(4.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(AppShapes.board)
                .background(LudoInk.paper)
                .testTag("ludo_board"),
        ) {
            val cell: Dp = minOf(maxWidth, maxHeight) / LudoBoard.GRID
            val seated = state.game.players.map { it.color }.toSet()
            Canvas(Modifier.fillMaxSize()) { drawBoard(active, lastCell, seated) }

            val reduced = AppTheme.reducedMotion
            val placements = tokenPlacements(state)
            val anyMovable = placements.any { it.movable }
            // One gentle pulse for every token that can move. It only runs while a choice is open
            // and never when motion is reduced, so an idle board does not redraw.
            val pulse = if (anyMovable && !reduced) {
                val value by rememberInfiniteTransition(label = "tokenPulse").animateFloat(
                    initialValue = 1f,
                    targetValue = 1.08f,
                    animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse),
                    label = "tokenPulseScale",
                )
                value
            } else {
                1f
            }

            placements.forEach { placement ->
                BoardToken(
                    placement = placement,
                    cell = cell,
                    pulse = if (placement.movable) pulse else 1f,
                    reduced = reduced,
                    onClick = { onTokenClick(placement.token.color, placement.token.index) },
                )
            }
        }
    }
}

/** One drawn token, standing for [stack] tokens of its colour on the same spot. */
internal data class TokenPlacement(
    val token: LudoToken,
    val point: BoardPoint,
    val stack: Int,
    val scale: Float,
    val movable: Boolean,
)

/** Works out where each token is drawn, merging same-colour stacks and fanning out mixed squares. */
internal fun tokenPlacements(state: LudoUiState): List<TokenPlacement> {
    val byPoint = state.game.allTokens
        .map { it to LudoBoard.pointOf(it.color, it.index, it.progress) }
        .groupBy({ it.second.row to it.second.col }, { it.first })

    return byPoint.flatMap { (key, tokens) ->
        val point = BoardPoint(key.first, key.second)
        val colours = tokens.groupBy { it.color }
        val fanned = colours.size > 1
        colours.values.mapIndexed { position, group ->
            // The token a tap moves: a movable one if the stack has one, so the tap always counts.
            val shown = group.firstOrNull { state.isMovable(it.color, it.index) } ?: group.first()
            val spot = if (!fanned) {
                point
            } else {
                val angle = 2.0 * Math.PI * position / colours.size - Math.PI / 4
                BoardPoint(
                    row = point.row + (0.22f * sin(angle)).toFloat(),
                    col = point.col + (0.22f * cos(angle)).toFloat(),
                )
            }
            TokenPlacement(
                token = shown,
                point = spot,
                stack = group.size,
                scale = if (fanned) 0.62f else 0.86f,
                movable = state.isMovable(shown.color, shown.index),
            )
        }
    }
}

@Composable
private fun BoardToken(
    placement: TokenPlacement,
    cell: Dp,
    pulse: Float,
    reduced: Boolean,
    onClick: () -> Unit,
) {
    val token = placement.token
    val diameter = cell * placement.scale
    // Tokens glide to their new square; with reduced motion they jump straight there.
    val spec = if (reduced) snap<Float>() else tween<Float>(Motion.PIECE)
    val x by animateFloatAsState(placement.point.col, spec, label = "tokenX")
    val y by animateFloatAsState(placement.point.row, spec, label = "tokenY")

    val spoken = buildString {
        append("${token.color.displayName} token")
        if (placement.stack > 1) append(", ${placement.stack} stacked")
        append(
            when {
                token.isInYard -> ", in the yard"
                token.isHome -> ", home"
                token.isInHomeColumn -> ", in the home column"
                token.isSafe -> ", on a safe square"
                else -> ", on the track"
            },
        )
        if (placement.movable) append(", can move")
    }

    LudoTokenView(
        color = token.color,
        size = diameter,
        stack = placement.stack,
        movable = placement.movable,
        modifier = Modifier
            .offset(x = cell * x - diameter / 2, y = cell * y - diameter / 2)
            .scale(pulse)
            .clickable(enabled = placement.movable, onClickLabel = "Move this token") { onClick() }
            .semantics {
                contentDescription = spoken
                if (placement.movable) role = Role.Button
            }
            .testTag("token_${token.color.name.lowercase()}_${token.index}"),
    )
}

// region Board painting

private fun DrawScope.drawBoard(active: LudoColor?, lastCell: Cell?, seated: Set<LudoColor>) {
    val cell = size.minDimension / LudoBoard.GRID
    val line = cell * 0.04f

    LudoColor.entries.forEach { drawYard(it, cell, isActive = it == active, isSeated = it in seated) }
    LudoBoard.track.forEachIndexed { index, position ->
        val starter = LudoColor.entries.firstOrNull { LudoBoard.startIndex(it) == index }
        drawSquare(position, cell, starter?.brand ?: LudoInk.paper, line)
        if (starter == null && index in LudoBoard.safeTrackIndices) drawStar(position, cell)
    }
    LudoColor.entries.forEach { color ->
        LudoBoard.homeColumns.getValue(color).forEach { drawSquare(it, cell, color.brand.copy(alpha = 0.55f), line) }
    }
    if (lastCell != null) {
        drawRect(BoardOverlay.lastMove, topLeft = Offset(lastCell.col * cell, lastCell.row * cell), size = Size(cell, cell))
    }
    drawCentre(cell, line)
}

private fun DrawScope.drawSquare(at: Cell, cell: Float, fill: Color, line: Float) {
    val topLeft = Offset(at.col * cell, at.row * cell)
    drawRect(fill, topLeft = topLeft, size = Size(cell, cell))
    drawRect(LudoInk.line, topLeft = topLeft, size = Size(cell, cell), style = Stroke(line))
}

private fun DrawScope.drawYard(color: LudoColor, cell: Float, isActive: Boolean, isSeated: Boolean) {
    val origin = LudoBoard.yardOrigins.getValue(color)
    val topLeft = Offset(origin.col * cell, origin.row * cell)
    val inset = cell * 0.25f
    // A colour nobody plays fades back, so the seats in the game stand out.
    drawRoundRect(
        if (isSeated) color.brand else color.brand.copy(alpha = 0.3f),
        topLeft = topLeft + Offset(inset, inset),
        size = Size(cell * 6 - inset * 2, cell * 6 - inset * 2),
        cornerRadius = CornerRadius(cell * 0.6f),
    )
    drawRoundRect(
        LudoInk.paper,
        topLeft = topLeft + Offset(cell, cell),
        size = Size(cell * 4, cell * 4),
        cornerRadius = CornerRadius(cell * 0.45f),
    )
    LudoBoard.yardSlots(color).forEach { slot ->
        val centre = Offset(slot.col * cell, slot.row * cell)
        drawCircle(LudoInk.slot, radius = cell * 0.46f, center = centre)
        drawCircle(color.brand.copy(alpha = 0.45f), radius = cell * 0.46f, center = centre, style = Stroke(cell * 0.06f))
    }
    // The seat on turn gets a dark ring round its yard, so the turn shows on the board as well.
    if (isActive) {
        drawRoundRect(
            LudoInk.frame,
            topLeft = topLeft + Offset(inset / 2, inset / 2),
            size = Size(cell * 6 - inset, cell * 6 - inset),
            cornerRadius = CornerRadius(cell * 0.7f),
            style = Stroke(cell * 0.12f),
        )
    }
}

/** The four triangles at the centre, each pointing at its own home column. */
private fun DrawScope.drawCentre(cell: Float, line: Float) {
    val left = 6 * cell
    val top = 6 * cell
    val right = 9 * cell
    val bottom = 9 * cell
    val middle = Offset(7.5f * cell, 7.5f * cell)
    val corners = mapOf(
        LudoColor.RED to listOf(Offset(left, top), Offset(left, bottom)),
        LudoColor.GREEN to listOf(Offset(left, top), Offset(right, top)),
        LudoColor.YELLOW to listOf(Offset(right, top), Offset(right, bottom)),
        LudoColor.BLUE to listOf(Offset(left, bottom), Offset(right, bottom)),
    )
    corners.forEach { (color, edge) ->
        val path = Path().apply {
            moveTo(middle.x, middle.y)
            lineTo(edge[0].x, edge[0].y)
            lineTo(edge[1].x, edge[1].y)
            close()
        }
        drawPath(path, color.brand)
        drawPath(path, LudoInk.line, style = Stroke(line))
    }
}

private fun DrawScope.drawStar(at: Cell, cell: Float) {
    val centre = Offset((at.col + 0.5f) * cell, (at.row + 0.5f) * cell)
    val outer = cell * 0.32f
    val inner = cell * 0.13f
    val path = Path()
    for (point in 0 until 10) {
        val radius = if (point % 2 == 0) outer else inner
        val angle = Math.PI / 5 * point - Math.PI / 2
        val x = centre.x + (radius * cos(angle)).toFloat()
        val y = centre.y + (radius * sin(angle)).toFloat()
        if (point == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, LudoInk.star)
}

// endregion
