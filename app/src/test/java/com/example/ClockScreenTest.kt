package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.TimePreset
import com.example.model.ChessTimerState
import com.example.model.GameStatus
import com.example.model.Player
import com.example.model.TimingStyle
import com.example.ui.ChessClockContent
import com.example.ui.ClockActions
import com.example.ui.ClockPresetsContent
import com.example.ui.ClockSettingsContent
import com.example.ui.EndClockGameContent
import com.example.ui.components.DialogPanel
import com.example.ui.components.SheetBody
import com.example.ui.components.digitSize
import com.example.ui.padDetail
import com.example.ui.presetSummary
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing
import com.example.ui.timeControlLabel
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

/** The redesigned physical-board clock, its presets sheet, its settings sheet and its reset dialog. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ClockScreenTest {

    @get:Rule val compose = createComposeRule()

    private val ready = ChessTimerState(
        playerATimeMs = 180_000, playerBTimeMs = 180_000, initialTimeMs = 180_000,
        gameStatus = GameStatus.READY, timingStyle = TimingStyle.INCREMENT, incrementSeconds = 2,
    )

    private val running = ready.copy(
        playerATimeMs = 151_000, playerBTimeMs = 137_400, gameStatus = GameStatus.RUNNING,
        activePlayer = Player.PLAYER_B, playerAMoveCount = 11, playerBMoveCount = 11,
    )

    private val lowTime = running.copy(playerATimeMs = 42_000, playerBTimeMs = 7_400, playerAMoveCount = 38, playerBMoveCount = 37)

    private val flagFall = running.copy(
        playerATimeMs = 0, playerBTimeMs = 23_000, gameStatus = GameStatus.FLAG_FALL,
        activePlayer = Player.PLAYER_A, winner = Player.PLAYER_B, playerAMoveCount = 41, playerBMoveCount = 41,
    )

    private val presets = listOf(
        TimePreset(1, "Bullet 1+0", 60_000, isCustom = false),
        TimePreset(2, "Bullet 2+1", 120_000, 1, "INCREMENT", isCustom = false),
        TimePreset(3, "Blitz 3+0", 180_000, isCustom = false),
        TimePreset(4, "Blitz 3+2", 180_000, 2, "INCREMENT", isCustom = false),
        TimePreset(5, "Blitz 5+3", 300_000, 3, "INCREMENT", isCustom = false),
        TimePreset(6, "Rapid 10+0", 600_000, isCustom = false),
        TimePreset(7, "Rapid 15+10", 900_000, 10, "INCREMENT", isCustom = false),
        TimePreset(8, "Club night", 1_500_000, 0, "DELAY", 5),
    )

    private fun show(state: ChessTimerState, dark: Boolean = true, actions: ClockActions = ClockActions()) {
        compose.setContent { AppTheme(darkTheme = dark) { ChessClockContent(state, actions = actions) } }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage(filePath = "build/screenshots/phase3/$name.png")

    @Test
    fun padsAndBarReachTheirHandlers() {
        val calls = mutableListOf<String>()
        show(running, actions = ClockActions(
            onExit = { calls += "exit" },
            onTap = { calls += "tap $it" },
            onPause = { calls += "pause" },
            onReset = { calls += "reset" },
            onOpenPresets = { calls += "presets" },
            onOpenSettings = { calls += "settings" },
        ))
        listOf("player_a_box", "player_b_box", "play_pause_button", "reset_clock_button",
            "history_presets_button", "settings_clock_button", "exit_clock_button")
            .forEach { compose.onNodeWithTag(it).performClick() }
        assertEquals(
            listOf("tap PLAYER_A", "tap PLAYER_B", "pause", "reset", "presets", "settings", "exit"),
            calls,
        )
    }

    @Test
    fun mainButtonFollowsTheGame() {
        val calls = mutableListOf<String>()
        val actions = ClockActions(onResume = { calls += "resume" }, onNewGame = { calls += "new" })
        var state by mutableStateOf(ready)
        compose.setContent { AppTheme(darkTheme = true) { ChessClockContent(state, actions = actions) } }

        compose.onNodeWithTag("play_pause_button").assertIsNotEnabled()
        state = running.copy(gameStatus = GameStatus.PAUSED)
        compose.onNodeWithTag("play_pause_button").assertIsEnabled().performClick()
        state = flagFall
        compose.onNodeWithTag("play_pause_button").performClick()
        // After a flag falls the pads stop taking taps.
        compose.onNodeWithTag("player_a_box").assertIsNotEnabled()
        assertEquals(listOf("resume", "new"), calls)
    }

    @Test
    fun labelsSayWhatIsGoingOn() {
        assertEquals("3+2", timeControlLabel(ready))
        assertEquals("5 d3", timeControlLabel(ready.copy(initialTimeMs = 300_000, timingStyle = TimingStyle.DELAY, delaySeconds = 3)))
        assertEquals("1:30+0", timeControlLabel(ready.copy(initialTimeMs = 90_000, timingStyle = TimingStyle.NONE)))
        assertEquals("Tap here to start the other clock", padDetail(ready, Player.PLAYER_A))
        assertEquals("Moves 11 · +2s", padDetail(running, Player.PLAYER_B))
        assertEquals("Paused · moves 11", padDetail(running.copy(gameStatus = GameStatus.PAUSED), Player.PLAYER_A))
        assertEquals("Wins on time", padDetail(flagFall, Player.PLAYER_B))
        assertEquals(
            "Moves 11 · delay 1.5s",
            padDetail(running.copy(timingStyle = TimingStyle.DELAY, delaySeconds = 3, delayBufferMs = 1_500), Player.PLAYER_B),
        )
        assertEquals("25 min · 5s delay per move", presetSummary(presets.last()))
    }

    @Test
    fun digitsShrinkOnlyWhenTheyWouldNotFit() {
        assertEquals(88f, digitSize(360.dp, 5).value, 0.01f)
        assertTrue(digitSize(272.dp, 7).value < 64f)
    }

    @Test
    fun presetsSheetSelectsDeletesAndOpensCustom() {
        val calls = mutableListOf<String>()
        compose.setContent {
            AppTheme(darkTheme = true) {
                Column {
                    ClockPresetsContent(
                        presets, activePresetId = 4,
                        onSelect = { calls += "select $it" },
                        onDelete = { calls += "delete $it" },
                        onCustom = { calls += "custom" },
                    )
                }
            }
        }
        compose.onNodeWithTag("preset_6").performClick()
        compose.onNodeWithTag("preset_8").performClick()
        compose.onNodeWithTag("delete_preset_8").performClick()
        compose.onNodeWithTag("custom_time_button").performClick()
        assertEquals(listOf("select 6", "select 8", "delete 8", "custom"), calls)
    }

    @Test
    fun settingsSwitchesKeepTheirOldTags() {
        val calls = mutableListOf<String>()
        compose.setContent {
            AppTheme(darkTheme = true) {
                Column {
                    ClockSettingsContent(true, false, { calls += "sound" }, { calls += "vibration" })
                    EndClockGameContent({ calls += "confirm" }, {})
                }
            }
        }
        compose.onNodeWithTag("sound_toggle_button").performClick()
        compose.onNodeWithTag("vibration_toggle_button").performClick()
        compose.onNodeWithTag("confirm_reset_button").performClick()
        assertEquals(listOf("sound", "vibration", "confirm"), calls)
    }

    @Test fun readyDark() { show(ready); shot("clock_ready_dark") }
    @Test fun runningDark() { show(running); shot("clock_running_dark") }
    @Test fun runningLight() { show(running, dark = false); shot("clock_running_light") }
    @Test fun lowTimeDark() { show(lowTime); shot("clock_low_time_dark") }
    @Test fun flagFallDark() { show(flagFall); shot("clock_flag_fall_dark") }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun smallPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        show(running.copy(initialTimeMs = 5_400_000, playerATimeMs = 4_980_000, playerBTimeMs = 5_012_000, incrementSeconds = 30))
        shot("clock_small_large_font")
    }

    // The sheets and the dialog, laid out flat so they can be captured without a window.

    private fun capturePanels(name: String, dark: Boolean) {
        compose.setContent {
            AppTheme(darkTheme = dark) {
                Column(
                    Modifier.testTag("panels").padding(Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) { Panels() }
            }
        }
        compose.onNodeWithTag("panels").captureRoboImage(filePath = "build/screenshots/phase3/$name.png")
    }

    @Composable
    private fun Panels() {
        Caption("Presets sheet")
        Sheet("Time control") { ClockPresetsContent(presets, 4, {}, {}, {}) }
        Caption("Clock settings sheet")
        Sheet("Clock settings") { ClockSettingsContent(true, false, {}, {}) }
        Caption("Reset during a game")
        DialogPanel { EndClockGameContent({}, {}) }
    }

    @Composable
    private fun Caption(text: String) = Text(text, style = AppTheme.type.caption, color = AppTheme.colors.muted)

    @Composable
    private fun Sheet(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
        Surface(color = AppTheme.colors.surface, shape = AppShapes.sheet, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(top = Spacing.l)) { SheetBody(title, content = content) }
        }
    }

    @Config(qualifiers = "w412dp-h2400dp-xxhdpi")
    @Test fun panelsDark() = capturePanels("clock_panels_dark", true)

    @Config(qualifiers = "w412dp-h2400dp-xxhdpi")
    @Test fun panelsLight() = capturePanels("clock_panels_light", false)
}
