package com.tcs.scanner.utils

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log

class VibrationUtils(private val context: Context) {
    private val vibrator: Vibrator? = getVibrator()
    private val tag = "VibrationUtils" // <-- ТЕПЕРЬ С МАЛЕНЬКОЙ БУКВЫ

    fun vibrateShort() {
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                it.vibrate(VibrationEffect.createOneShot(200, 255))
            } else {
                @Suppress("DEPRECATION")
                it.vibrate(200L) // <-- УБРАЛ ПРЕДУПРЕЖДЕНИЕ
            }
            Log.d(tag, "Короткая вибрация (200 мс)")
        } ?: Log.e(tag, "Vibrator is null!")
    }

    fun vibrateLong() {
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                it.vibrate(VibrationEffect.createOneShot(1500, 255))
            } else {
                @Suppress("DEPRECATION")
                it.vibrate(1500L) // <-- УБРАЛ ПРЕДУПРЕЖДЕНИЕ
            }
            Log.d(tag, "Длинная вибрация (1500 мс)")
        } ?: Log.e(tag, "Vibrator is null!")
    }

    @Suppress("DEPRECATION") // <-- ПОДАВЛЯЕМ ПРЕДУПРЕЖДЕНИЕ
    private fun getVibrator(): Vibrator? {
        return try {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } catch (e: Exception) {
            Log.e(tag, "Не удалось получить Vibrator", e)
            null
        }
    }
}