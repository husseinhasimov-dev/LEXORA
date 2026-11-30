package org.lexora.study

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

class DailyPlannerTest {

    private fun loadBundledSyllabus(): List<SyllabusDay> {
        val f = listOf(
            File("app/src/main/assets/syllabus-190-days.json"),
            File("src/main/assets/syllabus-190-days.json"),
        ).first { it.exists() }
        return parseReferenceSyllabus(f.readText(Charsets.UTF_8))
    }

    private fun sampleLessons(): List<Lesson> = listOf(
        Lesson("pronouns", "A1", "Personal pronouns", "", "exp", "eg", "err", emptyList()),
        Lesson("sein", "A1", "Sein and haben", "pronouns", "exp", "eg", "err", emptyList()),
        Lesson("present", "A1", "Present tense", "pronouns", "exp", "eg", "err", emptyList()),
        Lesson("modals", "A2", "Modal verbs", "", "exp", "eg", "err", emptyList()),
        Lesson("dative", "A2", "Dative", "", "exp", "eg", "err", emptyList()),
        Lesson("temporal_clauses", "B1", "Temporal clauses", "", "exp", "eg", "err", emptyList()),
        Lesson("testdaf_reading_syntax", "B2", "TestDaF reading cohesion", "", "exp", "eg", "err", emptyList()),
    )

    private fun sampleReadings(): List<Reading> = listOf(
        Reading("market", "Der letzte Einkauf", "A1", "Everyday life", "Text\n\nPage 2", listOf(AcademyQuestion("Detail", "Q", "A", listOf("B"), "why")), emptyMap()),
        Reading("campus", "Ein Raum", "A2", "University and education", "Text\n\nPage 2", listOf(AcademyQuestion("Detail", "Q", "A", listOf("B"), "why")), emptyMap()),
        Reading("testdaf_seminar", "Lesestrategien", "B2", "TestDaF-oriented academic themes", "Text\n\nPage 2", listOf(AcademyQuestion("Detail", "Q", "A", listOf("B"), "why")), emptyMap()),
    )

    @Test
    fun referenceSyllabusHas190DaysWith163StudyDaysAnd27TemplateRestDays() {
        val syl = loadBundledSyllabus()
        assertEquals(190, syl.size)
        assertEquals(163, syl.count { !it.isRestTemplate })
        assertEquals(27, syl.count { it.isRestTemplate })
        assertEquals(1, syl.first().dayIndex)
        assertEquals(190, syl.last().dayIndex)
        assertEquals("reassessment", syl.last().mappingType)
    }

    @Test
    fun calendarMappingHandlesLeapYearRestDaysAndDynamicExamHorizon() {
        // 2028 is a leap year (includes Feb 29, 2028 = Tuesday)
        val start = LocalDate.of(2028, 2, 26) // Saturday (rest day)
        val leapDay = LocalDate.of(2028, 2, 29) // Tuesday
        val restSat = setOf(DayOfWeek.SATURDAY)
        // Sat(rest), Sun(1), Mon(2), Tue Feb 29(3) => exactly 3 study days!
        assertEquals(3, countStudyDaysInclusive(start, leapDay, restSat))

        val syl = loadBundledSyllabus()
        val cfg = PlannerConfig(
            studyStartDate = start,
            examDate = LocalDate.of(2028, 8, 15),
            selfRatedStage = "A1",
            restWeekdays = restSat,
            weeklyTargetHours = 30.0,
        )
        val restPlan = generateDailyPlan(start, cfg, syl, sampleLessons(), sampleReadings(), PlannerInputs(dueFsrsCount = 12))
        assertTrue(restPlan.isRest)
        assertEquals(0, restPlan.availableMinutes)
        assertEquals(0, restPlan.newVocabTarget)
        assertTrue(restPlan.requiredTasks.isEmpty())
        assertTrue(restPlan.tasks.all { it.isOptional })

        val leapPlan = generateDailyPlan(leapDay, cfg, syl, sampleLessons(), sampleReadings(), PlannerInputs(dueFsrsCount = 10))
        assertFalse(leapPlan.isRest)
        assertEquals(300, leapPlan.availableMinutes)
        assertEquals(65, leapPlan.vocabMinutes)
        assertEquals(75, leapPlan.grammarMinutes)
        assertEquals(85, leapPlan.readingMinutes)
        assertEquals(20, leapPlan.reviewMinutes)
        assertEquals(55, leapPlan.externalMinutes)

        // Shorter exam horizon dynamically recalculates pacing without assuming 190 days
        val shortCfg = cfg.copy(examDate = start.plusDays(45))
        val shortPlan = generateDailyPlan(start.plusDays(10), shortCfg, syl, sampleLessons(), sampleReadings(), PlannerInputs())
        assertTrue(shortPlan.rationale.contains("Horizon note:"))
    }

    @Test
    fun variableDurationsAppOnlyWarningAndLowEnergyMinimumViableDay() {
        val m60 = allocateDailyMinutes(60, isRest = false, EnergyLevel.NORMAL, includeExternal = true)
        assertEquals(60, m60.totalMinutes)
        assertEquals(15, m60.vocabMinutes)
        assertEquals(20, m60.grammarMinutes)
        assertEquals(20, m60.readingMinutes)
        assertEquals(5, m60.reviewMinutes)

        val m150 = allocateDailyMinutes(150, isRest = false, EnergyLevel.NORMAL, includeExternal = true)
        assertEquals(150, m150.totalMinutes)
        assertEquals(45, m150.vocabMinutes)
        assertEquals(45, m150.grammarMinutes)
        assertEquals(50, m150.readingMinutes)
        assertEquals(10, m150.reviewMinutes)

        val appOnly300 = allocateDailyMinutes(300, isRest = false, EnergyLevel.NORMAL, includeExternal = false)
        assertEquals(300, appOnly300.totalMinutes)
        assertEquals(0, appOnly300.externalMinutes)
        assertTrue(appOnly300.externalWarning.contains("untrained"))

        val lowEnergy = allocateDailyMinutes(300, isRest = false, EnergyLevel.LOW, includeExternal = true)
        assertTrue(lowEnergy.totalMinutes in 20..40)
        assertEquals(0, lowEnergy.externalMinutes)
    }

    @Test
    fun adaptiveNewWordAlgorithmRespondsToRetentionBacklogConsentAndManualTarget() {
        val baseCfg = PlannerConfig(studyStartDate = LocalDate.of(2026, 11, 30), vocabTargetMode = VocabTargetMode.AUTO)

        // Low 7-day recall (<75%) -> ~20% reduction
        val lowRecall = computeAdaptiveNewVocabTarget(20, baseCfg, PlannerInputs(vocab7DayRecallPct = 68), false, 150)
        assertEquals(16, lowRecall.target)
        assertEquals(0, lowRecall.offeredBonus)

        // Heavy FSRS backlog (>1.5x typical) -> ~25% reduction
        val highBacklog = computeAdaptiveNewVocabTarget(20, baseCfg, PlannerInputs(dueFsrsCount = 45, typicalDailyReviews = 20), false, 150)
        assertEquals(15, highBacklog.target)

        // High recall (>=88%) + low backlog + 5+ active days -> offers +3 with user consent (not silently added!)
        val strong = computeAdaptiveNewVocabTarget(20, baseCfg, PlannerInputs(vocab7DayRecallPct = 92, dueFsrsCount = 8, activeDaysLast7 = 6), false, 150)
        assertEquals(20, strong.target)
        assertEquals(3, strong.offeredBonus)

        // Manual target of 35/day is respected exactly
        val manualCfg = baseCfg.copy(vocabTargetMode = VocabTargetMode.MANUAL, manualNewVocabTarget = 35)
        val manual = computeAdaptiveNewVocabTarget(20, manualCfg, PlannerInputs(dueFsrsCount = 40), false, 180)
        assertEquals(35, manual.target)
        assertTrue(manual.reasons.any { it.contains("Advisory") })
    }

    @Test
    fun missedDayPreservesHistoryCreatesBoundedCatchUpAndKeepsUserOverrides() {
        val syl = loadBundledSyllabus()
        val start = LocalDate.of(2026, 11, 30)
        val cfg = PlannerConfig(studyStartDate = start, weeklyTargetHours = 12.0, restWeekdays = setOf(DayOfWeek.SATURDAY))

        val day1 = generateDailyPlan(start, cfg, syl, sampleLessons(), sampleReadings(), PlannerInputs())
        val missedDay1 = day1.copy(missed = true, tasks = day1.tasks.map { it.copy(status = "missed") })
        // Regenerating a missed day must NOT silently mark it complete or overwrite missed flag
        val regenMissed = generateDailyPlan(start, cfg, syl, sampleLessons(), sampleReadings(), PlannerInputs(), existing = missedDay1)
        assertTrue(regenMissed.missed)

        // Next day receives bounded catch-up (+10..+30 min max, NOT doubling tomorrow!)
        val day2Base = generateDailyPlan(start.plusDays(1), cfg, syl, sampleLessons(), sampleReadings(), PlannerInputs())
        val day2CatchUp = generateDailyPlan(
            start.plusDays(1),
            cfg,
            syl,
            sampleLessons(),
            sampleReadings(),
            PlannerInputs(missedCatchUpSlots = 2, missedGrammarTopicIds = listOf("pronouns")),
        )
        assertTrue(day2CatchUp.availableMinutes - day2Base.availableMinutes in 10..30)
        assertTrue(day2CatchUp.rationale.contains("Bounded catch-up"))

        // Locked manual override and already-completed task survive plan regeneration
        val withOverride = day2Base.copy(
            newVocabTarget = 35,
            lockedFields = setOf("vocab"),
            tasks = day2Base.tasks.mapIndexed { i, t -> if (i == 0) t.copy(status = "completed", completedAt = 999L) else t },
        )
        val regenerated = generateDailyPlan(start.plusDays(1), cfg, syl, sampleLessons(), sampleReadings(), PlannerInputs(), existing = withOverride)
        assertEquals(35, regenerated.newVocabTarget)
        assertEquals("completed", regenerated.tasks.first().status)
    }

    @Test
    fun grammarAlternativeAnswersAreAcceptedDeterministically() {
        val q = AcademyQuestion(
            type = "Grammar transformation",
            text = "Rewrite with obwohl",
            key = "Obwohl es kalt war, gingen wir spazieren",
            distractors = emptyList(),
            why = "Both main-first and subordinate-first orders are grammatically valid.",
            alternatives = listOf("Wir gingen spazieren, obwohl es kalt war"),
        )
        assertTrue(q.accepts("Obwohl es kalt war, gingen wir spazieren."))
        assertTrue(q.accepts("  wir gingen spazieren, obwohl es kalt war  "))
        assertFalse(q.accepts("Obwohl es war kalt, gingen wir spazieren"))
    }
}
