package com.modernwarfare.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Stage 19 lightweight collision world.
 * Uses expanded axis-aligned building footprints, swept substeps and segment/AABB tests.
 * These are gameplay collision proxies; they are not a replacement for authored mesh colliders.
 */
internal object CollisionWorld {
    private const val WORLD_LIMIT = 48f
    private const val EPSILON = 0.0001f

    data class Position2(val x: Float, val z: Float)

    fun moveActor(x: Float, z: Float, dx: Float, dz: Float, radius: Float): Position2 {
        val safeRadius = radius.coerceIn(0.05f, 1.5f)
        val distance = sqrt(dx * dx + dz * dz)
        val steps = max(1, kotlin.math.ceil(distance / (safeRadius * 0.35f)).toInt())
        val stepX = dx / steps
        val stepZ = dz / steps
        var px = x.coerceIn(-WORLD_LIMIT + safeRadius, WORLD_LIMIT - safeRadius)
        var pz = z.coerceIn(-WORLD_LIMIT + safeRadius, WORLD_LIMIT - safeRadius)

        repeat(steps) {
            val candidateX = (px + stepX).coerceIn(-WORLD_LIMIT + safeRadius, WORLD_LIMIT - safeRadius)
            if (isClear(candidateX, pz, safeRadius)) px = candidateX

            val candidateZ = (pz + stepZ).coerceIn(-WORLD_LIMIT + safeRadius, WORLD_LIMIT - safeRadius)
            if (isClear(px, candidateZ, safeRadius)) pz = candidateZ
        }
        return Position2(px, pz)
    }

    fun isClear(x: Float, z: Float, radius: Float): Boolean =
        CityLayout.buildings.none { building ->
            x > building.x - building.width * 0.5f - radius &&
                x < building.x + building.width * 0.5f + radius &&
                z > building.z - building.depth * 0.5f - radius &&
                z < building.z + building.depth * 0.5f + radius
        }

    /** Nearest 3D ray hit against building proxy boxes, respecting building height. */
    fun rayBlockingDistance(ray: CombatRay, maxDistance: Float): Float? {
        var nearest: Float? = null
        CityLayout.buildings.forEach { b ->
            val hit = rayAabb(
                ray, 0f, b.x - b.width * 0.5f, 0f, b.z - b.depth * 0.5f,
                b.height, b.x + b.width * 0.5f, b.height, b.z + b.depth * 0.5f
            )
            if (hit != null && hit <= maxDistance && (nearest == null || hit < nearest!!)) nearest = hit
        }
        return nearest
    }

    private fun rayAabb(
        ray: CombatRay,
        minY: Float, minX: Float, minZ: Float,
        maxY: Float, maxX: Float, maxZ: Float
    ): Float? {
        var low = 0f
        var high = Float.POSITIVE_INFINITY
        val o = ray.origin
        val d = ray.normalizedDirection
        fun axis(origin: Float, direction: Float, minimum: Float, maximum: Float): Boolean {
            if (abs(direction) < EPSILON) return origin in minimum..maximum
            val a = (minimum - origin) / direction
            val b = (maximum - origin) / direction
            low = max(low, min(a, b))
            high = min(high, max(a, b))
            return low <= high
        }
        if (!axis(o.x, d.x, minX, maxX)) return null
        if (!axis(o.y, d.y, minY, maxY)) return null
        if (!axis(o.z, d.z, minZ, maxZ)) return null
        return when {
            low >= 0f -> low
            high >= 0f -> high
            else -> null
        }
    }

    /** Returns true when the open segment intersects any building footprint. */
    fun segmentBlocked(
        startX: Float, startZ: Float, endX: Float, endZ: Float, padding: Float = 0f
    ): Boolean = CityLayout.buildings.any { b ->
        segmentIntersectsAabb(
            startX, startZ, endX, endZ,
            b.x - b.width * 0.5f - padding, b.z - b.depth * 0.5f - padding,
            b.x + b.width * 0.5f + padding, b.z + b.depth * 0.5f + padding
        )
    }

    /**
     * Prevents third-person camera clipping by shortening its boom before the first
     * building footprint. The result stays between pivot and requested camera point.
     */
    fun safeCameraPosition(
        pivotX: Float, pivotZ: Float, desiredX: Float, desiredZ: Float, padding: Float = 0.24f
    ): Position2 {
        var nearest = 1f
        CityLayout.buildings.forEach { b ->
            val hit = segmentEntryFraction(
                pivotX, pivotZ, desiredX, desiredZ,
                b.x - b.width * 0.5f - padding, b.z - b.depth * 0.5f - padding,
                b.x + b.width * 0.5f + padding, b.z + b.depth * 0.5f + padding
            )
            if (hit != null && hit < nearest) nearest = hit
        }
        val fraction = if (nearest < 1f) (nearest - 0.025f).coerceAtLeast(0.08f) else 1f
        return Position2(
            pivotX + (desiredX - pivotX) * fraction,
            pivotZ + (desiredZ - pivotZ) * fraction
        )
    }

    private fun segmentIntersectsAabb(
        x0: Float, z0: Float, x1: Float, z1: Float,
        minX: Float, minZ: Float, maxX: Float, maxZ: Float
    ): Boolean = segmentEntryFraction(x0, z0, x1, z1, minX, minZ, maxX, maxZ) != null

    private fun segmentEntryFraction(
        x0: Float, z0: Float, x1: Float, z1: Float,
        minX: Float, minZ: Float, maxX: Float, maxZ: Float
    ): Float? {
        var tMin = 0f
        var tMax = 1f
        val dx = x1 - x0
        val dz = z1 - z0

        if (abs(dx) < EPSILON) {
            if (x0 < minX || x0 > maxX) return null
        } else {
            val a = (minX - x0) / dx
            val b = (maxX - x0) / dx
            tMin = max(tMin, min(a, b))
            tMax = min(tMax, max(a, b))
            if (tMin > tMax) return null
        }

        if (abs(dz) < EPSILON) {
            if (z0 < minZ || z0 > maxZ) return null
        } else {
            val a = (minZ - z0) / dz
            val b = (maxZ - z0) / dz
            tMin = max(tMin, min(a, b))
            tMax = min(tMax, max(a, b))
            if (tMin > tMax) return null
        }
        return tMin.takeIf { it in 0f..1f }
    }
}
