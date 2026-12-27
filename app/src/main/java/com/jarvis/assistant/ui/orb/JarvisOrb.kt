package com.jarvis.assistant.ui.orb

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.jarvis.assistant.data.OrbState
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlin.math.sin

/**
 * Native Jetpack Compose 3D Fibonacci dot-sphere orb.
 * Strictly crisp drawCircle dots: no glow, no blur, no gradients, no colors.
 */
@Composable
fun JarvisOrb(
    state: OrbState,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    pulseEnabled: Boolean = true,
    contentDescriptionText: String = "Jarvis voice orb"
) {
    val palette = LocalJarvisPalette.current

    var rotY by remember { mutableFloatStateOf(0f) }
    var rotX by remember { mutableFloatStateOf(0.28f) }
    var elapsed by remember { mutableFloatStateOf(0f) }
    var smoothAudio by remember { mutableFloatStateOf(0f) }
    var smoothRadius by remember { mutableFloatStateOf(1f) }
    var smoothDotScale by remember { mutableFloatStateOf(1f) }
    var smoothAlphaScale by remember { mutableFloatStateOf(0.42f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    val projected = remember { Array(FibonacciSphere.POINT_COUNT) { ProjectedPoint(0f, 0f, 0f) } }

    LaunchedEffect(state, audioLevel, pulseEnabled) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                elapsed += dt

                val targetAudio = if (pulseEnabled) audioLevel.coerceIn(0f, 1f) else 0f
                val damp = (1f - kotlin.math.exp(-dt * 12f)).coerceIn(0f, 1f)
                smoothAudio += (targetAudio - smoothAudio) * damp

                val rotYSpeed = when (state) {
                    OrbState.STANDBY -> 0.16f
                    OrbState.LISTENING -> 0.34f
                    OrbState.THINKING -> 1.65f
                    OrbState.SPEAKING -> 0.45f
                }
                rotY += rotYSpeed * dt
                rotX = 0.25f + sin(elapsed * 0.45f) * 0.12f

                val targetRadius = when (state) {
                    OrbState.STANDBY -> 1f + sin(elapsed * 1.15f) * 0.025f
                    OrbState.LISTENING -> 1f + smoothAudio * 0.28f
                    OrbState.THINKING -> 0.72f
                    OrbState.SPEAKING -> 1f + smoothAudio * 0.36f
                }
                val targetDotScale = when (state) {
                    OrbState.STANDBY -> 0.90f
                    OrbState.LISTENING -> 1.0f + smoothAudio * 0.35f
                    OrbState.THINKING -> 0.85f
                    OrbState.SPEAKING -> 1.0f + smoothAudio * 0.80f
                }
                val targetAlpha = when (state) {
                    OrbState.STANDBY -> 0.42f
                    OrbState.LISTENING -> 0.85f + smoothAudio * 0.15f
                    OrbState.THINKING -> 0.90f
                    OrbState.SPEAKING -> 1.0f
                }

                val stateDamp = (1f - kotlin.math.exp(-dt * 7f)).coerceIn(0f, 1f)
                smoothRadius += (targetRadius - smoothRadius) * stateDamp
                smoothDotScale += (targetDotScale - smoothDotScale) * stateDamp
                smoothAlphaScale += (targetAlpha - smoothAlphaScale) * stateDamp
                frameTick = nanos
            }
        }
    }

    Canvas(
        modifier = modifier.semantics {
            contentDescription = contentDescriptionText
        }
    ) {
        // Reading frameTick triggers draw invalidation on every animation frame
        if (frameTick < 0L) return@Canvas

        val minDim = size.minDimension
        val baseRadius = minDim * 0.33f
        val centerX = size.width / 2f
        val centerY = size.height / 2f

        val spread = if (state == OrbState.LISTENING) {
            smoothRadius
        } else {
            smoothRadius
        }

        FibonacciSphere.projectInto(
            target = projected,
            rotY = rotY,
            rotX = rotX,
            scale = baseRadius,
            spreadFactor = spread,
            centerX = centerX,
            centerY = centerY
        )

        val dotColor = if (state == OrbState.STANDBY) palette.secondary else palette.foreground
        val baseDot = (minDim / 260f).coerceIn(0.8f, 1.8f)

        for (i in projected.indices) {
            val pt = projected[i]
            val t = ((pt.depth + 1f) * 0.5f).coerceIn(0f, 1f) // 0 back, 1 front
            val radius = (baseDot * (0.65f + 1.35f * t) * smoothDotScale).coerceAtLeast(0.6f)
            val alpha = ((0.18f + 0.82f * t) * smoothAlphaScale).coerceIn(0.08f, 1f)

            drawCircle(
                color = dotColor.copy(alpha = alpha),
                radius = radius,
                center = Offset(pt.x, pt.y)
            )
        }
    }
}
