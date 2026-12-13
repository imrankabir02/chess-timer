package com.example

import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChessGameStore
import com.example.data.SettingsStore
import com.example.data.ThemeMode
import com.example.ui.ChessClockScreen
import com.example.ui.ChessGameScreen
import com.example.ui.ContinueGame
import com.example.ui.HomeScreen
import com.example.ui.LudoGameScreen
import com.example.ui.SettingsScreen
import com.example.ui.summary
import com.example.ui.theme.AppTheme
import com.example.viewmodel.ChessGameViewModel
import com.example.viewmodel.ChessTimerViewModel
import com.example.viewmodel.LudoViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private enum class AppScreen { HOME, PLAY, LUDO, CLOCK, SETTINGS }

/** How the chess screen was opened from Home. */
private enum class ChessEntry { NEW, NEARBY, CONTINUE }

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val store = ChessGameStore(this)
    val settingsStore = SettingsStore(this)
    // "Remove animations" in Android's own settings counts as reduced motion too.
    val systemReducedMotion =
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    enableEdgeToEdge()
    setContent {
      val settings by settingsStore.settings.collectAsState()
      val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
      }
      // Status bar icons follow the app's theme, not only the phone's.
      LaunchedEffect(dark) {
        val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
      }

      AppTheme(
          darkTheme = dark,
          boardTheme = settings.boardTheme,
          reducedMotion = settings.reducedMotion || systemReducedMotion,
      ) {
        var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
        // How chess was opened from Home: a new game, two phones, or Continue.
        var chessEntry by rememberSaveable { mutableStateOf(ChessEntry.NEW) }

        BackHandler(enabled = screen != AppScreen.HOME) { screen = AppScreen.HOME }

        when (screen) {
          AppScreen.HOME -> {
            // Read after the chess screen has gone, so a game it just saved is offered.
            var continueGame by remember { mutableStateOf<ContinueGame?>(null) }
            LaunchedEffect(Unit) { continueGame = store.load()?.summary() }
            HomeScreen(
                onPlayChess = {
                  chessEntry = ChessEntry.NEW
                  screen = AppScreen.PLAY
                },
                onPlayNearby = {
                  chessEntry = ChessEntry.NEARBY
                  screen = AppScreen.PLAY
                },
                onOpenClock = { screen = AppScreen.CLOCK },
                onPlayLudo = { screen = AppScreen.LUDO },
                continueGame = continueGame,
                onContinue = {
                  chessEntry = ChessEntry.CONTINUE
                  screen = AppScreen.PLAY
                },
                onOpenSettings = { screen = AppScreen.SETTINGS },
                modifier = Modifier.fillMaxSize()
            )
          }

          AppScreen.PLAY -> {
            val gameViewModel: ChessGameViewModel = viewModel()
            SyncSetting(gameViewModel.state, { it.soundEnabled }, settings.sound, gameViewModel::toggleSound) { on ->
              settingsStore.update { it.copy(sound = on) }
            }
            SyncSetting(gameViewModel.state, { it.vibrationEnabled }, settings.haptics, gameViewModel::toggleVibration) { on ->
              settingsStore.update { it.copy(haptics = on) }
            }
            SyncSetting(gameViewModel.state, { it.boardTilt }, settings.boardPerspective, gameViewModel::toggleBoardTilt) { on ->
              settingsStore.update { it.copy(boardPerspective = on) }
            }
            ChessGameScreen(
                viewModel = gameViewModel,
                modifier = Modifier.fillMaxSize(),
                startWithNearby = chessEntry == ChessEntry.NEARBY,
                openSetup = chessEntry == ChessEntry.NEW,
                resume = chessEntry == ChessEntry.CONTINUE,
                onExit = { screen = AppScreen.HOME }
            )
          }

          AppScreen.LUDO -> {
            val ludoViewModel: LudoViewModel = viewModel()
            SyncSetting(ludoViewModel.state, { it.soundEnabled }, settings.sound, ludoViewModel::toggleSound) { on ->
              settingsStore.update { it.copy(sound = on) }
            }
            SyncSetting(ludoViewModel.state, { it.vibrationEnabled }, settings.haptics, ludoViewModel::toggleVibration) { on ->
              settingsStore.update { it.copy(haptics = on) }
            }
            LudoGameScreen(
                viewModel = ludoViewModel,
                modifier = Modifier.fillMaxSize(),
                onExit = { screen = AppScreen.HOME }
            )
          }

          AppScreen.CLOCK -> {
            val timerViewModel: ChessTimerViewModel = viewModel()
            SyncSetting(timerViewModel.timerState, { it.soundEnabled }, settings.sound, timerViewModel::toggleSound) { on ->
              settingsStore.update { it.copy(sound = on) }
            }
            SyncSetting(timerViewModel.timerState, { it.vibrationEnabled }, settings.haptics, timerViewModel::toggleVibration) { on ->
              settingsStore.update { it.copy(haptics = on) }
            }
            ChessClockScreen(
                viewModel = timerViewModel,
                modifier = Modifier.fillMaxSize(),
                onExit = { screen = AppScreen.HOME }
            )
          }

          AppScreen.SETTINGS -> SettingsScreen(
              store = settingsStore,
              onBack = { screen = AppScreen.HOME },
              modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }
  }
}

/**
 * Keeps one of a screen's own on/off flags in step with the app-wide setting, without touching the
 * screen's logic: on entry the flag is set to the setting, and a change made inside the game (the
 * sound switch, for example) is written back so every game follows it.
 */
@Composable
private fun <S> SyncSetting(
    state: StateFlow<S>,
    read: (S) -> Boolean,
    wanted: Boolean,
    toggle: () -> Unit,
    save: (Boolean) -> Unit,
) {
  LaunchedEffect(state) {
    if (read(state.value) != wanted) toggle()
    state.map(read).distinctUntilChanged().collect { save(it) }
  }
}
