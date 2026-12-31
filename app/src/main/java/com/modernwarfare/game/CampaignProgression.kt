package com.modernwarfare.game

/** Local campaign XP and rank progression. Rewards are idempotent per mission ID. */
internal data class ProgressionSnapshot(
    val experience: Int,
    val rank: String,
    val nextRankExperience: Int,
    val missionsCompleted: Int
)

internal class CampaignProgression(
    initialExperience: Int = 0,
    completedMissionIds: Set<String> = emptySet()
) {
    private val completed = completedMissionIds.toMutableSet()
    var experience: Int = initialExperience.coerceAtLeast(0)
        private set

    fun completeMission(missionId: String, reward: Int = 500): Boolean {
        require(missionId.isNotBlank() && reward >= 0)
        if (!completed.add(missionId)) return false
        experience = (experience.toLong() + reward).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return true
    }

    fun snapshot(): ProgressionSnapshot {
        val tiers = listOf(0 to "سرباز", 500 to "سرباز یکم", 1500 to "سرجوخه", 3000 to "گروهبان", 6000 to "ستوان")
        val current = tiers.last { experience >= it.first }
        val next = tiers.firstOrNull { experience < it.first }?.first ?: current.first + 3000
        return ProgressionSnapshot(experience, current.second, next, completed.size)
    }

    fun completedMissionIds(): Set<String> = completed.toSet()
}
