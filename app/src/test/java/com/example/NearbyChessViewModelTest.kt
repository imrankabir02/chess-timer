package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.chess.GameEndReason
import com.example.chess.PieceColor
import com.example.chess.Square
import com.example.model.ChessSide
import com.example.model.GameTimeControl
import com.example.model.NearbyPhase
import com.example.nearby.LinkEvent
import com.example.nearby.NearbyLink
import com.example.nearby.NearbyMessage
import com.example.nearby.NearbyProtocol
import com.example.viewmodel.ChessGameViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A radio that records what it was asked to send; events are fed straight to the view model. */
private class FakeLink : NearbyLink {
    val sent = mutableListOf<NearbyMessage>()
    override val events: Flow<LinkEvent> = emptyFlow()
    override fun startHosting(localName: String) = Unit
    override fun startDiscovering(localName: String) = Unit
    override fun connect(endpointId: String) = Unit
    override fun send(text: String) {
        sent += NearbyProtocol.decode(text)!!
    }
    override fun stop() = Unit
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NearbyChessViewModelTest {

    private lateinit var viewModel: ChessGameViewModel
    private lateinit var link: FakeLink

    @Before
    fun setUp() {
        viewModel = ChessGameViewModel(ApplicationProvider.getApplicationContext<Application>())
        link = FakeLink()
        viewModel.linkFactory = { link }
    }

    private fun receive(message: NearbyMessage) =
        viewModel.onLinkEvent(LinkEvent.Received(NearbyProtocol.encode(message)))

    private fun hostAsWhite(control: GameTimeControl = GameTimeControl.DEFAULT) {
        viewModel.hostNearby(control, ChessSide.WHITE)
        viewModel.onLinkEvent(LinkEvent.Connected("peer", "Other phone"))
    }

    @Test
    fun theHostStartsTheGameAndDealsTheGuestTheOtherColour() {
        hostAsWhite()
        val state = viewModel.state.value
        assertTrue(state.isNearbyGame)
        assertEquals(NearbyPhase.CONNECTED, state.nearby?.phase)
        assertEquals(PieceColor.WHITE, state.nearby?.localColor)
        assertTrue(link.sent.any { it is NearbyMessage.Setup && it.guestColor == PieceColor.BLACK })
    }

    @Test
    fun aLocalMoveIsSentAndTheBoardThenWaitsForTheOtherPhone() {
        hostAsWhite()
        viewModel.onSquareTapped(Square.fromName("e2"))
        viewModel.onSquareTapped(Square.fromName("e4"))

        val move = link.sent.filterIsInstance<NearbyMessage.MovePlayed>().single()
        assertEquals(1, move.ply)
        assertEquals("e2e4", move.uci)
        assertTrue(viewModel.state.value.isRemoteTurn)
        assertFalse(viewModel.state.value.boardEnabled)

        // Black's pieces cannot be moved from White's phone.
        viewModel.onSquareTapped(Square.fromName("e7"))
        assertEquals(Square.NONE, viewModel.state.value.selectedSquare)
    }

    @Test
    fun aRemoteMoveIsPlayedAndItsClockReadingIsAdopted() {
        hostAsWhite()
        viewModel.onSquareTapped(Square.fromName("e2"))
        viewModel.onSquareTapped(Square.fromName("e4"))
        receive(NearbyMessage.MovePlayed(2, "e7e5", 297_500L))

        val state = viewModel.state.value
        assertEquals(2, state.game.moveCount)
        assertEquals(297_500L, state.blackTimeMs)
        assertTrue(state.boardEnabled)
    }

    @Test
    fun aMoveThatSkipsAheadAsksForTheWholeGame() {
        hostAsWhite()
        receive(NearbyMessage.MovePlayed(5, "e7e5", 1_000L))
        assertEquals(0, viewModel.state.value.game.moveCount)
        assertTrue(link.sent.contains(NearbyMessage.SyncRequest))
    }

    @Test
    fun resigningOnlyEverResignsYourOwnSide() {
        hostAsWhite()
        viewModel.resignForLocalPlayer()
        val result = viewModel.state.value.game.result
        assertEquals(PieceColor.BLACK, result?.winner)
        assertEquals(GameEndReason.RESIGNATION, result?.reason)
        assertTrue(link.sent.contains(NearbyMessage.Resign(PieceColor.WHITE)))
    }

    @Test
    fun aDrawOfferWaitsForAnAnswer() {
        hostAsWhite()
        receive(NearbyMessage.DrawOffer)
        assertTrue(viewModel.state.value.incomingDrawOffer)
        viewModel.acceptDraw()
        assertTrue(viewModel.state.value.isOver)
        assertTrue(link.sent.contains(NearbyMessage.DrawReply(true)))
    }

    @Test
    fun theClockCannotBePausedFromOnePhone() {
        hostAsWhite()
        viewModel.onSquareTapped(Square.fromName("e2"))
        viewModel.onSquareTapped(Square.fromName("e4"))
        viewModel.pauseClock()
        assertTrue(viewModel.state.value.clockRunning)
        viewModel.leaveNearby()
    }

    @Test
    fun aRematchSwapsColoursOnceBothPhonesAgree() {
        hostAsWhite()
        viewModel.resignForLocalPlayer()
        receive(NearbyMessage.RematchRequest)
        viewModel.requestRematch()

        val state = viewModel.state.value
        assertFalse(state.isOver)
        assertEquals(PieceColor.BLACK, state.nearby?.localColor)
        assertTrue(link.sent.any { it is NearbyMessage.Setup && it.guestColor == PieceColor.WHITE })
    }

    @Test
    fun losingTheConnectionFreezesTheGame() {
        hostAsWhite()
        viewModel.onLinkEvent(LinkEvent.Disconnected("peer"))
        val state = viewModel.state.value
        assertEquals(NearbyPhase.DISCONNECTED, state.nearby?.phase)
        assertFalse(state.boardEnabled)
    }
}
