package com.modernwarfare.game

import android.opengl.Matrix

/** Perspective camera shared by the renderer and future gameplay systems. */
internal class Camera3D {
    val view = FloatArray(16)
    val projection = FloatArray(16)
    val viewProjection = FloatArray(16)

    var eyeX = 0f
    var eyeY = 4.2f
    var eyeZ = 12f
    var targetX = 0f
    var targetY = 1.1f
    var targetZ = 0f

    fun resize(width: Int, height: Int) {
        val safeHeight = height.coerceAtLeast(1)
        Matrix.perspectiveM(projection, 0, 62f, width.toFloat() / safeHeight, 0.1f, 180f)
        update()
    }

    fun update() {
        Matrix.setLookAtM(view, 0, eyeX, eyeY, eyeZ, targetX, targetY, targetZ, 0f, 1f, 0f)
        Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0)
    }
}
