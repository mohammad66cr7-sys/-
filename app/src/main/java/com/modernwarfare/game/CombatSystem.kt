package com.modernwarfare.game

import kotlin.math.sqrt

/** Minimal immutable vector used by the deterministic hitscan combat layer. */
data class CombatVec3(val x: Float, val y: Float, val z: Float) {
    init { require(x.isFinite() && y.isFinite() && z.isFinite()) }

    operator fun plus(other: CombatVec3) = CombatVec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: CombatVec3) = CombatVec3(x - other.x, y - other.y, z - other.z)
    operator fun times(scale: Float) = CombatVec3(x * scale, y * scale, z * scale)
    fun dot(other: CombatVec3): Float = x * other.x + y * other.y + z * other.z
    fun length(): Float = sqrt(dot(this))
    fun normalized(): CombatVec3 {
        val length = length()
        require(length > 0.00001f) { "Direction must not be zero" }
        return this * (1f / length)
    }
}

data class CombatRay(val origin: CombatVec3, val direction: CombatVec3) {
    val normalizedDirection: CombatVec3 = direction.normalized()
    fun pointAt(distance: Float): CombatVec3 {
        require(distance >= 0f && distance.isFinite())
        return origin + normalizedDirection * distance
    }
}

/** A target is represented by a collision sphere until authored collision meshes are integrated. */
class CombatTarget(
    val id: String,
    center: CombatVec3,
    val radius: Float,
    maxHealth: Float,
    armor: Float = 0f
) {
    var center: CombatVec3 = center
        private set
    var health: Float = maxHealth
        private set
    val maxHealth: Float = maxHealth
    val armor: Float = armor
    val isAlive: Boolean get() = health > 0f

    init {
        require(id.isNotBlank())
        require(radius > 0f && radius.isFinite())
        require(maxHealth > 0f && maxHealth.isFinite())
        require(armor >= 0f && armor.isFinite())
    }

    internal fun moveTo(position: CombatVec3) { center = position }

    internal fun applyDamage(amount: Float): Float {
        if (!isAlive || amount <= 0f) return 0f
        val applied = minOf(health, amount)
        health = (health - applied).coerceAtLeast(0f)
        return applied
    }
}

/** Optional world geometry can block a hitscan ray before it reaches a target. */
fun interface CombatOccluder {
    /** Return nearest blocking distance, or null when this ray is not blocked. */
    fun blockingDistance(ray: CombatRay, maxDistance: Float): Float?
}

data class CombatConfig(
    val damage: Float = 25f,
    val maxRange: Float = 120f,
    val armorEffectiveness: Float = 0.65f
) {
    init {
        require(damage > 0f && damage.isFinite())
        require(maxRange > 0f && maxRange.isFinite())
        require(armorEffectiveness in 0f..1f)
    }
}

sealed class CombatResult {
    data class Hit(val targetId: String, val distance: Float, val damage: Float, val remainingHealth: Float) : CombatResult()
    data class Blocked(val distance: Float) : CombatResult()
    data class Miss(val reason: String) : CombatResult()
    data class Rejected(val event: WeaponEvent) : CombatResult()
}

/**
 * Stage 6 foundation: weapon-triggered, nearest-target hitscan resolution.
 * Collision spheres and optional occluders are temporary gameplay primitives;
 * this is not yet connected to rendered weapons, Android touch input, or physics meshes.
 */
class CombatController(
    private val weapon: WeaponController,
    private val config: CombatConfig = CombatConfig()
) {
    fun fire(
        ray: CombatRay,
        targets: List<CombatTarget>,
        occluders: List<CombatOccluder> = emptyList()
    ): CombatResult {
        val event = weapon.fire()
        if (event !is WeaponEvent.ShotFired) return CombatResult.Rejected(event)

        val blockerDistance = occluders.mapNotNull { it.blockingDistance(ray, config.maxRange) }
            .filter { it.isFinite() && it >= 0f && it <= config.maxRange }
            .minOrNull()

        var nearestTarget: CombatTarget? = null
        var nearestDistance = Float.POSITIVE_INFINITY
        for (target in targets) {
            if (!target.isAlive) continue
            val distance = intersectSphere(ray, target.center, target.radius) ?: continue
            if (distance <= config.maxRange && distance < nearestDistance) {
                nearestTarget = target
                nearestDistance = distance
            }
        }

        if (blockerDistance != null && blockerDistance < nearestDistance) {
            return CombatResult.Blocked(blockerDistance)
        }
        val target = nearestTarget ?: return CombatResult.Miss("No target in range")
        val effectiveDamage = config.damage * (1f - target.armor * config.armorEffectiveness / 100f)
        val applied = target.applyDamage(effectiveDamage.coerceAtLeast(0f))
        return CombatResult.Hit(target.id, nearestDistance, applied, target.health)
    }

    private fun intersectSphere(ray: CombatRay, center: CombatVec3, radius: Float): Float? {
        val offset = ray.origin - center
        val b = offset.dot(ray.normalizedDirection)
        val c = offset.dot(offset) - radius * radius
        val discriminant = b * b - c
        if (discriminant < 0f) return null
        val root = sqrt(discriminant)
        val near = -b - root
        val far = -b + root
        return when {
            near >= 0f -> near
            far >= 0f -> far
            else -> null
        }
    }
}
