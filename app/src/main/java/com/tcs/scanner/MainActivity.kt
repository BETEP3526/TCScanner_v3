package com.tcs.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tcs.scanner.data.models.Task
import com.tcs.scanner.ui.ScannerViewModel
import com.tcs.scanner.ui.screens.ScanScreen
import com.tcs.scanner.ui.screens.SplashScreen
import com.tcs.scanner.ui.screens.TaskListScreen
import com.tcs.scanner.ui.screens.scanScreenHandleBarcode
import com.tcs.scanner.ui.theme.TCScannerTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import android.content.IntentFilter
import com.tcs.scanner.scanner.ScannerBroadcastReceiver
import android.content.Context

class MainActivity : ComponentActivity() {

    private val viewModel: ScannerViewModel by viewModels()

    // Для перехвата сканера
    private val barcodeBuilder = StringBuilder()

    private var scannerReceiver: ScannerBroadcastReceiver? = null
    private var scanJob: Job? = null

    // Отслеживаем, открыт ли сейчас экран сканирования (для onKeyDown)
    private var isScanScreenActive = false

    private val selectFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                viewModel.saveFolderUri(uri.toString())
                Log.d("MainActivity", "✅ Папка выбрана: $uri")
            } catch (e: Exception) {
                Log.e("MainActivity", "Ошибка при выборе папки", e)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        checkPermissions()

        val errorSoundId = resources.getIdentifier("error", "raw", packageName)

        setContent {
            var showSplash by remember { mutableStateOf(true) }

            val tasks by viewModel.tasks.collectAsStateWithLifecycle()
            val currentTask by viewModel.currentTask.collectAsStateWithLifecycle()
            val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

            // Синхронизируем флаг для onKeyDown
            LaunchedEffect(currentTask) {
                isScanScreenActive = currentTask != null
            }

            TCScannerTheme {
                when {
                    showSplash -> {
                        SplashScreen(onTimeout = { showSplash = false })
                    }

                    currentTask != null -> {
                        val task = currentTask!!
                        ScanScreen(
                            taskName = task.fileName,
                            items = task.items,
                            onBack = { viewModel.closeTask() },
                            onProgressChanged = { updatedItems ->
                                viewModel.updateProgress(updatedItems)
                            },
                            onComplete = { finalItems ->
                                viewModel.completeTask(finalItems) { completedTask ->
                                    generateReport(completedTask)
                                }
                            },
                            errorSoundId = errorSoundId
                        )
                    }

                    else -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            TaskListScreen(
                                tasks = tasks,
                                onTaskClick = { fileName -> viewModel.openTask(fileName) },
                                onSelectFolder = { selectFolderLauncher.launch(null) },
                                onResetProgress = { fileName -> viewModel.resetProgress(fileName) }
                            )
                            if (isLoading && tasks.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0x88121212)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = Color(0xFF4CAF50))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    private fun unregisterScannerReceiver() {
        scannerReceiver?.let {
            try {
                unregisterReceiver(it)
                Log.d("MainActivity", "📡 Scanner receiver снят")
            } catch (e: Exception) {
                Log.e("MainActivity", "Ошибка снятия receiver", e)
            }
        }
        scannerReceiver = null
    }

    override fun onDestroy() {
        super.onDestroy()
        scanScreenHandleBarcode = null
    }

    private fun registerScannerReceiver() {
        val receiver = ScannerBroadcastReceiver { barcode ->
            // Тот же самый обработчик, что и у клавиатурного ввода
            if (isScanScreenActive) {
                val clean = barcode.trim()
                if (clean.isNotEmpty()) {
                    Log.d("MainActivity", "📡 ШК от аппаратного сканера: $clean")
                    scanScreenHandleBarcode?.invoke(clean)
                }
            }
        }
        scannerReceiver = receiver

        val filter = IntentFilter().apply {
            ScannerBroadcastReceiver.SCANNER_ACTIONS.forEach { addAction(it) }
        }

        // RECEIVER_NOT_EXPORTED флаг обязателен с Android 13 (API 33)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
        Log.d("MainActivity", "📡 Scanner receiver зарегистрирован")
    }


    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // Если сканер не активен — пропускаем
        if (!isScanScreenActive) {
            return super.onKeyDown(keyCode, event)
        }

        // 👇 ЛОВИМ ESC (Код 111) — ЭТО НАШ СИГНАЛ "ШТРИХКОД ЗАКОНЧЕН"
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            val barcode = barcodeBuilder.toString()
            if (barcode.isNotEmpty()) {
                Log.d("MainActivity", "🔚 ESC, ШК: $barcode")
                scanScreenHandleBarcode?.invoke(barcode)
                barcodeBuilder.clear()
            }
            // Съедаем событие, чтобы ESC не делал ничего лишнего
            return true
        }

        // Обработка Enter (если вдруг прилетит)
        if (keyCode == KeyEvent.KEYCODE_ENTER) {
            val barcode = barcodeBuilder.toString()
            if (barcode.isNotEmpty()) {
                Log.d("MainActivity", "📥 Enter, ШК: $barcode")
                scanScreenHandleBarcode?.invoke(barcode)
                barcodeBuilder.clear()
            }
            return true
        }

        // Сбор символов
        val char = event.unicodeChar
        if (char != 0 && char in 32..126) {
            barcodeBuilder.append(char.toChar())
            Log.d("MainActivity", "🔤 Символ: ${char.toChar()} (код: $char)")

            // Отменяем старый таймер
            scanJob?.cancel()

            // 👇 ТАЙМАУТ ТЕПЕРЬ ТОЛЬКО ДЛЯ СТРАХОВКИ (150 мс)
            scanJob = lifecycleScope.launch {
                delay(150L) // 👈 150 мс вместо 200
                val barcode = barcodeBuilder.toString()
                if (barcode.isNotEmpty()) {
                    Log.d("MainActivity", "⏱️ Таймаут (50мс), ШК: $barcode")
                    scanScreenHandleBarcode?.invoke(barcode)
                    barcodeBuilder.clear()
                }
            }
            return true
        }

        return super.onKeyDown(keyCode, event)
    }

    // 📊 ГЕНЕРАЦИЯ ОТЧЁТА
    private fun generateReport(task: Task) {
        try {
            val total = task.items.sumOf { it.quantity.toInt() }
            val scanned = task.items.sumOf { it.scanned.toInt() }
            val status = if (scanned >= total) "Выполнено" else "Не завершено"

            val timestamp = System.currentTimeMillis()
            val reportFileName = "report_${task.fileName}_$timestamp.csv"
            val file = File(filesDir, reportFileName)

            FileWriter(file).use { writer ->
                writer.write("ШК;Артикул;План;Факт;Статус\n")
                task.items.forEach { item ->
                    val itemStatus = when {
                        item.scanned >= item.quantity -> "OK"
                        item.scanned > 0 && item.scanned < item.quantity -> "Недостача"
                        else -> "Перебор"
                    }
                    writer.write("${item.barcode};${item.article};${item.quantity.toInt()};${item.scanned.toInt()};$itemStatus\n")
                }
                writer.write("\nИТОГ;Статус;$status;Всего: $total;Собрано: $scanned\n")
            }
            Log.d("MainActivity", "📊 Отчёт сохранён: ${file.absolutePath}")
        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Ошибка генерации отчёта", e)
        }
    }

    private fun checkPermissions() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        if (permissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 100)
        }
    }

    override fun onResume() {
        super.onResume()
        registerScannerReceiver()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentProgress()
        unregisterScannerReceiver()
    }
}