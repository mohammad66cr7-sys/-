package com.projectazad.game

/**
 * Frame-rate independent movement for the temporary player placeholder.
 * Input values are normalized to the range [-1, 1].
 */
internal class PlayerController {
    var x: Float = 0f
        private set
    var z: Float = GameConfig.START_PLAYER_Z
        private set

    fun update(horizontal: Float, vertical: Float, deltaSeconds: Float, boosted: Boolean) {
        val dt = deltaSeconds.coerceIn(0f, GameConfig.MAX_FRAME_DELTA_SECONDS)
        val inputX = horizontal.coerceIn(-1f, 1f)
        val inputZ = vertical.coerceIn(-1f, 1f)
        val inputLength = kotlin.math.sqrt(inputX * inputX + inputZ * inputZ)
        val normalizedX = if (inputLength > 1f) inputX / inputLength else inputX
        val normalizedZ = if (inputLength > 1f) inputZ / inputLength else inputZ
        val speed = if (boosted) GameConfig.BOOST_SPEED else GameConfig.WALK_SPEED
        x = (x + normalizedX * speed * dt)
            .coerceIn(GameConfig.PLAYER_MIN_X, GameConfig.PLAYER_MAX_X)
        z = (z + normalizedZ * speed * dt)
            .coerceIn(GameConfig.PLAYER_MIN_Z, GameConfig.PLAYER_MAX_Z)
    }
}
