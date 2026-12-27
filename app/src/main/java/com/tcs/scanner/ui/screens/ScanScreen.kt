package com.tcs.scanner.ui.screens

import android.content.res.Configuration
import android.util.Log
import android.view.WindowManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.platform.LocalLifecycleOwner as ComposeLocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tcs.scanner.BarcodeCallback
import com.tcs.scanner.data.models.TaskItem
import com.tcs.scanner.ui.theme.LocalScannerPalette
import com.tcs.scanner.ui.theme.ScannerColors
import com.tcs.scanner.utils.SoundUtils
import com.tcs.scanner.utils.VibrationUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    taskName: String,
    items: List<TaskItem>,
    onBack: () -> Unit,
    onProgressChanged: (List<TaskItem>) -> Unit,
    onComplete: (List<TaskItem>) -> Unit,
    errorSoundId: Int,
    soundUtils: SoundUtils
) {
    val context = LocalContext.current
    val vibrationUtils = remember { VibrationUtils(context) }
    @Suppress("DEPRECATION")
    val lifecycleOwner = ComposeLocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(errorSoundId) {
        soundUtils.loadSound(errorSoundId)
    }

    // Не гасить экран
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? android.app.Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val palette = LocalScannerPalette.current
    var backgroundColor by remember { mutableStateOf(palette.Background) }
    LaunchedEffect(palette.Background) {
        backgroundColor = palette.Background
    }

    val scanItems = remember {
        mutableStateListOf<TaskItem>().apply {
            addAll(items.map { it.copy() })
        }
    }

    var showQuantityDialog by remember { mutableStateOf(false) }
    var quantityDialogBarcode by remember { mutableStateOf("") }
    var lastScannedBarcode by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf("") }
    var messageColor by remember { mutableStateOf(palette.TextSecondary) }
    var showCompleteDialog by remember { mutableStateOf(false) }

    val totalPlan = scanItems.sumOf { it.quantity.toInt() }
    val totalScanned = scanItems.sumOf { it.scanned.toInt() }

    // Адаптивные размеры под ландшафт
    val statusFontSize = if (isLandscape) 18.sp else 24.sp
    val statusPadding = if (isLandscape) 8.dp else 12.dp
    val progressHeight = if (isLandscape) 8.dp else 12.dp
    val itemFontSize = if (isLandscape) 14.sp else 16.sp
    val descFontSize = if (isLandscape) 12.sp else 14.sp
    val progressFontSize = if (isLandscape) 11.sp else 13.sp

    val listState = rememberLazyListState()

    fun handleBarcode(barcode: String) {
        val cleanBarcode = barcode.trim().replace("\n", "").replace("\r", "")
        lastScannedBarcode = cleanBarcode
        Log.d("ScanScreen", "🔔 ПОЛУЧЕН ШК: '$cleanBarcode'")

        val itemToScan = scanItems.find { it.barcode == cleanBarcode && it.scanned < it.quantity }

        if (itemToScan != null) {
            val index = scanItems.indexOf(itemToScan)
            if (index != -1) {
                scanItems[index] = itemToScan.copy(scanned = itemToScan.scanned + 1)
                lastScannedBarcode = cleanBarcode
                vibrationUtils.vibrateShort()
                statusMessage = "✅ ${itemToScan.article} +1 (${(itemToScan.scanned + 1).toInt()}/${itemToScan.quantity.toInt()})"
                messageColor = palette.Success
                onProgressChanged(scanItems.toList())
                backgroundColor = palette.SuccessDark
                lifecycleOwner.lifecycleScope.launch {
                    delay(300L)
                    backgroundColor = palette.Background
                }
                // Прокрутка к отсканированной позиции.
                lifecycleOwner.lifecycleScope.launch {
                    delay(50L)
                    val currentIndex = scanItems.indexOfFirst { it.barcode == cleanBarcode }
                    if (currentIndex != -1) {
                        listState.scrollToItem(currentIndex)
                    }
                }
            }
        } else {
            vibrationUtils.vibrateLong()
            soundUtils.playSound(errorSoundId)

            val existingItem = scanItems.find { it.barcode == cleanBarcode }

            if (existingItem != null) {
                // ШК есть в задании, но уже отсканирован
                statusMessage = "⚠️ ШК $cleanBarcode\t --- \tАрт. ${existingItem.article} уже выполнен! Лишнее!"
                messageColor = palette.Error
            } else {
                // ШК вообще не найден
                statusMessage = "❌ ШК $cleanBarcode не найден в задании!"
                messageColor = palette.Error
            }

            backgroundColor = palette.Error
            lifecycleOwner.lifecycleScope.launch {
                delay(600L)
                backgroundColor = palette.Background
            }
        }
    }

    // Регистрируем обработчик штрихкодов
    DisposableEffect(Unit) {
        BarcodeCallback.barcodeHandler = { barcode ->
            handleBarcode(barcode)
        }
        onDispose {
            BarcodeCallback.barcodeHandler = null
        }
    }

    Scaffold(
        modifier = Modifier.background(backgroundColor),
        containerColor = backgroundColor,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = taskName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = ScannerColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", fontSize = 20.sp)
                    }
                },
                actions = {
                    // Кнопка "Завершить" перенесена в основной контент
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
                .background(backgroundColor)
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 8.dp))

            // Статус скана — только когда есть сообщение
            if (statusMessage.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = messageColor.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusMessage,
                        fontSize = statusFontSize,
                        color = messageColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(statusPadding)
                    )
                }
            }

            // Последний ШК
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (lastScannedBarcode != null) ScannerColors.SuccessDark else ScannerColors.Background
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "📥 ${lastScannedBarcode ?: "—"}",
                    fontSize = if (isLandscape) 16.sp else 20.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (lastScannedBarcode != null) ScannerColors.Success else ScannerColors.TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = if (isLandscape) 6.dp else 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 8.dp))

            // Прогресс
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = ScannerColors.Surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = if (isLandscape) 6.dp else 10.dp)
                ) {
                    Text(
                        text = "Прогресс: $totalScanned / $totalPlan",
                        fontSize = if (isLandscape) 14.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScannerColors.TextPrimary
                    )
                    LinearProgressIndicator(
                        progress = { if (totalPlan > 0) totalScanned.toFloat() / totalPlan else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(progressHeight),
                        color = ScannerColors.Success,
                        trackColor = ScannerColors.Track
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))

            // Кнопка "Завершить"
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = ScannerColors.Surface
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Button(
                    onClick = { showCompleteDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ScannerColors.Success
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Завершить", color = ScannerColors.OnAccent, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "Позиции:",
                fontSize = if (isLandscape) 14.sp else 16.sp,
                fontWeight = FontWeight.Medium,
                color = ScannerColors.TextPrimary,
                modifier = Modifier.padding(bottom = if (isLandscape) 2.dp else 4.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 2.dp else 4.dp),
                state = listState
            ) {
                items(scanItems) { item ->
                    ItemRow(
                        item = item,
                        isLandscape = isLandscape,
                        onQuantityRequest = { barcode ->
                            quantityDialogBarcode = barcode
                            showQuantityDialog = true
                        }
                    )
                }
            }
        }
    }

    if (showCompleteDialog) {
        CompleteDialog(
            totalPlan = totalPlan,
            totalScanned = totalScanned,
            onConfirm = {
                onComplete(scanItems.toList())
                showCompleteDialog = false
            },
            onDismiss = { showCompleteDialog = false }
        )
    }

    if (showQuantityDialog) {
        QuantityDialog(
            barcode = quantityDialogBarcode,
            onConfirm = { quantity ->
                val itemToScan = scanItems.find { it.barcode == quantityDialogBarcode }
                if (itemToScan != null) {
                    val index = scanItems.indexOf(itemToScan)
                    if (index != -1) {
                        scanItems[index] = itemToScan.copy(
                            scanned = quantity.toDouble(),
                            manualScanned = true
                        )
                        onProgressChanged(scanItems.toList())
                    }
                }
                showQuantityDialog = false
            },
            onDismiss = { showQuantityDialog = false }
        )
    }
}

// ============================================================
// ItemRow С ПРОГРЕСС-БАРОМ И ДАБЛТАПОМ
// ============================================================
@Composable
fun ItemRow(
    item: TaskItem,
    isLandscape: Boolean,
    onQuantityRequest: (String) -> Unit
) {
    val isCompleted = item.scanned >= item.quantity
    val isInProgress = item.scanned > 0 && !isCompleted
    val progress = if (item.quantity > 0) (item.scanned / item.quantity).toFloat() else 0f

    val statusColor = when {
        isCompleted -> ScannerColors.Success
        isInProgress -> ScannerColors.InProgress
        else -> ScannerColors.TextDisabled
    }

    // Адаптивные размеры
    val fontSize = if (isLandscape) 14.sp else 16.sp
    val descFontSize = if (isLandscape) 12.sp else 14.sp
    val progressFontSize = if (isLandscape) 11.sp else 13.sp
    val padding = if (isLandscape) 8.dp else 12.dp

    // Даблтап
    var lastClickTime by remember { mutableStateOf(0L) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                val now = System.currentTimeMillis()
                if (now - lastClickTime < 300) {
                    onQuantityRequest(item.barcode)
                }
                lastClickTime = now
            },
        colors = CardDefaults.cardColors(
            containerColor = when {
                isCompleted -> ScannerColors.SuccessDark
                isInProgress -> ScannerColors.SurfaceVariant
                else -> ScannerColors.Surface
            }
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.address,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                    color = ScannerColors.TextPrimary,
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 👇 ФЛАГ РУЧНОГО ВВОДА — НЕ ИСЧЕЗАЕТ ДАЖЕ ПРИ ПОЛНОМ КОЛИЧЕСТВЕ
                    if (item.manualScanned) {
                        Text(
                            text = "✏️",
                            fontSize = fontSize * 0.8f,
                            color = ScannerColors.InProgress
                        )
                    }
                    Text(
                        text = when {
                            isCompleted -> "✅"
                            isInProgress -> "⏳"
                            else -> "⬜"
                        },
                        fontSize = fontSize * 0.8f,
                        color = statusColor
                    )
                }
            }

            if (item.article.isNotEmpty()) {
                Text(
                    text = item.article,
                    fontSize = descFontSize,
                    color = ScannerColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (item.description.isNotEmpty()) {
                Text(
                    text = item.description,
                    fontSize = descFontSize,
                    color = ScannerColors.TextSecondary,
                    maxLines = if (isLandscape) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isLandscape) 6.dp else 8.dp),
                    color = statusColor,
                    trackColor = ScannerColors.Track
                )
                Text(
                    text = "${item.scanned.toInt()} / ${item.quantity.toInt()}",
                    fontSize = progressFontSize,
                    color = ScannerColors.TextPrimary.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// ============================================================
// COMPLETE DIALOG
// ============================================================
@Composable
fun CompleteDialog(
    totalPlan: Int,
    totalScanned: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isComplete = totalScanned >= totalPlan
    val statusText = if (isComplete) "✅ Выполнено!" else "⚠️ Не завершено"
    val statusColor = if (isComplete) ScannerColors.Success else ScannerColors.InProgress

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = ScannerColors.Surface
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = statusText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "План: $totalPlan | Факт: $totalScanned",
                    fontSize = 16.sp,
                    color = ScannerColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScannerColors.Track
                        )
                    ) {
                        Text("Отмена", color = ScannerColors.TextPrimary)
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isComplete) ScannerColors.Success else ScannerColors.InProgress
                        )
                    ) {
                        Text("Подтвердить", color = ScannerColors.TextPrimary)
                    }
                }
            }
        }
    }
}

// ============================================================
// QUANTITY DIALOG
// ============================================================
@Composable
fun QuantityDialog(
    barcode: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var quantity by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = ScannerColors.Surface
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Введите количество",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = ScannerColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ШК: $barcode",
                    fontSize = 14.sp,
                    color = ScannerColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Количество", color = ScannerColors.TextPrimary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = ScannerColors.TextPrimary,
                        unfocusedTextColor = ScannerColors.TextPrimary,
                        focusedContainerColor = ScannerColors.SurfaceVariant,
                        unfocusedContainerColor = ScannerColors.SurfaceVariant,
                        focusedLabelColor = ScannerColors.TextPrimary,
                        unfocusedLabelColor = ScannerColors.TextSecondary,
                        focusedIndicatorColor = ScannerColors.Success,
                        unfocusedIndicatorColor = ScannerColors.TextSecondary,
                        cursorColor = ScannerColors.TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScannerColors.Track
                        )
                    ) {
                        Text("Отмена", color = ScannerColors.TextPrimary)
                    }
                    Button(
                        onClick = {
                            val qty = quantity.toIntOrNull()
                            if (qty != null && qty > 0) {
                                onConfirm(qty)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScannerColors.Success
                        )
                    ) {
                        Text("OK", color = ScannerColors.TextPrimary)
                    }
                }
            }
        }
    }
}
