package com.sudokunoads.app.ui.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates soft, crisp offline synthesized UI sounds (zero audio asset bloat)
 * and gentle haptic feedback, honoring user toggles.
 */
class FeedbackManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Default)

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun tap(sound: Boolean, vibrate: Boolean) {
        if (sound) playTone(520.0, 35, 0.14f)
        if (vibrate) vibrateMs(14)
    }

    fun correct(sound: Boolean, vibrate: Boolean) {
        if (sound) playTone(680.0, 55, 0.18f)
        if (vibrate) vibrateMs(20)
    }

    fun unitComplete(sound: Boolean, vibrate: Boolean) {
        if (sound) playChord(listOf(523.25, 659.25, 783.99), 180)
        if (vibrate) vibratePattern(longArrayOf(0, 22, 30, 28))
    }

    fun error(sound: Boolean, vibrate: Boolean) {
        if (sound) playTone(210.0, 110, 0.22f)
        if (vibrate) vibratePattern(longArrayOf(0, 45, 40, 45))
    }

    fun win(sound: Boolean, vibrate: Boolean) {
        if (sound) {
            scope.launch {
                val notes = listOf(523.25, 659.25, 783.99, 1046.50)
                for (freq in notes) {
                    playToneSync(freq, 110, 0.22f)
                }
            }
        }
        if (vibrate) vibratePattern(longArrayOf(0, 30, 40, 45, 40, 70))
    }

    fun arrowEscape(sound: Boolean, vibrate: Boolean) {
        if (sound) {
            scope.launch {
                playToneSync(587.33, 55, 0.15f)
                playToneSync(880.0, 65, 0.15f)
            }
        }
        if (vibrate) vibrateMs(22)
    }

    private fun vibrateMs(ms: Long) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun vibratePattern(pattern: LongArray) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, amplitude: Float) {
        scope.launch { playToneSync(freqHz, durationMs, amplitude) }
    }

    private fun playChord(freqs: List<Double>, durationMs: Int) {
        scope.launch {
            runCatching {
                val sampleRate = 22050
                val numSamples = (sampleRate * durationMs) / 1000
                val pcm = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 14.0)
                    var sample = 0.0
                    for (f in freqs) sample += sin(2.0 * PI * f * t)
                    sample = (sample / freqs.size) * env * 0.22 * Short.MAX_VALUE
                    pcm[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                writePcm(pcm, sampleRate)
            }
        }
    }

    private fun playToneSync(freqHz: Double, durationMs: Int, amplitude: Float) {
        runCatching {
            val sampleRate = 22050
            val numSamples = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val attack = (i / (sampleRate * 0.005)).coerceAtMost(1.0)
                val decay = exp(-t * (1000.0 / durationMs) * 3.2)
                val v = sin(2.0 * PI * freqHz * t) * attack * decay * amplitude * Short.MAX_VALUE
                pcm[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writePcm(pcm, sampleRate)
        }
    }

    private fun writePcm(pcm: ShortArray, sampleRate: Int) {
        val byteLen = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteLen.coerceAtLeast(AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        Thread.sleep((pcm.size * 1000L / sampleRate) + 20L)
        track.stop()
        track.release()
    }
}
