package com.tcs.scanner.csvgenerator

import android.util.Log
import com.tcs.scanner.data.models.TxtSettings
import java.io.InputStream
import java.nio.charset.Charset

/**
 * Позиция заказа из TXT-файла 1С.
 */
data class TxtOrderItem(
    val article: String,
    val descriptionFromTxt: String,
    val boxes: Double,
    val quantity: Double,
    val unit: String
)

/**
 * Информация о заказе из TXT-файла 1С.
 */
data class TxtOrderInfo(
    val orderNumber: String?,
    val customerName: String?,
    val items: List<TxtOrderItem>,
    val fileName: String? = null
)

/**
 * Парсер TXT-файлов из 1С.
 * Семантика generator_v3.4_vscode_gui_v4.py: parse_txt_order / extract_item_from_tokens.
 */
class TxtParser(private val settings: TxtSettings = TxtSettings()) {

    private val tag = "TxtParser"

    fun parse(inputStream: InputStream): TxtOrderInfo {
        val bytes = inputStream.readBytes()
        val content = decodeText(bytes)
        val lines = content.lines()
        Log.d(tag, "Прочитано строк: ${lines.size}")

        var orderNumber: String? = null
        var customerName: String? = null
        for (line in lines) {
            if (orderNumber == null && "Заказ покупателя" in line && "№" in line) {
                extractOrderNumber(line)?.let {
                    orderNumber = it
                    Log.d(tag, "Найден номер заказа: $orderNumber")
                }
            }
            if (customerName == null && "Заказчик:" in line) {
                customerName = line.substringAfter("Заказчик:").trim()
                Log.d(tag, "Найден заказчик: $customerName")
            }
        }

        val items = mutableListOf<TxtOrderItem>()
        var firstDataLine: Int? = null
        for ((index, line) in lines.withIndex()) {
            if (settings.dataEndMarker.isNotBlank() && settings.dataEndMarker in line) {
                Log.d(tag, "Дошли до ${settings.dataEndMarker} (строка ${index + 1})")
                break
            }
            if (line.isBlank()) continue
            val item = extractItemFromTokens(splitColumns(line), settings) ?: continue
            if (firstDataLine == null) {
                firstDataLine = index + 1
                Log.d(tag, "Первая строка данных: ${index + 1}")
            }
            items.add(item)
        }

        if (firstDataLine == null) {
            Log.w(tag, "НЕ НАЙДЕНО НИ ОДНОЙ СТРОКИ С ДАННЫМИ")
        }
        Log.d(tag, "Найдено позиций: ${items.size}")

        val generatedFileName = buildFileName(orderNumber, customerName)
        return TxtOrderInfo(orderNumber, customerName, items, generatedFileName)
    }

    companion object {
        private val FLOAT_RE = Regex("""^\d+(?:[.,]\d+)?$""")
        private val FROM_DATE_RE = Regex("""\s+от\s+""")
        private val FORBIDDEN_NAME_CHARS = setOf('<', '>', ':', '"', '/', '\\', '|', '?', '*')
        private val CP1251: Charset = Charset.forName("windows-1251")

        fun decodeText(bytes: ByteArray): String {
            val utf8 = String(bytes, Charsets.UTF_8).replace("\uFEFF", "")
            val utf8Bad = utf8.count { it == '\uFFFD' }
            if (utf8Bad == 0) return utf8
            val cp1251 = String(bytes, CP1251).replace("\uFEFF", "")
            val cp1251Bad = cp1251.count { it == '\uFFFD' }
            return if (cp1251Bad < utf8Bad) cp1251 else utf8
        }

        fun splitColumns(line: String): List<String> {
            val tokens = if ('\t' in line) {
                line.split('\t').map { it.trim() }
            } else {
                line.trim().split(Regex("""\s{2,}""")).map { it.trim() }
            }
            return tokens.filter { it.isNotEmpty() }
        }

        fun toFloat(s: String): Double? {
            val trimmed = s.trim()
            if (!FLOAT_RE.matches(trimmed)) return null
            return trimmed.replace(',', '.').toDoubleOrNull()
        }

        fun extractOrderNumber(line: String): String? {
            val idx = line.indexOf('№')
            if (idx == -1) return null
            var tail = line.substring(idx + 1).replace('\u00a0', ' ')
            val m = FROM_DATE_RE.find(tail)
            if (m != null) {
                tail = tail.substring(0, m.range.first)
            }
            val parts = tail.trim().split(Regex("""\s+"""))
            return parts.firstOrNull()?.takeIf { it.isNotEmpty() }
        }

        fun extractItemFromTokens(tokens: List<String>, settings: TxtSettings): TxtOrderItem? {
            val articlePos = settings.articlePos
            val descriptionPos = settings.descriptionPos
            val numbersStartPos = settings.numbersStartPos
            val boxesIdx = settings.boxesNumIndex
            val qtyIdx = settings.quantityNumIndex
            val unitsSet = settings.unitsSet

            val minRequired = maxOf(articlePos, descriptionPos, numbersStartPos) + 1
            if (tokens.size < minRequired) return null

            val article = tokens.getOrNull(articlePos).orEmpty()
            val description = tokens.getOrNull(descriptionPos).orEmpty()
            if (SortRules.isMissingArticle(article) && description.isEmpty()) return null
            val rest = if (tokens.size > numbersStartPos) tokens.subList(numbersStartPos, tokens.size) else emptyList()
            if (rest.isEmpty()) return null

            val nums = mutableListOf<Double>()
            var unit = ""
            var unitFound = false
            for (t in rest) {
                if (t.lowercase() in unitsSet) {
                    unit = t.lowercase()
                    unitFound = true
                    break
                }
                val v = toFloat(t)
                if (v != null) nums.add(v)
            }
            if (!unitFound) {
                nums.clear()
                for (t in rest) {
                    val v = toFloat(t)
                    if (v != null) nums.add(v)
                }
            }

            val maxIdx = maxOf(boxesIdx, qtyIdx)
            if (nums.size <= maxIdx) return null

            val boxes = nums[boxesIdx]
            var quantity = nums[qtyIdx]
            if (boxes <= 0) return null
            if (quantity == 0.0) quantity = boxes

            return TxtOrderItem(
                article = article,
                descriptionFromTxt = description,
                boxes = boxes,
                quantity = quantity,
                unit = unit
            )
        }

        fun sanitizeFilename(name: String?): String {
            if (name.isNullOrEmpty()) return "заказ"
            val result = buildString {
                for (c in name) {
                    if (c.code < 32 || c in FORBIDDEN_NAME_CHARS) append('_') else append(c)
                }
            }.trimEnd(' ', '.')
            return result.ifEmpty { "заказ" }
        }

        fun buildFileName(orderNumber: String?, customerName: String?): String {
            val filename = when {
                !orderNumber.isNullOrBlank() && !customerName.isNullOrBlank() ->
                    "${orderNumber}_${customerName}"
                !customerName.isNullOrBlank() -> customerName
                !orderNumber.isNullOrBlank() -> orderNumber
                else -> "заказ"
            }
            return sanitizeFilename(filename)
        }
    }
}
