package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.example.ludo.LudoBoard
import com.example.ludo.LudoColor
import com.example.ludo.LudoEvent
import com.example.ludo.LudoEventKind
import com.example.ludo.LudoGame
import com.example.ludo.LudoMove
import com.example.ludo.LudoPlayer
import com.example.ludo.LudoToken
import com.example.model.LudoSetup
import com.example.model.LudoUiState
import com.example.ui.ConfirmNewGameContent
import com.example.ui.LudoActions
import com.example.ui.LudoGameContent
import com.example.ui.LudoResultContent
import com.example.ui.LudoSetupContent
import com.example.ui.components.DialogPanel
import com.example.ui.components.SheetBody
import com.example.ui.seatStatus
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing
import com.example.ui.tokenPlacements
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The redesigned Ludo table, its setup sheet and its result panel, fed with fixed states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class LudoScreenTest {

    @get:Rule val compose = createComposeRule()

    private val vsComputer = LudoSetup()

    private fun player(color: LudoColor, vararg progress: Int, bot: Boolean = false) =
        LudoPlayer(color, isBot = bot, tokens = progress.mapIndexed { i, p -> LudoToken(color, i, p) })

    /**
     * Red to move after rolling a six. Two red tokens share a square with a blue one, Yellow has a
     * token in its home column and Green has just moved.
     */
    private fun midgame(setup: LudoSetup = vsComputer): LudoUiState {
        val game = LudoGame(
            players = listOf(
                player(LudoColor.RED, 0, 10, 10, 57),
                player(LudoColor.GREEN, 0, 0, 30, 8, bot = LudoColor.GREEN in setup.botColors),
                player(LudoColor.YELLOW, 0, 54, 18, 0, bot = LudoColor.YELLOW in setup.botColors),
                player(LudoColor.BLUE, 23, 0, 0, 44, bot = LudoColor.BLUE in setup.botColors),
            ),
            turnIndex = 0,
            dice = 6,
            consecutiveSixes = 1,
            lastEvents = listOf(LudoEvent(LudoEventKind.ROLLED, LudoColor.RED, "Red rolled 6")),
        )
        return LudoUiState(
            game = game,
            setup = setup,
            diceFace = 6,
            lastMove = LudoMove(token = LudoToken(LudoColor.GREEN, 2, 25), to = 30),
            message = "Red rolled a 6 · pick a token",
            setupSeen = true,
        )
    }

    /** Three people round one phone and one computer: the far seats turn to face their players. */
    private fun table(): LudoUiState {
        val setup = LudoSetup(botColors = setOf(LudoColor.BLUE))
        val base = midgame(setup).game
        val game = base.copy(
            turnIndex = 1,
            dice = null,
            consecutiveSixes = 0,
            lastEvents = listOf(LudoEvent(LudoEventKind.CAPTURED, LudoColor.RED, "Red captured Blue")),
        )
        return LudoUiState(game = game, setup = setup, diceFace = 3, message = "Red captured Blue", setupSeen = true)
    }

    /** Two players, so Green and Blue sit out. */
    private fun twoPlayers(): LudoUiState {
        val setup = LudoSetup(playerCount = 2, botColors = setOf(LudoColor.YELLOW))
        return LudoUiState(game = LudoGame.new(2, setup.activeBots), setup = setup, setupSeen = true)
    }

    private fun finished(): LudoGame = LudoGame(
        players = listOf(
            player(LudoColor.RED, 57, 57, 57, 57),
            player(LudoColor.GREEN, 57, 57, 57, 57, bot = true),
            player(LudoColor.YELLOW, 57, 57, 57, 57, bot = true),
            player(LudoColor.BLUE, 40, 57, 0, 12, bot = true),
        ),
        finishOrder = listOf(LudoColor.RED, LudoColor.YELLOW, LudoColor.GREEN),
    )

    private fun show(state: LudoUiState, dark: Boolean = true, actions: LudoActions = LudoActions()) {
        compose.setContent { AppTheme(darkTheme = dark) { LudoGameContent(state, actions = actions) } }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage(filePath = "build/screenshots/phase3/$name.png")

    @Test
    fun topBarDieAndTokensReachTheirHandlers() {
        val calls = mutableListOf<String>()
        val actions = LudoActions(
            onExit = { calls += "exit" },
            onRoll = { calls += "roll" },
            onToken = { color, index -> calls += "token ${color.name} $index" },
            onOpenSetup = { calls += "players" },
            onToggleSound = { calls += "sound" },
            onNewGame = { calls += "new" },
        )
        compose.setContent {
            AppTheme {
                val opening = LudoUiState(game = LudoGame.new(4, vsComputer.activeBots), setupSeen = true)
                LudoGameContent(opening, actions = actions)
            }
        }
        listOf("exit_ludo_button", "players_button", "ludo_sound_button", "ludo_new_game_button", "dice_red")
            .forEach { compose.onNodeWithTag(it).performClick() }
        assertEquals(listOf("exit", "players", "sound", "new", "roll"), calls)
    }

    @Test
    fun aMovableTokenReportsItsColourAndIndex() {
        var tapped: Pair<LudoColor, Int>? = null
        show(midgame(), actions = LudoActions(onToken = { color, index -> tapped = color to index }))
        compose.onNodeWithTag("dice_red").assertIsNotEnabled()
        compose.onNodeWithTag("token_red_0").performClick()
        assertEquals(LudoColor.RED to 0, tapped)
    }

    @Test
    fun theDieWorksOnlyForThePlayerOnTurn() {
        show(table())
        compose.onNodeWithTag("dice_green").assertIsEnabled()
        compose.onNodeWithTag("dice_red").assertDoesNotExist()
    }

    @Test
    fun sameColourStacksMergeAndMixedSquaresFanOut() {
        val placements = tokenPlacements(midgame())
        val shared = LudoBoard.pointOf(LudoColor.RED, 1, 10)
        val nearShared = placements.filter {
            kotlin.math.abs(it.point.row - shared.row) < 0.5f && kotlin.math.abs(it.point.col - shared.col) < 0.5f
        }
        // Two red tokens and one blue token on one square: one red token with a count, one blue.
        assertEquals(2, nearShared.size)
        assertEquals(2, nearShared.single { it.token.color == LudoColor.RED }.stack)
        assertTrue(nearShared.all { it.scale < 0.7f })
        // Every token is still accounted for, drawn on its own or counted in a stack.
        assertEquals(16, placements.sumOf { it.stack })
    }

    @Test
    fun seatStatusSaysWhatToDoNow() {
        assertEquals("Pick a token", seatStatus(midgame(), LudoColor.RED))
        assertEquals("0/4 home", seatStatus(midgame(), LudoColor.YELLOW))
        assertEquals("Tap the die", seatStatus(table(), LudoColor.GREEN))
        assertEquals("1st place", seatStatus(LudoUiState(game = finished(), setupSeen = true), LudoColor.RED))
    }

    @Test fun openingDark() {
        show(LudoUiState(game = LudoGame.new(4, vsComputer.activeBots), setupSeen = true))
        shot("ludo_opening_dark")
    }

    @Test fun midgameDark() { show(midgame()); shot("ludo_midgame_dark") }
    @Test fun midgameLight() { show(midgame(), dark = false); shot("ludo_midgame_light") }
    @Test fun tableModeDark() { show(table()); shot("ludo_table_dark") }
    @Test fun twoPlayersDark() { show(twoPlayers()); shot("ludo_two_players_dark") }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun smallPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        show(midgame())
        shot("ludo_small_large_font")
    }

    // The setup sheet and the dialogs, laid out flat so they can be captured without a window.

    private fun capturePanels(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            AppTheme(darkTheme = dark) {
                Column(
                    Modifier.testTag("panels").padding(Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) { content() }
            }
        }
        compose.onNodeWithTag("panels").captureRoboImage(filePath = "build/screenshots/phase3/$name.png")
    }

    @Composable
    private fun Panels() {
        Text("Setup sheet", style = AppTheme.type.caption, color = AppTheme.colors.muted)
        Surface(color = AppTheme.colors.surface, shape = AppShapes.sheet, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(top = Spacing.l)) {
                SheetBody("New Ludo game") { LudoSetupContent(vsComputer, {}, {}) }
            }
        }
        Text("Before a new game", style = AppTheme.type.caption, color = AppTheme.colors.muted)
        DialogPanel { ConfirmNewGameContent({}, {}) }
        Text("Game over", style = AppTheme.type.caption, color = AppTheme.colors.muted)
        DialogPanel { LudoResultContent(finished(), vsComputer, {}, {}, {}) }
    }

    @Config(qualifiers = "w412dp-h2400dp-xxhdpi")
    @Test fun panelsDark() = capturePanels("ludo_panels_dark", true) { Panels() }

    @Config(qualifiers = "w412dp-h2400dp-xxhdpi")
    @Test fun panelsLight() = capturePanels("ludo_panels_light", false) { Panels() }
}
