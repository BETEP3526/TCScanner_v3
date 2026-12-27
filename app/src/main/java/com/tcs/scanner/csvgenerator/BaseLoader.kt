package com.tcs.scanner.csvgenerator

import android.util.Log
import com.tcs.scanner.data.models.ExcelSettings
import com.tcs.scanner.data.models.RuleSettings
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.InputStream

/**
 * Загрузчик Excel-базы. Имя колонки важнее позиции (как load_base в Python).
 */
class BaseLoader {

    private val tag = "BaseLoader"

    fun loadBase(
        inputStream: InputStream,
        excelSettings: ExcelSettings,
        ruleSettings: RuleSettings = RuleSettings()
    ): BaseCatalog {
        val rules = ruleSettings.normalized()
        val workbook = XSSFWorkbook(inputStream)
        val sheet = workbook.getSheetAt(0)
        val headerRow = sheet.getRow(0)
            ?: throw IllegalArgumentException("В Excel нет строки заголовков")

        val headers = mutableListOf<String>()
        val lastCell = headerRow.lastCellNum.toInt().coerceAtLeast(0)
        for (i in 0 until lastCell) {
            headers.add(getCellStringValue(headerRow.getCell(i))?.trim().orEmpty())
        }

        val colIndex = mutableMapOf<String, Int>()
        fun findCol(field: String, name: String, pos: Int) {
            val byName = headers.indexOfFirst { it == name && name.isNotBlank() }
            if (byName >= 0) {
                colIndex[field] = byName
                return
            }
            if (pos > 0 && pos <= headers.size) {
                colIndex[field] = pos - 1
            }
        }

        findCol("article", excelSettings.articleColumnName, excelSettings.articleColumnIndex)
        findCol("barcode", excelSettings.barcodeColumnName, excelSettings.barcodeColumnIndex)
        findCol("capacity", excelSettings.capacityColumnName, excelSettings.capacityColumnIndex)
        findCol("type", excelSettings.typeColumnName, excelSettings.typeColumnIndex)
        findCol("description", excelSettings.descriptionColumnName, excelSettings.descriptionColumnIndex)
        findCol("address", excelSettings.addressColumnName, excelSettings.addressColumnIndex)

        Log.d(tag, "Найдены колонки: $colIndex")

        val required = listOf("barcode", "capacity", "type", "description")
        val missing = required.filter { it !in colIndex }
        if (missing.isNotEmpty()) {
            workbook.close()
            throw IllegalArgumentException(
                "Не найдены колонки: $missing. Заголовки: $headers"
            )
        }

        val rawRows = mutableListOf<RawRow>()
        var articleFilled = 0
        var articleEmpty = 0
        var addressFilled = 0
        var addressEmpty = 0

        for (rowNum in 1..sheet.lastRowNum) {
            val row = sheet.getRow(rowNum) ?: continue
            val barcode = getCellStringValue(row.getCell(colIndex.getValue("barcode")))?.trim().orEmpty()
            if (barcode.isEmpty()) continue

            var article = colIndex["article"]?.let {
                getCellStringValue(row.getCell(it))?.trim().orEmpty()
            }.orEmpty()
            val capacity = getCellNumericValue(row.getCell(colIndex.getValue("capacity")))
            val typeStr = getCellStringValue(row.getCell(colIndex.getValue("type")))?.trim()?.lowercase().orEmpty()
            val description = getCellStringValue(row.getCell(colIndex.getValue("description")))?.trim().orEmpty()
            val address = colIndex["address"]?.let {
                getCellStringValue(row.getCell(it))?.trim().orEmpty()
            }.orEmpty()

            val unitType = when (typeStr) {
                "коробка" -> UnitType.BOX
                "штука" -> UnitType.PIECE
                "кг" -> UnitType.KG
                else -> continue
            }

            if (SortRules.isMissingArticle(article)) {
                articleEmpty++
                article = ""
            } else {
                articleFilled++
            }
            if (address.isNotEmpty()) addressFilled++ else addressEmpty++

            rawRows.add(RawRow(article, barcode, capacity, unitType, description, address))
        }

        workbook.close()

        val total = rawRows.size
        val articleColFound = "article" in colIndex
        val addressColFound = "address" in colIndex
        val detectedArticleMode = detectArticleMode(articleColFound, articleFilled, articleEmpty, total)
        val detectedAddressOn = addressColFound && addressFilled > 0

        val articleMode = if (rules.articleMode == RuleSettings.ARTICLE_AUTO) {
            detectedArticleMode
        } else {
            rules.articleMode
        }
        val addressEnabled = when (rules.addressMode) {
            RuleSettings.ADDRESS_ON -> true
            RuleSettings.ADDRESS_OFF -> false
            else -> detectedAddressOn
        }

        Log.d(tag, "Артикулы: всего=$total с артикулом=$articleFilled пустых=$articleEmpty режим=$articleMode авто=$detectedArticleMode")
        Log.d(tag, "Адреса: колонка=$addressColFound с адресом=$addressFilled пустых=$addressEmpty включены=$addressEnabled")

        if (articleMode == RuleSettings.ARTICLE_ALL && !articleColFound) {
            throw IllegalArgumentException("Режим «У всех есть артикулы», но колонка «Артикул» в базе не найдена")
        }
        if (addressEnabled && !addressColFound) {
            throw IllegalArgumentException("Адреса включены, но колонка «Адрес» в базе не найдена")
        }

        val useArticles = articleMode != RuleSettings.ARTICLE_NONE && articleColFound
        for (item in rawRows) {
            if (!useArticles) item.article = ""
            if (!addressEnabled) item.address = ""
        }

        val products = mutableListOf<BaseProduct>()
        val byArticle = mutableMapOf<String, BaseProduct>()
        val groupedByArt = linkedMapOf<String, MutableList<RawRow>>()
        val noArtRows = mutableListOf<RawRow>()
        for (item in rawRows) {
            if (useArticles && item.article.isNotEmpty()) {
                groupedByArt.getOrPut(item.article) { mutableListOf() }.add(item)
            } else {
                noArtRows.add(item)
            }
        }

        for ((article, rows) in groupedByArt) {
            val product = productFromRows(rows)
            products.add(product)
            byArticle[article] = product
        }

        val noArtByDesc = linkedMapOf<String, MutableList<RawRow>>()
        for (item in noArtRows) {
            val key = SortRules.normalizeDescriptionForMatch(item.description)
            noArtByDesc.getOrPut(key) { mutableListOf() }.add(item)
        }
        for ((_, rows) in noArtByDesc) {
            for (packed in packRowsIntoProducts(rows)) {
                products.add(productFromRows(packed))
            }
        }

        val byDescription = mutableMapOf<String, MutableList<BaseProduct>>()
        for (product in products) {
            val key = SortRules.normalizeDescriptionForMatch(product.description)
            if (key.isNotEmpty()) {
                byDescription.getOrPut(key) { mutableListOf() }.add(product)
            }
        }

        val catalog = BaseCatalog(
            products = products,
            byArticle = byArticle,
            byDescription = byDescription,
            articleMode = articleMode,
            detectedArticleMode = detectedArticleMode,
            addressEnabled = addressEnabled,
            stats = BaseStats(
                total = total,
                articleFilled = articleFilled,
                articleEmpty = articleEmpty,
                addressFilled = addressFilled,
                addressEmpty = addressEmpty,
                products = products.size
            )
        )
        Log.d(tag, "Загружено: ${catalog.summaryText()}")
        return catalog
    }

    private fun detectArticleMode(
        articleColFound: Boolean,
        filled: Int,
        empty: Int,
        total: Int
    ): String {
        if (!articleColFound || total == 0 || filled == 0) return RuleSettings.ARTICLE_NONE
        if (empty == 0) return RuleSettings.ARTICLE_ALL
        return RuleSettings.ARTICLE_PARTIAL
    }

    private fun packRowsIntoProducts(rows: List<RawRow>): List<List<RawRow>> {
        val products = mutableListOf<Pair<MutableList<RawRow>, MutableSet<UnitType>>>()
        for (row in rows) {
            var placed = false
            for (product in products) {
                if (row.type !in product.second) {
                    product.first.add(row)
                    product.second.add(row.type)
                    placed = true
                    break
                }
            }
            if (!placed) {
                products.add(mutableListOf(row) to mutableSetOf(row.type))
            }
        }
        return products.map { it.first }
    }

    private fun productFromRows(rows: List<RawRow>): BaseProduct {
        val barcodes = linkedMapOf<String, ExcelBaseItem>()
        var article = ""
        var description = ""
        var address = ""
        for (row in rows) {
            barcodes[row.barcode] = ExcelBaseItem(
                barcode = row.barcode,
                capacity = row.capacity,
                type = row.type,
                description = row.description,
                address = row.address
            )
            if (article.isEmpty() && !SortRules.isMissingArticle(row.article)) article = row.article
            if (description.isEmpty() && row.description.isNotEmpty()) description = row.description
            if (address.isEmpty() && row.address.isNotEmpty()) address = row.address
        }
        return BaseProduct(article, description, address, barcodes)
    }

    private fun getCellStringValue(cell: Cell?): String? {
        if (cell == null) return null
        return when (cell.cellType) {
            org.apache.poi.ss.usermodel.CellType.STRING -> cell.stringCellValue
            org.apache.poi.ss.usermodel.CellType.NUMERIC -> {
                val num = cell.numericCellValue
                if (num == num.toLong().toDouble()) num.toLong().toString() else num.toString()
            }
            org.apache.poi.ss.usermodel.CellType.BOOLEAN -> cell.booleanCellValue.toString()
            org.apache.poi.ss.usermodel.CellType.BLANK,
            org.apache.poi.ss.usermodel.CellType._NONE -> null
            else -> cell.toString()
        }
    }

    private fun getCellNumericValue(cell: Cell?): Double {
        if (cell == null) return 0.0
        return when (cell.cellType) {
            org.apache.poi.ss.usermodel.CellType.NUMERIC -> cell.numericCellValue
            org.apache.poi.ss.usermodel.CellType.STRING -> cell.stringCellValue.replace(',', '.').toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }
}

private data class RawRow(
    var article: String,
    val barcode: String,
    val capacity: Double,
    val type: UnitType,
    val description: String,
    var address: String
)
