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
    const val CITY_BLOCK_SIZE = 30f
    const val CITY_ROAD_WIDTH = 5.5f
    const val CITY_STREAM_RADIUS = 2
    const val START_PLAYER_Z = 2.5f
    const val CAMERA_FIELD_OF_VIEW = 58f
    const val CAMERA_NEAR_PLANE = 0.1f
    const val CAMERA_FAR_PLANE = 190f
}
