package com.tcs.scanner.data.models

data class RuleSettings(
    val articleMode: String = ARTICLE_AUTO,
    val addressMode: String = ADDRESS_AUTO,
    val addressSeparator: String = "-",
    val sortMode: String = SORT_ARTICLE,
    val hyphenSplitsWords: Boolean = false
) {
    fun normalized(): RuleSettings = copy(
        articleMode = normalizeArticleMode(articleMode),
        addressMode = normalizeAddressMode(addressMode),
        addressSeparator = addressSeparator.ifBlank { "-" },
        sortMode = normalizeSortMode(sortMode)
    )

    companion object {
        const val ARTICLE_AUTO = "auto"
        const val ARTICLE_ALL = "all"
        const val ARTICLE_PARTIAL = "partial"
        const val ARTICLE_NONE = "none"

        const val ADDRESS_AUTO = "auto"
        const val ADDRESS_ON = "on"
        const val ADDRESS_OFF = "off"

        const val SORT_ADDRESS = "address"
        const val SORT_ARTICLE = "article"
        const val SORT_NAME = "name"
        const val SORT_NONE = "none"

        val ARTICLE_MODE_LABELS = linkedMapOf(
            ARTICLE_AUTO to "Автоопределение",
            ARTICLE_ALL to "У всех есть артикулы",
            ARTICLE_PARTIAL to "Не у всех есть артикулы",
            ARTICLE_NONE to "Нет артикулов"
        )
        val ADDRESS_MODE_LABELS = linkedMapOf(
            ADDRESS_AUTO to "Автоопределение",
            ADDRESS_ON to "Адреса есть",
            ADDRESS_OFF to "Адресов нет"
        )
        val SORT_MODE_LABELS = linkedMapOf(
            SORT_ADDRESS to "По адресам",
            SORT_ARTICLE to "По артикулам",
            SORT_NAME to "По названию",
            SORT_NONE to "Без сортировки"
        )

        fun normalizeArticleMode(mode: String?): String =
            if (mode in ARTICLE_MODE_LABELS) mode!! else ARTICLE_AUTO

        fun normalizeAddressMode(mode: String?): String =
            if (mode in ADDRESS_MODE_LABELS) mode!! else ADDRESS_AUTO

        fun normalizeSortMode(mode: String?): String =
            if (mode in SORT_MODE_LABELS) mode!! else SORT_ARTICLE
    }
}
