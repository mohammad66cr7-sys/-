package com.modernwarfare.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.roundToInt
import java.util.PriorityQueue

/**
 * Stage 19 lightweight collision world.
 * Uses expanded axis-aligned building footprints, swept substeps and segment/AABB tests.
 * These are gameplay collision proxies; they are not a replacement for authored mesh colliders.
 */
internal object CollisionWorld {
    private const val WORLD_LIMIT = 48f
    private const val EPSILON = 0.0001f

    data class Position2(val x: Float, val z: Float)
    private data class SearchNode(val x: Int, val z: Int, val cost: Float, val score: Float)

    /**
     * Grid A* fallback for enemy movement when a direct corridor is blocked.
     * Returns the first safe waypoint, keeping the existing lightweight controller.
     */
    fun nextWaypoint(
        startX: Float, startZ: Float, goalX: Float, goalZ: Float, radius: Float
    ): Position2? {
        if (goalX !in -WORLD_LIMIT..WORLD_LIMIT || goalZ !in -WORLD_LIMIT..WORLD_LIMIT) return null
        if (!segmentBlocked(startX, startZ, goalX, goalZ, radius)) return Position2(goalX, goalZ)

        val size = 97
        fun grid(value: Float) = (value + WORLD_LIMIT).roundToInt().coerceIn(0, size - 1)
        fun world(value: Int) = value.toFloat() - WORLD_LIMIT
        val sx = grid(startX)
        val sz = grid(startZ)
        val gx = grid(goalX)
        val gz = grid(goalZ)
        fun index(x: Int, z: Int) = x * size + z
        fun clear(x: Int, z: Int) = isClear(world(x), world(z), radius)

        if (!clear(sx, sz)) return null
        var goalXGrid = gx
        var goalZGrid = gz
        if (!clear(goalXGrid, goalZGrid)) {
            var found = false
            for (ring in 1..4) {
                for (dx in -ring..ring) for (dz in -ring..ring) {
                    val x = gx + dx
                    val z = gz + dz
                    if (x in 0 until size && z in 0 until size &&
                        clear(x, z) && (dx * dx + dz * dz) <= ring * ring) {
                        goalXGrid = x
                        goalZGrid = z
                        found = true
                        break
                    }
                }
                if (found) break
            }
            if (!found) return null
        }

        val scores = Array(size) { FloatArray(size) { Float.POSITIVE_INFINITY } }
        val parents = IntArray(size * size) { -1 }
        val closed = BooleanArray(size * size)
        val open = PriorityQueue<SearchNode>(compareBy { it.score })
        fun heuristic(x: Int, z: Int): Float {
            val dx = abs(x - goalXGrid).toFloat()
            val dz = abs(z - goalZGrid).toFloat()
            return max(dx, dz) + (sqrt(2f) - 1f) * min(dx, dz)
        }
        scores[sx][sz] = 0f
        open.add(SearchNode(sx, sz, 0f, heuristic(sx, sz)))
        val directions = arrayOf(
            intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
            intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
        )
        var expanded = 0
        while (open.isNotEmpty() && expanded < 12000) {
            val current = open.poll()
            if (closed[index(current.x, current.z)]) continue
            if (current.x == goalXGrid && current.z == goalZGrid) {
                var cursor = index(goalXGrid, goalZGrid)
                var previous = parents[cursor]
                while (previous >= 0 && previous != index(sx, sz)) {
                    cursor = previous
                    previous = parents[cursor]
                }
                val waypointX = cursor / size
                val waypointZ = cursor % size
                return Position2(world(waypointX), world(waypointZ))
            }
            closed[index(current.x, current.z)] = true
            expanded++
            for (direction in directions) {
                val nx = current.x + direction[0]
                val nz = current.z + direction[1]
                if (nx !in 0 until size || nz !in 0 until size ||
                    closed[index(nx, nz)] || !clear(nx, nz)) continue
                if (direction[0] != 0 && direction[1] != 0 &&
                    (!clear(current.x + direction[0], current.z) ||
                     !clear(current.x, current.z + direction[1]))) continue
                val stepCost = if (direction[0] != 0 && direction[1] != 0) 1.4142135f else 1f
                val nextCost = current.cost + stepCost
                if (nextCost < scores[nx][nz]) {
                    scores[nx][nz] = nextCost
                    parents[index(nx, nz)] = index(current.x, current.z)
                    open.add(SearchNode(nx, nz, nextCost, nextCost + heuristic(nx, nz)))
                }
            }
        }
        return null
    }

    fun moveActor(x: Float, z: Float, dx: Float, dz: Float, radius: Float): Position2 {
        val safeRadius = radius.coerceIn(0.05f, 1.5f)
        val distance = sqrt(dx * dx + dz * dz)
        val steps = max(1, kotlin.math.ceil(distance / (safeRadius * 0.35f)).toInt())
        val stepX = dx / steps
        val stepZ = dz / steps
        var px = x.coerceIn(-WORLD_LIMIT + safeRadius, WORLD_LIMIT - safeRadius)
        var pz = z.coerceIn(-WORLD_LIMIT + safeRadius, WORLD_LIMIT - safeRadius)
        if (!isClear(px, pz, safeRadius)) {
            var relocated = false
            for (ring in 1..40) {
                val offset = ring * 0.25f
                for (sample in -ring..ring) {
                    val candidates = arrayOf(
                        Position2(px + sample * 0.25f, pz - offset),
                        Position2(px + sample * 0.25f, pz + offset),
                        Position2(px - offset, pz + sample * 0.25f),
                        Position2(px + offset, pz + sample * 0.25f)
                    )
                    val free = candidates.firstOrNull {
                        it.x in -WORLD_LIMIT + safeRadius..WORLD_LIMIT - safeRadius &&
                            it.z in -WORLD_LIMIT + safeRadius..WORLD_LIMIT - safeRadius &&
                            isClear(it.x, it.z, safeRadius)
                    }
                    if (free != null) {
                        px = free.x
                        pz = free.z
                        relocated = true
                        break
                    }
                }
                if (relocated) break
            }
        }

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
                ray, b.x - b.width * 0.5f, 0f, b.z - b.depth * 0.5f,
                b.x + b.width * 0.5f, b.height, b.z + b.depth * 0.5f
            )
            if (hit != null && hit <= maxDistance && (nearest == null || hit < nearest!!)) nearest = hit
        }
        return nearest
    }

    private fun rayAabb(
        ray: CombatRay,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float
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
