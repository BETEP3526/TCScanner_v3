package com.tcs.scanner.data.models

data class Task(
    val fileName: String,
    val filePath: String,
    val items: List<TaskItem>,
    val status: String,
    val totalItems: Int,
    val completedItems: Int,
    val percent: Int
)