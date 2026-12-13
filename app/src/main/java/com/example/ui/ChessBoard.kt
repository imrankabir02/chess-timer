package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.example.chess.Move
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.Position
import com.example.chess.Square
import com.example.ui.components.ChessPieceIcon
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BoardOverlay
import com.example.ui.theme.BoardTheme
import com.example.ui.theme.Motion

/**
 * An 8x8 board in the current board theme, with original vector pieces. Squares are addressed with
 * the engine's own indices, so a tap reports the exact square the rules code understands whichever
 * way round the board is drawn.
 *
 * With [tilt] above zero ("Board perspective" in Settings) the board leans back like a table seen
 * from a chair and each piece is turned back up to face you. Taps still land on the right square:
 * the tilt is a graphics-layer transform, which Compose inverts when it hit-tests.
 */
@Composable
fun ChessBoard(
    position: Position,
    modifier: Modifier = Modifier,
    flipped: Boolean = false,
    selectedSquare: Int = Square.NONE,
    legalTargets: Set<Int> = emptySet(),
    lastMove: Move? = null,
    checkSquare: Int = Square.NONE,
    enabled: Boolean = true,
    tilt: Float = 0f,
    theme: BoardTheme = AppTheme.board,
    onSquareClick: (Int) -> Unit = {}
) {
    // A new move slides its piece from the old square (200ms) while a captured piece fades. Undo,
    // a restored game and reduced motion jump straight to the new position.
    val reduced = AppTheme.reducedMotion
    val shown = remember { ShownPosition() }
    val before = shown.position
    val slide = remember(lastMove) {
        val forward = lastMove != null && before != null && before !== position &&
            before.pieceAt(lastMove.from) == lastMove.piece && position.pieceAt(lastMove.from) == null
        MoveSlide(
            move = if (forward) lastMove else null,
            captured = if (forward && lastMove != null) before?.pieceAt(lastMove.to) else null,
            progress = Animatable(if (forward && !reduced) 0f else 1f),
        )
    }
    SideEffect { shown.position = position }
    LaunchedEffect(slide) {
        if (slide.progress.value < 1f) {
            slide.progress.animateTo(1f, tween(Motion.PIECE, easing = FastOutSlowInEasing))
        }
    }
    val sliding = slide.move != null && slide.progress.value < 1f

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                rotationX = tilt
                cameraDistance = 18f * density
                transformOrigin = TransformOrigin(0.5f, 0.62f)
            }
            .clip(AppShapes.board)
            .background(theme.frame)
            .testTag("chess_board")
    ) {
        val frame: Dp = 4.dp
        val inner: Dp = maxWidth - frame * 2
        val cellSize: Dp = inner / 8
        val labelSize = with(LocalDensity.current) { (cellSize * 0.2f).toSp() }

        Box(modifier = Modifier.padding(frame).size(inner).clip(RoundedCornerShape(4.dp))) {
            // The squares are painted in one pass; the grid of boxes above only carries pieces,
            // highlights and taps.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = size.width / 8f
                for (row in 0..7) {
                    for (column in 0..7) {
                        val rank = if (flipped) row else 7 - row
                        val file = if (flipped) 7 - column else column
                        val light = Square.isLight(Square.of(file, rank))
                        drawRect(
                            color = if (light) theme.light else theme.dark,
                            topLeft = Offset(column * cell, row * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }

            Column {
                for (row in 0..7) {
                    val rank = if (flipped) row else 7 - row
                    Row {
                        for (column in 0..7) {
                            val file = if (flipped) 7 - column else column
                            val square = Square.of(file, rank)
                            BoardSquare(
                                square = square,
                                piece = position.pieceAt(square),
                                size = cellSize,
                                labelSize = labelSize,
                                theme = theme,
                                isSelected = square == selectedSquare,
                                isTarget = square in legalTargets,
                                isLastMove = lastMove != null &&
                                    (square == lastMove.from || square == lastMove.to),
                                isCheck = square == checkSquare,
                                rankLabel = if (column == 0) "${rank + 1}" else null,
                                fileLabel = if (row == 7) "${'a' + file}" else null,
                                enabled = enabled,
                                tilt = tilt,
                                hidePiece = sliding && square == slide.move?.to,
                                onClick = { onSquareClick(square) }
                            )
                        }
                    }
                }
            }

            val move = slide.move
            if (sliding && move != null) {
                val fromX = cellSize * displayColumn(move.from, flipped)
                val fromY = cellSize * displayRow(move.from, flipped)
                val toX = cellSize * displayColumn(move.to, flipped)
                val toY = cellSize * displayRow(move.to, flipped)
                slide.captured?.let { gone ->
                    SlidingPiece(gone, cellSize, tilt, Modifier.offset(toX, toY).alpha(1f - slide.progress.value))
                }
                val moving = position.pieceAt(move.to) ?: move.piece
                SlidingPiece(
                    piece = moving,
                    size = cellSize,
                    tilt = tilt,
                    modifier = Modifier.offset {
                        val p = slide.progress.value
                        IntOffset(
                            (fromX + (toX - fromX) * p).roundToPx(),
                            (fromY + (toY - fromY) * p).roundToPx(),
                        )
                    },
                )
            }
        }
    }
}

/** The position drawn last time, kept outside the snapshot so reading it never recomposes. */
private class ShownPosition {
    var position: Position? = null
}

private class MoveSlide(val move: Move?, val captured: Piece?, val progress: Animatable<Float, AnimationVector1D>)

private fun displayColumn(square: Int, flipped: Boolean): Int =
    if (flipped) 7 - Square.file(square) else Square.file(square)

private fun displayRow(square: Int, flipped: Boolean): Int =
    if (flipped) Square.rank(square) else 7 - Square.rank(square)

/** A piece drawn above the squares while it travels; it ignores taps and TalkBack (the square speaks). */
@Composable
private fun SlidingPiece(piece: Piece, size: Dp, tilt: Float, modifier: Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        ChessPieceIcon(
            type = piece.type,
            color = piece.color,
            size = size * 0.86f,
            modifier = Modifier.graphicsLayer {
                rotationX = -tilt
                cameraDistance = 18f * density
                transformOrigin = TransformOrigin(0.5f, 0.85f)
            }
        )
    }
}

@Composable
private fun BoardSquare(
    square: Int,
    piece: Piece?,
    size: Dp,
    labelSize: TextUnit,
    theme: BoardTheme,
    isSelected: Boolean,
    isTarget: Boolean,
    isLastMove: Boolean,
    isCheck: Boolean,
    rankLabel: String?,
    fileLabel: String?,
    enabled: Boolean,
    tilt: Float,
    hidePiece: Boolean,
    onClick: () -> Unit
) {
    val isLight = Square.isLight(square)
    // Coordinates: the frame colour on light squares and near-black on dark ones, both at least
    // 4.5:1 on every board theme.
    val labelColor = if (isLight) theme.frame else CoordinateInkOnDark
    val description = buildString {
        append(Square.name(square))
        if (piece != null) {
            append(if (piece.color == PieceColor.WHITE) ", white " else ", black ")
            append(piece.type.name.lowercase())
        }
        if (isCheck) append(", in check")
        if (isSelected) append(", selected")
        if (isTarget) append(", legal move")
        if (isLastMove) append(", last move")
    }

    Box(
        modifier = Modifier
            .size(size)
            .clickable(enabled = enabled) { onClick() }
            .semantics { contentDescription = description }
            .testTag("square_${Square.name(square)}")
    ) {
        if (isLastMove) Box(Modifier.matchParentSize().background(BoardOverlay.lastMove))
        if (isCheck) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.radialGradient(listOf(BoardOverlay.check, BoardOverlay.check.copy(alpha = 0f))))
            )
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(BoardOverlay.selected)
                    .border(2.dp, AppTheme.colors.blue)
            )
        }

        rankLabel?.let {
            Text(
                text = it,
                fontSize = labelSize,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp)
            )
        }
        fileLabel?.let {
            Text(
                text = it,
                fontSize = labelSize,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp)
            )
        }

        if (piece != null && !hidePiece) {
            ChessPieceIcon(
                type = piece.type,
                color = piece.color,
                size = size * 0.86f,
                modifier = Modifier
                    .align(Alignment.Center)
                    // Stand the piece back up against the board's lean, pivoting on its base.
                    .graphicsLayer {
                        rotationX = -tilt
                        cameraDistance = 18f * density
                        transformOrigin = TransformOrigin(0.5f, 0.85f)
                    }
            )
        }

        if (isTarget) {
            Canvas(modifier = Modifier.matchParentSize()) {
                if (piece == null) {
                    drawCircle(color = BoardOverlay.hint, radius = this.size.minDimension * 0.16f)
                } else {
                    // A capture: a ring round the piece instead of a dot under it.
                    val stroke = this.size.minDimension * 0.09f
                    drawCircle(
                        color = BoardOverlay.hint,
                        radius = (this.size.minDimension - stroke) / 2f,
                        style = Stroke(width = stroke)
                    )
                }
            }
        }
    }
}

private val CoordinateInkOnDark = Color(0xFF0F1420)
