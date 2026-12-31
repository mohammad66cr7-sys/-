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
        val speed = if (boosted) GameConfig.BOOST_SPEED else GameConfig.WALK_SPEED
        x = (x + horizontal.coerceIn(-1f, 1f) * speed * dt)
            .coerceIn(GameConfig.PLAYER_MIN_X, GameConfig.PLAYER_MAX_X)
        z = (z + vertical.coerceIn(-1f, 1f) * speed * dt)
            .coerceIn(GameConfig.PLAYER_MIN_Z, GameConfig.PLAYER_MAX_Z)
    }
}
