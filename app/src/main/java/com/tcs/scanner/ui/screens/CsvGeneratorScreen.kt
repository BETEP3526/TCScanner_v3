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
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcs.scanner.data.repository.SettingsRepository
import com.tcs.scanner.csvgenerator.*
import com.tcs.scanner.ui.components.RenameNotificationDialog
import com.tcs.scanner.ui.components.StepDots
import com.tcs.scanner.ui.theme.ScannerColors
import com.tcs.scanner.utils.FileUtils

private const val TAG = "CsvGeneratorScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CsvGeneratorScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(1) }
    var excelBase by remember { mutableStateOf<BaseCatalog?>(null) }
    var excelBaseFileName by remember { mutableStateOf<String?>(null) }
    var excelBaseUri by remember { mutableStateOf<String?>(null) }
    var txtOrderInfo by remember { mutableStateOf<TxtOrderInfo?>(null) }
    var txtFileName by remember { mutableStateOf<String?>(null) }
    var generationResult by remember { mutableStateOf<CsvGenerationResult?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPoteryashkiDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Настройки Excel и TXT
    val excelSettings = settingsRepository.loadExcelSettings()
    val txtSettings = settingsRepository.loadTxtSettings()
    val ruleSettings = settingsRepository.loadRuleSettings()

    // Загрузчик базы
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
                    Log.d(TAG, "✅ База загружена: ${base.summaryText()}, URI: $uri")
                }
            } catch (e: Exception) {
                errorMessage = "Ошибка загрузки базы: ${e.message}"
                Log.e(TAG, "Ошибка загрузки базы", e)
            }
        }
    }

    val txtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val orderInfo = TxtParser(txtSettings).parse(inputStream)
                    txtOrderInfo = orderInfo
                    txtFileName = orderInfo.fileName
                        ?: (orderInfo.orderNumber?.let { "Заказ_$it" } ?: uri.lastPathSegment)
                    errorMessage = null
                    Log.d(TAG, "✅ TXT загружен: ${orderInfo.items.size} позиций, файл: $txtFileName")
                }
            } catch (e: Exception) {
                errorMessage = "Ошибка загрузки TXT: ${e.message}"
                Log.e(TAG, "Ошибка загрузки TXT", e)
            }
        }
    }

    // Launcher для сохранения результатов (выбор папки)
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { folderUri: Uri? ->
        if (folderUri != null && generationResult != null) {
            if (generationResult!!.csvRows.isEmpty()) {
                Log.w(TAG, "0 позиций CSV — сохранение пропущено")
                return@rememberLauncherForActivityResult
            }
            val defaultName = "${txtFileName ?: "report"}.csv"
            val (uniqueName, wasRenamed) = FileUtils.resolveUniqueFileName(context, folderUri, defaultName)
            val newUri = android.provider.DocumentsContract.createDocument(
                context.contentResolver,
                android.provider.DocumentsContract.buildDocumentUriUsingTree(
                    folderUri,
                    android.provider.DocumentsContract.getTreeDocumentId(folderUri)
                ),
                "text/csv",
                uniqueName
            )
            if (newUri != null) {
                saveCsvResult(context, newUri, uniqueName, generationResult!!)
                if (generationResult!!.notFound.isNotEmpty() || generationResult!!.warnings.isNotEmpty()) {
                    savePoteryashkiNearCsv(context, newUri, uniqueName, generationResult!!)
                }
                if (wasRenamed) {
                    showRenameDialog = defaultName to uniqueName
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.background(ScannerColors.Background),
        containerColor = ScannerColors.Background,
        topBar = {
            TopAppBar(
                title = { Text("Генератор CSV", color = ScannerColors.TextPrimary) },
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
                    // Кнопка выхода (красная для заметности)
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

            when (step) {
                1 -> Step1Excel(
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
                        // Сброс текущей базы для выбора новой
                        excelBase = null
                        excelBaseFileName = null
                        excelBaseUri = null
                    },
                    onContinue = { step = 2 },
                    enabled = excelBase != null
                )
                2 -> Step2Txt(
                    txtFileName = txtFileName,
                    txtOrderInfo = txtOrderInfo,
                    onChooseTxt = {
                        txtLauncher.launch(arrayOf("text/plain", "text/*", "*/*"))
                    },
                    onReloadTxt = {
                        // Сброс текущего заказа для выбора нового
                        txtOrderInfo = null
                        txtFileName = null
                    },
                    onContinue = { step = 3 },
                    onBack = { step = 1 },
                    onExit = onBack,
                    enabled = txtOrderInfo?.items?.isNotEmpty() == true
                )
                3 -> Step3Result(
                    txtFileName = txtFileName,
                    txtOrderInfo = txtOrderInfo,
                    generationResult = generationResult,
                    isGenerating = isGenerating,
                    showPoteryashkiDialog = showPoteryashkiDialog,
                    onShowPoteryashki = { showPoteryashkiDialog = it },
                    onGenerate = {
                        if (excelBase != null && txtOrderInfo != null) {
                            isGenerating = true
                            val result = CsvGenerator.generate(txtOrderInfo!!, excelBase!!, ruleSettings)
                            generationResult = result
                            isGenerating = false
                            Log.d(TAG, "✅ Сгенерировано: ${result.csvRows.size} строк")
                        }
                    },
                    onGenerateAgain = {
                        // Сброс TXT и результата, возврат на шаг 2 для выбора нового TXT
                        txtOrderInfo = null
                        txtFileName = null
                        generationResult = null
                        step = 2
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
            
            // Диалог переименования
            showRenameDialog?.let { (original, renamed) ->
                RenameNotificationDialog(
                    renamedFiles = listOf(original to renamed),
                    onDismiss = { showRenameDialog = null }
                )
            }

            // Диалог для отображения "Потеряшки"
            if (showPoteryashkiDialog && generationResult != null) {
                val result = generationResult!!
                AlertDialog(
                    onDismissRequest = { showPoteryashkiDialog = false },
                    title = { Text("📄 Потеряшки") },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            val poteryashkiText = buildString {
                                append("=".repeat(60) + "\n")
                                append("ОТЧЁТ ПО ПОТЕРЯШКАМ\n")
                                append("Файл: ${txtFileName ?: "неизвестно"}.csv\n")
                                append("Дата: ${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}\n")
                                append("=".repeat(60) + "\n\n")
                                
                                if (result.notFound.isNotEmpty()) {
                                    append("❌ НЕ НАЙДЕНЫ В БАЗЕ (${result.notFound.size} шт):\n")
                                    for (item in result.notFound) {
                                        append("  • $item\n")
                                    }
                                    append("\n")
                                }
                                
                                if (result.warnings.isNotEmpty()) {
                                    append("⚠️ ПРЕДУПРЕЖДЕНИЯ (${result.warnings.size} шт):\n")
                                    for (item in result.warnings) {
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
                        Button(onClick = { showPoteryashkiDialog = false }) {
                            Text("Закрыть")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun Step1Excel(
    excelBaseFileName: String?,
    excelBaseSummary: String?,
    onChooseBase: () -> Unit,
    onReloadBase: () -> Unit,
    onContinue: () -> Unit,
    enabled: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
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
private fun Step2Txt(
    txtFileName: String?,
    txtOrderInfo: TxtOrderInfo?,
    onChooseTxt: () -> Unit,
    onReloadTxt: () -> Unit,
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
            text = "Шаг 2: TXT-заказ из 1С",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Выберите TXT-файл заказа из 1С",
            fontSize = 14.sp,
            color = ScannerColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (txtFileName != null && txtOrderInfo != null) {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📄 $txtFileName",
                                fontSize = 14.sp,
                                color = ScannerColors.Success
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Позиций: ${txtOrderInfo.items.size}",
                                fontSize = 12.sp,
                                color = ScannerColors.TextSecondary
                            )
                        }
                        TextButton(onClick = onReloadTxt) {
                            Text("🔄 Сменить", color = ScannerColors.Info)
                        }
                    }
                }
            }
        } else {
            Button(
                onClick = onChooseTxt,
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Info),
                modifier = Modifier.fillMaxWidth(),
                enabled = true
            ) {
                Text("Выбрать TXT-файл", color = ScannerColors.TextPrimary)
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
private fun Step3Result(
    txtFileName: String?,
    txtOrderInfo: TxtOrderInfo?,
    generationResult: CsvGenerationResult?,
    isGenerating: Boolean,
    showPoteryashkiDialog: Boolean,
    onShowPoteryashki: (Boolean) -> Unit,
    onGenerate: () -> Unit,
    onGenerateAgain: () -> Unit,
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

        if (txtOrderInfo != null) {
            Text(
                text = "Заказ: $txtFileName (${txtOrderInfo.items.size} позиций)",
                fontSize = 12.sp,
                color = ScannerColors.TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onGenerate,
            colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success),
            modifier = Modifier.fillMaxWidth(),
            enabled = !isGenerating
        ) {
            Text(
                text = if (isGenerating) "⏳ Генерация..." else "📊 Сгенерировать CSV",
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
                        text = "Сгенерировано строк: ${result.csvRows.size}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScannerColors.TextPrimary
                    )

                    if (result.notFound.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Не найдено в базе: ${result.notFound.size}",
                            fontSize = 12.sp,
                            color = ScannerColors.Error
                        )
                    }

                    if (result.warnings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Предупреждения: ${result.warnings.size}",
                            fontSize = 12.sp,
                            color = ScannerColors.InProgress
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Показать первые 10 строк
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(result.csvRows.take(10)) { row ->
                            Text(
                                text = row.joinToString("; "),
                                fontSize = 11.sp,
                                color = ScannerColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (result.csvRows.size > 10) {
                        Text(
                            text = "... и ещё ${result.csvRows.size - 10} строк",
                            fontSize = 11.sp,
                            color = ScannerColors.TextDisabled
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Кнопка просмотра "Потеряшки" (перед сохранением)
            if (result.notFound.isNotEmpty() || result.warnings.isNotEmpty()) {
                Button(
                    onClick = { onShowPoteryashki(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Surface),
                    border = BorderStroke(2.dp, ScannerColors.Error),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("📄 Просмотреть Потеряшки", fontSize = 12.sp, color = ScannerColors.Error)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = onSaveCsv,
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("💾 Сохранить CSV", color = ScannerColors.TextPrimary)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Кнопка "Сгенерировать ещё" для нового TXT
            Button(
                onClick = onGenerateAgain,
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Info),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("🔄 Сгенерировать ещё (выбрать другой заказ)", color = ScannerColors.TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Разделитель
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

private fun saveCsvResult(context: Context, uri: Uri, fileName: String, result: CsvGenerationResult) {
    try {
        val outputStream = context.contentResolver.openOutputStream(uri)
        if (outputStream != null) {
            // Используем OutputStreamWriter с UTF-8 и добавляем BOM для совместимости с Excel
            val writer = java.io.BufferedWriter(java.io.OutputStreamWriter(outputStream, java.nio.charset.StandardCharsets.UTF_8))
            // Записываем BOM для корректного отображения в Excel
            writer.write("\uFEFF")
            writer.write(result.csvHeader.joinToString(";") + "\n")
            for (row in result.csvRows) {
                writer.write(row.joinToString(";") + "\n")
            }
            writer.close()
            Log.d(TAG, "✅ CSV сохранён: $uri, строк: ${result.csvRows.size}")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Ошибка сохранения CSV", e)
    }
}

private fun savePoteryashkiNearCsv(context: Context, csvUri: Uri, csvFileName: String, result: CsvGenerationResult) {
    try {
        val poteryashkiFileName = "Потеряшки_${csvFileName.substringBeforeLast(".")}.txt"
        
        // Получаем URI папки из URI файла
        val treeDocId = DocumentsContract.getTreeDocumentId(csvUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(csvUri, treeDocId)
        
        val docUri = DocumentsContract.createDocument(
            context.contentResolver,
            parentUri,
            "text/plain",
            poteryashkiFileName
        )
        
        if (docUri != null) {
            val outputStream = context.contentResolver.openOutputStream(docUri)
            if (outputStream != null) {
                try {
                    val writer = java.io.BufferedWriter(
                        java.io.OutputStreamWriter(outputStream, java.nio.charset.StandardCharsets.UTF_8)
                    )
                    writer.write("=".repeat(60) + "\n")
                    writer.write("ОТЧЁТ ПО ПОТЕРЯШКАМ\n")
                    writer.write("Файл: $csvFileName\n")
                    writer.write("Дата: ${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}\n")
                    writer.write("=".repeat(60) + "\n\n")
                    
                    if (result.notFound.isNotEmpty()) {
                        writer.write("❌ НЕ НАЙДЕНЫ В БАЗЕ (${result.notFound.size} шт):\n")
                        for (item in result.notFound) {
                            writer.write("  • $item\n")
                        }
                        writer.write("\n")
                    }
                    
                    if (result.warnings.isNotEmpty()) {
                        writer.write("⚠️ ПРЕДУПРЕЖДЕНИЯ (${result.warnings.size} шт):\n")
                        for (item in result.warnings) {
                            writer.write("  • $item\n")
                        }
                        writer.write("\n")
                    }
                    
                    writer.write("=".repeat(60) + "\n")
                    writer.close()
                    
                    Log.d(TAG, "✅ Потеряшки сохранён рядом с CSV: $poteryashkiFileName")
                    android.widget.Toast.makeText(
                        context,
                        "Потеряшки сохранены: $poteryashkiFileName",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                } finally {
                    try { outputStream.close() } catch (e: Exception) { }
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Ошибка сохранения Потеряшки", e)
    }
}

private fun savePoteryashkiSingle(context: Context, csvFileName: String, result: CsvGenerationResult) {
    val filename = "Потеряшки_${csvFileName.substringBeforeLast(".")}.txt"
    
    // Создаём временный файл в internal storage
    try {
        val file = java.io.File(context.filesDir, filename)
        file.writer(java.nio.charset.StandardCharsets.UTF_8).use { writer ->
            writer.write("=".repeat(60) + "\n")
            writer.write("ОТЧЁТ ПО ПОТЕРЯШКАМ\n")
            writer.write("Файл: $csvFileName\n")
            writer.write("Дата: ${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}\n")
            writer.write("=".repeat(60) + "\n\n")
            
            if (result.notFound.isNotEmpty()) {
                writer.write("❌ НЕ НАЙДЕНЫ В БАЗЕ (${result.notFound.size} шт):\n")
                for (item in result.notFound) {
                    writer.write("  • $item\n")
                }
                writer.write("\n")
            }
            
            if (result.warnings.isNotEmpty()) {
                writer.write("⚠️ ПРЕДУПРЕЖДЕНИЯ (${result.warnings.size} шт):\n")
                for (item in result.warnings) {
                    writer.write("  • $item\n")
                }
                writer.write("\n")
            }
            
            writer.write("=".repeat(60) + "\n")
        }
        
        Log.d(TAG, "✅ Потеряшки сохранён: ${file.absolutePath}")
        
        // Показываем toast
        android.widget.Toast.makeText(
            context,
            "Потеряшки сохранены: $filename",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    } catch (e: Exception) {
        Log.e(TAG, "Ошибка записи Потеряшки", e)
        throw e
    }
}
