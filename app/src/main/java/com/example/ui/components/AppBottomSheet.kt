package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

/**
 * The one sheet style used for game setup, More, presets and game over. The body scrolls, so it
 * still fits on a small phone with a large font.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    titleTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = AppTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = AppShapes.sheet,
        containerColor = c.surface,
        contentColor = c.text,
        scrimColor = c.scrim,
        modifier = modifier,
    ) {
        SheetBody(title = title, titleTestTag = titleTestTag, content = content)
    }
}

/** The inside of [AppBottomSheet], separate so previews and screenshots can show it flat. */
@Composable
fun SheetBody(
    title: String,
    modifier: Modifier = Modifier,
    titleTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.l)
            .padding(bottom = Spacing.l)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            title,
            style = AppTheme.type.title,
            color = AppTheme.colors.text,
            modifier = Modifier
                .semantics { heading() }
                .then(if (titleTestTag != null) Modifier.testTag(titleTestTag) else Modifier),
        )
        content()
    }
}

/** A small muted caption above a group of choices inside a sheet. */
@Composable
fun SheetLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AppTheme.type.caption, color = AppTheme.colors.muted, modifier = modifier)
}
