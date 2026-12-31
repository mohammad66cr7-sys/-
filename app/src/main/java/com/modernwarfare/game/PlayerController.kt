package com.modernwarfare.game

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Touch-driven player motion and camera mode state for the first playable control layer. */
internal class PlayerController {
    enum class CameraMode { FIRST_PERSON, THIRD_PERSON }

    var x = 0f
        private set
    var z = 12f
        private set
    var yaw = 0f
        private set
    var pitch = -7f
        private set
    var cameraMode = CameraMode.THIRD_PERSON
        private set

    var movementAmount: Float = 0f
        private set

    private var moveX = 0f
    private var moveY = 0f
    private var lookX = 0f
    private var lookY = 0f

    fun setMove(x: Float, y: Float) {
        val length = kotlin.math.sqrt(x * x + y * y).coerceAtLeast(1f)
        moveX = (x / length).coerceIn(-1f, 1f)
        moveY = (y / length).coerceIn(-1f, 1f)
    }

    fun addLook(deltaX: Float, deltaY: Float) {
        lookX += deltaX
        lookY += deltaY
    }

    fun restore(x: Float, z: Float, yaw: Float, pitch: Float, mode: String) {
        this.x = x.coerceIn(-48f, 48f)
        this.z = z.coerceIn(-48f, 48f)
        this.yaw = yaw
        this.pitch = pitch.coerceIn(-72f, 58f)
        cameraMode = if (mode == "FIRST_PERSON") CameraMode.FIRST_PERSON else CameraMode.THIRD_PERSON
    }

    fun toggleCamera() {
        cameraMode = if (cameraMode == CameraMode.FIRST_PERSON) CameraMode.THIRD_PERSON else CameraMode.FIRST_PERSON
    }

    fun update(deltaSeconds: Float, camera: Camera3D) {
        val dt = deltaSeconds.coerceIn(0f, 0.05f)
        yaw = (yaw + lookX * 0.16f) % 360f
        pitch = (pitch - lookY * 0.13f).coerceIn(-72f, 58f)
        lookX = 0f
        lookY = 0f

        val radians = Math.toRadians(yaw.toDouble()).toFloat()
        val forwardX = sin(radians)
        val forwardZ = -cos(radians)
        val rightX = cos(radians)
        val rightZ = sin(radians)
        movementAmount = kotlin.math.sqrt(moveX * moveX + moveY * moveY).coerceIn(0f, 1f)
        val speed = 4.2f
        val dx = (rightX * moveX + forwardX * moveY) * speed * dt
        val dz = (rightZ * moveX + forwardZ * moveY) * speed * dt
        moveWithBuildingCollision(dx, dz)

        val lookRadians = Math.toRadians((yaw + 0f).toDouble()).toFloat()
        val aimX = sin(lookRadians) * cos(Math.toRadians(pitch.toDouble()).toFloat())
        val aimY = sin(Math.toRadians(pitch.toDouble()).toFloat())
        val aimZ = -cos(lookRadians) * cos(Math.toRadians(pitch.toDouble()).toFloat())

        if (cameraMode == CameraMode.FIRST_PERSON) {
            camera.eyeX = x
            camera.eyeY = 1.68f
            camera.eyeZ = z
            camera.targetX = x + aimX * 8f
            camera.targetY = camera.eyeY + aimY * 8f
            camera.targetZ = z + aimZ * 8f
        } else {
            camera.eyeX = x - aimX * 4.2f
            camera.eyeY = 2.65f - aimY * 1.1f
            camera.eyeZ = z - aimZ * 4.2f
            camera.targetX = x + aimX * 5f
            camera.targetY = 1.25f + aimY * 5f
            camera.targetZ = z + aimZ * 5f
        }
    }

    private fun moveWithBuildingCollision(dx: Float, dz: Float) {
        val radius = 0.38f
        val nextX = (x + dx).coerceIn(-48f, 48f)
        val nextZ = (z + dz).coerceIn(-48f, 48f)
        if (isClear(nextX, z, radius)) x = nextX
        if (isClear(x, nextZ, radius)) z = nextZ
    }

    private fun isClear(px: Float, pz: Float, radius: Float): Boolean {
        return CityLayout.buildings.none { building ->
            val halfW = building.width * 0.5f + radius
            val halfD = building.depth * 0.5f + radius
            px > building.x - halfW && px < building.x + halfW &&
                pz > building.z - halfD && pz < building.z + halfD
        }
    }
}
