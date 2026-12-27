package com.tcs.scanner.csvgenerator

/**
 * Элемент Excel-базы данных товаров.
 */
data class ExcelBaseItem(
    val barcode: String,
    val capacity: Double,  // штук в коробке
    val type: UnitType,
    val description: String,
    val address: String = ""
)

data class BaseProduct(
    val article: String,
    val description: String,
    val address: String,
    val barcodes: Map<String, ExcelBaseItem>
)

data class BaseStats(
    val total: Int,
    val articleFilled: Int,
    val articleEmpty: Int,
    val addressFilled: Int,
    val addressEmpty: Int,
    val products: Int
)

data class BaseCatalog(
    val products: List<BaseProduct>,
    val byArticle: Map<String, BaseProduct>,
    val byDescription: Map<String, List<BaseProduct>>,
    val articleMode: String,
    val detectedArticleMode: String,
    val addressEnabled: Boolean,
    val stats: BaseStats
) {
    fun summaryText(): String {
        val art = com.tcs.scanner.data.models.RuleSettings.ARTICLE_MODE_LABELS[articleMode] ?: articleMode
        val addr = if (addressEnabled) "адреса есть" else "адресов нет"
        return "${stats.products} тов. | $art | $addr | арт. ${stats.articleFilled}/${stats.total}"
    }

    companion object {
        fun fromArticleMap(base: Map<String, Map<String, ExcelBaseItem>>): BaseCatalog {
            val products = base.map { (article, barcodes) ->
                val desc = barcodes.values.firstOrNull { it.description.isNotBlank() }?.description.orEmpty()
                val addr = barcodes.values.firstOrNull { it.address.isNotBlank() }?.address.orEmpty()
                BaseProduct(article, desc, addr, barcodes)
            }
            val byDesc = mutableMapOf<String, MutableList<BaseProduct>>()
            for (p in products) {
                val key = SortRules.normalizeDescriptionForMatch(p.description)
                if (key.isNotEmpty()) byDesc.getOrPut(key) { mutableListOf() }.add(p)
            }
            return BaseCatalog(
                products = products,
                byArticle = products.filter { it.article.isNotBlank() }.associateBy { it.article },
                byDescription = byDesc,
                articleMode = "all",
                detectedArticleMode = "all",
                addressEnabled = products.any { it.address.isNotBlank() },
                stats = BaseStats(
                    total = products.sumOf { it.barcodes.size },
                    articleFilled = products.sumOf { it.barcodes.size },
                    articleEmpty = 0,
                    addressFilled = 0,
                    addressEmpty = 0,
                    products = products.size
                )
            )
        }
    }
}
