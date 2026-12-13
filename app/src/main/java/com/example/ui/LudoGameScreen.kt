package com.example.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ludo.LudoBoard
import com.example.ludo.LudoColor
import com.example.ludo.LudoEventKind
import com.example.ludo.LudoGame
import com.example.ludo.LudoRules
import com.example.model.LudoSetup
import com.example.model.LudoUiState
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppDialog
import com.example.ui.components.BannerTone
import com.example.ui.components.ChoiceChips
import com.example.ui.components.DialogMessage
import com.example.ui.components.DialogTitle
import com.example.ui.components.IconAction
import com.example.ui.components.LudoDie
import com.example.ui.components.LudoSeatPanel
import com.example.ui.components.LudoTokenView
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.SheetLabel
import com.example.ui.components.StatusBanner
import com.example.ui.components.SwitchRow
import com.example.ui.components.TextAction
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing
import com.example.viewmodel.LudoViewModel

/** Everything a player can do on the Ludo table, so the layout can be shown without a view model. */
data class LudoActions(
    val onExit: () -> Unit = {},
    val onRoll: () -> Unit = {},
    val onToken: (LudoColor, Int) -> Unit = { _, _ -> },
    val onOpenSetup: () -> Unit = {},
    val onToggleSound: () -> Unit = {},
    val onNewGame: () -> Unit = {},
)

/** The Ludo table: four seats round one board, each with its own die. */
@Composable
fun LudoGameScreen(
    viewModel: LudoViewModel,
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    var showSetup by remember { mutableStateOf(false) }
    var confirmNewGame by remember { mutableStateOf(false) }

    // A game of Ludo runs long, so the screen stays awake while it is open.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // Starting over throws a game away, so ask first once any token has left its yard.
    val gameInProgress = !state.game.isOver && state.game.allTokens.any { it.progress > 0 }

    // The table setup opens once, so choosing two, three or four players comes first.
    LaunchedEffect(state.setupSeen) {
        if (!state.setupSeen) {
            showSetup = true
            viewModel.markSetupSeen()
        }
    }

    LudoGameContent(
        state = state,
        modifier = modifier,
        actions = LudoActions(
            onExit = onExit,
            onRoll = { viewModel.rollDice() },
            onToken = { color, index -> viewModel.onTokenTapped(color, index) },
            onOpenSetup = { showSetup = true },
            onToggleSound = { viewModel.toggleSound() },
            onNewGame = { if (gameInProgress) confirmNewGame = true else viewModel.newGame() },
        ),
    )

    if (confirmNewGame) {
        AppDialog(onDismiss = { confirmNewGame = false }) {
            ConfirmNewGameContent(
                onConfirm = {
                    confirmNewGame = false
                    viewModel.newGame()
                },
                onKeep = { confirmNewGame = false },
            )
        }
    }

    if (showSetup) {
        AppBottomSheet(title = "New Ludo game", onDismiss = { showSetup = false }) {
            LudoSetupContent(
                setup = state.setup,
                onStart = {
                    viewModel.newGame(it)
                    showSetup = false
                },
                onCancel = { showSetup = false },
            )
        }
    }

    if (state.game.isOver && !state.resultDismissed) {
        AppDialog(onDismiss = { viewModel.dismissResult() }) {
            LudoResultContent(
                game = state.game,
                setup = state.setup,
                onPlayAgain = {
                    viewModel.newGame()
                    viewModel.dismissResult()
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

/** The table itself: top bar, two seats above the board, two below, and one line of news. */
@Composable
fun LudoGameContent(
    state: LudoUiState,
    modifier: Modifier = Modifier,
    actions: LudoActions = LudoActions(),
) {
    val c = AppTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val screenHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = screenHeight)
                .padding(horizontal = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            LudoTopBar(state, actions)
            // The board and its seats sit in the middle, with equal space above and below.
            Spacer(Modifier.weight(1f))
            SeatRow(LudoColor.RED, LudoColor.GREEN, state, rotated = state.setup.tableMode, onRoll = actions.onRoll)
            LudoBoardView(
                state = state,
                onTokenClick = actions.onToken,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            )
            SeatRow(LudoColor.BLUE, LudoColor.YELLOW, state, rotated = false, onRoll = actions.onRoll)
            NewsLine(state)
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun LudoTopBar(state: LudoUiState, actions: LudoActions) {
    val c = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back to modes",
            onClick = actions.onExit,
            modifier = Modifier.testTag("exit_ludo_button"),
        )
        Column(Modifier.weight(1f).padding(horizontal = Spacing.xs)) {
            Text("Ludo", style = AppTheme.type.heading, color = c.text, maxLines = 1)
            Text(
                state.setup.describe(),
                style = AppTheme.type.caption,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconAction(
            Icons.Filled.Group,
            contentDescription = "Choose players",
            onClick = actions.onOpenSetup,
            modifier = Modifier.testTag("players_button"),
        )
        IconAction(
            if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            contentDescription = if (state.soundEnabled) "Turn sound off" else "Turn sound on",
            onClick = actions.onToggleSound,
            modifier = Modifier.testTag("ludo_sound_button"),
        )
        IconAction(
            Icons.Filled.Refresh,
            contentDescription = "New game",
            onClick = actions.onNewGame,
            modifier = Modifier.testTag("ludo_new_game_button"),
        )
    }
}

/** The two seats along one edge of the board, each in the corner its yard occupies. */
@Composable
private fun SeatRow(left: LudoColor, right: LudoColor, state: LudoUiState, rotated: Boolean, onRoll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        // The die always sits at the outer edge, over that colour's own yard.
        Seat(left, state, dieOnStart = !rotated, rotated = rotated, onRoll = onRoll, modifier = Modifier.weight(1f))
        Seat(right, state, dieOnStart = rotated, rotated = rotated, onRoll = onRoll, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Seat(
    color: LudoColor,
    state: LudoUiState,
    dieOnStart: Boolean,
    rotated: Boolean,
    onRoll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tag = Modifier.testTag("seat_${color.name.lowercase()}")
    val turned = if (rotated) Modifier.rotate(180f) else Modifier
    val player = state.seat(color)
    if (player == null) {
        EmptySeat(color, modifier.then(turned).then(tag))
        return
    }
    val isActive = state.isOnTurn(color)
    LudoSeatPanel(
        color = color,
        name = color.displayName,
        status = "${seatName(state, color)} · ${seatStatus(state, color)}",
        isActive = isActive,
        isComputer = player.isBot,
        dieOnStart = dieOnStart,
        modifier = modifier.then(turned).then(tag),
    ) {
        LudoDie(
            value = state.diceFace,
            rolling = state.isRolling,
            onRoll = onRoll,
            enabled = state.canRoll,
            size = 44.dp,
            rim = color.brand,
            modifier = Modifier.testTag("dice_${color.name.lowercase()}"),
        )
    }
}

/** A corner nobody sits at keeps its place, so the board stays centred. */
@Composable
private fun EmptySeat(color: LudoColor, modifier: Modifier) {
    val c = AppTheme.colors
    Surface(
        shape = AppShapes.card,
        color = c.background,
        border = androidx.compose.foundation.BorderStroke(1.dp, c.outline),
        modifier = modifier.heightIn(min = 64.dp),
    ) {
        Box(Modifier.heightIn(min = 64.dp).padding(Spacing.s), contentAlignment = Alignment.CenterStart) {
            Text("${color.displayName} · not playing", style = AppTheme.type.caption, color = c.muted, maxLines = 2)
        }
    }
}

/** Who sits in a seat: "You" for a lone human against the computer, otherwise "Player" or "Computer". */
internal fun seatName(state: LudoUiState, color: LudoColor): String {
    val player = state.seat(color) ?: return "Empty"
    return when {
        player.isBot -> "Computer"
        state.setup.humanCount == 1 -> "You"
        else -> "Player"
    }
}

/** The one line under a seat's name: what to do now on the seat in turn, progress otherwise. */
internal fun seatStatus(state: LudoUiState, color: LudoColor): String {
    val player = state.seat(color) ?: return "Not playing"
    val place = state.game.finishOrder.indexOf(color)
    if (place >= 0) return "${placeLabel(place + 1)} place"
    if (!state.isOnTurn(color)) return "${player.tokensHome}/${LudoBoard.TOKENS_PER_PLAYER} home"
    return when {
        state.isRolling -> "Rolling…"
        player.isBot -> "Thinking…"
        state.awaitingTokenChoice -> "Pick a token"
        state.canRoll && state.game.consecutiveSixes > 0 -> "Six! Roll again"
        state.canRoll -> "Tap the die"
        else -> "Your turn"
    }
}

/**
 * One line of news under the board. A six, a capture and a token reaching home each get their own
 * icon and tone, so the moment is clear without reading every word.
 */
@Composable
private fun NewsLine(state: LudoUiState) {
    val kinds = state.game.lastEvents.map { it.kind }.toSet()
    val (tone, icon) = when {
        LudoEventKind.GAME_OVER in kinds || LudoEventKind.PLAYER_HOME in kinds ->
            BannerTone.SUCCESS to Icons.Filled.EmojiEvents
        LudoEventKind.TOKEN_HOME in kinds -> BannerTone.SUCCESS to null
        LudoEventKind.CAPTURED in kinds -> BannerTone.DANGER to null
        LudoEventKind.THREE_SIXES in kinds -> BannerTone.WARNING to null
        else -> BannerTone.INFO to Icons.Filled.Casino
    }
    StatusBanner(
        text = state.message,
        tone = tone,
        icon = icon,
        modifier = Modifier.testTag("ludo_message"),
    )
}

/** The table setup: how many players, who plays each colour, and the blockade rule. */
@Composable
fun ColumnScope.LudoSetupContent(
    setup: LudoSetup,
    onStart: (LudoSetup) -> Unit,
    onCancel: () -> Unit,
) {
    var playerCount by remember { mutableStateOf(setup.playerCount) }
    var bots by remember { mutableStateOf(setup.botColors) }
    var blockades by remember { mutableStateOf(setup.rules.blockades) }
    val seats = LudoGame.seatsFor(playerCount)

    SheetLabel("Players")
    ChoiceChips(
        options = listOf(2, 3, 4),
        selected = playerCount,
        label = { "$it players" },
        onSelect = { playerCount = it },
        testTagFor = { "player_count_$it" },
    )

    SheetLabel("Who plays each colour")
    seats.forEach { color ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            LudoTokenView(color, size = 28.dp)
            Spacer(Modifier.width(Spacing.s))
            SwitchRow(
                title = "Computer plays ${color.displayName}",
                hint = if (color in bots) "The phone moves these tokens" else "A person at the table plays",
                checked = color in bots,
                onCheckedChange = { isBot -> bots = if (isBot) bots + color else bots - color },
                testTag = "bot_switch_${color.name.lowercase()}",
                modifier = Modifier.weight(1f),
            )
        }
    }

    SwitchRow(
        title = "Blockades",
        hint = "Two tokens on one square stop everyone else passing",
        checked = blockades,
        onCheckedChange = { blockades = it },
        testTag = "blockades_switch",
    )

    PrimaryButton(
        text = "Start game",
        onClick = {
            onStart(LudoSetup(playerCount = playerCount, botColors = bots, rules = LudoRules(blockades = blockades)))
        },
        modifier = Modifier.fillMaxWidth().testTag("ludo_start_button"),
    )
    TextAction("Cancel", onCancel, modifier = Modifier.align(Alignment.CenterHorizontally))
}

/** Asked before a game in progress is thrown away. */
@Composable
fun ColumnScope.ConfirmNewGameContent(onConfirm: () -> Unit, onKeep: () -> Unit) {
    DialogTitle("Start a new game?")
    DialogMessage("The game on the board now will be lost.")
    PrimaryButton("New game", onConfirm, modifier = Modifier.fillMaxWidth().testTag("confirm_ludo_new_game"))
    SecondaryButton("Keep playing", onKeep, modifier = Modifier.fillMaxWidth())
}

/** The end of a game: who won, the full order, and what to do next. */
@Composable
fun ColumnScope.LudoResultContent(
    game: LudoGame,
    setup: LudoSetup,
    onPlayAgain: () -> Unit,
    onReviewBoard: () -> Unit,
    onHome: () -> Unit,
) {
    val c = AppTheme.colors
    val winner = game.winner
    val youWon = winner != null && !game.player(winner).isBot && setup.humanCount == 1
    Box(
        Modifier
            .align(Alignment.CenterHorizontally)
            .size(72.dp)
            .clip(CircleShape)
            .background(c.raised),
        contentAlignment = Alignment.Center,
    ) {
        if (winner != null) LudoTokenView(winner, size = 44.dp)
    }
    Text(
        text = when {
            winner == null -> "Game over"
            youWon -> "You win"
            else -> "${winner.displayName} wins"
        },
        style = AppTheme.type.title,
        color = c.text,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading(); liveRegion = LiveRegionMode.Polite }
            .testTag("ludo_result_headline"),
    )
    Text(
        "First to bring all four tokens home",
        style = AppTheme.type.body,
        color = c.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        game.standings.forEachIndexed { index, color ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(placeLabel(index + 1), style = AppTheme.type.label, color = c.muted, modifier = Modifier.width(44.dp))
                LudoTokenView(color, size = 24.dp)
                Spacer(Modifier.width(Spacing.s))
                Text(
                    "${color.displayName} · ${resultName(game, setup, color)}",
                    style = AppTheme.type.label,
                    color = c.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${game.player(color).tokensHome}/${LudoBoard.TOKENS_PER_PLAYER} home",
                    style = AppTheme.type.caption,
                    color = c.muted,
                )
            }
        }
    }
    PrimaryButton("Play again", onPlayAgain, icon = Icons.Filled.Refresh, modifier = Modifier.fillMaxWidth().testTag("ludo_result_new_game"))
    SecondaryButton("Review board", onReviewBoard, modifier = Modifier.fillMaxWidth().testTag("ludo_review_board"))
    TextAction("Home", onHome, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("ludo_home_button"))
}

private fun resultName(game: LudoGame, setup: LudoSetup, color: LudoColor): String = when {
    game.player(color).isBot -> "Computer"
    setup.humanCount == 1 -> "You"
    else -> "Player"
}

internal fun placeLabel(place: Int): String = when (place) {
    1 -> "1st"
    2 -> "2nd"
    3 -> "3rd"
    else -> "${place}th"
}
