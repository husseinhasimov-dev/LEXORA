package org.lexora.study

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.StringWriter
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FocusedPersistenceAndMigrationTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val owner = "foc-" + UUID.randomUUID()
    private var clock = 1_800_000_000_000L
    private lateinit var repo: StudyRepository

    @Before
    fun setUp() {
        repo = StudyRepository(ctx, owner) { clock }
    }

    @After
    fun tearDown() {
        val name = File(repo.db.path).name
        repo.close()
        ctx.deleteDatabase(name)
    }

    private fun restart() {
        repo.close()
        repo = StudyRepository(ctx, owner) { clock }
    }

    @Test
    fun upgradeFromSchema7ToSchema8PreservesFsrsAndV61Records() {
        val w = repo.words(Filters()).first()
        repo.event(w.id, "new", 3)
        val card = Memory.review(w.id, null, 3, clock, 90)
        repo.db.saveCard(w.id, card)
        repo.saveTestDaFAssessment(
            TestDaFAssessmentRecord(
                id = "a-v7",
                skill = "Lesen",
                evidenceType = EvidenceReliability.EXAM_DIAGNOSTIC,
                score = 15.0,
                maxScore = 20.0,
                tdnLevel = "TDN4",
                difficulty = "TestDaF",
                assessedAt = clock,
                day = repo.day(),
            ),
        )
        // Drop V8 tables and reset user_version to 7
        focusedTables.reversed().forEach { repo.db.execSQL("DROP TABLE IF EXISTS $it") }
        repo.db.version = 7
        restart()

        assertEquals(8, repo.db.version)
        assertEquals("ok", repo.db.str("PRAGMA integrity_check"))
        assertEquals(0L, repo.db.long("SELECT count(*) FROM pragma_foreign_key_check"))
        assertEquals(card.due.toEpochMilli(), repo.db.long("SELECT due FROM card WHERE word=?", w.id))
        assertEquals(1, repo.testDaFAssessments().size)
    }

    @Test
    fun dailyPlanner190DaysPersistenceMissedCatchUpAndJsonTransferPreserveFsrs() {
        val syllabus = loadReferenceSyllabus(ctx)
        assertEquals(190, syllabus.size)
        val catalog = loadGrammarCatalog(ctx)
        assertEquals(60, catalog.totalTopics)
        val readings = OfflineReadings.passages(ctx)
        assertEquals(29, readings.size) // 21 academy + 8 legacy

        val today = LocalDate.parse(repo.day())
        val cfg = PlannerConfig(
            studyStartDate = today,
            examDate = today.plusDays(150),
            selfRatedStage = "A2",
            restWeekdays = setOf(DayOfWeek.SATURDAY),
            weeklyTargetHours = 30.0,
            vocabTargetMode = VocabTargetMode.MANUAL,
            manualNewVocabTarget = 35,
            onboardingDone = true,
        )
        repo.savePlannerConfig(cfg)
        val plan = repo.getOrBuildDailyPlan(today, syllabus, catalog.lessons, readings)
        assertEquals(35, plan.newVocabTarget)

        // Seed an FSRS card to guarantee plan export/import NEVER touches FSRS
        val w = repo.words(Filters()).first()
        repo.event(w.id, "new", 4)
        val card = Memory.review(w.id, null, 4, clock, 90)
        repo.db.saveCard(w.id, card)

        // Mark today missed, persist, restart
        repo.markPlanDayMissed(today.toString())
        val exported = exportPlansJson(cfg, listOf(repo.loadDailyPlan(today.toString())!!))
        restart()

        val loaded = repo.loadDailyPlan(today.toString())!!
        assertTrue(loaded.missed)
        assertEquals(cfg.examDate, repo.loadPlannerConfig(today).examDate)
        assertEquals(35, repo.loadPlannerConfig(today).manualNewVocabTarget)

        // Re-import exported plan JSON -> FSRS card due date untouched!
        repo.importPlansJson(exported)
        assertEquals(card.due.toEpochMilli(), repo.db.long("SELECT due FROM card WHERE word=?", w.id))
    }

    @Test
    fun inbox100WordsBatch35TodayDeferNext35ProvenanceListsAndExport() {
        val today = LocalDate.parse(repo.day())
        val tomorrow = today.plusDays(1).toString()
        val words = repo.words(Filters(), 100)
        assertEquals(100, words.size)

        words.forEachIndexed { idx, w ->
            repo.collect(w.lemma, w.id, "canteen", "Page-2 sentence #$idx for ${w.lemma}.", "Academic German", pageIndex = 1, listName = "Reading B2")
        }
        assertEquals(100, repo.inbox().size)
        assertTrue(repo.inbox().all { it.pageIndex == 1 && it.listName == "Reading B2" })
        // Existing FSRS untouched until studied!
        assertEquals(0L, repo.db.long("SELECT count(*) FROM card"))

        // Enqueue 35 today and defer next 35 to tomorrow
        val first35 = words.take(35).map { it.id }
        val next35Keys = words.drop(35).take(35).map { it.id }
        assertNull(repo.enqueue(first35, start = true))
        repo.deferInbox(next35Keys, tomorrow)
        restart()

        assertEquals(35, repo.session()!!.ids.size)
        val after = repo.inbox()
        assertEquals(35, after.count { it.deferredUntil == tomorrow })
        assertEquals(30, after.count { it.status == "Collected" && it.deferredUntil.isEmpty() })

        val csv = StringWriter()
        repo.exportInboxCsv(csv)
        assertTrue(csv.toString().contains("Reading B2"))
        assertTrue(csv.toString().contains("Page-2 sentence #0"))
    }

    @Test
    fun userImportedReadingGrammarRecallIntervalsAndHonestTestDaFUnknownRisk() {
        val imported = repo.saveUserReading(
            title = "Mein eigener Sachtext",
            level = "B2",
            topic = "Academic German",
            text = "Dies ist der erste Absatz meines deutschen Textes.\n\nIm zweiten Absatz steht ein wichtiges Wort.",
        )
        val pages = buildReadingPages(imported, repo.readingIndex())
        assertEquals(2, pages.size)
        assertEquals("Im", pages[1].tokens.first().surface)

        // Grammar multi-interval delayed recall (1d -> 3d -> 7d) + diagnostic skip
        val today = LocalDate.parse(repo.day())
        repo.advanceGrammarRecall("dative_pronouns", passed = true, scoreNum = 4, scoreDen = 4, today = today)
        assertEquals(today.plusDays(1).toString(), repo.grammarRecallStates()["dative_pronouns"]!!.nextDueDay)
        repo.advanceGrammarRecall("dative_pronouns", passed = true, scoreNum = 4, scoreDen = 4, today = today.plusDays(1))
        assertEquals(today.plusDays(4).toString(), repo.grammarRecallStates()["dative_pronouns"]!!.nextDueDay)

        repo.markGrammarDiagnosticSkipped("pronouns", true)
        assertTrue(repo.grammarRecallStates()["pronouns"]!!.skippedDiagnostic)
        // Skipped via diagnostic MUST NOT mark topic as tested/Mastered!
        assertNotEquals("Mastered", repo.topicProgress("pronouns").status)

        // Honest TestDaF risk: even with strong Lesen, missing Hören/Schreiben/Sprechen => NOT Low exam readiness risk & forecast refuses!
        repo.saveTestDaFAssessment(
            TestDaFAssessmentRecord(
                id = "lesen-only",
                skill = "Lesen",
                evidenceType = EvidenceReliability.EXAM_DIAGNOSTIC,
                score = 18.0,
                maxScore = 20.0,
                tdnLevel = "TDN5",
                difficulty = "TestDaF",
                assessedAt = clock,
                day = today.toString(),
            ),
        )
        val catalog = loadGrammarCatalog(ctx)
        val readings = repo.userReadings() + OfflineReadings.passages(ctx)
        val an = repo.computeAnalytics(AnalyticsWindow.LAST_30, readings, catalog.lessons, catalog.guides)
        val mc = repo.computeMissionControl(an, readings)
        assertEquals(RiskLevel.UNKNOWN, mc.risk.examReadinessRisk.level)
        assertFalse(mc.forecast.sufficient)
        assertEquals(1, mc.risk.dataQuality.evaluatedSkillsCount)

        // Alert snooze suppresses alert until snooze date
        repo.snoozeAlert("exam:missing-evidence:Hören, Schreiben, Sprechen", today.plusDays(3))
        val states = repo.alertStatesWithSnooze()
        val alerts = generateLearningAlerts(
            an, mc,
            states.mapValues { it.value.first to it.value.second },
            today,
            snoozedUntilByFp = states.mapValues { it.value.third },
        )
        assertTrue(alerts.none { it.fingerprint == "exam:missing-evidence:Hören, Schreiben, Sprechen" })
    }
}
