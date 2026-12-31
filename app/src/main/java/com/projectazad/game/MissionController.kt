package com.projectazad.game

import kotlin.math.sqrt

internal enum class MissionPhase {
    REACH_CONTACT, ELIMINATE_HOSTILES, REACH_EXTRACTION,
    REACH_PATROL, CLEAR_PATROL, REACH_SAFEHOUSE, COMPLETE
}

internal data class MissionStatus(
    val title: String, val objective: String, val phase: MissionPhase,
    val markerX: Float, val markerZ: Float, val reward: Int, val completed: Boolean
)

/** Three linked story missions with cumulative credits and waypoint progression. */
internal class MissionController {
    private val contactX = 0f
    private val contactZ = 11f
    private val extractionX = -12f
    private val extractionZ = 4f
    private val patrolX = 24f
    private val patrolZ = 12f
    private val safehouseX = -24f
    private val safehouseZ = -18f

    private var phase = MissionPhase.REACH_CONTACT
    private var phaseEnemyBaseline = 0
    private var rewardTotal = 0
    private var lastRewardedDefeats = 0
    val reward: Int get() = rewardTotal

    fun saveToken(): String = "${phase.name}:$phaseEnemyBaseline:$rewardTotal:$lastRewardedDefeats"

    fun restoreToken(token: String) {
        val parts = token.split(':')
        phase = parts.getOrNull(0)?.let { runCatching { MissionPhase.valueOf(it) }.getOrNull() } ?: MissionPhase.REACH_CONTACT
        phaseEnemyBaseline = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        rewardTotal = parts.getOrNull(2)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        lastRewardedDefeats = parts.getOrNull(3)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    fun update(playerX: Float, playerZ: Float, defeatedEnemies: Int): MissionStatus {
        val newDefeats = (defeatedEnemies - lastRewardedDefeats).coerceAtLeast(0)
        if (newDefeats > 0) {
            rewardTotal += newDefeats * 75
            lastRewardedDefeats = defeatedEnemies
        }
        when (phase) {
            MissionPhase.REACH_CONTACT -> if (near(playerX, playerZ, contactX, contactZ)) {
                phase = MissionPhase.ELIMINATE_HOSTILES
                phaseEnemyBaseline = defeatedEnemies
            }
            MissionPhase.ELIMINATE_HOSTILES -> if (defeatedEnemies - phaseEnemyBaseline >= 2) {
                phase = MissionPhase.REACH_EXTRACTION
            }
            MissionPhase.REACH_EXTRACTION -> if (near(playerX, playerZ, extractionX, extractionZ)) {
                rewardTotal += 500
                phase = MissionPhase.REACH_PATROL
            }
            MissionPhase.REACH_PATROL -> if (near(playerX, playerZ, patrolX, patrolZ)) {
                phaseEnemyBaseline = defeatedEnemies
                phase = MissionPhase.CLEAR_PATROL
            }
            MissionPhase.CLEAR_PATROL -> if (defeatedEnemies - phaseEnemyBaseline >= 1) {
                rewardTotal += 750
                phase = MissionPhase.REACH_SAFEHOUSE
            }
            MissionPhase.REACH_SAFEHOUSE -> if (near(playerX, playerZ, safehouseX, safehouseZ)) {
                rewardTotal += 1000
                phase = MissionPhase.COMPLETE
            }
            MissionPhase.COMPLETE -> Unit
        }

        val title: String
        val objective: String
        val markerX: Float
        val markerZ: Float
        when (phase) {
            MissionPhase.REACH_CONTACT -> {
                title = "FIRST CONTACT"; objective = "Reach the contact point"
                markerX = contactX; markerZ = contactZ
            }
            MissionPhase.ELIMINATE_HOSTILES -> {
                title = "FIRST CONTACT"
                objective = "Defeat 2 hostiles (${(defeatedEnemies - phaseEnemyBaseline).coerceIn(0, 2)}/2)"
                markerX = playerX; markerZ = playerZ
            }
            MissionPhase.REACH_EXTRACTION -> {
                title = "FIRST CONTACT"; objective = "Reach the extraction point"
                markerX = extractionX; markerZ = extractionZ
            }
            MissionPhase.REACH_PATROL -> {
                title = "CITY PATROL"; objective = "Reach the patrol district"
                markerX = patrolX; markerZ = patrolZ
            }
            MissionPhase.CLEAR_PATROL -> {
                title = "CITY PATROL"
                objective = "Clear 1 hostile (${(defeatedEnemies - phaseEnemyBaseline).coerceIn(0, 1)}/1)"
                markerX = playerX; markerZ = playerZ
            }
            MissionPhase.REACH_SAFEHOUSE -> {
                title = "FINAL ESCAPE"; objective = "Reach the safehouse"
                markerX = safehouseX; markerZ = safehouseZ
            }
            MissionPhase.COMPLETE -> {
                title = "PROJECT AZAD"
                objective = "Story missions complete! Total reward: $rewardTotal credits"
                markerX = safehouseX; markerZ = safehouseZ
            }
        }
        return MissionStatus(title, objective, phase, markerX, markerZ, rewardTotal,
            phase == MissionPhase.COMPLETE)
    }

    private fun near(px: Float, pz: Float, tx: Float, tz: Float): Boolean {
        val dx = px - tx
        val dz = pz - tz
        return sqrt(dx * dx + dz * dz) <= 3.2f
    }
}
