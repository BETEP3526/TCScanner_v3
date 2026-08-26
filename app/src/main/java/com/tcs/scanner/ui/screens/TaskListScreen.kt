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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcs.scanner.data.models.Task
import com.tcs.scanner.ui.theme.ScannerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    tasks: List<Task>,
    onTaskClick: (String) -> Unit,
    onSelectFolder: () -> Unit,
    onResetProgress: (String) -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var selectedTaskFileName by remember { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.background(ScannerColors.Background),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "📦 ТСД Сканер",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScannerColors.TextPrimary
                    )
                },
                actions = {
                    Button(
                        onClick = onSelectFolder,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScannerColors.Track
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("📂 Выбрать папку", color = ScannerColors.TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScannerColors.Background,
                    titleContentColor = ScannerColors.TextPrimary,
                    actionIconContentColor = ScannerColors.TextPrimary
                )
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = ScannerColors.Surface
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = "📭", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Нет заданий",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = ScannerColors.TextPrimary
                            )
                            Text(
                                text = "Нажмите «Выбрать папку»\nи укажите папку с CSV-файлами",
                                fontSize = 14.sp,
                                color = ScannerColors.TextSecondary,
                                softWrap = true
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                Text(
                    text = "⚠️ Сброс прогресса",
                    color = ScannerColors.Error,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Вы уверены, что хотите сбросить прогресс для задания «$selectedTaskFileName»?\n\nВсе отсканированные данные будут потеряны безвозвратно!",
                    color = ScannerColors.TextPrimary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetProgress(selectedTaskFileName)
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = ScannerColors.Error
                    )
                ) {
                    Text("✅ Да, сбросить")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = ScannerColors.TextSecondary
                    )
                ) {
                    Text("❌ Отмена")
                }
            },
            containerColor = ScannerColors.Surface,
            titleContentColor = ScannerColors.TextPrimary,
            textContentColor = ScannerColors.TextPrimary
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
        colors = CardDefaults.cardColors(
            containerColor = ScannerColors.SurfaceVariant
        ),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📄 ${task.fileName}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = ScannerColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "●", color = statusColor, fontSize = 16.sp)
                    Text(
                        text = task.status,
                        fontSize = 14.sp,
                        color = statusColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { task.percent.toFloat() / 100f },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp),
                    color = statusColor,
                    trackColor = ScannerColors.Track
                )
                Text(
                    text = "${task.percent}%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${task.completedItems} / ${task.totalItems}",
                    fontSize = 13.sp,
                    color = ScannerColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = onReset,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ScannerColors.Error.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .wrapContentWidth()
                ) {
                    Text(
                        text = "↺ Сброс",
                        fontSize = 13.sp,
                        color = ScannerColors.Error,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}