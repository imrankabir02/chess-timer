package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

/** A centred dialog in the app's style: one card, a title, a short message and its actions. */
@Composable
fun AppDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel(content = content)
    }
}

/** The inside of [AppDialog], separate so screenshots can show it without a window. */
@Composable
fun DialogPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = c.surface,
        contentColor = c.text,
        modifier = modifier.widthIn(max = 420.dp).fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            content = content,
        )
    }
}

/** A dialog title, marked as a heading for TalkBack. */
@Composable
fun DialogTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AppTheme.type.title, color = AppTheme.colors.text, modifier = modifier.semantics { heading() })
}

/** A dialog's message line, in the muted text colour. */
@Composable
fun DialogMessage(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AppTheme.type.body, color = AppTheme.colors.muted, modifier = modifier)
}
