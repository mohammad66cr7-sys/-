package com.projectazad.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Transparent Canvas HUD; it never consumes gameplay touch events. */
internal class HudOverlay(context: Context, private val gameView: GameView) : View(context) {
 private val panel = Paint(3).apply { color = Color.argb(178, 12, 18, 24) }
 private val text = Paint(3).apply { color = Color.WHITE; typeface = android.graphics.Typeface.DEFAULT_BOLD }
 private val muted = Paint(3).apply { color = Color.LTGRAY }
 private val track = Paint(3).apply { color = Color.argb(110, 255, 255, 255) }
 private val fill = Paint(3)
 private val rect = RectF()
 init { isClickable = false; isFocusable = false }
 override fun onDraw(canvas: Canvas) {
 super.onDraw(canvas)
 val s = gameView.hudSnapshot(); val d = resources.displayMetrics.density
 text.textSize = 13f*d; muted.textSize = 11f*d
 val l=14f*d; val t=12f*d; val w=190f*d
 rect.set(l,t,l+w,t+76f*d); canvas.drawRoundRect(rect,10f*d,10f*d,panel)
 canvas.drawText("PLAYER",l+12f*d,t+20f*d,text)
 canvas.drawText("HP ${s.playerHealth.toInt().coerceIn(0,100)}%",l+12f*d,t+40f*d,muted)
 rect.set(l+12f*d,t+49f*d,l+w-12f*d,t+58f*d); canvas.drawRoundRect(rect,4f*d,4f*d,track)
 fill.color=if(s.playerHealth<=25f) Color.rgb(220,65,55) else Color.rgb(54,190,105)
 rect.set(l+12f*d,t+49f*d,l+12f*d+(w-24f*d)*(s.playerHealth/GameConfig.PLAYER_HEALTH).coerceIn(0f,1f),t+58f*d)
 canvas.drawRoundRect(rect,4f*d,4f*d,fill)
 val right=width-14f*d; val aw=158f*d; rect.set(right-aw,t,right,t+76f*d); canvas.drawRoundRect(rect,10f*d,10f*d,panel)
 canvas.drawText(if(s.reloading) "RELOADING..." else "AMMO",right-aw+12f*d,t+20f*d,text)
 canvas.drawText("${s.ammo} / ${s.magazineSize}",right-aw+12f*d,t+43f*d,text)
 canvas.drawText("ENEMIES ${s.enemiesRemaining} | DOWN ${s.enemiesDefeated}",right-aw+12f*d,t+62f*d,muted)
 val status=if(s.inVehicle) "VEHICLE ${kotlin.math.abs(s.vehicleSpeed).toInt()} km/h  CONDITION ${s.vehicleHealth.toInt()}%" else "ON FOOT"
 text.textSize=12f*d; val sw=text.measureText(status)+22f*d
 rect.set((width-sw)/2f,height-42f*d,(width+sw)/2f,height-12f*d); canvas.drawRoundRect(rect,8f*d,8f*d,panel)
 canvas.drawText(status,(width-text.measureText(status))/2f,height-22f*d,text)
 val missionTop = height - 112f*d
 rect.set(14f*d, missionTop, 14f*d + 280f*d, missionTop + 58f*d)
 canvas.drawRoundRect(rect, 9f*d, 9f*d, panel)
 text.textSize = 12f*d
 canvas.drawText(s.missionTitle, 26f*d, missionTop + 20f*d, text)
 muted.textSize = 10f*d
 canvas.drawText(s.missionObjective, 26f*d, missionTop + 39f*d, muted)
 if (s.missionComplete) canvas.drawText("+${s.missionReward} CREDITS", 26f*d, missionTop + 52f*d, muted)
 postInvalidateOnAnimation()
 }
}
