package com.projectazad.game

import kotlin.math.abs

internal data class TrafficCar(
    var x: Float,
    var z: Float,
    val alongX: Boolean,
    val direction: Float,
    val speed: Float,
    val red: Float,
    val green: Float,
    val blue: Float
)

/** Small streamed traffic population moving along the procedural road grid. */
internal class TrafficController {
    val cars = mutableListOf<TrafficCar>()

    private var initialized = false

    fun update(focusX: Float, focusZ: Float, deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        if (!initialized) {
            val palette = arrayOf(
                floatArrayOf(0.62f, 0.12f, 0.09f),
                floatArrayOf(0.12f, 0.28f, 0.52f),
                floatArrayOf(0.68f, 0.67f, 0.61f),
                floatArrayOf(0.12f, 0.38f, 0.24f),
                floatArrayOf(0.52f, 0.43f, 0.27f),
                floatArrayOf(0.35f, 0.37f, 0.40f),
                floatArrayOf(0.68f, 0.30f, 0.12f),
                floatArrayOf(0.18f, 0.42f, 0.48f)
            )
            for (i in 0 until 8) {
                val alongX = i < 4
                val direction = if (i % 2 == 0) 1f else -1f
                val lane = if (i % 4 < 2) -0.82f else 0.82f
                val distance = (i % 4) * 17f + 8f
                val x = if (alongX) focusX - 35f + distance else focusX + lane
                val z = if (alongX) focusZ + lane else focusZ - 35f + distance
                val color = palette[i]
                cars.add(TrafficCar(x, z, alongX, direction, 4.2f + (i % 3) * 1.1f,
                    color[0], color[1], color[2]))
            }
            initialized = true
        }
        for ((index, car) in cars.withIndex()) {
            if (car.alongX) car.x += car.direction * car.speed * dt
            else car.z += car.direction * car.speed * dt
            val coordinate = if (car.alongX) car.x else car.z
            val center = if (car.alongX) focusX else focusZ
            if (abs(coordinate - center) > 52f) {
                val respawn = center - car.direction * (42f + (index % 3) * 5f)
                if (car.alongX) car.x = respawn else car.z = respawn
            }
        }
    }
}
