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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.jarvis.assistant.data.OrbState
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlin.math.exp
import kotlin.math.sin

/**
 * Spatial 3D Fibonacci dot-sphere orb with volumetric core shading,
 * dual tilted gyro orbital rings, depth-sorted dots, and front specular highlights.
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
    var smoothAlphaScale by remember { mutableFloatStateOf(0.55f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    val projected = remember { Array(FibonacciSphere.POINT_COUNT) { ProjectedPoint(0f, 0f, 0f) } }
    val sortedIndices = remember { IntArray(FibonacciSphere.POINT_COUNT) { it } }

    LaunchedEffect(state, audioLevel, pulseEnabled) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                elapsed += dt

                val targetAudio = if (pulseEnabled) audioLevel.coerceIn(0f, 1f) else 0f
                val damp = (1f - exp(-dt * 12f)).coerceIn(0f, 1f)
                smoothAudio += (targetAudio - smoothAudio) * damp

                val rotYSpeed = when (state) {
                    OrbState.STANDBY -> 0.22f
                    OrbState.LISTENING -> 0.42f
                    OrbState.THINKING -> 1.80f
                    OrbState.SPEAKING -> 0.58f
                }
                rotY += rotYSpeed * dt
                rotX = 0.24f + sin(elapsed * 0.48f) * 0.14f

                val targetRadius = when (state) {
                    OrbState.STANDBY -> 1f + sin(elapsed * 1.25f) * 0.03f
                    OrbState.LISTENING -> 1f + smoothAudio * 0.24f
                    OrbState.THINKING -> 0.80f + sin(elapsed * 3.6f) * 0.04f
                    OrbState.SPEAKING -> 1f + smoothAudio * 0.30f
                }
                val targetDotScale = when (state) {
                    OrbState.STANDBY -> 0.92f
                    OrbState.LISTENING -> 1.04f + smoothAudio * 0.30f
                    OrbState.THINKING -> 0.94f
                    OrbState.SPEAKING -> 1.06f + smoothAudio * 0.65f
                }
                val targetAlpha = when (state) {
                    OrbState.STANDBY -> 0.56f
                    OrbState.LISTENING -> 0.90f + smoothAudio * 0.10f
                    OrbState.THINKING -> 0.95f
                    OrbState.SPEAKING -> 1.0f
                }

                val stateDamp = (1f - exp(-dt * 7.5f)).coerceIn(0f, 1f)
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
        if (frameTick < 0L) return@Canvas

        val minDim = size.minDimension
        val baseRadius = minDim * 0.31f
        val sphereVisualR = baseRadius * smoothRadius * 1.05f
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val center = Offset(centerX, centerY)

        val coreTint = when (state) {
            OrbState.STANDBY -> palette.secondary
            OrbState.LISTENING -> palette.activeAccent
            OrbState.THINKING -> lerp(palette.foreground, palette.activeAccent, 0.45f)
            OrbState.SPEAKING -> lerp(palette.foreground, palette.activeAccent, 0.25f)
        }

        // 1. Volumetric 3D inner glass sphere core
        val lightCenter = Offset(centerX - sphereVisualR * 0.32f, centerY - sphereVisualR * 0.34f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    coreTint.copy(alpha = if (state == OrbState.STANDBY) 0.14f else 0.30f),
                    coreTint.copy(alpha = if (state == OrbState.STANDBY) 0.04f else 0.10f),
                    Color.Transparent
                ),
                center = lightCenter,
                radius = sphereVisualR * 1.38f
            ),
            radius = sphereVisualR * 1.38f,
            center = center
        )

        // 2. Subtle outer back rim for 3D depth
        drawCircle(
            color = coreTint.copy(alpha = if (state == OrbState.STANDBY) 0.14f else 0.24f),
            radius = sphereVisualR * 1.06f,
            center = center,
            style = Stroke(width = 1.4f)
        )

        // 3. Tilted 3D gyro orbital ring (back half)
        val ringSpeed = when (state) {
            OrbState.THINKING -> 58f
            OrbState.SPEAKING -> 30f
            OrbState.LISTENING -> 20f
            OrbState.STANDBY -> 11f
        }
        val ringAngleA = (elapsed * ringSpeed) % 360f
        val ringAngleB = (-elapsed * ringSpeed * 0.72f + 54f) % 360f
        val ovalW = sphereVisualR * 2.52f
        val ovalH = sphereVisualR * 0.78f
        val ovalTopLeft = Offset(centerX - ovalW / 2f, centerY - ovalH / 2f)

        rotate(degrees = 24f + sin(elapsed * 0.55f) * 6f, pivot = center) {
            drawOval(
                color = coreTint.copy(alpha = if (state == OrbState.STANDBY) 0.14f else 0.26f),
                topLeft = ovalTopLeft,
                size = Size(ovalW, ovalH),
                style = Stroke(width = 1.4f)
            )
            drawArc(
                color = coreTint.copy(alpha = if (state == OrbState.STANDBY) 0.42f else 0.85f),
                startAngle = ringAngleA,
                sweepAngle = 74f,
                useCenter = false,
                topLeft = ovalTopLeft,
                size = Size(ovalW, ovalH),
                style = Stroke(width = 2.6f, cap = StrokeCap.Round)
            )
        }

        val ovalW2 = sphereVisualR * 2.26f
        val ovalH2 = sphereVisualR * 0.96f
        val ovalTopLeft2 = Offset(centerX - ovalW2 / 2f, centerY - ovalH2 / 2f)
        rotate(degrees = -34f + sin(elapsed * 0.42f + 1.2f) * 7f, pivot = center) {
            drawOval(
                color = palette.foreground.copy(alpha = if (state == OrbState.STANDBY) 0.08f else 0.15f),
                topLeft = ovalTopLeft2,
                size = Size(ovalW2, ovalH2),
                style = Stroke(width = 1.1f)
            )
            drawArc(
                color = palette.foreground.copy(alpha = if (state == OrbState.STANDBY) 0.30f else 0.68f),
                startAngle = ringAngleB,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = ovalTopLeft2,
                size = Size(ovalW2, ovalH2),
                style = Stroke(width = 2.0f, cap = StrokeCap.Round)
            )
        }

        // 4. Project & depth-sort Fibonacci 3D dot sphere
        FibonacciSphere.projectInto(
            target = projected,
            rotY = rotY,
            rotX = rotX,
            scale = baseRadius,
            spreadFactor = smoothRadius,
            centerX = centerX,
            centerY = centerY
        )

        // Lightweight insertion sort keeps allocation zero while giving crisp back-to-front depth
        for (i in 1 until sortedIndices.size) {
            val keyIdx = sortedIndices[i]
            val keyDepth = projected[keyIdx].depth
            var j = i - 1
            while (j >= 0 && projected[sortedIndices[j]].depth > keyDepth) {
                sortedIndices[j + 1] = sortedIndices[j]
                j--
            }
            sortedIndices[j + 1] = keyIdx
        }

        val baseDot = (minDim / 235f).coerceIn(0.95f, 2.0f)
        val dotBaseColor = if (state == OrbState.STANDBY) palette.secondary else coreTint

        for (k in sortedIndices.indices) {
            val pt = projected[sortedIndices[k]]
            val t = ((pt.depth + 1f) * 0.5f).coerceIn(0f, 1f) // 0 = back, 1 = front
            val radius = (baseDot * (0.55f + 1.55f * t) * smoothDotScale).coerceAtLeast(0.6f)
            val alpha = ((0.14f + 0.86f * t * t) * smoothAlphaScale).coerceIn(0.06f, 1f)
            val color = if (t > 0.72f) lerp(dotBaseColor, palette.foreground, (t - 0.72f) / 0.28f * 0.75f) else dotBaseColor

            drawCircle(
                color = color.copy(alpha = alpha),
                radius = radius,
                center = Offset(pt.x, pt.y)
            )
        }

        // 5. Crisp upper-left glass specular glint
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.foreground.copy(alpha = if (state == OrbState.STANDBY) 0.08f else 0.16f),
                    Color.Transparent
                ),
                center = Offset(centerX - sphereVisualR * 0.30f, centerY - sphereVisualR * 0.32f),
                radius = sphereVisualR * 0.55f
            ),
            radius = sphereVisualR * 0.55f,
            center = Offset(centerX - sphereVisualR * 0.30f, centerY - sphereVisualR * 0.32f)
        )
    }
}
