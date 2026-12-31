package com.modernwarfare.game

/** Blends gameplay movement into the existing humanoid rig pose evaluator. */
internal class CharacterAnimationController(
    val rig: CharacterRig = CharacterRig()
) {
    var elapsedSeconds = 0f
        private set

    var currentState = CharacterAnimationState()
        private set

    fun update(deltaSeconds: Float, movementAmount: Float, aiming: Boolean = false) {
        val dt = deltaSeconds.coerceIn(0f, 0.05f)
        elapsedSeconds += dt
        val amount = movementAmount.coerceIn(0f, 1f)
        val locomotion = when {
            amount < 0.04f -> Locomotion.IDLE
            amount < 0.68f -> Locomotion.WALK
            else -> Locomotion.RUN
        }
        currentState = CharacterAnimationState(
            locomotion = locomotion,
            movementSpeed = amount,
            aimWeight = if (aiming) 1f else 0f,
            timeSeconds = elapsedSeconds
        )
        rig.evaluate(currentState)
    }

    fun reset() {
        elapsedSeconds = 0f
        currentState = CharacterAnimationState()
        rig.resetToBindPose()
    }
}
