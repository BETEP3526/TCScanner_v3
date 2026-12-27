package com.tcs.scanner.utils

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

object FileUtils {

    /**
     * Проверяет существование файла в указанной папке через SAF.
     */
    fun fileExists(context: Context, folderUri: Uri, fileName: String): Boolean {
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(folderUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(folderUri, treeDocId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == fileName) {
                        return true
                    }
                }
                false
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Генерирует уникальное имя файла, добавляя _1, _2 и т.д. если файл уже существует.
     * @return Pair(уникальное имя, было ли переименование)
     */
    fun resolveUniqueFileName(
        context: Context,
        folderUri: Uri,
        baseName: String
    ): Pair<String, Boolean> {
        val nameWithoutExt = baseName.removeSuffix(".csv")
        var candidate = baseName
        var wasRenamed = false

        while (fileExists(context, folderUri, candidate)) {
            val currentNumber = if (wasRenamed) {
                Regex("_(\\d+)\\.csv$").find(candidate)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            } else {
                0
            }
            candidate = "${nameWithoutExt}_${currentNumber + 1}.csv"
            wasRenamed = true
        }

        return Pair(candidate, wasRenamed)
    }
}
