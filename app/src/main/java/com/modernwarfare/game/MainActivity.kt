package com.modernwarfare.game

import android.app.Activity
import android.os.Bundle
import android.opengl.GLSurfaceView
import android.view.WindowManager

class MainActivity : Activity() {
    private lateinit var gameSurface: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        gameSurface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 24, 0)
            preserveEGLContextOnPause = true
            setRenderer(ModernWarfareRenderer())
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        setContentView(gameSurface)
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
