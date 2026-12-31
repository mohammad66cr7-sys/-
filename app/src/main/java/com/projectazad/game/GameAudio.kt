package com.projectazad.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Small procedural PCM sound bank; all effects are synthesized locally. */
internal class GameAudio(context: Context) {
    private val shot = makeTrack(shotSamples())
    private val impact = makeTrack(impactSamples())
    private val engine = makeTrack(engineSamples(), true)
    private val cityAmbience = makeTrack(cityAmbienceSamples(), true)
    private var ambienceRunning = false
    private var engineRunning = false
    private var released = false

    private fun makeTrack(samples: ShortArray, loop: Boolean = false): AudioTrack {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
        if (loop) track.setLoopPoints(0, samples.size, -1)
        track.setVolume(0.7f)
        return track
    }

    fun playShot() = replay(shot)
    fun playImpact() = replay(impact)

    private fun replay(track: AudioTrack) {
        if (released) return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    fun updateEngine(active: Boolean, speed: Float) {
        if (released) return
        if (active) {
            runCatching {
                val volume = (0.12f + abs(speed) / 26f * 0.48f).coerceIn(0.12f, 0.6f)
                engine.setVolume(volume)
                if (!engineRunning) {
                    engine.setPlaybackHeadPosition(0)
                    engine.play()
                    engineRunning = true
                }
            }
        } else if (engineRunning) {
            runCatching { engine.pause(); engine.setPlaybackHeadPosition(0) }
            engineRunning = false
        }
    }

    fun updateCityAmbience(active: Boolean, nightFactor: Float) {
        if (released) return
        if (active) {
            runCatching {
                cityAmbience.setVolume((0.045f + nightFactor.coerceIn(0f, 1f) * 0.055f).coerceIn(0f, 0.12f))
                if (!ambienceRunning) {
                    cityAmbience.setPlaybackHeadPosition(0)
                    cityAmbience.play()
                    ambienceRunning = true
                }
            }
        } else if (ambienceRunning) {
            runCatching { cityAmbience.pause(); cityAmbience.setPlaybackHeadPosition(0) }
            ambienceRunning = false
        }
    }

    fun pause() {
        if (engineRunning) runCatching { engine.pause() }
        if (ambienceRunning) runCatching { cityAmbience.pause() }
    }

    fun resume() {
        // Looping tracks are restarted by the render loop after resume.
        engineRunning = false
        ambienceRunning = false
    }

    fun release() {
        if (released) return
        released = true
        listOf(shot, impact, engine, cityAmbience).forEach { runCatching { it.release() } }
    }

    private fun shotSamples(): ShortArray = synth(0.13f) { t, duration ->
        val envelope = (1.0 - t / duration).coerceAtLeast(0.0)
        val frequency = 145.0 - 85.0 * (t / duration)
        (sin(2.0 * PI * frequency * t) * envelope * 0.72).toFloat()
    }

    private fun impactSamples(): ShortArray = synth(0.19f) { t, duration ->
        val envelope = (1.0 - t / duration).coerceAtLeast(0.0)
        val noise = sin(t * 913.0) * 0.42 + sin(t * 1731.0) * 0.25
        (noise * envelope).toFloat()
    }

    private fun engineSamples(): ShortArray = synth(0.32f) { t, _ ->
        (sin(2.0 * PI * 68.0 * t) * 0.32 + sin(2.0 * PI * 136.0 * t) * 0.12).toFloat()
    }

    private fun cityAmbienceSamples(): ShortArray = synth(1.2f) { t, _ ->
        val distantTraffic = sin(2.0 * PI * 54.0 * t) * 0.20
        val lowUrbanRumble = sin(2.0 * PI * 83.0 * t) * 0.11
        val softAirTone = sin(2.0 * PI * 171.0 * t) * 0.035
        (distantTraffic + lowUrbanRumble + softAirTone).toFloat()
    }

    private fun synth(seconds: Float, sample: (Double, Double) -> Float): ShortArray {
        val count = (SAMPLE_RATE * seconds).toInt().coerceAtLeast(1)
        val result = ShortArray(count)
        for (i in result.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val value = sample(t, seconds.toDouble()).coerceIn(-1f, 1f)
            result[i] = (value * Short.MAX_VALUE).toInt().toShort()
        }
        return result
    }

    private companion object {
        const val SAMPLE_RATE = 22050
    }
}
