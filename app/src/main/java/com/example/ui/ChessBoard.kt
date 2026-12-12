@file:OptIn(ExperimentalTextApi::class)

package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.Move
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Position
import com.example.chess.Square
import com.example.ui.design.Depth
import com.example.ui.theme.BoardCheck
import com.example.ui.theme.BoardDarkSquare
import com.example.ui.theme.BoardFrameDark
import com.example.ui.theme.BoardFrameLight
import com.example.ui.theme.BoardLastMove
import com.example.ui.theme.BoardLightSquare
import com.example.ui.theme.BoardMoveHint
import com.example.ui.theme.BoardPieceOutline

/**
 * Filled chess glyphs, used for both colours so the two sides have identical silhouettes.
 *
 * Every glyph ends in U+FE0E (variation selector 15), which asks for the plain text form. Without
 * it many Android phones draw the black pawn (U+265F) as a colour emoji, so one piece on the board
 * looks completely different from the rest.
 */
private val SolidGlyphs = mapOf(
    PieceType.KING to "♚︎",
    PieceType.QUEEN to "♛︎",
    PieceType.ROOK to "♜︎",
    PieceType.BISHOP to "♝︎",
    PieceType.KNIGHT to "♞︎",
    PieceType.PAWN to "♟︎"
)

/** Outline glyphs, laid over the filled ones to give the pieces a crisp contour. */
private val OutlineGlyphs = mapOf(
    PieceType.KING to "♔︎",
    PieceType.QUEEN to "♕︎",
    PieceType.ROOK to "♖︎",
    PieceType.BISHOP to "♗︎",
    PieceType.KNIGHT to "♘︎",
    PieceType.PAWN to "♙︎"
)

private val WhitePieceBrush = Brush.verticalGradient(
    listOf(Color(0xFFFFFFFF), Color(0xFFF1EEE6), Color(0xFFC9CDD6))
)
private val BlackPieceBrush = Brush.verticalGradient(
    listOf(Color(0xFF5B6273), Color(0xFF23262E), Color(0xFF0A0B0E))
)

/**
 * An 8x8 board in a raised wooden frame. Squares are addressed with the engine's own indices, so a
 * tap reports the exact square the rules code understands regardless of which way round the board
 * is drawn.
 *
 * With [tilt] above zero the board leans back like a real table seen from a chair, and every piece
 * is turned back up to face you, so the pieces stand on the board instead of lying flat on it.
 * Taps still land on the right square: the tilt is a graphics-layer transform, which Compose
 * inverts when it hit-tests.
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
    onSquareClick: (Int) -> Unit = {}
) {
    val frameShape = RoundedCornerShape(18.dp)
    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                rotationX = tilt
                cameraDistance = 18f * density
                transformOrigin = TransformOrigin(0.5f, 0.62f)
            }
            .shadow(elevation = 22.dp, shape = frameShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(frameShape)
            .background(Brush.linearGradient(listOf(BoardFrameLight, BoardFrameDark)))
            .border(1.5.dp, Depth.Rim, frameShape)
            .testTag("chess_board")
    ) {
        val frame: Dp = maxWidth * 0.028f
        val inner: Dp = maxWidth - frame * 2
        val cellSize: Dp = inner / 8
        val glyphSize = with(LocalDensity.current) { (cellSize * 0.80f).toSp() }
        val labelSize = with(LocalDensity.current) { (cellSize * 0.17f).toSp() }

        Box(
            modifier = Modifier
                .padding(frame)
                .size(inner)
                .shadow(4.dp, RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp))
        ) {
            // The squares are painted in one pass; the grid of boxes above only carries pieces,
            // highlights and taps.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = size.width / 8f
                for (row in 0..7) {
                    for (column in 0..7) {
                        val rank = if (flipped) row else 7 - row
                        val file = if (flipped) 7 - column else column
                        val light = Square.isLight(Square.of(file, rank))
                        val base = if (light) BoardLightSquare else BoardDarkSquare
                        val topLeft = Offset(column * cell, row * cell)
                        drawRect(
                            brush = Brush.linearGradient(
                                listOf(base, lerp(base, Color.Black, 0.14f)),
                                start = topLeft,
                                end = Offset(topLeft.x + cell, topLeft.y + cell)
                            ),
                            topLeft = topLeft,
                            size = Size(cell, cell)
                        )
                    }
                }
                // A soft sheen across the whole surface, as if the board were lacquered.
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.12f)
                        )
                    )
                )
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
                                glyphSize = glyphSize,
                                labelSize = labelSize,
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
    glyphSize: TextUnit,
    labelSize: TextUnit,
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
    val labelColor = if (isLight) BoardDarkSquare else BoardLightSquare
    val description = buildString {
        append(Square.name(square))
        if (piece != null) {
            append(if (piece.color == PieceColor.WHITE) ", white " else ", black ")
            append(piece.type.name.lowercase())
        }
        if (isSelected) append(", selected")
        if (isTarget) append(", legal move")
    }

    Box(
        modifier = Modifier
            .size(size)
            .clickable(enabled = enabled) { onClick() }
            .semantics { contentDescription = description }
            .testTag("square_${Square.name(square)}")
    ) {
        if (isLastMove) Overlay(BoardLastMove)
        if (isCheck) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.radialGradient(listOf(BoardCheck, Color.Transparent)))
            )
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Depth.Cyan.copy(alpha = 0.28f))
                    .border(2.dp, Depth.Cyan, RoundedCornerShape(3.dp))
            )
        }

        rankLabel?.let {
            Text(
                text = it,
                fontSize = labelSize,
                fontWeight = FontWeight.Bold,
                color = labelColor.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 2.dp, top = 1.dp)
            )
        }
        fileLabel?.let {
            Text(
                text = it,
                fontSize = labelSize,
                fontWeight = FontWeight.Bold,
                color = labelColor.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp, bottom = 1.dp)
            )
        }

        if (piece != null) {
            PieceGlyph(
                piece = piece,
                fontSize = glyphSize,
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
                    val r = this.size.minDimension * 0.15f
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.25f),
                        radius = r,
                        center = Offset(center.x, center.y + r * 0.25f)
                    )
                    drawCircle(color = BoardMoveHint, radius = r)
                } else {
                    val stroke = this.size.minDimension * 0.08f
                    drawCircle(
                        color = BoardMoveHint,
                        radius = (this.size.minDimension - stroke) / 2f,
                        style = Stroke(width = stroke)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.Overlay(color: Color) {
    Box(modifier = Modifier.matchParentSize().background(color))
}

/**
 * A single piece, drawn as a lit, shaded figure: the filled glyph painted with a top-lit gradient,
 * a soft shadow underneath, and the outline glyph stacked on top for a crisp contour.
 */
@Composable
fun PieceGlyph(
    piece: Piece,
    fontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val isWhite = piece.color == PieceColor.WHITE
    val px = with(LocalDensity.current) { fontSize.toPx() }
    val shadow = Shadow(
        color = Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, px * 0.07f),
        blurRadius = px * 0.10f
    )
    Box(modifier = modifier) {
        Text(
            text = SolidGlyphs.getValue(piece.type),
            style = TextStyle(
                fontSize = fontSize,
                brush = if (isWhite) WhitePieceBrush else BlackPieceBrush,
                shadow = shadow
            )
        )
        Text(
            text = OutlineGlyphs.getValue(piece.type),
            style = TextStyle(
                fontSize = fontSize,
                color = if (isWhite) BoardPieceOutline else Color.White.copy(alpha = 0.28f)
            )
        )
    }
}

/** Small inline piece used for the captured-material rows. */
@Composable
fun CapturedPieceGlyph(
    type: PieceType,
    color: PieceColor,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp
) {
    PieceGlyph(piece = Piece(color, type), fontSize = fontSize, modifier = modifier)
}
