package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.random.Random

private data class ConfettiPiece(
    val xFraction: Float,
    val yOffset: Float,
    val speed: Float,
    val sizeDp: Float,
    val rotationSpeed: Float,
    val color: Color,
)

@Composable
fun ConfettiOverlay(
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val pieces = remember(colors) {
        val rng = Random(42)
        List(52) {
            ConfettiPiece(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.6f + rng.nextFloat() * 0.85f,
                sizeDp = 7f + rng.nextFloat() * 7f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 360f,
                color = colors[rng.nextInt(colors.size)],
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "confetti")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "confetti_progress",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val yFrac = (p.yOffset + progress * p.speed) % 1.15f - 0.08f
            val x = p.xFraction * size.width
            val y = yFrac * size.height
            val w = p.sizeDp * density * 0.55f
            val h = p.sizeDp * density * 0.9f
            rotate(degrees = progress * p.rotationSpeed, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color,
                    topLeft = Offset(x - w / 2f, y - h / 2f),
                    size = Size(w, h),
                )
            }
        }
    }
}
