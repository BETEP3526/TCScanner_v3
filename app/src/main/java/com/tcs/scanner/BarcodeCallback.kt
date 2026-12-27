package com.tcs.scanner

/**
 * Хранит ссылку на обработчик штрихкодов из ScanScreen.
 * MainActivity вызывает this.barcodeHandler при получении штрихкода.
 */
object BarcodeCallback {
    var barcodeHandler: ((String) -> Unit)? = null
}
