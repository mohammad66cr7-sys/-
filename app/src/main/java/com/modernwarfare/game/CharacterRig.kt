package com.modernwarfare.game

import kotlin.math.PI
import kotlin.math.sin

/**
 * Stage 4 animation/rig foundation. This is not a visible placeholder character.
 * Final appearance must come from authored skinned glTF/GLB meshes and PBR materials.
 */
enum class BoneId {
    ROOT, PELVIS, SPINE, CHEST, NECK, HEAD,
    LEFT_CLAVICLE, LEFT_UPPER_ARM, LEFT_FOREARM, LEFT_HAND,
    RIGHT_CLAVICLE, RIGHT_UPPER_ARM, RIGHT_FOREARM, RIGHT_HAND,
    LEFT_THIGH, LEFT_SHIN, LEFT_FOOT, RIGHT_THIGH, RIGHT_SHIN, RIGHT_FOOT
}

data class JointTransform(
    val translation: FloatArray = floatArrayOf(0f, 0f, 0f),
    val rotationRadians: FloatArray = floatArrayOf(0f, 0f, 0f),
    val scale: FloatArray = floatArrayOf(1f, 1f, 1f)
) {
    fun isFinite(): Boolean =
        translation.all { it.isFinite() } &&
        rotationRadians.all { it.isFinite() } &&
        scale.all { it.isFinite() } && scale.all { it > 0f }
}

data class BoneDefinition(val id: BoneId, val parent: BoneId?, val bindLocal: JointTransform)

data class CharacterAnimationState(
    val locomotion: Locomotion = Locomotion.IDLE,
    val movementSpeed: Float = 0f,
    val aimWeight: Float = 0f,
    val timeSeconds: Float = 0f
)

enum class Locomotion { IDLE, WALK, RUN, CROUCH, SPRINT }

/** Normalized 1.8 m reference skeleton. Authored models can supply a retarget map. */
class CharacterRig(val definitions: List<BoneDefinition> = defaultHumanoidSkeleton()) {
    private val definitionById = definitions.associateBy { it.id }
    private val mutablePose = BoneId.values().associateWith { JointTransform() }.toMutableMap()
    val localPose: Map<BoneId, JointTransform> get() = mutablePose.toMap()

    init {
        require(definitionById.size == BoneId.values().size) { "Every bone must be defined exactly once" }
        require(definitions.count { it.parent == null } == 1) { "Skeleton must have exactly one root" }
        definitions.forEach {
            require(it.parent == null || definitionById.containsKey(it.parent)) { "Missing parent for ${it.id}" }
            require(it.bindLocal.isFinite()) { "Invalid bind transform for ${it.id}" }
        }
        require(isAcyclic()) { "Skeleton hierarchy contains a cycle" }
        resetToBindPose()
    }

    fun resetToBindPose() {
        definitions.forEach { mutablePose[it.id] = it.bindLocal }
    }

    /** Initial locomotion/aim pose evaluator, ready for blending with authored clips. */
    fun evaluate(state: CharacterAnimationState) {
        require(state.movementSpeed.isFinite() && state.timeSeconds.isFinite())
        val speed = state.movementSpeed.coerceIn(0f, 1f)
        val aim = state.aimWeight.coerceIn(0f, 1f)
        resetToBindPose()
        val frequency = when (state.locomotion) {
            Locomotion.IDLE -> 0f
            Locomotion.WALK -> 2.8f
            Locomotion.RUN -> 5.2f
            Locomotion.CROUCH -> 1.8f
            Locomotion.SPRINT -> 6.3f
        }
        val stride = if (frequency == 0f) 0f else
            sin(state.timeSeconds * frequency * 2f * PI.toFloat()) * speed
        val armSwing = stride * 0.62f * (1f - aim)
        val legSwing = stride * 0.78f

        rotate(BoneId.LEFT_THIGH, legSwing)
        rotate(BoneId.RIGHT_THIGH, -legSwing)
        rotate(BoneId.LEFT_SHIN, (-legSwing * 0.32f).coerceAtLeast(0f))
        rotate(BoneId.RIGHT_SHIN, (legSwing * 0.32f).coerceAtLeast(0f))
        rotate(BoneId.LEFT_UPPER_ARM, -armSwing - aim * 0.42f)
        rotate(BoneId.RIGHT_UPPER_ARM, armSwing - aim * 0.42f)
        rotate(BoneId.LEFT_FOREARM, -aim * 0.78f)
        rotate(BoneId.RIGHT_FOREARM, -aim * 0.78f)
        if (state.locomotion == Locomotion.CROUCH) {
            translate(BoneId.PELVIS, y = -0.22f)
            rotate(BoneId.SPINE, -0.10f)
        }
        if (state.locomotion == Locomotion.SPRINT) rotate(BoneId.SPINE, 0.12f)
    }

    private fun rotate(id: BoneId, radians: Float) {
        val current = mutablePose.getValue(id)
        mutablePose[id] = current.copy(
            rotationRadians = current.rotationRadians.copyOf().also { it[0] += radians }
        )
    }

    private fun translate(id: BoneId, y: Float) {
        val current = mutablePose.getValue(id)
        mutablePose[id] = current.copy(
            translation = current.translation.copyOf().also { it[1] += y }
        )
    }

    private fun isAcyclic(): Boolean {
        val visiting = mutableSetOf<BoneId>()
        val visited = mutableSetOf<BoneId>()
        fun visit(id: BoneId): Boolean {
            if (id in visiting) return false
            if (id in visited) return true
            visiting += id
            val parent = definitionById[id]?.parent
            if (parent != null && !visit(parent)) return false
            visiting -= id
            visited += id
            return true
        }
        return definitions.all { visit(it.id) }
    }

    companion object {
        fun defaultHumanoidSkeleton(): List<BoneDefinition> {
            fun b(id: BoneId, parent: BoneId?, x: Float = 0f, y: Float = 0f, z: Float = 0f) =
                BoneDefinition(id, parent, JointTransform(floatArrayOf(x, y, z)))
            return listOf(
                b(BoneId.ROOT, null), b(BoneId.PELVIS, BoneId.ROOT, y = 0.92f),
                b(BoneId.SPINE, BoneId.PELVIS, y = 0.16f), b(BoneId.CHEST, BoneId.SPINE, y = 0.22f),
                b(BoneId.NECK, BoneId.CHEST, y = 0.22f), b(BoneId.HEAD, BoneId.NECK, y = 0.12f),
                b(BoneId.LEFT_CLAVICLE, BoneId.CHEST, x = -0.16f, y = 0.16f),
                b(BoneId.LEFT_UPPER_ARM, BoneId.LEFT_CLAVICLE, x = -0.13f),
                b(BoneId.LEFT_FOREARM, BoneId.LEFT_UPPER_ARM, x = -0.27f),
                b(BoneId.LEFT_HAND, BoneId.LEFT_FOREARM, x = -0.24f),
                b(BoneId.RIGHT_CLAVICLE, BoneId.CHEST, x = 0.16f, y = 0.16f),
                b(BoneId.RIGHT_UPPER_ARM, BoneId.RIGHT_CLAVICLE, x = 0.13f),
                b(BoneId.RIGHT_FOREARM, BoneId.RIGHT_UPPER_ARM, x = 0.27f),
                b(BoneId.RIGHT_HAND, BoneId.RIGHT_FOREARM, x = 0.24f),
                b(BoneId.LEFT_THIGH, BoneId.PELVIS, x = -0.12f, y = -0.10f),
                b(BoneId.LEFT_SHIN, BoneId.LEFT_THIGH, y = -0.40f),
                b(BoneId.LEFT_FOOT, BoneId.LEFT_SHIN, y = -0.39f),
                b(BoneId.RIGHT_THIGH, BoneId.PELVIS, x = 0.12f, y = -0.10f),
                b(BoneId.RIGHT_SHIN, BoneId.RIGHT_THIGH, y = -0.40f),
                b(BoneId.RIGHT_FOOT, BoneId.RIGHT_SHIN, y = -0.39f)
            )
        }
    }
}
