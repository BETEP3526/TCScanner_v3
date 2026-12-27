package com.tcs.scanner.csvgenerator

/**
 * Результат генерации CSV.
 */
data class CsvGenerationResult(
    val csvRows: List<List<String>>,
    val notFound: List<String>,
    val warnings: List<String>,
    val csvHeader: List<String> = listOf("ШК", "Артикул", "Количество", "Описание")
)
