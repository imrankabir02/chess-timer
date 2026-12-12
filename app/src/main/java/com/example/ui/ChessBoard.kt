package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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
                                onClick = { onSquareClick(square) }
                            )
                        }
                    }
                }
            }
        }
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
    onClick: () -> Unit
) {
    val isLight = Square.isLight(square)
    // Coordinates use the other square colour, so they read on both.
    val labelColor = if (isLight) theme.dark else theme.light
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

        if (piece != null) {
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
