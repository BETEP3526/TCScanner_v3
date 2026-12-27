package com.tcs.scanner.csvgenerator

import android.util.Log
import java.io.InputStream

/**
 * Позиция заказа из CSV-файла.
 */
data class CsvOrderItem(
    val barcode: String,
    val article: String,
    val quantity: Double,
    val description: String
)

/**
 * Информация о заказе из CSV-файла.
 */
data class CsvOrderInfo(
    val orderNumber: String?,
    val customerName: String?,
    val items: List<CsvOrderItem>,
    val fileName: String? = null
)

/**
 * Парсер CSV-файлов заказов.
 * Позволяет загружать CSV, сгенерированные вне приложения.
 */
object CsvOrderParser {

    private val tag = "CsvOrderParser"

    /**
     * Парсит CSV-файл заказа.
     * @param inputStream Поток с содержимым CSV (UTF-8 с BOM)
     * @param csvSettings Настройки маппинга колонок
     * @return CsvOrderInfo с номером заказа, заказчиком и списком позиций
     */
    fun parse(
        inputStream: InputStream,
        csvSettings: com.tcs.scanner.data.models.CsvSettings
    ): CsvOrderInfo {
        val content = inputStream.bufferedReader(java.nio.charset.StandardCharsets.UTF_8).use { it.readText() }
        val cleanContent = content.replace("\uFEFF", "")
        val lines = cleanContent.lines().filter { it.isNotBlank() }

        if (lines.size < 2) {
            Log.w(tag, "⚠️ CSV слишком короткий: ${lines.size} строк")
            return CsvOrderInfo(null, null, emptyList())
        }

        // Парсим заголовок
        val headers = lines[0].split(csvSettings.delimiter).map { it.trim() }
        Log.d(tag, "📄 Заголовки: $headers")

        // Определяем индексы колонок
        val colIndex = determineColumnIndex(headers, csvSettings)
        Log.d(tag, "🔍 Индексы колонок: $colIndex")

        // Проверяем обязательные колонки
        val requiredCols = listOf("article", "quantity")
        for (col in requiredCols) {
            if (col !in colIndex) {
                Log.e(tag, "❌ Не найдена обязательная колонка: $col")
                return CsvOrderInfo(null, null, emptyList())
            }
        }

        // Парсим данные
        val items = mutableListOf<CsvOrderItem>()

        for (lineNum in 1 until lines.size) {
            val line = lines[lineNum]
            if (line.isBlank()) continue
            if ("ИТОГО" in line) break

            val columns = line.split(csvSettings.delimiter).map { it.trim() }

            val article = columns.getOrElse(colIndex["article"]!!) { continue }
            val quantity = columns[colIndex["quantity"]!!].toDoubleOrNull() ?: continue

            val barcode = columns.getOrElse(colIndex["barcode"]!!) { article }
            val description = columns.getOrElse(colIndex["description"]!!) { article }

            items.add(CsvOrderItem(
                barcode = barcode,
                article = article,
                quantity = quantity,
                description = description
            ))
        }

        Log.d(tag, "📊 Найдено позиций: ${items.size}")

        return CsvOrderInfo(null, null, items, null)
    }

    private fun determineColumnIndex(
        headers: List<String>,
        csvSettings: com.tcs.scanner.data.models.CsvSettings
    ): Map<String, Int> {
        val colIndex = mutableMapOf<String, Int>()

        // Сначала по названию: колонка «Адрес» может стоять первой и сдвигать индексы.
        for (i in headers.indices) {
            val h = headers[i]
            if (colIndex["barcode"] == null &&
                (h.equals(csvSettings.barcodeColumnName, ignoreCase = true) ||
                    h.contains("шк", ignoreCase = true) || h.contains("barcode", ignoreCase = true))
            ) {
                colIndex["barcode"] = i
            }
            if (colIndex["article"] == null &&
                (h.equals(csvSettings.articleColumnName, ignoreCase = true) ||
                    h.contains("артик", ignoreCase = true) || h.contains("article", ignoreCase = true))
            ) {
                colIndex["article"] = i
            }
            if (colIndex["quantity"] == null &&
                (h.equals(csvSettings.quantityColumnName, ignoreCase = true) ||
                    h.contains("кол", ignoreCase = true) || h.contains("quant", ignoreCase = true))
            ) {
                colIndex["quantity"] = i
            }
            if (colIndex["description"] == null &&
                (h.equals(csvSettings.descriptionColumnName, ignoreCase = true) ||
                    h.contains("опис", ignoreCase = true) || h.contains("desc", ignoreCase = true))
            ) {
                colIndex["description"] = i
            }
            if (colIndex["address"] == null &&
                (h.equals(csvSettings.addressColumnName, ignoreCase = true) ||
                    h.contains("адрес", ignoreCase = true) || h.contains("address", ignoreCase = true))
            ) {
                colIndex["address"] = i
            }
        }

        if (colIndex["barcode"] == null && csvSettings.csvOrderBarcodeColumnIndex > 0 &&
            csvSettings.csvOrderBarcodeColumnIndex <= headers.size
        ) {
            colIndex["barcode"] = csvSettings.csvOrderBarcodeColumnIndex - 1
        }
        if (colIndex["article"] == null && csvSettings.csvOrderArticleColumnIndex > 0 &&
            csvSettings.csvOrderArticleColumnIndex <= headers.size
        ) {
            colIndex["article"] = csvSettings.csvOrderArticleColumnIndex - 1
        }
        if (colIndex["quantity"] == null && csvSettings.csvOrderQuantityColumnIndex > 0 &&
            csvSettings.csvOrderQuantityColumnIndex <= headers.size
        ) {
            colIndex["quantity"] = csvSettings.csvOrderQuantityColumnIndex - 1
        }
        if (colIndex["description"] == null && csvSettings.csvOrderDescriptionColumnIndex > 0 &&
            csvSettings.csvOrderDescriptionColumnIndex <= headers.size
        ) {
            colIndex["description"] = csvSettings.csvOrderDescriptionColumnIndex - 1
        }
        if (colIndex["address"] == null && csvSettings.csvOrderAddressColumnIndex > 0 &&
            csvSettings.csvOrderAddressColumnIndex <= headers.size
        ) {
            colIndex["address"] = csvSettings.csvOrderAddressColumnIndex - 1
        }

        return colIndex
    }
}
