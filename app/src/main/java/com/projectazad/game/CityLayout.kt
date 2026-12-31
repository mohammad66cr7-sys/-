package com.projectazad.game

import kotlin.math.abs
import kotlin.math.floor

/**
 * Single source of truth for procedural building placement and collision.
 * Rendering, player movement and camera collision use the same deterministic
 * bounds so invisible walls and camera clipping do not drift from the map.
 */
internal object CityLayout {
    data class Building(
        val centerX: Float,
        val centerZ: Float,
        val width: Float,
        val depth: Float,
        val height: Float
    )

    fun building(gridX: Int, gridZ: Int, lot: Int): Building {
        val seed = (gridX * 73856093) xor (gridZ * 19349663) xor (lot * 83492791)
        val variant = abs(seed % 5)
        return Building(
            gridX * GameConfig.CITY_BLOCK_SIZE +
                if (lot % 2 == 0) -9.2f else 9.2f,
            gridZ * GameConfig.CITY_BLOCK_SIZE +
                if (lot < 2) -9.2f else 9.2f,
            6.8f + (variant % 2) * 0.7f,
            6.8f,
            4.5f + variant * 1.45f
        )
    }

    fun isInsideBuilding(x: Float, y: Float, z: Float, clearance: Float): Boolean {
        val block = GameConfig.CITY_BLOCK_SIZE
        val gridX = floor(x / block).toInt()
        val gridZ = floor(z / block).toInt()
        for (gx in gridX - 1..gridX + 1) {
            for (gz in gridZ - 1..gridZ + 1) {
                for (lot in 0..3) {
                    val b = building(gx, gz, lot)
                    // Include the visible plinth/parapet overhang in the collision
                    // footprint so the player and camera cannot clip its edges.
                    if (y >= -0.55f && y <= b.height + 0.24f + clearance &&
                        abs(x - b.centerX) < (b.width + 0.48f) * 0.5f + clearance &&
                        abs(z - b.centerZ) < (b.depth + 0.48f) * 0.5f + clearance
                    ) return true
                }
            }
        }
        return false
    }
}
