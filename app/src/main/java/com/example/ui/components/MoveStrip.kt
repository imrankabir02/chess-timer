package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

/**
 * The move list as one scrolling line ("1. e4 e5  2. Nf3 Nc6"). It keeps the newest move in view and
 * marks it with a raised chip. The whole strip reads as one sentence for TalkBack.
 */
@Composable
fun MoveStrip(
    moves: List<String>,
    modifier: Modifier = Modifier,
    emptyText: String = "No moves yet",
) {
    val c = AppTheme.colors
    val pairs = moves.chunked(2)
    val state = rememberLazyListState()
    LaunchedEffect(pairs.size, moves.size) {
        if (pairs.isNotEmpty()) state.scrollToItem(pairs.lastIndex)
    }
    val spoken = if (moves.isEmpty()) emptyText else "Moves: " + pairs.mapIndexed { i, p -> "${i + 1}. ${p.joinToString(" ")}" }.joinToString(", ")
    if (moves.isEmpty()) {
        Text(
            emptyText, style = AppTheme.type.caption, color = c.muted,
            modifier = modifier.fillMaxWidth().heightIn(min = 32.dp).padding(horizontal = Spacing.m, vertical = Spacing.s),
        )
        return
    }
    LazyRow(
        state = state,
        modifier = modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
        contentPadding = PaddingValues(horizontal = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(pairs) { index, pair ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text("${index + 1}.", style = AppTheme.type.caption, color = c.muted)
                pair.forEachIndexed { j, san ->
                    val newest = index == pairs.lastIndex && j == pair.lastIndex
                    Text(
                        san,
                        style = AppTheme.type.label,
                        color = c.text,
                        modifier = if (newest) Modifier.clip(AppShapes.chip).background(c.raised)
                            .padding(horizontal = Spacing.s, vertical = 2.dp) else Modifier,
                    )
                }
            }
        }
    }
}
