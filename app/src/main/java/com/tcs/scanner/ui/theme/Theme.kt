package com.tcs.scanner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun TCScannerTheme(
    themeId: AppThemeId = AppThemeId.NIGHT,
    content: @Composable () -> Unit
) {
    val palette = themeId.toPalette()
    val dark = themeId != AppThemeId.DAY
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.Accent,
            onPrimary = palette.OnAccent,
            background = palette.Background,
            onBackground = palette.TextPrimary,
            surface = palette.Surface,
            onSurface = palette.TextPrimary,
            error = palette.Error,
            onError = palette.OnAccent
        )
    } else {
        lightColorScheme(
            primary = palette.Accent,
            onPrimary = palette.OnAccent,
            background = palette.Background,
            onBackground = palette.TextPrimary,
            surface = palette.Surface,
            onSurface = palette.TextPrimary,
            error = palette.Error,
            onError = palette.OnAccent
        )
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
    }

    CompositionLocalProvider(LocalScannerPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
