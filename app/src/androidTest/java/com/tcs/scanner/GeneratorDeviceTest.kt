package com.tcs.scanner

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tcs.scanner.csvgenerator.BaseLoader
import com.tcs.scanner.csvgenerator.CsvGenerator
import com.tcs.scanner.csvgenerator.TxtParser
import com.tcs.scanner.data.models.ExcelSettings
import com.tcs.scanner.data.models.RuleSettings
import com.tcs.scanner.data.models.TxtSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeneratorDeviceTest {

    private val assets = InstrumentationRegistry.getInstrumentation().context.assets

    @Test
    fun matrixAgainstEtalon() {
        val etalon = readCsv(assets.open("etalon.csv").bufferedReader().readText())
        val report = mutableListOf<String>()

        fun check(code: String, ok: Boolean, detail: String) {
            report.add("${if (ok) "PASS" else "FAIL"} $code: $detail")
            assertTrue("$code: $detail", ok)
        }

        val order1 = parseOrder("orders/Заказ_1.txt")
        val base = load("bases/base_full.xlsx")
        val etalonOut = generate(order1, base)
        check("B1", etalonOut.rows == etalon && etalonOut.lost.isEmpty(), "эталон ${etalonOut.rows.size - 1}")

        val switched = generate(order1, load("bases/base_full_adress_columns_switch.xlsx"))
        check("B2", switched.rows == etalon && switched.lost.isEmpty(), "перестановка колонок базы")

        val namesFailed = runCatching { load("bases/base_full_adress_columns_names_changed.xlsx") }
        check("B3", namesFailed.isFailure, namesFailed.exceptionOrNull()?.message ?: "база открылась")

        val renamed = load(
            "bases/base_full_adress_columns_names_changed.xlsx",
            ExcelSettings(articleColumnName = "Арт.", typeColumnName = "Упаковка")
        )
        check("B4", generate(order1, renamed).rows == etalon, "имена колонок заданы")

        val numbers = load("bases/base_full_adress_all_numbers.xlsx")
        val numbersOut = generate(order1, numbers)
        val numbersBody = numbersOut.rows.drop(1).map { it.drop(1) }
        val numbersAddr = numbersOut.rows.drop(1).associate { it[1] to it[0] }
        check(
            "B5",
            numbersOut.header.first() == "Адрес" &&
                numbersBody == etalon.drop(1) &&
                numbersAddr["4620064216873"] == "5-1-16" &&
                numbersAddr["4620064216921"] == "",
            "адреса числовые, тело как эталон"
        )

        val letters = generate(order1, load("bases/base_full_adress_all__numbers_chars.xlsx"))
        check(
            "B6",
            letters.header.first() == "Адрес" &&
                letters.rows.drop(1).all { it[0].isNotBlank() } &&
                letters.rows.drop(1).map { it.drop(1) } == etalon.drop(1),
            "адреса с буквами"
        )

        val partial = generate(order1, load("bases/base_full_adress_not_all.xlsx"))
        val partialAddr = partial.rows.drop(1).associate { it[1] to it[0] }
        check(
            "B7",
            partialAddr["4620021687435"] == "5-1-4" &&
                partialAddr["4620064643853"] == "5-1-7" &&
                partialAddr["4620064216921"] == "" &&
                partialAddr["4620051345253"] == "",
            "адрес только своей строки"
        )

        val addrOnMissing = runCatching {
            load("bases/base_full.xlsx", rules = RuleSettings(addressMode = RuleSettings.ADDRESS_ON))
        }
        check("B8", addrOnMissing.isFailure, addrOnMissing.exceptionOrNull()?.message ?: "ошибки нет")

        val addrOff = load(
            "bases/base_full_adress_all_numbers.xlsx",
            rules = RuleSettings(addressMode = RuleSettings.ADDRESS_OFF)
        )
        check("B9", generate(order1, addrOff).rows == etalon, "адреса выключены")

        check("B10a", generate(order1, load("bases/base_full_4655.xlsx")).rows == etalon, "база 4655")
        check("B10b", generate(order1, load("bases/base_full_25655.xlsx")).rows == etalon, "база 25655")

        val switchedOrder = parseOrder("orders/Заказ_1_columns_switch.txt")
        check("O2", switchedOrder.items.isEmpty(), "переставленный заказ без правки индексов не читается")

        val fixedOrder = parseOrder(
            "orders/Заказ_1_columns_switch.txt",
            TxtSettings(boxesNumIndex = 1, quantityNumIndex = 0)
        )
        check("O3", fixedOrder.items.isEmpty(), "одной перестановки индексов мало: единица стоит между числами")

        val order4 = generate(parseOrder("orders/Заказ_4.txt"), base)
        check("O4", order4.lost == listOf("26396 (нет в базе)"), "lost=${order4.lost}")

        val noneSort = generate(order1, base, RuleSettings(sortMode = RuleSettings.SORT_NONE))
        val noneArts = noneSort.rows.drop(1).map { it[1] }.distinct()
        check("R1", noneArts == listOf("16396", "15832", "81265", "8223", "89863А", "Д8631", "№123/45-В"), "$noneArts")

        val nameSort = generate(order1, base, RuleSettings(sortMode = RuleSettings.SORT_NAME))
        check("R2", nameSort.rows != etalon && nameSort.rows.drop(1).map { it[3] }.first().startsWith("Ботинки"), "сортировка по названию")

        val addrFallback = generate(order1, base, RuleSettings(sortMode = RuleSettings.SORT_ADDRESS))
        check("R3", addrFallback.rows == etalon, "без адресов запасной ключ артикул")

        val addrSort = generate(
            order1,
            numbers,
            RuleSettings(sortMode = RuleSettings.SORT_ADDRESS)
        )
        val addrList = addrSort.rows.drop(1).map { it[0] }
        check("R4", addrList.first() == "1-1-6" && addrList.last() == "" && addrList.filter { it.isNotEmpty() }.let { filled ->
            filled == filled.sortedWith { a, b ->
                com.tcs.scanner.csvgenerator.SortRules.addressSortKey(a, "-")
                    .compareTo(com.tcs.scanner.csvgenerator.SortRules.addressSortKey(b, "-"))
            }
        }, "$addrList")

        val letterSort = generate(
            order1,
            load("bases/base_full_adress_all__numbers_chars.xlsx"),
            RuleSettings(sortMode = RuleSettings.SORT_ADDRESS)
        )
        val letterAddrs = letterSort.rows.drop(1).map { it[0] }
        check(
            "R5",
            letterAddrs.first().startsWith("A-") &&
                letterAddrs.indexOf("A-10-5-9") < letterAddrs.indexOf("A-10-5-10"),
            "$letterAddrs"
        )

        val noArt = generate(
            order1,
            load("bases/base_full.xlsx", rules = RuleSettings(articleMode = RuleSettings.ARTICLE_NONE, sortMode = RuleSettings.SORT_NONE)),
            RuleSettings(articleMode = RuleSettings.ARTICLE_NONE, sortMode = RuleSettings.SORT_NONE)
        )
        check("R6", noArt.lost.isEmpty() && noArt.rows.size == etalon.size, "поиск по описанию, строк ${noArt.rows.size - 1}, артикулы=${noArt.rows.drop(1).map { it[1] }.distinct()}")

        val allArt = generate(
            order1,
            load("bases/base_full.xlsx", rules = RuleSettings(articleMode = RuleSettings.ARTICLE_ALL)),
            RuleSettings(articleMode = RuleSettings.ARTICLE_ALL)
        )
        check("R7", allArt.rows == etalon, "режим у всех есть артикулы")

        val hyphen = generate(
            order1,
            base,
            RuleSettings(sortMode = RuleSettings.SORT_NAME, hyphenSplitsWords = true)
        )
        check("R8", hyphen.rows == nameSort.rows, "дефис на заказе 1 порядок не меняет")

        check("C5", partial.header == listOf("Адрес", "ШК", "Артикул", "Количество", "Описание"), "${partial.header}")

        val mixed = generate(
            order1,
            load("bases/base_full_adress_not_all.xlsx"),
            RuleSettings(sortMode = RuleSettings.SORT_ADDRESS)
        )
        val mixedAddr = mixed.rows.drop(1).map { it[0] }
        val mixedFilled = mixedAddr.filter { it.isNotEmpty() }
        check(
            "M1",
            mixed.header.first() == "Адрес" &&
                mixedFilled == mixedFilled.sortedWith { a, b ->
                    com.tcs.scanner.csvgenerator.SortRules.addressSortKey(a, "-")
                        .compareTo(com.tcs.scanner.csvgenerator.SortRules.addressSortKey(b, "-"))
                } &&
                mixedAddr.takeLast(mixedAddr.count { it.isEmpty() }).all { it.isEmpty() },
            "$mixedAddr"
        )

        val mixed2 = generate(
            order1,
            load("bases/base_full_adress_columns_switch.xlsx"),
            RuleSettings(sortMode = RuleSettings.SORT_NONE)
        )
        check("M2", mixed2.rows.drop(1).map { it[1] }.distinct().first() == "16396", "без сортировки на переставленной базе")

        val mixed3 = generate(order1, renamed)
        check("M3", mixed3.rows == etalon, "Android пишет фиксированный CSV, имена базы заданы")

        assertFalse(report.any { it.startsWith("FAIL") })
    }

    private fun load(
        path: String,
        excel: ExcelSettings = ExcelSettings(),
        rules: RuleSettings = RuleSettings()
    ) = assets.open(path).use { BaseLoader().loadBase(it, excel, rules) }

    private fun parseOrder(path: String, settings: TxtSettings = TxtSettings()) =
        assets.open(path).use { TxtParser(settings).parse(it) }

    private fun generate(
        order: com.tcs.scanner.csvgenerator.TxtOrderInfo,
        catalog: com.tcs.scanner.csvgenerator.BaseCatalog,
        rules: RuleSettings = RuleSettings()
    ): Out {
        val result = CsvGenerator.generate(order, catalog, rules)
        val rows = listOf(result.csvHeader) + result.csvRows
        return Out(result.csvHeader, rows, result.notFound)
    }

    private fun readCsv(text: String): List<List<String>> =
        text.replace("\uFEFF", "").lines().filter { it.isNotBlank() }.map { it.split(";") }

    private data class Out(
        val header: List<String>,
        val rows: List<List<String>>,
        val lost: List<String>
    )
}
