package com.tcs.scanner.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Единая палитра приложения ТСД Сканер.
 * Меняешь цвет тут → меняется во всём приложении.
 */
object ScannerColors {
    // Фоны
    val Background = Color(0xFF121212)
    val Surface = Color(0xFF1E1E1E)
    val SurfaceVariant = Color(0xFF2A2A2A)
    val Track = Color(0xFF333333)

    // Текст
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB0B0B0)
    val TextDisabled = Color(0xFF666666)

    // Статусы
    val Success = Color(0xFF4CAF50)
    val SuccessDark = Color(0xFF1B5E20)
    val InProgress = Color(0xFFFFA726)
    val Error = Color(0xFFE21D22)
    val Info = Color(0xFF2196F3)
    val NotStarted = Color(0xFFF44336)

    // Оверлей загрузки
    val Overlay = Color(0x88121212)
}