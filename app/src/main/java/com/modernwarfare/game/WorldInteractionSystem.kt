package com.modernwarfare.game

import kotlin.math.sqrt

enum class WorldObjectType { AMMO_CACHE, MEDKIT, EQUIPMENT_CACHE, COVER, DOOR }

data class WorldObject(
    val id: String,
    val type: WorldObjectType,
    val x: Float,
    val z: Float,
    val interactionRadius: Float = 2.0f,
    val amount: Int = 0,
    var available: Boolean = true,
    var open: Boolean = false
)

data class PlayerSupplies(val reserveAmmo: Int, val health: Int, val equipmentCharges: Int)

data class InteractionResult(
    val objectId: String?,
    val message: String,
    val supplies: PlayerSupplies,
    val enteredCover: Boolean = false,
    val doorOpened: Boolean = false
)

/** Proximity-based world interactions. Calls are expected on the renderer/GL thread. */
internal class WorldInteractionSystem {
    private val objects = mutableListOf(
        WorldObject("ammo_cache_a", WorldObjectType.AMMO_CACHE, -3.2f, 4.8f, amount = 30),
        WorldObject("medkit_a", WorldObjectType.MEDKIT, 3.1f, 4.5f, amount = 35),
        WorldObject("equipment_a", WorldObjectType.EQUIPMENT_CACHE, 7.0f, -1.0f, amount = 1),
        WorldObject("cover_a", WorldObjectType.COVER, -7.0f, -2.0f, interactionRadius = 2.4f),
        WorldObject("door_a", WorldObjectType.DOOR, 10.0f, 8.0f, interactionRadius = 2.2f)
    )

    private var reserveAmmo = 60
    private var health = 100
    private var equipmentCharges = 1
    private var inCover = false

    fun nearest(x: Float, z: Float): WorldObject? =
        objects.asSequence()
            .filter { it.available || it.type == WorldObjectType.DOOR || it.type == WorldObjectType.COVER }
            .map { it to distance(x, z, it.x, it.z) }
            .filter { it.second <= it.first.interactionRadius }
            .minByOrNull { it.second }?.first

    fun interact(x: Float, z: Float): InteractionResult {
        val target = nearest(x, z) ?: return result(null, "چیزی برای تعامل نزدیک نیست")
        return when (target.type) {
            WorldObjectType.AMMO_CACHE -> {
                if (!target.available) return result(target.id, "جعبه مهمات خالی است")
                reserveAmmo += target.amount
                target.available = false
                result(target.id, "۳۰ فشنگ ذخیره دریافت شد")
            }
            WorldObjectType.MEDKIT -> {
                if (!target.available) return result(target.id, "جعبه کمک‌های اولیه خالی است")
                val before = health
                health = (health + target.amount).coerceAtMost(100)
                target.available = false
                result(target.id, "سلامتی ${health - before} واحد افزایش یافت")
            }
            WorldObjectType.EQUIPMENT_CACHE -> {
                if (!target.available) return result(target.id, "تجهیزات قبلاً برداشته شده")
                equipmentCharges += target.amount
                target.available = false
                result(target.id, "یک شارژ تجهیزات دریافت شد")
            }
            WorldObjectType.COVER -> {
                inCover = !inCover
                result(target.id, if (inCover) "در موقعیت پوشش قرار گرفتی" else "از پوشش خارج شدی", enteredCover = inCover)
            }
            WorldObjectType.DOOR -> {
                target.open = !target.open
                result(target.id, if (target.open) "در باز شد" else "در بسته شد", doorOpened = target.open)
            }
        }
    }

    fun saveState(): Map<String, Pair<Boolean, Boolean>> =
        objects.associate { it.id to (it.available to it.open) }

    fun restore(supplies: PlayerSupplies, cover: Boolean, states: Map<String, Pair<Boolean, Boolean>>) {
        reserveAmmo = supplies.reserveAmmo.coerceIn(0, 9999)
        health = supplies.health.coerceIn(0, 100)
        equipmentCharges = supplies.equipmentCharges.coerceIn(0, 999)
        inCover = cover
        objects.forEach { item ->
            states[item.id]?.let { state ->
                item.available = state.first
                item.open = state.second
            }
        }
    }

    fun damagePlayer(amount: Int): Int {
        require(amount >= 0)
        val applied = minOf(health, amount)
        health = (health - applied).coerceAtLeast(0)
        return applied
    }

    fun supplies() = PlayerSupplies(reserveAmmo, health, equipmentCharges)
    fun isInCover() = inCover
    fun snapshot(): List<WorldObject> = objects.toList()

    private fun result(id: String?, message: String, enteredCover: Boolean = false, doorOpened: Boolean = false) =
        InteractionResult(id, message, supplies(), enteredCover, doorOpened)

    private fun distance(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return sqrt(dx * dx + dz * dz)
    }
}
