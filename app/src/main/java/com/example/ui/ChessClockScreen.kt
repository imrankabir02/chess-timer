package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.TimePreset
import com.example.model.ChessTimerState
import com.example.model.GameStatus
import com.example.model.Player
import com.example.model.TimingStyle
import com.example.ui.design.Depth
import com.example.ui.design.DepthBackground
import com.example.ui.design.DepthButton
import com.example.ui.design.DepthIconButton
import com.example.ui.design.depthSlab
import com.example.viewmodel.ChessTimerViewModel
import java.util.Locale

/** The physical clock: two big tap pads facing each other, with the controls between them. */
@Composable
fun ChessClockScreen(
    viewModel: ChessTimerViewModel,
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {}
) {
    val state by viewModel.timerState.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val activePresetId by viewModel.selectedPresetId.collectAsState()

    var showCustomConfig by remember { mutableStateOf(false) }
    var showPresetsOverview by remember { mutableStateOf(false) }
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

    DepthBackground(modifier = modifier.fillMaxSize(), animated = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isPlayerAActive = state.activePlayer == Player.PLAYER_A
            PlayerClockSegment(
                playerName = "Player One",
                timeMs = state.playerATimeMs,
                moveCount = state.playerAMoveCount,
                timingStyle = state.timingStyle,
                incrementSeconds = state.incrementSeconds,
                delaySeconds = state.delaySeconds,
                isActive = isPlayerAActive,
                delayBufferMs = if (isPlayerAActive) state.delayBufferMs else 0L,
                gameStatus = state.gameStatus,
                isRotated = true,
                onTap = { viewModel.onPlayerTap(Player.PLAYER_A) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("player_a_box")
            )

            MiddleControlBar(
                state = state,
                onExit = onExit,
                onPause = { viewModel.pauseGame() },
                onResume = { viewModel.resumeGame() },
                onReset = { guarded { viewModel.resetGame() } },
                onToggleSound = { viewModel.toggleSound() },
                onToggleVibration = { viewModel.toggleVibration() },
                onOpenSavedPresets = { showPresetsOverview = true },
                onOpenCustomSetup = { showCustomConfig = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .padding(horizontal = 10.dp)
            )

            // Presets sit in their own band between the controls and the bottom pad, never on top of
            // a pad, and only before a game starts, so a stray tap cannot wipe a game in progress.
            if (state.gameStatus == GameStatus.SETUP || state.gameStatus == GameStatus.READY) {
                QuickPresetsOverlay(
                    presets = presets,
                    activePresetId = activePresetId,
                    onSelect = { viewModel.selectPreset(it) },
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            val isPlayerBActive = state.activePlayer == Player.PLAYER_B
            PlayerClockSegment(
                playerName = "Player Two",
                timeMs = state.playerBTimeMs,
                moveCount = state.playerBMoveCount,
                timingStyle = state.timingStyle,
                incrementSeconds = state.incrementSeconds,
                delaySeconds = state.delaySeconds,
                isActive = isPlayerBActive,
                delayBufferMs = if (isPlayerBActive) state.delayBufferMs else 0L,
                gameStatus = state.gameStatus,
                isRotated = false,
                onTap = { viewModel.onPlayerTap(Player.PLAYER_B) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("player_b_box")
            )
        }
    }

    if (showCustomConfig) {
        CustomClockBuilderDialog(
            onDismiss = { showCustomConfig = false },
            onSave = { name, totalMs, timingType, incSec, dSec ->
                showCustomConfig = false
                guarded { viewModel.createAndSelectCustomPreset(name, totalMs, timingType, incSec, dSec) }
            }
        )
    }

    if (showPresetsOverview) {
        PresetsOverviewDialog(
            presets = presets,
            activePresetId = activePresetId,
            onDismiss = { showPresetsOverview = false },
            onSelectPreset = {
                showPresetsOverview = false
                guarded { viewModel.selectPreset(it) }
            },
            onDelete = { viewModel.deletePreset(it) }
        )
    }

    pendingWipe?.let { action ->
        Dialog(onDismissRequest = { pendingWipe = null }) {
            DialogCard {
                Text(
                    text = "End this game?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Both clocks go back to the start and the move counts are cleared.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Depth.TextMid
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuietAction(label = "Keep playing", onClick = { pendingWipe = null })
                    Spacer(modifier = Modifier.width(8.dp))
                    PrimaryKey(
                        label = "End game",
                        color = Depth.CoralDeep,
                        onClick = {
                            pendingWipe = null
                            action()
                        },
                        testTag = "confirm_reset_button"
                    )
                }
            }
        }
    }
}

/**
 * One player's tap pad: a huge raised slab that glows cyan while that player's clock runs and
 * sinks a little under the finger. No looping animation lives here, so it stays cheap to draw.
 */
@Composable
fun PlayerClockSegment(
    playerName: String,
    timeMs: Long,
    moveCount: Int,
    timingStyle: TimingStyle,
    incrementSeconds: Int,
    delaySeconds: Int,
    isActive: Boolean,
    delayBufferMs: Long,
    gameStatus: GameStatus,
    isRotated: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowTime = timeMs < 10_000L
    val flagged = gameStatus == GameStatus.FLAG_FALL && timeMs <= 0
    val faceColor by animateColorAsState(
        targetValue = when {
            flagged -> Depth.CoralDeep
            isActive && lowTime -> Depth.Coral
            isActive -> Depth.Cyan
            else -> Depth.Slab
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "padFace"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) Depth.Ink else Depth.TextHigh,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "padText"
    )
    val labelColor = if (isActive) contentColor.copy(alpha = 0.65f) else Depth.TextLow

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(90), label = "padPress")

    val cornerShape = if (isRotated) {
        RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp, topStart = 18.dp, topEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }
    val glow = if (isActive) faceColor else Color.Black

    Box(
        modifier = modifier
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .graphicsLayer {
                val s = 1f - 0.02f * press
                scaleX = s
                scaleY = s
            }
            .shadow(if (isActive) 28.dp else 10.dp, cornerShape, ambientColor = glow, spotColor = glow)
            .clip(cornerShape)
            .background(
                Brush.verticalGradient(
                    listOf(lerp(faceColor, Color.White, 0.22f), faceColor, lerp(faceColor, Color.Black, 0.28f))
                )
            )
            .border(1.dp, Depth.Rim, cornerShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "End my turn",
                onClick = onTap
            )
    ) {
        val contents = @Composable {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = playerName.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 2.4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = labelColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(contentColor.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Moves $moveCount",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            ),
                            color = labelColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // The time is carved into the pad: a soft highlight underneath reads as depth.
                val formattedTime = formatChessClockTime(timeMs)
                val size = when {
                    formattedTime.length > 5 -> 62.sp
                    lowTime -> 88.sp
                    else -> 84.sp
                }
                Text(
                    text = formattedTime,
                    fontSize = size,
                    fontWeight = if (lowTime) FontWeight.Bold else FontWeight.Light,
                    fontFamily = if (lowTime) FontFamily.Monospace else FontFamily.SansSerif,
                    color = if (!isActive && lowTime) Depth.Coral else contentColor,
                    letterSpacing = (-2).sp,
                    maxLines = 1,
                    style = MaterialTheme.typography.displayLarge.copy(
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = if (isActive) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.6f),
                            offset = androidx.compose.ui.geometry.Offset(0f, 4f),
                            blurRadius = 8f
                        )
                    )
                )

                if (timingStyle != TimingStyle.NONE) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                color = contentColor.copy(alpha = if (isActive) 0.15f else 0.08f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        val text = when (timingStyle) {
                            TimingStyle.INCREMENT -> "+${incrementSeconds}s per move"
                            TimingStyle.DELAY -> if (isActive && delayBufferMs > 0) {
                                "Delay " + String.format(Locale.US, "%.1f", delayBufferMs / 1000f)
                            } else {
                                "Delay ${delaySeconds}s"
                            }
                            else -> ""
                        }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            ),
                            color = contentColor.copy(alpha = 0.8f)
                        )
                    }
                }

                if (gameStatus == GameStatus.READY || gameStatus == GameStatus.SETUP) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap here to start your opponent's clock",
                        style = MaterialTheme.typography.bodySmall,
                        color = Depth.TextLow,
                        textAlign = TextAlign.Center
                    )
                }

                if (flagged) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .background(Depth.Ink.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "TIME IS UP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Depth.TextHigh,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp
                            )
                        )
                    }
                }
            }
        }

        if (isRotated) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(180f)
            ) {
                contents()
            }
        } else {
            contents()
        }
    }
}

@Composable
fun MiddleControlBar(
    state: ChessTimerState,
    onExit: () -> Unit = {},
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    onOpenSavedPresets: () -> Unit,
    onOpenCustomSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keySize = 40.dp
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            DepthIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to modes",
                onClick = onExit,
                size = keySize,
                tint = Depth.Violet,
                testTag = "exit_clock_button"
            )
            DepthIconButton(
                icon = if (state.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeMute,
                contentDescription = if (state.soundEnabled) "Turn sound off" else "Turn sound on",
                onClick = onToggleSound,
                size = keySize,
                tint = if (state.soundEnabled) Depth.Violet else Depth.TextLow,
                testTag = "sound_toggle_button"
            )
            DepthIconButton(
                icon = Icons.Default.Vibration,
                contentDescription = if (state.vibrationEnabled) "Turn vibration off" else "Turn vibration on",
                onClick = onToggleVibration,
                size = keySize,
                tint = if (state.vibrationEnabled) Depth.Violet else Depth.TextLow,
                testTag = "vibration_toggle_button"
            )
        }

        val isRunning = state.gameStatus == GameStatus.RUNNING
        val canToggle = isRunning || state.gameStatus == GameStatus.PAUSED
        DepthButton(
            onClick = { if (isRunning) onPause() else onResume() },
            enabled = canToggle,
            modifier = Modifier.size(width = 62.dp, height = 68.dp),
            color = if (isRunning) Depth.VioletDeep else Depth.CyanDeep,
            shape = CircleShape,
            depth = 6.dp,
            contentPadding = PaddingValues(0.dp),
            testTag = "play_pause_button"
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = when {
                        isRunning -> "Pause"
                        canToggle -> "Resume"
                        else -> "Tap a clock to start"
                    },
                    tint = Depth.TextHigh,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            DepthIconButton(
                icon = Icons.Default.Refresh,
                contentDescription = "Reset clock",
                onClick = onReset,
                size = keySize,
                tint = Depth.Violet,
                testTag = "reset_clock_button"
            )
            DepthIconButton(
                icon = Icons.Default.History,
                contentDescription = "Saved presets",
                onClick = onOpenSavedPresets,
                size = keySize,
                tint = Depth.Violet,
                testTag = "history_presets_button"
            )
            DepthIconButton(
                icon = Icons.Default.Settings,
                contentDescription = "Make a custom time control",
                onClick = onOpenCustomSetup,
                size = keySize,
                tint = Depth.Violet,
                testTag = "settings_clock_button"
            )
        }
    }
}

/** A row of 3D keys for the most-used presets. */
@Composable
fun QuickPresetsOverlay(
    presets: List<TimePreset>,
    activePresetId: Int?,
    onSelect: (TimePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(presets.take(6)) { preset ->
            val isSelected = preset.id == activePresetId
            DepthButton(
                onClick = { onSelect(preset) },
                color = if (isSelected) Depth.CyanDeep else Depth.SlabHigh,
                shape = RoundedCornerShape(14.dp),
                depth = 4.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = Depth.TextHigh
                )
            }
        }
    }
}

@Composable
fun CustomClockBuilderDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, totalTimeMs: Long, style: TimingStyle, incSec: Int, dSec: Int) -> Unit
) {
    var minutes by remember { mutableStateOf(5.0f) }
    var seconds by remember { mutableStateOf(0.0f) }
    var incSecs by remember { mutableStateOf(0.0f) }
    var delaySecs by remember { mutableStateOf(0.0f) }
    var timingMode by remember { mutableStateOf(TimingStyle.NONE) }
    var presetName by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = Depth.Slab,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(28.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = "Custom time control",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Minutes slider
                Text(
                    text = "Minutes: ${minutes.toInt()}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    IconButton(
                        onClick = { if (minutes > 0f) minutes = (minutes - 1f).coerceAtLeast(0f) },
                        modifier = Modifier.size(36.dp).testTag("minutes_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease minutes",
                            tint = Depth.Violet
                        )
                    }
                    Slider(
                        value = minutes,
                        onValueChange = { minutes = it },
                        valueRange = 0f..180f,
                        colors = SliderDefaults.colors(
                            activeTrackColor = Depth.Violet,
                            thumbColor = Depth.Violet
                        ),
                        modifier = Modifier.weight(1f).testTag("minutes_slider")
                    )
                    IconButton(
                        onClick = { if (minutes < 180f) minutes = (minutes + 1f).coerceAtMost(180f) },
                        modifier = Modifier.size(36.dp).testTag("minutes_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase minutes",
                            tint = Depth.Violet
                        )
                    }
                }

                // Seconds slider
                Text(
                    text = "Seconds: ${seconds.toInt()}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    IconButton(
                        onClick = { if (seconds > 0f) seconds = (seconds - 1f).coerceAtLeast(0f) },
                        modifier = Modifier.size(36.dp).testTag("seconds_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease seconds",
                            tint = Depth.Violet
                        )
                    }
                    Slider(
                        value = seconds,
                        onValueChange = { seconds = it },
                        valueRange = 0f..59f,
                        colors = SliderDefaults.colors(
                            activeTrackColor = Depth.Violet,
                            thumbColor = Depth.Violet
                        ),
                        modifier = Modifier.weight(1f).testTag("seconds_slider")
                    )
                    IconButton(
                        onClick = { if (seconds < 59f) seconds = (seconds + 1f).coerceAtMost(59f) },
                        modifier = Modifier.size(36.dp).testTag("seconds_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase seconds",
                            tint = Depth.Violet
                        )
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 12.dp))

                // Timer Delay Mode Switcher
                Text(
                    text = "Extra time per move",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val styles = listOf(
                        Triple(TimingStyle.NONE, "None", Icons.Default.HourglassBottom),
                        Triple(TimingStyle.INCREMENT, "Fischer", Icons.Default.Add),
                        Triple(TimingStyle.DELAY, "Delay", Icons.Default.HourglassTop)
                    )

                    styles.forEach { (style, label, icon) ->
                        val isSelected = timingMode == style
                        val borderCol = if (isSelected) Depth.Violet else Color.White.copy(alpha = 0.15f)
                        val bgCol = if (isSelected) Depth.Violet.copy(alpha = 0.15f) else Color.Transparent

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgCol)
                                .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                                .clickable { timingMode = style }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSelected) Depth.Violet else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Depth.Violet else Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Conditionally show delay or increment parameters
                if (timingMode == TimingStyle.INCREMENT) {
                    Text(
                        text = "Fischer Increment (seconds): ${incSecs.toInt()}s",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    ) {
                        IconButton(
                            onClick = { if (incSecs > 0f) incSecs = (incSecs - 1f).coerceAtLeast(0f) },
                            modifier = Modifier.size(36.dp).testTag("increment_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease increment",
                                tint = Depth.Violet
                            )
                        }
                        Slider(
                            value = incSecs,
                            onValueChange = { incSecs = it },
                            valueRange = 0f..60f,
                            colors = SliderDefaults.colors(
                                activeTrackColor = Depth.Violet,
                                thumbColor = Depth.Violet
                            ),
                            modifier = Modifier.weight(1f).testTag("increment_slider")
                        )
                        IconButton(
                            onClick = { if (incSecs < 60f) incSecs = (incSecs + 1f).coerceAtMost(60f) },
                            modifier = Modifier.size(36.dp).testTag("increment_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase increment",
                                tint = Depth.Violet
                            )
                        }
                    }
                }

                if (timingMode == TimingStyle.DELAY) {
                    Text(
                        text = "Simple USCF delay (seconds): ${delaySecs.toInt()}s",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    ) {
                        IconButton(
                            onClick = { if (delaySecs > 0f) delaySecs = (delaySecs - 1f).coerceAtLeast(0f) },
                            modifier = Modifier.size(36.dp).testTag("delay_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease delay",
                                tint = Depth.Violet
                            )
                        }
                        Slider(
                            value = delaySecs,
                            onValueChange = { delaySecs = it },
                            valueRange = 0f..60f,
                            colors = SliderDefaults.colors(
                                activeTrackColor = Depth.Violet,
                                thumbColor = Depth.Violet
                            ),
                            modifier = Modifier.weight(1f).testTag("delay_slider")
                        )
                        IconButton(
                            onClick = { if (delaySecs < 60f) delaySecs = (delaySecs + 1f).coerceAtMost(60f) },
                            modifier = Modifier.size(36.dp).testTag("delay_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase delay",
                                tint = Depth.Violet
                            )
                        }
                    }
                }

                // Custom Title (Optional)
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Name (optional)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Depth.Violet,
                        focusedLabelColor = Depth.Violet,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        unfocusedLabelColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("preset_name_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Actions buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White.copy(alpha = 0.8f))
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val computedMinutes = minutes.toInt()
                            val computedSeconds = seconds.toInt()
                            val totalTimeMs = (computedMinutes * 60 + computedSeconds) * 1000L
                            
                            // Prevent empty setup
                            if (totalTimeMs > 0) {
                                onSave(
                                    presetName,
                                    totalTimeMs,
                                    timingMode,
                                    incSecs.toInt(),
                                    delaySecs.toInt()
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Depth.Violet, contentColor = Depth.Ink),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("apply_preset_submit")
                    ) {
                        Text("Apply & Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PresetsOverviewDialog(
    presets: List<TimePreset>,
    activePresetId: Int?,
    onDismiss: () -> Unit,
    onSelectPreset: (TimePreset) -> Unit,
    onDelete: (Int) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = Depth.Slab,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "Saved presets",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                if (presets.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "None available",
                                tint = Color.White.copy(alpha = 0.4f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No presets yet",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .height(300.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val isSelected = preset.id == activePresetId
                            val borderCol = if (isSelected) Depth.Violet else Color.Transparent
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPreset(preset) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.03f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preset.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = if (isSelected) Depth.Violet else Color.White
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        
                                        val subLabel = when (preset.timingStyle) {
                                            "INCREMENT" -> "${preset.incrementSeconds}s Fischer Increment"
                                            "DELAY" -> "${preset.delaySeconds}s USCF Delay"
                                            else -> "Sudden Death"
                                        }
                                        Text(
                                            text = subLabel,
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.5f)
                                        )
                                    }

                                    if (preset.isCustom) {
                                        IconButton(
                                            onClick = { onDelete(preset.id) },
                                            colors = IconButtonDefaults.iconButtonColors(contentColor = Depth.Coral)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete Custom Preset"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f), contentColor = Color.White)
                ) {
                    Text("Close")
                }
            }
        }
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
