package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ui.theme.PieceInk

/**
 * Original vector chess pieces drawn for this app (no third-party artwork). Each piece is a filled
 * silhouette with a dark outline, on a 48x48 grid, plus a few detail lines. Black pieces draw their
 * detail lines light so they stay readable on dark squares.
 */
object ChessPieces {

    private const val GRID = 48f

    /** Shared rounded base that every piece stands on. */
    private const val BASE = "M11,41 C11,37.5 13.5,35.5 16.5,35.5 L31.5,35.5 C34.5,35.5 37,37.5 37,41 Z"

    private val bodies: Map<PieceType, List<String>> = mapOf(
        PieceType.PAWN to listOf(
            "M24,7.5 C27.6,7.5 30.5,10.4 30.5,14 C30.5,16.4 29.2,18.4 27.3,19.5 " +
                "L29.5,21 C29.5,22.4 28.3,23 27,23 C27.8,27 29.8,31 32,35.5 L16,35.5 " +
                "C18.2,31 20.2,27 21,23 C19.7,23 18.5,22.4 18.5,21 L20.7,19.5 " +
                "C18.8,18.4 17.5,16.4 17.5,14 C17.5,10.4 20.4,7.5 24,7.5 Z",
        ),
        PieceType.ROOK to listOf(
            "M13.5,8 L18.5,8 L18.5,12 L21.5,12 L21.5,8 L26.5,8 L26.5,12 L29.5,12 L29.5,8 " +
                "L34.5,8 L34.5,17 L31,20 L31,31 L33.5,35.5 L14.5,35.5 L17,31 L17,20 L13.5,17 Z",
        ),
        PieceType.BISHOP to listOf(
            "M24,2.8 C25.4,2.8 26.5,3.9 26.5,5.3 C26.5,6.1 26.1,6.8 25.5,7.3 " +
                "C29.8,10.4 32.5,15.2 32,20.5 C31.6,24.6 29.4,27.4 27.5,28.5 L29.5,31.5 " +
                "L32.5,35.5 L15.5,35.5 L18.5,31.5 L20.5,28.5 C18.6,27.4 16.4,24.6 16,20.5 " +
                "C15.5,15.2 18.2,10.4 22.5,7.3 C21.9,6.8 21.5,6.1 21.5,5.3 C21.5,3.9 22.6,2.8 24,2.8 Z",
        ),
        PieceType.KNIGHT to listOf(
            "M15.5,35.5 C15.5,30 18.5,27 21.5,24.5 C19.5,24.2 17.5,25 15.5,26.5 " +
                "C13,28.3 10,27.3 9.7,24.6 C9.5,22.8 10.4,21.5 12,20 L20.5,11.5 " +
                "L20,6 L24,8.8 L26.5,6.5 L27.5,9.6 C33.5,11.8 37,17.5 37,25 " +
                "C37,29 35.8,32.5 34.5,35.5 Z",
        ),
        PieceType.QUEEN to listOf(
            "M14,35.5 L10.2,15.6 L17.6,24.5 L18,10.8 L22.6,23.5 L24,8.6 L25.4,23.5 " +
                "L30,10.8 L30.4,24.5 L37.8,15.6 L34,35.5 Z",
            circle(10.2f, 14.2f, 2.3f), circle(18f, 9.4f, 2.3f), circle(24f, 7.1f, 2.4f),
            circle(30f, 9.4f, 2.3f), circle(37.8f, 14.2f, 2.3f),
        ),
        PieceType.KING to listOf(
            "M22.4,3 L25.6,3 L25.6,6.2 L28.6,6.2 L28.6,9.4 L25.6,9.4 L25.6,14 L22.4,14 " +
                "L22.4,9.4 L19.4,9.4 L19.4,6.2 L22.4,6.2 Z",
            "M14.5,35.5 C11.5,28 11.8,20.5 17.5,17.4 C20.2,16 22.8,16.6 24,19 " +
                "C25.2,16.6 27.8,16 30.5,17.4 C36.2,20.5 36.5,28 33.5,35.5 Z",
        ),
    )

    /** Detail lines drawn over the fill: collars, a mitre slit, an eye. */
    private val details: Map<PieceType, List<String>> = mapOf(
        PieceType.PAWN to listOf("M19,23 L29,23"),
        PieceType.ROOK to listOf("M17,20 L31,20", "M17,31 L31,31"),
        PieceType.BISHOP to listOf("M26.8,13.5 L22,19.8", "M20.5,28.5 L27.5,28.5", "M18.5,31.5 L29.5,31.5"),
        PieceType.KNIGHT to listOf("M21.5,24.5 C23.5,22 24.5,19.5 24.5,16.5", circle(22.2f, 14.6f, 1.1f), "M27.5,9.6 C30,14 31,19 30.5,24"),
        PieceType.QUEEN to listOf("M14.9,30.5 L33.1,30.5"),
        PieceType.KING to listOf("M24,19 L24,23", "M14.2,30 C20.5,28.3 27.5,28.3 33.8,30"),
    )

    private val cache = HashMap<Pair<PieceType, PieceColor>, ImageVector>()

    /** The vector for one piece. Built once per piece and colour, then reused. */
    fun vector(type: PieceType, color: PieceColor): ImageVector = cache.getOrPut(type to color) {
        val white = color == PieceColor.WHITE
        val fill = if (white) PieceInk.whiteFill else PieceInk.blackFill
        val line = if (white) PieceInk.whiteLine else PieceInk.blackLine
        val detail = if (white) PieceInk.whiteLine else PieceInk.blackDetail
        val builder = ImageVector.Builder(
            name = "${color.name.lowercase()}_${type.name.lowercase()}",
            defaultWidth = 48.dp, defaultHeight = 48.dp, viewportWidth = GRID, viewportHeight = GRID,
        )
        (bodies.getValue(type) + BASE).forEach { builder.shape(it, fill, line, 1.6f) }
        details.getValue(type).forEach { builder.shape(it, null, detail, 1.4f) }
        builder.build()
    }

    private fun ImageVector.Builder.shape(path: String, fill: Color?, stroke: Color, width: Float) {
        addPath(
            pathData = addPathNodes(path),
            fill = fill?.let { SolidColor(it) },
            stroke = SolidColor(stroke),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }

    private fun circle(cx: Float, cy: Float, r: Float): String =
        "M${cx - r},$cy A$r,$r 0 1,0 ${cx + r},$cy A$r,$r 0 1,0 ${cx - r},$cy Z"
}

/** Spoken name of a piece, such as "White knight", for TalkBack. */
fun pieceLabel(type: PieceType, color: PieceColor): String =
    "${color.name.lowercase().replaceFirstChar { it.uppercase() }} ${type.name.lowercase()}"

/** One chess piece as an image. Decorative by default because squares carry their own label. */
@Composable
fun ChessPieceIcon(
    type: PieceType,
    color: PieceColor,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    contentDescription: String? = null,
) {
    val vector = remember(type, color) { ChessPieces.vector(type, color) }
    Image(imageVector = vector, contentDescription = contentDescription, modifier = modifier.size(size))
}
