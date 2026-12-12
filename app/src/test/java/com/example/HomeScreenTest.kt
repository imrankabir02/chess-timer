package com.example

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.ContinueGame
import com.example.ui.HomeScreen
import com.example.ui.theme.AppTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Behaviour and screenshots for the redesigned Home screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class HomeScreenTest {

    @get:Rule val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun show(dark: Boolean = true, continueGame: ContinueGame? = null, settings: Boolean = true) {
        compose.setContent {
            AppTheme(darkTheme = dark) {
                HomeScreen(
                    onPlayChess = { opened += "chess" },
                    onOpenClock = { opened += "clock" },
                    onPlayLudo = { opened += "ludo" },
                    onPlayNearby = { opened += "nearby" },
                    continueGame = continueGame,
                    onContinue = { opened += "continue" },
                    onOpenSettings = if (settings) ({ opened += "settings" }) else null,
                    modifier = Modifier,
                )
            }
        }
    }

    private val sampleGame = ContinueGame("Chess vs computer (Medium)", "Move 14 · your turn · 4:12 left")

    @Test
    fun eachModeCardOpensItsMode() {
        show()
        listOf("mode_play_chess", "mode_play_nearby", "mode_play_ludo", "mode_chess_clock").forEach {
            compose.onNodeWithTag(it).performScrollTo().performClick()
        }
        compose.onNodeWithContentDescription("Settings").performClick()
        assertEquals(listOf("chess", "nearby", "ludo", "clock", "settings"), opened)
    }

    @Test
    fun noContinueCardWithoutASavedGame() {
        show(continueGame = null)
        compose.onNodeWithTag("continue_game_button").assertDoesNotExist()
    }

    @Test
    fun continueCardResumesTheSavedGame() {
        show(continueGame = sampleGame)
        compose.onNodeWithTag("continue_game_button").assertIsDisplayed().performClick()
        assertEquals(listOf("continue"), opened)
    }

    @Test
    fun settingsIconHiddenWithoutASettingsScreen() {
        show(settings = false)
        compose.onNodeWithTag("settings_button").assertDoesNotExist()
    }

    private fun shot(name: String) =
        compose.onRoot().captureRoboImage(filePath = "build/screenshots/phase3/$name.png")

    @Test fun homeDark() { show(dark = true); shot("home_dark") }
    @Test fun homeLight() { show(dark = false); shot("home_light") }
    @Test fun homeContinueDark() { show(dark = true, continueGame = sampleGame); shot("home_continue_dark") }
    @Test fun homeContinueLight() { show(dark = false, continueGame = sampleGame); shot("home_continue_light") }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun homeSmallPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        show(dark = true, continueGame = sampleGame)
        shot("home_small_large_font")
    }
}
