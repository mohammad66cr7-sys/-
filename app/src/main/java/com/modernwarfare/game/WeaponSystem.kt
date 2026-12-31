package com.modernwarfare.game

/**
 * Stage 5: gameplay-facing weapon state. Values are game-balance parameters,
 * not real-world firearm specifications. Rendering/audio are separate systems.
 */
data class WeaponDefinition(
    val id: String,
    val displayName: String,
    val magazineCapacity: Int,
    val reserveCapacity: Int,
    val roundsPerSecond: Float,
    val reloadDurationSeconds: Float,
    val recoilPitch: Float,
    val recoilYaw: Float,
    val spreadDegrees: Float
) {
    init {
        require(id.isNotBlank() && displayName.isNotBlank())
        require(magazineCapacity > 0 && reserveCapacity >= 0)
        require(roundsPerSecond > 0f && roundsPerSecond.isFinite())
        require(reloadDurationSeconds > 0f && reloadDurationSeconds.isFinite())
        require(recoilPitch >= 0f && recoilYaw >= 0f && spreadDegrees >= 0f)
    }

    val shotIntervalSeconds: Float get() = 1f / roundsPerSecond
}

enum class WeaponAction { READY, FIRING, RELOADING, EMPTY }

data class WeaponSnapshot(
    val magazineAmmo: Int,
    val reserveAmmo: Int,
    val action: WeaponAction,
    val reloadProgress: Float,
    val recoilPitch: Float,
    val recoilYaw: Float
)

sealed class WeaponEvent {
    data class ShotFired(val magazineAmmo: Int, val recoilPitch: Float, val recoilYaw: Float) : WeaponEvent()
    data class ReloadStarted(val roundsToLoad: Int) : WeaponEvent()
    data class ReloadCompleted(val magazineAmmo: Int, val reserveAmmo: Int) : WeaponEvent()
    object DryFire : WeaponEvent()
    object NoAction : WeaponEvent()
}

class WeaponController(
    val definition: WeaponDefinition,
    initialMagazineAmmo: Int = definition.magazineCapacity,
    initialReserveAmmo: Int = definition.reserveCapacity
) {
    private var magazine = initialMagazineAmmo.coerceIn(0, definition.magazineCapacity)
    private var reserve = initialReserveAmmo.coerceIn(0, definition.reserveCapacity)
    private var cooldown = 0f
    private var reloadElapsed = 0f
    private var reloading = false
    private var recoilPitch = 0f
    private var recoilYaw = 0f

    val snapshot: WeaponSnapshot
        get() = WeaponSnapshot(
            magazine, reserve,
            when {
                reloading -> WeaponAction.RELOADING
                magazine == 0 -> WeaponAction.EMPTY
                else -> WeaponAction.READY
            },
            if (reloading) (reloadElapsed / definition.reloadDurationSeconds).coerceIn(0f, 1f) else 0f,
            recoilPitch, recoilYaw
        )

    /** Advances timers and smoothly relaxes recoil; call once per frame with delta time. */
    fun update(deltaSeconds: Float) {
        require(deltaSeconds.isFinite() && deltaSeconds >= 0f)
        cooldown = (cooldown - deltaSeconds).coerceAtLeast(0f)
        val recoilRecovery = deltaSeconds * 5.5f
        recoilPitch = (recoilPitch - recoilRecovery).coerceAtLeast(0f)
        recoilYaw = approachZero(recoilYaw, recoilRecovery)

        if (reloading) {
            reloadElapsed += deltaSeconds
            if (reloadElapsed >= definition.reloadDurationSeconds) {
                val needed = definition.magazineCapacity - magazine
                val loaded = minOf(needed, reserve)
                magazine += loaded
                reserve -= loaded
                reloading = false
                reloadElapsed = 0f
            }
        }
    }

    /** One accepted trigger request produces at most one round. */
    fun fire(): WeaponEvent {
        if (reloading || cooldown > 0f) return WeaponEvent.NoAction
        if (magazine <= 0) return WeaponEvent.DryFire
        magazine--
        cooldown = definition.shotIntervalSeconds
        recoilPitch = (recoilPitch + definition.recoilPitch).coerceAtMost(12f)
        val alternating = if (magazine % 2 == 0) 1f else -1f
        recoilYaw = (recoilYaw + definition.recoilYaw * alternating).coerceIn(-8f, 8f)
        return WeaponEvent.ShotFired(magazine, definition.recoilPitch, definition.recoilYaw * alternating)
    }

    fun startReload(): WeaponEvent {
        if (reloading || magazine >= definition.magazineCapacity || reserve <= 0) {
            return WeaponEvent.NoAction
        }
        reloading = true
        reloadElapsed = 0f
        return WeaponEvent.ReloadStarted(minOf(definition.magazineCapacity - magazine, reserve))
    }

    fun addReserveAmmo(amount: Int): Int {
        require(amount >= 0)
        val accepted = minOf(amount, definition.reserveCapacity - reserve)
        reserve += accepted
        return accepted
    }

    fun restoreAmmo(magazineAmmo: Int, reserveAmmo: Int) {
        require(!reloading)
        magazine = magazineAmmo.coerceIn(0, definition.magazineCapacity)
        reserve = reserveAmmo.coerceIn(0, definition.reserveCapacity)
        cooldown = 0f
        recoilPitch = 0f
        recoilYaw = 0f
    }

    fun cancelReload() {
        reloading = false
        reloadElapsed = 0f
    }

    private fun approachZero(value: Float, amount: Float): Float =
        when {
            value > amount -> value - amount
            value < -amount -> value + amount
            else -> 0f
        }
}

/** Fictional balance presets; these numbers are not real-world performance claims. */
object WeaponCatalog {
    val patrolRifle = WeaponDefinition(
        id = "mw_patrol_rifle",
        displayName = "Patrol Rifle",
        magazineCapacity = 30,
        reserveCapacity = 120,
        roundsPerSecond = 8.5f,
        reloadDurationSeconds = 2.4f,
        recoilPitch = 0.72f,
        recoilYaw = 0.22f,
        spreadDegrees = 1.1f
    )

    val compactSidearm = WeaponDefinition(
        id = "mw_compact_sidearm",
        displayName = "Compact Sidearm",
        magazineCapacity = 15,
        reserveCapacity = 60,
        roundsPerSecond = 4.2f,
        reloadDurationSeconds = 1.8f,
        recoilPitch = 0.48f,
        recoilYaw = 0.16f,
        spreadDegrees = 1.4f
    )

    val all = listOf(patrolRifle, compactSidearm)
}
