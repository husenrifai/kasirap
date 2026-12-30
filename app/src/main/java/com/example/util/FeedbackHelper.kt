package com.example.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class FeedbackHelper(private val context: Context) {
    private val toneGenerator: ToneGenerator? by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85) }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun vibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun scanSuccess(soundEnabled: Boolean, vibrateEnabled: Boolean) {
        if (soundEnabled) {
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 90) }
        }
        if (vibrateEnabled) {
            vibrate(60L)
        }
    }

    fun scanWarning(soundEnabled: Boolean, vibrateEnabled: Boolean) {
        if (soundEnabled) {
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 160) }
        }
        if (vibrateEnabled) {
            vibrate(140L)
        }
    }

    private fun vibrate(durationMs: Long) {
        runCatching {
            val v = vibrator() ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
    }
}
