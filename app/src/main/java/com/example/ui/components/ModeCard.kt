package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

/**
 * A large, tappable card on Home: a small preview on the left, the mode name and a one-line hint,
 * and a chevron. [accent] tints only a thin strip on the left edge, so cards stay calm.
 */
@Composable
fun ModeCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = AppTheme.colors.blue,
    preview: @Composable () -> Unit = {},
) {
    val c = AppTheme.colors
    Surface(
        onClick = onClick,
        shape = AppShapes.card,
        color = c.surface,
        contentColor = c.text,
        border = BorderStroke(1.dp, c.outline),
        modifier = modifier.fillMaxWidth().heightIn(min = 96.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(start = Spacing.s).width(4.dp).height(56.dp).clip(AppShapes.chip).background(accent))
            Box(Modifier.padding(Spacing.m).size(64.dp), contentAlignment = Alignment.Center) { preview() }
            Column(Modifier.weight(1f).padding(vertical = Spacing.m)) {
                Text(title, style = AppTheme.type.heading, color = c.text)
                Spacer(Modifier.heightIn(min = Spacing.xs))
                Text(subtitle, style = AppTheme.type.caption, color = c.muted)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.muted,
                modifier = Modifier.padding(end = Spacing.m),
            )
        }
    }
}
