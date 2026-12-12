package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

/** Which fill a [PrimaryButton] uses. Blue is the default action; orange and danger are rare. */
enum class ButtonTone { BLUE, ORANGE, DANGER }

private val ButtonPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.s)

/** The one main action on a screen or sheet: a solid brand fill with dark text. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: ButtonTone = ButtonTone.BLUE,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    val (fill, content) = when (tone) {
        ButtonTone.BLUE -> c.blue to c.onBrand
        ButtonTone.ORANGE -> c.orange to c.onBrand
        ButtonTone.DANGER -> c.danger to c.onDanger
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = Spacing.touch),
        shape = AppShapes.control,
        contentPadding = ButtonPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = fill, contentColor = content,
            disabledContainerColor = c.raised, disabledContentColor = c.muted,
        ),
    ) { ButtonContent(text, icon) }
}

/** A second choice beside a primary one: raised surface, thin outline, normal text colour. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = Spacing.touch),
        shape = AppShapes.control,
        contentPadding = ButtonPadding,
        border = BorderStroke(1.dp, c.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.raised, contentColor = c.text, disabledContentColor = c.muted,
        ),
    ) { ButtonContent(text, icon) }
}

/** A quiet text-only action, such as Cancel. */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.colors.blueText,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = Spacing.touch),
        shape = AppShapes.control,
        colors = ButtonDefaults.textButtonColors(contentColor = color),
    ) { Text(text, style = AppTheme.type.label) }
}

/**
 * An icon with a label underneath, used for the four in-game actions. The label is always shown,
 * so the action never depends on recognising the icon alone.
 */
@Composable
fun LabeledAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.sizeIn(minWidth = 64.dp, minHeight = 56.dp),
        shape = AppShapes.control,
        contentPadding = PaddingValues(horizontal = Spacing.s, vertical = Spacing.xs),
        colors = ButtonDefaults.textButtonColors(contentColor = c.text, disabledContentColor = c.muted.copy(alpha = 0.5f)),
    ) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.heightIn(min = Spacing.xs))
            Text(label, style = AppTheme.type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A bare icon button with a 48dp target. [contentDescription] is what TalkBack reads. */
@Composable
fun IconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = AppTheme.colors.text,
    enabled: Boolean = true,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(Spacing.touch)) {
        Icon(icon, contentDescription = contentDescription, tint = if (enabled) tint else AppTheme.colors.muted)
    }
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.s))
        }
        Box { Text(text, style = AppTheme.type.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}
