package com.tcs.scanner.csvgenerator

import com.tcs.scanner.data.models.RuleSettings
import java.math.BigInteger

object SortRules {
    private val MISSING_ARTICLE_TOKENS = setOf("нет", "none", "-", "—", "–", "n/a", "na")
    private val SPACES_RE = Regex("""\s+""")
    private val DIGITS_RE = Regex("""\d+""")
    private val NON_DIGIT_RE = Regex("""[^\d\s]""")

    fun cellStr(value: String?): String = value?.trim().orEmpty()

    fun normalizeDescriptionForMatch(value: String?): String {
        var s = cellStr(value)
        while (s.isNotEmpty() && !s.last().isLetterOrDigit()) {
            s = s.dropLast(1).trimEnd()
        }
        return s
    }

    fun isMissingArticle(value: String?): Boolean {
        val s = cellStr(value)
        if (s.isEmpty()) return true
        if (s.lowercase() in MISSING_ARTICLE_TOKENS) return true
        return s.isNotEmpty() && s.all { it == '0' }
    }

    fun naturalKey(text: String): List<NaturalPart> {
        val result = mutableListOf<NaturalPart>()
        val raw = cellStr(text).lowercase()
        var pos = 0
        for (m in DIGITS_RE.findAll(raw)) {
            if (m.range.first > pos) {
                result.add(NaturalPart.Text(raw.substring(pos, m.range.first)))
            }
            result.add(NaturalPart.Number(m.value.toBigInteger()))
            pos = m.range.last + 1
        }
        if (pos < raw.length) result.add(NaturalPart.Text(raw.substring(pos)))
        return result.filterNot { it is NaturalPart.Text && it.value.isEmpty() }
    }

    fun articleSortKey(article: String): ArticleSortKey {
        val s = cellStr(article)
        if (isMissingArticle(s)) return ArticleSortKey(2, emptyList(), s)
        val hasLetter = NON_DIGIT_RE.containsMatchIn(s)
        return ArticleSortKey(if (hasLetter) 0 else 1, naturalKey(s), s.lowercase())
    }

    fun parseAddressParts(address: String, separator: String): List<String> {
        val raw = cellStr(address)
        if (raw.isEmpty()) return emptyList()
        val sep = separator.ifBlank { "-" }
        return raw.split(sep).map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun addressSortKey(address: String, separator: String): AddressSortKey {
        val parts = parseAddressParts(address, separator)
        if (parts.isEmpty()) return AddressSortKey(1, emptyList())
        return AddressSortKey(0, parts.map { naturalKey(it) })
    }

    fun normalizeNameForSort(name: String, hyphenSplitsWords: Boolean = false): String {
        var s = cellStr(name).replace(SPACES_RE, " ")
        if (hyphenSplitsWords) {
            s = s.replace('-', ' ').replace(SPACES_RE, " ").trim()
            s = s.replace(Regex("""[^\p{L}\p{N}_\s]+"""), "")
        } else {
            s = s.replace(Regex("""[^\p{L}\p{N}_\s\-]+"""), "")
        }
        return s.replace(SPACES_RE, " ").trim().lowercase()
    }

    fun nameSortKey(name: String, hyphenSplitsWords: Boolean = false): NameSortKey {
        val full = normalizeNameForSort(name, hyphenSplitsWords)
        val words = if (full.isEmpty()) emptyList() else full.split(' ')
        val primary = if (words.size < 2) full else words[0] + " " + words[1]
        return NameSortKey(primary, full)
    }

    fun resolveSortMode(requested: String, addressEnabled: Boolean, articleMode: String): String {
        var mode = RuleSettings.normalizeSortMode(requested)
        if (mode == RuleSettings.SORT_NONE) {
            return mode
        }
        if (mode == RuleSettings.SORT_ADDRESS && !addressEnabled) {
            mode = if (articleMode != RuleSettings.ARTICLE_NONE) {
                RuleSettings.SORT_ARTICLE
            } else {
                RuleSettings.SORT_NAME
            }
        }
        if (mode == RuleSettings.SORT_ARTICLE && articleMode == RuleSettings.ARTICLE_NONE) {
            mode = RuleSettings.SORT_NAME
        }
        return mode
    }

    fun sortGroups(
        groups: List<List<GeneratedRow>>,
        rules: RuleSettings,
        addressEnabled: Boolean,
        articleMode: String
    ): List<GeneratedRow> {
        val mode = resolveSortMode(rules.sortMode, addressEnabled, articleMode)
        if (mode == RuleSettings.SORT_NONE) {
            return groups.flatten()
        }
        val hyphen = rules.hyphenSplitsWords
        val sep = rules.addressSeparator.ifBlank { "-" }
        if (mode == RuleSettings.SORT_ADDRESS) {
            return groups.flatten().sortedWith { left, right ->
                compareGroups(left, right, mode, hyphen, sep)
            }
        }
        val ordered = groups.sortedWith { left, right ->
            compareGroups(left.first(), right.first(), mode, hyphen, sep)
        }
        return ordered.flatten()
    }

    private fun compareGroups(
        a: GeneratedRow,
        b: GeneratedRow,
        mode: String,
        hyphen: Boolean,
        sep: String
    ): Int {
        return when (mode) {
            RuleSettings.SORT_ADDRESS -> {
                val missA = if (cellStr(a.address).isEmpty()) 1 else 0
                val missB = if (cellStr(b.address).isEmpty()) 1 else 0
                compareValues(missA, missB)
                    .orElse { addressSortKey(a.address, sep).compareTo(addressSortKey(b.address, sep)) }
                    .orElse { articleSortKey(a.article).compareTo(articleSortKey(b.article)) }
                    .orElse { nameSortKey(a.description, hyphen).compareTo(nameSortKey(b.description, hyphen)) }
            }
            RuleSettings.SORT_ARTICLE -> {
                val missA = if (isMissingArticle(a.article)) 1 else 0
                val missB = if (isMissingArticle(b.article)) 1 else 0
                compareValues(missA, missB)
                    .orElse { articleSortKey(a.article).compareTo(articleSortKey(b.article)) }
                    .orElse { nameSortKey(a.description, hyphen).compareTo(nameSortKey(b.description, hyphen)) }
            }
            else -> {
                nameSortKey(a.description, hyphen).compareTo(nameSortKey(b.description, hyphen))
                    .orElse { articleSortKey(a.article).compareTo(articleSortKey(b.article)) }
            }
        }
    }

    private fun Int.orElse(next: () -> Int): Int = if (this != 0) this else next()
}

sealed class NaturalPart : Comparable<NaturalPart> {
    data class Number(val value: BigInteger) : NaturalPart()
    data class Text(val value: String) : NaturalPart()

    override fun compareTo(other: NaturalPart): Int = when {
        this is Number && other is Number -> value.compareTo(other.value)
        this is Text && other is Text -> value.compareTo(other.value)
        this is Number && other is Text -> -1
        else -> 1
    }
}

data class ArticleSortKey(
    val group: Int,
    val natural: List<NaturalPart>,
    val folded: String
) : Comparable<ArticleSortKey> {
    override fun compareTo(other: ArticleSortKey): Int {
        compareValues(group, other.group).let { if (it != 0) return it }
        compareNaturalLists(natural, other.natural).let { if (it != 0) return it }
        return folded.compareTo(other.folded)
    }
}

data class AddressSortKey(
    val missing: Int,
    val parts: List<List<NaturalPart>>
) : Comparable<AddressSortKey> {
    override fun compareTo(other: AddressSortKey): Int {
        compareValues(missing, other.missing).let { if (it != 0) return it }
        val n = minOf(parts.size, other.parts.size)
        for (i in 0 until n) {
            val c = compareNaturalLists(parts[i], other.parts[i])
            if (c != 0) return c
        }
        return parts.size.compareTo(other.parts.size)
    }
}

data class NameSortKey(
    val primary: String,
    val full: String
) : Comparable<NameSortKey> {
    override fun compareTo(other: NameSortKey): Int {
        primary.compareTo(other.primary).let { if (it != 0) return it }
        return full.compareTo(other.full)
    }
}

internal fun compareNaturalLists(a: List<NaturalPart>, b: List<NaturalPart>): Int {
    val n = minOf(a.size, b.size)
    for (i in 0 until n) {
        val c = a[i].compareTo(b[i])
        if (c != 0) return c
    }
    return a.size.compareTo(b.size)
}

data class GeneratedRow(
    val barcode: String,
    val article: String,
    val quantity: String,
    val description: String,
    val address: String
) {
    fun toCsvValues(includeAddress: Boolean): List<String> =
        if (includeAddress) listOf(address, barcode, article, quantity, description)
        else listOf(barcode, article, quantity, description)
}
