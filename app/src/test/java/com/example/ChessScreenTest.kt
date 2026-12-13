package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.chess.ChessDifficulty
import com.example.chess.ChessGame
import com.example.chess.GameEndReason
import com.example.chess.GameResult
import com.example.chess.PieceColor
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
import com.example.ui.ChessActions
import com.example.ui.ChessGameContent
import com.example.ui.ChessSetupContent
import com.example.ui.GameOverContent
import com.example.ui.MoreSheetContent
import com.example.ui.NearbyLobbyContent
import com.example.ui.components.DialogPanel
import com.example.ui.components.SheetBody
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The redesigned chess screen, its sheets and its game-over panel, fed with fixed states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ChessScreenTest {

    @get:Rule val compose = createComposeRule()

    private fun game(vararg san: String): ChessGame =
        san.fold(ChessGame.new()) { g, m -> requireNotNull(g.playSan(m)) { "illegal $m" } }

    private val vsComputer = ChessSetup(opponent = ChessOpponent.COMPUTER, difficulty = ChessDifficulty.DEFAULT, side = ChessSide.WHITE)

    /** Two knights defence after 5 moves each, White to move with the g5 knight picked up. */
    private fun midgame(): ChessGameUiState {
        val g = game("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5", "d5", "exd5", "Nxd5")
        return ChessGameUiState(
            game = g,
            setup = vsComputer,
            timeControl = GameTimeControl.DEFAULT,
            whiteTimeMs = 241_000,
            blackTimeMs = 268_000,
            clockRunning = true,
            clockStarted = true,
            selectedSquare = Square.fromName("g5"),
            legalTargets = g.position.legalMovesFrom(Square.fromName("g5")).map { it.to }.toSet(),
            setupSeen = true,
        )
    }

    /** Two friends face to face, Black short of time and in check. */
    private fun faceToFace(): ChessGameUiState = ChessGameUiState(
        game = game("e4", "e5", "Qh5", "Nc6", "Qxf7+"),
        timeControl = GameTimeControl.DEFAULT,
        whiteTimeMs = 132_000,
        blackTimeMs = 21_000,
        clockRunning = true,
        clockStarted = true,
        setupSeen = true,
    )

    private fun show(state: ChessGameUiState, dark: Boolean = true, actions: ChessActions = ChessActions()) {
        compose.setContent { AppTheme(darkTheme = dark) { ChessGameContent(state, actions = actions) } }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage(filePath = "build/screenshots/phase3/$name.png")

    @Test
    fun fourActionsReachTheirHandlers() {
        val pressed = mutableListOf<String>()
        show(
            midgame().copy(selectedSquare = Square.NONE, legalTargets = emptySet()),
            actions = ChessActions(
                onUndo = { pressed += "undo" },
                onFlip = { pressed += "flip" },
                onDraw = { pressed += "draw" },
                onMore = { pressed += "more" },
                onTogglePause = { pressed += "pause" },
                onExit = { pressed += "exit" },
            ),
        )
        listOf("undo_button", "flip_board_button", "draw_button", "more_button", "pause_button", "exit_game_button")
            .forEach { compose.onNodeWithTag(it).performClick() }
        assertEquals(listOf("undo", "flip", "draw", "more", "pause", "exit"), pressed)
    }

    @Test
    fun boardTapsReportEngineSquares() {
        val tapped = mutableListOf<Int>()
        show(ChessGameUiState(setupSeen = true), actions = ChessActions(onSquare = { tapped += it }))
        compose.onNodeWithTag("square_e2").performClick()
        assertEquals(listOf(Square.fromName("e2")), tapped)
    }

    @Test
    fun undoIsOffInANearbyGame() {
        show(
            ChessGameUiState(
                game = game("e4"),
                nearby = NearbySession(NearbyRole.HOST, NearbyPhase.CONNECTED, opponentName = "Pixel 8", localColor = PieceColor.WHITE, inGame = true),
                setupSeen = true,
            )
        )
        compose.onNodeWithTag("undo_button").assertIsNotEnabled()
    }

    @Test fun openingDark() { show(ChessGameUiState(setup = vsComputer, setupSeen = true)); shot("chess_opening_dark") }
    @Test fun midgameDark() { show(midgame()); shot("chess_midgame_dark") }
    @Test fun midgameLight() { show(midgame(), dark = false); shot("chess_midgame_light") }
    @Test fun faceToFaceDark() { show(faceToFace()); shot("chess_face_to_face_dark") }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun smallPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        show(faceToFace())
        shot("chess_small_large_font")
    }

    // Sheets and the game-over panel, laid out flat so they can be captured without a window.

    @Composable
    private fun Panels(content: @Composable () -> Unit) {
        Column(
            Modifier.testTag("panels").padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
            content = { content() },
        )
    }

    @Composable
    private fun Caption(text: String) = Text(text, style = AppTheme.type.caption, color = AppTheme.colors.muted)

    @Composable
    private fun Sheet(
        title: String,
        titleTag: String? = null,
        body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
    ) {
        androidx.compose.material3.Surface(
            color = AppTheme.colors.surface,
            shape = com.example.ui.theme.AppShapes.sheet,
            modifier = Modifier.fillMaxWidth(),
        ) { Box(Modifier.padding(top = Spacing.l)) { SheetBody(title, titleTestTag = titleTag, content = body) } }
    }

    private val timeControls = listOf(
        GameTimeControl.UNLIMITED,
        GameTimeControl("Bullet 1+0", 60_000),
        GameTimeControl.DEFAULT,
        GameTimeControl("Rapid 10+0", 600_000),
    )

    private fun capturePanels(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent { AppTheme(darkTheme = dark) { Panels(content) } }
        compose.onNodeWithTag("panels").captureRoboImage(filePath = "build/screenshots/phase3/$name.png")
    }

    @Composable
    private fun SheetsGallery() {
        Caption("Setup sheet, computer")
        Sheet("New game") {
            ChessSetupContent(timeControls, GameTimeControl.DEFAULT, vsComputer, false, false, {}, { _, _ -> }, { _, _ -> }, {})
        }
        Caption("Setup sheet, two phones")
        Sheet("New game") {
            ChessSetupContent(timeControls, GameTimeControl.DEFAULT, ChessSetup(), true, false, {}, { _, _ -> }, { _, _ -> }, {})
        }
        Caption("More sheet, two players on one phone")
        Sheet("Game") { MoreSheetContent(faceToFace().copy(boardTilt = false), {}, {}, {}, {}, {}) }
    }

    @Composable
    private fun LobbyGallery() {
        Caption("Host, waiting")
        Sheet("Waiting for a friend", "nearby_title") { NearbyLobbyContent(NearbySession(NearbyRole.HOST), {}, {}, {}) }
        Caption("Guest, a game found")
        Sheet("Games nearby", "nearby_title") {
            NearbyLobbyContent(NearbySession(NearbyRole.GUEST, peers = listOf(NearbyPeer("1", "Pixel 8"))), {}, {}, {})
        }
        Caption("Connecting, check the code")
        Sheet("Connecting to Pixel 8", "nearby_title") {
            NearbyLobbyContent(NearbySession(NearbyRole.GUEST, NearbyPhase.CONNECTING, opponentName = "Pixel 8", authDigits = "4821"), {}, {}, {})
        }
        Caption("Lost")
        Sheet("Not connected", "nearby_title") {
            NearbyLobbyContent(
                NearbySession(NearbyRole.GUEST, NearbyPhase.DISCONNECTED, message = "The other phone went out of range."),
                {}, {}, {},
            )
        }
    }

    @Composable
    private fun GameOverGallery() {
        val win = midgame().copy(game = game("f3", "e5", "g4", "Qh4#"))
        DialogPanel { GameOverContent(win.game.result!!, win.copy(setup = vsComputer.copy(humanColor = PieceColor.BLACK)), {}, {}, {}) }
        val draw = midgame().copy(game = game("e4").agreeDraw())
        DialogPanel { GameOverContent(draw.game.result ?: GameResult.draw(GameEndReason.DRAW_AGREED), draw, {}, {}, {}) }
    }

    @Config(qualifiers = "w412dp-h2400dp-xxhdpi")
    @Test fun sheetsDark() = capturePanels("chess_sheets_dark", true) { SheetsGallery() }
    @Config(qualifiers = "w412dp-h2400dp-xxhdpi")
    @Test fun sheetsLight() = capturePanels("chess_sheets_light", false) { SheetsGallery() }
    @Config(qualifiers = "w412dp-h2400dp-xxhdpi")
    @Test fun lobbyDark() = capturePanels("chess_lobby_dark", true) { LobbyGallery() }
    @Test fun gameOverDark() = capturePanels("chess_game_over_dark", true) { GameOverGallery() }
    @Test fun gameOverLight() = capturePanels("chess_game_over_light", false) { GameOverGallery() }
}
