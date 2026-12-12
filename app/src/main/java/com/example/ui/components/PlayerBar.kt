package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Motion
import com.example.ui.theme.PieceInk
import com.example.ui.theme.Spacing

/**
 * A slim bar above or below the board for one player: name, the pieces they have taken, and a large
 * clock. The side to move gets a blue outline, a filled dot and the words "to move", so the turn
 * reads without colour. Under 10 seconds the clock turns red and gains a "low time" label.
 *
 * [pieceColor] is the colour this player plays; [captured] are the opponent pieces they have taken.
 */
@Composable
fun PlayerBar(
    name: String,
    pieceColor: PieceColor,
    isActive: Boolean,
    clockText: String?,
    modifier: Modifier = Modifier,
    captured: List<PieceType> = emptyList(),
    materialLead: Int = 0,
    lowTime: Boolean = false,
    isComputer: Boolean = false,
    onPause: (() -> Unit)? = null,
    paused: Boolean = false,
    thinking: Boolean = false,
    clockTestTag: String? = null,
    pauseTestTag: String? = null,
) {
    val c = AppTheme.colors
    val reduced = AppTheme.reducedMotion
    val outline by animateColorAsState(
        if (isActive) c.blue else c.outline,
        tween(Motion.duration(Motion.PRESS * 2, reduced)),
        label = "turnOutline",
    )
    val turnWords = when {
        thinking -> ", thinking"
        isActive -> ", to move"
        else -> ""
    }
    val clockWords = if (clockText != null) ", $clockText left" + if (lowTime) ", low time" else "" else ""
    Surface(
        shape = AppShapes.control,
        color = if (isActive) c.raised else c.surface,
        border = BorderStroke(if (isActive) 2.dp else 1.dp, outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = Spacing.m, end = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {
                    contentDescription = "$name, ${pieceColor.name.lowercase()}$turnWords$clockWords"
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(10.dp).clip(CircleShape)
                            .background(if (isActive) c.blue else c.outline),
                    )
                    Spacer(Modifier.width(Spacing.s))
                    Text(name, style = AppTheme.type.label, color = c.text, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (isComputer) {
                        Spacer(Modifier.width(Spacing.xs))
                        Icon(Icons.Filled.SmartToy, contentDescription = null, tint = c.muted, modifier = Modifier.size(16.dp))
                    }
                    // One short status word at a time, so the name keeps its room on a small phone.
                    val status = when {
                        lowTime -> "low time" to c.danger
                        thinking -> "thinking" to c.muted
                        isActive -> "to move" to c.blueText
                        else -> null
                    }
                    if (status != null) {
                        Spacer(Modifier.width(Spacing.s))
                        Text(status.first, style = AppTheme.type.caption, color = status.second, maxLines = 1)
                    }
                }
                CapturedRow(captured, pieceColor, materialLead)
            }
            if (clockText != null) {
                Text(
                    text = clockText,
                    style = AppTheme.type.clock,
                    color = when {
                        lowTime -> c.danger
                        isActive -> c.text
                        else -> c.muted
                    },
                    maxLines = 1,
                    modifier = if (clockTestTag != null) Modifier.testTag(clockTestTag) else Modifier,
                )
            }
            if (onPause != null) {
                IconAction(
                    if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = if (paused) "Resume clock" else "Pause clock",
                    onClick = onPause,
                    modifier = if (pauseTestTag != null) Modifier.testTag(pauseTestTag) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun CapturedRow(captured: List<PieceType>, takerColor: PieceColor, lead: Int) {
    if (captured.isEmpty() && lead <= 0) {
        Spacer(Modifier.heightIn(min = 18.dp))
        return
    }
    val takenColor = if (takerColor == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE
    // A light tray behind the taken pieces, so dark pieces stay visible on the dark bar.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((-4).dp),
        modifier = Modifier.padding(top = 2.dp).clip(AppShapes.chip)
            .background(AppTheme.board.light.copy(alpha = 0.9f)).padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        captured.sortedByDescending { it.materialValue }.forEach {
            ChessPieceIcon(it, takenColor, size = 18.dp)
        }
        if (lead > 0) {
            Spacer(Modifier.width(Spacing.s))
            Text("+$lead", style = AppTheme.type.caption, color = PieceInk.whiteLine)
        }
    }
}
