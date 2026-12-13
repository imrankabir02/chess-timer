package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ludo.LudoColor
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BoardTheme
import com.example.ui.theme.Spacing

/*
 * Galleries of every reusable part, in fixed sample states. Android Studio shows them through the
 * @Preview functions at the bottom, and the Roborazzi test captures the same galleries in dark and
 * light so changes to a component show up as screenshot changes.
 */

@Composable
private fun GalleryPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(AppTheme.colors.background).padding(Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
        content = content,
    )
}

@Composable
private fun Caption(text: String) = SheetLabel(text)

@Composable
fun ThemeGallery() = GalleryPage {
    val c = AppTheme.colors
    Caption("Colours")
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        listOf(c.background, c.surface, c.raised, c.outline, c.blue, c.orange, c.danger, c.success).forEach {
            Box(Modifier.size(36.dp).clip(AppShapes.chip).background(it))
        }
    }
    Caption("Type")
    Text("04:59", style = AppTheme.type.clockHuge, color = c.text)
    Text("Blitz 5+3 · 12:07", style = AppTheme.type.clock, color = c.text)
    Text("Play chess", style = AppTheme.type.title, color = c.text)
    Text("Choose an opponent", style = AppTheme.type.heading, color = c.text)
    Text("The board is the hero and the rest stays quiet.", style = AppTheme.type.body, color = c.text)
    Text("Undo · Flip · Draw · More", style = AppTheme.type.label, color = c.muted)
    Text("Looks two moves ahead and follows every capture through.", style = AppTheme.type.caption, color = c.muted)
}

@Composable
fun ControlsGallery() = GalleryPage {
    Caption("Buttons")
    PrimaryButton("Start game", onClick = {}, icon = Icons.Filled.PlayArrow, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        PrimaryButton("Rematch", onClick = {}, tone = ButtonTone.ORANGE)
        SecondaryButton("Review board", onClick = {})
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        PrimaryButton("Resign", onClick = {}, tone = ButtonTone.DANGER)
        TextAction("Cancel", onClick = {})
        PrimaryButton("Disabled", onClick = {}, enabled = false)
    }
    Caption("Game actions")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        LabeledAction("Undo", Icons.AutoMirrored.Filled.Undo, onClick = {})
        LabeledAction("Flip", Icons.Filled.SwapVert, onClick = {})
        LabeledAction("Draw", Icons.Filled.Handshake, onClick = {})
        LabeledAction("More", Icons.Filled.MoreHoriz, onClick = {})
    }
    AppTopBar("Chess", onBack = {}) {
        IconAction(Icons.AutoMirrored.Filled.VolumeUp, "Sound on", onClick = {})
        IconAction(Icons.Filled.Settings, "Settings", onClick = {})
    }
    Caption("Choices")
    ChoiceChips(listOf("Friend", "Computer", "Two phones"), "Computer", { it }, {})
    ChoiceChips(listOf("Easy", "Medium", "Hard"), "Medium", { it }, {})
    Caption("Banners")
    StatusBanner("Check", tone = BannerTone.DANGER)
    StatusBanner("Connection lost", tone = BannerTone.OFFLINE, actionLabel = "Try again", onAction = {})
    StatusBanner("Draw offered", tone = BannerTone.INFO, actionLabel = "Accept", onAction = {})
}

@Composable
fun PiecesGallery() = GalleryPage {
    Caption("Pieces")
    BoardTheme.entries.forEach { theme ->
        Row(
            Modifier.clip(AppShapes.board).background(theme.frame).padding(2.dp),
        ) {
            PieceType.entries.reversed().forEachIndexed { i, t ->
                PieceColor.entries.forEachIndexed { j, color ->
                    val light = (i * 2 + j) % 2 == 0
                    Box(Modifier.size(28.dp).background(if (light) theme.light else theme.dark), contentAlignment = Alignment.Center) {
                        ChessPieceIcon(t, color, size = 28.dp)
                    }
                }
            }
        }
    }
    Caption("Board themes")
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        BoardTheme.entries.forEach { theme ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                BoardSwatch(Modifier.fillMaxWidth(), theme = theme, highlight = setOf(5, 26))
                Text(theme.label, style = AppTheme.type.caption, color = AppTheme.colors.muted)
            }
        }
    }
}

@Composable
fun PlayerGallery() = GalleryPage {
    Caption("Player bars")
    PlayerBar("Computer · Medium", PieceColor.BLACK, isActive = false, clockText = "4:12",
        captured = listOf(PieceType.PAWN, PieceType.KNIGHT), isComputer = true)
    PlayerBar("Kabir", PieceColor.WHITE, isActive = true, clockText = "3:58",
        captured = listOf(PieceType.PAWN, PieceType.PAWN, PieceType.BISHOP), materialLead = 1, onPause = {})
    PlayerBar("Player 2", PieceColor.BLACK, isActive = true, clockText = "0:08", lowTime = true)
    PlayerBar("Player 1", PieceColor.WHITE, isActive = false, clockText = null)
    Caption("Move list")
    MoveStrip(listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3", "Nf6", "d4", "exd4", "cxd4", "Bb4+"))
    MoveStrip(emptyList())
}

@Composable
fun HomeGallery() = GalleryPage {
    val c = AppTheme.colors
    ModeCard("Play chess", "Friend or computer on this phone", onClick = {}, accent = c.blue) {
        BoardSwatch(Modifier.size(64.dp))
    }
    ModeCard("Chess on two phones", "Nearby, no internet needed", onClick = {}, accent = c.blue) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BoardSwatch(Modifier.width(30.dp)); BoardSwatch(Modifier.width(30.dp))
        }
    }
    ModeCard("Ludo", "2 to 4 seats, people or computer", onClick = {}, accent = c.orange) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            LudoColor.entries.forEach { LudoTokenView(it, size = 14.dp) }
        }
    }
    ModeCard("Chess clock", "For a board on the table", onClick = {}, accent = c.orange) {
        Text("5:00", style = AppTheme.type.heading, color = c.text)
    }
    Caption("Setup sheet body")
    SheetBody("New game") {
        SheetLabel("Opponent")
        ChoiceChips(listOf("Friend", "Computer"), "Computer", { it }, {})
        SheetLabel("Level")
        ChoiceChips(listOf("Easy", "Medium", "Hard"), "Medium", { it }, {})
        Text("Looks two moves ahead and follows every capture through. Punishes loose pieces.",
            style = AppTheme.type.caption, color = c.muted)
        SheetLabel("Time")
        ChoiceChips(listOf("Blitz 5+3", "Rapid 10+0", "No clock"), "Blitz 5+3", { it }, {})
        PrimaryButton("Start game", onClick = {}, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun LudoGallery() = GalleryPage {
    Caption("Tokens")
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        LudoColor.entries.forEach { LudoTokenView(it, size = 36.dp) }
        LudoTokenView(LudoColor.RED, size = 36.dp, stack = 3)
        LudoTokenView(LudoColor.BLUE, size = 36.dp, movable = true)
    }
    Caption("Die")
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        (1..6).forEach { LudoDie(it, rolling = false, onRoll = {}, size = 48.dp) }
    }
    Caption("Seat panels")
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        LudoSeatPanel(LudoColor.RED, "Kabir", "Tap the die", isActive = true, modifier = Modifier.weight(1f)) {
            LudoDie(6, rolling = false, onRoll = {}, size = 44.dp, rim = Color(0xFFF2D46B))
        }
        LudoSeatPanel(LudoColor.GREEN, "Computer", "Waiting", isActive = false, isComputer = true, modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        LudoSeatPanel(LudoColor.BLUE, "Player 3", "2/4 home", isActive = false, modifier = Modifier.weight(1f))
        LudoSeatPanel(LudoColor.YELLOW, "Player 4", "2nd place", isActive = false, modifier = Modifier.weight(1f))
    }
}

@Composable
fun ClockGallery() = GalleryPage {
    ClockPad("4:32", PadTone.ORANGE, isRunning = false, onTap = {}, rotated = true, detail = "+3s · 12 moves",
        modifier = Modifier.fillMaxWidth().height(250.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        IconAction(Icons.Filled.Pause, "Pause", onClick = {})
        IconAction(Icons.Filled.Refresh, "Reset", onClick = {})
        IconAction(Icons.Filled.Timer, "Presets", onClick = {})
        IconAction(Icons.Filled.Settings, "Clock settings", onClick = {})
    }
    ClockPad("0:09", PadTone.BLUE, isRunning = true, onTap = {}, lowTime = true,
        modifier = Modifier.fillMaxWidth().height(250.dp))
}

@Preview(name = "Theme · dark", heightDp = 700) @Composable private fun ThemeDark() = AppTheme(darkTheme = true) { ThemeGallery() }
@Preview(name = "Controls · dark", heightDp = 900) @Composable private fun ControlsDark() = AppTheme(darkTheme = true) { ControlsGallery() }
@Preview(name = "Controls · light", heightDp = 900) @Composable private fun ControlsLight() = AppTheme(darkTheme = false) { ControlsGallery() }
@Preview(name = "Pieces · dark", heightDp = 500) @Composable private fun PiecesDark() = AppTheme(darkTheme = true) { PiecesGallery() }
@Preview(name = "Players · dark", heightDp = 600) @Composable private fun PlayersDark() = AppTheme(darkTheme = true) { PlayerGallery() }
@Preview(name = "Players · light", heightDp = 600) @Composable private fun PlayersLight() = AppTheme(darkTheme = false) { PlayerGallery() }
@Preview(name = "Home · dark", heightDp = 1000) @Composable private fun HomeDark() = AppTheme(darkTheme = true) { HomeGallery() }
@Preview(name = "Ludo · dark", heightDp = 500) @Composable private fun LudoDark() = AppTheme(darkTheme = true) { LudoGallery() }
@Preview(name = "Clock · dark", heightDp = 650) @Composable private fun ClockDark() = AppTheme(darkTheme = true) { ClockGallery() }
