package com.example.nearby

import com.example.chess.PieceColor
import com.example.model.GameTimeControl
import com.example.model.TimingStyle

/**
 * Everything two phones say to each other during a nearby game. Messages are short lines of text
 * with fields separated by `|`, so they are easy to read in a log and cheap to send over Bluetooth.
 *
 * Who owns what:
 * - The host deals the colours and the time control, and starts every game ([Setup]).
 * - Each phone is the only authority on its own player's clock. A move carries the mover's time
 *   left after any increment, and the other phone simply adopts that number, so the two clocks
 *   never drift apart by more than one move's worth of radio delay.
 * - Only the owner of a clock may call a flag fall ([Flag]); the other phone shows the opponent's
 *   clock counting down as an estimate and waits.
 * - Every move carries its half-move number ([MovePlayed.ply]). A phone that finds itself behind
 *   asks for a [Sync] and rebuilds the game from the full move list.
 */
sealed interface NearbyMessage {
    data class Hello(val version: Int, val name: String) : NearbyMessage
    data class Setup(val guestColor: PieceColor, val timeControl: GameTimeControl) : NearbyMessage
    data class MovePlayed(val ply: Int, val uci: String, val moverTimeMs: Long) : NearbyMessage
    data class Resign(val color: PieceColor) : NearbyMessage
    data object DrawOffer : NearbyMessage
    data class DrawReply(val accepted: Boolean) : NearbyMessage
    data class Flag(val color: PieceColor) : NearbyMessage
    data object RematchRequest : NearbyMessage
    data object SyncRequest : NearbyMessage
    data class Sync(val whiteMs: Long, val blackMs: Long, val moves: List<String>) : NearbyMessage
    data object Bye : NearbyMessage
}

object NearbyProtocol {
    /** Bumped whenever the message format changes, so two different app versions refuse politely. */
    const val VERSION = 1

    private const val SEP = "|"

    fun encode(message: NearbyMessage): String = when (message) {
        is NearbyMessage.Hello -> join("HELLO", message.version, message.name)
        is NearbyMessage.Setup -> with(message.timeControl) {
            join(
                "SETUP",
                color(message.guestColor),
                initialTimeMs,
                timingStyle.name,
                incrementSeconds,
                delaySeconds,
                if (isUnlimited) 1 else 0,
                label
            )
        }
        is NearbyMessage.MovePlayed -> join("MOVE", message.ply, message.uci, message.moverTimeMs)
        is NearbyMessage.Resign -> join("RESIGN", color(message.color))
        NearbyMessage.DrawOffer -> "DRAW_OFFER"
        is NearbyMessage.DrawReply -> join("DRAW_REPLY", if (message.accepted) 1 else 0)
        is NearbyMessage.Flag -> join("FLAG", color(message.color))
        NearbyMessage.RematchRequest -> "REMATCH"
        NearbyMessage.SyncRequest -> "SYNC_REQUEST"
        is NearbyMessage.Sync -> join("SYNC", message.whiteMs, message.blackMs, message.moves.joinToString(","))
        NearbyMessage.Bye -> "BYE"
    }

    /** Reads one message, or returns null for anything malformed rather than throwing. */
    fun decode(text: String): NearbyMessage? {
        return try {
        val parts = text.split(SEP)
        when (parts[0]) {
            // The name is the last field and may itself contain the separator.
            "HELLO" -> NearbyMessage.Hello(parts[1].toInt(), parts.drop(2).joinToString(SEP))
            "SETUP" -> NearbyMessage.Setup(
                guestColor = parseColor(parts[1]) ?: return null,
                timeControl = GameTimeControl(
                    label = parts.drop(7).joinToString(SEP),
                    initialTimeMs = parts[2].toLong(),
                    timingStyle = TimingStyle.valueOf(parts[3]),
                    incrementSeconds = parts[4].toInt(),
                    delaySeconds = parts[5].toInt(),
                    isUnlimited = parts[6] == "1"
                )
            )
            "MOVE" -> NearbyMessage.MovePlayed(parts[1].toInt(), parts[2], parts[3].toLong())
            "RESIGN" -> NearbyMessage.Resign(parseColor(parts[1]) ?: return null)
            "DRAW_OFFER" -> NearbyMessage.DrawOffer
            "DRAW_REPLY" -> NearbyMessage.DrawReply(parts[1] == "1")
            "FLAG" -> NearbyMessage.Flag(parseColor(parts[1]) ?: return null)
            "REMATCH" -> NearbyMessage.RematchRequest
            "SYNC_REQUEST" -> NearbyMessage.SyncRequest
            "SYNC" -> NearbyMessage.Sync(
                whiteMs = parts[1].toLong(),
                blackMs = parts[2].toLong(),
                moves = parts.getOrNull(3)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
            )
            "BYE" -> NearbyMessage.Bye
            else -> null
        }
    } catch (e: RuntimeException) {
        // Index, number-format and enum errors all mean the same thing: not a message we can use.
        null
    }
    }

    private fun join(vararg fields: Any): String = fields.joinToString(SEP)

    private fun color(color: PieceColor): String = if (color == PieceColor.WHITE) "W" else "B"

    private fun parseColor(text: String): PieceColor? = when (text) {
        "W" -> PieceColor.WHITE
        "B" -> PieceColor.BLACK
        else -> null
    }
}
