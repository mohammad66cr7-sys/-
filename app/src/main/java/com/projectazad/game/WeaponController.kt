package com.projectazad.game

/**
 * Abstract game weapon state: magazine, fire cadence, and reload timer.
 * No real-world weapon specifications are represented.
 */
internal class WeaponController {
    var ammo = GameConfig.WEAPON_MAGAZINE_SIZE
        private set
    var isReloading = false
        private set
    val range: Float get() = GameConfig.WEAPON_RANGE
    private var fireTimer = 0f
    private var reloadTimer = 0f

    fun tryFire(deltaSeconds: Float): Boolean {
        update(deltaSeconds)
        if (isReloading || fireTimer > 0f || ammo <= 0) return false
        ammo -= 1
        fireTimer = GameConfig.WEAPON_FIRE_INTERVAL
        if (ammo == 0) {
            isReloading = true
            reloadTimer = GameConfig.WEAPON_RELOAD_SECONDS
        }
        return true
    }

    fun update(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        fireTimer = (fireTimer - dt).coerceAtLeast(0f)
        if (isReloading) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                ammo = GameConfig.WEAPON_MAGAZINE_SIZE
                isReloading = false
                reloadTimer = 0f
            }
        }
    }

    fun restore(savedAmmo: Int, reloading: Boolean, savedFireTimer: Float = 0f, savedReloadTimer: Float = 0f) {
        ammo = savedAmmo.coerceIn(0, GameConfig.WEAPON_MAGAZINE_SIZE)
        isReloading = reloading
        fireTimer = savedFireTimer.coerceAtLeast(0f)
        reloadTimer = if (reloading) savedReloadTimer.coerceAtLeast(0f) else 0f
        if (isReloading && reloadTimer <= 0f) reloadTimer = GameConfig.WEAPON_RELOAD_SECONDS
    }

    fun reload() {
        if (!isReloading && ammo < GameConfig.WEAPON_MAGAZINE_SIZE) {
            isReloading = true
            reloadTimer = GameConfig.WEAPON_RELOAD_SECONDS
        }
    }
}
