package com.projectazad.game

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLUtils
import android.view.MotionEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.floor
import kotlin.math.max
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Android surface and touch input for the engine-free OpenGL ES game.
 * Left side: virtual joystick. Right side: hold to boost.
 */
class GameView(context: Context) : GLSurfaceView(context) {
    private val audio = GameAudio(context)
    private val scene = CityRenderer(audio)
    private var joystickPointer = INVALID_POINTER
    private var boostPointer = INVALID_POINTER
    private var vehicleTogglePointer = INVALID_POINTER
    private var firePointer = INVALID_POINTER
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
                    x > screenWidth * 0.72f && y < screenHeight * 0.34f &&
                        firePointer == INVALID_POINTER -> {
                        firePointer = pointerId
                        scene.setFire(true)
                    }
                    x > screenWidth * 0.72f && boostPointer == INVALID_POINTER -> {
                        boostPointer = pointerId
                        scene.setBoost(true)
                    }
                    x >= screenWidth * 0.48f && x <= screenWidth * 0.72f &&
                        y > screenHeight * 0.68f && vehicleTogglePointer == INVALID_POINTER -> {
                        vehicleTogglePointer = pointerId
                        scene.toggleVehicle()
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
                if (releasedId == firePointer) {
                    firePointer = INVALID_POINTER
                    scene.setFire(false)
                }
                if (releasedId == vehicleTogglePointer) vehicleTogglePointer = INVALID_POINTER
            }

            MotionEvent.ACTION_CANCEL -> {
                joystickPointer = INVALID_POINTER
                boostPointer = INVALID_POINTER
                vehicleTogglePointer = INVALID_POINTER
                firePointer = INVALID_POINTER
                scene.setMovement(0f, 0f)
                scene.setBoost(false)
                scene.setFire(false)
            }
        }
        return true
    }

    internal fun hudSnapshot(): HudSnapshot = scene.hudSnapshot()

    internal fun saveGameToken(): String {
        val latch = CountDownLatch(1)
        var token = ""
        queueEvent { token = scene.saveGameToken(); latch.countDown() }
        latch.await(700, TimeUnit.MILLISECONDS)
        return token
    }

    internal fun restoreGameToken(token: String) {
        queueEvent { scene.restoreGameToken(token) }
    }

    internal fun restorePosition(x: Float, z: Float) {
        queueEvent { scene.restorePosition(x, z) }
    }

    internal fun setGamePaused(paused: Boolean) {
        scene.setGamePaused(paused)
        if (paused) {
            scene.setMovement(0f, 0f)
            scene.setBoost(false)
            scene.setFire(false)
            joystickPointer = INVALID_POINTER
            boostPointer = INVALID_POINTER
            firePointer = INVALID_POINTER
            vehicleTogglePointer = INVALID_POINTER
        }
    }

    private fun applyDeadZone(value: Float): Float {
        val clamped = value.coerceIn(-1f, 1f)
        return if (kotlin.math.abs(clamped) < 0.08f) 0f else clamped
    }

    override fun onPause() { audio.pause(); super.onPause() }
    override fun onResume() { super.onResume(); audio.resume() }
    internal fun releaseAudio() { audio.release() }

    private companion object {
        const val INVALID_POINTER = -1
    }
}

internal data class HudSnapshot(
    val playerHealth: Float, val ammo: Int, val magazineSize: Int,
    val reloading: Boolean, val enemiesRemaining: Int, val enemiesDefeated: Int,
    val inVehicle: Boolean, val vehicleSpeed: Float, val vehicleHealth: Float,
    val missionTitle: String, val missionObjective: String,
    val missionReward: Int, val missionComplete: Boolean,
    val missionMarkerX: Float, val missionMarkerZ: Float,
    val worldX: Float = 0f, val worldZ: Float = 0f, val headingDegrees: Float = 0f,
    val enemyPositions: List<Pair<Float, Float>> = emptyList(),
    val trafficCount: Int = 0,
    val pedestrianCount: Int = 0
)

private class CityRenderer(private val audio: GameAudio) : GLSurfaceView.Renderer {
    @Volatile private var moveX = 0f
    @Volatile private var moveZ = 0f
    @Volatile private var boost = false
    @Volatile private var firing = false
    @Volatile private var gamePaused = false

    private val player = PlayerController()
    private val vehicle = VehicleController()
    private val weapon = WeaponController()
    private val combat = CombatController()
    private val enemies = EnemyController()
    private val traffic = TrafficController()
    private val pedestrians = PedestrianController()
    private val mission = MissionController()
    private var program = 0
    private var mvpHandle = 0
    private var positionHandle = 0
    private var colorHandle = 0
    private var uvHandle = 0
    private var normalHandle = 0
    private var modelHandle = 0
    private var atlasRectHandle = 0
    private var textureHandle = 0
    private var lightDirectionHandle = 0
    private var ambientStrengthHandle = 0
    private var lampPositionsHandle = 0
    private var nightFactorHandle = 0
    private var worldTimeSeconds = 0f
    private val lampPositionBuffer = FloatArray(12)
    private var materialAtlas = 0
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var lastFrameNanos = 0L
    private var hudFrameCounter = 0
    @Volatile private var hud = HudSnapshot(GameConfig.PLAYER_HEALTH,
        GameConfig.WEAPON_MAGAZINE_SIZE, GameConfig.WEAPON_MAGAZINE_SIZE,
        false, 4, 0, false, 0f, 100f, "FIRST CONTACT", "Reach the contact point", 0, false, 0f, 11f)
    fun hudSnapshot(): HudSnapshot = hud
    private lateinit var vertices: FloatBuffer
    private lateinit var sphereVertices: FloatBuffer
    private lateinit var anatomicalVertices: FloatBuffer
    private var anatomicalVertexCount = 0
    private var sphereVertexCount = 0
    private val atlasRect = FloatArray(4)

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
        moveX = if (gamePaused) 0f else x
        moveZ = if (gamePaused) 0f else z
    }

    fun setGamePaused(paused: Boolean) {
        gamePaused = paused
        if (paused) {
            moveX = 0f
            moveZ = 0f
            boost = false
            firing = false
            lastFrameNanos = 0L
        }
    }

    fun restorePosition(x: Float, z: Float) {
        player.setPosition(x, z)
        if (vehicle.isOccupied) vehicle.exit()
    }

    fun saveGameToken(): String {
        val enemyData = enemies.enemies.joinToString(";") { e ->
            listOf(e.x, e.z, e.yawDegrees, e.health, e.attackCooldown, e.state.name).joinToString(",")
        }
        return listOf("AZAD1", worldTimeSeconds, player.x, player.z, player.facingYawDegrees,
            enemies.playerHealth, weapon.ammo, weapon.isReloading,
            vehicle.x, vehicle.z, vehicle.yawDegrees, vehicle.speed, vehicle.health, vehicle.isOccupied,
            mission.saveToken(), enemyData, combat.saveToken()).joinToString("~")
    }

    fun restoreGameToken(token: String) {
        val p = token.split('~')
        if (p.size < 17 || p[0] != "AZAD1") return
        fun floatAt(i: Int, fallback: Float) = p.getOrNull(i)?.toFloatOrNull() ?: fallback
        fun intAt(i: Int, fallback: Int) = p.getOrNull(i)?.toIntOrNull() ?: fallback
        fun boolAt(i: Int, fallback: Boolean) = p.getOrNull(i)?.toBooleanStrictOrNull() ?: fallback
        worldTimeSeconds = floatAt(1, 0f).coerceIn(0f, DAY_CYCLE_SECONDS)
        player.restore(floatAt(2, 0f), floatAt(3, GameConfig.START_PLAYER_Z), floatAt(4, 0f))
        enemies.restorePlayerHealth(floatAt(5, GameConfig.PLAYER_HEALTH))
        weapon.restore(intAt(6, GameConfig.WEAPON_MAGAZINE_SIZE), boolAt(7, false))
        vehicle.restore(floatAt(8, 2.1f), floatAt(9, GameConfig.START_PLAYER_Z - 1.5f),
            floatAt(10, 0f), floatAt(11, 0f), floatAt(12, 100f), boolAt(13, false))
        mission.restoreToken(p[14])
        val restoredEnemies = p[15].split(';').mapNotNull { entry ->
            val values = entry.split(',')
            if (values.size < 6) null else {
                val state = runCatching { EnemyState.valueOf(values[5]) }.getOrDefault(EnemyState.IDLE)
                Enemy(values[0].toFloatOrNull() ?: 0f, values[1].toFloatOrNull() ?: 0f,
                    values[2].toFloatOrNull() ?: 0f, values[3].toFloatOrNull() ?: GameConfig.ENEMY_HEALTH,
                    values[4].toFloatOrNull() ?: 0f, state)
            }
        }
        if (restoredEnemies.isNotEmpty()) enemies.restore(restoredEnemies)
        combat.restoreToken(p[16])
        lastFrameNanos = 0L
    }

    fun setBoost(enabled: Boolean) {
        boost = enabled
    }

    fun setFire(enabled: Boolean) {
        firing = enabled
    }

    fun toggleVehicle() {
        if (vehicle.isOccupied) {
            val yaw = Math.toRadians(vehicle.yawDegrees.toDouble())
            val sideX = kotlin.math.cos(yaw).toFloat()
            val sideZ = -kotlin.math.sin(yaw).toFloat()
            val candidates = arrayOf(
                floatArrayOf(vehicle.x + sideX * 1.8f, vehicle.z + sideZ * 1.8f),
                floatArrayOf(vehicle.x - sideX * 1.8f, vehicle.z - sideZ * 1.8f),
                floatArrayOf(vehicle.x - kotlin.math.sin(yaw).toFloat() * 2.5f,
                    vehicle.z - kotlin.math.cos(yaw).toFloat() * 2.5f)
            )
            val exitPoint = candidates.firstOrNull { !isPlayerBlocked(it[0], it[1]) }
            vehicle.exit()
            if (exitPoint != null) player.setPosition(exitPoint[0], exitPoint[1])
        } else {
            vehicle.enter(player.x, player.z, player.facingYawDegrees)
            if (isVehicleBlocked(vehicle.x, vehicle.z)) vehicle.exit()
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        lastFrameNanos = 0L
        GLES20.glClearColor(0.42f, 0.68f, 0.82f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)

        val vertexSource = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPosition;
            attribute vec2 aUv;
            attribute vec3 aNormal;
            varying vec2 vUv;
            varying vec3 vNormal;
            varying vec3 vWorldPosition;
            void main() {
                vUv = aUv;
                vec4 worldPosition = uModel * vec4(aPosition, 1.0);
                vWorldPosition = worldPosition.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """.trimIndent()
        val fragmentSource = """
            precision mediump float;
            uniform vec4 uColor;
            uniform sampler2D uAtlas;
            uniform vec4 uAtlasRect;
            uniform vec3 uLightDirection;
            uniform float uAmbientStrength;
            uniform vec3 uLampPositions[4];
            uniform float uNightFactor;
            varying vec2 vUv;
            varying vec3 vNormal;
            varying vec3 vWorldPosition;
            void main() {
                vec2 uv = uAtlasRect.xy + vUv * uAtlasRect.zw;
                vec4 texel = texture2D(uAtlas, uv);
                float diffuse = max(dot(normalize(vNormal), normalize(-uLightDirection)), 0.0);
                float light = uAmbientStrength + diffuse * 0.72;
                float lampLight = 0.0;
                for (int i = 0; i < 4; i++) {
                    float distanceToLamp = distance(vWorldPosition, uLampPositions[i]);
                    float attenuation = max(0.0, 1.0 - distanceToLamp / 11.0);
                    lampLight += attenuation * attenuation * 0.82;
                }
                vec3 litColor = texel.rgb * uColor.rgb * light;
                litColor += vec3(1.0, 0.58, 0.25) * lampLight * uNightFactor * 0.48;
                gl_FragColor = vec4(litColor, uColor.a);
            }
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
        GLES20.glUseProgram(program)
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        uvHandle = GLES20.glGetAttribLocation(program, "aUv")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        modelHandle = GLES20.glGetUniformLocation(program, "uModel")
        lightDirectionHandle = GLES20.glGetUniformLocation(program, "uLightDirection")
        ambientStrengthHandle = GLES20.glGetUniformLocation(program, "uAmbientStrength")
        lampPositionsHandle = GLES20.glGetUniformLocation(program, "uLampPositions[0]")
        nightFactorHandle = GLES20.glGetUniformLocation(program, "uNightFactor")
        atlasRectHandle = GLES20.glGetUniformLocation(program, "uAtlasRect")
        textureHandle = GLES20.glGetUniformLocation(program, "uAtlas")

        val interleaved = buildCubeVertexData(cube)
        vertices = ByteBuffer.allocateDirect(interleaved.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        vertices.put(interleaved).position(0)
        val sphereData = buildSphereVertexData(12, 18)
        // Sphere vertices contain 8 floats: position(3), UV(2), normal(3).
        sphereVertexCount = sphereData.size / 8
        sphereVertices = ByteBuffer.allocateDirect(sphereData.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        sphereVertices.put(sphereData).position(0)
        val anatomicalData = buildAnatomicalVertexData(12)
        anatomicalVertexCount = anatomicalData.size / 8
        anatomicalVertices = ByteBuffer.allocateDirect(anatomicalData.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
        anatomicalVertices.put(anatomicalData).position(0)
        materialAtlas = createMaterialAtlas()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, materialAtlas)
        GLES20.glUniform1i(textureHandle, 0)
    }

    private fun buildSphereVertexData(rings: Int, sectors: Int): FloatArray {
        val data = ArrayList<Float>()
        for (ring in 0 until rings) {
            val v0 = ring.toFloat() / rings
            val v1 = (ring + 1).toFloat() / rings
            val phi0 = Math.PI.toFloat() * (v0 - 0.5f)
            val phi1 = Math.PI.toFloat() * (v1 - 0.5f)
            for (sector in 0 until sectors) {
                val u0 = sector.toFloat() / sectors
                val u1 = (sector + 1).toFloat() / sectors
                val theta0 = u0 * Math.PI.toFloat() * 2f
                val theta1 = u1 * Math.PI.toFloat() * 2f
                val points = arrayOf(
                    spherePoint(phi0, theta0), spherePoint(phi1, theta0), spherePoint(phi1, theta1),
                    spherePoint(phi0, theta0), spherePoint(phi1, theta1), spherePoint(phi0, theta1)
                )
                val uv = arrayOf(floatArrayOf(u0, v0), floatArrayOf(u0, v1), floatArrayOf(u1, v1),
                    floatArrayOf(u0, v0), floatArrayOf(u1, v1), floatArrayOf(u1, v0))
                for (i in points.indices) {
                    data.add(points[i][0]); data.add(points[i][1]); data.add(points[i][2])
                    data.add(uv[i][0]); data.add(uv[i][1])
                    data.add(points[i][0]); data.add(points[i][1]); data.add(points[i][2])
                }
            }
        }
        return data.toFloatArray()
    }

    private fun spherePoint(phi: Float, theta: Float): FloatArray {
        val cp = kotlin.math.cos(phi)
        return floatArrayOf(cp * kotlin.math.cos(theta), kotlin.math.sin(phi), cp * kotlin.math.sin(theta))
    }

    private fun drawSphere(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        red: Float, green: Float, blue: Float,
        material: Int
    ) {
        setMaterial(material)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        GLES20.glUniform4f(colorHandle, red, green, blue, 1f)
        sphereVertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, sphereVertices)
        sphereVertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, sphereVertices)
        sphereVertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, sphereVertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sphereVertexCount)
        vertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
    }

    private fun buildCubeVertexData(source: FloatArray): FloatArray {
        val result = FloatArray(source.size / 3 * 8)
        for (face in 0 until 6) {
            val base = face * 18
            val ax = source[base]; val ay = source[base + 1]; val az = source[base + 2]
            val bx = source[base + 3]; val by = source[base + 4]; val bz = source[base + 5]
            val cx = source[base + 6]; val cy = source[base + 7]; val cz = source[base + 8]
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            val crossX = uy * vz - uz * vy
            val crossY = uz * vx - ux * vz
            val crossZ = ux * vy - uy * vx
            val normalLength = kotlin.math.sqrt(crossX * crossX + crossY * crossY + crossZ * crossZ).coerceAtLeast(0.0001f)
            val normalX = crossX / normalLength
            val normalY = crossY / normalLength
            val normalZ = crossZ / normalLength
            val nx = kotlin.math.abs(crossX)
            val ny = kotlin.math.abs(crossY)
            val nz = kotlin.math.abs(crossZ)
            for (vertex in 0 until 6) {
                val sourceIndex = base + vertex * 3
                val x = source[sourceIndex]; val y = source[sourceIndex + 1]; val z = source[sourceIndex + 2]
                val u: Float
                val v: Float
                if (nx >= ny && nx >= nz) { u = z + 0.5f; v = y + 0.5f }
                else if (ny >= nx && ny >= nz) { u = x + 0.5f; v = z + 0.5f }
                else { u = x + 0.5f; v = y + 0.5f }
                val out = (face * 6 + vertex) * 8
                result[out] = x; result[out + 1] = y; result[out + 2] = z
                result[out + 3] = u; result[out + 4] = v
                result[out + 5] = normalX; result[out + 6] = normalY; result[out + 7] = normalZ
            }
        }
        return result
    }

    /**
     * Small procedural texture atlas: asphalt, concrete, plaster, glass,
     * fabric and painted metal. Generated locally, so no network assets are needed.
     */
    private fun createMaterialAtlas(): Int {
        val tile = 128
        val bitmap = Bitmap.createBitmap(tile * 3, tile * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bases = intArrayOf(
            Color.rgb(48, 51, 54), Color.rgb(145, 140, 128), Color.rgb(174, 163, 145),
            Color.rgb(48, 91, 111), Color.rgb(74, 83, 96), Color.rgb(105, 112, 119)
        )
        for (material in 0..5) {
            val ox = (material % 3) * tile
            val oy = (material / 3) * tile
            paint.color = bases[material]
            canvas.drawRect(ox.toFloat(), oy.toFloat(), (ox + tile).toFloat(), (oy + tile).toFloat(), paint)
            val random = java.util.Random(9173L + material * 997L)
            for (i in 0 until 520) {
                val px = ox + random.nextInt(tile)
                val py = oy + random.nextInt(tile)
                val shade = (random.nextInt(38) - 19)
                val base = bases[material]
                val red = (Color.red(base) + shade).coerceIn(0, 255)
                val green = (Color.green(base) + shade).coerceIn(0, 255)
                val blue = (Color.blue(base) + shade).coerceIn(0, 255)
                paint.color = Color.argb(255, red, green, blue)
                paint.strokeWidth = if (material == 0) 2f else 1.2f
                if (material == 0) canvas.drawLine(px.toFloat(), py.toFloat(),
                    px + random.nextInt(13).toFloat(), py + random.nextInt(8).toFloat(), paint)
                else canvas.drawCircle(px.toFloat(), py.toFloat(), 0.7f + random.nextFloat() * 1.8f, paint)
            }
            if (material == 1 || material == 2) {
                paint.color = Color.argb(55, 45, 42, 38)
                paint.strokeWidth = 2f
                for (line in 1..5) canvas.drawLine(ox.toFloat(), (oy + line * 22).toFloat(),
                    (ox + tile).toFloat(), (oy + line * 22).toFloat(), paint)
            }
            if (material == 3) {
                paint.color = Color.argb(100, 160, 210, 225)
                for (line in 0..3) canvas.drawLine((ox + line * 34).toFloat(), oy.toFloat(),
                    (ox + line * 34 + 24).toFloat(), (oy + tile).toFloat(), paint)
            }
        }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return ids[0]
    }

    private fun setMaterial(material: Int) {
        val index = material.coerceIn(0, 5)
        val tileU = 1f / 3f
        val tileV = 1f / 2f
        atlasRect[0] = (index % 3) * tileU + 0.002f
        atlasRect[1] = (index / 3) * tileV + 0.002f
        atlasRect[2] = tileU - 0.004f
        atlasRect[3] = tileV - 0.004f
        GLES20.glUniform4fv(atlasRectHandle, 1, atlasRect, 0)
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
        val now = System.nanoTime()
        val deltaSeconds = if (gamePaused || lastFrameNanos == 0L) 0f else
            ((now - lastFrameNanos) / 1_000_000_000f)
                .coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        lastFrameNanos = now
        if (!gamePaused) worldTimeSeconds = (worldTimeSeconds + deltaSeconds) % DAY_CYCLE_SECONDS

        audio.updateEngine(!gamePaused && vehicle.isOccupied, if (vehicle.isOccupied) vehicle.speed else 0f)
        val audioSunAngle = worldTimeSeconds / DAY_CYCLE_SECONDS * (Math.PI.toFloat() * 2f) - Math.PI.toFloat() * 0.5f
        val audioDaylight = ((kotlin.math.sin(audioSunAngle) + 0.18f) / 0.78f).coerceIn(0f, 1f)
        val nightAudioFactor = 1f - audioDaylight
        audio.updateCityAmbience(!gamePaused, nightAudioFactor)
        if (!gamePaused && vehicle.isOccupied) {
            val previousX = vehicle.x
            val previousZ = vehicle.z
            val impactSpeed = vehicle.speed
            vehicle.update(moveX, moveZ, deltaSeconds, boost)
            if (isVehicleBlocked(vehicle.x, vehicle.z) &&
                !isVehicleBlocked(previousX, previousZ)) {
                vehicle.resolveCollision(previousX, previousZ, impactSpeed)
                audio.playImpact()
            }
        } else if (!gamePaused) {
            player.update(moveX, moveZ, deltaSeconds, boost, ::isPlayerBlocked)
            val shotFired = if (firing) {
                weapon.tryFire(deltaSeconds)
            } else {
                weapon.update(deltaSeconds)
                false
            }
            if (shotFired) {
                audio.playShot()
                combat.fire(player.x, player.z, player.facingYawDegrees, weapon.range)
                enemies.hitFrom(player.x, player.z, player.facingYawDegrees, weapon.range)
            }
        }
        if (!gamePaused) {
            traffic.update(focusPositionX(), focusPositionZ(), deltaSeconds)
            pedestrians.update(focusPositionX(), focusPositionZ(), deltaSeconds)
        }
        if (!gamePaused && !vehicle.isOccupied) {
            enemies.update(player.x, player.z, deltaSeconds, ::isBuildingAt)
        }
        val missionStatus = mission.update(
            if (vehicle.isOccupied) vehicle.x else player.x,
            if (vehicle.isOccupied) vehicle.z else player.z,
            enemies.defeatedCount
        )
        hudFrameCounter++
        if (hudFrameCounter % 3 == 0) hud = HudSnapshot(enemies.playerHealth, weapon.ammo, GameConfig.WEAPON_MAGAZINE_SIZE,
            weapon.isReloading, enemies.enemies.count { !it.isDefeated }, enemies.defeatedCount,
            vehicle.isOccupied, vehicle.speed, vehicle.health,
            missionStatus.title, missionStatus.objective, missionStatus.reward,
            missionStatus.completed, missionStatus.markerX, missionStatus.markerZ,
            focusPositionX(), focusPositionZ(),
            if (vehicle.isOccupied) vehicle.yawDegrees else player.facingYawDegrees,
            enemies.enemies.filter { !it.isDefeated }.map { it.x to it.z },
            traffic.cars.size, pedestrians.people.size)
        val focusX = if (vehicle.isOccupied) vehicle.x else player.x
        val focusZ = if (vehicle.isOccupied) vehicle.z else player.z
        val yaw = if (vehicle.isOccupied) Math.toRadians(vehicle.yawDegrees.toDouble()) else 0.0
        val cameraYaw = if (vehicle.isOccupied) yaw else Math.toRadians(player.facingYawDegrees.toDouble())
        val cameraDistance = if (vehicle.isOccupied) 10.0f else 7.2f
        val cameraBackX = -kotlin.math.sin(cameraYaw).toFloat() * cameraDistance
        val cameraBackZ = -kotlin.math.cos(cameraYaw).toFloat() * cameraDistance
        val cameraTargetY = if (vehicle.isOccupied) 1.85f else 1.45f
        val desiredCameraX = focusX + cameraBackX
        val desiredCameraY = if (vehicle.isOccupied) 5.8f else 4.4f
        val desiredCameraZ = focusZ + cameraBackZ
        val safeCamera = resolveCameraCollision(
            focusX, cameraTargetY, focusZ,
            desiredCameraX, desiredCameraY, desiredCameraZ
        )
        Matrix.setLookAtM(
            view, 0,
            safeCamera[0], safeCamera[1], safeCamera[2],
            focusX, cameraTargetY, focusZ,
            0f, 1f, 0f
        )

        GLES20.glUseProgram(program)
        updateDayNightLighting()
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, materialAtlas)
        GLES20.glUniform1i(textureHandle, 0)
        vertices.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glEnableVertexAttribArray(normalHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)

        // Stream a deterministic 5x5 neighborhood around the player.
        drawCityAroundPlayer()
        drawTraffic()
        drawPedestrians()
        drawContactShadows()

        // Keep the pedestrian visible on foot; render the drivable vehicle when occupied.
        drawCombatTargets()
        drawEnemies()
        if (!missionStatus.completed &&
            missionStatus.phase != MissionPhase.ELIMINATE_HOSTILES &&
            missionStatus.phase != MissionPhase.CLEAR_PATROL) {
            drawCube(missionStatus.markerX, 1.35f, missionStatus.markerZ,
                0.75f, 2.7f, 0.75f, 0.95f, 0.72f, 0.12f)
            drawCube(missionStatus.markerX, 2.85f, missionStatus.markerZ,
                1.15f, 0.18f, 1.15f, 1f, 0.88f, 0.25f)
        }
        if (vehicle.isOccupied) {
            drawVehicle()
        } else {
            drawPlayerCharacter()
            drawWeapon()
            drawVehicle()
        }

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
        GLES20.glDisableVertexAttribArray(normalHandle)
    }

    /** Smooth day/night cycle; simulation time pauses with gameplay. */
    private fun updateDayNightLighting() {
        val phase = worldTimeSeconds / DAY_CYCLE_SECONDS
        val sunAngle = phase * (Math.PI.toFloat() * 2f) - Math.PI.toFloat() * 0.5f
        val sunHeight = kotlin.math.sin(sunAngle)
        val daylight = ((sunHeight + 0.18f) / 0.78f).coerceIn(0f, 1f)
        val warm = (1f - kotlin.math.abs(daylight - 0.5f) * 2f).coerceIn(0f, 1f)
        val twilight = (1f - kotlin.math.abs(sunHeight) * 3.2f).coerceIn(0f, 1f) * (1f - daylight * 0.65f)
        val skyRed = 0.025f + daylight * 0.39f + warm * 0.12f + twilight * 0.13f
        val skyGreen = 0.035f + daylight * 0.59f + warm * 0.045f + twilight * 0.035f
        val skyBlue = 0.085f + daylight * 0.72f + twilight * 0.08f
        GLES20.glClearColor(skyRed, skyGreen, skyBlue, 1f)
        val lightX = kotlin.math.cos(sunAngle) * 0.55f
        val lightY = -sunHeight.coerceAtLeast(0.12f)
        val lightZ = -0.32f
        GLES20.glUniform3f(lightDirectionHandle, lightX, lightY, lightZ)
        GLES20.glUniform1f(ambientStrengthHandle, 0.11f + daylight * 0.30f + twilight * 0.025f)
        val block = GameConfig.CITY_BLOCK_SIZE
        val centerX = floor(focusPositionX() / block).toInt() * block
        val centerZ = floor(focusPositionZ() / block).toInt() * block
        val offset = GameConfig.CITY_ROAD_WIDTH * 0.5f + 1.25f
        lampPositionBuffer[0] = centerX - offset
        lampPositionBuffer[1] = 2.88f
        lampPositionBuffer[2] = centerZ - offset
        lampPositionBuffer[3] = centerX + offset
        lampPositionBuffer[4] = 2.88f
        lampPositionBuffer[5] = centerZ - offset
        lampPositionBuffer[6] = centerX - offset
        lampPositionBuffer[7] = 2.88f
        lampPositionBuffer[8] = centerZ + offset
        lampPositionBuffer[9] = centerX + offset
        lampPositionBuffer[10] = 2.88f
        lampPositionBuffer[11] = centerZ + offset
        GLES20.glUniform3fv(lampPositionsHandle, 4, lampPositionBuffer, 0)
        GLES20.glUniform1f(nightFactorHandle, (1f - daylight).coerceIn(0f, 1f))
    }

    private companion object {
        const val DAY_CYCLE_SECONDS = 240f
    }

    /**
     * Shortens the follow-camera arm before it intersects a streamed building.
     * Sampling the arm also prevents the camera from jumping through corners.
     */
    private fun resolveCameraCollision(
        startX: Float, startY: Float, startZ: Float,
        endX: Float, endY: Float, endZ: Float
    ): FloatArray {
        val dx = endX - startX
        val dy = endY - startY
        val dz = endZ - startZ
        val distance = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
        val steps = (distance / 0.30f).toInt().coerceAtLeast(1)
        var safeT = 1f

        for (step in 1..steps) {
            val t = step.toFloat() / steps
            val sampleX = startX + dx * t
            val sampleY = startY + dy * t
            val sampleZ = startZ + dz * t
            if (isCameraInsideBuilding(sampleX, sampleY, sampleZ)) {
                safeT = ((step - 1).toFloat() / steps - 0.045f).coerceAtLeast(0.08f)
                break
            }
        }

        return floatArrayOf(
            startX + dx * safeT,
            startY + dy * safeT,
            startZ + dz * safeT
        )
    }

    private fun isCameraInsideBuilding(cameraX: Float, cameraY: Float, cameraZ: Float): Boolean {
        return CityLayout.isInsideBuilding(cameraX, cameraY, cameraZ, 0.48f)
    }


    /** Shared procedural building bounds used by enemy and vehicle collision checks. */
    private fun isBuildingAt(worldX: Float, worldZ: Float): Boolean {
        return CityLayout.isInsideBuilding(worldX, 0.9f, worldZ, 0.72f)
    }

    /** On-foot collision against the shared city geometry and nearby agents. */
    private fun isPlayerBlocked(worldX: Float, worldZ: Float): Boolean {
        if (isBuildingAt(worldX, worldZ)) return true
        for (car in traffic.cars) {
            val dx = worldX - car.x
            val dz = worldZ - car.z
            if (dx * dx + dz * dz < 1.35f) return true
        }
        for (person in pedestrians.people) {
            val dx = worldX - person.x
            val dz = worldZ - person.z
            if (dx * dx + dz * dz < 0.42f) return true
        }
        return false
    }

    /** Vehicle collisions with buildings, traffic and pedestrians apply condition damage. */
    private fun isVehicleBlocked(worldX: Float, worldZ: Float): Boolean {
        // Check the vehicle footprint as well as its center; this prevents the
        // long body from clipping through a wall while its center is still clear.
        val yaw = Math.toRadians(vehicle.yawDegrees.toDouble())
        val forwardX = kotlin.math.sin(yaw).toFloat()
        val forwardZ = kotlin.math.cos(yaw).toFloat()
        val sideX = kotlin.math.cos(yaw).toFloat()
        val sideZ = -kotlin.math.sin(yaw).toFloat()
        val samples = arrayOf(
            floatArrayOf(0f, 0f),
            floatArrayOf(-0.92f, -1.58f), floatArrayOf(0.92f, -1.58f),
            floatArrayOf(-0.92f, 1.58f), floatArrayOf(0.92f, 1.58f)
        )
        for (sample in samples) {
            val sx = worldX + sideX * sample[0] + forwardX * sample[1]
            val sz = worldZ + sideZ * sample[0] + forwardZ * sample[1]
            if (isBuildingAt(sx, sz)) return true
        }
        for (car in traffic.cars) {
            if (overlapsTrafficCar(worldX, worldZ, car)) return true
        }
        for (person in pedestrians.people) {
            // Test the pedestrian against the oriented vehicle rectangle rather
            // than a large circular radius that blocks empty space at the corners.
            val dx = person.x - worldX
            val dz = person.z - worldZ
            val localForward = dx * forwardX + dz * forwardZ
            val localSide = dx * sideX + dz * sideZ
            val nearestForward = localForward.coerceIn(-1.95f, 1.95f)
            val nearestSide = localSide.coerceIn(-1.05f, 1.05f)
            val outsideForward = localForward - nearestForward
            val outsideSide = localSide - nearestSide
            if (outsideForward * outsideForward + outsideSide * outsideSide < 0.45f * 0.45f) return true
        }
        return false
    }

    /** Separating-axis test between the player car and an axis-aligned traffic lane car. */
    private fun overlapsTrafficCar(carX: Float, carZ: Float, other: TrafficCar): Boolean {
        val angle = Math.toRadians(vehicle.yawDegrees.toDouble())
        val playerForwardX = kotlin.math.sin(angle).toFloat()
        val playerForwardZ = kotlin.math.cos(angle).toFloat()
        val playerSideX = kotlin.math.cos(angle).toFloat()
        val playerSideZ = -kotlin.math.sin(angle).toFloat()

        val otherForwardX = if (other.alongX) other.direction else 0f
        val otherForwardZ = if (other.alongX) 0f else other.direction
        val otherSideX = otherForwardZ
        val otherSideZ = -otherForwardX
        val dx = other.x - carX
        val dz = other.z - carZ

        val axes = arrayOf(
            floatArrayOf(playerForwardX, playerForwardZ),
            floatArrayOf(playerSideX, playerSideZ),
            floatArrayOf(otherForwardX, otherForwardZ),
            floatArrayOf(otherSideX, otherSideZ)
        )
        for (axis in axes) {
            val distance = kotlin.math.abs(dx * axis[0] + dz * axis[1])
            val playerRadius = 1.95f * kotlin.math.abs(playerForwardX * axis[0] +
                playerForwardZ * axis[1]) +
                1.05f * kotlin.math.abs(playerSideX * axis[0] + playerSideZ * axis[1])
            val otherRadius = 1.52f * kotlin.math.abs(otherForwardX * axis[0] +
                otherForwardZ * axis[1]) +
                0.86f * kotlin.math.abs(otherSideX * axis[0] + otherSideZ * axis[1])
            if (distance >= playerRadius + otherRadius) return false
        }
        return true
    }

    private fun focusPositionX(): Float = if (vehicle.isOccupied) vehicle.x else player.x
    private fun focusPositionZ(): Float = if (vehicle.isOccupied) vehicle.z else player.z

    private fun drawEnemies() {
        for (enemy in enemies.enemies) {
            if (enemy.isDefeated) continue
            val yaw = enemy.yawDegrees
            val pulse = if (enemy.state == EnemyState.ATTACK) 0.12f else 0f
            drawEnemyPart(enemy.x, enemy.z, 0f, 1.05f, 0f, 0.62f, 0.82f, 0.34f,
                yaw, 0.58f + pulse, 0.12f, 0.10f)
            drawSphere(enemy.x, 1.70f, enemy.z, 0.24f, 0.25f, 0.24f,
                0.82f, 0.55f, 0.38f, 4)
            drawEnemyPart(enemy.x, enemy.z, -0.42f, 1.28f, 0f, 0.22f, 0.60f, 0.24f,
                yaw, 0.45f, 0.08f, 0.07f)
            drawEnemyPart(enemy.x, enemy.z, 0.42f, 1.28f, 0f, 0.22f, 0.60f, 0.24f,
                yaw, 0.45f, 0.08f, 0.07f)
            drawEnemyPart(enemy.x, enemy.z, -0.17f, 0.52f, 0f, 0.25f, 0.72f, 0.28f,
                yaw, 0.12f, 0.12f, 0.14f)
            drawEnemyPart(enemy.x, enemy.z, 0.17f, 0.52f, 0f, 0.25f, 0.72f, 0.28f,
                yaw, 0.12f, 0.12f, 0.14f)
        }
    }

    private fun drawEnemyPart(
        baseX: Float, baseZ: Float,
        localX: Float, localY: Float, localZ: Float,
        sx: Float, sy: Float, sz: Float, yaw: Float,
        red: Float, green: Float, blue: Float,
        material: Int = 4
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, baseX, 0f, baseZ)
        Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(model, 0, localX, localY, localZ)
        Matrix.scaleM(model, 0, sx * 0.5f, sy * 0.5f, sz * 0.5f)
        drawAnatomicalMesh(red, green, blue, material)
    }

    private fun drawCombatTargets() {
        for (target in combat.targets) {
            if (!target.isDefeated) {
                drawCube(target.x, 0.95f, target.z, 0.62f, 1.05f, 0.38f,
                    0.62f, 0.16f, 0.12f)
                drawSphere(target.x, 1.72f, target.z, 0.22f, 0.22f, 0.22f,
                    0.82f, 0.63f, 0.48f, 4)
                drawCube(target.x - 0.13f, 1.78f, target.z - 0.22f, 0.07f, 0.07f, 0.04f,
                    0.95f, 0.85f, 0.30f)
                drawCube(target.x + 0.13f, 1.78f, target.z - 0.22f, 0.07f, 0.07f, 0.04f,
                    0.95f, 0.85f, 0.30f)
            }
        }
    }

    private fun drawWeapon() {
        val yaw = player.facingYawDegrees
        // Rigid firearm components use box geometry, not the soft body mesh.
        drawWeaponPart(0.42f, 1.22f, 0.34f, 0.15f, 0.13f, 0.42f, yaw, 0.105f, 0.115f, 0.13f)
        drawWeaponPart(0.42f, 1.16f, 0.28f, 0.105f, 0.20f, 0.16f, yaw, 0.075f, 0.082f, 0.09f)
        drawWeaponPart(0.42f, 1.23f, 0.58f, 0.075f, 0.075f, 0.16f, yaw, 0.045f, 0.048f, 0.052f)
        drawWeaponPart(0.42f, 1.31f, 0.34f, 0.07f, 0.035f, 0.12f, yaw, 0.035f, 0.038f, 0.04f)
        drawWeaponPart(0.42f, 1.10f, 0.27f, 0.12f, 0.23f, 0.14f, yaw, 0.075f, 0.065f, 0.055f)
        // Trigger guard, trigger, magazine floor plate and rear sight add readable firearm detail.
        drawWeaponPart(0.42f, 1.055f, 0.39f, 0.12f, 0.035f, 0.20f,
            yaw, 0.045f, 0.048f, 0.052f)
        drawWeaponPart(0.42f, 1.075f, 0.36f, 0.035f, 0.09f, 0.045f,
            yaw, 0.055f, 0.058f, 0.062f)
        drawWeaponPart(0.42f, 0.985f, 0.27f, 0.13f, 0.035f, 0.15f,
            yaw, 0.035f, 0.038f, 0.041f)
        drawWeaponPart(0.42f, 1.315f, 0.16f, 0.10f, 0.035f, 0.055f,
            yaw, 0.055f, 0.058f, 0.061f)
    }

    private fun drawWeaponPart(localX: Float, localY: Float, localZ: Float,
        sx: Float, sy: Float, sz: Float, yaw: Float, red: Float, green: Float, blue: Float) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, player.x, 0f, player.z)
        Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(model, 0, localX, localY, localZ)
        Matrix.scaleM(model, 0, sx, sy, sz)
        setMaterial(5)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        GLES20.glUniform4f(colorHandle, red, green, blue, 1f)
        vertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun drawVehicle() {
        val x = vehicle.x
        val z = vehicle.z
        val yaw = vehicle.yawDegrees
        drawVehicleLocalRoundedPart(x, z, 0f, 0f, 0.58f, 2.05f, 0.72f, 3.65f, yaw, 0.72f, 0.12f, 0.08f)
        drawVehicleLocalRoundedPart(x, z, 0f, -0.12f, 1.12f, 1.72f, 0.72f, 1.75f, yaw, 0.18f, 0.30f, 0.42f)
        drawVehicleLocalPart(x, z, 0f, -0.12f, 1.52f, 1.45f, 0.08f, 1.48f, yaw, 0.12f, 0.18f, 0.23f)
        // Glass, pillars and trim are positioned in the car's local coordinate frame.
        for (side in floatArrayOf(-1f, 1f)) {
            drawVehicleLocalPart(x, z, side * 0.86f, -0.16f, 1.18f, 0.055f, 0.34f, 0.88f, yaw, 0.055f, 0.12f, 0.16f)
            drawVehicleLocalPart(x, z, side * 0.90f, -0.16f, 1.18f, 0.035f, 0.40f, 0.96f, yaw, 0.12f, 0.15f, 0.17f)
        }
        drawVehicleLocalPart(x, z, 0f, 1.00f, 1.18f, 1.18f, 0.36f, 0.055f, yaw, 0.06f, 0.13f, 0.17f)
        drawVehicleLocalPart(x, z, 0f, -0.76f, 1.18f, 1.18f, 0.30f, 0.055f, yaw, 0.07f, 0.12f, 0.15f)
        // Bumpers, grille, mirrors, lights and wheels follow steering rotation.
        drawVehicleLocalPart(x, z, 0f, 1.88f, 0.48f, 0.92f, 0.20f, 0.10f, yaw, 0.12f, 0.13f, 0.14f)
        drawVehicleLocalPart(x, z, 0f, -1.88f, 0.42f, 1.35f, 0.18f, 0.10f, yaw, 0.16f, 0.17f, 0.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            drawVehicleLocalPart(x, z, side * 0.96f, -0.55f, 1.22f, 0.20f, 0.16f, 0.38f, yaw, 0.10f, 0.14f, 0.17f)
            drawVehicleLocalPart(x, z, side * 0.88f, 0.72f, 1.34f, 0.09f, 0.48f, 0.10f, yaw, 0.12f, 0.15f, 0.18f)
            drawVehicleLocalRoundedPart(x, z, side * 1.0f, -1.15f, 0.38f, 0.32f, 0.62f, 0.72f, yaw, 0.045f, 0.05f, 0.06f)
            drawVehicleLocalRoundedPart(x, z, side * 1.0f, 1.15f, 0.38f, 0.32f, 0.62f, 0.72f, yaw, 0.045f, 0.05f, 0.06f)
            drawVehicleLocalPart(x, z, side * 0.72f, 1.83f, 0.72f, 0.35f, 0.22f, 0.08f, yaw, 0.95f, 0.82f, 0.52f)
            drawVehicleLocalPart(x, z, side * 0.72f, -1.83f, 0.72f, 0.35f, 0.22f, 0.08f, yaw,
                if (vehicle.isBraking) 1.0f else 0.72f,
                if (vehicle.isBraking) 0.025f else 0.04f,
                if (vehicle.isBraking) 0.018f else 0.035f)
        }
        // Animated wheel spokes make wheel rotation readable while driving.
        val wheelSpin = vehicle.speed * 115f
        for (side in floatArrayOf(-1f, 1f)) {
            drawVehicleWheelDetail(x, z, side * 1.17f, -1.15f, yaw, wheelSpin)
            drawVehicleWheelDetail(x, z, side * 1.17f, 1.15f, yaw, wheelSpin)
        }
        if (vehicle.health < 65f) {
            val smoke = ((65f - vehicle.health) / 65f).coerceIn(0.15f, 1f)
            val smokeX = x + kotlin.math.cos(Math.toRadians(yaw.toDouble())).toFloat() * -0.28f +
                kotlin.math.sin(Math.toRadians(yaw.toDouble())).toFloat() * -1.35f
            val smokeZ = z - kotlin.math.sin(Math.toRadians(yaw.toDouble())).toFloat() * -0.28f +
                kotlin.math.cos(Math.toRadians(yaw.toDouble())).toFloat() * -1.35f
            drawSphere(smokeX, 1.35f, smokeZ, 0.22f, 0.30f, 0.22f,
                0.22f * smoke, 0.23f * smoke, 0.24f * smoke, 5)
            if (vehicle.health < 35f) drawSphere(smokeX + 0.15f, 1.62f, smokeZ - 0.08f,
                0.16f, 0.24f, 0.16f, 0.28f, 0.29f, 0.30f, 5)
        }
    }

    /** Draw four metallic spokes on the visible outer face of a wheel. */
    private fun drawVehicleWheelDetail(
        x: Float, z: Float, localX: Float, localZ: Float, yaw: Float, spinDegrees: Float,
        wheelCenterY: Float = 0.38f
    ) {
        for (spoke in 0 until 4) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, 0f, z)
            Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
            Matrix.translateM(model, 0, localX, wheelCenterY, localZ)
            Matrix.rotateM(model, 0, spinDegrees + spoke * 90f, 1f, 0f, 0f)
            Matrix.scaleM(model, 0, 0.055f, 0.22f, 0.065f)
            setMaterial(5)
            Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
            Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
            GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
            GLES20.glUniform4f(colorHandle, 0.58f, 0.61f, 0.64f, 1f)
            vertices.position(0)
            GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
            vertices.position(3)
            GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
            vertices.position(5)
            GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }
    }

    private fun vehicleLocalPosition(x: Float, z: Float, localX: Float, localZ: Float, yaw: Float): FloatArray {
        val angle = Math.toRadians(yaw.toDouble())
        val c = kotlin.math.cos(angle).toFloat()
        val sn = kotlin.math.sin(angle).toFloat()
        return floatArrayOf(x + c * localX + sn * localZ, z - sn * localX + c * localZ)
    }

    private fun drawVehicleLocalPart(x: Float, z: Float, localX: Float, localZ: Float, y: Float,
        sx: Float, sy: Float, sz: Float, yaw: Float, red: Float, green: Float, blue: Float) {
        val position = vehicleLocalPosition(x, z, localX, localZ, yaw)
        drawVehiclePart(position[0], y, position[1], sx, sy, sz, yaw, red, green, blue)
    }

    private fun drawVehicleLocalRoundedPart(x: Float, z: Float, localX: Float, localZ: Float, y: Float,
        sx: Float, sy: Float, sz: Float, yaw: Float, red: Float, green: Float, blue: Float) {
        val position = vehicleLocalPosition(x, z, localX, localZ, yaw)
        drawVehicleRoundedPart(position[0], y, position[1], sx, sy, sz, yaw, red, green, blue)
    }

    /** Render nearby procedural traffic with compact low-poly vehicle meshes. */
    private fun drawTraffic() {
        val focusX = focusPositionX(); val focusZ = focusPositionZ()
        for (car in traffic.cars) {
            val dx = car.x - focusX; val dz = car.z - focusZ
            if (dx * dx + dz * dz > 48f * 48f) continue
            val yaw = if (car.alongX) if (car.direction > 0f) 90f else -90f
                else if (car.direction > 0f) 0f else 180f
            drawVehicleLocalRoundedPart(car.x, car.z, 0f, 0f, 0.48f, 1.72f, 0.58f, 3.05f, yaw,
                car.red, car.green, car.blue)
            drawVehicleLocalRoundedPart(car.x, car.z, 0f, -0.10f, 0.91f, 1.42f, 0.48f, 1.48f, yaw,
                0.13f, 0.24f, 0.31f)
            for (side in floatArrayOf(-1f, 1f)) {
                drawVehicleLocalRoundedPart(car.x, car.z, side * 0.84f, -0.92f, 0.32f,
                    0.25f, 0.42f, 0.55f, yaw, 0.035f, 0.04f, 0.045f)
                drawVehicleLocalRoundedPart(car.x, car.z, side * 0.84f, 0.92f, 0.32f,
                    0.25f, 0.42f, 0.55f, yaw, 0.035f, 0.04f, 0.045f)
            }
            drawVehicleLocalPart(car.x, car.z, 0f, 1.55f, 0.48f, 0.70f, 0.12f, 0.07f, yaw,
                0.95f, 0.86f, 0.62f)
            drawVehicleLocalPart(car.x, car.z, 0f, -1.55f, 0.45f, 0.78f, 0.12f, 0.07f, yaw,
                0.70f, 0.035f, 0.03f)
            // Spokes rotate with each ambient car's signed lane speed.
            val trafficWheelSpin = car.direction * car.speed * 115f
            for (side in floatArrayOf(-1f, 1f)) {
                drawVehicleWheelDetail(car.x, car.z, side * 0.91f, -0.92f, yaw,
                    trafficWheelSpin, 0.32f)
                drawVehicleWheelDetail(car.x, car.z, side * 0.91f, 0.92f, yaw,
                    trafficWheelSpin, 0.32f)
            }
        }
    }

    private fun drawPedestrianPart(
        person: PedestrianAgent, localX: Float, localY: Float, localZ: Float,
        sx: Float, sy: Float, sz: Float, swingDegrees: Float, yaw: Float,
        red: Float, green: Float, blue: Float
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, person.x, 0f, person.z)
        Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(model, 0, localX, localY, localZ)
        Matrix.rotateM(model, 0, swingDegrees, 1f, 0f, 0f)
        Matrix.scaleM(model, 0, sx * 0.5f, sy * 0.5f, sz * 0.5f)
        drawAnatomicalMesh(red, green, blue, 4)
    }

    /** Render pedestrians as animated rounded low-poly characters. */
    private fun drawPedestrians() {
        val focusX = focusPositionX(); val focusZ = focusPositionZ()
        for (person in pedestrians.people) {
            val dx = person.x - focusX; val dz = person.z - focusZ
            if (dx * dx + dz * dz > 42f * 42f) continue
            val bob = kotlin.math.abs(kotlin.math.sin(person.phase)) * 0.045f
            drawWorldAnatomical(person.x, 1.03f + bob, person.z, 0.46f, 0.66f, 0.29f,
                person.red, person.green, person.blue, 4)
            drawWorldAnatomical(person.x, 1.52f + bob, person.z, 0.25f, 0.29f, 0.24f,
                0.76f, 0.57f, 0.43f, 4)
            val pedestrianYaw = if (person.alongX) {
                if (person.direction > 0f) 90f else -90f
            } else if (person.direction > 0f) 0f else 180f
            val stride = kotlin.math.sin(person.phase) * 24f
            for (side in floatArrayOf(-1f, 1f)) {
                val legSwing = if (side < 0f) stride else -stride
                drawPedestrianPart(person, side * 0.13f, 0.62f, 0f,
                    0.16f, 0.39f, 0.17f, legSwing, pedestrianYaw, 0.12f, 0.13f, 0.16f)
                drawPedestrianPart(person, side * 0.13f, 0.31f, -0.025f,
                    0.13f, 0.30f, 0.15f, legSwing * 0.55f, pedestrianYaw, 0.10f, 0.11f, 0.14f)
                drawPedestrianPart(person, side * 0.29f, 1.30f + bob, 0f,
                    0.13f, 0.34f, 0.14f, -legSwing * 0.62f, pedestrianYaw,
                    person.red * 0.82f, person.green * 0.82f, person.blue * 0.82f)
            }
        }
    }

    /**
     * Draw an ellipsoid from the unit-sphere mesh using the current model matrix.
     * Restores cube attribute pointers so later primitive draws remain valid.
     */
    /** Smooth tapered body mesh shared by player, enemies and pedestrians. */
    private fun buildAnatomicalVertexData(sectors: Int): FloatArray {
        val profile = arrayOf(
            floatArrayOf(-0.50f, 0.10f), floatArrayOf(-0.43f, 0.62f),
            floatArrayOf(-0.28f, 0.88f), floatArrayOf(0.00f, 1.00f),
            floatArrayOf(0.28f, 0.88f), floatArrayOf(0.43f, 0.62f),
            floatArrayOf(0.50f, 0.10f)
        )
        val data = ArrayList<Float>()
        for (ring in 0 until profile.size - 1) {
            for (sector in 0 until sectors) {
                val a0 = sector.toFloat() / sectors * Math.PI.toFloat() * 2f
                val a1 = (sector + 1).toFloat() / sectors * Math.PI.toFloat() * 2f
                val points = arrayOf(
                    floatArrayOf(kotlin.math.cos(a0), profile[ring][0], kotlin.math.sin(a0)),
                    floatArrayOf(kotlin.math.cos(a0), profile[ring + 1][0], kotlin.math.sin(a0)),
                    floatArrayOf(kotlin.math.cos(a1), profile[ring + 1][0], kotlin.math.sin(a1)),
                    floatArrayOf(kotlin.math.cos(a0), profile[ring][0], kotlin.math.sin(a0)),
                    floatArrayOf(kotlin.math.cos(a1), profile[ring + 1][0], kotlin.math.sin(a1)),
                    floatArrayOf(kotlin.math.cos(a1), profile[ring][0], kotlin.math.sin(a1))
                )
                val radii = floatArrayOf(profile[ring][1], profile[ring + 1][1], profile[ring + 1][1],
                    profile[ring][1], profile[ring + 1][1], profile[ring][1])
                for (i in points.indices) {
                    val nx = points[i][0] * 0.88f
                    val ny = if (i == 0 || i == 3 || i == 5) -0.22f else 0.22f
                    val nz = points[i][2] * 0.88f
                    data.add(points[i][0] * radii[i]); data.add(points[i][1]); data.add(points[i][2] * radii[i])
                    data.add((sector + if (i == 2 || i == 4) 1 else 0).toFloat() / sectors)
                    data.add(points[i][1] + 0.5f); data.add(nx); data.add(ny); data.add(nz)
                }
            }
        }
        return data.toFloatArray()
    }

    private fun drawWorldAnatomical(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float,
        red: Float, green: Float, blue: Float, material: Int) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx * 0.5f, sy * 0.5f, sz * 0.5f)
        drawAnatomicalMesh(red, green, blue, material)
    }

    private fun drawAnatomicalMesh(red: Float, green: Float, blue: Float, material: Int) {
        setMaterial(material)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        GLES20.glUniform4f(colorHandle, red, green, blue, 1f)
        anatomicalVertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, anatomicalVertices)
        anatomicalVertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, anatomicalVertices)
        anatomicalVertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, anatomicalVertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, anatomicalVertexCount)
        vertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
    }

    private fun drawCurrentSphere(red: Float, green: Float, blue: Float, material: Int) {
        setMaterial(material)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        GLES20.glUniform4f(colorHandle, red, green, blue, 1f)
        sphereVertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, sphereVertices)
        sphereVertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, sphereVertices)
        sphereVertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, sphereVertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sphereVertexCount)
        vertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(3)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
        vertices.position(5)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 8 * Float.SIZE_BYTES, vertices)
    }

    private fun drawVehicleRoundedPart(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, yaw: Float,
        red: Float, green: Float, blue: Float
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, sx * 0.5f, sy * 0.5f, sz * 0.5f)
        drawCurrentSphere(red, green, blue, 5)
    }

    private fun drawVehiclePart(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, yaw: Float,
        red: Float, green: Float, blue: Float,
        material: Int = 5
    ) {
        setMaterial(material)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        GLES20.glUniform4f(colorHandle, red, green, blue, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    /**
     * Procedural city streaming: only nearby blocks are drawn, while their
     * appearance is derived from integer grid coordinates and stays stable.
     */
    private fun drawCityAroundPlayer() {
        val blockSize = GameConfig.CITY_BLOCK_SIZE
        val centerX = floor(focusPositionX() / blockSize).toInt()
        val centerZ = floor(focusPositionZ() / blockSize).toInt()

        for (gridX in centerX - GameConfig.CITY_STREAM_RADIUS..centerX + GameConfig.CITY_STREAM_RADIUS) {
            for (gridZ in centerZ - GameConfig.CITY_STREAM_RADIUS..centerZ + GameConfig.CITY_STREAM_RADIUS) {
                val originX = gridX * blockSize
                val originZ = gridZ * blockSize

                drawCube(originX, -0.62f, originZ, blockSize, 0.16f, blockSize,
                    0.23f, 0.27f, 0.25f)

                // Intersecting roads and pale sidewalks form a continuous street grid.
                drawCube(originX, -0.51f, originZ, GameConfig.CITY_ROAD_WIDTH, 0.08f,
                    blockSize, 0.12f, 0.13f, 0.15f)
                drawCube(originX, -0.51f, originZ, blockSize, 0.08f,
                    GameConfig.CITY_ROAD_WIDTH, 0.12f, 0.13f, 0.15f, 0)
                val sidewalkOffset = GameConfig.CITY_ROAD_WIDTH * 0.5f + 1.0f
                for (side in floatArrayOf(-1f, 1f)) {
                    drawCube(originX + side * sidewalkOffset, -0.50f, originZ,
                        1.25f, 0.07f, blockSize, 0.48f, 0.47f, 0.42f, 1)
                    drawCube(originX, -0.50f, originZ + side * sidewalkOffset,
                        blockSize, 0.07f, 1.25f, 0.48f, 0.47f, 0.42f, 1)
                }

                // Dashed lane markings repeat seamlessly across block boundaries.
                for (dash in -1..1) {
                    val offset = dash * 8.5f
                    drawCube(originX + 0.0f, -0.455f, originZ + offset,
                        0.13f, 0.025f, 3.0f, 0.82f, 0.78f, 0.58f, 1)
                    drawCube(originX + offset, -0.455f, originZ,
                        3.0f, 0.025f, 0.13f, 0.82f, 0.78f, 0.58f, 1)
                }

                // Mark the active district's central junction with compact zebra crossings.
                if (gridX == centerX && gridZ == centerZ) {
                    for (stripe in -2..2) {
                        val stripeOffset = stripe * 0.62f
                        for (side in floatArrayOf(-1f, 1f)) {
                            drawCube(originX + stripeOffset, -0.455f, originZ + side * 4.0f,
                                0.34f, 0.026f, 1.55f, 0.86f, 0.84f, 0.72f, 1)
                            drawCube(originX + side * 4.0f, -0.455f, originZ + stripeOffset,
                                1.55f, 0.026f, 0.34f, 0.86f, 0.84f, 0.72f, 1)
                        }
                    }
                }

                // Sidewalk street lamps, repeated with each streamed block.
                val lampOffset = GameConfig.CITY_ROAD_WIDTH * 0.5f + 1.25f
                drawStreetLamp(originX - lampOffset, originZ - lampOffset)
                drawStreetLamp(originX + lampOffset, originZ - lampOffset)
                drawStreetLamp(originX - lampOffset, originZ + lampOffset)
                drawStreetLamp(originX + lampOffset, originZ + lampOffset)

                // Four independently varied buildings per city block.
                drawCityBuilding(originX - 9.2f, originZ - 9.2f, gridX, gridZ, 0)
                drawCityBuilding(originX + 9.2f, originZ - 9.2f, gridX, gridZ, 1)
                drawCityBuilding(originX - 9.2f, originZ + 9.2f, gridX, gridZ, 2)
                drawCityBuilding(originX + 9.2f, originZ + 9.2f, gridX, gridZ, 3)
            }
        }
    }

    /** Soft contact shadow discs beneath the active player or vehicle. */
    private fun drawContactShadows() {
        val px = if (vehicle.isOccupied) vehicle.x else player.x
        val pz = if (vehicle.isOccupied) vehicle.z else player.z
        drawSphere(px, -0.43f, pz, if (vehicle.isOccupied) 1.55f else 0.58f,
            0.025f, if (vehicle.isOccupied) 2.65f else 0.78f, 0.055f, 0.060f, 0.065f, 0)
    }

    /** Low-poly sidewalk fixture with a metal post and warm lamp housing. */
    private fun drawStreetLamp(x: Float, z: Float) {
        drawCube(x, 1.65f, z, 0.16f, 3.3f, 0.16f, 0.20f, 0.22f, 0.23f, 5)
        drawCube(x, 3.12f, z + 0.48f, 0.13f, 0.13f, 1.05f, 0.20f, 0.22f, 0.23f, 5)
        drawCube(x, 3.02f, z + 0.94f, 0.48f, 0.20f, 0.55f, 0.25f, 0.27f, 0.28f, 5)
        drawCube(x, 2.88f, z + 0.94f, 0.34f, 0.08f, 0.40f, 1.0f, 0.78f, 0.42f, 4)
        drawCube(x, 0.12f, z, 0.42f, 0.18f, 0.42f, 0.28f, 0.29f, 0.30f, 5)
    }

    private fun drawCityBuilding(x: Float, z: Float, gridX: Int, gridZ: Int, lot: Int) {
        // Rendering reads the same deterministic dimensions as world collision.
        val footprint = CityLayout.building(gridX, gridZ, lot)
        val seed = (gridX * 73856093) xor (gridZ * 19349663) xor (lot * 83492791)
        val variant = kotlin.math.abs(seed % 5)
        val height = footprint.height
        val width = footprint.width
        val depth = footprint.depth
        val palette = when (variant) {
            0 -> floatArrayOf(0.68f, 0.62f, 0.52f)
            1 -> floatArrayOf(0.39f, 0.51f, 0.58f)
            2 -> floatArrayOf(0.60f, 0.55f, 0.47f)
            3 -> floatArrayOf(0.48f, 0.53f, 0.48f)
            else -> floatArrayOf(0.65f, 0.49f, 0.39f)
        }

        drawCube(x, -0.10f, z, width + 0.45f, 0.75f, depth + 0.45f,
            0.39f, 0.38f, 0.34f)
        drawCube(x, height * 0.5f - 0.15f, z, width, height, depth,
            palette[0], palette[1], palette[2], 2)
        drawCube(x, height + 0.02f, z, width + 0.25f, 0.18f, depth + 0.25f,
            0.28f, 0.30f, 0.31f)
        // Vertical corner stonework adds depth to the building silhouette.
        for (side in floatArrayOf(-1f, 1f)) {
            drawCube(x + side * (width * 0.5f - 0.12f), height * 0.5f - 0.12f, z,
                0.20f, height - 0.25f, depth + 0.10f, 0.72f, 0.68f, 0.59f, 1)
        }

        // Simple repeated windows on the facade facing the nearest cross street.
        // Each lot faces the nearest cross street, independent of world sign.
        val frontSign = if (lot < 2) 1f else -1f
        val frontZ = z + frontSign * (depth * 0.5f + 0.045f)
        val windowColor = if (variant % 2 == 0) {
            floatArrayOf(0.30f, 0.67f, 0.76f)
        } else {
            floatArrayOf(0.78f, 0.72f, 0.52f)
        }
        val floors = (height / 2.0f).toInt().coerceAtLeast(2)
        for (level in 0 until floors) {
            val windowY = 0.75f + level * 1.75f
            // Dark metal frame, glass inset, and a projecting stone sill.
            for (column in -1..1) {
                val windowX = x + column * 1.75f
                val frameZ = frontZ + frontSign * 0.035f
                drawCube(windowX - 0.47f, windowY, frameZ,
                    0.07f, 1.02f, 0.11f, 0.16f, 0.18f, 0.19f, 5)
                drawCube(windowX + 0.47f, windowY, frameZ,
                    0.07f, 1.02f, 0.11f, 0.16f, 0.18f, 0.19f, 5)
                drawCube(windowX, windowY + 0.49f, frameZ,
                    0.98f, 0.07f, 0.11f, 0.16f, 0.18f, 0.19f, 5)
                drawCube(windowX, windowY - 0.49f, frameZ,
                    0.98f, 0.07f, 0.11f, 0.16f, 0.18f, 0.19f, 5)
                drawCube(windowX, windowY, frontZ + frontSign * 0.095f,
                    0.82f, 0.84f, 0.045f,
                    windowColor[0], windowColor[1], windowColor[2], 3)
                drawCube(windowX, windowY - 0.57f, frontZ + frontSign * 0.10f,
                    1.12f, 0.09f, 0.22f, 0.72f, 0.68f, 0.59f, 1)

                // A few varied lots get shallow balconies or exterior AC condensers.
                if (variant == 1 || variant == 3) {
                    drawCube(windowX, windowY - 0.66f, frontZ + frontSign * 0.34f,
                        1.12f, 0.10f, 0.62f, 0.42f, 0.43f, 0.42f, 5)
                    drawCube(windowX, windowY - 0.38f, frontZ + frontSign * 0.62f,
                        1.02f, 0.055f, 0.055f, 0.18f, 0.20f, 0.21f, 5)
                    for (rail in -1..1) {
                        drawCube(windowX + rail * 0.48f, windowY - 0.53f,
                            frontZ + frontSign * 0.62f, 0.045f, 0.30f, 0.045f,
                            0.18f, 0.20f, 0.21f, 5)
                    }
                } else if (variant == 2 && column != 0 && level % 2 == 0) {
                    drawCube(windowX, windowY - 0.72f, frontZ + frontSign * 0.22f,
                        0.48f, 0.28f, 0.30f, 0.72f, 0.74f, 0.73f, 5)
                    drawCube(windowX, windowY - 0.56f, frontZ + frontSign * 0.39f,
                        0.34f, 0.035f, 0.035f, 0.22f, 0.25f, 0.26f, 5)
                }
            }
            drawCube(x, windowY - 0.88f, frontZ + frontSign * 0.02f,
                width - 0.55f, 0.08f, 0.12f, 0.75f, 0.70f, 0.61f, 1)
        }

        // Recessed entrance, doorway surround, and a small canopy.
        drawCube(x, 0.72f, frontZ + frontSign * 0.06f,
            1.18f, 1.48f, 0.12f, 0.19f, 0.18f, 0.16f, 5)
        drawCube(x, 0.68f, frontZ + frontSign * 0.14f,
            0.78f, 1.28f, 0.07f, 0.22f, 0.35f, 0.39f, 3)
        drawCube(x, 1.48f, frontZ + frontSign * 0.18f,
            1.48f, 0.13f, 0.55f, 0.31f, 0.32f, 0.31f, 5)
        drawCube(x, 0.14f, frontZ + frontSign * 0.20f,
            1.55f, 0.16f, 0.42f, 0.48f, 0.45f, 0.39f, 1)

        // Vertical facade pilasters and a clean parapet line.
        for (side in floatArrayOf(-1f, 1f)) {
            drawCube(x + side * (width * 0.5f - 0.22f), height * 0.5f - 0.1f,
                frontZ - frontSign * 0.01f, 0.18f, height - 0.35f, 0.12f,
                0.73f, 0.69f, 0.61f, 1)
        }
        drawCube(x, height + 0.16f, z, width + 0.48f, 0.16f, depth + 0.48f,
            0.42f, 0.43f, 0.42f, 1)

        // Rooftop utility housings add a less repetitive skyline.
        drawCube(x - width * 0.22f, height + 0.48f, z + depth * 0.12f,
            1.05f, 0.48f, 0.92f, 0.38f, 0.39f, 0.38f, 5)
        drawCube(x + width * 0.20f, height + 0.34f, z - depth * 0.14f,
            0.72f, 0.22f, 0.68f, 0.31f, 0.33f, 0.34f, 5)
    }

    /**
     * A lightweight articulated character assembled from colored 3D parts.
     * The whole model follows movement direction; arms and legs swing in opposition.
     */
    private fun drawPlayerCharacter() {
        val yaw = player.facingYawDegrees
        val swing = player.legSwing
        val bob = player.bodyBob
        val torsoY = 1.12f + bob

        // Layered clothing and anatomy: pelvis, tapered-looking chest, neck and shoulders.
        drawCharacterPart(0f, 0.88f + bob, 0.015f, 0.43f, 0.34f, 0.27f,
            0f, yaw, 0f, 0.08f, 0.12f, 0.24f)
        drawCharacterPart(0f, torsoY, 0f, 0.55f, 0.72f, 0.31f,
            0f, yaw, 0f, 0.10f, 0.27f, 0.68f)
        drawCharacterPart(0f, 1.48f + bob, 0f, 0.59f, 0.22f, 0.32f,
            0f, yaw, 0f, 0.10f, 0.27f, 0.68f)
        drawCharacterPart(0f, 1.55f + bob, 0f, 0.16f, 0.20f, 0.16f,
            0f, yaw, 0f, 0.72f, 0.48f, 0.34f)

        // The player faces local +Z, matching movement yaw and the follow camera.
        drawCharacterPart(0f, 1.76f + bob, 0f, 0.31f, 0.37f, 0.29f,
            0f, yaw, 0f, 0.78f, 0.57f, 0.42f)
        drawCharacterPart(0f, 1.94f + bob, 0.018f, 0.33f, 0.15f, 0.30f,
            0f, yaw, 0f, 0.12f, 0.075f, 0.045f)
        drawCharacterPart(-0.17f, 1.77f + bob, 0f, 0.065f, 0.12f, 0.09f,
            0f, yaw, 0f, 0.70f, 0.48f, 0.36f)
        drawCharacterPart(0.17f, 1.77f + bob, 0f, 0.065f, 0.12f, 0.09f,
            0f, yaw, 0f, 0.70f, 0.48f, 0.36f)
        drawCharacterPart(-0.075f, 1.81f + bob, 0.137f, 0.045f, 0.035f, 0.025f,
            0f, yaw, 0f, 0.035f, 0.028f, 0.022f)
        drawCharacterPart(0.075f, 1.81f + bob, 0.137f, 0.045f, 0.035f, 0.025f,
            0f, yaw, 0f, 0.035f, 0.028f, 0.022f)
        drawCharacterPart(0f, 1.74f + bob, 0.15f, 0.055f, 0.075f, 0.055f,
            0f, yaw, 0f, 0.72f, 0.49f, 0.36f)

        // Separate upper/lower arms and hands preserve a readable jointed silhouette.
        for (side in floatArrayOf(-1f, 1f)) {
            val armSwing = if (side < 0f) swing else -swing
            drawCharacterPart(side * 0.34f, 1.37f + bob, 0f, 0.21f, 0.43f, 0.22f,
                armSwing * 0.72f, yaw, side * -5f, 0.09f, 0.23f, 0.61f)
            drawCharacterPart(side * 0.39f, 1.08f + bob, -0.025f, 0.17f, 0.36f, 0.18f,
                armSwing, yaw, side * -3f, 0.76f, 0.55f, 0.41f)
            drawCharacterPart(side * 0.40f, 0.88f + bob, -0.045f, 0.15f, 0.17f, 0.15f,
                armSwing, yaw, 0f, 0.73f, 0.51f, 0.38f)
        }

        // Two-piece trousers, knees, ankles and shaped shoes.
        for (side in floatArrayOf(-1f, 1f)) {
            val legSwing = if (side < 0f) -swing else swing
            drawCharacterPart(side * 0.145f, 0.62f, 0f, 0.23f, 0.43f, 0.25f,
                legSwing * 0.48f, yaw, 0f, 0.075f, 0.09f, 0.14f)
            drawCharacterPart(side * 0.145f, 0.31f, -0.015f, 0.18f, 0.34f, 0.20f,
                legSwing, yaw, 0f, 0.065f, 0.078f, 0.12f)
            drawCharacterPart(side * 0.145f, 0.13f, -0.075f, 0.22f, 0.16f, 0.36f,
                0f, yaw, 0f, 0.035f, 0.035f, 0.042f)
        }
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
        Matrix.scaleM(model, 0, sx * 0.5f, sy * 0.5f, sz * 0.5f)
        drawAnatomicalMesh(red, green, blue, 4)
    }

    private fun drawCube(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        material: Int = 2
    ) {
        setMaterial(material)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        GLES20.glUniform4f(colorHandle, r, g, b, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }
}
