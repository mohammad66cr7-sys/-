package com.projectazad.game

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class EnemyState { IDLE, CHASE, ATTACK }

internal data class Enemy(
    var x: Float,
    var z: Float,
    var yawDegrees: Float = 0f,
    var health: Float = GameConfig.ENEMY_HEALTH,
    var attackCooldown: Float = 0f,
    var state: EnemyState = EnemyState.IDLE
) {
    val isDefeated: Boolean get() = health <= 0f
}

/** Lightweight deterministic enemy AI: awareness, pursuit, melee range and cooldown. */
internal class EnemyController {
    val enemies = mutableListOf(
        Enemy(6f, 16f), Enemy(-8f, 23f), Enemy(17f, -6f), Enemy(-18f, -12f)
    )
    var playerHealth: Float = GameConfig.PLAYER_HEALTH
        private set
    var defeatedCount: Int = 0
        private set

    fun update(
        playerX: Float,
        playerZ: Float,
        dtSeconds: Float,
        isBlocked: (Float, Float) -> Boolean = { _, _ -> false }
    ) {
        val dt = dtSeconds.coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        for (enemy in enemies) {
            if (enemy.isDefeated) continue
            enemy.attackCooldown = (enemy.attackCooldown - dt).coerceAtLeast(0f)
            val dx = playerX - enemy.x
            val dz = playerZ - enemy.z
            val distance = sqrt(dx * dx + dz * dz)
            enemy.state = when {
                distance <= GameConfig.ENEMY_ATTACK_RANGE -> EnemyState.ATTACK
                distance <= GameConfig.ENEMY_DETECTION_RANGE -> EnemyState.CHASE
                else -> EnemyState.IDLE
            }
            if (distance > 0.001f && enemy.state != EnemyState.IDLE) {
                enemy.yawDegrees = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            }
            when (enemy.state) {
                EnemyState.CHASE -> {
                    val step = (distance - GameConfig.ENEMY_ATTACK_RANGE * 0.8f)
                        .coerceAtLeast(0f).coerceAtMost(GameConfig.ENEMY_MOVE_SPEED * dt)
                    if (distance > 0.001f) {
                        val dirX = dx / distance
                        val dirZ = dz / distance
                        val nextX = enemy.x + dirX * step
                        val nextZ = enemy.z + dirZ * step
                        if (!isBlocked(nextX, nextZ)) {
                            enemy.x = nextX
                            enemy.z = nextZ
                        } else {
                            // Try either side of the obstacle, then choose the clearer detour.
                            val sideX = -dirZ
                            val sideZ = dirX
                            val leftX = enemy.x + (dirX * 0.25f + sideX * 0.97f) * step
                            val leftZ = enemy.z + (dirZ * 0.25f + sideZ * 0.97f) * step
                            val rightX = enemy.x + (dirX * 0.25f - sideX * 0.97f) * step
                            val rightZ = enemy.z + (dirZ * 0.25f - sideZ * 0.97f) * step
                            when {
                                !isBlocked(leftX, leftZ) -> { enemy.x = leftX; enemy.z = leftZ }
                                !isBlocked(rightX, rightZ) -> { enemy.x = rightX; enemy.z = rightZ }
                            }
                        }
                    }
                }
                EnemyState.ATTACK -> if (enemy.attackCooldown <= 0f) {
                    playerHealth = (playerHealth - GameConfig.ENEMY_ATTACK_DAMAGE).coerceAtLeast(0f)
                    enemy.attackCooldown = GameConfig.ENEMY_ATTACK_INTERVAL
                }
                EnemyState.IDLE -> Unit
            }
        }
    }

    fun restore(saved: List<Enemy>) {
        enemies.clear()
        enemies.addAll(saved.map { it.copy() })
        defeatedCount = enemies.count { it.isDefeated }
    }

    fun restorePlayerHealth(value: Float) { playerHealth = value.coerceIn(0f, GameConfig.PLAYER_HEALTH) }

    fun hitFrom(originX: Float, originZ: Float, yawDegrees: Float, range: Float): Boolean {
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val dirX = sin(yaw).toFloat()
        val dirZ = cos(yaw).toFloat()
        var nearest: Enemy? = null
        var nearestAlong = Float.MAX_VALUE
        for (enemy in enemies) {
            if (enemy.isDefeated) continue
            val dx = enemy.x - originX
            val dz = enemy.z - originZ
            val along = dx * dirX + dz * dirZ
            if (along <= 0f || along > range || along >= nearestAlong) continue
            val side = kotlin.math.abs(dx * dirZ - dz * dirX)
            if (side <= 1.0f + along * 0.025f) {
                nearest = enemy
                nearestAlong = along
            }
        }
        val target = nearest ?: return false
        target.health = (target.health - 50f).coerceAtLeast(0f)
        if (target.isDefeated) defeatedCount++
        return true
    }
}
