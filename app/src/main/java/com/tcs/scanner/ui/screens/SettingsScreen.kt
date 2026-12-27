package com.tcs.scanner.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import com.tcs.scanner.data.models.CsvSettings
import com.tcs.scanner.data.models.ExcelSettings
import com.tcs.scanner.data.models.RuleSettings
import com.tcs.scanner.data.models.TxtSettings
import com.tcs.scanner.data.repository.SettingsRepository
import com.tcs.scanner.ui.components.GrokFooter
import com.tcs.scanner.ui.components.ThemePicker
import com.tcs.scanner.ui.theme.AppThemeId
import com.tcs.scanner.ui.theme.ScannerColors
import java.io.BufferedReader
import java.io.InputStreamReader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
    themeId: AppThemeId = AppThemeId.NIGHT,
    onThemeChange: (AppThemeId) -> Unit = {}
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var csvSettings by remember { mutableStateOf(settingsRepository.loadCsvSettings()) }
    var excelSettings by remember { mutableStateOf(settingsRepository.loadExcelSettings()) }
    var txtSettings by remember { mutableStateOf(settingsRepository.loadTxtSettings()) }
    var ruleSettings by remember { mutableStateOf(settingsRepository.loadRuleSettings()) }

    // CSV Launcher
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val reader = BufferedReader(InputStreamReader(inputStream))
                    val header = reader.readLine()
                    reader.close()

                    val columns = header?.split(csvSettings.delimiter)?.map { it.trim() } ?: emptyList()

                    // Auto-fill CSV settings with found columns
                    val newCsvSettings = csvSettings.copy(
                        barcodeColumnName = columns.find { "шк" in it.lowercase() || "barcode" in it.lowercase() }
                            ?: columns.firstOrNull() ?: csvSettings.barcodeColumnName,
                        articleColumnName = columns.find { "артик" in it.lowercase() || "article" in it.lowercase() }
                            ?: columns.getOrNull(1) ?: csvSettings.articleColumnName,
                        quantityColumnName = columns.find { "кол" in it.lowercase() || "quant" in it.lowercase() }
                            ?: columns.getOrNull(2) ?: csvSettings.quantityColumnName,
                        descriptionColumnName = columns.find { "опис" in it.lowercase() || "desc" in it.lowercase() }
                            ?: columns.getOrNull(3) ?: csvSettings.descriptionColumnName,
                        addressColumnName = columns.find { "адрес" in it.lowercase() || "address" in it.lowercase() }
                            ?: csvSettings.addressColumnName
                    )
                    csvSettings = newCsvSettings
                }
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    Scaffold(
        modifier = Modifier.background(ScannerColors.Background),
        containerColor = ScannerColors.Background,
        topBar = {
            TopAppBar(
                title = { Text("Настройки", color = ScannerColors.TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", fontSize = 20.sp, color = ScannerColors.TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScannerColors.Bar,
                    titleContentColor = ScannerColors.TextPrimary,
                    navigationIconContentColor = ScannerColors.TextPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ScannerColors.Background)
                .padding(paddingValues)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ThemePicker(selected = themeId, onSelect = onThemeChange)
                GrokFooter()
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    TabItem(
                        text = "CSV-задания",
                        isSelected = tab == 0,
                        onClick = { tab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    TabItem(
                        text = "Excel-база",
                        isSelected = tab == 1,
                        onClick = { tab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    TabItem(
                        text = "TXT-заказы",
                        isSelected = tab == 2,
                        onClick = { tab = 2 },
                        modifier = Modifier.weight(1f)
                    )
                    TabItem(
                        text = "Правила",
                        isSelected = tab == 3,
                        onClick = { tab = 3 },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> CsvSettingsTab(
                        csvSettings = csvSettings,
                        onSettingsChanged = { csvSettings = it },
                        onChooseCsv = { csvLauncher.launch("*/*") },
                        onSave = { settingsRepository.saveCsvSettings(csvSettings) },
                        onReset = { csvSettings = CsvSettings() }
                    )
                    1 -> ExcelSettingsTab(
                        excelSettings = excelSettings,
                        onSettingsChanged = { excelSettings = it },
                        onSave = { settingsRepository.saveExcelSettings(excelSettings) },
                        onReset = { excelSettings = ExcelSettings() }
                    )
                    2 -> TxtSettingsTab(
                        txtSettings = txtSettings,
                        onSettingsChanged = { txtSettings = it },
                        onSave = { settingsRepository.saveTxtSettings(txtSettings) },
                        onReset = {
                            val defaults = TxtSettings()
                            txtSettings = defaults
                            settingsRepository.saveTxtSettings(defaults)
                        }
                    )
                    3 -> RuleSettingsTab(
                        ruleSettings = ruleSettings,
                        onSettingsChanged = { ruleSettings = it },
                        onSave = { settingsRepository.saveRuleSettings(ruleSettings) },
                        onReset = {
                            val defaults = RuleSettings()
                            ruleSettings = defaults
                            settingsRepository.saveRuleSettings(defaults)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabItem(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = if (isSelected) ScannerColors.Success else ScannerColors.TextSecondary,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .height(3.dp)
                .width(60.dp)
                .background(
                    if (isSelected) ScannerColors.Success else Color.Transparent,
                    shape = RoundedCornerShape(2.dp)
                )
        )
    }
}

@Composable
private fun ColumnIndexDropdown(value: Int, onSelected: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedIndex = if (value in 0..15) value else 0
    val displayText = if (selectedIndex > 0) "$selectedIndex" else "Авто"

    Box(modifier = Modifier.wrapContentWidth()) {
        Button(
            onClick = { expanded = !expanded },
            modifier = Modifier
                .wrapContentWidth()
                .wrapContentHeight(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (selectedIndex > 0) ScannerColors.Success else ScannerColors.Track
            ),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            Text(displayText, fontSize = 13.sp)
        }

        if (expanded) {
            DropdownMenu(
                expanded = true,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Авто (по названию)") },
                    onClick = { onSelected(0); expanded = false }
                )
                for (i in 1..15) {
                    DropdownMenuItem(
                        text = { Text("$i") },
                        onClick = { onSelected(i); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun CenteredTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = ScannerColors.TextSecondary,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(textAlign = TextAlign.Center),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ScannerColors.Success,
                unfocusedBorderColor = ScannerColors.Track
            )
        )
    }
}

@Composable
private fun CenteredDropdown(label: String, value: Int, onSelected: (Int) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = ScannerColors.TextSecondary,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        ColumnIndexDropdown(value = value, onSelected = onSelected)
    }
}

@Composable
private fun CsvSettingsTab(
    csvSettings: CsvSettings,
    onSettingsChanged: (CsvSettings) -> Unit,
    onChooseCsv: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Настройки парсинга CSV-файлов",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onChooseCsv,
            colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Info),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("📂 Загрузить образец CSV", color = ScannerColors.TextPrimary)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Названия колонок
        Text(
            text = "Названия колонок в CSV:",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            CenteredTextField("Штрихкод", csvSettings.barcodeColumnName) { onSettingsChanged(csvSettings.copy(barcodeColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Артикул", csvSettings.articleColumnName) { onSettingsChanged(csvSettings.copy(articleColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Количество", csvSettings.quantityColumnName) { onSettingsChanged(csvSettings.copy(quantityColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Описание", csvSettings.descriptionColumnName) { onSettingsChanged(csvSettings.copy(descriptionColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Адрес", csvSettings.addressColumnName) { onSettingsChanged(csvSettings.copy(addressColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Разделитель", csvSettings.delimiter) { onSettingsChanged(csvSettings.copy(delimiter = it)) }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Порядок колонок
        Text(
            text = "Порядок колонок в CSV-файле:",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            CenteredDropdown("Штрихкод", csvSettings.csvOrderBarcodeColumnIndex) { onSettingsChanged(csvSettings.copy(csvOrderBarcodeColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Артикул", csvSettings.csvOrderArticleColumnIndex) { onSettingsChanged(csvSettings.copy(csvOrderArticleColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Количество", csvSettings.csvOrderQuantityColumnIndex) { onSettingsChanged(csvSettings.copy(csvOrderQuantityColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Описание", csvSettings.csvOrderDescriptionColumnIndex) { onSettingsChanged(csvSettings.copy(csvOrderDescriptionColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Адрес", csvSettings.csvOrderAddressColumnIndex) { onSettingsChanged(csvSettings.copy(csvOrderAddressColumnIndex = it)) }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onReset,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Track)
            ) {
                Text("Сбросить", color = ScannerColors.TextPrimary)
            }
            Button(
                onClick = onSave,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success)
            ) {
                Text("Сохранить", color = ScannerColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun ExcelSettingsTab(
    excelSettings: ExcelSettings,
    onSettingsChanged: (ExcelSettings) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Настройки парсинга Excel-базы",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Артикул и адрес необязательны: наличие определяется при загрузке или задаётся на вкладке «Правила».",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Названия колонок
        Text(
            text = "Названия колонок в Excel:",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            CenteredTextField("Артикул", excelSettings.articleColumnName) { onSettingsChanged(excelSettings.copy(articleColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Штрихкод", excelSettings.barcodeColumnName) { onSettingsChanged(excelSettings.copy(barcodeColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Коробка", excelSettings.capacityColumnName) { onSettingsChanged(excelSettings.copy(capacityColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Тип", excelSettings.typeColumnName) { onSettingsChanged(excelSettings.copy(typeColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Описание", excelSettings.descriptionColumnName) { onSettingsChanged(excelSettings.copy(descriptionColumnName = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Адрес", excelSettings.addressColumnName) { onSettingsChanged(excelSettings.copy(addressColumnName = it)) }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Порядок колонок
        Text(
            text = "Порядок колонок в Excel-файле:",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            CenteredDropdown("Артикул", excelSettings.articleColumnIndex) { onSettingsChanged(excelSettings.copy(articleColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Штрихкод", excelSettings.barcodeColumnIndex) { onSettingsChanged(excelSettings.copy(barcodeColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Коробка", excelSettings.capacityColumnIndex) { onSettingsChanged(excelSettings.copy(capacityColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Тип", excelSettings.typeColumnIndex) { onSettingsChanged(excelSettings.copy(typeColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Описание", excelSettings.descriptionColumnIndex) { onSettingsChanged(excelSettings.copy(descriptionColumnIndex = it)) }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredDropdown("Адрес", excelSettings.addressColumnIndex) { onSettingsChanged(excelSettings.copy(addressColumnIndex = it)) }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onReset,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Track)
            ) {
                Text("Сбросить", color = ScannerColors.TextPrimary)
            }
            Button(
                onClick = onSave,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success)
            ) {
                Text("Сохранить", color = ScannerColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun TxtSettingsTab(
    txtSettings: TxtSettings,
    onSettingsChanged: (TxtSettings) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Настройки парсинга TXT-файлов (1С)",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Позиции считаются с 0 в списке токенов (после фильтра пустых). " +
                "Названия колонок в файле не важны — важны только позиции.",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(16.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            CenteredIntField("Артикул", txtSettings.articlePos) {
                onSettingsChanged(txtSettings.copy(articlePos = it))
            }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredIntField("Описание", txtSettings.descriptionPos) {
                onSettingsChanged(txtSettings.copy(descriptionPos = it))
            }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredIntField("Начало чисел", txtSettings.numbersStartPos) {
                onSettingsChanged(txtSettings.copy(numbersStartPos = it))
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "После «Начало чисел» индексы начинаются снова с 0.",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            CenteredIntField("Индекс «Короба»", txtSettings.boxesNumIndex) {
                onSettingsChanged(txtSettings.copy(boxesNumIndex = it))
            }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredIntField("Индекс «Штуки»", txtSettings.quantityNumIndex) {
                onSettingsChanged(txtSettings.copy(quantityNumIndex = it))
            }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField(
                "Ед. изм.",
                txtSettings.units.joinToString(", ")
            ) { value ->
                val units = value.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
                onSettingsChanged(txtSettings.copy(units = units.ifEmpty { TxtSettings.DEFAULT_UNITS }))
            }
            Spacer(modifier = Modifier.height(8.dp))
            CenteredTextField("Конец данных", txtSettings.dataEndMarker) {
                onSettingsChanged(txtSettings.copy(dataEndMarker = it))
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onReset,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Track)
            ) {
                Text("Сбросить", color = ScannerColors.TextPrimary)
            }
            Button(
                onClick = onSave,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success)
            ) {
                Text("Сохранить", color = ScannerColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun RuleSettingsTab(
    ruleSettings: RuleSettings,
    onSettingsChanged: (RuleSettings) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Артикулы, адреса. Порядок строк в CSV-задании.",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text("Артикулы в базе", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ScannerColors.TextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        ModeDropdown(
            label = "Режим",
            value = ruleSettings.articleMode,
            options = RuleSettings.ARTICLE_MODE_LABELS,
            onSelected = { onSettingsChanged(ruleSettings.copy(articleMode = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Авто: нет колонки или все пустые → нет артикулов; заполнена полностью → у всех; частично → не у всех. " +
                "Пустой артикул, нули, «нет», «-», «none» считаются отсутствием.",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(20.dp))
        Text("Адреса хранения", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ScannerColors.TextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        ModeDropdown(
            label = "Наличие",
            value = ruleSettings.addressMode,
            options = RuleSettings.ADDRESS_MODE_LABELS,
            onSelected = { onSettingsChanged(ruleSettings.copy(addressMode = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        CenteredTextField("Разделитель", ruleSettings.addressSeparator) {
            onSettingsChanged(ruleSettings.copy(addressSeparator = it))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Формат: ряд-стеллаж-полка или ряд-стеллаж-полка-ячейка. Примеры: А-12-1-6, 04-2-15-3, 4-7-3. " +
                "Обход: слева направо и снизу вверх. Если адреса включены, колонка «Адрес» всегда пишется в CSV.",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(20.dp))
        Text("Сортировка задания", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ScannerColors.TextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        ModeDropdown(
            label = "Ключ",
            value = ruleSettings.sortMode,
            options = RuleSettings.SORT_MODE_LABELS,
            onSelected = { onSettingsChanged(ruleSettings.copy(sortMode = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "По адресам: пустые адреса в конец. По артикулам: сначала с буквами, потом только цифры. " +
                "По названию: первые два слова, без учёта регистра. Артикула с буквой как в начале, так и в конце — попадают в начало списка. " +
                "Без сортировки: строки идут в порядке заказа.",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = ruleSettings.hyphenSplitsWords,
                onCheckedChange = { onSettingsChanged(ruleSettings.copy(hyphenSplitsWords = it)) }
            )
            Text("Дефис разделяет слова в названии", color = ScannerColors.TextPrimary, fontSize = 14.sp)
        }
        Text(
            text = "По умолчанию дефис — часть слова, как в «нож-бабочка».",
            fontSize = 13.sp,
            color = ScannerColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onReset,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Track)
            ) {
                Text("Сбросить", color = ScannerColors.TextPrimary)
            }
            Button(
                onClick = onSave,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Success)
            ) {
                Text("Сохранить", color = ScannerColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun ModeDropdown(
    label: String,
    value: String,
    options: Map<String, String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 14.sp, color = ScannerColors.TextSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        Box {
            Button(
                onClick = { expanded = true },
                colors = ButtonDefaults.buttonColors(containerColor = ScannerColors.Track),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(options[value] ?: value, color = ScannerColors.TextPrimary)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (id, title) ->
                    DropdownMenuItem(
                        text = { Text(title) },
                        onClick = {
                            onSelected(id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CenteredIntField(label: String, value: Int, onValueChange: (Int) -> Unit) {
    CenteredTextField(label, value.toString()) { text ->
        text.toIntOrNull()?.takeIf { it >= 0 }?.let(onValueChange)
    }
}
