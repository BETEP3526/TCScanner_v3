package com.tcs.scanner.data.models

data class TaskItem(
    val barcode: String,
    val article: String,
    val quantity: Double,
    val description: String = "",
    val address: String = "",
    val scanned: Double = 0.0,
    val manualScanned: Boolean = false
)
