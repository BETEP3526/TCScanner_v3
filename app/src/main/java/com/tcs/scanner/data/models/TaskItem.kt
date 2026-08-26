package com.tcs.scanner.data.models

data class TaskItem(
    val barcode: String,
    val article: String,
    val quantity: Double,
    val description: String = "",
    var scanned: Double = 0.0,
    var manualScanned: Boolean = false // 👈 ДОБАВЛЯЕМ
)