package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.chess.PieceColor
import com.example.data.SavedChessGame
import com.example.ludo.LudoColor
import com.example.ui.components.BoardSwatch
import com.example.ui.components.IconAction
import com.example.ui.components.LudoTokenView
import com.example.ui.components.ModeCard
import com.example.ui.components.PrimaryButton
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

/** A game that can be picked up where it stopped. Home shows the Continue card only when one exists. */
data class ContinueGame(val title: String, val detail: String)

/** The Continue card's words for a saved chess game, such as "Move 14 · Black to move". */
fun SavedChessGame.summary(): ContinueGame {
    val title = if (setup.vsComputer) "Chess vs computer (${setup.difficulty.label})" else "Chess, two players"
    val moveNumber = sanMoves.size / 2 + 1
    val turn = when {
        setup.vsComputer && sideToMove == setup.humanColor -> "your move"
        setup.vsComputer -> "computer to move"
        sideToMove == PieceColor.WHITE -> "White to move"
        else -> "Black to move"
    }
    val clock = if (timeControl.isUnlimited) "" else " · ${timeControl.label}"
    return ContinueGame(title, "Move $moveNumber · $turn$clock")
}

/**
 * Landing screen in the "Calm tabletop" style: a quiet header, an optional Continue card as the one
 * primary action, and one large card per mode with a small preview of what it opens.
 */
@Composable
fun HomeScreen(
    onPlayChess: () -> Unit,
    onOpenClock: () -> Unit,
    modifier: Modifier = Modifier,
    onPlayLudo: () -> Unit = {},
    onPlayNearby: () -> Unit = {},
    continueGame: ContinueGame? = null,
    onContinue: () -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
) {
    val c = AppTheme.colors
    Box(
        modifier = modifier.fillMaxSize().background(c.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Header(onOpenSettings)

            if (continueGame != null) {
                ContinueCard(continueGame, onContinue)
            }

            ModeCard(
                title = "Play chess",
                subtitle = "A friend or the computer, on this phone",
                onClick = onPlayChess,
                accent = c.blue,
                modifier = Modifier.testTag("mode_play_chess"),
            ) {
                BoardSwatch(Modifier.size(64.dp))
            }
            ModeCard(
                title = "Chess on two phones",
                subtitle = "Sit across from a friend. No internet needed",
                onClick = onPlayNearby,
                accent = c.blue,
                modifier = Modifier.testTag("mode_play_nearby"),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BoardSwatch(Modifier.width(30.dp))
                    BoardSwatch(Modifier.width(30.dp))
                }
            }
            ModeCard(
                title = "Ludo",
                subtitle = "2 to 4 seats, people or computer",
                onClick = onPlayLudo,
                accent = c.orange,
                modifier = Modifier.testTag("mode_play_ludo"),
            ) {
                LudoPreview()
            }
            ModeCard(
                title = "Chess clock",
                subtitle = "Keep time for a board on the table",
                onClick = onOpenClock,
                accent = c.orange,
                modifier = Modifier.testTag("mode_chess_clock"),
            ) {
                ClockPreview()
            }
            Spacer(Modifier.height(Spacing.s))
        }
    }
}

@Composable
private fun Header(onOpenSettings: (() -> Unit)?) {
    val c = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(start = Spacing.xs)) {
            Text(
                "Game Table",
                style = AppTheme.type.title,
                color = c.text,
                modifier = Modifier.semantics { heading() },
            )
            Text("Pick a game to start", style = AppTheme.type.body, color = c.muted)
        }
        if (onOpenSettings != null) {
            IconAction(
                Icons.Filled.Settings,
                contentDescription = "Settings",
                onClick = onOpenSettings,
                tint = c.muted,
                modifier = Modifier.testTag("settings_button"),
            )
        }
    }
}

@Composable
private fun ContinueCard(game: ContinueGame, onContinue: () -> Unit) {
    val c = AppTheme.colors
    Surface(shape = AppShapes.card, color = c.raised, contentColor = c.text, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text("Continue game", style = AppTheme.type.label, color = c.blueText)
            Text(game.title, style = AppTheme.type.heading, color = c.text)
            Text(game.detail, style = AppTheme.type.caption, color = c.muted)
            PrimaryButton(
                text = "Continue",
                onClick = onContinue,
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                modifier = Modifier.fillMaxWidth().testTag("continue_game_button"),
            )
        }
    }
}

/** Four tokens in a 2x2 block, one per seat colour, each with its shape mark. */
@Composable
private fun LudoPreview() {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clearAndSetSemantics { },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LudoTokenView(LudoColor.RED, size = 26.dp)
            LudoTokenView(LudoColor.GREEN, size = 26.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LudoTokenView(LudoColor.BLUE, size = 26.dp)
            LudoTokenView(LudoColor.YELLOW, size = 26.dp)
        }
    }
}

/** The clock's two tap areas in miniature: orange on the far side, blue on the near side, dark digits on both. */
@Composable
private fun ClockPreview() {
    val c = AppTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.width(48.dp).clearAndSetSemantics { },
    ) {
        Box(
            Modifier.fillMaxWidth().height(28.dp).clip(AppShapes.chip).background(c.orange),
            contentAlignment = Alignment.Center,
        ) {
            Text("5:00", style = AppTheme.type.caption, color = c.onBrand, textAlign = TextAlign.Center)
        }
        Box(
            Modifier.fillMaxWidth().height(28.dp).clip(AppShapes.chip).background(c.blue),
            contentAlignment = Alignment.Center,
        ) {
            Text("4:58", style = AppTheme.type.caption, color = c.onBrand, textAlign = TextAlign.Center)
        }
    }
}
