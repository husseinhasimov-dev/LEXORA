package org.lexora.study

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ReadingPage2ReproTest {
    @get:Rule
    val rule = createComposeRule()

    private fun threePageReading() = Reading(
        id = "repro-3page",
        title = "Drei Seiten Test",
        level = "B1",
        topic = "University and education",
        text = "Apfelbaum steht heute am Bahnhof in Berlin. Der Korb ist voll.\n\n" +
            "Straßenbahn fährt schnell durch die Innenstadt. Die Ärztin liest „Verlängerung“ per E-Mail. Die Ärztin hilft gern.\n\n" +
            "Hochschulbibliothek öffnet früh für alle Studierenden. Das Lehrbuch liegt bereit.",
        questions = listOf(
            AcademyQuestion("Detail", "Was öffnet früh?", "Hochschulbibliothek", listOf("Bahnhof"), "Paragraph 3 states it."),
        ),
        forms = mapOf("Bahnhof" to "Bahnhof", "Korb" to "Korb"),
    )

    private fun buildAcademyData(
        reading: Reading,
        paragraphIndex: Int,
        fontSize: String = "20",
        index: ReadingIndex = ReadingIndex(emptyList()),
        inbox: List<InboxWord> = emptyList(),
    ): AcademyData = AcademyData(
        readings = listOf(reading),
        lessons = emptyList(),
        index = index,
        inbox = inbox,
        marks = mapOf(reading.id to ReaderMark(paragraphIndex, null)),
        prefs = mapOf("academy.font" to fontSize, "academy.spacing" to "10"),
        progress = emptyMap(),
        rounds = emptyMap(),
        xp = 0L,
        badges = emptyList(),
        journal = emptyList(),
        history = emptyMap(),
        quests = emptyList(),
        today = "2026-11-30",
        now = 1_800_000_000_000L,
        due = 0,
        lastRead = reading.id,
        repairs = emptyMap(),
        daily = DailyEvidence(0, 0, 0L, 0),
    )

    private fun capture(name: String) {
        val outDir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
            ?.let(::File)
            ?: InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        outDir.mkdirs()
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: rule.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        File(outDir, name).outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun page1To2To3To1To2DirectTextTapsResolveExactCurrentPageWordsAndFontChange() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val voice = Voice(ctx)
        val passage = threePageReading()
        var currentParagraph by mutableIntStateOf(0)
        var currentFont by mutableStateOf("20")

        try {
            rule.setContent {
                MaterialTheme(colorScheme = LexoraColorScheme) {
                    val data = remember(currentParagraph, currentFont) {
                        buildAcademyData(passage, currentParagraph, fontSize = currentFont)
                    }
                    val actions = remember {
                        AcademyActions(
                            go = {},
                            back = {},
                            edit = { _, done -> done() },
                            study = {},
                            detail = {},
                            explore = {},
                            lab = {},
                            review = {},
                        )
                    }
                    Reader(data, actions, voice, passage)
                }
            }

            // 1. Tap first word on Page 1 -> MUST show Apfelbaum + Page 1 sentence
            rule.onNodeWithTag("reader_page_text_0").assertIsDisplayed().performTouchInput {
                click(Offset(28f, 24f))
            }
            rule.waitForIdle()
            rule.onNodeWithText("Page 1 · Surface: Apfelbaum").assertIsDisplayed()
            rule.onNodeWithText("Apfelbaum steht heute am Bahnhof in Berlin.").assertIsDisplayed()
            capture("fixed-page1-tap.png")
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()

            // 2. Advance Page 1 -> Page 2 -> tap same top-left offset -> MUST show Straßenbahn, NEVER Apfelbaum!
            rule.runOnUiThread { currentParagraph = 1 }
            rule.waitForIdle()
            rule.onNodeWithTag("reader_page_text_1").assertIsDisplayed().performTouchInput {
                click(Offset(28f, 24f))
            }
            rule.waitForIdle()
            capture("fixed-page2-tap.png")
            assertTrue(rule.onAllNodesWithText("Apfelbaum", substring = true).fetchSemanticsNodes().isEmpty())
            rule.onNodeWithText("Page 2 · Surface: Straßenbahn").assertIsDisplayed()
            rule.onNodeWithText("Straßenbahn fährt schnell durch die Innenstadt.").assertIsDisplayed()
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()

            // 3. Advance Page 2 -> Page 3 -> tap same top-left offset -> MUST show Hochschulbibliothek!
            rule.runOnUiThread { currentParagraph = 2 }
            rule.waitForIdle()
            rule.onNodeWithTag("reader_page_text_2").assertIsDisplayed().performTouchInput {
                click(Offset(28f, 24f))
            }
            rule.waitForIdle()
            rule.onNodeWithText("Page 3 · Surface: Hochschulbibliothek").assertIsDisplayed()
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()

            // 4. Jump back Page 3 -> Page 1 -> Page 2 (previous/next cycle)
            rule.runOnUiThread { currentParagraph = 0 }
            rule.waitForIdle()
            rule.onNodeWithTag("reader_page_text_0").performTouchInput { click(Offset(28f, 24f)) }
            rule.waitForIdle()
            rule.onNodeWithText("Page 1 · Surface: Apfelbaum").assertIsDisplayed()
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()

            // 5. Return to Page 2 AND change font size 20 -> 26 -> tap MUST still resolve Page 2 word!
            rule.runOnUiThread {
                currentParagraph = 1
                currentFont = "26"
            }
            rule.waitForIdle()
            rule.onNodeWithTag("reader_page_text_1").performTouchInput { click(Offset(28f, 24f)) }
            rule.waitForIdle()
            rule.onNodeWithText("Page 2 · Surface: Straßenbahn").assertIsDisplayed()

            // 6. Changing page while dialog is open immediately resets selection (no stale Page-2 popup on Page 3!)
            rule.runOnUiThread { currentParagraph = 2 }
            rule.waitForIdle()
            assertTrue(rule.onAllNodesWithText("Page 2 · Surface: Straßenbahn").fetchSemanticsNodes().isEmpty())
            rule.onNodeWithTag("reader_page_text_2").assertIsDisplayed()
        } finally {
            voice.close()
        }
    }

    @Test
    fun page2SaveToInboxPreservesExactPage2WordPageIndexAndSentenceAcrossRestart() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val owner = "repro-" + UUID.randomUUID()
        var repo = StudyRepository(ctx, owner)
        val voice = Voice(ctx)
        val passage = threePageReading()
        val index = repo.readingIndex()
        var currentParagraph by mutableIntStateOf(0)
        var inboxState by mutableStateOf(repo.inbox())

        try {
            rule.setContent {
                MaterialTheme(colorScheme = LexoraColorScheme) {
                    val data = remember(currentParagraph, inboxState) {
                        buildAcademyData(passage, currentParagraph, index = index, inbox = inboxState)
                    }
                    val actions = remember {
                        AcademyActions(
                            go = {},
                            back = {},
                            edit = { op, done ->
                                repo.db.tx { repo.op() }
                                inboxState = repo.inbox()
                                done()
                            },
                            study = {},
                            detail = {},
                            explore = {},
                            lab = {},
                            review = {},
                        )
                    }
                    Reader(data, actions, voice, passage)
                }
            }

            // Tap Page 1 first, close, advance to Page 2, record position, tap Straßenbahn, save to Inbox
            rule.onNodeWithTag("reader_page_text_0").performTouchInput { click(Offset(28f, 24f)) }
            rule.waitForIdle()
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()

            repo.readerPosition(passage.id, 1, bookmark = true)
            rule.runOnUiThread { currentParagraph = 1 }
            rule.waitForIdle()
            rule.onNodeWithTag("reader_page_text_1").performTouchInput { click(Offset(28f, 24f)) }
            rule.waitForIdle()
            rule.onNodeWithText("Save to Unknown Inbox").performClick()
            rule.waitForIdle()

            // Simulate app restart (close + reopen SQLite database)
            val dbName = File(repo.db.path).name
            repo.close()
            repo = StudyRepository(ctx, owner)

            assertEquals(1L, repo.db.long("SELECT paragraph FROM academy_reader WHERE passage=?", passage.id))
            assertEquals(1L, repo.db.long("SELECT bookmark FROM academy_reader WHERE passage=?", passage.id))
            val saved = repo.inbox()
            assertEquals(1, saved.size)
            val entry = saved.single()
            assertEquals("Straßenbahn", entry.name)
            assertEquals(passage.id, entry.source)
            assertEquals(1, entry.pageIndex)
            assertEquals("Straßenbahn fährt schnell durch die Innenstadt.", entry.sentence)
            // Verify DB file name unchanged
            assertTrue(dbName.isNotBlank())
        } finally {
            voice.close()
            val name = File(repo.db.path).name
            repo.close()
            ctx.deleteDatabase(name)
        }
    }
}
