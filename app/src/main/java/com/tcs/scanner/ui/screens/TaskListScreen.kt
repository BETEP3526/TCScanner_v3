package com.tcs.scanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcs.scanner.data.models.Task
import com.tcs.scanner.ui.components.AppBrandMark
import com.tcs.scanner.ui.components.BottomNavBar
import com.tcs.scanner.ui.components.StatusPill
import com.tcs.scanner.ui.theme.ScannerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    tasks: List<Task>,
    onTaskClick: (String) -> Unit,
    onSelectFolder: () -> Unit,
    onResetProgress: (String) -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToGenerator: () -> Unit = {},
    onNavigateToBatchGenerator: () -> Unit = {}
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var selectedTaskFileName by remember { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.background(ScannerColors.Background),
        containerColor = ScannerColors.Background,
        topBar = {
            TopAppBar(
                title = { AppBrandMark(compact = true) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScannerColors.Bar,
                    titleContentColor = ScannerColors.TextPrimary
                )
            )
        },
        bottomBar = {
            BottomNavBar(
                onFolder = onSelectFolder,
                onGenerator = onNavigateToGenerator,
                onBatch = onNavigateToBatchGenerator,
                onSettings = onNavigateToSettings
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ScannerColors.Background)
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = ScannerColors.Surface),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Нет заданий",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = ScannerColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Откройте папку с CSV внизу экрана — задания появятся здесь.",
                                fontSize = 14.sp,
                                color = ScannerColors.TextSecondary
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "${tasks.size} задан${if (tasks.size == 1) "ие" else "ий"}",
                    fontSize = 13.sp,
                    color = ScannerColors.TextSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tasks) { task ->
                        TaskCard(
                            task = task,
                            onClick = { onTaskClick(task.fileName) },
                            onReset = {
                                selectedTaskFileName = task.fileName
                                showResetDialog = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text("Сброс прогресса", color = ScannerColors.Error, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Сбросить прогресс «$selectedTaskFileName»? Отсканированное не сохранится.",
                    color = ScannerColors.TextPrimary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetProgress(selectedTaskFileName)
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ScannerColors.Error)
                ) { Text("Сбросить") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = ScannerColors.TextSecondary)
                ) { Text("Отмена") }
            },
            containerColor = ScannerColors.Surface
        )
    }
}

@Composable
fun TaskCard(
    task: Task,
    onClick: () -> Unit,
    onReset: () -> Unit
) {
    val statusColor = when (task.status) {
        "Не начато" -> ScannerColors.Success
        "Начато" -> ScannerColors.InProgress
        "Выполнено" -> ScannerColors.Info
        "Не завершено" -> ScannerColors.NotStarted
        else -> ScannerColors.TextSecondary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = ScannerColors.Surface),
        elevation = CardDefaults.cardElevation(0.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(statusColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.fileName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ScannerColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(task.status, statusColor)
                }

                Spacer(modifier = Modifier.height(12.dp))

                LinearProgressIndicator(
                    progress = { task.percent.toFloat() / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = statusColor,
                    trackColor = ScannerColors.Track
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${task.completedItems} / ${task.totalItems}  ·  ${task.percent}%",
                        fontSize = 13.sp,
                        color = ScannerColors.TextSecondary
                    )
                    TextButton(
                        onClick = onReset,
                        colors = ButtonDefaults.textButtonColors(contentColor = ScannerColors.Error)
                    ) {
                        Text("Сброс", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
