package com.example.data

import android.content.Context
import com.example.chess.ChessDifficulty
import com.example.chess.ChessGame
import com.example.chess.PieceColor
import com.example.model.ChessOpponent
import com.example.model.ChessSetup
import com.example.model.ChessSide
import com.example.model.GameTimeControl
import com.example.model.TimingStyle
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * A chess game on this phone, stopped part-way, in a form that survives the app closing. The moves
 * are kept as SAN and replayed through the rules engine on restore, so nothing about the rules is
 * stored here.
 */
data class SavedChessGame(
    val setup: ChessSetup,
    val timeControl: GameTimeControl,
    val sanMoves: List<String>,
    val whiteTimeMs: Long,
    val blackTimeMs: Long,
    /** Clock readings after each half-move, so take-backs still rewind time after a restore. */
    val clockHistory: List<Pair<Long, Long>>,
    val boardFlipped: Boolean,
    val autoFlip: Boolean,
) {
    /** Replays the moves; null if any of them no longer applies. */
    fun replay(): ChessGame? = sanMoves.fold(ChessGame.new() as ChessGame?) { game, san -> game?.playSan(san) }

    val sideToMove: PieceColor get() = if (sanMoves.size % 2 == 0) PieceColor.WHITE else PieceColor.BLACK
}

/**
 * Keeps the game to continue in a small JSON file in app storage (not Room, so the database and its
 * migrations stay untouched), and the last setup choices in SharedPreferences. Nearby games are
 * never saved: they cannot be resumed without the other phone.
 */
class ChessGameStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): SavedChessGame? = try {
        if (file.exists()) decode(JSONObject(file.readText())) else null
    } catch (e: Exception) {
        // A damaged file just means there is nothing to continue.
        null
    }

    fun save(game: SavedChessGame) {
        try {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(encode(game).toString())
            tmp.renameTo(file)
        } catch (e: Exception) {
            // Saving is a convenience; a failure must never interrupt play.
        }
    }

    fun clear() {
        file.delete()
    }

    /** The opponent, level, side and clock picked last time, for the setup sheet. */
    fun lastChoice(): Pair<ChessSetup, GameTimeControl>? = try {
        prefs.getString(KEY_LAST, null)?.let { raw ->
            val json = JSONObject(raw)
            decodeSetup(json.getJSONObject("setup")) to decodeTime(json.getJSONObject("time"))
        }
    } catch (e: Exception) {
        null
    }

    fun rememberChoice(setup: ChessSetup, timeControl: GameTimeControl) {
        val json = JSONObject().put("setup", encodeSetup(setup)).put("time", encodeTime(timeControl))
        prefs.edit().putString(KEY_LAST, json.toString()).apply()
    }

    private fun encode(game: SavedChessGame) = JSONObject()
        .put("version", 1)
        .put("setup", encodeSetup(game.setup))
        .put("time", encodeTime(game.timeControl))
        .put("moves", JSONArray(game.sanMoves))
        .put("white", game.whiteTimeMs)
        .put("black", game.blackTimeMs)
        .put("clocks", JSONArray(game.clockHistory.map { JSONArray(listOf(it.first, it.second)) }))
        .put("flipped", game.boardFlipped)
        .put("autoFlip", game.autoFlip)

    private fun decode(json: JSONObject): SavedChessGame {
        val moves = json.getJSONArray("moves")
        val clocks = json.getJSONArray("clocks")
        return SavedChessGame(
            setup = decodeSetup(json.getJSONObject("setup")),
            timeControl = decodeTime(json.getJSONObject("time")),
            sanMoves = List(moves.length()) { moves.getString(it) },
            whiteTimeMs = json.getLong("white"),
            blackTimeMs = json.getLong("black"),
            clockHistory = List(clocks.length()) {
                val pair = clocks.getJSONArray(it)
                pair.getLong(0) to pair.getLong(1)
            },
            boardFlipped = json.optBoolean("flipped"),
            autoFlip = json.optBoolean("autoFlip"),
        )
    }

    private fun encodeSetup(setup: ChessSetup) = JSONObject()
        .put("opponent", setup.opponent.name)
        .put("difficulty", setup.difficulty.name)
        .put("side", setup.side.name)
        .put("human", setup.humanColor.name)

    private fun decodeSetup(json: JSONObject) = ChessSetup(
        opponent = ChessOpponent.valueOf(json.getString("opponent")),
        difficulty = ChessDifficulty.valueOf(json.getString("difficulty")),
        side = ChessSide.valueOf(json.getString("side")),
        humanColor = PieceColor.valueOf(json.getString("human")),
    )

    private fun encodeTime(time: GameTimeControl) = JSONObject()
        .put("label", time.label)
        .put("initial", time.initialTimeMs)
        .put("style", time.timingStyle.name)
        .put("increment", time.incrementSeconds)
        .put("delay", time.delaySeconds)
        .put("unlimited", time.isUnlimited)

    private fun decodeTime(json: JSONObject) = GameTimeControl(
        label = json.getString("label"),
        initialTimeMs = json.getLong("initial"),
        timingStyle = TimingStyle.valueOf(json.getString("style")),
        incrementSeconds = json.getInt("increment"),
        delaySeconds = json.getInt("delay"),
        isUnlimited = json.getBoolean("unlimited"),
    )

    companion object {
        private const val FILE_NAME = "continue_chess.json"
        private const val PREFS = "chess_game"
        private const val KEY_LAST = "last_choice"
    }
}
