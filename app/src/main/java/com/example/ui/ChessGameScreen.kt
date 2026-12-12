package com.example.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.chess.ChessDifficulty
import com.example.chess.GameEndReason
import com.example.chess.GameOutcome
import com.example.chess.GameResult
import com.example.chess.Piece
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
import com.example.ui.design.Depth
import com.example.ui.design.DepthBackground
import com.example.ui.design.DepthButton
import com.example.ui.design.DepthIconButton
import com.example.ui.design.depthSlab
import com.example.viewmodel.ChessGameViewModel

private val LowTimeRed = Depth.Coral

/** The full over-the-board experience: two clocks, a real board and the rules in between. */
@Composable
fun ChessGameScreen(
    viewModel: ChessGameViewModel,
    modifier: Modifier = Modifier,
    startWithNearby: Boolean = false,
    onExit: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val timeControls by viewModel.timeControls.collectAsState()
    val context = LocalContext.current

    var showNewGame by remember { mutableStateOf(false) }
    var newGameOnNearby by remember { mutableStateOf(startWithNearby) }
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

    // Ask who is playing before the first game rather than dropping straight into a default one.
    // Opening from "Play on two phones" goes straight to that choice.
    LaunchedEffect(Unit) {
        if (!state.setupSeen || (startWithNearby && state.nearby == null)) showNewGame = true
    }

    // A game on this phone pauses when you leave it, so nobody's clock runs while they can't see it.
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

    // With the board fixed, two players sit opposite each other, so the far panel is upside down.
    // With auto-flip the device is passed around, and against the computer or a nearby phone there
    // is only one person at this phone, so everything should read upright.
    val topColor = if (state.boardFlipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite
    val farPanelFacesAway = !state.autoFlip && !state.vsComputer && state.nearby == null
    val accent = if (state.isNearbyGame) Depth.Mint else Depth.Violet

    // The top bar stays at the top and the controls at the bottom; the board and its two player
    // bars sit in the middle of the space between them. On a screen too short to fit everything
    // the spacers shrink to nothing and the whole column scrolls.
    DepthBackground(modifier = modifier.fillMaxSize(), accent = accent) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val screenHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = screenHeight)
                    .padding(horizontal = 12.dp)
            ) {
                GameTopBar(
                    state = state,
                    onExit = onExit,
                    onToggleSound = { viewModel.toggleSound() },
                    onNewGame = {
                        if (state.nearby != null) viewModel.requestRematch() else showNewGame = true
                    }
                )

                Spacer(modifier = Modifier.weight(1f))

                PlayerBar(
                    color = topColor,
                    state = state,
                    rotated = farPanelFacesAway,
                    modifier = Modifier.testTag("player_bar_top")
                )

                Spacer(modifier = Modifier.height(10.dp))

                ChessBoard(
                    position = state.position,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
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
                    onSquareClick = { viewModel.onSquareTapped(it) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                MoveTicker(
                    state = state,
                    onDismissNotice = { viewModel.dismissNotice() },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                PlayerBar(
                    color = bottomColor,
                    state = state,
                    rotated = false,
                    modifier = Modifier.testTag("player_bar_bottom")
                )

                Spacer(modifier = Modifier.weight(1f))

                GameControlBar(
                    state = state,
                    onUndo = { viewModel.undo() },
                    onToggleClock = { viewModel.toggleClock() },
                    onFlip = { viewModel.flipBoard() },
                    onToggleTilt = { viewModel.toggleBoardTilt() },
                    onOfferDraw = { showDrawConfirm = true },
                    onResign = { showResignConfirm = true }
                )
            }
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
        NewGameDialog(
            timeControls = timeControls,
            currentTimeControl = state.timeControl,
            currentSetup = state.setup,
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
            onDismiss = {
                showNewGame = false
                newGameOnNearby = false
                viewModel.markSetupSeen()
            }
        )
    }

    val nearby = state.nearby
    if (nearby != null && !nearby.inGame) {
        NearbyLobbyDialog(
            session = nearby,
            onConnect = { viewModel.connectTo(it) },
            onRetry = {
                viewModel.leaveNearby()
                newGameOnNearby = true
                showNewGame = true
            },
            onCancel = { viewModel.leaveNearby() }
        )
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
                state.vsComputer -> "The computer will take a look at the position and decide."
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
        GameOverDialog(
            result = result,
            state = state,
            onNewGame = {
                viewModel.dismissResult()
                if (state.nearby != null) viewModel.requestRematch() else viewModel.newGame()
            },
            onReviewBoard = { viewModel.dismissResult() }
        )
    }
}

/** How far back the 3D board leans, in degrees. Enough to read as depth, not enough to distort. */
private const val BOARD_TILT_DEGREES = 16f

@Composable
private fun GameTopBar(
    state: ChessGameUiState,
    onExit: () -> Unit,
    onToggleSound: () -> Unit,
    onNewGame: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DepthIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back to modes",
            onClick = onExit,
            size = 42.dp,
            round = true,
            testTag = "exit_game_button"
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.statusLine(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Depth.TextHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("game_status_text")
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.nearby != null) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = null,
                        tint = Depth.Mint,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text(
                    text = "${state.describeSeats()} · ${state.timeControl.describe()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Depth.TextLow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("game_setup_text")
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        DepthIconButton(
            icon = if (state.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeMute,
            contentDescription = if (state.soundEnabled) "Turn sound off" else "Turn sound on",
            onClick = onToggleSound,
            size = 42.dp,
            round = true,
            testTag = "game_sound_button"
        )
        Spacer(modifier = Modifier.width(8.dp))
        DepthIconButton(
            icon = Icons.Default.Refresh,
            contentDescription = if (state.nearby != null) "Ask for another game" else "New game",
            onClick = onNewGame,
            enabled = state.nearby == null || state.isNearbyGame,
            size = 42.dp,
            round = true,
            testTag = "new_game_button"
        )
    }
}

@Composable
private fun PlayerBar(
    color: PieceColor,
    state: ChessGameUiState,
    rotated: Boolean,
    modifier: Modifier = Modifier
) {
    val isToMove = !state.isOver && state.sideToMove == color
    val timeMs = state.timeFor(color)
    val isLowOnTime = !state.timeControl.isUnlimited && timeMs < 30_000L
    val accent = when {
        isLowOnTime && isToMove -> Depth.Coral
        isToMove -> Depth.Cyan
        else -> Depth.TextLow
    }
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .depthSlab(
                shape = shape,
                color = if (isToMove) Depth.SlabHigh else Depth.Slab,
                elevation = if (isToMove) 16.dp else 6.dp,
                glow = if (isToMove) accent else Color.Black
            )
            .border(
                width = if (isToMove) 1.5.dp else 0.dp,
                color = if (isToMove) accent.copy(alpha = 0.7f) else Color.Transparent,
                shape = shape
            )
    ) {
        val content = @Composable {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // A small sculpted pawn in the player's colour stands in for an avatar.
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .depthSlab(
                            shape = CircleShape,
                            color = if (color == PieceColor.WHITE) Color(0xFFE9E4D8) else Color(0xFF2A2D38),
                            elevation = 4.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PieceGlyph(piece = Piece(color, PieceType.PAWN), fontSize = 24.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = state.seatName(color),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = if (isToMove) Depth.TextHigh else Depth.TextMid,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.isComputer(color)) {
                            Spacer(modifier = Modifier.width(6.dp))
                            SeatBadge(
                                label = state.setup.difficulty.label.uppercase(),
                                thinking = state.computerThinking && isToMove,
                                modifier = Modifier.testTag("computer_badge_${color.name.lowercase()}")
                            )
                        }
                        val lead = state.materialLead(color)
                        if (lead > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "+$lead",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = Depth.Gold
                            )
                        }
                    }
                    CapturedRow(captured = state.capturedBy(color), color = color.opposite)
                }

                // The clock face sits in its own recessed well, like a display set into the panel.
                Box(
                    modifier = Modifier
                        .background(Depth.Ink.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (state.timeControl.isUnlimited) "∞" else formatChessClockTime(timeMs),
                        fontSize = if (state.timeControl.isUnlimited) 24.sp else 28.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = when {
                            state.timeControl.isUnlimited -> Depth.TextLow
                            isLowOnTime -> LowTimeRed
                            isToMove -> Depth.TextHigh
                            else -> Depth.TextMid
                        },
                        modifier = Modifier.testTag("clock_${color.name.lowercase()}")
                    )
                }
            }
        }

        if (rotated) {
            Box(modifier = Modifier.fillMaxWidth().rotate(180f)) { content() }
        } else {
            content()
        }
    }
}

/** The little "CPU · HARD" tag on a computer seat, which pulses while it is working. */
@Composable
private fun SeatBadge(label: String, thinking: Boolean, modifier: Modifier = Modifier) {
    // The animation only exists while it is thinking, so an idle badge costs nothing to keep on screen.
    val alpha = if (thinking) {
        val pulse by rememberInfiniteTransition(label = "seat_badge").animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650),
                repeatMode = RepeatMode.Reverse
            ),
            label = "seat_badge_alpha"
        )
        pulse
    } else {
        1f
    }
    Box(
        modifier = modifier
            .background(Depth.Violet.copy(alpha = 0.2f * alpha), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(
            text = "CPU · $label",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            fontSize = 9.sp,
            color = Depth.Violet.copy(alpha = alpha)
        )
    }
}

@Composable
private fun CapturedRow(captured: List<PieceType>, color: PieceColor) {
    if (captured.isEmpty()) {
        Text(
            text = "No captures yet",
            style = MaterialTheme.typography.bodySmall,
            color = Depth.TextLow.copy(alpha = 0.7f)
        )
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.heightIn(min = 18.dp)
    ) {
        captured.take(12).forEach { type ->
            CapturedPieceGlyph(
                type = type,
                color = color,
                fontSize = 13.sp,
                modifier = Modifier.padding(end = 1.dp)
            )
        }
    }
}

@Composable
private fun MoveTicker(
    state: ChessGameUiState,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pairs = state.game.movePairs()
    val listState = rememberLazyListState()

    LaunchedEffect(pairs.size) {
        if (pairs.isNotEmpty()) listState.animateScrollToItem(pairs.size - 1)
    }

    Box(
        modifier = modifier
            .height(36.dp)
            .depthSlab(RoundedCornerShape(12.dp), color = Depth.Deep, elevation = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val notice = state.notice
        if (notice != null) {
            Text(
                text = notice,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = Depth.Gold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Dismiss") { onDismissNotice() }
                    .padding(horizontal = 12.dp)
                    .testTag("game_notice")
            )
        } else if (pairs.isEmpty()) {
            Text(
                text = state.openingHint(),
                style = MaterialTheme.typography.bodySmall,
                color = Depth.TextLow,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        } else {
            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .testTag("move_list"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(pairs) { index, (number, white, black) ->
                    val latest = index == pairs.lastIndex
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$number.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Depth.TextLow
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = white,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (latest && black == null) Depth.Cyan else Depth.TextHigh
                        )
                        if (black != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = black,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (latest) Depth.Cyan else Depth.TextHigh
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameControlBar(
    state: ChessGameUiState,
    onUndo: () -> Unit,
    onToggleClock: () -> Unit,
    onFlip: () -> Unit,
    onToggleTilt: () -> Unit,
    onOfferDraw: () -> Unit,
    onResign: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Take-backs and pauses need both players at one phone, so a nearby game has neither.
        if (state.nearby == null) {
            SquareIconButton(
                onClick = onUndo,
                enabled = state.canUndo,
                testTag = "undo_button"
            ) {
                Icon(Icons.Default.Undo, contentDescription = "Take back a move")
            }

            SquareIconButton(
                onClick = onToggleClock,
                enabled = !state.timeControl.isUnlimited && state.clockStarted && !state.isOver,
                testTag = "pause_button"
            ) {
                Icon(
                    imageVector = if (state.clockRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (state.clockRunning) "Pause clock" else "Resume clock"
                )
            }
        }

        SquareIconButton(onClick = onFlip, testTag = "flip_board_button") {
            Icon(Icons.Default.SwapVert, contentDescription = "Flip board")
        }

        DepthIconButton(
            icon = Icons.Default.ViewInAr,
            contentDescription = if (state.boardTilt) "Show the board flat" else "Show the board in 3D",
            onClick = onToggleTilt,
            color = if (state.boardTilt) Depth.CyanDeep else Depth.SlabHigh,
            tint = if (state.boardTilt) Depth.TextHigh else Depth.Violet,
            testTag = "tilt_board_button"
        )

        Spacer(modifier = Modifier.weight(1f))

        DepthButton(
            onClick = onOfferDraw,
            enabled = !state.isOver && !state.computerThinking &&
                (state.nearby == null || state.boardEnabled || state.isRemoteTurn),
            color = Depth.SlabHigh,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
            testTag = "draw_button"
        ) {
            Text(
                text = if (state.vsComputer || state.isNearbyGame) "Offer draw" else "Draw",
                fontWeight = FontWeight.Bold,
                color = Depth.Violet,
                fontSize = 14.sp
            )
        }

        DepthButton(
            onClick = onResign,
            enabled = !state.isOver && (state.nearby == null || state.isNearbyGame),
            color = Depth.CoralDeep,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
            testTag = "resign_button"
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = null,
                    tint = Depth.TextHigh,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Resign", fontWeight = FontWeight.Bold, color = Depth.TextHigh, fontSize = 14.sp)
            }
        }
    }
}

/** A square 3D toolbar key around any icon. Shared with the ludo screen. */
@Composable
internal fun SquareIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    testTag: String,
    content: @Composable () -> Unit
) {
    DepthButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(width = 46.dp, height = 50.dp),
        shape = RoundedCornerShape(14.dp),
        depth = 4.dp,
        contentPadding = PaddingValues(0.dp),
        testTag = testTag
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides
                    if (enabled) Depth.Violet else Depth.TextLow
            ) {
                content()
            }
        }
    }
}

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

@Composable
private fun PromotionDialog(
    pending: PendingPromotion,
    onPick: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        DialogCard {
            Text(
                text = "Promote to",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${pending.color.displayName} pawn reaches ${Square.name(pending.to)}",
                style = MaterialTheme.typography.bodySmall,
                color = Depth.TextMid
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    PieceType.QUEEN,
                    PieceType.ROOK,
                    PieceType.BISHOP,
                    PieceType.KNIGHT
                ).forEach { type ->
                    DepthButton(
                        onClick = { onPick(type) },
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.9f),
                        color = Depth.SlabHigh,
                        contentPadding = PaddingValues(0.dp),
                        testTag = "promote_${type.name.lowercase()}"
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            PieceGlyph(piece = Piece(pending.color, type), fontSize = 38.sp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                QuietAction(label = "Cancel", onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun NewGameDialog(
    timeControls: List<GameTimeControl>,
    currentTimeControl: GameTimeControl,
    currentSetup: ChessSetup,
    startOnNearby: Boolean,
    autoFlip: Boolean,
    onToggleAutoFlip: () -> Unit,
    onStart: (GameTimeControl, ChessSetup) -> Unit,
    onHostNearby: (GameTimeControl, ChessSide) -> Unit,
    onJoinNearby: () -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(currentTimeControl) }
    var setup by remember { mutableStateOf(currentSetup) }
    var nearby by remember { mutableStateOf(startOnNearby) }

    Dialog(onDismissRequest = onDismiss) {
        DialogCard {
            Text(
                text = "New game",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Who is playing, and on what clock.",
                style = MaterialTheme.typography.bodySmall,
                color = Depth.TextMid
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Everything below the heading scrolls as one, so the dialog fits a short screen even
            // with the computer options showing.
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SectionLabel("Opponent")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChessOpponent.entries.forEach { option ->
                        ChoiceChip(
                            label = if (option == ChessOpponent.HUMAN) "One phone" else "Computer",
                            selected = !nearby && setup.opponent == option,
                            onClick = {
                                nearby = false
                                setup = setup.copy(opponent = option)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("opponent_${option.name.lowercase()}")
                        )
                    }
                    ChoiceChip(
                        label = "Two phones",
                        selected = nearby,
                        onClick = { nearby = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("opponent_nearby")
                    )
                }

                if (nearby) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Play a friend on their own phone, sitting nearby. The phones find each " +
                            "other over Bluetooth and Wi-Fi, with no internet needed. One of you hosts, " +
                            "the other joins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Depth.TextMid
                    )
                }

                if (setup.vsComputer && !nearby) {
                    Spacer(modifier = Modifier.height(14.dp))
                    SectionLabel("Difficulty")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChessDifficulty.entries.forEach { level ->
                            ChoiceChip(
                                label = level.label,
                                selected = setup.difficulty == level,
                                onClick = { setup = setup.copy(difficulty = level) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("difficulty_${level.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = setup.difficulty.blurb,
                        style = MaterialTheme.typography.bodySmall,
                        color = Depth.TextLow,
                        modifier = Modifier.testTag("difficulty_blurb")
                    )
                }

                if (setup.vsComputer || nearby) {
                    Spacer(modifier = Modifier.height(14.dp))
                    SectionLabel(if (nearby) "If you host, you play" else "You play")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChessSide.entries.forEach { side ->
                            ChoiceChip(
                                label = side.label,
                                selected = setup.side == side,
                                onClick = { setup = setup.copy(side = side) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("side_${side.name.lowercase()}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                SectionLabel(if (nearby) "If you host, the clock is" else "Time control")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    timeControls.forEach { control ->
                        val isSelected = control.label == selected.label &&
                            control.initialTimeMs == selected.initialTimeMs
                        val rowShape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .depthSlab(
                                    shape = rowShape,
                                    color = if (isSelected) Depth.VioletDeep else Depth.Slab,
                                    elevation = if (isSelected) 8.dp else 2.dp,
                                    glow = if (isSelected) Depth.Violet else Color.Black
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) Depth.Violet else Color.Transparent,
                                    rowShape
                                )
                                .clickable { selected = control }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = control.label,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Depth.TextHigh
                                )
                                Text(
                                    text = control.describe(),
                                    fontSize = 12.sp,
                                    color = Depth.TextMid
                                )
                            }
                        }
                    }
                }

                // Passing the phone round is a two-player idea; there is nobody to pass it to here.
                if (!setup.vsComputer && !nearby) {
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rotate board each move",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "For passing one phone back and forth",
                                fontSize = 11.sp,
                                color = Depth.TextLow
                            )
                        }
                        Switch(
                            checked = autoFlip,
                            onCheckedChange = { onToggleAutoFlip() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Depth.TextHigh,
                                checkedTrackColor = Depth.CyanDeep
                            ),
                            modifier = Modifier.testTag("auto_flip_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (nearby) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrimaryKey(
                        label = "Join a game",
                        onClick = onJoinNearby,
                        color = Depth.SlabHigh,
                        modifier = Modifier.weight(1f),
                        testTag = "join_nearby_button"
                    )
                    PrimaryKey(
                        label = "Host",
                        onClick = { onHostNearby(selected, setup.side) },
                        modifier = Modifier.weight(1f),
                        testTag = "host_nearby_button"
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    QuietAction(label = "Cancel", onClick = onDismiss)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuietAction(label = "Cancel", onClick = onDismiss)
                    Spacer(modifier = Modifier.width(8.dp))
                    PrimaryKey(
                        label = "Start",
                        onClick = { onStart(selected, setup) },
                        testTag = "start_game_button"
                    )
                }
            }
        }
    }
}

/** Finding and connecting to the other phone, before a nearby game starts. */
@Composable
private fun NearbyLobbyDialog(
    session: NearbySession,
    onConnect: (NearbyPeer) -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    Dialog(onDismissRequest = onCancel) {
        DialogCard {
            val title = when {
                session.phase == NearbyPhase.DISCONNECTED -> "Not connected"
                session.phase == NearbyPhase.CONNECTING -> "Connecting to ${session.opponentLabel}"
                session.phase == NearbyPhase.CONNECTED -> "Connected"
                session.role == NearbyRole.HOST -> "Waiting for a friend"
                else -> "Games nearby"
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bluetooth, contentDescription = null, tint = Depth.Mint)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.testTag("nearby_title")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            val explanation = when {
                session.phase == NearbyPhase.DISCONNECTED -> null
                session.phase == NearbyPhase.CONNECTING ->
                    "Check that both phones show the same code."
                session.role == NearbyRole.HOST ->
                    "On the other phone, open Play chess, choose Two phones and tap Join a game. " +
                        "Keep this screen open."
                else -> "Ask your friend to tap Host on their phone. Their game shows up here."
            }
            if (explanation != null) {
                Text(explanation, style = MaterialTheme.typography.bodyMedium, color = Depth.TextMid)
            }

            session.message?.let { message ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Depth.Gold,
                    modifier = Modifier.testTag("nearby_message")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            when {
                session.phase == NearbyPhase.CONNECTING && session.authDigits != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .depthSlab(RoundedCornerShape(16.dp), color = Depth.Deep),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = session.authDigits,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 6.sp,
                            color = Depth.Mint,
                            modifier = Modifier.padding(vertical = 14.dp)
                        )
                    }
                }
                session.phase == NearbyPhase.SEARCHING && session.role == NearbyRole.GUEST &&
                    session.peers.isNotEmpty() -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        session.peers.forEach { peer ->
                            DepthButton(
                                onClick = { onConnect(peer) },
                                modifier = Modifier.fillMaxWidth(),
                                color = Depth.SlabHigh,
                                testTag = "nearby_peer"
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PieceGlyph(Piece(PieceColor.WHITE, PieceType.KNIGHT), fontSize = 24.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = peer.name,
                                        fontWeight = FontWeight.Bold,
                                        color = Depth.TextHigh,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("Join", color = Depth.Mint, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                session.phase == NearbyPhase.DISCONNECTED -> Unit
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = Depth.Mint,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (session.role == NearbyRole.HOST) "Visible to phones nearby" else "Searching…",
                            color = Depth.TextMid
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuietAction(label = "Cancel", onClick = onCancel, testTag = "nearby_cancel")
                if (session.phase == NearbyPhase.DISCONNECTED) {
                    Spacer(modifier = Modifier.width(8.dp))
                    PrimaryKey(label = "Try again", onClick = onRetry, testTag = "nearby_retry")
                }
            }
        }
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
    Dialog(onDismissRequest = onDismiss) {
        DialogCard {
            Text(
                text = if (own != null) "Resign?" else "Who resigns?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    state.isNearbyGame -> "${state.nearby?.opponentLabel} wins the game."
                    own != null -> "You resign and the computer takes the point."
                    else -> "The other player takes the point."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Depth.TextMid
            )
            Spacer(modifier = Modifier.height(20.dp))
            if (own != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuietAction(label = "Cancel", onClick = onDismiss)
                    Spacer(modifier = Modifier.width(8.dp))
                    PrimaryKey(
                        label = "Resign",
                        onClick = { onResign(own) },
                        color = Depth.CoralDeep,
                        testTag = "confirm_button"
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PieceColor.entries.forEach { color ->
                        PrimaryKey(
                            label = "${color.displayName} resigns",
                            onClick = { onResign(color) },
                            color = Depth.CoralDeep,
                            modifier = Modifier.weight(1f),
                            testTag = "resign_${color.name.lowercase()}"
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    QuietAction(label = "Cancel", onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        ),
        color = Depth.TextLow,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

/** One option in a row of mutually exclusive choices: a key that stays pressed when chosen. */
@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .depthSlab(
                shape = shape,
                color = if (selected) Depth.VioletDeep else Depth.Slab,
                elevation = if (selected) 1.dp else 5.dp,
                glow = if (selected) Depth.Violet else Color.Black
            )
            .border(1.dp, if (selected) Depth.Violet else Color.Transparent, shape)
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Depth.TextHigh else Depth.TextMid
        )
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
    Dialog(onDismissRequest = onDismiss) {
        DialogCard {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Depth.TextMid
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuietAction(label = dismissLabel, onClick = onDismiss, testTag = "dismiss_button")
                Spacer(modifier = Modifier.width(8.dp))
                PrimaryKey(label = confirmLabel, onClick = onConfirm, testTag = "confirm_button")
            }
        }
    }
}

@Composable
private fun GameOverDialog(
    result: GameResult,
    state: ChessGameUiState,
    onNewGame: () -> Unit,
    onReviewBoard: () -> Unit
) {
    val nearby = state.nearby
    val winner = result.winner
    val headline = when {
        winner == null -> result.headline()
        state.isNearbyGame -> if (winner == nearby?.localColor) "You win!" else "${nearby?.opponentLabel} wins"
        state.vsComputer -> if (winner == state.setup.humanColor) "You win!" else "The computer wins"
        else -> result.headline()
    }
    Dialog(onDismissRequest = onReviewBoard) {
        DialogCard {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .depthSlab(
                            CircleShape,
                            color = if (winner == null) Depth.SlabHigh else Depth.GoldDeep,
                            elevation = 18.dp,
                            glow = if (winner == null) Depth.Violet else Depth.Gold
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PieceGlyph(
                        piece = Piece(winner ?: PieceColor.WHITE, PieceType.KING),
                        fontSize = 46.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                color = if (winner == null) Depth.Violet else Depth.Gold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("game_over_headline")
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${result.scoreLine} · ${result.detail()}",
                style = MaterialTheme.typography.bodyMedium,
                color = Depth.TextMid,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (nearby?.rematchOffered == true) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${nearby.opponentLabel} wants another game.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Depth.Mint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuietAction(label = "Review board", onClick = onReviewBoard)
                Spacer(modifier = Modifier.width(8.dp))
                PrimaryKey(
                    label = if (nearby != null) "Play again" else "New game",
                    onClick = onNewGame,
                    enabled = nearby == null || nearby.phase == NearbyPhase.CONNECTED,
                    testTag = "game_over_new_game"
                )
            }
        }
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
