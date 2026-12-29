package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.OrbState
import kotlin.math.cos
import kotlin.math.sin

/**
 * Razor-sharp 4K ULTRON Reactor Orb combining the exact thin-rim crimson HUD reactor
 * artwork with live rotating crisp vector dashed orbit arcs, cyan/coral dots, and sonar pulse.
 */
@Composable
fun UltronReactorOrb(
    orbState: OrbState,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 264.dp,
    onClick: () -> Unit = {},
) {
    val transition = rememberInfiniteTransition(label = "ultron_orb_exact")

    val speedFactor = when (orbState) {
        OrbState.SLEEPING -> 1f
        OrbState.WAKE_LISTENING -> 1.5f
        OrbState.WAKE_DETECTED -> 3.0f
        OrbState.COMMAND_LISTENING -> 2.4f
        OrbState.PROCESSING -> 3.8f
        OrbState.SPEAKING -> 3.1f
    }

    val coreRot by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (26000 / speedFactor).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "core_rot",
    )
    val outerHudRot by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (18000 / speedFactor).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_hud_rot",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (1500 / speedFactor.coerceAtMost(2.5f)).toInt(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_pulse",
    )
    val sonar by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_sonar",
    )

    val (glowColor, dotCyan) = when (orbState) {
        OrbState.SLEEPING -> Color(0xFFFF2442) to Color(0xFF55A8F5)
        OrbState.WAKE_LISTENING -> Color(0xFFFF2E4C) to Color(0xFF3CC4FF)
        OrbState.WAKE_DETECTED -> Color(0xFF28E082) to Color(0xFF56B4FF)
        OrbState.COMMAND_LISTENING -> Color(0xFFFF3352) to Color(0xFF3CC4FF)
        OrbState.PROCESSING -> Color(0xFFF6BF1E) to Color(0xFFFF5E24)
        OrbState.SPEAKING -> Color(0xFFFF1F3A) to Color(0xFFFF8F9B)
    }

    val liveScale = if (orbState == OrbState.SLEEPING) 1f else pulse + audioLevel.coerceIn(0f, 1f) * 0.12f
    val isMini = size < 90.dp
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ultron_orb_user_exact)
    } else null

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "ULTRON orb: ${orbState.displayLabel}" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Outer glow, sonar wave & counter-rotating sharp HUD dashed halo ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f

            // Crisp atmospheric glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = if (orbState == OrbState.SLEEPING) 0.36f else 0.56f),
                        Color(0xFF5A0B20).copy(alpha = 0.22f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxR * 1.04f,
                ),
                radius = maxR * 1.04f,
                center = center,
            )

            // Expanding sonar pulse when active
            if (orbState != OrbState.SLEEPING && !isMini) {
                drawCircle(
                    color = glowColor.copy(alpha = (1f - sonar) * 0.55f),
                    radius = maxR * (0.78f + sonar * 0.24f),
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            // Crisp outer lavender/rose dashed orbit ring + cyan & coral dots matching reference orb
            if (!isMini) {
                rotate(degrees = outerHudRot, pivot = center) {
                    val hudR = maxR * 0.90f
                    val segments = listOf(
                        -125f to 42f, -68f to 22f, -32f to 26f, 8f to 36f,
                        56f to 22f, 92f to 30f, 138f to 28f, 178f to 42f,
                    )
                    segments.forEachIndexed { i, (start, sweep) ->
                        val arcColor = when (i % 3) {
                            0 -> Color(0xFF8B9DC9)
                            1 -> Color(0xFFB77B9B)
                            else -> Color(0xFFDF5C78)
                        }
                        drawArc(
                            color = arcColor.copy(alpha = 0.68f),
                            startAngle = start,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(center.x - hudR, center.y - hudR),
                            size = Size(hudR * 2, hudR * 2),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    // Reference dots: cyan top-left, coral-red right & bottom-left
                    listOf(240.0 to dotCyan, 340.0 to Color(0xFFEF4B62), 145.0 to Color(0xFFEF4B62)).forEach { (deg, c) ->
                        val rad = Math.toRadians(deg)
                        val pt = Offset(
                            center.x + (hudR * cos(rad)).toFloat(),
                            center.y + (hudR * sin(rad)).toFloat(),
                        )
                        drawCircle(color = c, radius = 4.dp.toPx(), center = pt)
                    }
                }
            } else {
                // Crisp ring highlight for mini orb
                drawCircle(
                    color = glowColor.copy(alpha = 0.85f),
                    radius = maxR * 0.93f,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }

        // Exact circular reactor orb image supplied by user (smoothly rotating & pulsing)
        val coreSize = if (isMini) size * 0.86f else size * 0.80f
        AsyncImage(
            model = R.drawable.img_ultron_orb_user_exact,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(coreSize)
                .graphicsLayer {
                    rotationZ = coreRot
                    scaleX = liveScale
                    scaleY = liveScale
                }
                .clip(CircleShape),
        )
    }
}
