package com.projectazad.game

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var gameView: GameView
    private lateinit var hudOverlay: HudOverlay
    private val prefs by lazy { getSharedPreferences("project_azad_save", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()

        gameView = GameView(this)
        val root = FrameLayout(this)
        root.addView(gameView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        hudOverlay = HudOverlay(this, gameView)
        root.addView(hudOverlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        hudOverlay.minimapEnabled = prefs.getBoolean("minimap_enabled", true)
        setContentView(root)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::gameView.isInitialized) showPauseMenu() else super.onBackPressed()
    }

    private fun showPauseMenu() {
        gameView.setGamePaused(true)
        val options = arrayOf("Resume", "Save game", "Load game", "Settings")
        AlertDialog.Builder(this).setTitle("PROJECT AZAD — PAUSED")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> resumeGame()
                    1 -> saveGame()
                    2 -> loadGame()
                    3 -> showSettings()
                }
            }
            .setOnCancelListener { resumeGame() }
            .setOnDismissListener {
                // A selected action may open another dialog; only resume through its own action.
            }
            .show()
    }

    private fun resumeGame() {
        if (::gameView.isInitialized) gameView.setGamePaused(false)
    }

    private fun saveGame() {
        val state = gameView.hudSnapshot()
        prefs.edit()
            .putFloat("player_x", state.worldX)
            .putFloat("player_z", state.worldZ)
            .putBoolean("save_exists", true)
            .apply()
        Toast.makeText(this, "Position saved", Toast.LENGTH_SHORT).show()
        resumeGame()
    }

    private fun loadGame() {
        if (!prefs.getBoolean("save_exists", false)) {
            Toast.makeText(this, "No saved position found", Toast.LENGTH_SHORT).show()
        } else {
            gameView.restorePosition(
                prefs.getFloat("player_x", 0f),
                prefs.getFloat("player_z", GameConfig.START_PLAYER_Z)
            )
            Toast.makeText(this, "Saved position loaded", Toast.LENGTH_SHORT).show()
        }
        resumeGame()
    }

    private fun showSettings() {
        val enabled = prefs.getBoolean("minimap_enabled", true)
        AlertDialog.Builder(this).setTitle("Settings")
            .setMultiChoiceItems(arrayOf("Show minimap"), booleanArrayOf(enabled)) { _, _, checked ->
                prefs.edit().putBoolean("minimap_enabled", checked).apply()
                hudOverlay.minimapEnabled = checked
                hudOverlay.invalidate()
            }
            .setPositiveButton("Done") { _, _ -> resumeGame() }
            .setOnCancelListener { resumeGame() }
            .show()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUi()
            if (::hudOverlay.isInitialized) {
                hudOverlay.minimapEnabled = prefs.getBoolean("minimap_enabled", true)
            }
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
        if (::gameView.isInitialized) {
            gameView.onResume()
            gameView.setGamePaused(false)
        }
    }

    override fun onPause() {
        if (::gameView.isInitialized) gameView.onPause()
        super.onPause()
    }
}
