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
import kotlin.math.min

class GameView(context: Context) : GLSurfaceView(context) {
    private val scene = CityRenderer()
    private var moveX = 0f
    private var moveZ = 0f
    private var activePointer = -1
    private var joyX = 0f
    private var joyY = 0f

    init {
        setEGLContextClientVersion(2)
        setRenderer(scene)
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusable = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                if (event.getX(i) < w * 0.48f && activePointer == -1) {
                    activePointer = event.getPointerId(i)
                    joyX = event.getX(i)
                    joyY = event.getY(i)
                } else if (event.getX(i) > w * 0.72f) {
                    scene.boost = true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (activePointer != -1) {
                    val i = event.findPointerIndex(activePointer)
                    if (i >= 0) {
                        moveX = ((event.getX(i) - joyX) / (w * 0.16f)).coerceIn(-1f, 1f)
                        moveZ = ((event.getY(i) - joyY) / (h * 0.22f)).coerceIn(-1f, 1f)
                        scene.setMovement(moveX, moveZ)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.getPointerId(event.actionIndex) == activePointer) {
                    activePointer = -1
                    moveX = 0f
                    moveZ = 0f
                    scene.setMovement(0f, 0f)
                }
                scene.boost = false
            }
        }
        return true
    }
}

private class CityRenderer : GLSurfaceView.Renderer {
    @Volatile private var dx = 0f
    @Volatile private var dz = 0f
    @Volatile var boost = false
    private var playerX = 0f
    private var playerZ = 2.5f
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

    fun setMovement(x: Float, z: Float) { dx = x; dz = z }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.42f, 0.68f, 0.82f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vertexShader = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            void main() { gl_Position = uMvp * vec4(aPosition, 1.0); }
        """.trimIndent()
        val fragmentShader = """
            precision mediump float;
            uniform vec4 uColor;
            void main() { gl_FragColor = uColor; }
        """.trimIndent()
        val vertex = compile(GLES20.GL_VERTEX_SHADER, vertexShader)
        val fragment = compile(GLES20.GL_FRAGMENT_SHADER, fragmentShader)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertex)
            GLES20.glAttachShader(it, fragment)
            GLES20.glLinkProgram(it)
            val status = IntArray(1)
            GLES20.glGetProgramiv(it, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(it)
                GLES20.glDeleteProgram(it)
                throw IllegalStateException("OpenGL program link failed: $log")
            }
        }
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        vertices = ByteBuffer.allocateDirect(cube.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vertices.put(cube).position(0)
    }

    private fun compile(type: Int, source: String): Int {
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
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 58f, width.toFloat() / max(1, height), 0.1f, 100f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val now = System.nanoTime()
        val deltaSeconds = if (lastFrameNanos == 0L) 0f
            else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNanos = now
        val speedPerSecond = if (boost) 6.6f else 3.9f
        playerX = (playerX + dx * speedPerSecond * deltaSeconds).coerceIn(-8f, 8f)
        playerZ = (playerZ + dz * speedPerSecond * deltaSeconds).coerceIn(-10f, 10f)
        Matrix.setLookAtM(view, 0, playerX + 7f, 8.5f, playerZ + 11f, playerX, 0f, playerZ - 1f, 0f, 1f, 0f)
        GLES20.glUseProgram(program)
        vertices.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, vertices)

        drawCube(0f, -0.58f, 0f, 30f, 0.15f, 30f, 0.20f, 0.24f, 0.25f)
        drawCube(0f, -0.48f, 0f, 3.5f, 0.08f, 30f, 0.12f, 0.13f, 0.14f)
        for (i in -3..3) {
            if (i == 0) continue
            drawCube(i * 4.2f, -0.12f, -5f, 2.8f, 0.8f, 2.8f, 0.75f, 0.72f, 0.64f)
            drawCube(i * 4.2f, 1.35f, -5f, 2.8f, 2.1f, 2.8f, 0.30f + (i + 3) * 0.045f, 0.42f, 0.52f)
            drawCube(i * 4.2f, -0.12f, 5.5f, 2.8f, 0.8f, 2.8f, 0.68f, 0.63f, 0.54f)
            drawCube(i * 4.2f, 1.0f, 5.5f, 2.8f, 1.5f, 2.8f, 0.38f, 0.48f, 0.56f)
        }
        drawCube(playerX, 0.15f, playerZ, 0.65f, 1.2f, 0.5f, 0.12f, 0.28f, 0.82f)
        drawCube(playerX, 0.95f, playerZ, 0.42f, 0.42f, 0.42f, 0.88f, 0.68f, 0.50f)
        drawCube(playerX + 2.1f, -0.12f, playerZ - 1.5f, 1.8f, 0.65f, 1.0f, 0.72f, 0.12f, 0.08f)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    private fun drawCube(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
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
