package com.modernwarfare.game

import android.app.Activity
import android.os.Bundle
import android.opengl.GLSurfaceView

class MainActivity : Activity() {
    private lateinit var gameSurface: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gameSurface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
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
