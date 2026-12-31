package com.modernwarfare.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.IOException

/**
 * Optional asset-backed sound bank. Missing files are safely skipped until authored
 * OGG assets are supplied under assets/audio; no placeholder tones are played.
 */
internal class GameAudio(context: Context) {
    private val soundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val sounds = mutableMapOf<String, Int>()
    private val ready = mutableSetOf<Int>()

    init {
        val assets = context.applicationContext.assets
        val files = mapOf(
            "footstep" to "audio/footstep_concrete.ogg",
            "rifle_fire" to "audio/rifle_fire.ogg",
            "reload" to "audio/reload_rifle.ogg",
            "dry_fire" to "audio/dry_fire.ogg"
        )
        files.forEach { (key, path) ->
            try {
                assets.openFd(path).use { descriptor ->
                    val soundId = soundPool.load(descriptor, 1)
                    if (soundId != 0) sounds[key] = soundId
                }
            } catch (_: IOException) {
                // Asset is intentionally optional during the audio integration milestone.
            }
        }
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) ready += sampleId
        }
    }

    fun play(key: String, volume: Float = 1f) {
        val id = sounds[key] ?: return
        if (id in ready) soundPool.play(id, volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f), 1, 0, 1f)
    }

    fun release() {
        soundPool.release()
        sounds.clear()
        ready.clear()
    }
}
