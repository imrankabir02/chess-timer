package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.chess.ChessDifficulty
import com.example.chess.PieceColor
import com.example.chess.Square
import com.example.data.ChessGameStore
import com.example.model.ChessOpponent
import com.example.model.ChessSetup
import com.example.model.ChessSide
import com.example.model.GameTimeControl
import com.example.viewmodel.ChessGameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Continue game": a game on this phone survives leaving the screen and a new view model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContinueChessGameTest {

    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun ChessGameViewModel.tap(from: String, to: String) {
        onSquareTapped(Square.fromName(from))
        onSquareTapped(Square.fromName(to))
    }

    @Test
    fun leavingTheScreenSavesTheGameAndANewViewModelContinuesIt() {
        val first = ChessGameViewModel(app)
        first.newGame(GameTimeControl.DEFAULT)
        first.tap("e2", "e4")
        first.tap("e7", "e5")
        first.tap("g1", "f3")
        first.onScreenHidden()

        val saved = ChessGameStore(app).load()
        assertNotNull(saved)
        assertEquals(listOf("e4", "e5", "Nf3"), saved!!.sanMoves)

        val second = ChessGameViewModel(app)
        assertTrue(second.continueSavedGame())
        val state = second.state.value
        assertEquals(listOf("e4", "e5", "Nf3"), state.game.history.map { it.san })
        assertEquals(PieceColor.BLACK, state.sideToMove)
        assertEquals(GameTimeControl.DEFAULT, state.timeControl)
        assertTrue("a timed game comes back paused", state.isPaused)
        assertTrue("take-back still works after a restore", state.canUndo)
    }

    @Test
    fun aNewGameClearsTheSavedOneAndAnUnstartedGameIsNotSaved() {
        val vm = ChessGameViewModel(app)
        vm.newGame(GameTimeControl.UNLIMITED)
        vm.tap("e2", "e4")
        vm.onScreenHidden()
        assertNotNull(ChessGameStore(app).load())

        vm.newGame(GameTimeControl.UNLIMITED)
        assertNull(ChessGameStore(app).load())
        vm.onScreenHidden()
        assertNull(ChessGameStore(app).load())
        assertFalse(ChessGameViewModel(app).continueSavedGame())
    }

    @Test
    fun theSetupSheetRemembersTheLastChoice() {
        val vm = ChessGameViewModel(app)
        val setup = ChessSetup(opponent = ChessOpponent.COMPUTER, difficulty = ChessDifficulty.entries.last(), side = ChessSide.BLACK)
        vm.newGame(GameTimeControl.UNLIMITED, setup)

        val remembered = ChessGameViewModel(app).rememberedChoice()
        assertEquals(setup, remembered?.first)
        assertEquals(GameTimeControl.UNLIMITED, remembered?.second)
    }
}
