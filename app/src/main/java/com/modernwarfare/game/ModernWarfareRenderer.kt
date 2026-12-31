package com.modernwarfare.game

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class EnemyRuntime(val ai: EnemyAiController, val target: CombatTarget, var attackCooldown: Float = 0f)

/**
 * Stage 3: connected city-district layout with ground, road corridors,
 * sidewalks, building footprints and a deterministic block plan.
 * Geometry here remains a layout prototype, not final art assets.
 */
class ModernWarfareRenderer(context: Context) : GLSurfaceView.Renderer {
    private val audio = GameAudio(context)
    private val saveStore = GameSaveStore(context)
    private var saveLoaded = false
    private var footstepTimer = 0f
    private lateinit var shader: WorldShader
    private lateinit var cube: CubeMesh
    private val camera = Camera3D()
    private val player = PlayerController()
    private val animation = CharacterAnimationController()
    private val destruction = DestructionSystem.forCity()
    private val interactions = WorldInteractionSystem()
    private val mission = MissionController()
    private val radio = RadioController()
    private var progression = CampaignProgression()
    private var missionRewardObserved = false
    private val weapon = WeaponController(WeaponCatalog.patrolRifle, initialReserveAmmo = 60)
    private val combat = CombatController(weapon)
    private val combatTargets = mutableListOf<CombatTarget>()
    private val enemies = mutableListOf<EnemyRuntime>()
    private var lastCombatMessage = "آماده شلیک"
    private var lastFrameNanos = 0L
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private val fog = floatArrayOf(0.48f, 0.53f, 0.57f, 24f, 105f)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(fog[0], fog[1], fog[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDisable(GLES20.GL_BLEND)
        shader = WorldShader()
        cube = CubeMesh()
        if (enemies.isEmpty()) spawnInitialEnemies()
        check(CityLayout.validate()) { "City layout has invalid footprints or road clearance" }
        if (!saveLoaded) {
            saveStore.load()?.let { saved ->
                player.restore(saved.playerX, saved.playerZ, saved.playerYaw, saved.playerPitch, saved.cameraMode)
                interactions.restore(PlayerSupplies(saved.reserveAmmo, saved.health, saved.equipmentCharges),
                    saved.inCover, saved.objectStates)
                mission.restore(saved.missionIndex, saved.missionStatus)
                weapon.restoreAmmo(saved.weaponMagazine, saved.weaponReserve)
                progression = CampaignProgression(saved.experience, saved.completedMissionIds)
                missionRewardObserved = "dawn_01" in saved.completedMissionIds
            }
            saveLoaded = true
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        camera.resize(width.coerceAtLeast(1), height.coerceAtLeast(1))
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0f else (now - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = now
        player.update(dt, camera)
        weapon.update(dt.coerceIn(0f, 0.1f))
        updateEnemies(dt)
        mission.updatePlayerPosition(player.x, player.z)
        val missionState = mission.snapshot()
        if (missionState.status == MissionStatus.COMPLETED && !missionRewardObserved) {
            if (progression.completeMission("dawn_01", 500)) {
                lastCombatMessage = "ماموریت تکمیل شد؛ ۵۰۰ امتیاز تجربه دریافت کردی"
            }
            missionRewardObserved = true
        }
        radio.observeMission(missionState)
        radio.update(dt)
        destruction.update(dt)
        animation.update(dt, player.movementAmount)
        if (player.movementAmount > 0.12f) {
            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                audio.play("footstep", 0.72f)
                footstepTimer = if (player.movementAmount > 0.68f) 0.30f else 0.48f
            }
        } else {
            footstepTimer = 0f
        }
        camera.update()
        drawDistrict()
        drawEnemies()
    }

    fun setMovement(x: Float, y: Float) { player.setMove(x, y) }
    fun weaponSnapshot(): WeaponSnapshot = weapon.snapshot
    fun combatMessage(): String = lastCombatMessage
    fun fireWeapon(): CombatResult {
        val yawRadians = Math.toRadians(player.yaw.toDouble()).toFloat()
        val pitchRadians = Math.toRadians(player.pitch.toDouble()).toFloat()
        val direction = CombatVec3(
            sin(yawRadians) * cos(pitchRadians),
            sin(pitchRadians),
            -cos(yawRadians) * cos(pitchRadians)
        )
        val origin = CombatVec3(player.x, 1.58f, player.z)
        val ray = CombatRay(origin, direction)
        val worldOccluder = CombatOccluder { shot, range ->
            CollisionWorld.rayBlockingDistance(shot, range)
        }
        val result = combat.fire(ray, combatTargets, listOf(worldOccluder))
        when (result) {
            is CombatResult.Rejected -> {
                if (result.event == WeaponEvent.DryFire) {
                    audio.play("dry_fire")
                    lastCombatMessage = "خشاب خالی است؛ تعویض خشاب"
                } else lastCombatMessage = "در حال آماده‌سازی سلاح"
            }
            is CombatResult.Hit -> {
                audio.play("rifle_fire")
                lastCombatMessage = "اصابت به هدف: ${result.targetId}"
                if (!combatTargets.firstOrNull { it.id == result.targetId }!!.isAlive) mission.reportElimination(result.targetId)
            }
            is CombatResult.Blocked -> {
                audio.play("rifle_fire")
                lastCombatMessage = "گلوله به مانع برخورد کرد"
            }
            is CombatResult.Miss -> {
                audio.play("rifle_fire")
                lastCombatMessage = "شلیک شد؛ هدفی در مسیر نیست"
            }
        }
        val recoil = weapon.snapshot
        player.addLook(recoil.recoilYaw * 0.16f, -recoil.recoilPitch * 0.20f)
        return result
    }
    fun reloadWeapon(): WeaponEvent {
        val event = weapon.startReload()
        if (event is WeaponEvent.ReloadStarted) {
            audio.play("reload")
            lastCombatMessage = "در حال تعویض خشاب"
        }
        return event
    }
    fun enemyCount(): Int = enemies.count { it.ai.state != EnemyState.DEAD }
    fun enemyStates(): List<EnemyState> = enemies.map { it.ai.state }

    private fun spawnInitialEnemies() {
        val spawnData = listOf(
            Triple("enemy_alpha", CombatVec3(-0.5f, 0f, -13f), listOf(
                CombatVec3(-0.5f, 0f, -13f), CombatVec3(-2.5f, 0f, -13f), CombatVec3(1.5f, 0f, -13f)
            )),
            Triple("enemy_bravo", CombatVec3(2.2f, 0f, -23f), listOf(
                CombatVec3(2.2f, 0f, -23f), CombatVec3(3.8f, 0f, -21f), CombatVec3(0.5f, 0f, -24f)
            ))
        )
        spawnData.forEach { (id, position, patrol) ->
            val navigation = EnemyNavigation { from, destination ->
                destination.x in -47f..47f && destination.z in -47f..47f &&
                    CollisionWorld.nextWaypoint(from.x, from.z, destination.x, destination.z, 0.42f) != null
            }
            val ai = EnemyAiController(id, patrol, emptyList(), navigation)
            val target = CombatTarget(id, position + CombatVec3(0f, 0.9f, 0f), 0.48f, 100f, armor = 8f)
            enemies += EnemyRuntime(ai, target)
            combatTargets += target
        }
    }

    private fun updateEnemies(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, 0.1f)
        val playerPosition = CombatVec3(player.x, 0f, player.z)
        enemies.forEach { enemy ->
            if (enemy.ai.state == EnemyState.DEAD) return@forEach
            enemy.attackCooldown = (enemy.attackCooldown - dt).coerceAtLeast(0f)
            val distance = (playerPosition - enemy.ai.position).length()
            val visible = distance <= 32f && hasLineOfSight(enemy.ai.position, playerPosition)
            val decision = enemy.ai.update(
                EnemyAiInput(
                    deltaSeconds = dt,
                    playerPosition = playerPosition,
                    playerVisible = visible,
                    playerMadeNoise = player.movementAmount > 0.22f,
                    healthRatio = enemy.target.health / enemy.target.maxHealth,
                    hasAmmo = true,
                    alive = enemy.target.isAlive
                )
            )
            decision.movementTarget?.let { target ->
                val waypoint = CollisionWorld.nextWaypoint(
                    enemy.ai.position.x, enemy.ai.position.z, target.x, target.z, 0.42f
                )
                if (waypoint != null) {
                    enemy.ai.advanceToward(CombatVec3(waypoint.x, enemy.ai.position.y, waypoint.z), dt,
                        resolveMovement = { from, dx, dz ->
                            val moved = CollisionWorld.moveActor(from.x, from.z, dx, dz, 0.42f)
                            CombatVec3(moved.x, from.y, moved.z)
                        })
                }
            }
            enemy.target.moveTo(enemy.ai.position + CombatVec3(0f, 0.9f, 0f))
            if (decision.shouldFire && enemy.attackCooldown <= 0f) {
                val applied = interactions.damagePlayer(7)
                enemy.attackCooldown = 1.15f
                if (applied > 0) {
                    lastCombatMessage = "دشمن به سمت شما شلیک کرد!"
                    radio.reportWarning("زیر آتش دشمن هستی؛ از پوشش استفاده کن")
                }
            }
        }
        if (interactions.supplies().health <= 0) {
            mission.fail("بازیکن در درگیری از پا درآمد")
        }
    }

    private fun hasLineOfSight(from: CombatVec3, to: CombatVec3): Boolean {
        return !CollisionWorld.segmentBlocked(from.x, from.z, to.x, to.z, 0.12f)
    }

    private fun drawEnemies() {
        enemies.filter { it.ai.state != EnemyState.DEAD }.forEach { enemy ->
            val p = enemy.ai.position
            // Temporary readable humanoid blockout; replace with authored skinned GLB assets.
            val uniform = floatArrayOf(0.20f, 0.24f, 0.22f, 1f)
            val gear = floatArrayOf(0.12f, 0.14f, 0.13f, 1f)
            box(p.x, p.y + 1.15f, p.z, 0.58f, 0.78f, 0.30f, uniform)
            box(p.x, p.y + 1.72f, p.z, 0.30f, 0.34f, 0.30f, floatArrayOf(0.48f, 0.37f, 0.29f, 1f))
            box(p.x - 0.39f, p.y + 1.17f, p.z, 0.20f, 0.68f, 0.22f, uniform)
            box(p.x + 0.39f, p.y + 1.17f, p.z, 0.20f, 0.68f, 0.22f, uniform)
            box(p.x - 0.17f, p.y + 0.48f, p.z, 0.23f, 0.72f, 0.25f, gear)
            box(p.x + 0.17f, p.y + 0.48f, p.z, 0.23f, 0.72f, 0.25f, gear)
        }
    }

    fun registerCombatTarget(target: CombatTarget) {
        combatTargets.removeAll { it.id == target.id }
        combatTargets.add(target)
    }
    fun addLook(dx: Float, dy: Float) { player.addLook(dx, dy) }
    fun toggleCamera() { player.toggleCamera() }
    fun playWeaponFireSound() { audio.play("rifle_fire") }
    fun playReloadSound() { audio.play("reload") }
    fun playDryFireSound() { audio.play("dry_fire") }
    fun releaseAudio() { audio.release() }
    fun damageBuilding(index: Int, amount: Float, x: Float, y: Float, z: Float): Boolean = destruction.damage("building_" + index, amount, x, y, z)
    fun damageWindow(buildingIndex: Int, floor: Int, column: Int, amount: Float, x: Float, y: Float, z: Float): Boolean = destruction.damage("window_" + buildingIndex + "_" + floor + "_" + column, amount, x, y, z)
    fun triggerExplosion(x: Float, y: Float, z: Float, radius: Float, damage: Float): Int = destruction.explosion(x, y, z, radius, damage)
    fun interact(): InteractionResult {
        val result = interactions.interact(player.x, player.z)
        if (result.objectId == "ammo_cache_a" && result.message.contains("فشنگ ذخیره دریافت شد")) {
            weapon.addReserveAmmo(30)
        }
        mission.reportInteraction(result.objectId)
        return result
    }
    fun nearbyInteraction(): WorldObject? = interactions.nearest(player.x, player.z)
    fun playerSupplies(): PlayerSupplies = interactions.supplies()
    fun isPlayerInCover(): Boolean = interactions.isInCover()
    fun saveGame(): Boolean {
        val supplies = interactions.supplies()
        val weaponState = weapon.snapshot
        return saveStore.save(GameSaveData(
            player.x, player.z, player.yaw, player.pitch, player.cameraMode.name,
            supplies.reserveAmmo, supplies.health, supplies.equipmentCharges,
            interactions.isInCover(), interactions.saveState(),
            mission.saveIndex(), mission.saveStatus(), weaponState.magazineAmmo, weaponState.reserveAmmo,
            progression.snapshot().experience, progression.completedMissionIds()
        ))
    }
    fun missionSnapshot(): MissionSnapshot = mission.snapshot()
    internal fun progressionSnapshot(): ProgressionSnapshot = progression.snapshot()
    fun radioSnapshot(): RadioSnapshot = radio.snapshot()
    fun reportRadioWarning(text: String) { radio.reportWarning(text) }
    fun reportRadioCritical(text: String) { radio.reportCritical(text) }
    fun reportMissionElimination(targetId: String) { mission.reportElimination(targetId) }
    fun failMission(reason: String) { mission.fail(reason) }

    private fun drawDistrict() {
        // Continuous ground plane beneath the complete first district.
        box(0f, -0.42f, 0f, 110f, 0.5f, 110f, floatArrayOf(0.27f, 0.28f, 0.26f, 1f))

        // Primary avenue and two perpendicular cross streets.
        box(0f, -0.12f, -10f, 10f, 0.12f, 82f, floatArrayOf(0.105f, 0.115f, 0.12f, 1f))
        box(-20f, -0.11f, -8f, 82f, 0.13f, 9f, floatArrayOf(0.11f, 0.12f, 0.125f, 1f))
        box(20f, -0.11f, -8f, 82f, 0.13f, 9f, floatArrayOf(0.11f, 0.12f, 0.125f, 1f))

        // Sidewalks, curb edges and restrained lane markings.
        box(-5.75f, -0.02f, -10f, 1.45f, 0.28f, 82f, floatArrayOf(0.34f, 0.34f, 0.32f, 1f))
        box(5.75f, -0.02f, -10f, 1.45f, 0.28f, 82f, floatArrayOf(0.34f, 0.34f, 0.32f, 1f))
        box(-20f, 0.01f, -13.0f, 82f, 0.24f, 1.0f, floatArrayOf(0.33f, 0.33f, 0.31f, 1f))
        box(-20f, 0.01f, -3.0f, 82f, 0.24f, 1.0f, floatArrayOf(0.33f, 0.33f, 0.31f, 1f))
        for (z in -48..30 step 5) {
            box(0f, -0.045f, z.toFloat(), 0.12f, 0.018f, 2.1f, floatArrayOf(0.76f, 0.67f, 0.45f, 1f))
        }
        for (x in -55..15 step 5) {
            box(x.toFloat(), -0.04f, -8f, 2.0f, 0.018f, 0.10f, floatArrayOf(0.70f, 0.64f, 0.48f, 1f))
        }

        // Planned footprints are separated from road corridors by CityLayout validation.
        for ((index, building) in CityLayout.buildings.withIndex()) {
            if (!destruction.isDestroyed("building_" + index)) {
                building(building.x, building.width, building.z, building.depth,
                    building.height, building.floors.toFloat(), building.style, index)
            }
        }
        for (piece in destruction.debrisSnapshot()) {
            box(piece.x, piece.y, piece.z, piece.size, piece.size, piece.size,
                floatArrayOf(0.39f, 0.34f, 0.28f, 1f))
        }

        // Stage 11 interaction markers; temporary geometry, not final art.
        for (item in interactions.snapshot()) {
            when (item.type) {
                WorldObjectType.AMMO_CACHE -> if (item.available) box(item.x, 0.42f, item.z, 0.85f, 0.82f, 0.65f, floatArrayOf(0.24f, 0.30f, 0.22f, 1f))
                WorldObjectType.MEDKIT -> if (item.available) box(item.x, 0.35f, item.z, 0.68f, 0.68f, 0.58f, floatArrayOf(0.62f, 0.16f, 0.14f, 1f))
                WorldObjectType.EQUIPMENT_CACHE -> if (item.available) box(item.x, 0.40f, item.z, 0.78f, 0.78f, 0.62f, floatArrayOf(0.28f, 0.32f, 0.38f, 1f))
                WorldObjectType.COVER -> box(item.x, 0.65f, item.z, 1.9f, 1.3f, 0.55f, floatArrayOf(0.30f, 0.29f, 0.25f, 1f))
                WorldObjectType.DOOR -> if (!item.open) box(item.x, 1.15f, item.z, 1.25f, 2.3f, 0.16f, floatArrayOf(0.25f, 0.20f, 0.15f, 1f))
            }
        }

        // Small debris masses are temporary scale markers, not final props.
        box(-4.15f, 0.18f, -5f, 0.62f, 0.36f, 0.72f, floatArrayOf(0.35f, 0.31f, 0.26f, 1f))
        box(4.0f, 0.20f, 1f, 0.72f, 0.40f, 0.56f, floatArrayOf(0.29f, 0.30f, 0.29f, 1f))
    }

    private fun building(x: Float, width: Float, z: Float, depth: Float, height: Float, floors: Float, seed: Int, buildingIndex: Int) {
        val palettes = arrayOf(
            floatArrayOf(0.34f, 0.36f, 0.36f, 1f),
            floatArrayOf(0.39f, 0.37f, 0.33f, 1f),
            floatArrayOf(0.31f, 0.34f, 0.35f, 1f)
        )
        box(x, height * 0.5f, z, width, height, depth, palettes[seed % palettes.size])
        box(x, height + 0.12f, z, width + 0.18f, 0.24f, depth + 0.18f, floatArrayOf(0.22f, 0.24f, 0.24f, 1f))

        val floorCount = floors.toInt().coerceAtLeast(2)
        for (floor in 0 until floorCount) {
            val y = 1.0f + floor * (height / floorCount)
            for (column in 0 until 3) {
                val windowX = x - width * 0.32f + column * width * 0.32f
                val glass = if ((floor + column + seed) % 4 == 0) {
                    floatArrayOf(0.13f, 0.16f, 0.17f, 1f)
                } else {
                    floatArrayOf(0.22f, 0.28f, 0.30f, 1f)
                }
                if (!destruction.isDestroyed("window_" + buildingIndex + "_" + floor + "_" + column)) {
                    box(windowX, y, z + depth * 0.501f, width * 0.16f, 0.72f, 0.035f, glass)
                }
                box(windowX, y - 0.40f, z + depth * 0.512f, width * 0.19f, 0.07f, 0.08f, floatArrayOf(0.22f, 0.23f, 0.22f, 1f))
                // Rear-facing windows prevent the blocks from being blank from the opposite direction.
                box(windowX, y, z - depth * 0.501f, width * 0.16f, 0.72f, 0.035f, glass)
            }
        }
        // A restrained damaged facade opening; final rubble and broken masonry use authored assets later.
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
