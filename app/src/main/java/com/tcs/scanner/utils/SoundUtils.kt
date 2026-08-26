package com.tcs.scanner.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log

class SoundUtils(private val context: Context) {
    private val tag = "SoundUtils"
    private var loadedSoundId: Int = 0
    private var isLoaded = false
    private var errorSoundId: Int = 0

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build().apply {
            setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0 && sampleId == loadedSoundId) {
                    isLoaded = true
                    Log.d(tag, "Звук успешно загружен в SoundPool")
                } else {
                    Log.e(tag, "Ошибка загрузки звука, статус: $status")
                }
            }
        }

    fun setErrorSoundId(rawResId: Int) {
        if (rawResId == 0) return
        errorSoundId = rawResId
        loadSound(errorSoundId)
    }

    fun loadSound(rawResId: Int) {
        if (rawResId == 0) return
        try {
            isLoaded = false
            loadedSoundId = soundPool.load(context, rawResId, 1)
        } catch (e: Exception) {
            Log.e(tag, "Ошибка при загрузке звука", e)
        }
    }

    fun playErrorSound() {
        if (errorSoundId == 0) {
            Log.w(tag, "Звук ошибки не задан")
            return
        }
        playSound(errorSoundId)
    }

    fun playSound(rawResId: Int) {
        try {
            if (rawResId == 0) return

            if (loadedSoundId == 0) {
                loadSound(rawResId)
            }

            if (isLoaded) {
                soundPool.play(loadedSoundId, 1.0f, 1.0f, 0, 0, 1.0f)
                Log.d(tag, "Звук воспроизведён")
            } else {
                soundPool.play(loadedSoundId, 1.0f, 1.0f, 0, 0, 1.0f)
            }
        } catch (e: Exception) {
            Log.e(tag, "Ошибка при воспроизведении звука", e)
        }
    }

    fun release() {
        try {
            soundPool.release()
        } catch (e: Exception) {
            Log.e(tag, "Ошибка при освобождении SoundPool", e)
        }
    }
}