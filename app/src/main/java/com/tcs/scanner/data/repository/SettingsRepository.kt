package com.tcs.scanner.data.repository

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.tcs.scanner.data.models.CsvSettings
import com.tcs.scanner.data.models.ExcelSettings
import com.tcs.scanner.data.models.RuleSettings
import com.tcs.scanner.data.models.TxtSettings
import com.tcs.scanner.ui.theme.AppThemeId

/**
 * Репозиторий для сохранения и загрузки настроек приложения.
 */
class SettingsRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val TAG = "SettingsRepository"
        private const val KEY_CSV_SETTINGS = "csv_settings"
        private const val KEY_EXCEL_SETTINGS = "excel_settings"
        private const val KEY_TXT_SETTINGS = "txt_settings"
        private const val KEY_RULE_SETTINGS = "rule_settings"
        private const val KEY_BASE_URI = "base_uri"
        private const val KEY_THEME = "app_theme"

        /**
         * Gson для отсутствующих Int ставит 0, а не Kotlin-default.
         * Старый json с codeColumnIndex (без articlePos) сбрасываем на дефолты.
         */
        fun parseTxtSettingsJson(json: String?): TxtSettings {
            if (json.isNullOrBlank()) return TxtSettings()
            return try {
                val element = JsonParser.parseString(json)
                if (!element.isJsonObject) return TxtSettings()
                val obj = element.asJsonObject
                if (!obj.has("articlePos")) {
                    TxtSettings()
                } else {
                    txtSettingsFromObject(obj)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Не удалось разобрать TXT-настройки", e)
                TxtSettings()
            }
        }

        internal fun txtSettingsFromObject(obj: JsonObject): TxtSettings {
            val units = if (obj.has("units") && obj.get("units").isJsonArray) {
                obj.getAsJsonArray("units").mapNotNull {
                    it.takeIf { n -> n.isJsonPrimitive }?.asString?.trim()?.lowercase()
                }.filter { it.isNotEmpty() }
            } else {
                TxtSettings.DEFAULT_UNITS
            }
            return TxtSettings(
                articlePos = obj.getInt("articlePos", 1),
                descriptionPos = obj.getInt("descriptionPos", 2),
                numbersStartPos = obj.getInt("numbersStartPos", 3),
                boxesNumIndex = obj.getInt("boxesNumIndex", 0),
                quantityNumIndex = obj.getInt("quantityNumIndex", 1),
                units = units.ifEmpty { TxtSettings.DEFAULT_UNITS },
                dataEndMarker = obj.getString("dataEndMarker", "ИТОГО")
            )
        }

        fun parseCsvSettingsJson(json: String?): CsvSettings {
            if (json.isNullOrBlank()) return CsvSettings()
            return try {
                val element = JsonParser.parseString(json)
                if (!element.isJsonObject) return CsvSettings()
                val obj = element.asJsonObject
                val d = CsvSettings()
                val enabled = if (obj.has("enabledColumns") && obj.get("enabledColumns").isJsonArray) {
                    obj.getAsJsonArray("enabledColumns").mapNotNull {
                        it.takeIf { n -> n.isJsonPrimitive }?.asString
                    }.toSet().ifEmpty { d.enabledColumns }
                } else {
                    d.enabledColumns
                }
                CsvSettings(
                    barcodeColumnName = obj.getString("barcodeColumnName", d.barcodeColumnName),
                    articleColumnName = obj.getString("articleColumnName", d.articleColumnName),
                    quantityColumnName = obj.getString("quantityColumnName", d.quantityColumnName),
                    descriptionColumnName = obj.getString("descriptionColumnName", d.descriptionColumnName),
                    addressColumnName = obj.getString("addressColumnName", d.addressColumnName),
                    enabledColumns = enabled,
                    delimiter = obj.getString("delimiter", d.delimiter),
                    csvOrderBarcodeColumnIndex = obj.getInt("csvOrderBarcodeColumnIndex", d.csvOrderBarcodeColumnIndex),
                    csvOrderArticleColumnIndex = obj.getInt("csvOrderArticleColumnIndex", d.csvOrderArticleColumnIndex),
                    csvOrderQuantityColumnIndex = obj.getInt("csvOrderQuantityColumnIndex", d.csvOrderQuantityColumnIndex),
                    csvOrderDescriptionColumnIndex = obj.getInt("csvOrderDescriptionColumnIndex", d.csvOrderDescriptionColumnIndex),
                    csvOrderAddressColumnIndex = obj.getInt("csvOrderAddressColumnIndex", d.csvOrderAddressColumnIndex)
                )
            } catch (e: Exception) {
                Log.e(TAG, "Не удалось разобрать CSV-настройки", e)
                CsvSettings()
            }
        }

        fun parseExcelSettingsJson(json: String?): ExcelSettings {
            if (json.isNullOrBlank()) return ExcelSettings()
            return try {
                val element = JsonParser.parseString(json)
                if (!element.isJsonObject) return ExcelSettings()
                val obj = element.asJsonObject
                val d = ExcelSettings()
                ExcelSettings(
                    articleColumnName = obj.getString("articleColumnName", d.articleColumnName),
                    barcodeColumnName = obj.getString("barcodeColumnName", d.barcodeColumnName),
                    capacityColumnName = obj.getString("capacityColumnName", d.capacityColumnName),
                    typeColumnName = obj.getString("typeColumnName", d.typeColumnName),
                    descriptionColumnName = obj.getString("descriptionColumnName", d.descriptionColumnName),
                    addressColumnName = obj.getString("addressColumnName", d.addressColumnName),
                    articleColumnIndex = obj.getInt("articleColumnIndex", d.articleColumnIndex),
                    barcodeColumnIndex = obj.getInt("barcodeColumnIndex", d.barcodeColumnIndex),
                    capacityColumnIndex = obj.getInt("capacityColumnIndex", d.capacityColumnIndex),
                    typeColumnIndex = obj.getInt("typeColumnIndex", d.typeColumnIndex),
                    descriptionColumnIndex = obj.getInt("descriptionColumnIndex", d.descriptionColumnIndex),
                    addressColumnIndex = obj.getInt("addressColumnIndex", d.addressColumnIndex)
                )
            } catch (e: Exception) {
                Log.e(TAG, "Не удалось разобрать Excel-настройки", e)
                ExcelSettings()
            }
        }

        fun parseRuleSettingsJson(json: String?): RuleSettings {
            if (json.isNullOrBlank()) return RuleSettings()
            return try {
                val element = JsonParser.parseString(json)
                if (!element.isJsonObject) return RuleSettings()
                val obj = element.asJsonObject
                val d = RuleSettings()
                RuleSettings(
                    articleMode = obj.getString("articleMode", d.articleMode),
                    addressMode = obj.getString("addressMode", d.addressMode),
                    addressSeparator = obj.getString("addressSeparator", d.addressSeparator),
                    sortMode = obj.getString("sortMode", d.sortMode),
                    hyphenSplitsWords = obj.getBoolean("hyphenSplitsWords", d.hyphenSplitsWords)
                ).normalized()
            } catch (e: Exception) {
                Log.e(TAG, "Не удалось разобрать правила", e)
                RuleSettings()
            }
        }

        private fun JsonObject.getInt(name: String, default: Int): Int {
            val el = get(name) ?: return default
            return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asInt else default
        }

        private fun JsonObject.getString(name: String, default: String): String {
            val el = get(name) ?: return default
            return if (el.isJsonPrimitive) el.asString else default
        }

        private fun JsonObject.getBoolean(name: String, default: Boolean): Boolean {
            val el = get(name) ?: return default
            return if (el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) el.asBoolean else default
        }
    }

    // ==================== CSV Settings ====================

    fun saveCsvSettings(settings: CsvSettings) {
        val json = gson.toJson(settings)
        prefs.edit().putString(KEY_CSV_SETTINGS, json).apply()
    }

    fun loadCsvSettings(): CsvSettings {
        return parseCsvSettingsJson(prefs.getString(KEY_CSV_SETTINGS, null))
    }

    // ==================== TXT Settings ====================

    fun saveTxtSettings(settings: TxtSettings) {
        val json = gson.toJson(settings)
        prefs.edit().putString(KEY_TXT_SETTINGS, json).apply()
    }

    fun loadTxtSettings(): TxtSettings {
        return parseTxtSettingsJson(prefs.getString(KEY_TXT_SETTINGS, null))
    }

    // ==================== Excel Settings ====================

    fun saveExcelSettings(settings: ExcelSettings) {
        val json = gson.toJson(settings)
        prefs.edit().putString(KEY_EXCEL_SETTINGS, json).apply()
    }

    fun loadExcelSettings(): ExcelSettings {
        return parseExcelSettingsJson(prefs.getString(KEY_EXCEL_SETTINGS, null))
    }

    fun saveRuleSettings(settings: RuleSettings) {
        prefs.edit().putString(KEY_RULE_SETTINGS, gson.toJson(settings.normalized())).apply()
    }

    fun loadRuleSettings(): RuleSettings {
        return parseRuleSettingsJson(prefs.getString(KEY_RULE_SETTINGS, null))
    }

    // ==================== Base URI ====================

    fun saveBaseUri(uri: String) {
        prefs.edit().putString(KEY_BASE_URI, uri).apply()
    }

    fun getBaseUri(): String? {
        return prefs.getString(KEY_BASE_URI, null)
    }

    fun clearBaseUri() {
        prefs.edit().remove(KEY_BASE_URI).apply()
    }

    fun saveThemeId(themeId: AppThemeId) {
        prefs.edit().putString(KEY_THEME, themeId.name).apply()
    }

    fun loadThemeId(): AppThemeId {
        val raw = prefs.getString(KEY_THEME, null) ?: return AppThemeId.NIGHT
        return runCatching { AppThemeId.valueOf(raw) }.getOrDefault(AppThemeId.NIGHT)
    }
}
