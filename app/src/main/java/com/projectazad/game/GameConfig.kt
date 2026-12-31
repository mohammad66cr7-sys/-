package com.projectazad.game

/**
 * Shared tuning values for the first playable foundation.
 * Keep gameplay units independent from screen pixels.
 */
internal object GameConfig {
    const val TARGET_FPS = 60
    const val MAX_FRAME_DELTA_SECONDS = 0.05f
    const val WALK_SPEED = 3.9f
    const val BOOST_SPEED = 6.6f
    const val MOVEMENT_INPUT_THRESHOLD = 0.08f
    const val WALK_CADENCE = 7.5f
    const val RUN_CADENCE = 11.5f
    const val PLAYER_MIN_X = -8f
    const val PLAYER_MAX_X = 8f
    const val PLAYER_MIN_Z = -10f
    const val PLAYER_MAX_Z = 10f
    const val START_PLAYER_Z = 2.5f
    const val CAMERA_FIELD_OF_VIEW = 58f
    const val CAMERA_NEAR_PLANE = 0.1f
    const val CAMERA_FAR_PLANE = 100f
}
