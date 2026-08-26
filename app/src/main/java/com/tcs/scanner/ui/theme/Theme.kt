package com.tcs.scanner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = ScannerColors.Success,
    onPrimary = ScannerColors.TextPrimary,
    background = ScannerColors.Background,
    onBackground = ScannerColors.TextPrimary,
    surface = ScannerColors.Surface,
    onSurface = ScannerColors.TextPrimary,
    error = ScannerColors.Error,
    onError = ScannerColors.TextPrimary
)

@Composable
fun TCScannerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}