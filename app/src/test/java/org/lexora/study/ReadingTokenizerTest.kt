package org.lexora.study

import org.junit.Assert.*
import org.junit.Test

class ReadingTokenizerTest {

    private fun threePagePassage() = Reading(
        id = "p-3page",
        title = "Drei Seiten",
        level = "B1",
        topic = "University and education",
        text = "Apfelbaum steht neben dem Bahnhof. Ein großer Korb wartet dort.\n\n" +
            "Straßenbahn fährt schnell zur Universität. Die Ärztin liest „Verlängerung“ per E-Mail. Die Ärztin hilft.\n\n" +
            "Hochschulbibliothek öffnet am 1. Mai z. B. um acht Uhr. Ein schweres Lehrbuch liegt bereit.",
        questions = emptyList(),
        forms = emptyMap(),
        version = 2,
    )

    @Test
    fun sameLocalIndexAndOffsetYieldDistinctWordsAcrossPages() {
        val pages = buildReadingPages(threePagePassage())
        assertEquals(3, pages.size)

        val p0First = pages[0].tokenAtUtf16Offset(2)!!
        val p1First = pages[1].tokenAtUtf16Offset(2)!!
        val p2First = pages[2].tokenAtUtf16Offset(2)!!

        assertEquals("Apfelbaum", p0First.surface)
        assertEquals("Straßenbahn", p1First.surface)
        assertEquals("Hochschulbibliothek", p2First.surface)

        assertEquals(0, p0First.pageIndex)
        assertEquals(1, p1First.pageIndex)
        assertEquals(2, p2First.pageIndex)

        assertEquals(3, setOf(p0First.tokenId, p1First.tokenId, p2First.tokenId).size)
        assertTrue(p1First.sentence.contains("Straßenbahn"))
        assertFalse(p1First.sentence.contains("Apfelbaum"))
    }

    @Test
    fun repeatedIdenticalSurfaceFormsHaveDistinctTokenIdsOffsetsAndSentences() {
        val pages = buildReadingPages(threePagePassage())
        val page2 = pages[1]
        val occurrences = page2.tokens.filter { it.surface == "Ärztin" }
        assertEquals(2, occurrences.size)
        assertNotEquals(occurrences[0].tokenId, occurrences[1].tokenId)
        assertNotEquals(occurrences[0].startUtf16, occurrences[1].startUtf16)
        assertTrue(occurrences[0].sentence.contains("Verlängerung"))
        assertTrue(occurrences[1].sentence.contains("hilft"))
        assertFalse(occurrences[1].sentence.contains("Verlängerung"))
    }

    @Test
    fun unicodeUmlautsQuotesHyphensCompoundsAndSupplementaryCodePointsHandledAccurately() {
        val p = Reading(
            id = "unicode-test",
            title = "Unicode",
            level = "B2",
            topic = "Academic German",
            text = "📚 Das Wort „Verlängerung“ und E-Mail-Konto sowie Donaudampfschifffahrt gehen’s gut.",
            questions = emptyList(),
            forms = emptyMap(),
        )
        val page = buildReadingPages(p).single()
        val das = page.tokens.first { it.surface == "Das" }
        // Emoji 📚 takes 2 UTF-16 chars + 1 space = UTF-16 index 3, but Unicode code-point index 2!
        assertEquals(3, das.startUtf16)
        assertEquals(2, das.startCodePoint)
        assertEquals(das, page.tokenAtUtf16Offset(3))
        assertEquals(das, page.tokenAtCodePointOffset(2))

        val verl = page.tokens.first { it.surface == "Verlängerung" }
        // Tapping directly on opening German quote „ resolves to Verlängerung cleanly
        assertEquals(verl, page.tokenAtUtf16Offset(verl.startUtf16 - 1))
        // Tapping right at trailing edge resolves to Verlängerung cleanly
        assertEquals(verl, page.tokenAtUtf16Offset(verl.endUtf16))

        assertTrue(page.tokens.any { it.surface == "E-Mail-Konto" })
        assertTrue(page.tokens.any { it.surface == "Donaudampfschifffahrt" })
        assertTrue(page.tokens.any { it.surface == "gehen’s" })
    }

    @Test
    fun abbreviationsAndOrdinalsDoNotTruncateGermanSentences() {
        val pages = buildReadingPages(threePagePassage())
        val page3 = pages[2]
        val uhr = page3.tokens.first { it.surface == "Uhr" }
        assertEquals("Hochschulbibliothek öffnet am 1. Mai z. B. um acht Uhr.", uhr.sentence)
        val lehrbuch = page3.tokens.first { it.surface == "Lehrbuch" }
        assertEquals("Ein schweres Lehrbuch liegt bereit.", lehrbuch.sentence)
    }

    @Test
    fun tokenByIdRejectsCrossPageLookup() {
        val pages = buildReadingPages(threePagePassage())
        val p0Token = pages[0].tokens.first()
        assertNotNull(pages[0].tokenById[p0Token.tokenId])
        assertNull(pages[1].tokenById[p0Token.tokenId])
    }
}
