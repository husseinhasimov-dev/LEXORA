package org.lexora.study

import java.text.Normalizer

/**
 * Authoritative source-of-truth token reference for a single rendered reading page.
 * Carries full passage/version/page identity, UTF-16 offsets (used by Compose TextLayoutResult),
 * Unicode code-point offsets, exact source sentence, and optional resolved catalog lemma.
 */
internal data class ReadingTokenRef(
    val tokenId: String,
    val passageId: String,
    val contentVersion: Int,
    val pageIndex: Int,
    val localTokenIndex: Int,
    val surface: String,
    val startUtf16: Int,
    val endUtf16: Int,
    val startCodePoint: Int,
    val endCodePoint: Int,
    val sentence: String,
    val resolvedLemmaId: String? = null,
    val resolvedLemma: String? = null,
)

/**
 * Immutable page model for a reading passage.
 * All word taps on page [pageIndex] resolve strictly through this page's token table.
 */
internal data class ReadingPage(
    val passageId: String,
    val contentVersion: Int,
    val pageIndex: Int,
    val totalPages: Int,
    val text: String,
    val tokens: List<ReadingTokenRef>,
    val tokenById: Map<String, ReadingTokenRef>,
) {
    /**
     * Resolves a UTF-16 character offset (as returned by Compose TextLayoutResult.getOffsetForPosition)
     * strictly within THIS page's token list.
     */
    fun tokenAtUtf16Offset(offset: Int): ReadingTokenRef? {
        if (tokens.isEmpty() || text.isEmpty()) return null
        val clamped = offset.coerceIn(0, text.length)
        // 1. Exact interior hit: [startUtf16, endUtf16)
        tokens.firstOrNull { clamped >= it.startUtf16 && clamped < it.endUtf16 }?.let { return it }
        // 2. Right-edge hit (Compose getOffsetForPosition returns endUtf16 on trailing half of last glyph)
        tokens.firstOrNull { clamped == it.endUtf16 }?.let { return it }
        // 3. Adjacent non-whitespace punctuation (e.g. tapping „ or , right next to a token)
        if (clamped < text.length && !text[clamped].isWhitespace()) {
            val rightNeighbor = tokens.firstOrNull { it.startUtf16 == clamped + 1 }
            val leftNeighbor = tokens.firstOrNull { it.endUtf16 == clamped }
            return rightNeighbor ?: leftNeighbor
        }
        return null
    }

    /**
     * Resolves by Unicode code-point offset (distinct from UTF-16 index when supplementary chars exist).
     */
    fun tokenAtCodePointOffset(codePointOffset: Int): ReadingTokenRef? =
        tokens.firstOrNull { codePointOffset >= it.startCodePoint && codePointOffset < it.endCodePoint }
}

private val nonTerminalAbbrevs = setOf(
    "dr", "prof", "nr", "bzw", "usw", "ca", "etc", "z", "b", "d", "h", "u", "a", "s", "st", "vgl", "hrsg", "abs", "mio", "mrd",
)

private val closingQuotes = setOf('"', '“', '”', '„', '»', '«', '’', '\'', ')', ']')

internal fun extractSentence(paragraph: String, tokenStartUtf16: Int, tokenEndUtf16: Int): String {
    if (paragraph.isEmpty()) return ""
    val safeStart = tokenStartUtf16.coerceIn(0, paragraph.length)
    val safeEnd = tokenEndUtf16.coerceIn(safeStart, paragraph.length)

    fun isSentenceTerminator(idx: Int): Boolean {
        val ch = paragraph[idx]
        if (ch == '?' || ch == '!') return true
        if (ch != '.') return false
        // Ellipsis: treat only the last dot of "..." as potential terminator
        if (idx + 1 < paragraph.length && paragraph[idx + 1] == '.') return false
        // Must be followed by end-of-text, whitespace, or closing quote
        val nextIdx = idx + 1
        val after = if (nextIdx < paragraph.length) paragraph[nextIdx] else null
        if (after != null && !after.isWhitespace() && after !in closingQuotes) return false
        // Check preceding word for abbreviations or ordinal numbers (e.g., "Dr.", "z.", "1.")
        var wStart = idx - 1
        while (wStart >= 0 && (paragraph[wStart].isLetterOrDigit())) wStart--
        val prevWord = paragraph.substring(wStart + 1, idx)
        if (prevWord.isEmpty()) return false
        if (prevWord.all { it.isDigit() } && prevWord.length <= 2) return false
        if (prevWord.lowercase() in nonTerminalAbbrevs) return false
        return true
    }

    // Scan backward from safeStart - 1 for sentence start
    var sentStart = 0
    var i = safeStart - 1
    while (i >= 0) {
        if (isSentenceTerminator(i)) {
            var candidate = i + 1
            while (candidate < safeStart && paragraph[candidate] in closingQuotes) candidate++
            while (candidate < safeStart && paragraph[candidate].isWhitespace()) candidate++
            sentStart = candidate
            break
        }
        i--
    }

    // Scan forward from safeEnd for sentence end
    var sentEnd = paragraph.length
    var j = safeEnd
    while (j < paragraph.length) {
        if (isSentenceTerminator(j)) {
            var candidate = j + 1
            while (candidate < paragraph.length && paragraph[candidate] in closingQuotes) candidate++
            sentEnd = candidate
            break
        }
        j++
    }

    return paragraph.substring(sentStart.coerceIn(0, paragraph.length), sentEnd.coerceIn(sentStart, paragraph.length)).trim()
}

internal fun buildReadingPages(passage: Reading, index: ReadingIndex? = null): List<ReadingPage> {
    val paragraphs = passage.paragraphs.ifEmpty { listOf(passage.text) }
    val total = paragraphs.size
    return paragraphs.mapIndexed { pageIndex, rawText ->
        val text = Normalizer.normalize(rawText, Normalizer.Form.NFC)
        val tokens = mutableListOf<ReadingTokenRef>()
        var localIndex = 0
        for (match in germanToken.findAll(text)) {
            val startUtf16 = match.range.first
            val endUtf16 = match.range.last + 1
            val startCp = Character.codePointCount(text, 0, startUtf16)
            val endCp = startCp + Character.codePointCount(text, startUtf16, endUtf16)
            val surface = match.value
            val sentence = extractSentence(text, startUtf16, endUtf16)
            val lexical = index?.lookup(surface, passage)
            val tokenId = "${passage.id}:v${passage.version}:p$pageIndex:t$localIndex@$startUtf16-$endUtf16"
            tokens += ReadingTokenRef(
                tokenId = tokenId,
                passageId = passage.id,
                contentVersion = passage.version,
                pageIndex = pageIndex,
                localTokenIndex = localIndex,
                surface = surface,
                startUtf16 = startUtf16,
                endUtf16 = endUtf16,
                startCodePoint = startCp,
                endCodePoint = endCp,
                sentence = sentence,
                resolvedLemmaId = lexical?.word?.id,
                resolvedLemma = lexical?.word?.lemma,
            )
            localIndex++
        }
        ReadingPage(
            passageId = passage.id,
            contentVersion = passage.version,
            pageIndex = pageIndex,
            totalPages = total,
            text = text,
            tokens = tokens,
            tokenById = tokens.associateBy { it.tokenId },
        )
    }
}
