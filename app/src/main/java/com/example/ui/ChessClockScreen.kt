package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TimePreset
import com.example.model.ChessTimerState
import com.example.model.GameStatus
import com.example.model.Player
import com.example.model.TimingStyle
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppDialog
import com.example.ui.components.ButtonTone
import com.example.ui.components.ChoiceChips
import com.example.ui.components.ClockPad
import com.example.ui.components.DialogMessage
import com.example.ui.components.DialogTitle
import com.example.ui.components.IconAction
import com.example.ui.components.PadTone
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.SheetLabel
import com.example.ui.components.SwitchRow
import com.example.ui.components.TextAction
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing
import com.example.viewmodel.ChessTimerViewModel
import java.util.Locale

/** A clock reading under this many milliseconds counts as low time. */
internal const val CLOCK_LOW_TIME_MS = 10_000L

/** Everything the clock screen can ask for. Defaults do nothing, which keeps tests short. */
data class ClockActions(
    val onExit: () -> Unit = {},
    val onTap: (Player) -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onReset: () -> Unit = {},
    val onNewGame: () -> Unit = {},
    val onOpenPresets: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

/**
 * The clock for a physical board: two full-height pads facing each other (Orange on the far side,
 * turned 180°, Blue on the near side) with one slim bar between them. Presets and the sound and
 * vibration switches live in bottom sheets, so the bar keeps five controls.
 */
@Composable
fun ChessClockScreen(
    viewModel: ChessTimerViewModel,
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
) {
    val state by viewModel.timerState.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val activePresetId by viewModel.selectedPresetId.collectAsState()

    var showPresets by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }
    // Anything that would throw away a game in progress waits here for a yes.
    var pendingWipe by remember { mutableStateOf<(() -> Unit)?>(null) }
    val gameInProgress = state.gameStatus == GameStatus.RUNNING || state.gameStatus == GameStatus.PAUSED
    fun guarded(action: () -> Unit) {
        if (gameInProgress) pendingWipe = action else action()
    }

    // The clock is useless if the screen sleeps between moves.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // One buzz when the running clock drops into low time, so the warning is felt as well as seen.
    val haptics = LocalHapticFeedback.current
    val runningLow = state.gameStatus == GameStatus.RUNNING &&
        state.activePlayer?.let { timeOf(state, it) < CLOCK_LOW_TIME_MS } == true
    LaunchedEffect(runningLow, state.activePlayer) {
        if (runningLow && state.vibrationEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    ChessClockContent(
        state = state,
        modifier = modifier,
        actions = ClockActions(
            onExit = onExit,
            onTap = { viewModel.onPlayerTap(it) },
            onPause = { viewModel.pauseGame() },
            onResume = { viewModel.resumeGame() },
            onReset = { guarded { viewModel.resetGame() } },
            onNewGame = { viewModel.resetGame() },
            onOpenPresets = { showPresets = true },
            onOpenSettings = { showSettings = true },
        ),
    )

    if (showPresets) {
        AppBottomSheet(title = "Time control", onDismiss = { showPresets = false }) {
            ClockPresetsContent(
                presets = presets,
                activePresetId = activePresetId,
                onSelect = { id ->
                    showPresets = false
                    presets.firstOrNull { it.id == id }?.let { preset -> guarded { viewModel.selectPreset(preset) } }
                },
                onDelete = { viewModel.deletePreset(it) },
                onCustom = {
                    showPresets = false
                    showCustom = true
                },
            )
        }
    }

    if (showSettings) {
        AppBottomSheet(title = "Clock settings", onDismiss = { showSettings = false }) {
            ClockSettingsContent(
                soundEnabled = state.soundEnabled,
                vibrationEnabled = state.vibrationEnabled,
                onToggleSound = { viewModel.toggleSound() },
                onToggleVibration = { viewModel.toggleVibration() },
            )
        }
    }

    if (showCustom) {
        CustomClockBuilderDialog(
            onDismiss = { showCustom = false },
            onSave = { name, totalMs, timingType, incSec, dSec ->
                showCustom = false
                guarded { viewModel.createAndSelectCustomPreset(name, totalMs, timingType, incSec, dSec) }
            },
        )
    }

    pendingWipe?.let { action ->
        AppDialog(onDismiss = { pendingWipe = null }) {
            EndClockGameContent(
                onConfirm = {
                    pendingWipe = null
                    action()
                },
                onKeep = { pendingWipe = null },
            )
        }
    }
}

/** The two pads and the bar, drawn from [state] alone. */
@Composable
fun ChessClockContent(
    state: ChessTimerState,
    modifier: Modifier = Modifier,
    actions: ClockActions = ClockActions(),
) {
    val c = AppTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s),
    ) {
        Pad(
            state, Player.PLAYER_A, actions,
            Modifier.weight(1f).fillMaxWidth().padding(top = Spacing.s).testTag("player_a_box"),
        )
        ClockBar(state, actions, Modifier.fillMaxWidth().height(64.dp))
        Pad(
            state, Player.PLAYER_B, actions,
            Modifier.weight(1f).fillMaxWidth().padding(bottom = Spacing.s).testTag("player_b_box"),
        )
    }
}

@Composable
private fun Pad(state: ChessTimerState, player: Player, actions: ClockActions, modifier: Modifier) {
    val time = timeOf(state, player)
    val flagged = state.gameStatus == GameStatus.FLAG_FALL && time <= 0
    ClockPad(
        timeText = formatChessClockTime(time),
        tone = if (player == Player.PLAYER_A) PadTone.ORANGE else PadTone.BLUE,
        isRunning = state.gameStatus == GameStatus.RUNNING && state.activePlayer == player,
        onTap = { actions.onTap(player) },
        detail = padDetail(state, player),
        lowTime = time < CLOCK_LOW_TIME_MS,
        flagged = flagged,
        rotated = player == Player.PLAYER_A,
        enabled = state.gameStatus != GameStatus.FLAG_FALL,
        modifier = modifier,
    )
}

/**
 * The slim bar between the pads: back and the time control on the left, the one main button in
 * the middle, reset and settings on the right. Equal side weights keep the main button centred.
 */
@Composable
private fun ClockBar(state: ChessTimerState, actions: ClockActions, modifier: Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            IconAction(
                Icons.AutoMirrored.Filled.ArrowBack, "Back to modes", actions.onExit,
                Modifier.testTag("exit_clock_button"),
            )
            TimeControlChip(timeControlLabel(state), actions.onOpenPresets, Modifier.weight(1f, fill = false))
        }
        MainClockButton(state, actions)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
            IconAction(Icons.Filled.Refresh, "Reset clock", actions.onReset, Modifier.testTag("reset_clock_button"))
            IconAction(Icons.Filled.Settings, "Clock settings", actions.onOpenSettings, Modifier.testTag("settings_clock_button"))
        }
    }
}

/** Shows the current time control; tapping it opens the presets. */
@Composable
private fun TimeControlChip(label: String, onClick: () -> Unit, modifier: Modifier) {
    val c = AppTheme.colors
    Surface(
        onClick = onClick,
        shape = AppShapes.chip,
        color = c.raised,
        contentColor = c.text,
        modifier = modifier
            .heightIn(min = Spacing.touch)
            .testTag("history_presets_button")
            .semantics { contentDescription = "Time control $label. Change time control" },
    ) {
        Box(Modifier.padding(horizontal = Spacing.m - Spacing.xs), contentAlignment = Alignment.Center) {
            Text(label, style = AppTheme.type.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The round button in the middle. It pauses a running clock, resumes a paused one and starts a new
 * game after a flag falls. Before the first tap it stays greyed out, because a pad starts the game.
 */
@Composable
private fun MainClockButton(state: ChessTimerState, actions: ClockActions) {
    val c = AppTheme.colors
    val status = state.gameStatus
    val (icon, label, onClick) = when (status) {
        GameStatus.RUNNING -> Triple(Icons.Filled.Pause, "Pause", actions.onPause)
        GameStatus.PAUSED -> Triple(Icons.Filled.PlayArrow, "Resume", actions.onResume)
        GameStatus.FLAG_FALL -> Triple(Icons.Filled.Replay, "New game", actions.onNewGame)
        else -> Triple(Icons.Filled.Pause, "Tap a clock to start", {})
    }
    val enabled = status != GameStatus.SETUP && status != GameStatus.READY
    val filled = status == GameStatus.PAUSED || status == GameStatus.FLAG_FALL
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (filled) c.blue else c.raised,
        contentColor = when {
            filled -> c.onBrand
            enabled -> c.text
            else -> c.muted.copy(alpha = 0.6f)
        },
        modifier = Modifier
            .padding(horizontal = Spacing.xs)
            .size(56.dp)
            .testTag("play_pause_button")
            .semantics { contentDescription = label; role = Role.Button },
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp)) }
    }
}

/** The presets sheet: standard controls as chips, saved ones as rows, and a way to make a new one. */
@Composable
fun ColumnScope.ClockPresetsContent(
    presets: List<TimePreset>,
    activePresetId: Int?,
    onSelect: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onCustom: () -> Unit,
) {
    val standard = presets.filter { !it.isCustom }
    val saved = presets.filter { it.isCustom }
    if (standard.isNotEmpty()) {
        SheetLabel("Standard")
        ChoiceChips(
            options = standard.map { it.id },
            selected = activePresetId ?: -1,
            label = { id -> standard.first { it.id == id }.name },
            onSelect = onSelect,
            testTagFor = { "preset_$it" },
        )
    }
    if (saved.isNotEmpty()) {
        SheetLabel("Your time controls")
        saved.forEach { preset ->
            SavedPresetRow(preset, preset.id == activePresetId, { onSelect(preset.id) }, { onDelete(preset.id) })
        }
    }
    SecondaryButton(
        text = "Custom time control",
        icon = Icons.Filled.Add,
        onClick = onCustom,
        modifier = Modifier.fillMaxWidth().testTag("custom_time_button"),
    )
}

@Composable
private fun SavedPresetRow(preset: TimePreset, selected: Boolean, onSelect: () -> Unit, onDelete: () -> Unit) {
    val c = AppTheme.colors
    Surface(
        shape = AppShapes.chip,
        color = if (selected) c.raised else c.surface,
        contentColor = c.text,
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.blue else c.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = Spacing.touch)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                    .testTag("preset_${preset.id}")
                    .padding(horizontal = Spacing.m, vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = c.blueText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.s))
                }
                Column {
                    Text(preset.name, style = AppTheme.type.label)
                    Text(presetSummary(preset), style = AppTheme.type.caption, color = c.muted)
                }
            }
            IconAction(
                Icons.Filled.Delete, "Delete ${preset.name}", onDelete,
                Modifier.testTag("delete_preset_${preset.id}"), tint = c.muted,
            )
        }
    }
}

/** The clock's own settings. These switches change the same values the old bar buttons did. */
@Composable
fun ColumnScope.ClockSettingsContent(
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
) {
    SwitchRow(
        title = "Sound",
        checked = soundEnabled,
        onCheckedChange = { onToggleSound() },
        hint = "A beep on each tap",
        testTag = "sound_toggle_button",
    )
    SwitchRow(
        title = "Vibration",
        checked = vibrationEnabled,
        onCheckedChange = { onToggleVibration() },
        hint = "A buzz on each tap and when time runs low",
        testTag = "vibration_toggle_button",
    )
}

/** Asked before anything that would wipe a game in progress. */
@Composable
fun ColumnScope.EndClockGameContent(onConfirm: () -> Unit, onKeep: () -> Unit) {
    DialogTitle("End this game?")
    DialogMessage("Both clocks go back to the start and the move counts are cleared.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        TextAction("Keep playing", onKeep)
        Spacer(Modifier.width(Spacing.s))
        PrimaryButton("End game", onConfirm, Modifier.testTag("confirm_reset_button"), tone = ButtonTone.DANGER)
    }
}

internal fun timeOf(state: ChessTimerState, player: Player): Long =
    if (player == Player.PLAYER_A) state.playerATimeMs else state.playerBTimeMs

/** The time control in chess shorthand: "3+2" for increment, "5 d3" for delay, "10+0" for neither. */
internal fun timeControlLabel(state: ChessTimerState): String {
    val ms = state.initialTimeMs
    val base = if (ms % 60_000L == 0L) "${ms / 60_000L}" else String.format(Locale.US, "%d:%02d", ms / 60_000L, (ms % 60_000L) / 1000L)
    return when (state.timingStyle) {
        TimingStyle.INCREMENT -> "$base+${state.incrementSeconds}"
        TimingStyle.DELAY -> "$base d${state.delaySeconds}"
        TimingStyle.NONE -> "$base+0"
    }
}

/** The small line under a pad's digits: what to do before the start, then moves and extra time. */
internal fun padDetail(state: ChessTimerState, player: Player): String? {
    val moves = if (player == Player.PLAYER_A) state.playerAMoveCount else state.playerBMoveCount
    val active = state.activePlayer == player
    return when (state.gameStatus) {
        GameStatus.SETUP, GameStatus.READY -> "Tap here to start the other clock"
        GameStatus.FLAG_FALL -> if (timeOf(state, player) > 0) "Wins on time" else "Moves $moves"
        GameStatus.PAUSED -> "Paused · moves $moves"
        GameStatus.RUNNING -> when (state.timingStyle) {
            TimingStyle.INCREMENT -> "Moves $moves · +${state.incrementSeconds}s"
            TimingStyle.DELAY -> if (active && state.delayBufferMs > 0) {
                "Moves $moves · delay " + String.format(Locale.US, "%.1fs", state.delayBufferMs / 1000f)
            } else {
                "Moves $moves · delay ${state.delaySeconds}s"
            }
            TimingStyle.NONE -> "Moves $moves"
        }
    }
}

/** One line under a saved preset's name. */
internal fun presetSummary(preset: TimePreset): String {
    val ms = preset.initialTimeMs
    val base = if (ms % 60_000L == 0L) "${ms / 60_000L} min" else String.format(Locale.US, "%d:%02d", ms / 60_000L, (ms % 60_000L) / 1000L)
    return when (preset.timingStyle) {
        "INCREMENT" -> "$base · +${preset.incrementSeconds}s per move"
        "DELAY" -> "$base · ${preset.delaySeconds}s delay per move"
        else -> "$base · no extra time"
    }
}

/**
 * Formats a clock reading: `H:MM:SS` from an hour up, `MM:SS` below that, and tenths of a second
 * in the last ten seconds. Always uses Western digits and a full stop, whatever the phone's language.
 */
fun formatChessClockTime(timeMs: Long): String {
    val clamped = timeMs.coerceAtLeast(0L)
    return when {
        clamped >= 3_600_000L -> {
            val hours = clamped / 3_600_000L
            val minutes = (clamped % 3_600_000L) / 60_000L
            val seconds = (clamped % 60_000L) / 1000L
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        }
        clamped >= 10_000L -> {
            val minutes = clamped / 60_000L
            val seconds = (clamped % 60_000L) / 1000L
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
        else -> String.format(Locale.US, "%.1f", clamped / 1000f)
    }
}
