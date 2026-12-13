package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.SettingsStore
import com.example.data.ThemeMode
import com.example.ui.components.AppTopBar
import com.example.ui.components.BoardSwatch
import com.example.ui.components.ChoiceChips
import com.example.ui.components.SwitchRow
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BoardTheme
import com.example.ui.theme.Spacing

/** The app-wide settings screen, reading and writing [SettingsStore]. */
@Composable
fun SettingsScreen(store: SettingsStore, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val settings by store.settings.collectAsState()
    SettingsContent(
        settings = settings,
        onChange = { change -> store.update(change) },
        onBack = onBack,
        modifier = modifier,
    )
}

/** Stateless settings list, so tests and screenshots can drive it directly. */
@Composable
fun SettingsContent(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AppTopBar(
            title = "Settings",
            onBack = onBack,
            backContentDescription = "Back to home",
            backTestTag = "settings_back_button",
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.m)
                .padding(bottom = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Section("Appearance") {
                Label("Theme")
                ChoiceChips(
                    options = ThemeMode.entries,
                    selected = settings.themeMode,
                    label = { it.label },
                    onSelect = { mode -> onChange { it.copy(themeMode = mode) } },
                    testTagFor = { "theme_${it.name.lowercase()}" },
                )
                Label("Chess board")
                BoardThemePicker(
                    selected = settings.boardTheme,
                    onSelect = { board -> onChange { it.copy(boardTheme = board) } },
                )
                SwitchRow(
                    title = "Board perspective",
                    hint = "Lean the chess board back like a real table",
                    checked = settings.boardPerspective,
                    onCheckedChange = { on -> onChange { it.copy(boardPerspective = on) } },
                    testTag = "settings_perspective_switch",
                )
            }
            Section("Sound and touch") {
                SwitchRow(
                    title = "Sound",
                    hint = "Moves, dice and clock sounds in every game",
                    checked = settings.sound,
                    onCheckedChange = { on -> onChange { it.copy(sound = on) } },
                    testTag = "settings_sound_switch",
                )
                SwitchRow(
                    title = "Vibration",
                    hint = "A short buzz on moves, captures and low time",
                    checked = settings.haptics,
                    onCheckedChange = { on -> onChange { it.copy(haptics = on) } },
                    testTag = "settings_haptics_switch",
                )
            }
            Section("Motion") {
                SwitchRow(
                    title = "Reduce motion",
                    hint = "Pieces jump instead of sliding, and nothing pulses",
                    checked = settings.reducedMotion,
                    onCheckedChange = { on -> onChange { it.copy(reducedMotion = on) } },
                    testTag = "settings_reduced_motion_switch",
                )
            }
            Text(
                "Chess pieces are an original vector set drawn for this app.",
                style = AppTheme.type.caption,
                color = c.muted,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            title,
            style = AppTheme.type.heading,
            color = c.text,
            modifier = Modifier.padding(top = Spacing.s).semantics { heading() },
        )
        Surface(
            shape = AppShapes.card,
            color = c.surface,
            contentColor = c.text,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
                content = content,
            )
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = AppTheme.type.label, color = AppTheme.colors.muted)
}

/** Three board swatches side by side; the chosen one gets a thicker blue frame and a check mark. */
@Composable
private fun BoardThemePicker(selected: BoardTheme, onSelect: (BoardTheme) -> Unit) {
    val c = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        BoardTheme.entries.forEach { board ->
            val isSelected = board == selected
            Surface(
                shape = AppShapes.chip,
                color = if (isSelected) c.raised else c.surface,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) c.blue else c.outline),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 72.dp)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(board) })
                    .testTag("board_theme_${board.name.lowercase()}"),
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.s),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BoardSwatch(theme = board, files = 4, ranks = 2, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        board.label,
                        style = AppTheme.type.label,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    // A check mark, not only the blue frame, shows the choice.
                    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                        if (isSelected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c.blueText, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}
