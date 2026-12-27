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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tcs.scanner.BarcodeCallback
import com.tcs.scanner.data.models.Task
import com.tcs.scanner.data.repository.SettingsRepository
import com.tcs.scanner.ui.ScannerViewModel
import com.tcs.scanner.ui.screens.ScanScreen
import com.tcs.scanner.ui.screens.SplashScreen
import com.tcs.scanner.ui.screens.TaskListScreen
import com.tcs.scanner.ui.screens.CsvGeneratorScreen
import com.tcs.scanner.ui.screens.SettingsScreen
import com.tcs.scanner.ui.screens.BatchCsvGeneratorScreen
import com.tcs.scanner.ui.theme.ScannerColors
import com.tcs.scanner.ui.theme.TCScannerTheme
import com.tcs.scanner.utils.SoundUtils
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
    private val settingsRepository by lazy { SettingsRepository(this) }
    private var soundUtils: SoundUtils? = null

    // Для перехвата сканера
    private val barcodeBuilder = StringBuilder()
    private var scanJob: Job? = null

    // Отслеживаем, открыт ли сейчас экран сканирования (для onKeyDown)
    private var isScanScreenActive = false

    // Навигация
    private var currentScreen by mutableStateOf<Screen>(Screen.Splash)

    private sealed class Screen {
        object Splash : Screen()
        object TaskList : Screen()
        object Settings : Screen()
        object CsvGenerator : Screen()
        object BatchCsvGenerator : Screen()
    }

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
        soundUtils = SoundUtils(this)

        setContent {
            var showSplash by remember { mutableStateOf(true) }

            val tasks by viewModel.tasks.collectAsStateWithLifecycle()
            val currentTask by viewModel.currentTask.collectAsStateWithLifecycle()
            val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

            // Переход от splash к списку задач
            LaunchedEffect(showSplash) {
                if (showSplash) {
                    delay(2500)
                    currentScreen = Screen.TaskList
                }
            }

            // Синхронизируем флаг для onKeyDown
            LaunchedEffect(currentTask) {
                isScanScreenActive = currentTask != null
            }

            var themeId by remember { mutableStateOf(settingsRepository.loadThemeId()) }

            TCScannerTheme(themeId) {
                when {
                    showSplash -> {
                        SplashScreen(onTimeout = {
                            showSplash = false
                            currentScreen = Screen.TaskList
                        })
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
                            errorSoundId = errorSoundId,
                            soundUtils = soundUtils!!
                        )
                    }

                    else -> {
                        when (currentScreen) {
                            Screen.TaskList -> {
                                LaunchedEffect(Unit) {
                                    viewModel.loadTasks()
                                }
                                Box(modifier = Modifier.fillMaxSize()) {
                                    TaskListScreen(
                                        tasks = tasks,
                                        onTaskClick = { fileName -> viewModel.openTask(fileName) },
                                        onSelectFolder = { selectFolderLauncher.launch(null) },
                                        onResetProgress = { fileName -> viewModel.resetProgress(fileName) },
                                        onNavigateToSettings = { currentScreen = Screen.Settings },
                                        onNavigateToGenerator = { currentScreen = Screen.CsvGenerator },
                                        onNavigateToBatchGenerator = { currentScreen = Screen.BatchCsvGenerator }
                                    )
                                    if (isLoading && tasks.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(ScannerColors.Overlay),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = ScannerColors.Accent)
                                        }
                                    }
                                }
                            }
                            Screen.Settings -> {
                                SettingsScreen(
                                    settingsRepository = settingsRepository,
                                    onBack = { currentScreen = Screen.TaskList },
                                    themeId = themeId,
                                    onThemeChange = { id ->
                                        themeId = id
                                        settingsRepository.saveThemeId(id)
                                    }
                                )
                            }
                            Screen.CsvGenerator -> {
                                CsvGeneratorScreen(
                                    settingsRepository = settingsRepository,
                                    onBack = { currentScreen = Screen.TaskList }
                                )
                            }
                            Screen.BatchCsvGenerator -> {
                                BatchCsvGeneratorScreen(
                                    settingsRepository = settingsRepository,
                                    onBack = { currentScreen = Screen.TaskList }
                                )
                            }
                            else -> {}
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

    private var scannerReceiver: ScannerBroadcastReceiver? = null

    override fun onDestroy() {
        super.onDestroy()
        scanJob?.cancel()
        soundUtils?.release()
        soundUtils = null
    }

    private fun registerScannerReceiver() {
        val receiver = ScannerBroadcastReceiver { barcode ->
            if (isScanScreenActive) {
                val clean = barcode.trim()
                if (clean.isNotEmpty()) {
                    Log.d("MainActivity", "📡 ШК от аппаратного сканера: $clean")
                    BarcodeCallback.barcodeHandler?.invoke(clean)
                }
            }
        }
        scannerReceiver = receiver

        val filter = IntentFilter().apply {
            ScannerBroadcastReceiver.SCANNER_ACTIONS.forEach { addAction(it) }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
        Log.d("MainActivity", "📡 Scanner receiver зарегистрирован")
    }


    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isScanScreenActive) {
            return super.onKeyDown(keyCode, event)
        }

        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            val barcode = barcodeBuilder.toString()
            if (barcode.isNotEmpty()) {
                Log.d("MainActivity", "🔚 ESC, ШК: $barcode")
                BarcodeCallback.barcodeHandler?.invoke(barcode)
                barcodeBuilder.clear()
            }
            return true
        }

        if (keyCode == KeyEvent.KEYCODE_ENTER) {
            val barcode = barcodeBuilder.toString()
            if (barcode.isNotEmpty()) {
                Log.d("MainActivity", "📥 Enter, ШК: $barcode")
                BarcodeCallback.barcodeHandler?.invoke(barcode)
                barcodeBuilder.clear()
            }
            return true
        }

        val char = event.unicodeChar
        if (char != 0 && char in 32..126) {
            barcodeBuilder.append(char.toChar())
            Log.d("MainActivity", "🔤 Символ: ${char.toChar()} (код: $char)")

            scanJob?.cancel()

            scanJob = lifecycleScope.launch {
                delay(150L)
                val barcode = barcodeBuilder.toString()
                if (barcode.isNotEmpty()) {
                    Log.d("MainActivity", "⏱️ Таймаут (150мс), ШК: $barcode")
                    BarcodeCallback.barcodeHandler?.invoke(barcode)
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
                writer.write("Адрес;ШК;Артикул;План;Факт;Статус\n")
                task.items.forEach { item ->
                    val itemStatus = when {
                        item.scanned >= item.quantity -> "OK"
                        item.scanned > 0 && item.scanned < item.quantity -> "Недостача"
                        else -> "Перебор"
                    }
                    writer.write("${item.address};${item.barcode};${item.article};${item.quantity.toInt()};${item.scanned.toInt()};$itemStatus\n")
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
