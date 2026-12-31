package com.modernwarfare.game

import kotlin.math.sqrt

enum class MissionStatus { LOCKED, ACTIVE, COMPLETED, FAILED }
enum class ObjectiveType { REACH_LOCATION, INTERACT_WITH_OBJECT, ELIMINATE_TARGET, SURVIVE }
enum class ObjectiveStatus { PENDING, ACTIVE, COMPLETED }

data class MissionObjective(
    val id: String,
    val title: String,
    val type: ObjectiveType,
    val targetX: Float? = null,
    val targetZ: Float? = null,
    val radius: Float = 2.0f,
    val targetObjectId: String? = null,
    val requiredCount: Int = 1,
    val description: String = title
)

data class ObjectiveProgress(
    val objective: MissionObjective,
    val status: ObjectiveStatus,
    val progress: Int
)

data class MissionSnapshot(
    val title: String,
    val status: MissionStatus,
    val objectiveTitle: String,
    val objectiveIndex: Int,
    val objectiveCount: Int,
    val completed: Int,
    val message: String
)

/** Deterministic campaign progression. Gameplay systems report events; unsupported event types stay pending. */
internal class MissionController(
    private val title: String = "عملیات سپیده‌دم",
    objectives: List<MissionObjective> = firstMissionObjectives()
) {
    private val objectives = objectives.toList()
    private val progress = IntArray(objectives.size)
    private var activeIndex = 0
    private var status = MissionStatus.ACTIVE
    private var message = "ماموریت آغاز شد"

    init {
        require(this.objectives.isNotEmpty()) { "A mission needs at least one objective" }
        require(this.objectives.map { it.id }.distinct().size == this.objectives.size) { "Objective IDs must be unique" }
        require(this.objectives.all { it.requiredCount > 0 && it.radius > 0f }) { "Invalid objective requirements" }
    }

    fun updatePlayerPosition(x: Float, z: Float) {
        if (status != MissionStatus.ACTIVE) return
        val objective = objectives[activeIndex]
        if (objective.type == ObjectiveType.REACH_LOCATION) {
            val tx = objective.targetX ?: return
            val tz = objective.targetZ ?: return
            val dx = x - tx
            val dz = z - tz
            if (sqrt(dx * dx + dz * dz) <= objective.radius) completeCurrent("نقطه هدف رسیدی")
        }
    }

    fun reportInteraction(objectId: String?) {
        if (status != MissionStatus.ACTIVE || objectId == null) return
        val objective = objectives[activeIndex]
        if (objective.type == ObjectiveType.INTERACT_WITH_OBJECT && objective.targetObjectId == objectId) {
            completeCurrent("هدف تعامل انجام شد")
        }
    }

    fun reportElimination(targetId: String) {
        if (status != MissionStatus.ACTIVE) return
        val objective = objectives[activeIndex]
        if (objective.type == ObjectiveType.ELIMINATE_TARGET && objective.targetObjectId == targetId) {
            progress[activeIndex] = (progress[activeIndex] + 1).coerceAtMost(objective.requiredCount)
            if (progress[activeIndex] >= objective.requiredCount) completeCurrent("منطقه پاک‌سازی شد")
        }
    }

    fun restore(savedIndex: Int, savedStatus: String) {
        activeIndex = savedIndex.coerceIn(0, objectives.lastIndex)
        status = runCatching { MissionStatus.valueOf(savedStatus) }.getOrDefault(MissionStatus.ACTIVE)
        if (status == MissionStatus.LOCKED) status = MissionStatus.ACTIVE
        message = when (status) {
            MissionStatus.COMPLETED -> "تمام اهداف ماموریت انجام شد"
            MissionStatus.FAILED -> "ماموریت ناموفق بود"
            else -> "بازی از محل ذخیره ادامه پیدا کرد"
        }
    }

    fun saveIndex(): Int = if (status == MissionStatus.COMPLETED) objectives.lastIndex else activeIndex
    fun saveStatus(): String = status.name

    fun fail(reason: String) {
        if (status == MissionStatus.ACTIVE) {
            status = MissionStatus.FAILED
            message = reason
        }
    }

    fun snapshot(): MissionSnapshot {
        val current = objectives.getOrNull(activeIndex)
        val completed = progress.count { it > 0 } // Objective completion is reflected by advancing the active index.
        val displayTitle = when (status) {
            MissionStatus.COMPLETED -> "ماموریت با موفقیت انجام شد"
            MissionStatus.FAILED -> "ماموریت ناموفق بود"
            else -> current?.title ?: "هدف نامشخص"
        }
        return MissionSnapshot(title, status, displayTitle, (activeIndex + 1).coerceAtMost(objectives.size), objectives.size,
            if (status == MissionStatus.COMPLETED) objectives.size else activeIndex, message)
    }

    private fun completeCurrent(note: String) {
        message = note
        activeIndex++
        if (activeIndex >= objectives.size) {
            activeIndex = objectives.lastIndex
            status = MissionStatus.COMPLETED
            message = "تمام اهداف ماموریت انجام شد"
        }
    }

    companion object {
        fun firstMissionObjectives() = listOf(
            MissionObjective("rally", "به نقطه تجمع برس", ObjectiveType.REACH_LOCATION,
                targetX = 0f, targetZ = 6f, radius = 2.2f,
                description = "به نقطه تجمع در خیابان اصلی برو."),
            MissionObjective("ammo", "مهمات را از انبار بردار", ObjectiveType.INTERACT_WITH_OBJECT,
                targetObjectId = "ammo_cache_a",
                description = "به انبار مهمات نزدیک شو و دکمه تعامل را بزن."),
            MissionObjective("extract", "به محدوده خروج برس", ObjectiveType.REACH_LOCATION,
                targetX = 0f, targetZ = -24f, radius = 3f,
                description = "از خیابان اصلی به محدوده خروج حرکت کن.")
        )
    }
}
