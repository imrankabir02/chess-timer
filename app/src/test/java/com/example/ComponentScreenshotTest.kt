package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.ui.components.ClockGallery
import com.example.ui.components.ControlsGallery
import com.example.ui.components.HomeGallery
import com.example.ui.components.LudoGallery
import com.example.ui.components.PiecesGallery
import com.example.ui.components.PlayerGallery
import com.example.ui.components.ThemeGallery
import com.example.ui.theme.AppTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captures every component gallery in the dark and light themes, plus a small phone with a large
 * font. Run with -Proborazzi.test.record=true (CI does) to write the PNGs to build/screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h1600dp-xxhdpi")
class ComponentScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private fun capture(name: String, dark: Boolean, gallery: @Composable () -> Unit) {
        compose.setContent {
            AppTheme(darkTheme = dark) { Box(Modifier.testTag("gallery")) { gallery() } }
        }
        compose.onNodeWithTag("gallery")
            .captureRoboImage(filePath = "build/screenshots/phase2/${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun themeDark() = capture("theme", true) { ThemeGallery() }
    @Test fun themeLight() = capture("theme", false) { ThemeGallery() }
    @Test fun controlsDark() = capture("controls", true) { ControlsGallery() }
    @Test fun controlsLight() = capture("controls", false) { ControlsGallery() }
    @Test fun piecesDark() = capture("pieces", true) { PiecesGallery() }
    @Test fun piecesLight() = capture("pieces", false) { PiecesGallery() }
    @Test fun playersDark() = capture("players", true) { PlayerGallery() }
    @Test fun playersLight() = capture("players", false) { PlayerGallery() }
    @Test fun homeDark() = capture("home", true) { HomeGallery() }
    @Test fun homeLight() = capture("home", false) { HomeGallery() }
    @Test fun ludoDark() = capture("ludo", true) { LudoGallery() }
    @Test fun ludoLight() = capture("ludo", false) { LudoGallery() }
    @Test fun clockDark() = capture("clock", true) { ClockGallery() }
    @Test fun clockLight() = capture("clock", false) { ClockGallery() }

    @Test
    @Config(qualifiers = "w320dp-h1600dp-xhdpi")
    fun smallPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        capture("small_phone_large_font_players", true) { PlayerGallery() }
    }

    @Test
    @Config(qualifiers = "w320dp-h1800dp-xhdpi")
    fun smallPhoneLargeFontHome() {
        RuntimeEnvironment.setFontScale(1.3f)
        capture("small_phone_large_font_home", true) { HomeGallery() }
    }
}
