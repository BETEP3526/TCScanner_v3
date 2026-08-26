package com.tcs.scanner.scanner

interface BarcodeHandler {
    fun onBarcodeScanned(barcode: String)
}