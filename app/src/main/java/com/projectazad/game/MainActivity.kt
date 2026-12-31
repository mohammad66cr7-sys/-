package com.projectazad.game

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.widget.Toast
import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout

class MainActivity : Activity() {
    private lateinit var gameView: GameView
    private lateinit var hudOverlay: HudOverlay
    private val prefs by lazy { getSharedPreferences("project_azad_save", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
        gameView = GameView(this)
        val root = FrameLayout(this)
        root.addView(gameView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        hudOverlay = HudOverlay(this, gameView)
        root.addView(hudOverlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)
    }

    override fun onBackPressed() {
        showPauseMenu()
    }

    private fun showPauseMenu() {
        if (::gameView.isInitialized) gameView.onPause()
        val options = arrayOf("Resume", "Save game", "Load game", "Settings")
        AlertDialog.Builder(this).setTitle("PROJECT AZAD — PAUSED")
            .setItems(options) { _, which -> when (which) {
                0 -> gameView.onResume()
                1 -> saveGame()
                2 -> loadGame()
                3 -> showSettings()
            } }.setOnCancelListener { gameView.onResume() }.show()
    }

    private fun saveGame() {
        val state = gameView.hudSnapshot()
        prefs.edit().putFloat("player_x", state.worldX).putFloat("player_z", state.worldZ)
            .putBoolean("save_exists", true).apply()
        Toast.makeText(this, "Game saved", Toast.LENGTH_SHORT).show()
        gameView.onResume()
    }

    private fun loadGame() {
        if (!prefs.getBoolean("save_exists", false)) {
            Toast.makeText(this, "No saved game found", Toast.LENGTH_SHORT).show()
        } else {
            gameView.restorePosition(prefs.getFloat("player_x", 0f), prefs.getFloat("player_z", GameConfig.START_PLAYER_Z))
            Toast.makeText(this, "Position loaded", Toast.LENGTH_SHORT).show()
        }
        gameView.onResume()
    }

    private fun showSettings() {
        val enabled = prefs.getBoolean("minimap_enabled", true)
        AlertDialog.Builder(this).setTitle("Settings")
            .setMultiChoiceItems(arrayOf("Show minimap"), booleanArrayOf(enabled)) { _, _, checked ->
                prefs.edit().putBoolean("minimap_enabled", checked).apply()
                hudOverlay.minimapEnabled = checked
                hudOverlay.invalidate()
            }.setPositiveButton("Done") { _, _ -> gameView.onResume() }
            .setOnCancelListener { gameView.onResume() }.show()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUi()
            if (::hudOverlay.isInitialized) hudOverlay.minimapEnabled = prefs.getBoolean("minimap_enabled", true)
        }
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
    }

    override fun onResume() {
        super.onResume()
        if (::gameView.isInitialized) gameView.onResume()
    }

    override fun onPause() {
        if (::gameView.isInitialized) gameView.onPause()
        super.onPause()
    }
}
