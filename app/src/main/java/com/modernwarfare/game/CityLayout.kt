package com.modernwarfare.game

/** Deterministic layout data for the first connected district of the war-damaged city. */
internal object CityLayout {
    data class Building(
        val x: Float, val z: Float, val width: Float, val depth: Float,
        val height: Float, val floors: Int, val style: Int
    )

    data class Road(val x: Float, val z: Float, val width: Float, val length: Float)

    val roads = listOf(
        Road(0f, -10f, 10f, 82f),
        Road(-20f, -8f, 82f, 9f),
        Road(20f, -8f, 82f, 9f)
    )

    val buildings = listOf(
        Building(-10.2f, -27f, 7.0f, 9.0f, 13f, 4, 0),
        Building(10.4f, -27f, 7.5f, 9.5f, 10f, 3, 1),
        Building(-10.2f, -13f, 7.2f, 8.0f, 9f, 3, 2),
        Building(10.4f, -13f, 7.4f, 8.0f, 15f, 5, 0),
        Building(-10.2f, 2f, 7.1f, 9.0f, 12f, 4, 1),
        Building(10.4f, 2f, 7.3f, 9.0f, 11f, 4, 2),
        Building(-10.2f, 17f, 7.4f, 9.0f, 8f, 2, 2),
        Building(10.4f, 17f, 7.5f, 9.0f, 14f, 5, 1),
        Building(-10.2f, 32f, 7.0f, 9.0f, 16f, 5, 0),
        Building(10.4f, 32f, 7.2f, 9.0f, 10f, 3, 2)
    )

    fun validate(): Boolean {
        // Keep building footprints clear of the avenue and both sidewalk bands.
        return buildings.all { kotlin.math.abs(it.x) - it.width * 0.5f >= 6.5f } &&
            buildings.all { it.width > 0f && it.depth > 0f && it.height > 0f && it.floors > 0 }
    }
}
