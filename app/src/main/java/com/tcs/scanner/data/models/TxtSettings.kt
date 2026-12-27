package com.tcs.scanner.data.models

/**
 * Настройки парсинга TXT-заказов из 1С.
 * Позиции — 0-based в списке непустых токенов (как settings.txt в generator_v3.4).
 * Названия колонок в файле не используются.
 */
data class TxtSettings(
    val articlePos: Int = 1,
    val descriptionPos: Int = 2,
    val numbersStartPos: Int = 3,
    /** Индекс «коробов» среди собранных чисел (не среди всех токенов). */
    val boxesNumIndex: Int = 0,
    /** Индекс «штук/кол-ва» среди собранных чисел. */
    val quantityNumIndex: Int = 1,
    val units: List<String> = DEFAULT_UNITS,
    val dataEndMarker: String = "ИТОГО"
) {
    val unitsSet: Set<String>
        get() = units.map { it.lowercase() }.toSet()

    companion object {
        val DEFAULT_UNITS: List<String> = listOf("шт", "кг", "г", "м", "л")
    }
}
