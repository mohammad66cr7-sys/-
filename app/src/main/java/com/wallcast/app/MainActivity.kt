package com.wallcast.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.view.ViewGroup
import kotlin.math.max
import kotlin.math.min

class MainActivity : AppCompatActivity() {
    private lateinit var root: FrameLayout
    private lateinit var preview: PreviewView
    private lateinit var stage: FrameLayout
    private lateinit var photo: ImageView
    private lateinit var playerView: PlayerView
    private var player: ExoPlayer? = null
    private var mediaUri: Uri? = null
    private var isVideo = false
    private var isFullscreen = false
    private var brightness = 100
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var startViewX = 0f
    private var startViewY = 0f

    private val pickMedia = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) showMedia(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildUi()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 41)
        }
    }

    private fun buildUi() {
        root = FrameLayout(this).apply { setBackgroundColor(Color.rgb(5, 12, 22)) }
        preview = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        root.addView(preview, FrameLayout.LayoutParams(-1, -1))

        stage = FrameLayout(this).apply {
            background = rounded(Color.argb(205, 8, 18, 32), 18)
            elevation = dp(12).toFloat()
        }
        val stageParams = FrameLayout.LayoutParams(dp(280), dp(190), Gravity.CENTER)
        root.addView(stage, stageParams)

        photo = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
            setBackgroundColor(Color.BLACK)
        }
        stage.addView(photo, FrameLayout.LayoutParams(-1, -1))

        playerView = PlayerView(this).apply {
            useController = true
            visibility = View.GONE
            setBackgroundColor(Color.BLACK)
        }
        stage.addView(playerView, FrameLayout.LayoutParams(-1, -1))
        installDrag(stage)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.argb(225, 7, 17, 31), 18)
            elevation = dp(16).toFloat()
        }
        val panelParams = FrameLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        panelParams.setMargins(dp(12), 0, dp(12), dp(14))
        root.addView(panel, panelParams)

        val heading = TextView(this).apply {
            text = "WALLCAST  •  نمایشگر مجازی"
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        panel.addView(heading)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        panel.addView(row)
        row.addView(makeButton("انتخاب رسانه") { pickMedia.launch("*/*") }, weightParams())
        row.addView(makeButton("چرخش ↻") { stage.rotation = (stage.rotation + 90f) % 360f }, weightParams())
        row.addView(makeButton(if (isFullscreen) "کوچک‌کردن" else "تمام‌صفحه") { toggleFullscreen() }, weightParams())

        val brightnessLabel = TextView(this).apply {
            text = "روشنایی نمایش: 100٪"
            setTextColor(Color.LTGRAY)
            textSize = 12f
            setPadding(dp(3), dp(7), 0, 0)
        }
        panel.addView(brightnessLabel)
        val seek = SeekBar(this).apply {
            max = 150
            progress = 100
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) {
                    brightness = value
                    val alpha = (0.25f + value / 150f * 0.75f).coerceIn(0.25f, 1f)
                    photo.alpha = alpha
                    playerView.alpha = alpha
                    brightnessLabel.text = "روشنایی نمایش: $value٪"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        panel.addView(seek)
        val hint = TextView(this).apply {
            text = "برای جابه‌جایی، پنجره را بکشید • صدا از بلندگوی گوشی یا خروجی بلوتوث پخش می‌شود"
            setTextColor(Color.LTGRAY)
            textSize = 10f
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, 0)
        }
        panel.addView(hint)
        setContentView(root)
    }

    private fun showMedia(uri: Uri) {
        mediaUri = uri
        val type = contentResolver.getType(uri) ?: ""
        isVideo = type.startsWith("video/")
        player?.release()
        player = null
        if (isVideo) {
            photo.visibility = View.GONE
            playerView.visibility = View.VISIBLE
            val exo = ExoPlayer.Builder(this).build()
            player = exo
            playerView.player = exo
            exo.setMediaItem(MediaItem.fromUri(uri))
            exo.prepare()
            exo.playWhenReady = true
        } else {
            playerView.player = null
            playerView.visibility = View.GONE
            photo.visibility = View.VISIBLE
            photo.setImageURI(uri)
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val cameraProvider = future.get()
                val useCase = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, useCase)
            } catch (_: Exception) {
                Toast.makeText(this, "راه‌اندازی دوربین ناموفق بود", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun installDrag(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchDownX = event.rawX
                    touchDownY = event.rawY
                    startViewX = v.x
                    startViewY = v.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val parent = v.parent as FrameLayout
                    val maxX = max(0f, (parent.width - v.width).toFloat())
                    val maxY = max(0f, (parent.height - v.height - dp(125)).toFloat())
                    v.x = min(max(0f, startViewX + event.rawX - touchDownX), maxX)
                    v.y = min(max(0f, startViewY + event.rawY - touchDownY), maxY)
                    true
                }
                else -> true
            }
        }
    }

    private fun toggleFullscreen() {
        isFullscreen = !isFullscreen
        val lp = stage.layoutParams as FrameLayout.LayoutParams
        lp.width = if (isFullscreen) -1 else dp(280)
        lp.height = if (isFullscreen) -1 else dp(190)
        lp.gravity = if (isFullscreen) Gravity.CENTER else Gravity.CENTER
        stage.layoutParams = lp
        stage.bringToFront()
        Toast.makeText(this, if (isFullscreen) "حالت تمام‌صفحه" else "حالت پنجره‌ای", Toast.LENGTH_SHORT).show()
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(0, 115, 145), 12)
            setPadding(dp(4), 0, dp(4), 0)
            setOnClickListener { action() }
        }

    private fun weightParams() = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
        setMargins(dp(3), 0, dp(3), 0)
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startCamera()
        else Toast.makeText(this, "برای نمایش محیط، دسترسی دوربین لازم است", Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        playerView.player = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
