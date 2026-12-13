package com.example.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

enum class BannerTone { INFO, SUCCESS, WARNING, DANGER, OFFLINE }

/**
 * A one-line notice above or below the board ("Check", "Connection lost"). Each tone has its own
 * icon as well as its own colour, and TalkBack announces the text when it changes.
 */
@Composable
fun StatusBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: BannerTone = BannerTone.INFO,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = AppTheme.colors
    val (accent, toneIcon) = toneStyle(tone)
    Surface(
        shape = AppShapes.control,
        color = c.surface,
        contentColor = c.text,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.heightIn(min = Spacing.touch).padding(start = Spacing.m, end = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon ?: toneIcon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.s))
            Text(text, style = AppTheme.type.label, modifier = Modifier.weight(1f).padding(vertical = Spacing.s))
            if (actionLabel != null && onAction != null) {
                TextAction(actionLabel, onAction)
            }
        }
    }
}

@Composable
private fun toneStyle(tone: BannerTone): Pair<androidx.compose.ui.graphics.Color, ImageVector> {
    val c = AppTheme.colors
    return when (tone) {
        BannerTone.INFO -> c.blueText to Icons.Filled.Info
        BannerTone.SUCCESS -> c.success to Icons.Filled.CheckCircle
        BannerTone.WARNING -> c.orangeText to Icons.Filled.Warning
        BannerTone.DANGER -> c.danger to Icons.Filled.Warning
        BannerTone.OFFLINE -> c.danger to Icons.Filled.WifiOff
    }
}
