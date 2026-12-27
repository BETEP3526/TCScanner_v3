package com.tcs.scanner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcs.scanner.ui.theme.AppThemeId
import com.tcs.scanner.ui.theme.ScannerColors
import com.tcs.scanner.ui.theme.toPalette

@Composable
fun AppBrandMark(compact: Boolean = false) {
    Column {
        Text(
            text = "TCScanner",
            fontSize = if (compact) 18.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary,
            letterSpacing = (-0.3).sp
        )
        Text(
            text = "V3  ·  Grok",
            fontSize = if (compact) 11.sp else 12.sp,
            fontWeight = FontWeight.Medium,
            color = ScannerColors.Accent
        )
    }
}

@Composable
fun StepDots(step: Int, total: Int = 3) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Шаг $step из $total",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary,
            fontWeight = FontWeight.Medium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i ->
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (i + 1 == step) 22.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (i + 1 <= step) ScannerColors.Accent else ScannerColors.Track
                        )
                )
            }
        }
    }
}

@Composable
fun ThemePicker(
    selected: AppThemeId,
    onSelect: (AppThemeId) -> Unit
) {
    Column {
        Text(
            text = "Оформление",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppThemeId.entries.forEach { id ->
                ThemeChip(
                    themeId = id,
                    selected = id == selected,
                    onClick = { onSelect(id) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ThemeChip(
    themeId: AppThemeId,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preview = themeId.toPalette()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ScannerColors.Accent else ScannerColors.Track,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(preview.Background)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(preview.Accent)
            )
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(preview.Surface)
            )
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(preview.Error)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = themeId.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = ScannerColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = themeId.subtitle,
            fontSize = 10.sp,
            color = ScannerColors.TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
fun BottomNavBar(
    onFolder: () -> Unit,
    onGenerator: () -> Unit,
    onBatch: () -> Unit,
    onSettings: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().background(ScannerColors.Bar)) {
        HorizontalDivider(color = ScannerColors.Track, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NavItem("Папка", onFolder)
            NavItem("CSV", onGenerator)
            NavItem("Пакет", onBatch)
            NavItem("Ещё", onSettings)
        }
    }
}

@Composable
private fun RowScope.NavItem(label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ScannerColors.SurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val mark = when (label) {
                "Папка" -> "▣"
                "CSV" -> "☰"
                "Пакет" -> "⊞"
                else -> "⚙"
            }
            Text(mark, color = ScannerColors.Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = ScannerColors.TextSecondary, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
fun GrokFooter() {
    Text(
        text = "Собрано с Grok  ·  TCScanner V3",
        fontSize = 12.sp,
        color = ScannerColors.TextDisabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        textAlign = TextAlign.Center
    )
}
