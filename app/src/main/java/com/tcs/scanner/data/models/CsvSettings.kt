package com.tcs.scanner.data.models

/**
 * Настройки парсинга CSV-файлов (заказов).
 * Позволяет гибко маппировать колонки CSV на системные поля.
 */
data class CsvSettings(
    val barcodeColumnName: String = "ШК",
    val articleColumnName: String = "Артикул",
    val quantityColumnName: String = "Количество",
    val descriptionColumnName: String = "Описание",
    val addressColumnName: String = "Адрес",
    val enabledColumns: Set<String> = setOf("ШК", "Артикул", "Количество", "Описание"),
    val delimiter: String = ";",
    // НОВЫЕ — порядок колонок в CSV-заказе (1-based индекс)
    // 0 = авто (по названию), 1-15 = позиция колонки в файле
    val csvOrderBarcodeColumnIndex: Int = 1,
    val csvOrderArticleColumnIndex: Int = 2,
    val csvOrderQuantityColumnIndex: Int = 3,
    val csvOrderDescriptionColumnIndex: Int = 4,
    val csvOrderAddressColumnIndex: Int = 0
)

/**
 * Настройки парсинга Excel-базы.
 * Позволяет гибко маппировать колонки Excel на системные поля.
 */
data class ExcelSettings(
    val articleColumnName: String = "Артикул",
    val barcodeColumnName: String = "Штрихкод",
    val capacityColumnName: String = "Штук_в_коробке",
    val typeColumnName: String = "Тип",
    val descriptionColumnName: String = "Описание",
    val addressColumnName: String = "Адрес",
    // НОВЫЕ — порядок колонок в Excel (1-based индекс)
    // 0 = авто (по названию), 1-15 = позиция колонки в файле
    val articleColumnIndex: Int = 0,
    val barcodeColumnIndex: Int = 0,
    val capacityColumnIndex: Int = 0,
    val typeColumnIndex: Int = 0,
    val descriptionColumnIndex: Int = 0,
    val addressColumnIndex: Int = 0
)
