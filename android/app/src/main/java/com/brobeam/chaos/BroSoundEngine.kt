package com.brobeam.chaos

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

object BroSoundEngine {
    private val audioExecutor = Executors.newSingleThreadExecutor()

    fun triggerVibration(context: Context, shortPulse: Boolean = false) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (shortPulse) {
                    vibrator.vibrate(VibrationEffect.createOneShot(55L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    val timings = longArrayOf(0L, 90L, 55L, 140L, 45L, 210L)
                    val amps = intArrayOf(0, 255, 0, 220, 0, 255)
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
                }
            }
        } catch (_: Exception) {
        }
    }

    fun playMemeEffect(context: Context, moveId: String) {
        triggerVibration(context, shortPulse = false)
        if (!BroPrefs.isSoundEnabled(context)) return

        val soundType = BroMovePreset.all.firstOrNull { it.id == moveId }?.soundType ?: "boom"
        audioExecutor.execute {
            try {
                val sampleRate = 22050
                val pcm = synthesizePcm(soundType, sampleRate)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((pcm.size * 1000L / sampleRate) + 120L)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun synthesizePcm(type: String, sampleRate: Int): ShortArray {
        val duration = when (type) {
            "fart" -> 0.72
            "dap" -> 0.38
            "whistle" -> 0.55
            "honk" -> 0.48
            "modem" -> 0.65
            "alarm" -> 0.52
            else -> 0.62
        }
        val total = (sampleRate * duration).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        val modFreqs = doubleArrayOf(980.0, 1650.0, 2100.0, 1200.0, 2450.0, 840.0, 1850.0)

        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / total
            val s: Double = when (type) {
                "fart" -> {
                    val wobble = 58.0 + 22.0 * sin(2.0 * PI * 19.0 * t) - 18.0 * progress
                    phase += wobble / sampleRate
                    val saw = 2.0 * (phase - floor(phase + 0.5))
                    val flap = if (sin(2.0 * PI * 27.0 * t) > -0.2) 1.0 else 0.25
                    val env = sin(PI * (progress * 1.15).coerceAtMost(1.0))
                    tanh(saw * 2.4) * flap * env
                }
                "dap" -> {
                    val noise = Random.nextDouble(-1.0, 1.0) * exp(-t * 36.0)
                    val freq = 140.0 * exp(-t * 6.0) + 38.0
                    phase += freq / sampleRate
                    val sub = sin(2.0 * PI * phase) * exp(-t * 7.5)
                    tanh(noise * 1.6 + sub * 1.8)
                }
                "whistle" -> {
                    val freq = 380.0 + 920.0 * progress.pow(1.5)
                    phase += freq / sampleRate
                    sin(2.0 * PI * phase) * sin(PI * progress) * 0.85
                }
                "honk" -> {
                    val active = if (progress < 0.42 || progress > 0.54) 1.0 else 0.05
                    val f1 = if (progress < 0.5) 310.0 else 262.0
                    val raw = sin(2.0 * PI * f1 * t) + 0.5 * sin(2.0 * PI * f1 * 2.0 * t) + 0.35 * sin(2.0 * PI * f1 * 3.0 * t)
                    tanh(raw * 1.4) * active * 0.85
                }
                "modem" -> {
                    val step = (t * 16.0).toInt()
                    val f = modFreqs[step % modFreqs.size]
                    phase += f / sampleRate
                    (if (sin(2.0 * PI * phase) > 0) 0.65 else -0.65) * (1.0 - 0.3 * progress)
                }
                "alarm" -> {
                    val f = if ((t * 9.0).toInt() % 2 == 0) 880.0 else 620.0
                    phase += f / sampleRate
                    tanh(sin(2.0 * PI * phase) * 2.2) * 0.8
                }
                else -> {
                    val freq = 96.0 * exp(-t * 3.4) + 33.0
                    phase += freq / sampleRate
                    tanh(sin(2.0 * PI * phase) * 3.2) * exp(-t * 3.2)
                }
            }
            out[i] = (s.coerceIn(-1.0, 1.0) * 31000.0).toInt().toShort()
        }
        return out
    }
}
