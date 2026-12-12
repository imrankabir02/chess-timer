package com.example.nearby

import com.example.chess.PieceColor
import com.example.model.GameTimeControl
import com.example.model.TimingStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearbyProtocolTest {

    private fun roundTrip(message: NearbyMessage) =
        assertEquals(message, NearbyProtocol.decode(NearbyProtocol.encode(message)))

    @Test
    fun everyMessageSurvivesARoundTrip() {
        roundTrip(NearbyMessage.Hello(NearbyProtocol.VERSION, "Pixel 8"))
        roundTrip(NearbyMessage.Hello(1, "Name | with | bars"))
        roundTrip(
            NearbyMessage.Setup(
                PieceColor.BLACK,
                GameTimeControl("Rapid 10|5", 600_000L, TimingStyle.INCREMENT, incrementSeconds = 5)
            )
        )
        roundTrip(NearbyMessage.Setup(PieceColor.WHITE, GameTimeControl.UNLIMITED))
        roundTrip(NearbyMessage.MovePlayed(12, "e7e8q", 41_250L))
        roundTrip(NearbyMessage.Resign(PieceColor.WHITE))
        roundTrip(NearbyMessage.DrawOffer)
        roundTrip(NearbyMessage.DrawReply(true))
        roundTrip(NearbyMessage.DrawReply(false))
        roundTrip(NearbyMessage.Flag(PieceColor.BLACK))
        roundTrip(NearbyMessage.RematchRequest)
        roundTrip(NearbyMessage.SyncRequest)
        roundTrip(NearbyMessage.Sync(1_000L, 2_000L, listOf("e2e4", "e7e5")))
        roundTrip(NearbyMessage.Sync(1_000L, 2_000L, emptyList()))
        roundTrip(NearbyMessage.Bye)
    }

    @Test
    fun malformedInputIsIgnoredRatherThanCrashing() {
        assertNull(NearbyProtocol.decode(""))
        assertNull(NearbyProtocol.decode("MOVE|x|e2e4|1"))
        assertNull(NearbyProtocol.decode("MOVE|1"))
        assertNull(NearbyProtocol.decode("RESIGN|Q"))
        assertNull(NearbyProtocol.decode("SETUP|W|1|NOT_A_STYLE|0|0|0|x"))
        assertNull(NearbyProtocol.decode("WHATEVER"))
    }
}
