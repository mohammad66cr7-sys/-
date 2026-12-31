package com.projectazad.game

import kotlin.math.sqrt

internal enum class MissionPhase { REACH_CONTACT, ELIMINATE_HOSTILES, REACH_EXTRACTION, COMPLETE }

internal data class MissionStatus(
    val title: String, val objective: String, val phase: MissionPhase,
    val markerX: Float, val markerZ: Float, val reward: Int, val completed: Boolean
)

/** First story mission: contact point, hostile encounter, then extraction. */
internal class MissionController {
    private val contactX = 0f
    private val contactZ = 11f
    private val extractionX = -12f
    private val extractionZ = 4f
    private val requiredHostiles = 2
    private var phase = MissionPhase.REACH_CONTACT
    private var rewardGranted = false
    val reward: Int get() = if (rewardGranted) 500 else 0

    fun update(playerX: Float, playerZ: Float, defeatedEnemies: Int): MissionStatus {
        when (phase) {
            MissionPhase.REACH_CONTACT -> if (near(playerX, playerZ, contactX, contactZ)) phase = MissionPhase.ELIMINATE_HOSTILES
            MissionPhase.ELIMINATE_HOSTILES -> if (defeatedEnemies >= requiredHostiles) phase = MissionPhase.REACH_EXTRACTION
            MissionPhase.REACH_EXTRACTION -> if (near(playerX, playerZ, extractionX, extractionZ)) {
                phase = MissionPhase.COMPLETE
                rewardGranted = true
            }
            MissionPhase.COMPLETE -> Unit
        }
        val target = when (phase) {
            MissionPhase.REACH_CONTACT -> Triple("Reach the contact point", contactX, contactZ)
            MissionPhase.ELIMINATE_HOSTILES -> Triple("Defeat $requiredHostiles hostiles ($defeatedEnemies/$requiredHostiles)", playerX, playerZ)
            MissionPhase.REACH_EXTRACTION -> Triple("Reach the extraction point", extractionX, extractionZ)
            MissionPhase.COMPLETE -> Triple("Mission complete! Reward: $reward credits", extractionX, extractionZ)
        }
        return MissionStatus("FIRST CONTACT", target.first, phase, target.second, target.third, reward, phase == MissionPhase.COMPLETE)
    }

    private fun near(px: Float, pz: Float, tx: Float, tz: Float): Boolean {
        val dx = px - tx
        val dz = pz - tz
        return sqrt(dx * dx + dz * dz) <= 3.2f
    }
}
