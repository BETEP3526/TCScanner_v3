package com.tcs.scanner.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.google.gson.Gson
import com.tcs.scanner.data.models.CsvSettings
import com.tcs.scanner.data.models.Task
import com.tcs.scanner.data.models.TaskItem
import com.tcs.scanner.data.models.TaskProgress
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.InputStream
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun resolveCsvColumn(headers: List<String>, name: String, index1: Int): Int {
    val byName = headers.indexOfFirst { it == name && name.isNotBlank() }
    if (byName >= 0) return byName
    if (index1 > 0 && index1 <= headers.size) return index1 - 1
    return -1
}

internal fun parseTaskItems(lines: List<String>, csvSettings: CsvSettings): List<TaskItem> {
    if (lines.isEmpty()) return emptyList()
    val delimiter = csvSettings.delimiter.ifBlank { ";" }
    val headerColumns = lines[0].replace("\uFEFF", "").trim().split(delimiter).map { it.trim() }
    val barcodeIdx = resolveCsvColumn(headerColumns, csvSettings.barcodeColumnName, csvSettings.csvOrderBarcodeColumnIndex)
    val articleIdx = resolveCsvColumn(headerColumns, csvSettings.articleColumnName, csvSettings.csvOrderArticleColumnIndex)
    val quantityIdx = resolveCsvColumn(headerColumns, csvSettings.quantityColumnName, csvSettings.csvOrderQuantityColumnIndex)
    val descriptionIdx = resolveCsvColumn(headerColumns, csvSettings.descriptionColumnName, csvSettings.csvOrderDescriptionColumnIndex)
    val addressName = csvSettings.addressColumnName.ifBlank { "Адрес" }
    val addressIdx = resolveCsvColumn(headerColumns, addressName, csvSettings.csvOrderAddressColumnIndex)
    if (barcodeIdx == -1 || articleIdx == -1 || quantityIdx == -1) return emptyList()

    val items = mutableListOf<TaskItem>()
    for (i in 1 until lines.size) {
        val line = lines[i].trim()
        if (line.isEmpty()) continue
        val parts = line.split(delimiter).map { it.trim() }
        if (parts.size <= maxOf(barcodeIdx, articleIdx, quantityIdx)) continue
        val barcode = parts.getOrNull(barcodeIdx) ?: continue
        val article = parts.getOrNull(articleIdx) ?: continue
        val quantity = parts.getOrNull(quantityIdx)?.toDoubleOrNull() ?: continue
        val description = if (descriptionIdx != -1 && csvSettings.enabledColumns.contains("Описание")) {
            parts.getOrElse(descriptionIdx) { "" }
        } else {
            ""
        }
        val address = if (addressIdx >= 0) parts.getOrElse(addressIdx) { "" } else ""
        items.add(TaskItem(barcode, article, quantity, description, address))
    }
    return items
}

class TaskRepository(
    private val context: Context,
    private val settingsRepository: SettingsRepository = SettingsRepository(context)
) {

    private val prefs = context.getSharedPreferences("tcs_scanner", Context.MODE_PRIVATE)
    private val contentResolver: ContentResolver = context.contentResolver
    private val tag = "TaskRepository"
    private val gson = Gson()

    fun saveFolderUri(uri: String) {
        prefs.edit().putString("folder_uri", uri).apply()
        Log.d(tag, "Сохранён URI папки: $uri")
    }

    fun getFolderUri(): String? {
        return prefs.getString("folder_uri", null)
    }

    fun saveProgress(task: Task) {
        val progressMap = task.items.associate { it.barcode to it.scanned }
        val status = determineStatus(task.items)
        val progress = TaskProgress(
            fileName = task.fileName,
            scannedItems = progressMap,
            status = status,
            lastUpdated = System.currentTimeMillis()
        )
        val json = gson.toJson(progress)
        prefs.edit().putString("progress_${task.fileName}", json).apply()
        Log.d(tag, "💾 Прогресс сохранён для ${task.fileName}: $progressMap (статус: $status)")
    }

    fun loadProgress(fileName: String): TaskProgress? {
        val json = prefs.getString("progress_$fileName", null) ?: return null
        return try {
            gson.fromJson(json, TaskProgress::class.java)
        } catch (e: Exception) {
            Log.e(tag, "Ошибка загрузки прогресса для $fileName", e)
            null
        }
    }

    fun applyProgressToTask(task: Task): Task {
        val progress = loadProgress(task.fileName) ?: return task

        val updatedItems = task.items.map { item ->
            val scanned = progress.scannedItems[item.barcode] ?: 0.0
            item.copy(scanned = scanned)
        }

        val total = updatedItems.sumOf { it.quantity.toInt() }
        val scanned = updatedItems.sumOf { it.scanned.toInt() }
        val status = when {
            scanned == 0 -> "Не начато"
            scanned >= total -> "Выполнено"
            else -> "Начато"
        }

        val percent = if (total > 0) (scanned * 100 / total) else 0

        return task.copy(
            items = updatedItems,
            status = status,
            completedItems = scanned,
            percent = percent
        )
    }

    fun clearProgress(fileName: String) {
        prefs.edit().remove("progress_$fileName").apply()
        Log.d(tag, "🗑️ Прогресс сброшен для $fileName")
    }

    private fun determineStatus(items: List<TaskItem>): String {
        val total = items.sumOf { it.quantity.toInt() }
        val scanned = items.sumOf { it.scanned.toInt() }
        return when {
            scanned == 0 -> "Не начато"
            scanned >= total -> "Выполнено"
            else -> "Начато"
        }
    }

    suspend fun loadAllTasks(): List<Task> = withContext(Dispatchers.IO) {
        val folderUriString = getFolderUri()
        if (folderUriString == null) {
            Log.d(tag, "Папка не выбрана")
            return@withContext emptyList()
        }

        Log.d(tag, "Загружаем из URI: $folderUriString")
        val folderUri = Uri.parse(folderUriString)
        val tasks = mutableListOf<Task>()
        val csvSettings = settingsRepository.loadCsvSettings()

        try {
            val docId = DocumentsContract.getTreeDocumentId(folderUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(folderUri, docId)

            val cursor = contentResolver.query(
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
                    if (name != null && name.endsWith(".csv")) {
                        val fileDocId = it.getString(0)
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(folderUri, fileDocId)
                        val task = loadTaskFromUri(fileUri, csvSettings)
                        if (task != null) {
                            tasks.add(task)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Ошибка при загрузке заданий", e)
        }

        return@withContext tasks.sortedBy { it.fileName }.map { applyProgressToTask(it) }
    }

    private fun loadTaskFromUri(uri: Uri, csvSettings: CsvSettings): Task? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            // Читаем весь файл как строку с UTF-8
            val content = inputStream.bufferedReader().use { it.readText() }
            // Удаляем BOM если есть
            val cleanContent = content.replace("\uFEFF", "")
            val lines = cleanContent.lines()

            Log.d(tag, "📄 CSV файл: ${uri.lastPathSegment}, строк: ${lines.size}")

            if (lines.isEmpty()) {
                Log.w(tag, "⚠️ CSV файл пустой")
                return null
            }

            val headerColumns = lines[0].replace("\uFEFF", "").trim()
                .split(csvSettings.delimiter).map { it.trim() }
            Log.d(tag, "📋 Заголовки CSV: $headerColumns")

            val items = parseTaskItems(lines, csvSettings)

            if (items.isEmpty()) return null

            val fileName = uri.lastPathSegment?.substringAfterLast("/")?.substringBeforeLast(".") ?: "Задание"

            val totalItems = items.sumOf { it.quantity.toInt() }

            return Task(
                fileName = fileName,
                filePath = uri.toString(),
                items = items,
                status = "Не начато",
                totalItems = totalItems,
                completedItems = 0,
                percent = 0
            )
        } catch (e: Exception) {
            Log.e(tag, "Ошибка при чтении CSV", e)
            null
        }
    }
}
