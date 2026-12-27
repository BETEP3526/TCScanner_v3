package com.tcs.scanner.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcs.scanner.data.models.OrderSourceType
import com.tcs.scanner.data.repository.SettingsRepository
import com.tcs.scanner.csvgenerator.*
import com.tcs.scanner.ui.components.RenameNotificationDialog
import com.tcs.scanner.ui.components.StepDots
import com.tcs.scanner.ui.theme.ScannerColors
import com.tcs.scanner.utils.FileUtils
import java.io.BufferedWriter
import java.io.OutputStreamWriter

private const val TAG = "BatchCsvGeneratorScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchCsvGeneratorScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(1) }
    var excelBase by remember { mutableStateOf<BaseCatalog?>(null) }
    var excelBaseFileName by remember { mutableStateOf<String?>(null) }
    var excelBaseUri by remember { mutableStateOf<String?>(null) }
    var txtFiles by remember { mutableStateOf<List<FileInfo>>(emptyList()) }
    var generationResult by remember { mutableStateOf<BatchGenerationResult?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPoteryashkiDialog by remember { mutableStateOf<String?>(null) }
    var renamedFiles by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var orderSourceType by remember { mutableStateOf<OrderSourceType>(OrderSourceType.TXT) }

    val excelSettings = settingsRepository.loadExcelSettings()
    val csvSettings = settingsRepository.loadCsvSettings()
    val txtSettings = settingsRepository.loadTxtSettings()
    val ruleSettings = settingsRepository.loadRuleSettings()
    val baseLoader = remember { BaseLoader() }

    // Загружаем сохранённую базу при старте
    LaunchedEffect(Unit) {
        val savedUri = settingsRepository.getBaseUri()
        if (savedUri != null) {
            Log.d(TAG, "📂 Загружена сохранённая база: $savedUri")
            try {
                val inputStream = context.contentResolver.openInputStream(Uri.parse(savedUri))
                if (inputStream != null) {
                    val base = baseLoader.loadBase(inputStream, excelSettings, ruleSettings)
                    excelBase = base
                    excelBaseFileName = savedUri.substringAfterLast("/")
                    excelBaseUri = savedUri
                    Log.d(TAG, "✅ Сохранённая база загружена: ${base.summaryText()}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка загрузки сохранённой базы", e)
                settingsRepository.clearBaseUri()
            }
        }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: SecurityException) {
                    Log.w(TAG, "Не удалось закрепить URI базы", e)
                }
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val base = baseLoader.loadBase(inputStream, excelSettings, ruleSettings)
                    excelBase = base
                    excelBaseFileName = uri.lastPathSegment
                    excelBaseUri = uri.toString()
                    settingsRepository.saveBaseUri(uri.toString())
                    errorMessage = null
                    Log.d(TAG, "✅ База загружена: ${base.summaryText()}")
                }
            } catch (e: Exception) {
                errorMessage = "Ошибка загрузки базы: ${e.message}"
                Log.e(TAG, "Ошибка загрузки базы", e)
            }
        }
    }

    // Launcher для выбора папки с TXT-файлами
    val txtFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                val files = loadTxtFiles(context, uri, txtSettings)
                txtFiles = files
                errorMessage = null
                Log.d(TAG, "✅ Загружено ${files.size} TXT-файлов")
            } catch (e: Exception) {
                errorMessage = "Ошибка загрузки папки: ${e.message}"
                Log.e(TAG, "Ошибка загрузки папки", e)
            }
        }
    }

    // Launcher для выбора папки с CSV-файлами заказов
    val csvFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                val files = loadCsvFiles(context, uri, csvSettings)
                txtFiles = files
                errorMessage = null
                Log.d(TAG, "✅ Загружено ${files.size} CSV-файлов")
            } catch (e: Exception) {
                errorMessage = "Ошибка загрузки папки: ${e.message}"
                Log.e(TAG, "Ошибка загрузки папки", e)
            }
        }
    }

    // Launcher для сохранения результатов (выбор папки)
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null && generationResult != null) {
            val renamed = saveBatchResults(context, uri, generationResult!!)
            if (renamed.isNotEmpty()) {
                renamedFiles = renamed
            }
        }
    }

    Scaffold(
        modifier = Modifier.background(ScannerColors.Background),
        containerColor = ScannerColors.Background,
        topBar = {
            TopAppBar(
                title = { Text("Пакетная генерация", color = ScannerColors.TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", fontSize = 20.sp, color = ScannerColors.TextPrimary)
                    }
                },
                actions = {
                    // Кнопка смены базы (всегда доступна)
                    if (excelBase != null) {
                        TextButton(onClick = {
                            excelBase = null
                            excelBaseFileName = null
                            excelBaseUri = null
                        }) {
                            Text("🔄 Сменить базу", color = ScannerColors.Warning)
                        }
                    }
                    TextButton(onClick = onBack) {
                        Text("✕ Выход", color = ScannerColors.Error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScannerColors.Bar,
                    titleContentColor = ScannerColors.TextPrimary,
                    navigationIconContentColor = ScannerColors.TextPrimary,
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
                .padding(16.dp)
        ) {
            StepDots(step = step)

            Spacer(modifier = Modifier.height(16.dp))

            // Сбрасываем файлы при смене типа
            LaunchedEffect(orderSourceType) {
                if (txtFiles.isNotEmpty()) {
                    txtFiles = emptyList()
                }
            }

            when (step) {
                1 -> BatchStep1Excel(
                    excelBaseFileName = excelBaseFileName,
                    excelBaseSummary = excelBase?.summaryText(),
                    onChooseBase = {
                        excelLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "*/*"
                            )
                        )
                    },
                    onReloadBase = {
                        excelBase = null
                        excelBaseFileName = null
                        excelBaseUri = null
                    },
                    onContinue = { step = 2 },
                    enabled = excelBase != null
                )
                2 -> BatchStep2Txt(
                    txtFiles = txtFiles,
                    orderSourceType = orderSourceType,
                    onSwitchToCsv = { orderSourceType = OrderSourceType.CSV },
                    onSwitchToTxt = { orderSourceType = OrderSourceType.TXT },
                    onChooseTxtFolder = { txtFolderLauncher.launch(null) },
                    onChooseCsvFolder = { csvFolderLauncher.launch(null) },
                    onContinue = { step = 3 },
                    onBack = { step = 1 },
                    onExit = onBack,
                    enabled = txtFiles.isNotEmpty()
                )
                3 -> BatchStep3Result(
                    txtFiles = txtFiles,
                    generationResult = generationResult,
                    isGenerating = isGenerating,
                    showPoteryashkiDialog = showPoteryashkiDialog,
                    onShowPoteryashki = { showPoteryashkiDialog = it },
                    onGenerate = {
                        if (excelBase != null) {
                            isGenerating = true
                            try {
                                val result = generateBatch(excelBase!!, txtFiles, context, ruleSettings)
                                generationResult = result
                                Log.d(TAG, "✅ Генерация завершена: ${result.csvFiles.size} файлов")
                            } catch (e: Exception) {
                                Log.e(TAG, "❌ Ошибка генерации", e)
                                errorMessage = "Ошибка генерации: ${e.message}"
                            } finally {
                                isGenerating = false
                            }
                        }
                    },
                    onSaveCsv = { saveLauncher.launch(null) },
                    onBack = { step = 2 },
                    onExit = onBack
                )
            }

            errorMessage?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = ScannerColors.Error.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "❌ $it",
                        color = ScannerColors.Error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            
            // Диалог для отображения "Потеряшки"
            showPoteryashkiDialog?.let { fileName ->
                val csvFile = generationResult?.csvFiles?.find { it.fileName == fileName }
                if (csvFile != null) {
                    AlertDialog(
                        onDismissRequest = { showPoteryashkiDialog = null },
                        title = { Text("📄 Потеряшки: $fileName") },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            ) {
                                val poteryashkiText = buildString {
                                    append("=".repeat(60) + "\n")
                                    append("ОТЧЁТ ПО ПОТЕРЯШКАМ\n")
                                    append("Файл: ${csvFile.fileName}.csv\n")
                                    append("Дата: ${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}\n")
                                    append("=".repeat(60) + "\n\n")
                                    
                                    if (csvFile.notFoundList.isNotEmpty()) {
                                        append("❌ НЕ НАЙДЕНЫ В БАЗЕ (${csvFile.notFoundList.size} шт):\n")
                                        for (item in csvFile.notFoundList) {
                                            append("  • $item\n")
                                        }
                                        append("\n")
                                    }
                                    
                                    if (csvFile.warningsList.isNotEmpty()) {
                                        append("⚠️ ПРЕДУПРЕЖДЕНИЯ (${csvFile.warningsList.size} шт):\n")
                                        for (item in csvFile.warningsList) {
                                            append("  • $item\n")
                                        }
                                        append("\n")
                                    }
                                    
                                    append("=".repeat(60) + "\n")
                                }
                                
                                Text(
                                    text = poteryashkiText,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = { showPoteryashkiDialog = null }) {
                                Text("Закрыть")
                            }
                        }
                    )
                }
            }

            // Диалог переименования
            if (renamedFiles.isNotEmpty()) {
                RenameNotificationDialog(
                    renamedFiles = renamedFiles,
                    onDismiss = { renamedFiles = emptyList() }
                )
            }
        }
    }
}

data class FileInfo(
    val name: String,
    val uri: Uri,
    val orderInfo: TxtOrderInfo
)

data class BatchGenerationResult(
    val csvFiles: List<SavedCsvFile>,
    val totalOrders: Int,
    val totalItems: Int,
    val allNotFound: List<String> = emptyList(),
    val allWarnings: List<String> = emptyList()
)

data class SavedCsvFile(
    val fileName: String,
    val items: Int,
    val notFound: Int,
    val csvRows: List<List<String>>,
    val csvHeader: List<String> = listOf("ШК", "Артикул", "Количество", "Описание"),
    val notFoundList: List<String> = emptyList(),
    val warningsList: List<String> = emptyList()
)

private fun loadTxtFiles(context: Context, folderUri: Uri, txtSettings: com.tcs.scanner.data.models.TxtSettings): List<FileInfo> {
    val files = mutableListOf<FileInfo>()
    try {
        val docId = DocumentsContract.getTreeDocumentId(folderUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(folderUri, docId)
        val cursor = context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )

        cursor?.use {
            while (it.moveToNext()) {
                val name = it.getString(1)
                if (name != null && name.endsWith(".txt", ignoreCase = true)) {
                    val fileDocId = it.getString(0)
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(folderUri, fileDocId)
                    try {
                        val inputStream = context.contentResolver.openInputStream(fileUri)
                        if (inputStream != null) {
                            val orderInfo = TxtParser(txtSettings).parse(inputStream)
                            if (orderInfo.items.isNotEmpty()) {
                                files.add(FileInfo(name, fileUri, orderInfo))
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "⚠️ Ошибка парсинга $name", e)
                    }
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Ошибка загрузки папки", e)
    }
    return files
}

private fun loadCsvFiles(context: Context, folderUri: Uri, csvSettings: com.tcs.scanner.data.models.CsvSettings): List<FileInfo> {
    val files = mutableListOf<FileInfo>()
    try {
        val docId = DocumentsContract.getTreeDocumentId(folderUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(folderUri, docId)
        val cursor = context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )

        cursor?.use {
            while (it.moveToNext()) {
                val name = it.getString(1)
                if (name != null && name.endsWith(".csv", ignoreCase = true)) {
                    val fileDocId = it.getString(0)
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(folderUri, fileDocId)
                    try {
                        val inputStream = context.contentResolver.openInputStream(fileUri)
                        if (inputStream != null) {
                            val csvOrderInfo = CsvOrderParser.parse(inputStream, csvSettings)
                            // Конвертируем в TxtOrderInfo
                            val orderInfo = TxtOrderInfo(
                                orderNumber = csvOrderInfo.orderNumber,
                                customerName = csvOrderInfo.customerName,
                                items = csvOrderInfo.items.map { item ->
                                    TxtOrderItem(
                                        article = item.article,
                                        descriptionFromTxt = item.description,
                                        boxes = 0.0,
                                        quantity = item.quantity,
                                        unit = "шт"
                                    )
                                },
                                fileName = csvOrderInfo.fileName ?: name.removeSuffix(".csv")
                            )
                            if (orderInfo.items.isNotEmpty()) {
                                files.add(FileInfo(name, fileUri, orderInfo))
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "⚠️ Ошибка парсинга $name", e)
                    }
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Ошибка загрузки папки", e)
    }
    return files
}

private fun generateBatch(
    excelBase: BaseCatalog,
    txtFiles: List<FileInfo>,
    context: Context,
    ruleSettings: com.tcs.scanner.data.models.RuleSettings
): BatchGenerationResult {
    val csvFiles = mutableListOf<SavedCsvFile>()
    val allNotFound = mutableListOf<String>()
    val allWarnings = mutableListOf<String>()
    var totalItems = 0

    for (fileInfo in txtFiles) {
        val result = CsvGenerator.generate(fileInfo.orderInfo, excelBase, ruleSettings)
        if (result.csvRows.isEmpty()) {
            Log.w(TAG, "0 позиций CSV для ${fileInfo.name} — файл пропущен")
            continue
        }
        totalItems += result.csvRows.size
        allNotFound.addAll(result.notFound)
        allWarnings.addAll(result.warnings)

        csvFiles.add(SavedCsvFile(
            fileName = fileInfo.orderInfo.fileName ?: fileInfo.name.substringBeforeLast(".txt"),
            items = result.csvRows.size,
            notFound = result.notFound.size,
            csvRows = result.csvRows,
            csvHeader = result.csvHeader,
            notFoundList = result.notFound,
            warningsList = result.warnings
        ))

        Log.d(TAG, "✅ Обработан ${fileInfo.name}: ${result.csvRows.size} строк, ${result.notFound.size} не найдено, ${result.warnings.size} предупреждений")
    }

    return BatchGenerationResult(csvFiles, txtFiles.size, totalItems, allNotFound, allWarnings)
}

private fun saveBatchResults(context: Context, folderUri: Uri, result: BatchGenerationResult): List<Pair<String, String>> {
    val renamedFiles = mutableListOf<Pair<String, String>>()
    try {
        Log.d(TAG, "📥 Начало сохранения в: $folderUri")
        Log.d(TAG, "📊 Файлов для сохранения: ${result.csvFiles.size}")
        
        // Сохраняем каждый CSV-файл в выбранную папку
        var savedCount = 0
        var failedCount = 0
        
        for (csvFile in result.csvFiles) {
            try {
                val originalName = "${csvFile.fileName}.csv"
                val (uniqueName, wasRenamed) = FileUtils.resolveUniqueFileName(context, folderUri, originalName)
                if (wasRenamed) {
                    renamedFiles.add(originalName to uniqueName)
                }
                Log.d(TAG, "💾 Сохранение: $uniqueName (${csvFile.csvRows.size} строк)")
                
                // Создаём документ через DocumentsContract
                // parentUri ДОЛЖЕН быть document URI папки-родителя, а не tree URI
                val treeDocId = DocumentsContract.getTreeDocumentId(folderUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(folderUri, treeDocId)
                
                Log.d(TAG, "📁 Tree doc ID: $treeDocId")
                Log.d(TAG, "📁 Parent document URI: $parentUri")
                
                val newDocUri = DocumentsContract.createDocument(context.contentResolver, parentUri, "text/csv", uniqueName)
                
                Log.d(TAG, "🔗 Новый URI: $newDocUri")
                Log.d(TAG, "✅ createDocument успешен для: $uniqueName")
                
                if (newDocUri != null) {
                    val outputStream = context.contentResolver.openOutputStream(newDocUri)
                    if (outputStream != null) {
                        try {
                            val writer = BufferedWriter(OutputStreamWriter(outputStream, java.nio.charset.StandardCharsets.UTF_8))
                            writer.write("\uFEFF")
                            writer.write(csvFile.csvHeader.joinToString(";") + "\n")
                            for (row in csvFile.csvRows) {
                                writer.write(row.joinToString(";") + "\n")
                            }
                            writer.flush()
                            writer.close()
                            savedCount++
                            Log.d(TAG, "✅ Успешно сохранён: $uniqueName")
                        } catch (e: Exception) {
                            Log.e(TAG, "❌ Ошибка записи в $uniqueName", e)
                            failedCount++
                        } finally {
                            try { outputStream.close() } catch (e: Exception) { }
                        }
                    } else {
                        Log.e(TAG, "❌ Не удалось открыть поток для $uniqueName")
                        failedCount++
                    }
                } else {
                    Log.e(TAG, "❌ Не удалось создать URI для $uniqueName")
                    failedCount++
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Критическая ошибка при сохранении", e)
                failedCount++
            }
        }
        
        Log.d(TAG, "✅ Сохранено: $savedCount, Ошибок: $failedCount из ${result.csvFiles.size}")
        
        // Показываем toast с результатом
        android.widget.Toast.makeText(
            context,
            "Сохранено: $savedCount/${result.csvFiles.size}",
            android.widget.Toast.LENGTH_LONG
        ).show()
        
    } catch (e: Exception) {
        Log.e(TAG, "❌ Критическая ошибка в saveBatchResults", e)
        android.widget.Toast.makeText(
            context,
            "Ошибка: ${e.message}",
            android.widget.Toast.LENGTH_LONG
        ).show()
    }
    
    // Сохраняем "Потеряшки" если есть не найдено или предупреждения
    if (result.allNotFound.isNotEmpty() || result.allWarnings.isNotEmpty()) {
        try {
            savePoteryashki(context, folderUri, result)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка сохранения Потеряшки", e)
        }
    }
    
    return renamedFiles
}

private fun savePoteryashki(context: Context, folderUri: Uri, result: BatchGenerationResult) {
    val filename = "Потеряшки_batch_${java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.getDefault()).format(java.util.Date())}.txt"
    
    try {
        val treeDocId = DocumentsContract.getTreeDocumentId(folderUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(folderUri, treeDocId)
        
        val docUri = DocumentsContract.createDocument(context.contentResolver, parentUri, "text/plain", filename)
        if (docUri != null) {
            val outputStream = context.contentResolver.openOutputStream(docUri)
            if (outputStream != null) {
                try {
                    val writer = java.io.BufferedWriter(java.io.OutputStreamWriter(outputStream, java.nio.charset.StandardCharsets.UTF_8))
                    
                    writer.write("=".repeat(60) + "\n")
                    writer.write("ОТЧЁТ ПО ПОТЕРЯШКАМ\n")
                    writer.write("Дата: ${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}\n")
                    writer.write("Всего заказов: ${result.totalOrders}\n")
                    writer.write("Всего позиций: ${result.totalItems}\n")
                    writer.write("=".repeat(60) + "\n\n")
                    
                    // Детализация по заказам
                    writer.write("ДЕТАЛИЗАЦИЯ ПО ЗАКАЗАМ:\n")
                    writer.write("-".repeat(60) + "\n\n")
                    
                    for (csvFile in result.csvFiles) {
                        if (csvFile.notFoundList.isNotEmpty() || csvFile.warningsList.isNotEmpty()) {
                            writer.write("Файл: ${csvFile.fileName}.csv (${csvFile.items} позиций)\n")
                            
                            if (csvFile.notFoundList.isNotEmpty()) {
                                writer.write("  ❌ НЕ НАЙДЕНЫ В БАЗЕ (${csvFile.notFoundList.size} шт):\n")
                                for (item in csvFile.notFoundList) {
                                    writer.write("    • $item\n")
                                }
                                writer.write("\n")
                            }
                            
                            if (csvFile.warningsList.isNotEmpty()) {
                                writer.write("  ⚠️ ПРЕДУПРЕЖДЕНИЯ (${csvFile.warningsList.size} шт):\n")
                                for (item in csvFile.warningsList) {
                                    writer.write("    • $item\n")
                                }
                                writer.write("\n")
                            }
                            
                            writer.write("-".repeat(60) + "\n\n")
                        }
                    }
                    
                    // Сводка
                    writer.write("СВОДКА:\n")
                    writer.write("-".repeat(60) + "\n")
                    writer.write("Всего не найдено: ${result.allNotFound.size}\n")
                    writer.write("Всего предупреждений: ${result.allWarnings.size}\n")
                    
                    if (result.allNotFound.isNotEmpty()) {
                        writer.write("\nВсе не найденные артикулы:\n")
                        for (item in result.allNotFound) {
                            writer.write("  • $item\n")
                        }
                    }
                    
                    if (result.allWarnings.isNotEmpty()) {
                        writer.write("\nВсе предупреждения:\n")
                        for (item in result.allWarnings) {
                            writer.write("  • $item\n")
                        }
                    }
                    
                    writer.write("=".repeat(60) + "\n")
                    writer.close()
                    
                    Log.d(TAG, "✅ Потеряшки сохранён: $filename")
                    android.widget.Toast.makeText(
                        context,
                        "Потеряшки сохранены: $filename",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                } finally {
                    try { outputStream.close() } catch (e: Exception) { }
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "❌ Ошибка при сохранении Потеряшки", e)
        throw e
    }
}

@Composable
private fun BatchStep1Excel(
    excelBaseFileName: String?,
    excelBaseSummary: String?,
    onChooseBase: () -> Unit,
    onReloadBase: () -> Unit,
    onContinue: () -> Unit,
    enabled: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Шаг 1: Excel-база товаров",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Выберите файл базы данных товаров (.xlsx)",
            fontSize = 14.sp,
            color = ScannerColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (excelBaseFileName != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ScannerColors.Surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📁 $excelBaseFileName",
                            fontSize = 14.sp,
                            color = ScannerColors.Success
                        )
                        TextButton(onClick = onReloadBase) {
                            Text("🔄 Сменить", color = ScannerColors.Info)
                        }
                    }
                    if (!excelBaseSummary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = excelBaseSummary,
                            fontSize = 12.sp,
                            color = ScannerColors.TextSecondary
                        )
                    }
                }
            }
        } else {
            Button(
                onClick = onChooseBase,
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success),
                modifier = Modifier.fillMaxWidth(),
                enabled = true
            ) {
                Text("Выбрать базу", color = ScannerColors.TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (enabled) ScannerColors.Success else ScannerColors.TextDisabled
            )
        ) {
            Text("Далее", color = ScannerColors.TextPrimary)
        }
    }
}

@Composable
private fun BatchStep2Txt(
    txtFiles: List<FileInfo>,
    orderSourceType: OrderSourceType,
    onSwitchToCsv: () -> Unit,
    onSwitchToTxt: () -> Unit,
    onChooseTxtFolder: () -> Unit,
    onChooseCsvFolder: () -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onExit: () -> Unit,
    enabled: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Шаг 2: Папка с заказами",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Выбор типа файла
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = orderSourceType is OrderSourceType.TXT,
                onClick = onSwitchToTxt,
                label = { Text("TXT (1С)", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ScannerColors.Success
                )
            )
            FilterChip(
                selected = orderSourceType is OrderSourceType.CSV,
                onClick = onSwitchToCsv,
                label = { Text("CSV", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ScannerColors.Success
                )
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (txtFiles.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ScannerColors.Surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "📂 ${txtFiles.size} файлов найдено",
                        fontSize = 14.sp,
                        color = ScannerColors.Success,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(txtFiles) { fileInfo ->
                            Text(
                                text = "• ${fileInfo.orderInfo.fileName ?: fileInfo.name}",
                                fontSize = 12.sp,
                                color = ScannerColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            when (orderSourceType) {
                is OrderSourceType.TXT -> {
                    Button(
                        onClick = onChooseTxtFolder,
                        colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Info),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = true
                    ) {
                        Text("Выбрать папку с TXT", color = ScannerColors.TextPrimary)
                    }
                }
                is OrderSourceType.CSV -> {
                    Button(
                        onClick = onChooseCsvFolder,
                        colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Warning),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = true
                    ) {
                        Text("📂 Выбрать папку с CSV", color = ScannerColors.TextPrimary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Track)
            ) {
                Text("← Назад", color = ScannerColors.TextPrimary)
            }
            Button(
                onClick = onContinue,
                modifier = Modifier.weight(1f),
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (enabled) ScannerColors.Success else ScannerColors.TextDisabled
                )
            ) {
                Text("Далее", color = ScannerColors.TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Кнопка выхода (красная для заметности)
        Button(
            onClick = onExit,
            colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("✕ Выход", color = ScannerColors.TextPrimary)
        }
    }
}

@Composable
private fun BatchStep3Result(
    txtFiles: List<FileInfo>,
    generationResult: BatchGenerationResult?,
    isGenerating: Boolean,
    showPoteryashkiDialog: String?,
    onShowPoteryashki: (String) -> Unit,
    onGenerate: () -> Unit,
    onSaveCsv: () -> Unit,
    onBack: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Шаг 3: Результат генерации",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Заказов: ${txtFiles.size}",
            fontSize = 12.sp,
            color = ScannerColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onGenerate,
            colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success),
            modifier = Modifier.fillMaxWidth(),
            enabled = !isGenerating
        ) {
            Text(
                text = if (isGenerating) "⏳ Генерация..." else "📊 Сгенерировать все CSV",
                color = ScannerColors.TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        generationResult?.let { result ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ScannerColors.Surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Сгенерировано CSV: ${result.csvFiles.size}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScannerColors.TextPrimary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Всего позиций: ${result.totalItems}",
                        fontSize = 12.sp,
                        color = ScannerColors.TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 250.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(result.csvFiles) { csvFile ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ScannerColors.Surface, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "📄 ${csvFile.fileName}.csv — ${csvFile.items} строк" +
                                   if (csvFile.notFound > 0 || csvFile.warningsList.isNotEmpty()) " (⚠️ ${csvFile.notFound} не найдено)" else "",
                            fontSize = 12.sp,
                            color = if (csvFile.notFound > 0 || csvFile.warningsList.isNotEmpty()) ScannerColors.InProgress else ScannerColors.Success
                        )
                        
                        if (csvFile.notFoundList.isNotEmpty() || csvFile.warningsList.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onShowPoteryashki(csvFile.fileName) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Surface),
                                    border = BorderStroke(2.dp, ScannerColors.Error),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("📄 Открыть Потеряшки", fontSize = 12.sp, color = ScannerColors.Error)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onSaveCsv,
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("💾 Сохранить все CSV в папку", color = ScannerColors.TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Divider(color = ScannerColors.Track, thickness = 1.dp)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Track)
            ) {
                Text("← Назад", color = ScannerColors.TextPrimary)
            }
            Button(
                onClick = onExit,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Error.copy(alpha = 0.3f))
            ) {
                Text("✕ Выход", color = ScannerColors.Error)
            }
        }
    }
}
