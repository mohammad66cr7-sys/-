package com.modernwarfare.game

import kotlin.math.max
import kotlin.math.min

enum class EnemyState {
    PATROLLING, INVESTIGATING, ENGAGING, SEEKING_COVER, IN_COVER, RETREATING, DEAD
}

data class EnemyCoverPoint(val id: String, val position: CombatVec3, val protection: Float = 1f) {
    init {
        require(id.isNotBlank())
        require(protection in 0f..1f)
    }
}

data class EnemyAiConfig(
    val sightRange: Float = 38f,
    val hearingRange: Float = 16f,
    val preferredCombatRange: Float = 18f,
    val retreatHealthRatio: Float = 0.22f,
    val coverHealthRatio: Float = 0.62f,
    val loseSightSeconds: Float = 4f,
    val investigateSeconds: Float = 7f,
    val fireIntervalSeconds: Float = 1.15f,
    val movementSpeed: Float = 3.2f
) {
    init {
        require(sightRange > 0f && hearingRange >= 0f)
        require(preferredCombatRange > 0f)
        require(retreatHealthRatio in 0f..1f && coverHealthRatio in 0f..1f)
        require(loseSightSeconds > 0f && investigateSeconds > 0f)
        require(fireIntervalSeconds > 0f && movementSpeed > 0f)
    }
}

/** Navigation is supplied by the future world-navmesh implementation. */
fun interface EnemyNavigation {
    fun isReachable(from: CombatVec3, destination: CombatVec3): Boolean
}

data class EnemyAiInput(
    val deltaSeconds: Float,
    val playerPosition: CombatVec3,
    val playerVisible: Boolean,
    val playerMadeNoise: Boolean = false,
    val healthRatio: Float = 1f,
    val hasAmmo: Boolean = true,
    val alive: Boolean = true
) {
    init {
        require(deltaSeconds >= 0f && deltaSeconds.isFinite())
        require(healthRatio in 0f..1f)
    }
}

data class EnemyAiDecision(
    val state: EnemyState,
    val movementTarget: CombatVec3?,
    val shouldFire: Boolean,
    val shouldReload: Boolean,
    val shouldUseCover: Boolean,
    val lookAt: CombatVec3,
    val targetId: String?
)

/**
 * Stage 7: deterministic enemy decision state machine.
 * It emits decisions only; movement, navmesh pathfinding, animation, weapons,
 * and world collision are intentionally handled by later integration layers.
 */
class EnemyAiController(
    val id: String,
    private val patrolPoints: List<CombatVec3>,
    private val coverPoints: List<EnemyCoverPoint>,
    private val navigation: EnemyNavigation,
    private val config: EnemyAiConfig = EnemyAiConfig()
) {
    var position: CombatVec3
        private set
    var state: EnemyState = EnemyState.PATROLLING
        private set

    private var patrolIndex = 0
    private var lastKnownPlayer: CombatVec3? = null
    private var lostSightTime = 0f
    private var investigateTime = 0f
    private var fireCooldown = 0f
    private var selectedCover: EnemyCoverPoint? = null

    init {
        require(id.isNotBlank())
        require(patrolPoints.isNotEmpty()) { "At least one patrol point is required" }
        position = patrolPoints.first()
    }

    fun advanceToward(\n        destination: CombatVec3, deltaSeconds: Float, speed: Float = config.movementSpeed,\n        resolveMovement: ((CombatVec3, Float, Float) -> CombatVec3)? = null\n    ) {
        if (state == EnemyState.DEAD) return
        val delta = destination - position
        val distance = delta.length()
        if (distance <= 0.0001f) return
        val step = (speed.coerceAtLeast(0f) * deltaSeconds.coerceIn(0f, 0.1f)).coerceAtMost(distance)
        val direction = delta.normalized()
        position = resolveMovement?.invoke(position, direction.x * step, direction.z * step)
            ?: (position + direction * step)
    }

    fun update(input: EnemyAiInput): EnemyAiDecision {
        if (!input.alive) {
            state = EnemyState.DEAD
            return decision(null, false, false, false, input.playerPosition)
        }
        if (state == EnemyState.DEAD) {
            return decision(null, false, false, false, input.playerPosition)
        }

        fireCooldown = max(0f, fireCooldown - input.deltaSeconds)
        val distance = (input.playerPosition - position).length()
        val canSee = input.playerVisible && distance <= config.sightRange

        if (canSee) {
            lastKnownPlayer = input.playerPosition
            lostSightTime = 0f
        } else {
            lostSightTime += input.deltaSeconds
        }

        if (!canSee && input.playerMadeNoise && distance <= config.hearingRange) {
            lastKnownPlayer = input.playerPosition
            investigateTime = config.investigateSeconds
            if (state == EnemyState.PATROLLING) state = EnemyState.INVESTIGATING
        }

        if (input.healthRatio <= config.retreatHealthRatio) {
            state = EnemyState.RETREATING
        } else if (canSee && input.healthRatio <= config.coverHealthRatio) {
            val cover = chooseCover()
            if (cover != null) {
                selectedCover = cover
                state = if (near(position, cover.position, 1.1f)) EnemyState.IN_COVER else EnemyState.SEEKING_COVER
            } else {
                state = EnemyState.ENGAGING
            }
        } else if (canSee) {
            state = EnemyState.ENGAGING
        } else if (state == EnemyState.ENGAGING && lostSightTime >= config.loseSightSeconds) {
            state = EnemyState.INVESTIGATING
            investigateTime = config.investigateSeconds
        }

        var movementTarget: CombatVec3? = null
        var shouldFire = false
        var shouldReload = false
        var shouldUseCover = false
        val lookAt = lastKnownPlayer ?: input.playerPosition

        when (state) {
            EnemyState.PATROLLING -> {
                val patrol = patrolPoints[patrolIndex]
                movementTarget = patrol
                if (near(position, patrol, 1f)) patrolIndex = (patrolIndex + 1) % patrolPoints.size
            }
            EnemyState.INVESTIGATING -> {
                movementTarget = lastKnownPlayer
                investigateTime = max(0f, investigateTime - input.deltaSeconds)
                if (investigateTime <= 0f && lostSightTime >= config.loseSightSeconds) {
                    state = EnemyState.PATROLLING
                    lastKnownPlayer = null
                }
            }
            EnemyState.ENGAGING -> {
                if (distance > config.preferredCombatRange) movementTarget = input.playerPosition
                shouldReload = !input.hasAmmo
                shouldFire = canSee && input.hasAmmo && fireCooldown <= 0f
                if (shouldFire) fireCooldown = config.fireIntervalSeconds
            }
            EnemyState.SEEKING_COVER -> {
                movementTarget = selectedCover?.position
                shouldUseCover = true
                if (selectedCover?.let { near(position, it.position, 1.1f) } == true) {
                    state = EnemyState.IN_COVER
                    movementTarget = null
                }
            }
            EnemyState.IN_COVER -> {
                shouldUseCover = true
                if (canSee && input.healthRatio > config.coverHealthRatio) {
                    state = EnemyState.ENGAGING
                    shouldUseCover = false
                } else if (canSee && input.hasAmmo && fireCooldown <= 0f) {
                    shouldFire = true
                    fireCooldown = config.fireIntervalSeconds * 1.25f
                } else if (!canSee && lostSightTime > config.loseSightSeconds) {
                    state = EnemyState.INVESTIGATING
                    investigateTime = config.investigateSeconds
                }
            }
            EnemyState.RETREATING -> {
                movementTarget = retreatDestination(input.playerPosition)
                shouldUseCover = true
                shouldReload = !input.hasAmmo
            }
            EnemyState.DEAD -> Unit
        }

        if (movementTarget != null && !navigation.isReachable(position, movementTarget)) {
            movementTarget = null
        }
        return decision(movementTarget, shouldFire, shouldReload, shouldUseCover, lookAt)
    }

    private fun chooseCover(): EnemyCoverPoint? =
        coverPoints.asSequence()
            .filter { navigation.isReachable(position, it.position) }
            .minByOrNull { (it.position - position).length() - it.protection * 4f }

    private fun retreatDestination(player: CombatVec3): CombatVec3? {
        return coverPoints.asSequence()
            .filter { navigation.isReachable(position, it.position) }
            .maxByOrNull { (it.position - player).length() + it.protection * 5f }
            ?.position
    }

    private fun near(a: CombatVec3, b: CombatVec3, radius: Float): Boolean =
        (a - b).length() <= radius

    private fun decision(
        movementTarget: CombatVec3?,
        fire: Boolean,
        reload: Boolean,
        cover: Boolean,
        lookAt: CombatVec3
    ) = EnemyAiDecision(state, movementTarget, fire, reload, cover, lookAt, id)
}
