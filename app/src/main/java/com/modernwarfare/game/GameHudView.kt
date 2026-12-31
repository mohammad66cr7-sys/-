package com.modernwarfare.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/** Lightweight Persian HUD overlay. Drawing and hit targets are resolution-independent. */
internal class GameHudView(
    context: Context,
    private val onInteract: () -> Unit,
    private val onFire: () -> Unit,
    private val onReload: () -> Unit
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val button = RectF()
    private val fireButton = RectF()
    private val reloadButton = RectF()
    private var health = 100
    private var reserveAmmo = 60
    private var magazineAmmo = 30
    private var weaponAction = WeaponAction.READY
    private var enemiesAlive = 2
    private var equipment = 1
    private var prompt = "در حال جست‌وجوی محیط..."
    private var message = "برای تغییر دید، روی صفحه ضربه بزن"
    private var cover = false
    private var missionTitle = "عملیات سپیده‌دم"
    private var missionObjective = "در حال آماده‌سازی ماموریت"
    private var missionStatus = MissionStatus.ACTIVE
    private var radioSpeaker = "فرمانده"
    private var radioLine = ""
    private var radioPriority = RadioPriority.INFO
    private var radioVisible = false
    private var rank = "سرباز"
    private var experience = 0
    private var missionsCompleted = 0

    fun update(supplies: PlayerSupplies, nearby: WorldObject?, resultMessage: String? = null, inCover: Boolean = cover, mission: MissionSnapshot? = null, radio: RadioSnapshot? = null, weapon: WeaponSnapshot? = null, enemyCount: Int = enemiesAlive, progression: ProgressionSnapshot? = null) {
        health = supplies.health.coerceIn(0, 100)
        reserveAmmo = supplies.reserveAmmo.coerceAtLeast(0)
        equipment = supplies.equipmentCharges.coerceAtLeast(0)
        cover = inCover
        enemiesAlive = enemyCount.coerceAtLeast(0)
        prompt = when (nearby?.type) {
            WorldObjectType.AMMO_CACHE -> "تعامل: دریافت مهمات"
            WorldObjectType.MEDKIT -> "تعامل: جعبه کمک‌های اولیه"
            WorldObjectType.EQUIPMENT_CACHE -> "تعامل: دریافت تجهیزات"
            WorldObjectType.COVER -> if (cover) "تعامل: خروج از پوشش" else "تعامل: پناه گرفتن"
            WorldObjectType.DOOR -> if (nearby.open) "تعامل: بستن در" else "تعامل: باز کردن در"
            null -> "چیزی برای تعامل نزدیک نیست"
        }
        if (resultMessage != null) message = resultMessage
        if (weapon != null) {
            magazineAmmo = weapon.magazineAmmo
            reserveAmmo = weapon.reserveAmmo
            weaponAction = weapon.action
        }
        if (radio != null) {
            radioSpeaker = radio.speaker
            radioLine = radio.text
            radioPriority = radio.priority
            radioVisible = radio.visible
        }
        if (progression != null) {
            rank = progression.rank
            experience = progression.experience
            missionsCompleted = progression.missionsCompleted
        }
        if (mission != null) {
            missionTitle = mission.title
            missionObjective = "${mission.objectiveIndex}/${mission.objectiveCount}  ${mission.objectiveTitle}"
            missionStatus = mission.status
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = resources.displayMetrics.density
        val pad = 14f * s
        val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB9000000.toInt() }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F5F0.toInt(); textSize = 14f * s; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD) }
        val small = Paint(text).apply { textSize = 11f * s; typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL) }
        val width = min(width.toFloat(), 360f * s)
        val left = pad
        val top = pad
        canvas.drawRoundRect(left, top, left + width, top + 82f * s, 12f * s, 12f * s, panel)
        canvas.drawText("سلامتی  $health / 100", left + 12f * s, top + 22f * s, text)
        val bar = RectF(left + 12f * s, top + 31f * s, left + width - 12f * s, top + 39f * s)
        canvas.drawRoundRect(bar, 4f * s, 4f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF555555.toInt() })
        bar.right = bar.left + bar.width() * health / 100f
        canvas.drawRoundRect(bar, 4f * s, 4f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (health < 30) 0xFFE34B43.toInt() else 0xFF65B86A.toInt() })
        canvas.drawText("خشاب: $magazineAmmo     ذخیره: $reserveAmmo     تجهیزات: $equipment", left + 12f * s, top + 60f * s, small)
        canvas.drawText((if (cover) "وضعیت: در پوشش" else "وضعیت: آزاد") + "     دشمنان: $enemiesAlive", left + 12f * s, top + 76f * s, small)
        val missionY = top + 98f * s
        canvas.drawRoundRect(left, missionY, left + width, missionY + 55f * s, 10f * s, 10f * s, panel)
        canvas.drawText(missionTitle, left + 12f * s, missionY + 21f * s, text)
        val statusText = when (missionStatus) {
            MissionStatus.COMPLETED -> "ماموریت کامل شد"
            MissionStatus.FAILED -> "ماموریت شکست خورد"
            else -> missionObjective
        }
        canvas.drawText(statusText, left + 12f * s, missionY + 42f * s, small)

        canvas.drawText("رتبه: $rank   تجربه: $experience   ماموریت‌های کامل: $missionsCompleted", left + 12f * s, missionY + 68f * s, small)

        if (radioVisible && radioLine.isNotBlank()) {
            val radioTop = height - 142f * s
            canvas.drawRoundRect(left, radioTop, left + width, radioTop + 62f * s,
                10f * s, 10f * s, panel)
            val radioTitle = Paint(text).apply {
                color = when (radioPriority) {
                    RadioPriority.INFO -> 0xFF9FD4FF.toInt()
                    RadioPriority.WARNING -> 0xFFFFD166.toInt()
                    RadioPriority.CRITICAL -> 0xFFFF7770.toInt()
                }
            }
            canvas.drawText("ارتباط رادیویی • $radioSpeaker", left + 12f * s, radioTop + 21f * s, radioTitle)
            val radioBody = Paint(small).apply { textSize = 10f * s }
            val safeLine = if (radioLine.length > 52) radioLine.take(49) + "..." else radioLine
            canvas.drawText(safeLine, left + 12f * s, radioTop + 44f * s, radioBody)
        }

        val bh = 54f * s
        val gap = 7f * s
        val bw = ((this.width - pad * 2f - gap * 2f) / 3f).coerceAtLeast(76f * s)
        val buttonTop = height - bh - pad
        fireButton.set(pad, buttonTop, pad + bw, height - pad)
        reloadButton.set(pad + bw + gap, buttonTop, pad + bw * 2f + gap, height - pad)
        button.set(pad + (bw + gap) * 2f, buttonTop, this.width - pad, height - pad)
        canvas.drawRoundRect(fireButton, 11f * s, 11f * s, panel)
        canvas.drawRoundRect(reloadButton, 11f * s, 11f * s, panel)
        canvas.drawRoundRect(button, 11f * s, 11f * s, panel)
        text.textAlign = Paint.Align.CENTER
        canvas.drawText("شلیک", fireButton.centerX(), fireButton.centerY() + 5f * s, text)
        canvas.drawText("تعویض خشاب", reloadButton.centerX(), reloadButton.centerY() + 5f * s, small)
        canvas.drawText("تعامل", button.centerX(), button.centerY() - 3f * s, text)
        small.textAlign = Paint.Align.CENTER
        canvas.drawText(prompt, button.centerX(), button.centerY() + 16f * s, small)
        text.textAlign = Paint.Align.LEFT
        small.textAlign = Paint.Align.LEFT
        canvas.drawText(message, pad, height - bh - 8f * s, small)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN &&
            (button.contains(event.x, event.y) || fireButton.contains(event.x, event.y) || reloadButton.contains(event.x, event.y))) return true
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            when {
                button.contains(event.x, event.y) -> onInteract()
                fireButton.contains(event.x, event.y) -> onFire()
                reloadButton.contains(event.x, event.y) -> onReload()
            }
            return true
        }
        return false
    }
}
