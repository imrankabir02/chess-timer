package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.design.Depth
import com.example.ui.design.DepthButton
import com.example.ui.design.depthSlab

// The old 3D dialog pieces, still used by the Ludo and clock screens until they move to the Calm
// tabletop components. They lived in ChessGameScreen.kt before the chess screen was redesigned.

/** The main action of a dialog: a bright 3D key. */
@Composable
internal fun PrimaryKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Depth.CyanDeep,
    enabled: Boolean = true,
    testTag: String? = null
) {
    DepthButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        color = color,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        testTag = testTag
    ) {
        Text(label, fontWeight = FontWeight.Bold, color = Depth.TextHigh, textAlign = TextAlign.Center)
    }
}

/** A quiet secondary action next to a [PrimaryKey]. */
@Composable
internal fun QuietAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Depth.TextMid, fontWeight = FontWeight.SemiBold)
    }
}

/** Shared dialog shell for the game screens: a floating 3D panel. */
@Composable
internal fun DialogCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .depthSlab(RoundedCornerShape(26.dp), color = Depth.Slab, elevation = 24.dp)
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides Depth.TextHigh
        ) {
            Column(modifier = Modifier.padding(22.dp)) { content() }
        }
    }
}
