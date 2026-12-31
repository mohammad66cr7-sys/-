package com.modernwarfare.game

import android.app.Activity
import android.os.Bundle
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.WindowManager
import kotlin.math.abs

class MainActivity : Activity() {
    private lateinit var gameSurface: GLSurfaceView
    private var activePointer = -1
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var leftSide = false
    private var moved = false
    private var downTime = 0L
    private lateinit var renderer: ModernWarfareRenderer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        renderer = ModernWarfareRenderer(applicationContext)
        gameSurface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 24, 0)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        setContentView(gameSurface)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (activePointer != -1) return true
                activePointer = event.getPointerId(index)
                startX = event.getX(index)
                startY = event.getY(index)
                lastX = startX
                lastY = startY
                leftSide = startX < gameSurface.width * 0.48f
                moved = false
                downTime = event.eventTime
                if (leftSide) postToGame { renderer.setMovement(0f, 0f) }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(activePointer)
                if (pointerIndex < 0) return true
                val x = event.getX(pointerIndex)
                val y = event.getY(pointerIndex)
                val dx = x - lastX
                val dy = y - lastY
                if (abs(x - startX) + abs(y - startY) > 12f) moved = true
                if (leftSide) {
                    val radius = (gameSurface.width * 0.16f).coerceAtLeast(52f)
                    postToGame { renderer.setMovement(((x - startX) / radius).coerceIn(-1f, 1f),
                        ((startY - y) / radius).coerceIn(-1f, 1f)) }
                } else {
                    postToGame { renderer.addLook(dx, dy) }
                }
                lastX = x
                lastY = y
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.getPointerId(index) == activePointer) {
                    if (leftSide) renderer.setMovement(0f, 0f)
                    else if (!moved && event.eventTime - downTime < 350L) postToGame { renderer.toggleCamera() }
                    activePointer = -1
                }
                return true
            }
        }
        return true
    }

    private fun postToGame(action: () -> Unit) {
        if (::gameSurface.isInitialized) gameSurface.queueEvent(action)
    }

    override fun onResume() {
        super.onResume()
        if (::gameSurface.isInitialized) gameSurface.onResume()
    }

    override fun onPause() {
        if (::gameSurface.isInitialized) gameSurface.onPause()
        super.onPause()
    }
}
