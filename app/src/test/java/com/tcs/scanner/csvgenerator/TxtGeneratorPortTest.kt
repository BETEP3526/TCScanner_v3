package com.tcs.scanner.csvgenerator

import com.tcs.scanner.data.models.TxtSettings
import com.tcs.scanner.data.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TxtGeneratorPortTest {

    @Test
    fun splitColumns_dropsEmptyTabTokens() {
        val line = "1\t16396\tМагнит неодимовый (10 шт / уп.)\t\t\t\t\t\t\t\t\t5.00\t50.00\tшт\t\t\t117,37\t586,85"
        val tokens = TxtParser.splitColumns(line)
        assertEquals(
            listOf("1", "16396", "Магнит неодимовый (10 шт / уп.)", "5.00", "50.00", "шт", "117,37", "586,85"),
            tokens
        )
    }

    @Test
    fun extractItem_order1_magnetAndFractionalBoxes() {
        val settings = TxtSettings()
        val magnet = TxtParser.extractItemFromTokens(
            TxtParser.splitColumns(
                "1\t16396\tМагнит неодимовый (10 шт / уп.)\t\t\t\t\t\t\t\t\t5.00\t50.00\tшт\t\t\t117,37\t586,85"
            ),
            settings
        )!!
        assertEquals("16396", magnet.article)
        assertEquals(5.0, magnet.boxes, 0.0)
        assertEquals(50.0, magnet.quantity, 0.0)
        assertEquals("шт", magnet.unit)

        val marker = TxtParser.extractItemFromTokens(
            TxtParser.splitColumns(
                "2\t15832\tМаркер разметочный. Чёрный. Перманентный (20 шт / уп.)\t\t\t\t\t\t1.70\t34.00\tшт\t\t\t443,00\t753,10\t"
            ),
            settings
        )!!
        assertEquals("15832", marker.article)
        assertEquals(1.70, marker.boxes, 1e-9)
        assertEquals(34.0, marker.quantity, 0.0)
    }

    @Test
    fun extractOrderNumber_cutsBeforeOt() {
        assertEquals(
            "85351",
            TxtParser.extractOrderNumber("Заказ покупателя №85351 от 31 февраля 2026 г.")
        )
        assertEquals(
            "Е-57-19\\2",
            TxtParser.extractOrderNumber("Заказ покупателя №Е-57-19\\2 от 31 февраля 2026 г.")
        )
        assertEquals(
            "А-53-19\\2",
            TxtParser.extractOrderNumber("Заказ покупателя №А-53-19\\2 от 31 февраля 2026 г.")
        )
    }

    @Test
    fun sanitizeFilename_keepsCyrillic_replacesForbidden() {
        assertEquals(
            "Е-57-19_2_ООО _Ошибки 1,3,4_",
            TxtParser.sanitizeFilename("Е-57-19\\2_ООО \"Ошибки 1,3,4\"")
        )
        assertEquals(
            "85351_Иванов Иван Иванович",
            TxtParser.buildFileName("85351", "Иванов Иван Иванович")
        )
        assertEquals("заказ", TxtParser.sanitizeFilename(""))
        assertEquals("заказ", TxtParser.sanitizeFilename(null))
    }

    @Test
    fun parseTxtSettings_oldJsonWithoutArticlePos_usesDefaults() {
        val old = """{"codeColumnIndex":1,"nameColumnIndex":2,"delimiter":"\t"}"""
        val settings = SettingsRepository.parseTxtSettingsJson(old)
        assertEquals(TxtSettings(), settings)
    }

    @Test
    fun parseTxtSettings_newJsonKeepsExplicitZerosAndPositions() {
        val json = """{"articlePos":1,"descriptionPos":2,"numbersStartPos":3,"boxesNumIndex":0,"quantityNumIndex":1,"units":["шт","кг"],"dataEndMarker":"ИТОГО"}"""
        val settings = SettingsRepository.parseTxtSettingsJson(json)
        assertEquals(1, settings.articlePos)
        assertEquals(0, settings.boxesNumIndex)
        assertEquals(1, settings.quantityNumIndex)
        assertEquals(listOf("шт", "кг"), settings.units)
    }

    @Test
    fun parseTxtSettings_nullOrBroken_defaults() {
        assertEquals(TxtSettings(), SettingsRepository.parseTxtSettingsJson(null))
        assertEquals(TxtSettings(), SettingsRepository.parseTxtSettingsJson("{"))
        assertEquals(TxtSettings(), SettingsRepository.parseTxtSettingsJson("[]"))
    }

    @Test
    fun parseOrder1_metadataAndItemCount() {
        val info = parseResource("orders/order_1.txt")
        assertEquals("85351", info.orderNumber)
        assertEquals("Иванов Иван Иванович", info.customerName)
        assertEquals(7, info.items.size)
        assertEquals("85351_Иванов Иван Иванович", info.fileName)
        assertEquals("16396", info.items[0].article)
        assertEquals(5.0, info.items[0].boxes, 0.0)
        assertEquals("15832", info.items[1].article)
        assertEquals(1.70, info.items[1].boxes, 1e-9)
        assertEquals("№123/45-В", info.items[6].article)
        assertEquals(1.70, info.items[6].boxes, 1e-9)
    }

    @Test
    fun generate_matchesGoldenCsv_allSampleOrders() {
        val cases = listOf(
            "order_1" to "85351_Иванов Иван Иванович",
            "order_2" to "1245_Пётров Андрей Петрович",
            "order_3" to "А-53-19_2_Сидоров Пётр Семёнович",
            "order_4" to "Е-57-19_2_ООО _Ошибки 1,3,4_",
            "order_5" to "85352_Иванов Иван Иванович"
        )
        val base = BaseCatalog.fromArticleMap(sampleBase())
        for ((name, expectedFile) in cases) {
            val info = parseResource("orders/$name.txt")
            assertEquals("$name filename", expectedFile, info.fileName)
            val result = CsvGenerator.generate(info, base)
            val expected = readExpectedCsv("expected/$name.csv")
            val actual = csvBody(result.csvRows)
            assertEquals("$name csv", expected, actual)
            if (name == "order_4") {
                assertEquals(listOf("26396 (нет в базе)"), result.notFound)
            } else {
                assertTrue("$name notFound", result.notFound.isEmpty())
            }
            assertTrue("$name warnings", result.warnings.isEmpty())
        }
    }

    @Test
    fun headerAndTotals_areNotParsedAsItems() {
        val info = parseResource("orders/order_1.txt")
        assertNull(info.items.find { it.article.equals("Код", ignoreCase = true) })
        assertNull(info.items.find { it.article == "№" })
        assertTrue(info.items.none { "ИТОГО" in it.article })
    }

    private fun parseResource(path: String): TxtOrderInfo {
        val stream = javaClass.classLoader!!.getResourceAsStream(path)
            ?: error("resource not found: $path")
        return TxtParser(TxtSettings()).parse(stream)
    }

    private fun readExpectedCsv(path: String): String {
        val raw = javaClass.classLoader!!.getResourceAsStream(path)!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .trimEnd()
        return raw
    }

    private fun csvBody(rows: List<List<String>>): String {
        val header = "ШК;Артикул;Количество;Описание"
        val body = rows.joinToString("\n") { it.joinToString(";") }
        return "$header\n$body"
    }

    private fun sampleBase(): Map<String, Map<String, ExcelBaseItem>> {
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
