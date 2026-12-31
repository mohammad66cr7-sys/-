package com.projectazad.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class CombatTarget(
    val x: Float,
    val z: Float,
    var health: Float = GameConfig.COMBAT_TARGET_HEALTH
) {
    val isDefeated: Boolean get() = health <= 0f
}

/**
 * Simple arcade hit detection against practice targets in the prototype city.
 * A shot checks range and a narrow forward cone in the horizontal plane.
 */
internal class CombatController {
    val targets = mutableListOf(
        CombatTarget(0f, 18f),
        CombatTarget(0f, -15f),
        CombatTarget(12f, -25f),
        CombatTarget(-13f, -31f),
        CombatTarget(22f, 8f)
    )
    var totalHits = 0
        private set
    var defeatedCount = 0
        private set

    fun saveToken(): String = targets.joinToString(",") { it.health.toString() } + ":" + totalHits

    fun restoreToken(token: String) {
        val parts = token.split(':')
        val healthValues = parts.getOrNull(0)?.split(',') ?: emptyList()
        for (i in targets.indices) targets[i].health = (healthValues.getOrNull(i)?.toFloatOrNull() ?: GameConfig.COMBAT_TARGET_HEALTH).coerceIn(0f, GameConfig.COMBAT_TARGET_HEALTH)
        totalHits = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        defeatedCount = targets.count { it.isDefeated }
    }

    fun fire(originX: Float, originZ: Float, yawDegrees: Float, range: Float) {
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val directionX = sin(yaw).toFloat()
        val directionZ = cos(yaw).toFloat()
        var best: CombatTarget? = null
        var bestAlong = Float.MAX_VALUE

        for (target in targets) {
            if (target.isDefeated) continue
            val dx = target.x - originX
            val dz = target.z - originZ
            val along = dx * directionX + dz * directionZ
            if (along <= 0f || along > range || along >= bestAlong) continue
            val perpendicular = abs(dx * directionZ - dz * directionX)
            if (perpendicular <= 1.25f + along * 0.035f) {
                best = target
                bestAlong = along
            }
        }

        if (best != null) {
            val wasDefeated = best.isDefeated
            best.health = (best.health - 50f).coerceAtLeast(0f)
            totalHits += 1
            if (!wasDefeated && best.isDefeated) defeatedCount += 1
        }
    }
}
