package com.example

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.chess.ChessGame
import com.example.data.AppSettings
import com.example.data.SettingsStore
import com.example.data.ThemeMode
import com.example.ludo.LudoColor
import com.example.model.TimingStyle
import com.example.ui.ChessBoard
import com.example.ui.CustomClockBuilderContent
import com.example.ui.SettingsContent
import com.example.ui.components.DialogPanel
import com.example.ui.components.LudoTokenView
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BoardTheme
import com.example.ui.theme.Spacing
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings, the restyled custom time dialog and the phase 4 polish (motion, contrast, small phones). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class SettingsAndPolishTest {

    @get:Rule val compose = createComposeRule()

    private fun shot(name: String) = compose.onRoot().captureRoboImage(filePath = "build/screenshots/phase4/$name.png")

    // region Settings

    @Test
    fun settingsStoreKeepsEveryChoice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)
        assertEquals(AppSettings(), store.settings.value)
        store.update {
            it.copy(
                themeMode = ThemeMode.LIGHT, boardTheme = BoardTheme.SLATE, boardPerspective = true,
                sound = false, haptics = false, reducedMotion = true,
            )
        }
        val reopened = SettingsStore(context).settings.value
        assertEquals(ThemeMode.LIGHT, reopened.themeMode)
        assertEquals(BoardTheme.SLATE, reopened.boardTheme)
        assertTrue(reopened.boardPerspective)
        assertFalse(reopened.sound)
        assertFalse(reopened.haptics)
        assertTrue(reopened.reducedMotion)
    }

    @Test
    fun everySettingReachesTheStore() {
        var settings by mutableStateOf(AppSettings())
        var backs = 0
        compose.setContent {
            AppTheme(darkTheme = true) {
                SettingsContent(settings = settings, onChange = { settings = it(settings) }, onBack = { backs++ })
            }
        }
        compose.onNodeWithTag("theme_light").performClick()
        compose.onNodeWithTag("board_theme_green").performClick()
        compose.onNodeWithTag("settings_perspective_switch").performScrollTo().performClick()
        compose.onNodeWithTag("settings_sound_switch").performScrollTo().performClick()
        compose.onNodeWithTag("settings_haptics_switch").performScrollTo().performClick()
        compose.onNodeWithTag("settings_reduced_motion_switch").performScrollTo().performClick()
        compose.onNodeWithTag("settings_back_button").performClick()
        assertEquals(
            AppSettings(ThemeMode.LIGHT, BoardTheme.GREEN, boardPerspective = true, sound = false, haptics = false, reducedMotion = true),
            settings,
        )
        assertEquals(1, backs)
    }

    private fun showSettings(dark: Boolean, settings: AppSettings = AppSettings()) {
        compose.setContent {
            AppTheme(darkTheme = dark) { SettingsContent(settings, onChange = {}, onBack = {}) }
        }
    }

    @Test fun settingsDark() { showSettings(true); shot("settings_dark") }

    @Test
    fun settingsLight() {
        showSettings(false, AppSettings(ThemeMode.LIGHT, BoardTheme.GREEN, sound = false))
        shot("settings_light")
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun settingsSmallLargeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        showSettings(true)
        shot("settings_small_large_font")
    }

    // endregion
    // region Custom time control dialog

    @Test
    fun customTimeKeepsItsTagsAndChoosesExtraTime() {
        var saved: List<Any>? = null
        compose.setContent {
            AppTheme(darkTheme = true) {
                DialogPanel {
                    CustomClockBuilderContent(onDismiss = {}, onSave = { n, t, s, i, d -> saved = listOf(n, t, s, i, d) })
                }
            }
        }
        compose.onNodeWithTag("timing_increment").performClick()
        compose.onNodeWithTag("increment_plus").performScrollTo().performClick()
        compose.onNodeWithTag("increment_plus").performClick()
        compose.onNodeWithTag("minutes_minus").performClick()
        compose.onNodeWithTag("apply_preset_submit").performScrollTo().performClick()
        assertEquals(listOf("", 240_000L, TimingStyle.INCREMENT, 2, 0), saved)
    }

    @Test
    fun customTimeCannotSaveZero() {
        compose.setContent {
            AppTheme(darkTheme = true) {
                DialogPanel { CustomClockBuilderContent(onDismiss = {}, onSave = { _, _, _, _, _ -> error("saved") }) }
            }
        }
        repeat(5) { compose.onNodeWithTag("minutes_minus").performClick() }
        compose.onNodeWithTag("minutes_minus").assertIsNotEnabled()
        compose.onNodeWithTag("apply_preset_submit").performScrollTo().assertIsNotEnabled()
    }

    private fun showCustomTime(dark: Boolean, delay: Boolean = false) {
        compose.setContent {
            AppTheme(darkTheme = dark) {
                Column(Modifier.padding(Spacing.m)) {
                    DialogPanel { CustomClockBuilderContent(onDismiss = {}, onSave = { _, _, _, _, _ -> }) }
                }
            }
        }
        if (delay) compose.onNodeWithTag("timing_delay").performClick()
    }

    @Test fun customTimeDark() { showCustomTime(true); shot("custom_time_dark") }
    @Test fun customTimeLightDelay() { showCustomTime(false, delay = true); shot("custom_time_light_delay") }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun customTimeSmallLargeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        showCustomTime(true, delay = true)
        shot("custom_time_small_large_font")
    }

    // endregion
    // region Motion: a move slides, and jumps with reduced motion

    private fun captureMidMove(name: String, reduced: Boolean) {
        val start = ChessGame.new()
        val after = start.playSan("e4")!!
        var game by mutableStateOf(start)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AppTheme(darkTheme = true, reducedMotion = reduced) {
                ChessBoard(
                    position = game.position,
                    lastMove = game.history.lastOrNull()?.move,
                    modifier = Modifier.size(320.dp).testTag("board"),
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnUiThread {
            game = after
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(84)
        compose.onNodeWithTag("board").captureRoboImage(filePath = "build/screenshots/phase4/$name.png")
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithTag("square_e4").performClick()
    }

    @Test fun moveSlidesHalfway() = captureMidMove("chess_move_mid_slide", reduced = false)
    @Test fun moveJumpsWithReducedMotion() = captureMidMove("chess_move_reduced_motion", reduced = true)

    // endregion
    // region Contrast: coordinates on every board, and the Ludo "can move" ring

    @Test
    @Config(qualifiers = "w412dp-h1400dp-xxhdpi")
    fun boardThemesAndLudoRing() {
        compose.setContent {
            AppTheme(darkTheme = true) {
                Column(
                    Modifier.testTag("panel").padding(Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    BoardTheme.entries.forEach { board ->
                        Text(board.label, style = AppTheme.type.label, color = AppTheme.colors.muted)
                        ChessBoard(position = ChessGame.new().position, theme = board, modifier = Modifier.size(200.dp))
                    }
                    Text("Ludo tokens that can move", style = AppTheme.type.label, color = AppTheme.colors.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        LudoColor.entries.forEach { LudoTokenView(it, size = 40.dp, movable = true) }
                    }
                }
            }
        }
        compose.onNodeWithTag("panel").captureRoboImage(filePath = "build/screenshots/phase4/board_coordinates_and_ludo_ring.png")
    }

    // endregion
}
