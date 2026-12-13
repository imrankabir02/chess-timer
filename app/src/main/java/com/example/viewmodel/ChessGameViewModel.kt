package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.ChessBot
import com.example.chess.ChessGame
import com.example.chess.Move
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.data.AppDatabase
import com.example.data.ChessGameStore
import com.example.data.SavedChessGame
import com.example.data.TimePreset
import com.example.data.TimePresetRepository
import com.example.model.ChessGameUiState
import com.example.model.ChessSetup
import com.example.model.ChessSide
import com.example.model.GameTimeControl
import com.example.model.NearbyPeer
import com.example.model.NearbyPhase
import com.example.model.NearbyRole
import com.example.model.NearbySession
import com.example.model.PendingPromotion
import com.example.model.TimingStyle
import com.example.nearby.GoogleNearbyLink
import com.example.nearby.LinkEvent
import com.example.nearby.NearbyLink
import com.example.nearby.NearbyMessage
import com.example.nearby.NearbyProtocol
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

/**
 * Drives a real game of chess played on the device, against another player or against the computer,
 * with the same time controls the physical clock mode offers. The rules and the engine live in
 * [com.example.chess]; this class owns the clock, the selection state, the pacing of the computer
 * opponent and the feedback effects.
 */
class ChessGameViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application, viewModelScope)
    private val repository = TimePresetRepository(db.timePresetDao())

    /** Where a game on this phone is kept for "Continue game", and the last setup choices. */
    private val store = ChessGameStore(application)

    /** The stored presets, offered as time controls when starting a new game. */
    val timeControls: StateFlow<List<GameTimeControl>> = repository.allPresets
        .map { presets -> listOf(GameTimeControl.UNLIMITED) + presets.map { it.toTimeControl() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = listOf(GameTimeControl.UNLIMITED)
        )

    private val _state = MutableStateFlow(ChessGameUiState())
    val state: StateFlow<ChessGameUiState> = _state.asStateFlow()

    /** Clock readings after each half-move, so undo can rewind time as well as the board. */
    private val clockHistory = mutableListOf(
        GameTimeControl.DEFAULT.initialTimeMs to GameTimeControl.DEFAULT.initialTimeMs
    )

    private var timerJob: Job? = null

    /** The opponent's engine, rebuilt whenever a game starts so a level change takes effect. */
    private var bot: ChessBot? = null
    private var botJob: Job? = null

    /** Test hooks: a fixed seed makes the opponent reproducible, and the search can run inline. */
    private var botRandom: Random = Random.Default
    internal var botSearchContext: CoroutineContext = Dispatchers.Default

    /** The connection to the other phone in a nearby game, if any. */
    private var link: NearbyLink? = null
    private var linkJob: Job? = null

    /** What the host will start the nearby game with once the other phone connects. */
    private var hostTimeControl: GameTimeControl = GameTimeControl.DEFAULT
    private var hostSide: ChessSide = ChessSide.RANDOM

    /** Test hook: swaps the radio layer for a fake. */
    internal var linkFactory: () -> NearbyLink = { GoogleNearbyLink(getApplication()) }

    /** The name the other phone sees for this one. */
    internal var localDeviceName: String = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android phone"

    private val toneGenerator = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    } catch (e: Exception) {
        null
    }

    private val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        application.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    // region Game lifecycle

    fun newGame(
        timeControl: GameTimeControl = _state.value.timeControl,
        setup: ChessSetup = _state.value.setup
    ) {
        // A new game against a nearby phone has to be agreed by both phones.
        if (_state.value.nearby != null) {
            requestRematch()
            return
        }
        store.rememberChoice(setup, timeControl)
        store.clear()
        startGame(timeControl, setup, nearby = null)
    }

    /** The opponent, level, side and clock chosen for the last game, so the setup sheet opens on them. */
    fun rememberedChoice(): Pair<ChessSetup, GameTimeControl>? = store.lastChoice()

    /**
     * Keeps a game on this phone so it can be continued after leaving or closing the app. A game
     * that is over, not yet started, or played across two phones is not kept.
     */
    fun saveForLater() {
        val current = _state.value
        if (current.nearby != null) return
        if (current.isOver || current.game.moveCount == 0) {
            store.clear()
            return
        }
        store.save(
            SavedChessGame(
                setup = current.setup,
                timeControl = current.timeControl,
                sanMoves = current.game.history.map { it.san },
                whiteTimeMs = current.whiteTimeMs,
                blackTimeMs = current.blackTimeMs,
                clockHistory = clockHistory.toList(),
                boardFlipped = current.boardFlipped,
                autoFlip = current.autoFlip,
            )
        )
    }

    /**
     * Picks up the saved game. If this screen still holds an unfinished game on this phone, that is
     * the same game and it is kept as it is. Returns false when there is nothing to continue.
     */
    fun continueSavedGame(): Boolean {
        val current = _state.value
        if (current.nearby == null && !current.isOver && current.game.moveCount > 0) return true
        val saved = store.load() ?: return false
        val game = saved.replay()
        if (game == null) {
            store.clear()
            return false
        }
        stopClock()
        botJob?.cancel()
        bot = if (saved.setup.vsComputer) ChessBot(saved.setup.difficulty, botRandom) else null
        clockHistory.clear()
        clockHistory.addAll(saved.clockHistory.ifEmpty { listOf(saved.whiteTimeMs to saved.blackTimeMs) })
        _state.update { now ->
            ChessGameUiState(
                game = game,
                setup = saved.setup,
                timeControl = saved.timeControl,
                whiteTimeMs = saved.whiteTimeMs,
                blackTimeMs = saved.blackTimeMs,
                delayBufferMs = initialDelayFor(saved.timeControl),
                clockRunning = false,
                // A timed game comes back paused, so nobody's clock runs before they are ready.
                clockStarted = game.moveCount > 0,
                boardFlipped = saved.boardFlipped,
                autoFlip = saved.autoFlip,
                soundEnabled = now.soundEnabled,
                vibrationEnabled = now.vibrationEnabled,
                setupSeen = true,
                boardTilt = now.boardTilt
            )
        }
        if (!_state.value.isPaused) startComputerTurnIfNeeded()
        return true
    }

    private fun startGame(
        timeControl: GameTimeControl,
        setup: ChessSetup,
        nearby: NearbySession?
    ) {
        stopClock()
        botJob?.cancel()
        val startTime = if (timeControl.isUnlimited) 0L else timeControl.initialTimeMs
        // A RANDOM side is settled here, once, so it does not flip about mid-game.
        val dealt = setup.dealt(botRandom)
        bot = if (dealt.vsComputer) ChessBot(dealt.difficulty, botRandom) else null
        clockHistory.clear()
        clockHistory.add(startTime to startTime)
        _state.update { current ->
            ChessGameUiState(
                game = ChessGame.new(),
                setup = dealt,
                timeControl = timeControl,
                whiteTimeMs = startTime,
                blackTimeMs = startTime,
                delayBufferMs = initialDelayFor(timeControl),
                clockRunning = false,
                clockStarted = false,
                // Playing Black against the computer, or on your own phone, means sitting behind
                // the black pieces.
                boardFlipped = if (nearby != null) {
                    nearby.localColor == PieceColor.BLACK
                } else {
                    dealt.vsComputer && dealt.humanColor == PieceColor.BLACK
                },
                // Passing the device back and forth makes no sense with only one player at it.
                autoFlip = current.autoFlip && !dealt.vsComputer && nearby == null,
                soundEnabled = current.soundEnabled,
                vibrationEnabled = current.vibrationEnabled,
                setupSeen = true,
                nearby = nearby,
                boardTilt = current.boardTilt
            )
        }
        vibrate(30)
        startComputerTurnIfNeeded()
    }

    fun selectTimeControl(timeControl: GameTimeControl) = newGame(timeControl)

    /** Records that the setup has been offered, so it is not put in front of the player again. */
    fun markSetupSeen() {
        _state.update { it.copy(setupSeen = true) }
    }

    /** Test hook: makes the computer opponent reproducible. Takes effect from the next game. */
    internal fun useBotRandom(random: Random) {
        botRandom = random
    }

    // endregion

    // region Board interaction

    fun onSquareTapped(square: Int) {
        val current = _state.value
        if (current.isOver || current.pendingPromotion != null || current.isPaused) return
        // The board belongs to the computer while it is on move.
        if (current.isComputerTurn) return
        // In a two-phone game, the other player's pieces move only from their own phone, and
        // nothing moves until both phones are connected.
        if (current.isNearbyGame && !current.boardEnabled) return
        if (!Square.isValid(square)) return

        if (current.selectedSquare == square) {
            clearSelection()
            return
        }

        if (current.selectedSquare != Square.NONE) {
            val candidates = current.position.legalMoves()
                .filter { it.from == current.selectedSquare && it.to == square }
            if (candidates.isNotEmpty()) {
                val promotion = candidates.firstOrNull { it.promotion != null }
                if (promotion != null) {
                    _state.update {
                        it.copy(
                            pendingPromotion = PendingPromotion(
                                from = current.selectedSquare,
                                to = square,
                                color = current.sideToMove
                            )
                        )
                    }
                } else {
                    applyMove(candidates.first())
                }
                return
            }
        }

        val piece = current.position.pieceAt(square)
        if (piece != null && piece.color == current.sideToMove) {
            _state.update {
                it.copy(
                    selectedSquare = square,
                    legalTargets = current.position.legalMovesFrom(square).map { m -> m.to }.toSet()
                )
            }
        } else {
            clearSelection()
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedSquare = Square.NONE, legalTargets = emptySet()) }
    }

    fun choosePromotion(type: PieceType) {
        val pending = _state.value.pendingPromotion ?: return
        val move = _state.value.position.findLegalMove(pending.from, pending.to, type)
        _state.update { it.copy(pendingPromotion = null) }
        if (move != null) applyMove(move)
    }

    fun cancelPromotion() {
        _state.update { it.copy(pendingPromotion = null) }
        clearSelection()
    }

    /**
     * Plays [move]. In a nearby game, a move from the other phone brings the mover's own clock
     * reading with it in [remoteMoverTimeMs], which replaces this phone's estimate.
     */
    private fun applyMove(move: Move, remoteMoverTimeMs: Long? = null) {
        val played = _state.value.game.play(move) ?: return
        val mover = _state.value.sideToMove
        val sendToPeer = remoteMoverTimeMs == null && _state.value.isNearbyGame

        // The mover's clock stops the moment the piece lands, before anything else is worked out.
        stopClock()

        var snapshot = _state.value.whiteTimeMs to _state.value.blackTimeMs
        var clockShouldRun = false

        _state.update { state ->
            val bonus = if (!state.timeControl.isUnlimited &&
                state.timeControl.timingStyle == TimingStyle.INCREMENT
            ) {
                state.timeControl.incrementSeconds * 1_000L
            } else {
                0L
            }
            var whiteTime = state.whiteTimeMs + if (mover == PieceColor.WHITE) bonus else 0L
            var blackTime = state.blackTimeMs + if (mover == PieceColor.BLACK) bonus else 0L
            if (remoteMoverTimeMs != null && !state.timeControl.isUnlimited) {
                if (mover == PieceColor.WHITE) whiteTime = remoteMoverTimeMs else blackTime = remoteMoverTimeMs
            }
            snapshot = whiteTime to blackTime
            clockShouldRun = !state.timeControl.isUnlimited && !played.isOver

            state.copy(
                game = played,
                whiteTimeMs = whiteTime,
                blackTimeMs = blackTime,
                delayBufferMs = initialDelayFor(state.timeControl),
                clockRunning = clockShouldRun,
                clockStarted = state.clockStarted || !state.timeControl.isUnlimited,
                selectedSquare = Square.NONE,
                legalTargets = emptySet(),
                boardFlipped = if (state.autoFlip) {
                    played.sideToMove == PieceColor.BLACK
                } else {
                    state.boardFlipped
                },
                notice = null,
                resultDismissed = false,
                incomingDrawOffer = false
            )
        }

        clockHistory.add(snapshot)
        if (sendToPeer) {
            val moverTime = if (mover == PieceColor.WHITE) snapshot.first else snapshot.second
            sendToPeer(NearbyMessage.MovePlayed(played.moveCount, move.uci, moverTime))
        }
        announceMove(played, move)

        if (clockShouldRun) restartClockLoop()
        startComputerTurnIfNeeded()
    }

    // endregion

    // region The computer opponent

    /**
     * Hands the move to the computer when it is its turn. The search runs off the main thread and
     * its result is only applied if the game has not moved on in the meantime — a take-back or a new
     * game while it is thinking simply discards the move it was working out.
     */
    private fun startComputerTurnIfNeeded() {
        val current = _state.value
        val engine = bot ?: return
        // Checked before cancelling: this also runs from inside the bot's own coroutine, once it has
        // played, and must not cancel the job it is standing in.
        if (!current.isComputerTurn || current.pendingPromotion != null) return
        botJob?.cancel()

        val gameWhenAsked = current.game
        botJob = viewModelScope.launch(CoroutineName("chess-bot")) {
            _state.update { it.copy(computerThinking = true) }
            try {
                // A move that lands the instant you let go of your own piece feels like a glitch.
                delay(THINKING_PAUSE_MS)
                val move = withContext(botSearchContext) { engine.chooseMove(gameWhenAsked) }
                coroutineContext.ensureActive()
                if (_state.value.game === gameWhenAsked && move != null) {
                    applyMove(move)
                }
            } finally {
                // update() runs even on cancellation, so the board never stays stuck on "thinking".
                _state.update { it.copy(computerThinking = false) }
            }
        }
    }

    /** Drops whatever the computer was working out — after a take-back, or when the game ends. */
    private fun stopComputerTurn() {
        botJob?.cancel()
        botJob = null
        _state.update { it.copy(computerThinking = false) }
    }

    // endregion

    // region Controls

    fun undo() {
        val current = _state.value
        if (!current.canUndo) return
        stopComputerTurn()

        // A declared result — a resignation, a flag fall — is taken back on its own first. Only
        // after that do further presses start rewinding the board.
        var previous = current.game.undo() ?: return
        if (previous.moveCount < current.game.moveCount) {
            // Against the computer, stopping on its move would just hand it the move straight back,
            // so a take-back steps past its reply as well.
            repeat(current.undoPlies - 1) {
                previous = previous.undo() ?: previous
            }
        }

        stopClock()
        // Taking back a declared result leaves the move list — and so the clocks — untouched.
        val pliesTakenBack = current.game.moveCount - previous.moveCount
        repeat(pliesTakenBack) {
            if (clockHistory.size > 1) clockHistory.removeAt(clockHistory.size - 1)
        }
        val (whiteTime, blackTime) = clockHistory.last()
        val rewoundGame = previous
        _state.update {
            it.copy(
                game = rewoundGame,
                whiteTimeMs = whiteTime,
                blackTimeMs = blackTime,
                delayBufferMs = initialDelayFor(it.timeControl),
                clockRunning = false,
                clockStarted = it.clockStarted && rewoundGame.moveCount > 0,
                selectedSquare = Square.NONE,
                legalTargets = emptySet(),
                pendingPromotion = null,
                boardFlipped = if (it.autoFlip) {
                    rewoundGame.sideToMove == PieceColor.BLACK
                } else {
                    it.boardFlipped
                },
                notice = null,
                resultDismissed = false
            )
        }
        vibrate(25)

        // Taking back only a declared result can leave the computer on move again.
        if (pliesTakenBack == 0) startComputerTurnIfNeeded()
    }

    fun pauseClock() {
        // Neither phone can halt a nearby game's clocks on its own.
        if (!_state.value.clockRunning || _state.value.nearby != null) return
        stopClock()
        // The computer waits as well; otherwise its move would land and set the clock going again.
        stopComputerTurn()
        _state.update { it.copy(clockRunning = false) }
        vibrate(40)
    }

    fun resumeClock() {
        val current = _state.value
        if (current.isOver || current.timeControl.isUnlimited) return
        if (!current.clockStarted || current.clockRunning) return
        _state.update { it.copy(clockRunning = true) }
        restartClockLoop()
        startComputerTurnIfNeeded()
    }

    /**
     * The game went out of view: the player went back to the menu or switched apps. A game on this
     * device pauses so nobody loses time they could not see. A nearby game keeps going, because the
     * other player is still at the board.
     */
    fun onScreenHidden() {
        if (_state.value.nearby == null) pauseClock()
        saveForLater()
    }

    fun toggleClock() {
        if (_state.value.clockRunning) pauseClock() else resumeClock()
    }

    /**
     * Resigns for the player at this phone: your own colour against the computer or a nearby phone.
     * In a two-player game on one device the screen asks which side resigns and calls [resign].
     */
    fun resignForLocalPlayer() {
        val color = _state.value.localResignColor ?: return
        resign(color)
    }

    fun resign(color: PieceColor) {
        val current = _state.value
        if (current.isOver) return
        if (current.isNearbyGame) {
            // Only your own side can resign from your phone.
            if (color != current.nearby?.localColor) return
            sendToPeer(NearbyMessage.Resign(color))
        }
        applyResign(color)
    }

    private fun applyResign(color: PieceColor) {
        if (_state.value.isOver) return
        stopClock()
        stopComputerTurn()
        _state.update {
            it.copy(
                game = it.game.resign(color),
                clockRunning = false,
                notice = null,
                resultDismissed = false
            )
        }
        signalGameOver()
    }

    fun agreeDraw() {
        if (_state.value.isOver) return
        stopComputerTurn()
        finishWithAgreedDraw()
    }

    /** The draw itself, without touching the computer's job — the offer flow is already inside it. */
    private fun finishWithAgreedDraw() {
        if (_state.value.isOver) return
        stopClock()
        _state.update {
            it.copy(
                game = it.game.agreeDraw(),
                clockRunning = false,
                notice = null,
                resultDismissed = false
            )
        }
        signalGameOver()
    }

    /**
     * A draw offer. Between two players it is simply agreed — they have already talked it over. The
     * computer weighs the position up first and says no when it would rather play on.
     */
    fun offerDraw() {
        val current = _state.value
        if (current.isOver) return
        if (current.isNearbyGame) {
            sendToPeer(NearbyMessage.DrawOffer)
            _state.update {
                it.copy(notice = "Draw offered. Waiting for ${it.nearby?.opponentLabel ?: "your opponent"}.")
            }
            return
        }
        val engine = bot
        val computerColor = current.setup.computerColor
        if (engine == null || computerColor == null) {
            agreeDraw()
            return
        }

        botJob?.cancel()
        botJob = viewModelScope.launch(CoroutineName("chess-bot-draw")) {
            val gameWhenAsked = current.game
            _state.update { it.copy(computerThinking = true, notice = null) }
            val accepted = try {
                withContext(botSearchContext) { engine.acceptsDrawOffer(gameWhenAsked, computerColor) }
            } finally {
                _state.update { it.copy(computerThinking = false) }
            }
            coroutineContext.ensureActive()
            if (_state.value.game !== gameWhenAsked) return@launch

            if (accepted) {
                finishWithAgreedDraw()
            } else {
                _state.update { it.copy(notice = "The computer declines — it wants to play on.") }
                playTone(ToneGenerator.TONE_PROP_NACK, 150)
                // The offer cost the player nothing but the time it took to make it.
                startComputerTurnIfNeeded()
            }
        }
    }

    fun dismissNotice() {
        _state.update { it.copy(notice = null) }
    }

    fun flipBoard() {
        _state.update { it.copy(boardFlipped = !it.boardFlipped) }
    }

    fun toggleAutoFlip() {
        _state.update {
            val enabled = !it.autoFlip
            it.copy(
                autoFlip = enabled,
                boardFlipped = if (enabled) it.sideToMove == PieceColor.BLACK else it.boardFlipped
            )
        }
    }

    fun toggleSound() {
        _state.update { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun toggleVibration() {
        _state.update { it.copy(vibrationEnabled = !it.vibrationEnabled) }
    }

    fun toggleBoardTilt() {
        _state.update { it.copy(boardTilt = !it.boardTilt) }
    }

    fun dismissResult() {
        _state.update { it.copy(resultDismissed = true) }
    }

    // endregion

    // region Nearby play

    /**
     * Makes this phone visible as a game another phone can join. The game starts as soon as one
     * connects, with [timeControl] and this phone playing [side].
     */
    fun hostNearby(timeControl: GameTimeControl, side: ChessSide) {
        hostTimeControl = timeControl
        hostSide = side
        openLink(NearbySession(role = NearbyRole.HOST)) { it.startHosting(localDeviceName) }
    }

    /** Starts looking for a phone nearby that is hosting a game. */
    fun joinNearby() {
        openLink(NearbySession(role = NearbyRole.GUEST)) { it.startDiscovering(localDeviceName) }
    }

    /** Asks a phone found by [joinNearby] to connect. */
    fun connectTo(peer: NearbyPeer) {
        val session = _state.value.nearby ?: return
        if (session.phase != NearbyPhase.SEARCHING) return
        updateNearby { it.copy(phase = NearbyPhase.CONNECTING, opponentName = peer.name, message = null) }
        link?.connect(peer.id)
    }

    /** Ends the nearby game or search and goes back to a game on this device. */
    fun leaveNearby() {
        if (_state.value.nearby == null) return
        sendToPeer(NearbyMessage.Bye)
        closeLink()
        startGame(_state.value.timeControl, ChessSetup(), nearby = null)
    }

    /** Asks for another game. It starts once both phones have asked. */
    fun requestRematch() {
        val session = _state.value.nearby ?: return
        if (!session.inGame || session.phase != NearbyPhase.CONNECTED) return
        if (session.role == NearbyRole.HOST && session.rematchOffered) {
            startHostedGame(swapColours = true)
            return
        }
        updateNearby { it.copy(rematchRequested = true) }
        sendToPeer(NearbyMessage.RematchRequest)
        _state.update {
            it.copy(notice = "Asked ${it.nearby?.opponentLabel ?: "your opponent"} for another game.")
        }
    }

    fun acceptDraw() {
        if (!_state.value.incomingDrawOffer) return
        _state.update { it.copy(incomingDrawOffer = false) }
        sendToPeer(NearbyMessage.DrawReply(accepted = true))
        finishWithAgreedDraw()
    }

    fun declineDraw() {
        if (!_state.value.incomingDrawOffer) return
        _state.update { it.copy(incomingDrawOffer = false) }
        sendToPeer(NearbyMessage.DrawReply(accepted = false))
    }

    private fun openLink(session: NearbySession, start: (NearbyLink) -> Unit) {
        closeLink()
        stopClock()
        stopComputerTurn()
        val created = try {
            linkFactory()
        } catch (e: RuntimeException) {
            _state.update {
                it.copy(nearby = session.copy(message = "Nearby play isn't available on this phone."))
            }
            return
        }
        link = created
        _state.update { it.copy(nearby = session) }
        linkJob = viewModelScope.launch {
            created.events.collect { onLinkEvent(it) }
        }
        start(created)
    }

    private fun closeLink() {
        linkJob?.cancel()
        linkJob = null
        link?.stop()
        link = null
    }

    private fun updateNearby(change: (NearbySession) -> NearbySession) {
        _state.update { state -> state.nearby?.let { state.copy(nearby = change(it)) } ?: state }
    }

    private fun sendToPeer(message: NearbyMessage) {
        link?.send(NearbyProtocol.encode(message))
    }

    internal fun onLinkEvent(event: LinkEvent) {
        val session = _state.value.nearby ?: return
        when (event) {
            is LinkEvent.Found -> updateNearby {
                it.copy(peers = (it.peers.filterNot { p -> p.id == event.endpointId } +
                    NearbyPeer(event.endpointId, event.name)))
            }
            is LinkEvent.Lost -> updateNearby {
                it.copy(peers = it.peers.filterNot { p -> p.id == event.endpointId })
            }
            is LinkEvent.Authenticating -> updateNearby {
                it.copy(
                    phase = NearbyPhase.CONNECTING,
                    opponentName = event.name,
                    authDigits = event.digits,
                    message = null
                )
            }
            is LinkEvent.Connected -> {
                updateNearby {
                    it.copy(phase = NearbyPhase.CONNECTED, opponentName = event.name, message = null)
                }
                sendToPeer(NearbyMessage.Hello(NearbyProtocol.VERSION, localDeviceName))
                if (session.role == NearbyRole.HOST) startHostedGame(swapColours = false)
            }
            is LinkEvent.Disconnected -> onPeerGone("The connection to ${session.opponentLabel} dropped.")
            is LinkEvent.Failed -> updateNearby {
                // A failed attempt sends a guest back to the list of phones it found.
                val phase = if (it.phase == NearbyPhase.CONNECTING) NearbyPhase.SEARCHING else it.phase
                it.copy(phase = phase, message = event.reason, authDigits = null)
            }
            is LinkEvent.Received -> NearbyProtocol.decode(event.text)?.let { onPeerMessage(it) }
        }
    }

    /** The host deals the colours and starts a game, then tells the guest how it was set up. */
    private fun startHostedGame(swapColours: Boolean) {
        val session = _state.value.nearby ?: return
        val hostColor = if (swapColours) session.localColor.opposite else hostSide.resolve(botRandom)
        val control = if (swapColours) _state.value.timeControl else hostTimeControl
        startGame(
            control,
            ChessSetup(),
            session.copy(
                localColor = hostColor,
                inGame = true,
                rematchRequested = false,
                rematchOffered = false,
                authDigits = null,
                message = null
            )
        )
        sendToPeer(NearbyMessage.Setup(guestColor = hostColor.opposite, timeControl = control))
    }

    private fun onPeerMessage(message: NearbyMessage) {
        val state = _state.value
        val session = state.nearby ?: return
        when (message) {
            is NearbyMessage.Hello -> {
                if (message.version != NearbyProtocol.VERSION) {
                    sendToPeer(NearbyMessage.Bye)
                    closeLink()
                    updateNearby {
                        it.copy(
                            phase = NearbyPhase.DISCONNECTED,
                            message = "Both phones need the same version of the app."
                        )
                    }
                } else {
                    updateNearby { it.copy(opponentName = message.name.ifBlank { it.opponentName }) }
                }
            }
            is NearbyMessage.Setup -> if (session.role == NearbyRole.GUEST) {
                startGame(
                    message.timeControl,
                    ChessSetup(),
                    session.copy(
                        phase = NearbyPhase.CONNECTED,
                        localColor = message.guestColor,
                        inGame = true,
                        rematchRequested = false,
                        rematchOffered = false,
                        authDigits = null,
                        message = null
                    )
                )
            }
            is NearbyMessage.MovePlayed -> onRemoteMove(message)
            is NearbyMessage.Resign -> if (message.color != session.localColor) applyResign(message.color)
            NearbyMessage.DrawOffer -> if (!state.isOver) {
                _state.update { it.copy(incomingDrawOffer = true) }
                playTone(ToneGenerator.TONE_PROP_ACK, 120)
            }
            is NearbyMessage.DrawReply -> if (message.accepted) {
                finishWithAgreedDraw()
            } else {
                _state.update { it.copy(notice = "${session.opponentLabel} wants to play on.") }
                playTone(ToneGenerator.TONE_PROP_NACK, 150)
            }
            is NearbyMessage.Flag -> if (message.color != session.localColor && !state.isOver) {
                stopClock()
                _state.update {
                    it.copy(
                        game = it.game.flag(message.color),
                        whiteTimeMs = if (message.color == PieceColor.WHITE) 0L else it.whiteTimeMs,
                        blackTimeMs = if (message.color == PieceColor.BLACK) 0L else it.blackTimeMs,
                        clockRunning = false,
                        resultDismissed = false
                    )
                }
                signalGameOver()
            }
            NearbyMessage.RematchRequest -> {
                if (session.role == NearbyRole.HOST && session.rematchRequested) {
                    startHostedGame(swapColours = true)
                } else {
                    updateNearby { it.copy(rematchOffered = true) }
                    _state.update { it.copy(notice = "${session.opponentLabel} wants another game.") }
                }
            }
            NearbyMessage.SyncRequest -> sendToPeer(
                NearbyMessage.Sync(state.whiteTimeMs, state.blackTimeMs, state.game.history.map { it.move.uci })
            )
            is NearbyMessage.Sync -> onSync(message)
            NearbyMessage.Bye -> onPeerGone("${session.opponentLabel} left the game.")
        }
    }

    private fun onRemoteMove(message: NearbyMessage.MovePlayed) {
        val state = _state.value
        val session = state.nearby ?: return
        if (!session.inGame || state.isOver) return
        when {
            // Already have it: a repeat after a shaky connection.
            message.ply <= state.game.moveCount -> return
            message.ply == state.game.moveCount + 1 && state.sideToMove != session.localColor -> {
                val move = parseUci(state, message.uci)
                if (move != null) {
                    clearSelection()
                    applyMove(move, remoteMoverTimeMs = message.moverTimeMs)
                } else {
                    sendToPeer(NearbyMessage.SyncRequest)
                }
            }
            // A move went missing somewhere: ask for the whole game.
            else -> sendToPeer(NearbyMessage.SyncRequest)
        }
    }

    /** Rebuilds the game from the other phone's full move list, keeping whichever is further on. */
    private fun onSync(message: NearbyMessage.Sync) {
        val state = _state.value
        if (message.moves.size <= state.game.moveCount) return
        var game = ChessGame.new()
        for (uci in message.moves) {
            val move = parseUci(game, uci) ?: return
            game = game.play(move) ?: return
        }
        stopClock()
        clockHistory.clear()
        clockHistory.add(message.whiteMs to message.blackMs)
        val running = !state.timeControl.isUnlimited && !game.isOver && game.moveCount > 0
        val rebuilt = game
        _state.update {
            it.copy(
                game = rebuilt,
                whiteTimeMs = message.whiteMs,
                blackTimeMs = message.blackMs,
                clockRunning = running,
                clockStarted = it.clockStarted || rebuilt.moveCount > 0,
                selectedSquare = Square.NONE,
                legalTargets = emptySet(),
                pendingPromotion = null
            )
        }
        if (running) restartClockLoop()
    }

    private fun onPeerGone(reason: String) {
        stopClock()
        closeLink()
        updateNearby {
            it.copy(phase = NearbyPhase.DISCONNECTED, message = reason, authDigits = null, peers = emptyList())
        }
        _state.update { it.copy(clockRunning = false, incomingDrawOffer = false) }
    }

    private fun parseUci(state: ChessGameUiState, uci: String): Move? = parseUci(state.game, uci)

    private fun parseUci(game: ChessGame, uci: String): Move? {
        if (uci.length !in 4..5) return null
        val from = Square.fromName(uci.substring(0, 2))
        val to = Square.fromName(uci.substring(2, 4))
        if (from == Square.NONE || to == Square.NONE) return null
        val promotion = uci.getOrNull(4)?.let { PieceType.fromChar(it) ?: return null }
        return game.position.findLegalMove(from, to, promotion)
    }

    // endregion

    // region Clock

    private fun initialDelayFor(timeControl: GameTimeControl): Long =
        if (!timeControl.isUnlimited && timeControl.timingStyle == TimingStyle.DELAY) {
            timeControl.delaySeconds * 1_000L
        } else {
            0L
        }

    private fun restartClockLoop() {
        stopClock()
        var lastTick = SystemClock.elapsedRealtime()
        timerJob = viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                delay(TICK_MS)
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - lastTick
                lastTick = now

                var flagged: PieceColor? = null
                var lowTimePip = false

                _state.update { current ->
                    // Reset per-attempt: MutableStateFlow.update may re-run this block.
                    flagged = null
                    lowTimePip = false
                    if (!current.clockRunning || current.isOver || current.timeControl.isUnlimited) {
                        return@update current
                    }

                    val mover = current.sideToMove
                    var whiteTime = current.whiteTimeMs
                    var blackTime = current.blackTimeMs
                    var buffer = current.delayBufferMs
                    var drain = elapsed

                    if (buffer > 0L) {
                        val used = minOf(buffer, drain)
                        buffer -= used
                        drain -= used
                    }

                    if (drain > 0L) {
                        if (mover == PieceColor.WHITE) whiteTime -= drain else blackTime -= drain
                    }

                    val before = if (mover == PieceColor.WHITE) current.whiteTimeMs else current.blackTimeMs
                    val after = if (mover == PieceColor.WHITE) whiteTime else blackTime
                    if (after in 1L until LOW_TIME_MS && before / 1000L != after / 1000L) {
                        lowTimePip = true
                    }

                    // In a nearby game only the owner of a clock calls its flag; the other clock sits at
                    // zero until that phone says so.
                    val owner = current.nearby?.takeIf { it.inGame }?.localColor
                    if (whiteTime <= 0L) {
                        whiteTime = 0L
                        if (owner == null || owner == PieceColor.WHITE) flagged = PieceColor.WHITE
                    }
                    if (blackTime <= 0L) {
                        blackTime = 0L
                        if (owner == null || owner == PieceColor.BLACK) flagged = PieceColor.BLACK
                    }

                    val loser = flagged
                    current.copy(
                        whiteTimeMs = whiteTime,
                        blackTimeMs = blackTime,
                        delayBufferMs = buffer,
                        game = if (loser != null) current.game.flag(loser) else current.game,
                        clockRunning = loser == null,
                        resultDismissed = if (loser != null) false else current.resultDismissed
                    )
                }

                val fallen = flagged
                if (fallen != null) {
                    stopComputerTurn()
                    if (_state.value.isNearbyGame) sendToPeer(NearbyMessage.Flag(fallen))
                    signalGameOver()
                    break
                }
                if (lowTimePip) playTone(ToneGenerator.TONE_CDMA_PIP, 60)
            }
        }
    }

    private fun stopClock() {
        timerJob?.cancel()
        timerJob = null
    }

    // endregion

    // region Feedback

    private fun announceMove(game: ChessGame, move: Move) {
        vibrate(if (move.isCapture) 45L else 25L)
        when {
            game.isOver -> signalGameOver()
            game.isCheck -> playTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 150)
            move.isCapture -> playTone(ToneGenerator.TONE_PROP_BEEP2, 90)
            else -> playTone(ToneGenerator.TONE_PROP_BEEP, 60)
        }
    }

    private fun signalGameOver() {
        vibrate(320)
        playTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 400)
    }

    private fun vibrate(durationMs: Long) {
        if (!_state.value.vibrationEnabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (e: Exception) {
            // Feedback is optional; never let it break a move.
        }
    }

    private fun playTone(tone: Int, durationMs: Int) {
        if (!_state.value.soundEnabled) return
        try {
            toneGenerator?.startTone(tone, durationMs)
        } catch (e: Exception) {
            // Feedback is optional; never let it break a move.
        }
    }

    // endregion

    override fun onCleared() {
        super.onCleared()
        saveForLater()
        stopClock()
        botJob?.cancel()
        linkJob?.cancel()
        link?.stop()
        try {
            toneGenerator?.release()
        } catch (e: Exception) {
            // Nothing useful to do while tearing down.
        }
    }

    companion object {
        private const val TICK_MS = 40L
        private const val LOW_TIME_MS = 10_000L

        /** A beat before the computer replies, so its move does not land on top of yours. */
        private const val THINKING_PAUSE_MS = 350L
    }
}

private fun TimePreset.toTimeControl(): GameTimeControl = GameTimeControl(
    label = name,
    initialTimeMs = initialTimeMs,
    timingStyle = try {
        TimingStyle.valueOf(timingStyle)
    } catch (e: IllegalArgumentException) {
        TimingStyle.NONE
    },
    incrementSeconds = incrementSeconds,
    delaySeconds = delaySeconds
)
