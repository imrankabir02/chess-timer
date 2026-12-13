package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ChessClockScreen
import com.example.ui.ChessGameScreen
import com.example.ui.ContinueGame
import com.example.ui.HomeScreen
import com.example.ui.summary
import com.example.data.ChessGameStore
import com.example.ui.LudoGameScreen
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ChessGameViewModel
import com.example.viewmodel.ChessTimerViewModel
import com.example.viewmodel.LudoViewModel

private enum class AppScreen { HOME, PLAY, LUDO, CLOCK }

/** How the chess screen was opened from Home. */
private enum class ChessEntry { NEW, NEARBY, CONTINUE }

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val store = ChessGameStore(this)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
        // How chess was opened from Home: a new game, two phones, or Continue.
        var chessEntry by rememberSaveable { mutableStateOf(ChessEntry.NEW) }

        BackHandler(enabled = screen != AppScreen.HOME) { screen = AppScreen.HOME }

        when (screen) {
          // Home is on the new Calm tabletop theme; the other screens move over one at a time.
          AppScreen.HOME -> AppTheme(darkTheme = isSystemInDarkTheme()) {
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
                modifier = Modifier.fillMaxSize()
            )
          }

          AppScreen.PLAY -> {
            val gameViewModel: ChessGameViewModel = viewModel()
            AppTheme(darkTheme = isSystemInDarkTheme()) {
              ChessGameScreen(
                  viewModel = gameViewModel,
                  modifier = Modifier.fillMaxSize(),
                  startWithNearby = chessEntry == ChessEntry.NEARBY,
                  openSetup = chessEntry == ChessEntry.NEW,
                  resume = chessEntry == ChessEntry.CONTINUE,
                  onExit = { screen = AppScreen.HOME }
              )
            }
          }

          AppScreen.LUDO -> {
            val ludoViewModel: LudoViewModel = viewModel()
            AppTheme(darkTheme = isSystemInDarkTheme()) {
                LudoGameScreen(
                    viewModel = ludoViewModel,
                    modifier = Modifier.fillMaxSize(),
                    onExit = { screen = AppScreen.HOME }
                )
            }
          }

          AppScreen.CLOCK -> {
            val timerViewModel: ChessTimerViewModel = viewModel()
            AppTheme(darkTheme = isSystemInDarkTheme()) {
                ChessClockScreen(
                    viewModel = timerViewModel,
                    modifier = Modifier.fillMaxSize(),
                    onExit = { screen = AppScreen.HOME }
                )
            }
          }
        }
      }
    }
  }
}
