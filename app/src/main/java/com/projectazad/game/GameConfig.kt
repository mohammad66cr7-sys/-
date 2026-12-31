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
    const val VEHICLE_MAX_SPEED = 19f
    const val VEHICLE_BOOST_SPEED = 26f
    const val VEHICLE_ACCELERATION = 13f
    const val VEHICLE_BRAKING = 21f
    const val VEHICLE_DRAG = 4.5f
    const val VEHICLE_STEER_RATE = 105f
    const val WEAPON_FIRE_INTERVAL = 0.28f
    const val WEAPON_RANGE = 42f
    const val WEAPON_MAGAZINE_SIZE = 12
    const val WEAPON_RELOAD_SECONDS = 1.35f
    const val COMBAT_TARGET_HEALTH = 100f
    const val PLAYER_HEALTH = 100f
    const val ENEMY_HEALTH = 100f
    const val ENEMY_DETECTION_RANGE = 24f
    const val ENEMY_ATTACK_RANGE = 1.8f
    const val ENEMY_MOVE_SPEED = 2.25f
    const val ENEMY_ATTACK_DAMAGE = 8f
    const val ENEMY_ATTACK_INTERVAL = 1.15f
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
