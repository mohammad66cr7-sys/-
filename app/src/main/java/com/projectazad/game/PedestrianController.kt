package com.projectazad.game

import kotlin.math.abs

internal data class PedestrianAgent(
    var x: Float,
    var z: Float,
    val alongX: Boolean,
    val direction: Float,
    val speed: Float,
    val red: Float,
    val green: Float,
    val blue: Float,
    var phase: Float = 0f
)

/** Procedural sidewalk walkers with simple continuous local movement. */
internal class PedestrianController {
    val people = mutableListOf<PedestrianAgent>()
    private var initialized = false

    fun update(focusX: Float, focusZ: Float, deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        if (!initialized) {
            val colors = arrayOf(
                floatArrayOf(0.12f, 0.25f, 0.62f),
                floatArrayOf(0.55f, 0.16f, 0.12f),
                floatArrayOf(0.18f, 0.42f, 0.25f),
                floatArrayOf(0.48f, 0.30f, 0.58f),
                floatArrayOf(0.65f, 0.43f, 0.16f),
                floatArrayOf(0.16f, 0.40f, 0.48f),
                floatArrayOf(0.48f, 0.48f, 0.50f),
                floatArrayOf(0.62f, 0.25f, 0.32f),
                floatArrayOf(0.22f, 0.32f, 0.38f),
                floatArrayOf(0.52f, 0.52f, 0.25f)
            )
            for (i in 0 until 10) {
                val alongX = i % 2 == 0
                val direction = if (i % 3 == 0) -1f else 1f
                val side = if (i % 4 < 2) -1f else 1f
                val offset = side * 3.85f
                val distance = (i - 5) * 8.0f
                val x = if (alongX) focusX + distance else focusX + offset
                val z = if (alongX) focusZ + offset else focusZ + distance
                val color = colors[i]
                people.add(PedestrianAgent(x, z, alongX, direction, 0.65f + (i % 3) * 0.18f,
                    color[0], color[1], color[2], i * 0.7f))
            }
            initialized = true
        }
        for (person in people) {
            val movement = person.direction * person.speed * dt
            if (person.alongX) person.x += movement else person.z += movement
            person.phase += dt * (5.5f + person.speed)
            val coordinate = if (person.alongX) person.x else person.z
            val center = if (person.alongX) focusX else focusZ
            if (abs(coordinate - center) > 48f) {
                val respawn = center - person.direction * 38f
                if (person.alongX) person.x = respawn else person.z = respawn
            }
        }
    }
}
