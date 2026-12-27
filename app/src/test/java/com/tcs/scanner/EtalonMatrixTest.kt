package com.tcs.scanner

import com.tcs.scanner.csvgenerator.BaseCatalog
import com.tcs.scanner.csvgenerator.BaseLoader
import com.tcs.scanner.csvgenerator.CsvGenerator
import com.tcs.scanner.csvgenerator.SortRules
import com.tcs.scanner.csvgenerator.TxtOrderInfo
import com.tcs.scanner.csvgenerator.TxtParser
import com.tcs.scanner.data.models.ExcelSettings
import com.tcs.scanner.data.models.RuleSettings
import com.tcs.scanner.data.models.TxtSettings
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EtalonMatrixTest {
    private val dist = File("C:\\Users\\bronn\\Documents\\TSD_Generator_V3_txt_files\\New_version_Grok\\dist")
    private val bases = File(dist, "data_base")
    private val orders = File(dist, "Заказы")

    @Test
    fun matrixMatchesPythonEtalon() {
        val etalon = readCsv(File(dist, "CSV-задания/27.12.2026/85351_Иванов Иван Иванович.csv").readText())
        val order1 = parseOrder("Заказ_1.txt")
        val base = load("base_full.xlsx")

        check("B1", generate(order1, base).let { it.rows == etalon && it.lost.isEmpty() })
        check("B2", generate(order1, load("base_full_adress_columns_switch.xlsx")).rows == etalon)
        check("B3", runCatching { load("base_full_adress_columns_names_changed.xlsx") }.isFailure)
        val renamed = load(
            "base_full_adress_columns_names_changed.xlsx",
            ExcelSettings(articleColumnName = "Арт.", typeColumnName = "Упаковка")
        )
        check("B4", generate(order1, renamed).rows == etalon)

        val numbers = load("base_full_adress_all_numbers.xlsx")
        val numbersOut = generate(order1, numbers)
        val numbersAddr = numbersOut.rows.drop(1).associate { it[1] to it[0] }
        check(
            "B5",
            numbersOut.header.first() == "Адрес" &&
                numbersOut.rows.drop(1).map { it.drop(1) } == etalon.drop(1) &&
                numbersAddr["4620064216873"] == "5-1-16" &&
                numbersAddr["4620064216921"] == ""
        )
        val letters = generate(order1, load("base_full_adress_all__numbers_chars.xlsx"))
        check(
            "B6",
            letters.header.first() == "Адрес" &&
                letters.rows.drop(1).all { it[0].isNotBlank() } &&
                letters.rows.drop(1).map { it.drop(1) } == etalon.drop(1)
        )
        val partial = generate(order1, load("base_full_adress_not_all.xlsx"))
        val partialAddr = partial.rows.drop(1).associate { it[1] to it[0] }
        check(
            "B7",
            partialAddr["4620021687435"] == "5-1-4" &&
                partialAddr["4620064643853"] == "5-1-7" &&
                partialAddr["4620064216921"] == "" &&
                partialAddr["4620051345253"] == ""
        )
        check(
            "B8",
            runCatching { load("base_full.xlsx", rules = RuleSettings(addressMode = RuleSettings.ADDRESS_ON)) }.isFailure
        )
        check(
            "B9",
            generate(
                order1,
                load("base_full_adress_all_numbers.xlsx", rules = RuleSettings(addressMode = RuleSettings.ADDRESS_OFF))
            ).rows == etalon
        )
        check("B10a", generate(order1, load("base_full_4655.xlsx")).rows == etalon)
        check("B10b", generate(order1, load("base_full_25655.xlsx")).rows == etalon)

        val switched = parseOrder("Заказ_1_columns_switch.txt")
        check("O2", switched.items.isEmpty())
        check(
            "O3",
            parseOrder("Заказ_1_columns_switch.txt", TxtSettings(boxesNumIndex = 1, quantityNumIndex = 0)).items.isEmpty()
        )
        check("O4", generate(parseOrder("Заказ_4.txt"), base).lost == listOf("26396 (нет в базе)"))

        val noneSort = generate(order1, base, RuleSettings(sortMode = RuleSettings.SORT_NONE))
        check(
            "R1",
            noneSort.rows.drop(1).map { it[1] }.distinct() ==
                listOf("16396", "15832", "81265", "8223", "89863А", "Д8631", "№123/45-В")
        )
        val nameSort = generate(order1, base, RuleSettings(sortMode = RuleSettings.SORT_NAME))
        check("R2", nameSort.rows != etalon && nameSort.rows.drop(1).first()[3].startsWith("Ботинки"))
        check("R3", generate(order1, base, RuleSettings(sortMode = RuleSettings.SORT_ADDRESS)).rows == etalon)
        val addrList = generate(order1, numbers, RuleSettings(sortMode = RuleSettings.SORT_ADDRESS)).rows.drop(1).map { it[0] }
        check("R4", addrList.first() == "1-1-6" && addrList.last() == "" && sortedAddresses(addrList))
        val letterAddrs = generate(
            order1,
            load("base_full_adress_all__numbers_chars.xlsx"),
            RuleSettings(sortMode = RuleSettings.SORT_ADDRESS)
        ).rows.drop(1).map { it[0] }
        check("R5", letterAddrs.first().startsWith("A-") && letterAddrs.indexOf("A-10-5-9") < letterAddrs.indexOf("A-10-5-10"))

        val noArt = generate(
            order1,
            load("base_full.xlsx", rules = RuleSettings(articleMode = RuleSettings.ARTICLE_NONE, sortMode = RuleSettings.SORT_NONE)),
            RuleSettings(articleMode = RuleSettings.ARTICLE_NONE, sortMode = RuleSettings.SORT_NONE)
        )
        check("R6", noArt.lost.isEmpty() && noArt.rows.size == etalon.size)
        check(
            "R7",
            generate(
                order1,
                load("base_full.xlsx", rules = RuleSettings(articleMode = RuleSettings.ARTICLE_ALL)),
                RuleSettings(articleMode = RuleSettings.ARTICLE_ALL)
            ).rows == etalon
        )
        check(
            "R8",
            generate(order1, base, RuleSettings(sortMode = RuleSettings.SORT_NAME, hyphenSplitsWords = true)).rows == nameSort.rows
        )
        check("C5", partial.header == listOf("Адрес", "ШК", "Артикул", "Количество", "Описание"))
        val mixedAddr = generate(order1, load("base_full_adress_not_all.xlsx"), RuleSettings(sortMode = RuleSettings.SORT_ADDRESS))
            .rows.drop(1).map { it[0] }
        check("M1", mixedAddr.first() == "1-1-6" && sortedAddresses(mixedAddr))
        check(
            "M2",
            generate(order1, load("base_full_adress_columns_switch.xlsx"), RuleSettings(sortMode = RuleSettings.SORT_NONE))
                .rows.drop(1).map { it[1] }.distinct().first() == "16396"
        )
        check("M3", generate(order1, renamed).rows == etalon)
    }

    private fun sortedAddresses(addrs: List<String>): Boolean {
        val filled = addrs.filter { it.isNotEmpty() }
        return filled == filled.sortedWith { a, b ->
            SortRules.addressSortKey(a, "-").compareTo(SortRules.addressSortKey(b, "-"))
        } && addrs.takeLast(addrs.count { it.isEmpty() }).all { it.isEmpty() }
    }

    private fun check(code: String, ok: Boolean) = assertTrue(code, ok)

    private fun load(
        name: String,
        excel: ExcelSettings = ExcelSettings(),
        rules: RuleSettings = RuleSettings()
    ): BaseCatalog = File(bases, name).inputStream().use { BaseLoader().loadBase(it, excel, rules) }

    private fun parseOrder(name: String, settings: TxtSettings = TxtSettings()): TxtOrderInfo =
        File(orders, name).inputStream().use { TxtParser(settings).parse(it) }

    private fun generate(
        order: TxtOrderInfo,
        catalog: BaseCatalog,
        rules: RuleSettings = RuleSettings()
    ): Out {
        val result = CsvGenerator.generate(order, catalog, rules)
        return Out(result.csvHeader, listOf(result.csvHeader) + result.csvRows, result.notFound)
    }

    private fun readCsv(text: String): List<List<String>> =
        text.replace("\uFEFF", "").lines().filter { it.isNotBlank() }.map { it.split(";") }

    private data class Out(
        val header: List<String>,
        val rows: List<List<String>>,
        val lost: List<String>
    )

}
