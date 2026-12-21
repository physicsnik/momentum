package com.xx.minitasks.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.random.Random

private data class Particle(
    val xRatio: Float,
    val initialYRatio: Float,
    val speedX: Float,
    val speedY: Float,
    val radius: Float,
    val color: Color
)

@Composable
fun ConfettiBurst(
    trigger: Boolean,
    modifier: Modifier = Modifier
) {
    if (!trigger) return

    val anim = remember { Animatable(0f) }
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        Color(0xFFFFD700),
        Color(0xFF38BDF8)
    )

    val particles = remember(trigger) {
        List(40) {
            Particle(
                xRatio = Random.nextFloat() * 0.8f + 0.1f,
                initialYRatio = Random.nextFloat() * 0.2f + 0.2f,
                speedX = (Random.nextFloat() - 0.5f) * 350f,
                speedY = Random.nextFloat() * 450f + 150f,
                radius = Random.nextFloat() * 6f + 4f,
                color = colors.random()
            )
        }
    }

    LaunchedEffect(trigger) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing)
        )
    }

    if (anim.value < 1f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val progress = anim.value
            val alpha = (1f - progress).coerceIn(0f, 1f)

            particles.forEach { p ->
                val x = size.width * p.xRatio + p.speedX * progress
                val y = size.height * p.initialYRatio + p.speedY * progress + 0.5f * 980f * progress * progress
                drawCircle(
                    color = p.color.copy(alpha = alpha),
                    radius = p.radius,
                    center = Offset(x, y)
                )
            }
        }
    }
}
