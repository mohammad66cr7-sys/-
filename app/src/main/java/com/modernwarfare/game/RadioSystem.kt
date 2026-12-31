package com.modernwarfare.game

/** Persian radio/briefing layer. Messages are triggered by real mission state changes. */
enum class RadioPriority { INFO, WARNING, CRITICAL }

data class RadioMessage(
    val speaker: String,
    val text: String,
    val priority: RadioPriority = RadioPriority.INFO,
    val durationSeconds: Float = 5.5f
)

data class RadioSnapshot(
    val speaker: String,
    val text: String,
    val priority: RadioPriority,
    val visible: Boolean
)

internal class RadioController {
    private var current: RadioMessage? = RadioMessage(
        "فرمانده", "واحد یک، صدای من را دارید؟ مأموریت آغاز شده؛ به نقطه تجمع حرکت کنید.",
        RadioPriority.INFO, 7f
    )
    private var remaining = 7f
    private var lastObjectiveIndex = 0
    private var lastStatus = MissionStatus.ACTIVE
    private val queue = ArrayDeque<RadioMessage>()

    fun update(deltaSeconds: Float) {
        if (deltaSeconds > 0f) remaining -= deltaSeconds.coerceAtMost(0.25f)
        if (remaining <= 0f) showNext()
    }

    fun observeMission(snapshot: MissionSnapshot) {
        if (snapshot.status != lastStatus) {
            lastStatus = snapshot.status
            when (snapshot.status) {
                MissionStatus.COMPLETED -> enqueue(RadioMessage(
                    "فرمانده", "آفرین سرباز. تمام اهداف انجام شد؛ عملیات با موفقیت به پایان رسید.",
                    RadioPriority.INFO, 7f
                ))
                MissionStatus.FAILED -> enqueue(RadioMessage(
                    "فرمانده", "هشدار! عملیات ناموفق شد. ارتباط را حفظ کنید.",
                    RadioPriority.CRITICAL, 7f
                ))
                else -> Unit
            }
        }
        if (snapshot.status == MissionStatus.ACTIVE && snapshot.objectiveIndex != lastObjectiveIndex) {
            lastObjectiveIndex = snapshot.objectiveIndex
            val line = when (snapshot.objectiveIndex) {
                2 -> "نقطه تجمع تأیید شد. انبار مهمات را پیدا کنید و تدارکات را بردارید."
                3 -> "تدارکات دریافت شد. به‌سمت محدوده خروج حرکت کنید."
                else -> "هدف عملیاتی به‌روزرسانی شد. طبق نشانگر مأموریت پیش بروید."
            }
            enqueue(RadioMessage("فرمانده", line, RadioPriority.INFO, 6f))
        }
    }

    fun reportWarning(text: String) {
        enqueue(RadioMessage("مرکز فرماندهی", text, RadioPriority.WARNING, 6f))
    }

    fun reportCritical(text: String) {
        enqueue(RadioMessage("مرکز فرماندهی", text, RadioPriority.CRITICAL, 7f))
    }

    fun snapshot(): RadioSnapshot {
        val message = current
        return RadioSnapshot(
            message?.speaker ?: "رادیو",
            message?.text ?: "",
            message?.priority ?: RadioPriority.INFO,
            message != null && remaining > 0f
        )
    }

    private fun enqueue(message: RadioMessage) {
        if (current == null || remaining <= 0f) {
            current = message
            remaining = message.durationSeconds
        } else {
            if (queue.size >= 4) queue.removeFirst()
            queue.addLast(message)
        }
    }

    private fun showNext() {
        if (queue.isEmpty()) {
            current = null
            remaining = 0f
        } else {
            current = queue.removeFirst()
            remaining = current!!.durationSeconds
        }
    }
}
