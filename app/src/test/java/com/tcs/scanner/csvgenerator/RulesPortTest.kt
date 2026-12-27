package com.tcs.scanner.csvgenerator

import com.tcs.scanner.data.models.CsvSettings
import com.tcs.scanner.data.models.RuleSettings
import com.tcs.scanner.data.repository.parseTaskItems
import com.tcs.scanner.data.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesPortTest {

    @Test
    fun missingArticle_emptyZerosAndTokens() {
        assertTrue(SortRules.isMissingArticle(""))
        assertTrue(SortRules.isMissingArticle("000"))
        assertTrue(SortRules.isMissingArticle("нет"))
        assertTrue(SortRules.isMissingArticle("-"))
        assertFalse(SortRules.isMissingArticle("16396"))
    }

    @Test
    fun descriptionMatch_stripsTrailingNonAlnum() {
        assertEquals(
            SortRules.normalizeDescriptionForMatch("Фиксатор резьбы (3 шт / уп)"),
            SortRules.normalizeDescriptionForMatch("Фиксатор резьбы (3 шт / уп).")
        )
    }

    @Test
    fun articleSort_lettersFirstThenDigits() {
        val arts = listOf("16396", "89863А", "15832", "Д8631", "№123/45-В", "8223")
        val ordered = arts.sortedWith { a, b ->
            SortRules.articleSortKey(a).compareTo(SortRules.articleSortKey(b))
        }
        assertTrue(ordered.take(3).containsAll(listOf("89863А", "Д8631", "№123/45-В")))
        assertEquals(listOf("8223", "15832", "16396"), ordered.takeLast(3))
    }

    @Test
    fun addressSort_leftToRightBottomToTop_emptyLast() {
        val addrs = listOf("4-7-3", "А-12-1-6", "04-2-15-3", "4-7-1", "")
        val ordered = addrs.sortedWith { a, b ->
            SortRules.addressSortKey(a, "-").compareTo(SortRules.addressSortKey(b, "-"))
        }
        assertEquals("", ordered.last())
        assertTrue(ordered.indexOf("4-7-1") < ordered.indexOf("4-7-3"))
    }

    @Test
    fun nameSort_hyphenKeptUnlessEnabled() {
        assertEquals(
            SortRules.nameSortKey("  нож-бабочка   синий "),
            SortRules.nameSortKey("Нож-бабочка синий")
        )
        assertTrue(
            SortRules.nameSortKey("нож-бабочка").full != SortRules.nameSortKey("нож бабочка").full
        )
        assertEquals("нож бабочка", SortRules.nameSortKey("нож-бабочка", true).primary)
    }

    @Test
    fun lookup_unknownArticleDoesNotFallBackToDescription() {
        val catalog = BaseCatalog.fromArticleMap(sampleBase())
        val miss = CsvGenerator.lookupProduct(catalog, "26396", "Магнит неодимовый (10 шт / уп.)")
        assertNull(miss.product)
        assertEquals("26396 (нет в базе)", miss.error)
    }

    @Test
    fun lookup_missingArticleUsesDescription() {
        val catalog = BaseCatalog.fromArticleMap(sampleBase()).copy(articleMode = RuleSettings.ARTICLE_NONE)
        val found = CsvGenerator.lookupProduct(catalog, "", "Фиксатор резьбы (3 шт / уп).")
        assertEquals("№123/45-В", found.product?.article)
    }

    @Test
    fun parseTaskItems_readsAddressOrLeavesItEmpty() {
        val csv = """
            Адрес;ШК;Артикул;Количество;Описание
            1-1-2;111;A1;2;Перчатки
            ;222;B2;1;Каска
            2-3-1;333;C3;4;Очки
        """.trimIndent()
        val items = parseTaskItems(csv.lines(), CsvSettings())
        assertEquals(3, items.size)
        assertEquals("1-1-2", items[0].address)
        assertEquals("", items[1].address)
        assertEquals("2-3-1", items[2].address)
        assertEquals("Каска", items[1].description)
    }

    @Test
    fun parseTaskItems_readsAddressByConfiguredIndexWhenHeaderDiffers() {
        val csv = """
            Место;Код;Арт;Кол;Текст
            5-1-4;111;A1;2;Перчатки
            ;222;B2;1;Каска
        """.trimIndent()
        val settings = CsvSettings(
            barcodeColumnName = "ШК",
            articleColumnName = "Артикул",
            quantityColumnName = "Количество",
            descriptionColumnName = "Описание",
            addressColumnName = "Адрес",
            csvOrderAddressColumnIndex = 1,
            csvOrderBarcodeColumnIndex = 2,
            csvOrderArticleColumnIndex = 3,
            csvOrderQuantityColumnIndex = 4,
            csvOrderDescriptionColumnIndex = 5
        )
        val items = parseTaskItems(csv.lines(), settings)
        assertEquals(2, items.size)
        assertEquals("5-1-4", items[0].address)
        assertEquals("111", items[0].barcode)
        assertEquals("", items[1].address)
    }

    @Test
    fun parseTaskItems_withoutAddressColumn_keepsEmptyField() {
        val csv = """
            ШК;Артикул;Количество;Описание
            111;A1;2;Перчатки
        """.trimIndent()
        val items = parseTaskItems(csv.lines(), CsvSettings())
        assertEquals("", items.single().address)
    }

    @Test
    fun csvAddress_comesOnlyFromItsOwnBarcodeRow() {
        fun row(barcode: String, cap: Double, type: UnitType, desc: String, address: String) =
            ExcelBaseItem(barcode, cap, type, desc, address)
        val base = linkedMapOf(
            "16396" to linkedMapOf(
                "BOX" to row("BOX", 10.0, UnitType.BOX, "Магнит", "5-1-4"),
                "PCS" to row("PCS", 0.0, UnitType.PIECE, "Магнит", "")
            ),
            "15832" to linkedMapOf(
                "BOX2" to row("BOX2", 20.0, UnitType.BOX, "Маркер", ""),
                "PCS2" to row("PCS2", 0.0, UnitType.PIECE, "Маркер", "5-1-7")
            )
        )
        val order = TxtOrderInfo(
            orderNumber = "1",
            customerName = "Тест",
            items = listOf(
                TxtOrderItem("16396", "Магнит", 1.5, 15.0, "шт"),
                TxtOrderItem("15832", "Маркер", 1.5, 30.0, "шт")
            ),
            fileName = "t"
        )
        val result = CsvGenerator.generate(
            order,
            BaseCatalog.fromArticleMap(base),
            RuleSettings(sortMode = RuleSettings.SORT_NONE)
        )
        val byBarcode = result.csvRows.associate { it[1] to it[0] }
        assertEquals("5-1-4", byBarcode["BOX"])
        assertEquals("", byBarcode["PCS"])
        assertEquals("", byBarcode["BOX2"])
        assertEquals("5-1-7", byBarcode["PCS2"])
    }

    @Test
    fun sortNone_keepsOrderFileSequence() {
        val info = parseResource("orders/order_1.txt")
        val catalog = BaseCatalog.fromArticleMap(fullSampleBase())
        val sorted = CsvGenerator.generate(info, catalog, RuleSettings(sortMode = RuleSettings.SORT_ARTICLE))
        val unsorted = CsvGenerator.generate(info, catalog, RuleSettings(sortMode = RuleSettings.SORT_NONE))
        val unsortedArticles = unsorted.csvRows.map { it[1] }
        val orderArticles = info.items.map { it.article }.filter { it != "26396" }
        assertEquals(orderArticles, unsortedArticles.distinct())
        assertTrue(sorted.csvRows.map { it[1] } != unsortedArticles)
    }

    @Test
    fun generate_order4_keepsLostArticle() {
        val info = parseResource("orders/order_4.txt")
        val result = CsvGenerator.generate(info, BaseCatalog.fromArticleMap(fullSampleBase()))
        assertEquals(listOf("26396 (нет в базе)"), result.notFound)
    }

    @Test
    fun parseRuleSettings_defaultsAndRoundtrip() {
        assertEquals(RuleSettings(), SettingsRepository.parseRuleSettingsJson(null))
        val parsed = SettingsRepository.parseRuleSettingsJson(
            """{"articleMode":"partial","addressMode":"off","addressSeparator":".","sortMode":"name","hyphenSplitsWords":true}"""
        )
        assertEquals("partial", parsed.articleMode)
        assertEquals("off", parsed.addressMode)
        assertEquals(".", parsed.addressSeparator)
        assertEquals("name", parsed.sortMode)
        assertTrue(parsed.hyphenSplitsWords)
    }

    @Test
    fun parseExcelSettings_oldJsonGetsAddressDefaults() {
        val parsed = SettingsRepository.parseExcelSettingsJson(
            """{"articleColumnName":"Артикул","barcodeColumnName":"Штрихкод"}"""
        )
        assertEquals("Адрес", parsed.addressColumnName)
        assertEquals(0, parsed.addressColumnIndex)
    }

    private fun parseResource(path: String): TxtOrderInfo {
        val stream = javaClass.classLoader!!.getResourceAsStream(path)
            ?: error("resource not found: $path")
        return TxtParser(com.tcs.scanner.data.models.TxtSettings()).parse(stream)
    }

    private fun sampleBase(): Map<String, Map<String, ExcelBaseItem>> {
        fun row(barcode: String, cap: Double, type: UnitType, desc: String) =
            ExcelBaseItem(barcode, cap, type, desc)
        return linkedMapOf(
            "16396" to linkedMapOf(
                "4620021687435" to row("4620021687435", 10.0, UnitType.BOX, "Магнит неодимовый (10 шт / уп.)"),
                "4620021687483" to row("4620021687483", 0.0, UnitType.PIECE, "Магнит неодимовый (10 шт / уп.)")
            ),
            "№123/45-В" to linkedMapOf(
                "4620064216873" to row("4620064216873", 3.0, UnitType.BOX, "Фиксатор резьбы (3 шт / уп)"),
                "4620064216921" to row("4620064216921", 0.0, UnitType.PIECE, "Фиксатор резьбы (3 шт / уп)")
            )
        )
    }

    private fun fullSampleBase(): Map<String, Map<String, ExcelBaseItem>> {
        fun row(barcode: String, cap: Double, type: UnitType, desc: String) =
            ExcelBaseItem(barcode, cap, type, desc)
        return linkedMapOf(
            "16396" to linkedMapOf(
                "4620021687435" to row("4620021687435", 10.0, UnitType.BOX, "Магнит неодимовый (10 шт / уп.)"),
                "4620021687483" to row("4620021687483", 0.0, UnitType.PIECE, "Магнит неодимовый (10 шт / уп.)")
            ),
            "15832" to linkedMapOf(
                "4620064643132" to row("4620064643132", 20.0, UnitType.BOX, "Маркер разметочный. Чёрный. Перманентный (20 шт / уп.)"),
                "4620064643853" to row("4620064643853", 0.0, UnitType.PIECE, "Маркер разметочный. Чёрный. Перманентный (20 шт / уп.)")
            ),
            "81265" to linkedMapOf(
                "4620045464622" to row("4620045464622", 1.0, UnitType.BOX, "Ботинки специальные. 44-45 рр. Диэлектрические. Чёрный / Серый. Из шкуры дракона или её заменителя."),
                "4620045464624" to row("4620045464624", 0.0, UnitType.PIECE, "Ботинки специальные. 44-45 рр. Диэлектрические. Чёрный / Серый. Из шкуры дракона или её заменителя.")
            ),
            "8223" to linkedMapOf(
                "4620051345253" to row("4620051345253", 5.0, UnitType.BOX, "Изолента синяя. Почти волшебная. (5 шт / уп.)."),
                "4620051345254" to row("4620051345254", 0.0, UnitType.PIECE, "Изолента синяя. Почти волшебная. (5 шт / уп.).")
            ),
            "89863А" to linkedMapOf(
                "4620054631553" to row("4620054631553", 8.0, UnitType.BOX, "Зажимы для проводов (диаметр 14)(8 шт / уп.)"),
                "4620054631531" to row("4620054631531", 0.0, UnitType.PIECE, "Зажимы для проводов (диаметр 14)(8 шт / уп.)")
            ),
            "Д8631" to linkedMapOf(
                "4620038735432" to row("4620038735432", 1.0, UnitType.BOX, "Наконечник паяльника (1 шт / уп)."),
                "4620038735416" to row("4620038735416", 0.0, UnitType.PIECE, "Наконечник паяльника (1 шт / уп).")
            ),
            "№123/45-В" to linkedMapOf(
                "4620064216873" to row("4620064216873", 3.0, UnitType.BOX, "Фиксатор резьбы (3 шт / уп)"),
                "4620064216921" to row("4620064216921", 0.0, UnitType.PIECE, "Фиксатор резьбы (3 шт / уп)")
            )
        )
    }
}
