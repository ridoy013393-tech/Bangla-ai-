package com.jarvis.assistant.ui.orb

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class SpherePoint(val x: Float, val y: Float, val z: Float)

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val depth: Float // -1f (back) to +1f (front)
)

/**
 * Generates 700 evenly spaced points on a unit sphere using the Fibonacci golden angle
 * and projects 3D coordinates to 2D with perspective.
 */
object FibonacciSphere {
    const val POINT_COUNT = 700
    private val GOLDEN_ANGLE = PI * (3.0 - sqrt(5.0))

    val points: List<SpherePoint> = List(POINT_COUNT) { i ->
        val y = 1.0 - (i.toDouble() / (POINT_COUNT - 1).toDouble()) * 2.0
        val radius = sqrt((1.0 - y * y).coerceAtLeast(0.0))
        val theta = GOLDEN_ANGLE * i.toDouble()
        val x = cos(theta) * radius
        val z = sin(theta) * radius
        SpherePoint(x.toFloat(), y.toFloat(), z.toFloat())
    }

    fun projectInto(
        target: Array<ProjectedPoint>,
        rotY: Float,
        rotX: Float,
        scale: Float,
        spreadFactor: Float,
        centerX: Float,
        centerY: Float
    ) {
        val cosY = cos(rotY)
        val sinY = sin(rotY)
        val cosX = cos(rotX)
        val sinX = sin(rotX)

        for (i in points.indices) {
            val p = points[i]
            val sx = p.x * spreadFactor
            val sy = p.y * spreadFactor
            val sz = p.z * spreadFactor

            // Rotate around Y axis
            val x1 = sx * cosY + sz * sinY
            val z1 = -sx * sinY + sz * cosY

            // Rotate around X axis
            val y2 = sy * cosX - z1 * sinX
            val z2 = sy * sinX + z1 * cosX

            val perspective = 2.8f / (2.8f - z2 * 0.6f)
            val px = centerX + x1 * scale * perspective
            val py = centerY + y2 * scale * perspective
            val depth = (z2 / spreadFactor.coerceAtLeast(0.01f)).coerceIn(-1f, 1f)
            target[i] = ProjectedPoint(px, py, depth)
        }
    }
}
