package com.example

import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ui.components.ChessPieces
import com.example.ui.components.pieceLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class ChessPiecesTest {

    @Test
    fun everyPieceHasAVectorForBothColours() {
        for (type in PieceType.entries) for (color in PieceColor.entries) {
            val v = ChessPieces.vector(type, color)
            assertEquals(48f, v.viewportWidth)
            assertSame("vectors are cached", v, ChessPieces.vector(type, color))
        }
        assertNotSame(ChessPieces.vector(PieceType.KING, PieceColor.WHITE), ChessPieces.vector(PieceType.KING, PieceColor.BLACK))
    }

    @Test
    fun pieceLabelsReadNaturally() {
        assertEquals("White knight", pieceLabel(PieceType.KNIGHT, PieceColor.WHITE))
        assertEquals("Black queen", pieceLabel(PieceType.QUEEN, PieceColor.BLACK))
    }
}
