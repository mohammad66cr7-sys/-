package com.projectazad.game

import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Frame-rate independent player movement and procedural locomotion state.
 * Input values are normalized to the range [-1, 1].
 */
internal class PlayerController {
    var x: Float = 0f
        private set
    var z: Float = GameConfig.START_PLAYER_Z
        private set

    var facingYawDegrees: Float = 0f
        private set
    var gaitPhase: Float = 0f
        private set
    var isMoving: Boolean = false
        private set
    var isBoosting: Boolean = false
        private set

    val legSwing: Float
        get() = if (isMoving) sin(gaitPhase) * if (isBoosting) 0.78f else 0.58f else 0f

    val bodyBob: Float
        get() = if (isMoving) kotlin.math.abs(sin(gaitPhase * 2f)) * 0.055f else 0f

    fun setPosition(newX: Float, newZ: Float) {
        x = newX
        z = newZ
    }

    fun restore(newX: Float, newZ: Float, yaw: Float) { x = newX; z = newZ; facingYawDegrees = yaw; isMoving = false; isBoosting = false; gaitPhase = 0f }

    fun update(
        horizontal: Float,
        vertical: Float,
        deltaSeconds: Float,
        boosted: Boolean,
        isBlocked: (Float, Float) -> Boolean = { _, _ -> false }
    ) {
        val dt = deltaSeconds.coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        val inputX = horizontal.coerceIn(-1f, 1f)
        val inputZ = vertical.coerceIn(-1f, 1f)
        val inputLength = sqrt(inputX * inputX + inputZ * inputZ)
        val normalizedX = if (inputLength > 1f) inputX / inputLength else inputX
        val normalizedZ = if (inputLength > 1f) inputZ / inputLength else inputZ

        isMoving = inputLength > GameConfig.MOVEMENT_INPUT_THRESHOLD
        isBoosting = isMoving && boosted

        if (isMoving) {
            val speed = if (isBoosting) GameConfig.BOOST_SPEED else GameConfig.WALK_SPEED
            // The streamed city has no outer wall: coordinates remain continuous
            // while the renderer swaps nearby procedural blocks around the player.
            val nextX = x + normalizedX * speed * dt
            val nextZ = z + normalizedZ * speed * dt
            // Resolve each axis independently so the player can slide along walls
            // instead of becoming stuck when approaching a building corner.
            if (!isBlocked(nextX, z)) x = nextX
            if (!isBlocked(x, nextZ)) z = nextZ

            facingYawDegrees = Math.toDegrees(
                atan2(normalizedX.toDouble(), normalizedZ.toDouble())
            ).toFloat()
            val cadence = if (isBoosting) GameConfig.RUN_CADENCE else GameConfig.WALK_CADENCE
            gaitPhase = (gaitPhase + cadence * dt) % (Math.PI.toFloat() * 2f)
        }
    }
}
