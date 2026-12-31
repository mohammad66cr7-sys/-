package com.projectazad.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight arcade vehicle physics, independent from rendering.
 * Joystick vertical input controls throttle/reverse; horizontal input steers.
 */
internal class VehicleController {
    var x = 2.1f
        private set
    var z = GameConfig.START_PLAYER_Z - 1.5f
        private set
    var yawDegrees = 0f
        private set
    var speed = 0f
        private set
    var health = 100f
        private set
    var isOccupied = false
        private set
    var isBraking = false
        private set

    fun enter(playerX: Float, playerZ: Float, playerYaw: Float) {
        if (isOccupied) return
        x = playerX + 2.1f
        z = playerZ - 1.5f
        yawDegrees = playerYaw
        speed = 0f
        isBraking = false
        isOccupied = true
    }

    fun exit() {
        speed = 0f
        isBraking = false
        isOccupied = false
    }

    fun update(steering: Float, throttleInput: Float, deltaSeconds: Float, boosted: Boolean) {
        if (!isOccupied) return
        val dt = deltaSeconds.coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        if (health <= 0f) {
            isBraking = abs(speed) > 0.05f
            speed = moveToward(speed, 0f, GameConfig.VEHICLE_BRAKING * dt)
            return
        }
        val steeringValue = steering.coerceIn(-1f, 1f)
        val throttle = throttleInput.coerceIn(-1f, 1f)
        isBraking = abs(throttle) > 0.08f && speed * throttle < -0.5f
        val targetSpeed = if (boosted && throttle > 0f) {
            throttle * GameConfig.VEHICLE_BOOST_SPEED
        } else {
            throttle * GameConfig.VEHICLE_MAX_SPEED
        }

        if (abs(throttle) > 0.08f) {
            val acceleration = if (speed * throttle < -0.5f) {
                GameConfig.VEHICLE_BRAKING
            } else {
                GameConfig.VEHICLE_ACCELERATION
            }
            speed = moveToward(speed, targetSpeed, acceleration * dt)
        } else {
            speed = moveToward(speed, 0f, GameConfig.VEHICLE_DRAG * dt)
        }

        val speedFactor = (abs(speed) / GameConfig.VEHICLE_MAX_SPEED).coerceIn(0f, 1.35f)
        val steeringAuthority = if (abs(speed) < 0.65f) 0f else speedFactor.coerceAtLeast(0.12f)
        yawDegrees += steeringValue * GameConfig.VEHICLE_STEER_RATE * steeringAuthority *
            if (speed >= 0f) dt else -dt

        val yaw = Math.toRadians(yawDegrees.toDouble())
        x += sin(yaw).toFloat() * speed * dt
        z += cos(yaw).toFloat() * speed * dt
    }

    /** Resolve a solid impact: restore the previous position and absorb speed. */
    fun resolveCollision(previousX: Float, previousZ: Float, impactSpeed: Float) {
        x = previousX
        z = previousZ
        val impact = abs(impactSpeed)
        health = (health - (impact * 2.4f + 4f)).coerceAtLeast(0f)
        speed = -impactSpeed * 0.16f
    }

    fun restore(newX: Float, newZ: Float, yaw: Float, newSpeed: Float, newHealth: Float, occupied: Boolean) {
        x = newX; z = newZ; yawDegrees = yaw; speed = newSpeed; health = newHealth.coerceIn(0f, 100f); isOccupied = occupied
        isBraking = false
    }

    fun repair() {
        health = 100f
        speed = 0f
    }

    private fun moveToward(current: Float, target: Float, amount: Float): Float =
        when {
            current < target -> (current + amount).coerceAtMost(target)
            current > target -> (current - amount).coerceAtLeast(target)
            else -> current
        }
}
