package com.tcs.scanner.utils

import android.content.Context
import android.widget.Toast
import com.tcs.scanner.data.models.Task

object FileUtils {
    fun loadTasksFromFolder(context: Context, folderPath: String): List<Task> {
        // Временная заглушка — позже будем читать реальные CSV
        return emptyList()
    }
}