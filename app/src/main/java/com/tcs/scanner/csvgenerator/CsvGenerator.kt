package com.tcs.scanner.csvgenerator

import android.util.Log
import com.tcs.scanner.data.models.RuleSettings
import kotlin.math.round

/**
 * Основной генератор CSV из TXT-заказов и Excel-базы.
 * Семантика process_order из generator_v3.4_vscode_gui_v4.py.
 */
object CsvGenerator {

    private val tag = "CsvGenerator"

    fun generate(
        orderInfo: TxtOrderInfo,
        catalog: BaseCatalog,
        rules: RuleSettings = RuleSettings()
    ): CsvGenerationResult {
        val groups = mutableListOf<List<GeneratedRow>>()
        val notFound = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val normalized = rules.normalized()

        Log.d(tag, "Обработка ${orderInfo.items.size} позиций...")

        for (item in orderInfo.items) {
            val lookup = lookupProduct(catalog, item.article, item.descriptionFromTxt)
            if (lookup.product == null) {
                notFound.add(lookup.error ?: "${item.article} (нет в базе)")
                Log.w(tag, "Товар не найден: ${lookup.error}")
                continue
            }

            val product = lookup.product
            val outArt = product.article.ifBlank {
                if (SortRules.isMissingArticle(item.article)) "" else SortRules.cellStr(item.article)
            }
            val label = outArt.ifBlank { product.description.ifBlank { "товар" } }
            val barcodes = product.barcodes

            var shkBox: String? = null
            var shkPiece: String? = null
            var shkKg: String? = null
            var boxValue = 0.0
            for ((shk, info) in barcodes) {
                when (info.type) {
                    UnitType.BOX -> {
                        shkBox = shk
                        boxValue = info.capacity
                    }
                    UnitType.PIECE -> shkPiece = shk
                    UnitType.KG -> shkKg = shk
                }
            }
            var description = item.descriptionFromTxt
            if (product.description.isNotBlank()) {
                description = product.description
            }

            val group = mutableListOf<GeneratedRow>()
            fun addRow(shk: String, qty: String) {
                val address = if (catalog.addressEnabled) {
                    barcodes[shk]?.address.orEmpty()
                } else {
                    ""
                }
                group.add(GeneratedRow(shk, outArt, qty, description, address))
            }

            if (shkKg != null && item.unit == "кг") {
                addRow(shkKg, pythonStr(item.quantity))
                groups.add(group)
                continue
            }

            if (shkBox != null && item.boxes > 0) {
                val fullBoxes = item.boxes.toInt()
                if (fullBoxes > 0) {
                    addRow(shkBox, fullBoxes.toString())
                }
                if (boxValue > 0) {
                    val fraction = item.boxes - fullBoxes
                    if (fraction > 0) {
                        val remainder = round(fraction * boxValue).toInt()
                        if (remainder > 0 && !shkPiece.isNullOrBlank()) {
                            addRow(shkPiece, remainder.toString())
                        } else if (remainder > 0) {
                            warnings.add("$label: остаток $remainder шт, нет ШК для штук")
                        }
                    }
                }
                if (group.isNotEmpty()) groups.add(group)
                continue
            }

            if (shkPiece != null && item.quantity > 0 && shkPiece.isNotBlank()) {
                addRow(shkPiece, item.quantity.toInt().toString())
                groups.add(group)
                continue
            }

            notFound.add("$label (нет подходящего ШК для типа '${item.unit}')")
        }

        val sorted = SortRules.sortGroups(groups, normalized, catalog.addressEnabled, catalog.articleMode)
        val includeAddress = catalog.addressEnabled
        val csvRows = sorted.map { it.toCsvValues(includeAddress) }
        val header = if (includeAddress) {
            listOf("Адрес", "ШК", "Артикул", "Количество", "Описание")
        } else {
            listOf("ШК", "Артикул", "Количество", "Описание")
        }

        Log.d(tag, "Сгенерировано позиций: ${csvRows.size}")
        return CsvGenerationResult(csvRows, notFound, warnings, header)
    }

    fun lookupProduct(
        catalog: BaseCatalog,
        article: String,
        description: String
    ): LookupResult {
        val useArticle = catalog.articleMode != RuleSettings.ARTICLE_NONE &&
            !SortRules.isMissingArticle(article)
        if (useArticle) {
            val product = catalog.byArticle[SortRules.cellStr(article)]
            return if (product == null) {
                LookupResult(null, "$article (нет в базе)")
            } else {
                LookupResult(product, null)
            }
        }

        val descKey = SortRules.normalizeDescriptionForMatch(description)
        if (descKey.isEmpty()) {
            val label = SortRules.cellStr(article).ifBlank { "без артикула" }
            return LookupResult(null, "$label (нет артикула и нет описания)")
        }
        val matches = catalog.byDescription[descKey].orEmpty()
        if (matches.isEmpty()) {
            return LookupResult(null, "${SortRules.cellStr(description)} (нет в базе по описанию)")
        }
        if (matches.size > 1) {
            return LookupResult(null, "${SortRules.cellStr(description)} (несколько товаров с одинаковым описанием)")
        }
        return LookupResult(matches[0], null)
    }

    /** Python 3 str(float): 50.0 → "50.0" */
    internal fun pythonStr(value: Double): String = value.toString()
}

data class LookupResult(
    val product: BaseProduct?,
    val error: String?
)
