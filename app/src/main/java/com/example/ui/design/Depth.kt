package com.example.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The shared look of the app: a deep night-blue room lit from above, with every control built as a
 * raised slab that has a visible edge underneath it. Buttons physically sink into that edge when
 * pressed, which is where most of the "3D" feeling comes from.
 */
object Depth {
    val Ink = Color(0xFF060914)
    val Night = Color(0xFF0B1124)
    val Deep = Color(0xFF121A35)
    val Slab = Color(0xFF1A2448)
    val SlabHigh = Color(0xFF26335F)
    val Edge = Color(0xFF070B19)

    val Cyan = Color(0xFF4FE3F0)
    val CyanDeep = Color(0xFF0E7C8C)
    val Violet = Color(0xFFA78BFA)
    val VioletDeep = Color(0xFF4C2F9E)
    val Gold = Color(0xFFFFC857)
    val GoldDeep = Color(0xFF9A6B10)
    val Coral = Color(0xFFFF6B6B)
    val CoralDeep = Color(0xFF8E2330)
    val Mint = Color(0xFF5EEAD4)

    val TextHigh = Color(0xFFF4F6FF)
    val TextMid = Color(0xFFB8C1E6)
    val TextLow = Color(0xFF7D88B3)

    /** A light rim along the top of a slab, fading out towards the bottom. */
    val Rim: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.02f))
    )

    /** The face of a slab in [color]: lighter at the top, as if lit from above. */
    fun face(color: Color): Brush = Brush.verticalGradient(
        listOf(lerp(color, Color.White, 0.16f), color, lerp(color, Color.Black, 0.18f))
    )

    /** The darker edge a slab of [color] stands on. */
    fun edge(color: Color): Color = lerp(color, Color.Black, 0.55f)
}

/**
 * A raised panel: a drop shadow, a face lit from above and a light rim. [glow] tints the shadow,
 * so the active player's panel throws coloured light onto the table.
 */
fun Modifier.depthSlab(
    shape: Shape,
    color: Color = Depth.Slab,
    elevation: Dp = 10.dp,
    glow: Color = Color.Black
): Modifier = this
    .shadow(elevation = elevation, shape = shape, ambientColor = glow, spotColor = glow)
    .clip(shape)
    .background(Depth.face(color))
    .border(width = 1.dp, brush = Depth.Rim, shape = shape)

/** The night-room backdrop used behind every screen, with two slowly drifting pools of light. */
@Composable
fun DepthBackground(
    modifier: Modifier = Modifier,
    accent: Color = Depth.Violet,
    secondAccent: Color = Depth.Cyan,
    animated: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    // The drift is read only inside drawBehind, so it redraws the backdrop without recomposing.
    val phase = if (animated) {
        val transition = rememberInfiniteTransition(label = "backdrop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
            label = "backdropPhase"
        )
    } else {
        null
    }

    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Depth.Deep, Depth.Night, Depth.Ink)))
            .drawBehind {
                val t = phase?.value ?: 0f
                val r = size.maxDimension * 0.62f
                val first = Offset(
                    x = size.width * (0.18f + 0.10f * cos(t)),
                    y = size.height * (0.12f + 0.05f * sin(t))
                )
                val second = Offset(
                    x = size.width * (0.86f - 0.10f * sin(t)),
                    y = size.height * (0.82f + 0.05f * cos(t))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                        center = first,
                        radius = r
                    ),
                    radius = r,
                    center = first
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(secondAccent.copy(alpha = 0.16f), Color.Transparent),
                        center = second,
                        radius = r
                    ),
                    radius = r,
                    center = second
                )
            },
        content = content
    )
}

/**
 * A physical key: a face standing on a darker edge. Pressing it pushes the face down into the
 * edge. [testTag] goes on the clickable face so UI tests can press it like any button.
 */
@Composable
fun DepthButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Depth.SlabHigh,
    shape: Shape = RoundedCornerShape(16.dp),
    depth: Dp = 5.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    testTag: String? = null,
    onClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val travel by animateDpAsState(
        targetValue = if (pressed && enabled) depth else 0.dp,
        animationSpec = tween(durationMillis = 70),
        label = "keyTravel"
    )
    val faceColor = if (enabled) color else lerp(color, Depth.Slab, 0.6f)

    Box(modifier = modifier.alpha(if (enabled) 1f else 0.55f), propagateMinConstraints = true) {
        // The edge: visible as a strip under the face until the key is pushed down onto it.
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = depth)
                .shadow(6.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(Depth.edge(faceColor))
        )
        Box(
            modifier = Modifier
                .padding(bottom = depth)
                .offset { IntOffset(0, travel.roundToPx()) }
                .clip(shape)
                .background(Depth.face(faceColor))
                .border(1.dp, Depth.Rim, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = Role.Button,
                    onClick = onClick
                )
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/** A square 3D key carrying one icon, used for every toolbar action. */
@Composable
fun DepthIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Depth.SlabHigh,
    tint: Color = Depth.TextHigh,
    size: Dp = 46.dp,
    round: Boolean = false,
    testTag: String? = null
) {
    DepthButton(
        onClick = onClick,
        modifier = modifier.size(width = size, height = size + 4.dp),
        enabled = enabled,
        color = color,
        shape = if (round) CircleShape else RoundedCornerShape(14.dp),
        depth = 4.dp,
        contentPadding = PaddingValues(0.dp),
        testTag = testTag
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(size * 0.48f)
            )
        }
    }
}
