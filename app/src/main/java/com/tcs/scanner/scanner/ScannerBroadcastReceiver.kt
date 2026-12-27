package com.tcs.scanner.scanner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Приёмник broadcast-сообщений от аппаратных сканеров промышленных ТСД.
 *
 * Разные вендоры используют разные action и extra-ключи.
 * Здесь перечислены самые распространённые. При необходимости
 * добавьте формат вашей модели в KNOWN_EXTRA_KEYS и зарегистрируйте
 * нужный action в MainActivity (SCANNER_ACTIONS).
 */
class ScannerBroadcastReceiver(
    private val onBarcode: (String) -> Unit
) : BroadcastReceiver() {

    private val tag = "ScannerReceiver"

    companion object {
        // Известные action'ы вендоров (broadcast, который шлёт сканер)
        val SCANNER_ACTIONS = listOf(
            "android.intent.ACTION_DECODE_DATA",              // Honeywell / Datalogic (часто)
            "com.honeywell.decode.intent.action.EDIT_DATA",   // Honeywell
            "com.symbol.datawedge.data_string",               // Zebra DataWedge (простой режим)
            "nlscan.action.SCANNER_RESULT",                   // Newland
            "scan.rcv.message",                               // Urovo / некоторые китайские ТСД
            "com.android.server.scannerservice.broadcast",    // ряд китайских ТСД
            "unimx.action.scanner",                            // Unitech
            "com.scanner.broadcast",                           // общий/generic
            "com.cipherlab.scandata",                          // CipherLab
            "com.zebra.datawedge.data_string"                  // Zebra ESDK
        )

        // Известные ключи extra, в которых лежит строка штрихкода
        val KNOWN_EXTRA_KEYS = listOf(
            "barcode_string",
            "data",
            "barcode",
            "scannerdata",
            "SCAN_BARCODE1",
            "com.symbol.datawedge.data_string",
            "codimx",
            "value"
        )
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return

        Log.d(tag, "📡 Broadcast получен: action=${intent.action}")

        // 1) Пытаемся достать штрихкод как строку по известным ключам
        for (key in KNOWN_EXTRA_KEYS) {
            val value = intent.getStringExtra(key)
            if (!value.isNullOrBlank()) {
                Log.d(tag, "✅ ШК из broadcast [$key]: $value")
                onBarcode(value)
                return
            }
        }

        // 2) Некоторые сканеры (Honeywell) шлют байтовый массив
        val byteData = intent.getByteArrayExtra("barcode_data")
        if (byteData != null && byteData.isNotEmpty()) {
            val barcode = String(byteData).trim()
            if (barcode.isNotBlank()) {
                Log.d(tag, "✅ ШК из broadcast (bytes): $barcode")
                onBarcode(barcode)
                return
            }
        }

        Log.w(tag, "⚠️ Broadcast получен, но штрихкод не найден в известных extra-ключах. " +
                "Проверьте настройки сканера и добавьте нужный ключ в KNOWN_EXTRA_KEYS.")
    }
}