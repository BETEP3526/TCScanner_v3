package com.tcs.scanner.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeId(val title: String, val subtitle: String) {
    NIGHT("Ночь", "Склад, мало света"),
    DAY("День", "Яркий цех"),
    TERMINAL("Терминал", "Янтарный ТСД")
}

data class ScannerPalette(
    val Background: Color,
    val Surface: Color,
    val SurfaceVariant: Color,
    val Track: Color,
    val TextPrimary: Color,
    val TextSecondary: Color,
    val TextDisabled: Color,
    val Success: Color,
    val SuccessDark: Color,
    val InProgress: Color,
    val Error: Color,
    val Info: Color,
    val NotStarted: Color,
    val Warning: Color,
    val Overlay: Color,
    val Accent: Color,
    val OnAccent: Color,
    val Bar: Color
)

object Palettes {
    val Night = ScannerPalette(
        Background = Color(0xFF0E1116),
        Surface = Color(0xFF161B22),
        SurfaceVariant = Color(0xFF1F2630),
        Track = Color(0xFF2C3440),
        TextPrimary = Color(0xFFF2F4F7),
        TextSecondary = Color(0xFF9AA4B2),
        TextDisabled = Color(0xFF667085),
        Success = Color(0xFF3DDC84),
        SuccessDark = Color(0xFF143D2A),
        InProgress = Color(0xFFFFB020),
        Error = Color(0xFFFF5A5F),
        Info = Color(0xFF4DA3FF),
        NotStarted = Color(0xFFFF7A59),
        Warning = Color(0xFFFFB020),
        Overlay = Color(0x990E1116),
        Accent = Color(0xFF3DDC84),
        OnAccent = Color(0xFF06210F),
        Bar = Color(0xFF12171E)
    )

    val Day = ScannerPalette(
        Background = Color(0xFFF3F5F8),
        Surface = Color(0xFFFFFFFF),
        SurfaceVariant = Color(0xFFE8EDF3),
        Track = Color(0xFFD0D7E0),
        TextPrimary = Color(0xFF12161C),
        TextSecondary = Color(0xFF5C6775),
        TextDisabled = Color(0xFF8B95A3),
        Success = Color(0xFF1B8A4A),
        SuccessDark = Color(0xFFD5F3E3),
        InProgress = Color(0xFFC47B00),
        Error = Color(0xFFC62828),
        Info = Color(0xFF1565C0),
        NotStarted = Color(0xFFD84315),
        Warning = Color(0xFFC47B00),
        Overlay = Color(0x99F3F5F8),
        Accent = Color(0xFF1B8A4A),
        OnAccent = Color(0xFFFFFFFF),
        Bar = Color(0xFFFFFFFF)
    )

    val Terminal = ScannerPalette(
        Background = Color(0xFF0C0B08),
        Surface = Color(0xFF16140E),
        SurfaceVariant = Color(0xFF221F16),
        Track = Color(0xFF3A3424),
        TextPrimary = Color(0xFFFFE7A3),
        TextSecondary = Color(0xFFC4B07A),
        TextDisabled = Color(0xFF7A704E),
        Success = Color(0xFFFFB000),
        SuccessDark = Color(0xFF3A2A00),
        InProgress = Color(0xFFFFD36A),
        Error = Color(0xFFFF6B4A),
        Info = Color(0xFF7AD0FF),
        NotStarted = Color(0xFFFF8A5B),
        Warning = Color(0xFFFFD36A),
        Overlay = Color(0x990C0B08),
        Accent = Color(0xFFFFB000),
        OnAccent = Color(0xFF1A1400),
        Bar = Color(0xFF120F0A)
    )
}

fun AppThemeId.toPalette(): ScannerPalette = when (this) {
    AppThemeId.NIGHT -> Palettes.Night
    AppThemeId.DAY -> Palettes.Day
    AppThemeId.TERMINAL -> Palettes.Terminal
}

val LocalScannerPalette = staticCompositionLocalOf { Palettes.Night }

/**
 * Совместимый доступ к цветам из Composable.
 * Не-Composable код (например handleBarcode) должен брать LocalScannerPalette.current заранее.
 */
object ScannerColors {
    val Background: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Background
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Surface
    val SurfaceVariant: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.SurfaceVariant
    val Track: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Track
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.TextPrimary
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.TextSecondary
    val TextDisabled: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.TextDisabled
    val Success: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Success
    val SuccessDark: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.SuccessDark
    val InProgress: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.InProgress
    val Error: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Error
    val Info: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Info
    val NotStarted: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.NotStarted
    val Warning: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Warning
    val Overlay: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Overlay
    val Accent: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Accent
    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.OnAccent
    val Bar: Color @Composable @ReadOnlyComposable get() = LocalScannerPalette.current.Bar
}
