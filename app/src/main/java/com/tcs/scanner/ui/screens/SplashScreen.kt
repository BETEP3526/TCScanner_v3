package com.tcs.scanner.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcs.scanner.ui.theme.ScannerColors
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onTimeout: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    LaunchedEffect(Unit) {
        delay(2200)
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScannerColors.Background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .scale(scale)
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(ScannerColors.Accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ТС",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = ScannerColors.OnAccent
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "TCScanner",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = ScannerColors.TextPrimary,
                letterSpacing = (-0.5).sp
            )
            Text(
                text = "V3",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = ScannerColors.Accent
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Сканирование и TXT-заказы на ТСД",
                fontSize = 14.sp,
                color = ScannerColors.TextSecondary
            )

            Spacer(modifier = Modifier.height(48.dp))

            Text(
                text = "Powered by Grok",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = ScannerColors.TextDisabled,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}
