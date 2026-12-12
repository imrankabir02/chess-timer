package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ui.design.Depth
import com.example.ui.design.DepthBackground
import com.example.ui.design.depthSlab
import com.example.ui.theme.LudoRed

/** Landing screen: play chess or ludo on the device, or use it as a clock for a real board. */
@Composable
fun HomeScreen(
    onPlayChess: () -> Unit,
    onOpenClock: () -> Unit,
    modifier: Modifier = Modifier,
    onPlayLudo: () -> Unit = {},
    onPlayNearby: () -> Unit = {}
) {
    DepthBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HeroPieces()

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "GAME TABLE",
                style = TextStyle(
                    brush = Brush.verticalGradient(listOf(Depth.TextHigh, Depth.Cyan)),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 5.sp,
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Depth.Cyan.copy(alpha = 0.45f),
                        blurRadius = 24f
                    )
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pull up a chair. Play on this phone, across two phones, or keep time for a real board.",
                style = MaterialTheme.typography.bodyMedium,
                color = Depth.TextMid,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            ModeCard(
                title = "Play chess",
                subtitle = "Against a friend or the computer, easy to hard",
                accent = Depth.Cyan,
                accentDeep = Depth.CyanDeep,
                onClick = onPlayChess,
                testTag = "mode_play_chess"
            ) {
                PieceGlyph(piece = Piece(PieceColor.WHITE, PieceType.KNIGHT), fontSize = 34.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            TwoPhonesStrip(onClick = onPlayNearby)

            Spacer(modifier = Modifier.height(14.dp))

            ModeCard(
                title = "Play ludo",
                subtitle = "Two to four seats, computer opponents, captures and safe squares",
                accent = LudoRed,
                accentDeep = Depth.CoralDeep,
                onClick = onPlayLudo,
                testTag = "mode_play_ludo"
            ) {
                Icon(Icons.Default.Casino, contentDescription = null, tint = Depth.TextHigh, modifier = Modifier.size(30.dp))
            }

            Spacer(modifier = Modifier.height(14.dp))

            ModeCard(
                title = "Chess clock",
                subtitle = "Two big tap areas for a physical board, with your saved presets",
                accent = Depth.Violet,
                accentDeep = Depth.VioletDeep,
                onClick = onOpenClock,
                testTag = "mode_chess_clock"
            ) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = Depth.TextHigh, modifier = Modifier.size(30.dp))
            }
        }
    }
}

/** A king and queen floating gently over a lit disc, like pieces on a display stand. */
@Composable
private fun HeroPieces() {
    val float by rememberInfiniteTransition(label = "hero").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_600), RepeatMode.Reverse),
        label = "heroFloat"
    )
    Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.height(120.dp)) {
        // The stand: a flattened glowing disc that the pieces hover over.
        Box(
            modifier = Modifier
                .width(170.dp)
                .height(34.dp)
                .graphicsLayer { scaleY = 0.55f }
                .depthSlab(CircleShape, color = Depth.SlabHigh, elevation = 20.dp, glow = Depth.Cyan)
        )
        Row(
            modifier = Modifier
                .padding(bottom = 14.dp)
                .graphicsLayer { translationY = -10f * float * density },
            verticalAlignment = Alignment.Bottom
        ) {
            PieceGlyph(
                piece = Piece(PieceColor.WHITE, PieceType.KING),
                fontSize = 74.sp,
                modifier = Modifier.graphicsLayer { rotationZ = -6f + 3f * float }
            )
            PieceGlyph(
                piece = Piece(PieceColor.BLACK, PieceType.QUEEN),
                fontSize = 66.sp,
                modifier = Modifier.graphicsLayer { rotationZ = 6f - 3f * float }
            )
        }
    }
}

/**
 * A mode as a thick 3D card. Pressing it tips the card back on its bottom edge and lowers it,
 * so it feels like pushing a physical tile into the table.
 */
@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    accent: Color,
    accentDeep: Color,
    onClick: () -> Unit,
    testTag: String,
    icon: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(120), label = "cardPress")
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationX = 10f * press
                scaleX = 1f - 0.03f * press
                scaleY = 1f - 0.03f * press
                transformOrigin = TransformOrigin(0.5f, 1f)
                cameraDistance = 14f * density
            }
            .depthSlab(shape, color = Depth.Slab, elevation = (18f - 12f * press).dp, glow = accent)
            .border(1.dp, Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), Color.Transparent)), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .depthSlab(RoundedCornerShape(18.dp), color = accentDeep, elevation = 10.dp, glow = accent),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Depth.TextHigh
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Depth.TextMid
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** The way into chess across two phones, tucked under the chess card it belongs to. */
@Composable
private fun TwoPhonesStrip(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .depthSlab(RoundedCornerShape(16.dp), color = Depth.Deep, elevation = 6.dp, glow = Depth.Mint)
            .border(1.dp, Depth.Mint.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("mode_play_nearby")
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = Depth.Mint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Play chess on two phones",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Depth.TextHigh
            )
            Text(
                text = "Sit across from a friend, each on your own phone. No internet needed.",
                style = MaterialTheme.typography.bodySmall,
                color = Depth.TextMid
            )
        }
    }
}
