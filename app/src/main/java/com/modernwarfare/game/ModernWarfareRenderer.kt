package com.modernwarfare.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Stage 2 renderer: reusable geometry, perspective camera, directional lighting,
 * depth testing, distance fog and a procedural urban blockout scene.
 * All GL resources are created and used on the GLSurfaceView render thread.
 */
class ModernWarfareRenderer : GLSurfaceView.Renderer {
    private lateinit var shader: WorldShader
    private lateinit var cube: CubeMesh
    private val camera = Camera3D()
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private val fog = floatArrayOf(0.48f, 0.53f, 0.57f, 24f, 95f)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(fog[0], fog[1], fog[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDisable(GLES20.GL_BLEND)
        shader = WorldShader()
        cube = CubeMesh()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        camera.resize(width.coerceAtLeast(1), height.coerceAtLeast(1))
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        camera.update()
        drawCity()
    }

    private fun drawCity() {
        // Asphalt avenue and raised sidewalks.
        box(0f, -0.16f, -9f, 9f, 0.22f, 48f, floatArrayOf(0.105f, 0.12f, 0.13f, 1f))
        box(-5.25f, -0.02f, -9f, 1.45f, 0.34f, 48f, floatArrayOf(0.31f, 0.32f, 0.31f, 1f))
        box(5.25f, -0.02f, -9f, 1.45f, 0.34f, 48f, floatArrayOf(0.31f, 0.32f, 0.31f, 1f))
        // Broken center markings and lane edges.
        for (z in -30..12 step 4) {
            box(0f, -0.035f, z.toFloat(), 0.12f, 0.018f, 1.8f, floatArrayOf(0.78f, 0.68f, 0.43f, 1f))
        }
        box(-4.35f, -0.035f, -9f, 0.07f, 0.018f, 48f, floatArrayOf(0.62f, 0.59f, 0.49f, 1f))
        box(4.35f, -0.035f, -9f, 0.07f, 0.018f, 48f, floatArrayOf(0.62f, 0.59f, 0.49f, 1f))

        // Repeated but varied building masses form a deep street canyon.
        val blocks = arrayOf(
            floatArrayOf(-8.2f, 5.0f, -13f, 5.0f, 10f, 7f),
            floatArrayOf(8.1f, 4.2f, -12f, 5.2f, 8.4f, 7f),
            floatArrayOf(-8.0f, 6.0f, -3f, 5.1f, 12f, 6.8f),
            floatArrayOf(8.0f, 5.1f, -2f, 5.0f, 10.2f, 6.5f),
            floatArrayOf(-8.4f, 4.0f, 8f, 5.4f, 8f, 7f),
            floatArrayOf(8.3f, 6.2f, 8f, 5.0f, 12.4f, 7f)
        )
        for (i in blocks.indices) {
            val b = blocks[i]
            building(b[0], b[1], b[2], b[3], b[4], b[5], i)
        }

        // Low-detail debris silhouettes near the curb; later stages replace these with authored assets.
        box(-3.75f, 0.18f, -5f, 0.55f, 0.36f, 0.7f, floatArrayOf(0.35f, 0.31f, 0.26f, 1f))
        box(3.75f, 0.22f, 1f, 0.72f, 0.44f, 0.52f, floatArrayOf(0.29f, 0.30f, 0.29f, 1f))
        box(-4.0f, 0.13f, 5f, 0.8f, 0.26f, 0.6f, floatArrayOf(0.38f, 0.34f, 0.29f, 1f))
    }

    private fun building(x: Float, width: Float, z: Float, depth: Float, height: Float, floors: Float, seed: Int) {
        val palettes = arrayOf(
            floatArrayOf(0.34f, 0.36f, 0.36f, 1f),
            floatArrayOf(0.39f, 0.37f, 0.33f, 1f),
            floatArrayOf(0.31f, 0.34f, 0.35f, 1f)
        )
        val wall = palettes[seed % palettes.size]
        box(x, height * 0.5f, z, width, height, depth, wall)
        box(x, height + 0.12f, z, width + 0.18f, 0.24f, depth + 0.18f, floatArrayOf(0.22f, 0.24f, 0.24f, 1f))

        val floorCount = floors.toInt().coerceAtLeast(2)
        val columns = 3
        for (floor in 0 until floorCount) {
            val y = 1.0f + floor * (height / floorCount)
            for (column in 0 until columns) {
                val windowX = x - width * 0.32f + column * width * 0.32f
                val glass = if ((floor + column + seed) % 4 == 0) {
                    floatArrayOf(0.16f, 0.19f, 0.20f, 1f)
                } else {
                    floatArrayOf(0.23f, 0.29f, 0.31f, 1f)
                }
                box(windowX, y, z + depth * 0.501f, width * 0.16f, 0.72f, 0.035f, glass)
                box(windowX, y - 0.40f, z + depth * 0.512f, width * 0.19f, 0.07f, 0.08f, floatArrayOf(0.22f, 0.23f, 0.22f, 1f))
            }
        }
        // A damaged, dark opening gives each block a little facade variation.
        if (seed % 2 == 0) {
            box(x + width * 0.27f, 1.15f, z + depth * 0.51f, width * 0.22f, 1.9f, 0.06f, floatArrayOf(0.10f, 0.11f, 0.11f, 1f))
        }
    }

    private fun box(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, color: FloatArray) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, camera.viewProjection, 0, model, 0)
        shader.use(mvp, model, camera.view, color, fog)
        cube.draw(shader.position, shader.normal)
    }
}
