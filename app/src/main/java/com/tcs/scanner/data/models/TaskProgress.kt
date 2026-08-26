package com.tcs.scanner.data.models

data class TaskProgress(
    val fileName: String,
    val scannedItems: Map<String, Double>,
    val status: String,
    val lastUpdated: Long
)