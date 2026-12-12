package com.example.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.chess.ChessDifficulty
import com.example.chess.GameEndReason
import com.example.chess.GameOutcome
import com.example.chess.GameResult
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.model.ChessGameUiState
import com.example.model.ChessOpponent
import com.example.model.ChessSetup
import com.example.model.ChessSide
import com.example.model.GameTimeControl
import com.example.model.NearbyPeer
import com.example.model.NearbyPhase
import com.example.model.NearbyRole
import com.example.model.NearbySession
import com.example.model.PendingPromotion
import com.example.model.TimingStyle
import com.example.nearby.NearbyPermissions
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppDialog
import com.example.ui.components.BannerTone
import com.example.ui.components.ButtonTone
import com.example.ui.components.ChessPieceIcon
import com.example.ui.components.ChoiceChips
import com.example.ui.components.DialogMessage
import com.example.ui.components.DialogTitle
import com.example.ui.components.IconAction
import com.example.ui.components.LabeledAction
import com.example.ui.components.MoveStrip
import com.example.ui.components.PlayerBar
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.SheetLabel
import com.example.ui.components.StatusBanner
import com.example.ui.components.SwitchRow
import com.example.ui.components.TextAction
import com.example.ui.components.pieceLabel
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing
import com.example.viewmodel.ChessGameViewModel

/** What a player can ask of the chess screen. Kept in one place so previews can pass no-ops. */
data class ChessActions(
    val onExit: () -> Unit = {},
    val onSquare: (Int) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onFlip: () -> Unit = {},
    val onDraw: () -> Unit = {},
    val onMore: () -> Unit = {},
    val onTogglePause: () -> Unit = {},
    val onDismissNotice: () -> Unit = {},
)

/**
 * A game of chess on this phone, against a friend, the computer or a nearby phone.
 *
 * [openSetup] opens on the setup sheet (Home's "Play chess"), [resume] picks up the saved game
 * (Home's "Continue"), and [startWithNearby] opens the setup on the two-phones choice.
 */
@Composable
fun ChessGameScreen(
    viewModel: ChessGameViewModel,
    modifier: Modifier = Modifier,
    startWithNearby: Boolean = false,
    openSetup: Boolean = false,
    resume: Boolean = false,
    onExit: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val timeControls by viewModel.timeControls.collectAsState()
    val context = LocalContext.current

    var showNewGame by remember { mutableStateOf(false) }
    var newGameOnNearby by remember { mutableStateOf(startWithNearby) }
    var showMore by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }
    var showDrawConfirm by remember { mutableStateOf(false) }
    var showPermissionHelp by remember { mutableStateOf(false) }
    var lostDialogDismissed by remember { mutableStateOf(false) }

    // Nearby play needs Bluetooth and Wi-Fi permissions; the action waits until they are granted.
    var pendingNearbyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val action = pendingNearbyAction
        pendingNearbyAction = null
        if (results.values.all { it }) action?.invoke() else showPermissionHelp = true
    }
    fun withNearbyPermissions(action: () -> Unit) {
        val missing = NearbyPermissions.required().filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            action()
        } else {
            pendingNearbyAction = action
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    // Continue goes straight back to the board. Otherwise the setup sheet comes first: from "Play
    // chess", from "Chess on two phones", or before the very first game.
    // Runs once per visit, not again when the phone is rotated mid-game.
    var entryHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (entryHandled) return@LaunchedEffect
        entryHandled = true
        val resumed = resume && viewModel.continueSavedGame()
        if (!resumed && (openSetup || !state.setupSeen || (startWithNearby && state.nearby == null))) {
            showNewGame = true
        }
    }

    // A game on this phone pauses (and is saved) when you leave it, so nobody's clock runs while
    // they can't see it.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onScreenHidden() }
    DisposableEffect(Unit) {
        onDispose { viewModel.onScreenHidden() }
    }

    // A chess clock is useless if the screen sleeps mid-game.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // A new connection problem should always be shown, even if an earlier one was waved away.
    LaunchedEffect(state.nearby?.phase) {
        if (state.nearby?.phase != NearbyPhase.DISCONNECTED) lostDialogDismissed = false
    }

    ChessGameContent(
        state = state,
        modifier = modifier,
        actions = ChessActions(
            onExit = onExit,
            onSquare = { viewModel.onSquareTapped(it) },
            onUndo = { viewModel.undo() },
            onFlip = { viewModel.flipBoard() },
            onDraw = { showDrawConfirm = true },
            onMore = { showMore = true },
            onTogglePause = { viewModel.toggleClock() },
            onDismissNotice = { viewModel.dismissNotice() },
        ),
    )

    if (showMore) {
        AppBottomSheet(title = "Game", onDismiss = { showMore = false }) {
            MoreSheetContent(
                state = state,
                onNewGame = {
                    showMore = false
                    if (state.nearby != null) viewModel.requestRematch() else showNewGame = true
                },
                onResign = {
                    showMore = false
                    showResignConfirm = true
                },
                onToggleSound = { viewModel.toggleSound() },
                onToggleAutoFlip = { viewModel.toggleAutoFlip() },
                onTogglePerspective = { viewModel.toggleBoardTilt() },
            )
        }
    }

    state.pendingPromotion?.let { pending ->
        PromotionDialog(
            pending = pending,
            onPick = { viewModel.choosePromotion(it) },
            onDismiss = { viewModel.cancelPromotion() }
        )
    }

    if (showNewGame) {
        val remembered = remember { viewModel.rememberedChoice() }
        AppBottomSheet(
            title = "New game",
            onDismiss = {
                showNewGame = false
                newGameOnNearby = false
                viewModel.markSetupSeen()
            },
        ) {
            ChessSetupContent(
                timeControls = timeControls,
                initialTimeControl = remembered?.second ?: state.timeControl,
                initialSetup = remembered?.first ?: state.setup,
                startOnNearby = newGameOnNearby,
                autoFlip = state.autoFlip,
                onToggleAutoFlip = { viewModel.toggleAutoFlip() },
                onStart = { timeControl, setup ->
                    viewModel.newGame(timeControl, setup)
                    showNewGame = false
                    newGameOnNearby = false
                },
                onHostNearby = { timeControl, side ->
                    showNewGame = false
                    newGameOnNearby = false
                    viewModel.markSetupSeen()
                    withNearbyPermissions { viewModel.hostNearby(timeControl, side) }
                },
                onJoinNearby = {
                    showNewGame = false
                    newGameOnNearby = false
                    viewModel.markSetupSeen()
                    withNearbyPermissions { viewModel.joinNearby() }
                },
            )
        }
    }

    val nearby = state.nearby
    if (nearby != null && !nearby.inGame) {
        AppBottomSheet(title = nearbyTitle(nearby), onDismiss = { viewModel.leaveNearby() }) {
            NearbyLobbyContent(
                session = nearby,
                onConnect = { viewModel.connectTo(it) },
                onRetry = {
                    viewModel.leaveNearby()
                    newGameOnNearby = true
                    showNewGame = true
                },
                onCancel = { viewModel.leaveNearby() }
            )
        }
    } else if (nearby != null && nearby.phase == NearbyPhase.DISCONNECTED && !lostDialogDismissed) {
        ConfirmDialog(
            title = "Connection lost",
            message = nearby.message ?: "The other phone is no longer connected.",
            confirmLabel = "Leave game",
            dismissLabel = "Look at the board",
            onConfirm = { viewModel.leaveNearby() },
            onDismiss = { lostDialogDismissed = true }
        )
    }

    if (state.incomingDrawOffer) {
        ConfirmDialog(
            title = "${nearby?.opponentLabel ?: "Your opponent"} offers a draw",
            message = "Accept and the game ends with the point split.",
            confirmLabel = "Accept draw",
            dismissLabel = "Play on",
            onConfirm = { viewModel.acceptDraw() },
            onDismiss = { viewModel.declineDraw() }
        )
    }

    if (showPermissionHelp) {
        ConfirmDialog(
            title = "Nearby devices is off",
            message = "Playing on two phones uses Bluetooth and Wi-Fi to find the other phone. " +
                "Allow nearby devices for this app in your phone's settings, then try again.",
            confirmLabel = "Open settings",
            onConfirm = {
                showPermissionHelp = false
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            },
            onDismiss = { showPermissionHelp = false }
        )
    }

    if (showResignConfirm) {
        ResignDialog(
            state = state,
            onResign = { color ->
                viewModel.resign(color)
                showResignConfirm = false
            },
            onDismiss = { showResignConfirm = false }
        )
    }

    if (showDrawConfirm) {
        val opponent = nearby?.opponentLabel
        ConfirmDialog(
            title = if (state.vsComputer || state.isNearbyGame) "Offer a draw?" else "Agree a draw?",
            message = when {
                state.isNearbyGame -> "$opponent gets the offer on their phone."
                state.vsComputer -> "The computer will look at the position and decide."
                else -> "Both players agree to split the point."
            },
            confirmLabel = if (state.vsComputer || state.isNearbyGame) "Offer" else "Draw",
            onConfirm = {
                viewModel.offerDraw()
                showDrawConfirm = false
            },
            onDismiss = { showDrawConfirm = false }
        )
    }

    val result = state.game.result
    if (result != null && !state.resultDismissed) {
        AppDialog(onDismiss = { viewModel.dismissResult() }) {
            GameOverContent(
                result = result,
                state = state,
                onRematch = {
                    viewModel.dismissResult()
                    if (state.nearby != null) viewModel.requestRematch() else viewModel.newGame()
                },
                onReviewBoard = { viewModel.dismissResult() },
                onHome = {
                    viewModel.dismissResult()
                    onExit()
                },
            )
        }
    }
}

/** How far back the board leans with "Board perspective" on, in degrees. */
private const val BOARD_TILT_DEGREES = 14f

/** Below this a clock is shown as low on time. */
private const val LOW_TIME_MS = 30_000L

/**
 * The board screen itself, with no view model: a slim top bar, the two player bars around an
 * edge-to-edge board, a one-line move list and four actions.
 */
@Composable
fun ChessGameContent(
    state: ChessGameUiState,
    modifier: Modifier = Modifier,
    actions: ChessActions = ChessActions(),
) {
    val c = AppTheme.colors
    // With the board fixed, two players sit opposite each other, so the far bar is upside down.
    // With auto-flip the phone is passed round, and against the computer or a nearby phone there is
    // only one person at this phone, so everything reads upright.
    val topColor = if (state.boardFlipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite
    val farBarFacesAway = !state.autoFlip && !state.vsComputer && state.nearby == null
    val canPause = state.nearby == null && !state.timeControl.isUnlimited && state.clockStarted && !state.isOver

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val screenHeight = maxHeight
        // The top bar stays at the top and the actions at the bottom; the board and its bars sit in
        // the middle. On a screen too short for everything the column scrolls.
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = screenHeight),
        ) {
            GameTopBar(state, onExit = actions.onExit)

            Spacer(Modifier.weight(1f))

            Column(
                Modifier.padding(horizontal = Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                SeatBar(
                    color = topColor,
                    state = state,
                    onPause = null,
                    modifier = Modifier
                        .then(if (farBarFacesAway) Modifier.rotate(180f) else Modifier)
                        .testTag("player_bar_top"),
                )

                ChessBoard(
                    position = state.position,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    flipped = state.boardFlipped,
                    selectedSquare = state.selectedSquare,
                    legalTargets = state.legalTargets,
                    lastMove = state.game.lastMove,
                    checkSquare = if (state.game.isCheck) {
                        state.position.kingSquare(state.sideToMove)
                    } else {
                        Square.NONE
                    },
                    enabled = state.boardEnabled,
                    tilt = if (state.boardTilt) BOARD_TILT_DEGREES else 0f,
                    onSquareClick = actions.onSquare,
                )

                MoveLine(state, onDismissNotice = actions.onDismissNotice)

                SeatBar(
                    color = bottomColor,
                    state = state,
                    onPause = if (canPause) actions.onTogglePause else null,
                    modifier = Modifier.testTag("player_bar_bottom"),
                )
            }

            Spacer(Modifier.weight(1f))

            ActionRow(state, actions)
        }
    }
}

@Composable
private fun GameTopBar(state: ChessGameUiState, onExit: () -> Unit) {
    val c = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back to modes",
            onClick = onExit,
            modifier = Modifier.testTag("exit_game_button"),
        )
        Column(Modifier.weight(1f).padding(horizontal = Spacing.xs)) {
            Text(
                text = state.statusLine(),
                style = AppTheme.type.heading,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("game_status_text"),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.nearby != null) {
                    Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = c.blueText, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(Spacing.xs))
                }
                Text(
                    text = "${state.describeSeats()} · ${state.timeControl.label}",
                    style = AppTheme.type.caption,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("game_setup_text"),
                )
            }
        }
    }
}

/** One player's bar: name, captures, clock, and (on the near side) pause. */
@Composable
private fun SeatBar(
    color: PieceColor,
    state: ChessGameUiState,
    onPause: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val isToMove = !state.isOver && state.sideToMove == color
    val timeMs = state.timeFor(color)
    val timed = !state.timeControl.isUnlimited
    PlayerBar(
        name = state.seatName(color),
        pieceColor = color,
        isActive = isToMove,
        clockText = if (timed) formatChessClockTime(timeMs) else null,
        captured = state.capturedBy(color),
        materialLead = state.materialLead(color),
        lowTime = timed && timeMs < LOW_TIME_MS,
        isComputer = state.isComputer(color),
        thinking = state.computerThinking && isToMove && state.isComputer(color),
        onPause = onPause,
        paused = state.isPaused,
        clockTestTag = "clock_${color.name.lowercase()}",
        pauseTestTag = "pause_button",
        modifier = modifier,
    )
}

/** The move list in one line, or a short notice in its place when there is something to say. */
@Composable
private fun MoveLine(state: ChessGameUiState, onDismissNotice: () -> Unit) {
    val notice = state.notice
    when {
        notice != null -> StatusBanner(
            text = notice,
            tone = BannerTone.INFO,
            actionLabel = "OK",
            onAction = onDismissNotice,
            modifier = Modifier.testTag("game_notice"),
        )
        state.isPaused -> StatusBanner(
            text = "Paused. Tap play on your clock to go on.",
            tone = BannerTone.WARNING,
        )
        else -> MoveStrip(
            moves = state.game.history.map { it.san },
            emptyText = state.openingHint(),
            modifier = Modifier.testTag("move_list"),
        )
    }
}

/** Undo, Flip, Draw and More. Resign and the rest live behind More; pause sits by the clock. */
@Composable
private fun ActionRow(state: ChessGameUiState, actions: ChessActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.s),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        LabeledAction(
            label = "Undo",
            icon = Icons.AutoMirrored.Filled.Undo,
            onClick = actions.onUndo,
            // Take-backs need both players at one phone, so a nearby game has none.
            enabled = state.canUndo,
            modifier = Modifier.weight(1f).testTag("undo_button"),
        )
        LabeledAction(
            label = "Flip",
            icon = Icons.Filled.SwapVert,
            onClick = actions.onFlip,
            modifier = Modifier.weight(1f).testTag("flip_board_button"),
        )
        LabeledAction(
            label = "Draw",
            icon = Icons.Filled.Handshake,
            onClick = actions.onDraw,
            enabled = !state.isOver && !state.computerThinking &&
                (state.nearby == null || state.boardEnabled || state.isRemoteTurn),
            modifier = Modifier.weight(1f).testTag("draw_button"),
        )
        LabeledAction(
            label = "More",
            icon = Icons.Filled.MoreHoriz,
            onClick = actions.onMore,
            modifier = Modifier.weight(1f).testTag("more_button"),
        )
    }
}

/** Everything that is not needed every move: new game, resign and the game's switches. */
@Composable
fun ColumnScope.MoreSheetContent(
    state: ChessGameUiState,
    onNewGame: () -> Unit,
    onResign: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleAutoFlip: () -> Unit,
    onTogglePerspective: () -> Unit,
) {
    SecondaryButton(
        text = if (state.nearby != null) "Ask for another game" else "New game",
        onClick = onNewGame,
        icon = Icons.Filled.Refresh,
        enabled = state.nearby == null || state.isNearbyGame,
        modifier = Modifier.fillMaxWidth().testTag("new_game_button"),
    )
    PrimaryButton(
        text = "Resign",
        onClick = onResign,
        icon = Icons.Filled.Flag,
        tone = ButtonTone.DANGER,
        enabled = !state.isOver && (state.nearby == null || state.isNearbyGame),
        modifier = Modifier.fillMaxWidth().testTag("resign_button"),
    )
    SwitchRow(
        title = "Sound",
        checked = state.soundEnabled,
        onCheckedChange = { onToggleSound() },
        testTag = "game_sound_button",
    )
    // Passing the phone round is a two-player idea; there is nobody to pass it to otherwise.
    if (!state.vsComputer && state.nearby == null) {
        SwitchRow(
            title = "Rotate board each move",
            hint = "For passing one phone back and forth",
            checked = state.autoFlip,
            onCheckedChange = { onToggleAutoFlip() },
            testTag = "auto_flip_switch",
        )
    }
    SwitchRow(
        title = "Board perspective",
        hint = "Lean the board back like a real table",
        checked = state.boardTilt,
        onCheckedChange = { onTogglePerspective() },
        testTag = "tilt_board_button",
    )
}

/** Opponent, level, colour and clock in one sheet. It opens on the choices from last time. */
@Composable
fun ColumnScope.ChessSetupContent(
    timeControls: List<GameTimeControl>,
    initialTimeControl: GameTimeControl,
    initialSetup: ChessSetup,
    startOnNearby: Boolean,
    autoFlip: Boolean,
    onToggleAutoFlip: () -> Unit,
    onStart: (GameTimeControl, ChessSetup) -> Unit,
    onHostNearby: (GameTimeControl, ChessSide) -> Unit,
    onJoinNearby: () -> Unit,
) {
    val c = AppTheme.colors
    var time by remember { mutableStateOf(initialTimeControl) }
    var setup by remember { mutableStateOf(initialSetup) }
    var nearby by remember { mutableStateOf(startOnNearby) }

    val opponent = if (nearby) SetupOpponent.NEARBY else if (setup.vsComputer) SetupOpponent.COMPUTER else SetupOpponent.HUMAN
    SheetLabel("Opponent")
    ChoiceChips(
        options = SetupOpponent.entries,
        selected = opponent,
        label = { it.label },
        onSelect = {
            nearby = it == SetupOpponent.NEARBY
            if (it != SetupOpponent.NEARBY) {
                setup = setup.copy(opponent = if (it == SetupOpponent.COMPUTER) ChessOpponent.COMPUTER else ChessOpponent.HUMAN)
            }
        },
        testTagFor = { it.tag },
    )
    if (nearby) {
        Text(
            "Play a friend on their own phone, sitting nearby. No internet needed. One of you hosts, the other joins.",
            style = AppTheme.type.caption,
            color = c.muted,
        )
    }

    if (setup.vsComputer && !nearby) {
        SheetLabel("Level")
        ChoiceChips(
            options = ChessDifficulty.entries,
            selected = setup.difficulty,
            label = { it.label },
            onSelect = { setup = setup.copy(difficulty = it) },
            testTagFor = { "difficulty_${it.name.lowercase()}" },
        )
        Text(
            setup.difficulty.blurb,
            style = AppTheme.type.caption,
            color = c.muted,
            modifier = Modifier.testTag("difficulty_blurb"),
        )
    }

    if (setup.vsComputer || nearby) {
        SheetLabel(if (nearby) "If you host, you play" else "You play")
        ChoiceChips(
            options = ChessSide.entries,
            selected = setup.side,
            label = { it.label },
            onSelect = { setup = setup.copy(side = it) },
            testTagFor = { "side_${it.name.lowercase()}" },
        )
    }

    SheetLabel(if (nearby) "If you host, the clock is" else "Time")
    ChoiceChips(
        options = timeControls,
        selected = timeControls.firstOrNull { it.label == time.label && it.initialTimeMs == time.initialTimeMs } ?: time,
        label = { it.label },
        onSelect = { time = it },
        testTagFor = { "time_${it.label.lowercase().replace(' ', '_')}" },
    )
    Text(time.describe(), style = AppTheme.type.caption, color = c.muted)

    if (!setup.vsComputer && !nearby) {
        SwitchRow(
            title = "Rotate board each move",
            hint = "For passing one phone back and forth",
            checked = autoFlip,
            onCheckedChange = { onToggleAutoFlip() },
            testTag = "auto_flip_switch",
        )
    }

    if (nearby) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            SecondaryButton(
                text = "Join a game",
                onClick = onJoinNearby,
                modifier = Modifier.weight(1f).testTag("join_nearby_button"),
            )
            PrimaryButton(
                text = "Host",
                onClick = { onHostNearby(time, setup.side) },
                modifier = Modifier.weight(1f).testTag("host_nearby_button"),
            )
        }
    } else {
        PrimaryButton(
            text = "Start game",
            onClick = { onStart(time, setup) },
            modifier = Modifier.fillMaxWidth().testTag("start_game_button"),
        )
    }
}

/** The opponent choices in the setup sheet; "Two phones" is not a [ChessOpponent] of its own. */
private enum class SetupOpponent(val label: String, val tag: String) {
    HUMAN("Friend", "opponent_human"),
    COMPUTER("Computer", "opponent_computer"),
    NEARBY("Two phones", "opponent_nearby"),
}

internal fun nearbyTitle(session: NearbySession): String = when {
    session.phase == NearbyPhase.DISCONNECTED -> "Not connected"
    session.phase == NearbyPhase.CONNECTING -> "Connecting to ${session.opponentLabel}"
    session.phase == NearbyPhase.CONNECTED -> "Connected"
    session.role == NearbyRole.HOST -> "Waiting for a friend"
    else -> "Games nearby"
}

/**
 * Finding and connecting to the other phone: three numbered steps with the current one marked, then
 * the waiting, error or retry state underneath.
 */
@Composable
fun ColumnScope.NearbyLobbyContent(
    session: NearbySession,
    onConnect: (NearbyPeer) -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    val c = AppTheme.colors
    // The title of the sheet carries "nearby_title" in tests; it is set by the sheet, so the same
    // words are repeated here as a tagged, visually quiet line for TalkBack and tests.
    Text(
        nearbyTitle(session),
        style = AppTheme.type.caption,
        color = c.muted,
        modifier = Modifier.testTag("nearby_title"),
    )

    val step = when {
        session.phase == NearbyPhase.CONNECTING || session.phase == NearbyPhase.CONNECTED -> 3
        session.role == NearbyRole.GUEST && session.peers.isNotEmpty() -> 2
        else -> 1
    }
    val steps = if (session.role == NearbyRole.HOST) {
        listOf(
            "Keep this screen open",
            "On the other phone, open Chess on two phones and tap Join a game",
            "Check that both phones show the same code",
        )
    } else {
        listOf(
            "Ask your friend to tap Host on their phone",
            "Pick their phone from the list",
            "Check that both phones show the same code",
        )
    }
    if (session.phase != NearbyPhase.DISCONNECTED) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            steps.forEachIndexed { index, text ->
                LobbyStep(number = index + 1, text = text, state = when {
                    index + 1 < step -> StepState.DONE
                    index + 1 == step -> StepState.CURRENT
                    else -> StepState.LATER
                })
            }
        }
    }

    session.message?.let { message ->
        StatusBanner(
            text = message,
            tone = if (session.phase == NearbyPhase.DISCONNECTED) BannerTone.OFFLINE else BannerTone.WARNING,
            modifier = Modifier.testTag("nearby_message"),
        )
    }

    when {
        session.phase == NearbyPhase.CONNECTING && session.authDigits != null -> {
            Surface(shape = AppShapes.card, color = c.raised, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = session.authDigits,
                    style = AppTheme.type.clock,
                    color = c.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(vertical = Spacing.m)
                        .semantics { contentDescription = "Code ${session.authDigits.toList().joinToString(" ")}" },
                )
            }
        }
        session.phase == NearbyPhase.SEARCHING && session.role == NearbyRole.GUEST && session.peers.isNotEmpty() -> {
            session.peers.forEach { peer ->
                Surface(
                    onClick = { onConnect(peer) },
                    shape = AppShapes.control,
                    color = c.raised,
                    contentColor = c.text,
                    modifier = Modifier.fillMaxWidth().testTag("nearby_peer"),
                ) {
                    Row(
                        Modifier.heightIn(min = 56.dp).padding(horizontal = Spacing.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChessPieceIcon(PieceType.KNIGHT, PieceColor.WHITE, size = 28.dp)
                        Spacer(Modifier.width(Spacing.m))
                        Text(peer.name, style = AppTheme.type.body, modifier = Modifier.weight(1f))
                        Text("Join", style = AppTheme.type.label, color = c.blueText)
                    }
                }
            }
        }
        session.phase == NearbyPhase.DISCONNECTED -> Unit
        else -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = c.blue, strokeWidth = 3.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(Spacing.m))
                Text(
                    text = if (session.role == NearbyRole.HOST) "Visible to phones nearby" else "Searching…",
                    style = AppTheme.type.body,
                    color = c.muted,
                )
            }
        }
    }

    if (session.phase == NearbyPhase.DISCONNECTED) {
        PrimaryButton(
            text = "Try again",
            onClick = onRetry,
            icon = Icons.Filled.Refresh,
            modifier = Modifier.fillMaxWidth().testTag("nearby_retry"),
        )
    }
    TextAction(
        text = "Cancel",
        onClick = onCancel,
        modifier = Modifier.align(Alignment.End).testTag("nearby_cancel"),
    )
}

private enum class StepState { DONE, CURRENT, LATER }

@Composable
private fun LobbyStep(number: Int, text: String, state: StepState) {
    val c = AppTheme.colors
    val (fill, ink) = when (state) {
        StepState.DONE -> c.success to c.onBrand
        StepState.CURRENT -> c.blue to c.onBrand
        StepState.LATER -> c.raised to c.muted
    }
    val spoken = when (state) {
        StepState.DONE -> "done"
        StepState.CURRENT -> "now"
        StepState.LATER -> "next"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Step $number, $spoken: $text" },
    ) {
        Box(
            Modifier.size(28.dp).clip(androidx.compose.foundation.shape.CircleShape).background(fill),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (state == StepState.DONE) "✓" else "$number", style = AppTheme.type.label, color = ink)
        }
        Spacer(Modifier.width(Spacing.m))
        Text(
            text,
            style = AppTheme.type.body,
            color = if (state == StepState.LATER) c.muted else c.text,
        )
    }
}

/** The end of a game: who won and how, then Rematch, Review board or Home. */
@Composable
fun ColumnScope.GameOverContent(
    result: GameResult,
    state: ChessGameUiState,
    onRematch: () -> Unit,
    onReviewBoard: () -> Unit,
    onHome: () -> Unit,
) {
    val c = AppTheme.colors
    val nearby = state.nearby
    val winner = result.winner
    val headline = when {
        winner == null -> result.headline()
        state.isNearbyGame -> if (winner == nearby?.localColor) "You win" else "${nearby?.opponentLabel} wins"
        state.vsComputer -> if (winner == state.setup.humanColor) "You win" else "The computer wins"
        else -> result.headline()
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(72.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.raised),
            contentAlignment = Alignment.Center,
        ) {
            if (winner != null) {
                ChessPieceIcon(PieceType.KING, winner, size = 52.dp)
            } else {
                Row {
                    ChessPieceIcon(PieceType.KING, PieceColor.WHITE, size = 32.dp)
                    ChessPieceIcon(PieceType.KING, PieceColor.BLACK, size = 32.dp)
                }
            }
        }
    }
    Text(
        text = headline,
        style = AppTheme.type.title,
        color = c.text,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag("game_over_headline"),
    )
    Text(
        text = "${result.scoreLine} · ${result.detail()}",
        style = AppTheme.type.body,
        color = c.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    if (nearby?.rematchOffered == true) {
        StatusBanner(text = "${nearby.opponentLabel} wants another game.", tone = BannerTone.SUCCESS)
    }
    PrimaryButton(
        text = "Rematch",
        onClick = onRematch,
        icon = Icons.Filled.Refresh,
        enabled = nearby == null || nearby.phase == NearbyPhase.CONNECTED,
        modifier = Modifier.fillMaxWidth().testTag("game_over_new_game"),
    )
    SecondaryButton(
        text = "Review board",
        onClick = onReviewBoard,
        modifier = Modifier.fillMaxWidth().testTag("review_board_button"),
    )
    TextAction(
        text = "Home",
        onClick = onHome,
        modifier = Modifier.align(Alignment.CenterHorizontally).testTag("home_button"),
    )
}

@Composable
private fun PromotionDialog(
    pending: PendingPromotion,
    onPick: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    val c = AppTheme.colors
    AppDialog(onDismiss = onDismiss) {
        DialogTitle("Promote to")
        DialogMessage("${pending.color.displayName} pawn reaches ${Square.name(pending.to)}")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { type ->
                Surface(
                    onClick = { onPick(type) },
                    shape = AppShapes.control,
                    color = c.raised,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(0.9f)
                        .testTag("promote_${type.name.lowercase()}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ChessPieceIcon(type, pending.color, size = 48.dp, contentDescription = pieceLabel(type, pending.color))
                    }
                }
            }
        }
        TextAction("Cancel", onClick = onDismiss, modifier = Modifier.align(Alignment.End))
    }
}

/**
 * Resigning. Against the computer or a nearby phone it is always your own side. With two players
 * sharing one phone, either of them may want to resign whatever the turn, so the dialog asks who.
 */
@Composable
private fun ResignDialog(
    state: ChessGameUiState,
    onResign: (PieceColor) -> Unit,
    onDismiss: () -> Unit
) {
    val own = state.localResignColor
    AppDialog(onDismiss = onDismiss) {
        DialogTitle(if (own != null) "Resign?" else "Who resigns?")
        DialogMessage(
            when {
                state.isNearbyGame -> "${state.nearby?.opponentLabel} wins the game."
                own != null -> "You resign and the computer takes the point."
                else -> "The other player takes the point."
            }
        )
        if (own != null) {
            PrimaryButton(
                text = "Resign",
                onClick = { onResign(own) },
                tone = ButtonTone.DANGER,
                modifier = Modifier.fillMaxWidth().testTag("confirm_button"),
            )
        } else {
            PieceColor.entries.forEach { color ->
                PrimaryButton(
                    text = "${color.displayName} resigns",
                    onClick = { onResign(color) },
                    tone = ButtonTone.DANGER,
                    modifier = Modifier.fillMaxWidth().testTag("resign_${color.name.lowercase()}"),
                )
            }
        }
        TextAction("Cancel", onClick = onDismiss, modifier = Modifier.align(Alignment.End))
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel"
) {
    AppDialog(onDismiss = onDismiss) {
        DialogTitle(title)
        DialogMessage(message)
        PrimaryButton(
            text = confirmLabel,
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth().testTag("confirm_button"),
        )
        SecondaryButton(
            text = dismissLabel,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().testTag("dismiss_button"),
        )
    }
}

// region Presentation helpers

internal val PieceColor.displayName: String
    get() = if (this == PieceColor.WHITE) "White" else "Black"

internal fun GameTimeControl.describe(): String {
    if (isUnlimited) return "No clock · play untimed"
    val minutes = initialTimeMs / 60_000
    val seconds = (initialTimeMs % 60_000) / 1000
    val base = if (seconds > 0) "$minutes:${"%02d".format(seconds)}" else "$minutes min"
    return when (timingStyle) {
        TimingStyle.INCREMENT -> "$base · +${incrementSeconds}s Fischer increment"
        TimingStyle.DELAY -> "$base · ${delaySeconds}s USCF delay"
        TimingStyle.NONE -> "$base · sudden death"
    }
}

/** Who sits where, in a few words for the top bar. */
internal fun ChessGameUiState.describeSeats(): String {
    val session = nearby
    return when {
        session == null -> setup.describe()
        !session.inGame -> "Two phones · connecting"
        else -> "vs ${session.opponentLabel} · you play ${session.localColor.displayName.lowercase()}"
    }
}

/** The name on a player bar. */
internal fun ChessGameUiState.seatName(color: PieceColor): String {
    val session = nearby?.takeIf { it.inGame }
    return when {
        session != null && color == session.localColor -> "You · ${color.displayName}"
        session != null -> "${session.opponentLabel} · ${color.displayName}"
        vsComputer && color == setup.humanColor -> "You · ${color.displayName}"
        vsComputer -> "Computer · ${color.displayName}"
        else -> color.displayName
    }
}

internal fun ChessGameUiState.statusLine(): String {
    val result = game.result
    val session = nearby
    return when {
        result != null -> "${result.headline()} · ${result.scoreLine}"
        session != null && session.phase == NearbyPhase.DISCONNECTED -> "Connection lost"
        session != null && !session.inGame -> "Setting up two phones"
        isPaused -> "Paused"
        computerThinking -> "Computer is thinking…"
        isRemoteTurn && game.isCheck -> "Check! Waiting for ${session?.opponentLabel}"
        isRemoteTurn -> "Waiting for ${session?.opponentLabel}"
        (vsComputer || isNearbyGame) && game.isCheck -> "You are in check"
        game.isCheck -> "${sideToMove.displayName} is in check"
        vsComputer && isComputerTurn -> "Computer to move"
        vsComputer || isNearbyGame -> "Your move"
        else -> "${sideToMove.displayName} to move"
    }
}

/** The line shown before the first move is played. */
internal fun ChessGameUiState.openingHint(): String {
    val session = nearby?.takeIf { it.inGame }
    return when {
        session != null && session.localColor == PieceColor.WHITE ->
            "You are White. Tap a piece, then where it goes."
        session != null -> "You are Black. ${session.opponentLabel} opens."
        !vsComputer -> "White starts. Tap a piece, then where it goes."
        setup.humanColor == PieceColor.WHITE -> "You are White. Tap a piece, then where it goes."
        else -> "You are Black. The computer opens."
    }
}

internal fun GameResult.headline(): String = when (outcome) {
    GameOutcome.WHITE_WINS -> "White wins"
    GameOutcome.BLACK_WINS -> "Black wins"
    GameOutcome.DRAW -> "Draw"
}

internal fun GameResult.detail(): String = when (reason) {
    GameEndReason.CHECKMATE -> "by checkmate"
    GameEndReason.STALEMATE -> "by stalemate"
    GameEndReason.FIFTY_MOVE_RULE -> "by the fifty-move rule"
    GameEndReason.THREEFOLD_REPETITION -> "by threefold repetition"
    GameEndReason.INSUFFICIENT_MATERIAL -> "by insufficient material"
    GameEndReason.TIMEOUT -> "on time"
    GameEndReason.TIMEOUT_VS_INSUFFICIENT_MATERIAL -> "flag fell, but no mating material"
    GameEndReason.RESIGNATION -> "by resignation"
    GameEndReason.DRAW_AGREED -> "by agreement"
}

// endregion
