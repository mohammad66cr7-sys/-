package com.projectazad.game

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max

/**
 * Android surface and touch input for the engine-free OpenGL ES game.
 * Left side: virtual joystick. Right side: hold to boost.
 */
class GameView(context: Context) : GLSurfaceView(context) {
    private val scene = CityRenderer()
    private var joystickPointer = INVALID_POINTER
    private var boostPointer = INVALID_POINTER
    private var joystickOriginX = 0f
    private var joystickOriginY = 0f

    init {
        setEGLContextClientVersion(2)
        setPreserveEGLContextOnPause(true)
        setRenderer(scene)
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusable = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val screenWidth = width.toFloat().coerceAtLeast(1f)
        val screenHeight = height.toFloat().coerceAtLeast(1f)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                val x = event.getX(index)
                val y = event.getY(index)

                when {
                    x < screenWidth * 0.48f && joystickPointer == INVALID_POINTER -> {
                        joystickPointer = pointerId
                        joystickOriginX = x
                        joystickOriginY = y
                        scene.setMovement(0f, 0f)
                    }
                    x > screenWidth * 0.72f && boostPointer == INVALID_POINTER -> {
                        boostPointer = pointerId
                        scene.setBoost(true)
                    }
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (joystickPointer != INVALID_POINTER) {
                    val index = event.findPointerIndex(joystickPointer)
                    if (index >= 0) {
                        val radiusX = (screenWidth * 0.16f).coerceAtLeast(1f)
                        val radiusY = (screenHeight * 0.22f).coerceAtLeast(1f)
                        val rawX = (event.getX(index) - joystickOriginX) / radiusX
                        val rawY = (event.getY(index) - joystickOriginY) / radiusY
                        scene.setMovement(applyDeadZone(rawX), applyDeadZone(rawY))
                    }
                }
            }

            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                val releasedId = event.getPointerId(event.actionIndex)
                if (releasedId == joystickPointer) {
                    joystickPointer = INVALID_POINTER
                    scene.setMovement(0f, 0f)
                }
                if (releasedId == boostPointer) {
                    boostPointer = INVALID_POINTER
                    scene.setBoost(false)
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                joystickPointer = INVALID_POINTER
                boostPointer = INVALID_POINTER
                scene.setMovement(0f, 0f)
                scene.setBoost(false)
            }
        }
        return true
    }

    private fun applyDeadZone(value: Float): Float {
        val clamped = value.coerceIn(-1f, 1f)
        return if (kotlin.math.abs(clamped) < 0.08f) 0f else clamped
    }

    private companion object {
        const val INVALID_POINTER = -1
    }
}

private class CityRenderer : GLSurfaceView.Renderer {
    @Volatile private var moveX = 0f
    @Volatile private var moveZ = 0f
    @Volatile private var boost = false

    private val player = PlayerController()
    private var program = 0
    private var mvpHandle = 0
    private var positionHandle = 0
    private var colorHandle = 0
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var lastFrameNanos = 0L
    private lateinit var vertices: FloatBuffer

    private val cube = floatArrayOf(
        -0.5f,-0.5f, 0.5f,  0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
         0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,
         0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f,-0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f,-0.5f,
         0.5f,-0.5f, 0.5f,  0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
         0.5f,-0.5f, 0.5f,  0.5f, 0.5f,-0.5f,  0.5f, 0.5f, 0.5f,
        -0.5f, 0.5f, 0.5f,  0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f,
        -0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f, -0.5f, 0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f,  0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f
    )

    fun setMovement(x: Float, z: Float) {
        moveX = x
        moveZ = z
    }

    fun setBoost(enabled: Boolean) {
        boost = enabled
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        lastFrameNanos = 0L
        GLES20.glClearColor(0.42f, 0.68f, 0.82f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)

        val vertexSource = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            void main() { gl_Position = uMvp * vec4(aPosition, 1.0); }
        """.trimIndent()
        val fragmentSource = """
            precision mediump float;
            uniform vec4 uColor;
            void main() { gl_FragColor = uColor; }
        """.trimIndent()

        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            program = 0
            throw IllegalStateException("OpenGL program link failed: $log")
        }

        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")

        vertices = ByteBuffer.allocateDirect(cube.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        vertices.put(cube).position(0)
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw IllegalStateException("OpenGL shader compilation failed: $log")
        }
        return shader
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeWidth = max(1, width)
        val safeHeight = max(1, height)
        GLES20.glViewport(0, 0, safeWidth, safeHeight)
        Matrix.perspectiveM(
            projection, 0, GameConfig.CAMERA_FIELD_OF_VIEW,
            safeWidth.toFloat() / safeHeight,
            GameConfig.CAMERA_NEAR_PLANE,
            GameConfig.CAMERA_FAR_PLANE
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val now = System.nanoTime()
        val deltaSeconds = if (lastFrameNanos == 0L) 0f else
            ((now - lastFrameNanos) / 1_000_000_000f)
                .coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        lastFrameNanos = now

        player.update(moveX, moveZ, deltaSeconds, boost)
        Matrix.setLookAtM(
            view, 0,
            player.x + 7f, 8.5f, player.z + 11f,
            player.x, 0f, player.z - 1f,
            0f, 1f, 0f
        )

        GLES20.glUseProgram(program)
        vertices.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 3 * Float.SIZE_BYTES, vertices)

        // Ground and central road.
        drawCube(0f, -0.58f, 0f, 30f, 0.15f, 30f, 0.20f, 0.24f, 0.25f)
        drawCube(0f, -0.48f, 0f, 3.5f, 0.08f, 30f, 0.12f, 0.13f, 0.14f)

        // First blockout of the city: buildings on both sides of the road.
        for (i in -3..3) {
            if (i == 0) continue
            drawCube(i * 4.2f, -0.12f, -5f, 2.8f, 0.8f, 2.8f, 0.75f, 0.72f, 0.64f)
            drawCube(i * 4.2f, 1.35f, -5f, 2.8f, 2.1f, 2.8f, 0.30f + (i + 3) * 0.045f, 0.42f, 0.52f)
            drawCube(i * 4.2f, -0.12f, 5.5f, 2.8f, 0.8f, 2.8f, 0.68f, 0.63f, 0.54f)
            drawCube(i * 4.2f, 1.0f, 5.5f, 2.8f, 1.5f, 2.8f, 0.38f, 0.48f, 0.56f)
        }

        // Procedurally animated humanoid player and parked vehicle placeholder.
        drawPlayerCharacter()
        drawCube(player.x + 2.1f, -0.12f, player.z - 1.5f, 1.8f, 0.65f, 1.0f, 0.72f, 0.12f, 0.08f)

        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    /**
     * A lightweight articulated character assembled from colored 3D parts.
     * The whole model follows movement direction; arms and legs swing in opposition.
     */
    private fun drawPlayerCharacter() {
        val yaw = player.facingYawDegrees
        val swing = player.legSwing
        val bob = player.bodyBob

        drawCharacterPart(0f, 1.08f + bob, 0f, 0.62f, 0.82f, 0.34f,
            0f, yaw, 0f, 0.12f, 0.30f, 0.78f)
        drawCharacterPart(0f, 1.72f + bob, 0f, 0.40f, 0.42f, 0.40f,
            0f, yaw, 0f, 0.88f, 0.69f, 0.52f)

        // Upper arms.
        drawCharacterPart(-0.43f, 1.28f + bob, 0f, 0.22f, 0.62f, 0.24f,
            swing, yaw, 0f, 0.10f, 0.25f, 0.72f)
        drawCharacterPart(0.43f, 1.28f + bob, 0f, 0.22f, 0.62f, 0.24f,
            -swing, yaw, 0f, 0.10f, 0.25f, 0.72f)

        // Legs and dark shoes.
        drawCharacterPart(-0.17f, 0.53f, 0f, 0.25f, 0.72f, 0.28f,
            -swing, yaw, 0f, 0.10f, 0.12f, 0.18f)
        drawCharacterPart(0.17f, 0.53f, 0f, 0.25f, 0.72f, 0.28f,
            swing, yaw, 0f, 0.10f, 0.12f, 0.18f)
        drawCharacterPart(-0.17f, 0.12f, 0.10f, 0.29f, 0.18f, 0.42f,
            0f, yaw, 0f, 0.07f, 0.07f, 0.08f)
        drawCharacterPart(0.17f, 0.12f, 0.10f, 0.29f, 0.18f, 0.42f,
            0f, yaw, 0f, 0.07f, 0.07f, 0.08f)
    }

    private fun drawCharacterPart(
        localX: Float, localY: Float, localZ: Float,
        sx: Float, sy: Float, sz: Float,
        rotationX: Float, rotationY: Float, rotationZ: Float,
        red: Float, green: Float, blue: Float
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, player.x, 0f, player.z)
        Matrix.rotateM(model, 0, rotationY, 0f, 1f, 0f)
        Matrix.translateM(model, 0, localX, localY, localZ)
        Matrix.rotateM(model, 0, rotationX, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, rotationZ, 0f, 0f, 1f)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniform4f(colorHandle, red, green, blue, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun drawCube(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniform4f(colorHandle, r, g, b, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }
}
