package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BoardOverlay
import com.example.ui.theme.BoardTheme

/**
 * A small, non-interactive board: used for the mode-card previews on Home and for picking a board
 * theme in Settings. [pieces] maps squares (0 = a1, 63 = h8) to pieces. [highlight] squares get the
 * last-move tint so the preview shows what a real game looks like.
 */
@Composable
fun BoardSwatch(
    modifier: Modifier = Modifier,
    theme: BoardTheme = AppTheme.board,
    pieces: Map<Int, Piece> = SamplePosition,
    highlight: Set<Int> = emptySet(),
    files: Int = 8,
    ranks: Int = 8,
) {
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(files.toFloat() / ranks)
            .clip(AppShapes.board)
            .background(theme.frame)
            .padding(2.dp)
            .clearAndSetSemantics { },
    ) {
        val cell = maxWidth / files
        Canvas(Modifier.matchParentSize()) {
            val w = size.width / files
            for (r in 0 until ranks) for (f in 0 until files) {
                val square = (ranks - 1 - r) * 8 + f
                val light = (f + (ranks - 1 - r)) % 2 == 1
                val topLeft = Offset(f * w, r * w)
                drawRect(if (light) theme.light else theme.dark, topLeft, Size(w, w))
                if (square in highlight) drawRect(BoardOverlay.lastMove, topLeft, Size(w, w))
            }
        }
        pieces.forEach { (square, piece) ->
            val f = square % 8
            val r = ranks - 1 - square / 8
            if (f < files && r in 0 until ranks) {
                Box(Modifier.offset(x = cell * f, y = cell * r)) {
                    ChessPieceIcon(piece.type, piece.color, size = cell)
                }
            }
        }
    }
}

/** A few moves into an Italian game: enough pieces to read as chess at a glance. */
val SamplePosition: Map<Int, Piece> = buildMap {
    val back = listOf(PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
        PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK)
    back.forEachIndexed { f, t ->
        put(f, Piece(PieceColor.WHITE, t)); put(56 + f, Piece(PieceColor.BLACK, t))
    }
    for (f in 0..7) { put(8 + f, Piece(PieceColor.WHITE, PieceType.PAWN)); put(48 + f, Piece(PieceColor.BLACK, PieceType.PAWN)) }
    // 1.e4 e5 2.Nf3 Nc6 3.Bc4
    remove(12); put(28, Piece(PieceColor.WHITE, PieceType.PAWN))
    remove(52); put(36, Piece(PieceColor.BLACK, PieceType.PAWN))
    remove(6); put(21, Piece(PieceColor.WHITE, PieceType.KNIGHT))
    remove(57); put(42, Piece(PieceColor.BLACK, PieceType.KNIGHT))
    remove(5); put(26, Piece(PieceColor.WHITE, PieceType.BISHOP))
}
