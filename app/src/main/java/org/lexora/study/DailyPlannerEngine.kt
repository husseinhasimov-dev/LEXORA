package org.lexora.study

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class EnergyLevel(val code: String, val label: String) {
    LOW("LOW", "Low energy (Minimum Viable Day)"),
    NORMAL("NORMAL", "Normal energy"),
    HIGH("HIGH", "High energy");

    companion object {
        fun fromCode(code: String): EnergyLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.label == code } ?: NORMAL
    }
}

enum class VocabTargetMode(val code: String, val label: String) {
    AUTO("AUTO", "Adaptive (Auto)"),
    MANUAL("MANUAL", "Manual target");

    companion object {
        fun fromCode(code: String): VocabTargetMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.label == code } ?: AUTO
    }
}

data class PlannerConfig(
    val studyStartDate: LocalDate,
    val examDate: LocalDate? = null,
    val selfRatedStage: String = "A1",
    val restWeekdays: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY),
    val weeklyTargetHours: Double = 15.0,
    val weekdayMinutes: Map<DayOfWeek, Int> = emptyMap(),
    val obligationsNote: String = "",
    val sessionLengthMinutes: Int = 45,
    val breakMinutes: Int = 10,
    val energyLevel: EnergyLevel = EnergyLevel.NORMAL,
    val vocabTargetMode: VocabTargetMode = VocabTargetMode.AUTO,
    val manualNewVocabTarget: Int = 20,
    val vocabMinBound: Int = 0,
    val vocabMaxBound: Int = 50,
    val preferredReadingLevel: String = "Auto",
    val preferredReadingTopic: String = "Auto",
    val familiarGrammarIds: Set<String> = emptySet(),
    val includeExternalExamSkills: Boolean = true,
    val onboardingDone: Boolean = false,
) {
    fun studyDaysPerWeek(): Int = (7 - restWeekdays.size).coerceAtLeast(1)

    fun availableMinutesFor(dayOfWeek: DayOfWeek): Int {
        if (dayOfWeek in restWeekdays) return 0
        weekdayMinutes[dayOfWeek]?.let { return it.coerceIn(0, 600) }
        val totalWeeklyMinutes = (weeklyTargetHours * 60.0).roundToInt().coerceIn(30, 3600)
        return (totalWeeklyMinutes / studyDaysPerWeek()).coerceIn(15, 600)
    }

    fun daysUntilExam(today: LocalDate): Long? = examDate?.let { ChronoUnit.DAYS.between(today, it) }
}

data class SyllabusDay(
    val dayIndex: Int,
    val studyDayNumber: Int?,
    val week: Int,
    val weekTitle: String,
    val weeklyEmphasis: String,
    val templateWeekday: String,
    val isRestTemplate: Boolean,
    val stage: String,
    val cefrLevel: String,
    val grammarTitle: String,
    val grammarTopicId: String,
    val mappingType: String,
    val readingTheme: String,
    val readingTopic: String,
    val readingLengthBand: String,
    val suggestedNewWords: Int,
    val comprehensionTarget: Int,
    val isWeeklyCheckpoint: Boolean,
    val externalSkill: String,
    val notes: String,
    val weekTopicIds: List<String> = emptyList(),
)

data class MinuteBreakdown(
    val totalMinutes: Int,
    val vocabMinutes: Int,
    val grammarMinutes: Int,
    val readingMinutes: Int,
    val reviewMinutes: Int,
    val externalMinutes: Int,
    val breakCount: Int,
    val externalWarning: String = "",
)

data class DailyPlanTask(
    val id: String,
    val planDay: String,
    val sortOrder: Int,
    val skill: String,
    val title: String,
    val subtitle: String,
    val contentId: String = "",
    val contentVersion: Int = 1,
    val targetCount: Int = 1,
    val plannedMinutes: Int = 15,
    val status: String = "pending", // pending, completed, skipped, missed
    val locked: Boolean = false,
    val isOptional: Boolean = false,
    val isExternal: Boolean = false,
    val evidenceType: String = "activity record",
    val activeMs: Long? = null,
    val scoreNum: Int? = null,
    val scoreDen: Int? = null,
    val completedAt: Long? = null,
    val route: String = "",
)

data class DailyPlanRecord(
    val day: String,
    val planId: String,
    val version: Int = 1,
    val weekday: String,
    val isRest: Boolean,
    val availableMinutes: Int,
    val energy: EnergyLevel,
    val syllabusDay: Int?,
    val grammarTopicId: String,
    val grammarTitle: String,
    val grammarMappingNote: String = "",
    val grammarReviewIds: List<String> = emptyList(),
    val newVocabTarget: Int,
    val offeredBonusWords: Int = 0,
    val dueFsrsCount: Int,
    val readingPassageId: String,
    val readingPassageTitle: String = "",
    val readingLevel: String,
    val readingTopic: String,
    val readingLength: String,
    val readingQuestionTarget: Int,
    val vocabMinutes: Int,
    val grammarMinutes: Int,
    val readingMinutes: Int,
    val reviewMinutes: Int,
    val externalMinutes: Int,
    val externalTasks: List<String> = emptyList(),
    val source: String = "auto", // auto or manual
    val lockedFields: Set<String> = emptySet(),
    val rationale: String = "",
    val missed: Boolean = false,
    val tasks: List<DailyPlanTask> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val requiredTasks: List<DailyPlanTask> get() = tasks.filter { !it.isOptional }
    val completedRequiredCount: Int get() = requiredTasks.count { it.status == "completed" }
    val nextActionTask: DailyPlanTask?
        get() = tasks.firstOrNull { !it.isOptional && it.status == "pending" }
            ?: tasks.firstOrNull { it.status == "pending" }
}

data class PlannerInputs(
    val dueFsrsCount: Int = 0,
    val typicalDailyReviews: Int = 20,
    val vocab7DayRecallPct: Int? = null,
    val activeDaysLast7: Int = 0,
    val inboxCount: Int = 0,
    val weakGrammarIds: List<String> = emptyList(),
    val dueGrammarRecallIds: List<String> = emptyList(),
    val missedCatchUpSlots: Int = 0,
    val missedGrammarTopicIds: List<String> = emptyList(),
)

fun parseReferenceSyllabus(rawJson: String): List<SyllabusDay> {
    val root = JSONObject(rawJson)
    val arr = root.getJSONArray("days")
    return List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        val wkArr = o.optJSONArray("weekTopicIds")
        val wkTopics = if (wkArr != null) List(wkArr.length()) { wkArr.getString(it) } else emptyList()
        SyllabusDay(
            dayIndex = o.getInt("dayIndex"),
            studyDayNumber = if (o.isNull("studyDayNumber")) null else o.getInt("studyDayNumber"),
            week = o.getInt("week"),
            weekTitle = o.getString("weekTitle"),
            weeklyEmphasis = o.optString("weeklyEmphasis"),
            templateWeekday = o.getString("templateWeekday"),
            isRestTemplate = o.getBoolean("isRestTemplate"),
            stage = o.getString("stage"),
            cefrLevel = o.getString("cefrLevel"),
            grammarTitle = o.getString("grammarTitle"),
            grammarTopicId = o.optString("grammarTopicId"),
            mappingType = o.optString("mappingType", "direct"),
            readingTheme = o.optString("readingTheme"),
            readingTopic = o.optString("readingTopic", "Everyday life"),
            readingLengthBand = o.optString("readingLengthBand", "Short"),
            suggestedNewWords = o.getInt("suggestedNewWords"),
            comprehensionTarget = o.optInt("comprehensionTarget", 5),
            isWeeklyCheckpoint = o.optBoolean("isWeeklyCheckpoint", false),
            externalSkill = o.optString("externalSkill"),
            notes = o.optString("notes"),
            weekTopicIds = wkTopics,
        )
    }
}

fun loadReferenceSyllabus(context: Context): List<SyllabusDay> =
    parseReferenceSyllabus(context.assets.open("syllabus-190-days.json").bufferedReader().use { it.readText() })

/**
 * Counts non-rest study days from [start] (inclusive) to [target] (inclusive).
 * Returns 0 if [target] is before [start] or if [target] itself is a rest day and no study days elapsed.
 * Leap years and calendar boundaries are handled strictly via java.time.LocalDate.
 */
fun countStudyDaysInclusive(start: LocalDate, target: LocalDate, restWeekdays: Set<DayOfWeek>): Int {
    if (target.isBefore(start)) return 0
    val totalDays = ChronoUnit.DAYS.between(start, target) + 1L
    val fullWeeks = totalDays / 7L
    val remainder = (totalDays % 7L).toInt()
    val studyPerWeek = (7 - restWeekdays.size).coerceAtLeast(0)
    var count = (fullWeeks * studyPerWeek).toInt()
    val remStart = start.plusDays(fullWeeks * 7L)
    for (i in 0 until remainder) {
        if (remStart.plusDays(i.toLong()).dayOfWeek !in restWeekdays) count++
    }
    return count
}

/**
 * Computes deterministic, proportional minute allocations for any study duration.
 * Exact anchor templates:
 * - Rest day: 0 compulsory minutes
 * - Low energy: Minimum Viable Day (20–40 min)
 * - 60m day: 15m vocab/review + 20m grammar + 20m reading + 5m quick log
 * - 150m day: 45m vocab + 45m grammar + 50m reading + 10m review (or splits optional external if enabled & >=180m)
 * - 300m day (with external): 65m vocab + 75m grammar + 85m reading + 20m review + 55m optional external = 300m
 * - 300m day (app-only): 85m vocab + 90m grammar + 100m reading + 25m review = 300m + warning
 */
fun allocateDailyMinutes(
    availableMinutes: Int,
    isRest: Boolean,
    energy: EnergyLevel,
    includeExternal: Boolean,
    sessionLengthMinutes: Int = 45,
): MinuteBreakdown {
    if (isRest || availableMinutes <= 0) {
        return MinuteBreakdown(0, 0, 0, 0, 0, 0, 0)
    }

    val effectiveMinutes = when (energy) {
        EnergyLevel.LOW -> availableMinutes.coerceAtMost(40).coerceAtLeast(20.coerceAtMost(availableMinutes))
        EnergyLevel.HIGH -> availableMinutes
        EnergyLevel.NORMAL -> availableMinutes
    }

    val warning = if (!includeExternal) {
        "App-only mode active: official Digital TestDaF Hören, Schreiben, and Sprechen remain untrained inside LEXORA."
    } else ""

    if (energy == EnergyLevel.LOW) {
        val vocab = (effectiveMinutes * 0.35).roundToInt().coerceAtLeast(5)
        val grammar = (effectiveMinutes * 0.30).roundToInt().coerceAtLeast(5)
        val review = (effectiveMinutes * 0.10).roundToInt().coerceAtLeast(2)
        val reading = (effectiveMinutes - vocab - grammar - review).coerceAtLeast(5)
        return MinuteBreakdown(vocab + grammar + reading + review, vocab, grammar, reading, review, 0, 0, warning)
    }

    // Exact spec anchors
    if (effectiveMinutes == 300) {
        val breaks = (300 / sessionLengthMinutes.coerceIn(20, 90) - 1).coerceAtLeast(1)
        return if (includeExternal) {
            MinuteBreakdown(300, 65, 75, 85, 20, 55, breaks, "")
        } else {
            MinuteBreakdown(300, 85, 90, 100, 25, 0, breaks, warning)
        }
    }
    if (effectiveMinutes == 150) {
        val breaks = (150 / sessionLengthMinutes.coerceIn(20, 90) - 1).coerceAtLeast(1)
        return MinuteBreakdown(150, 45, 45, 50, 10, 0, breaks, if (!includeExternal) warning else "")
    }
    if (effectiveMinutes == 60) {
        return MinuteBreakdown(60, 15, 20, 20, 5, 0, 1, if (!includeExternal) warning else "")
    }

    val extShare = if (includeExternal && effectiveMinutes >= 180) {
        ((effectiveMinutes / 300.0) * 55.0).roundToInt().coerceIn(20, (effectiveMinutes * 0.20).roundToInt())
    } else 0
    val inApp = (effectiveMinutes - extShare).coerceAtLeast(15)
    val review = (inApp * 0.08).roundToInt().coerceIn(5, 25).coerceAtMost(inApp / 4)
    val core = inApp - review
    val vocab = (core * 0.28).roundToInt().coerceAtLeast(5)
    val grammar = (core * 0.33).roundToInt().coerceAtLeast(5)
    val reading = (core - vocab - grammar).coerceAtLeast(5)
    val total = vocab + grammar + reading + review + extShare
    val breaks = (total / sessionLengthMinutes.coerceIn(20, 90) - 1).coerceAtLeast(0)
    return MinuteBreakdown(total, vocab, grammar, reading, review, extShare, breaks, warning)
}

data class VocabTargetDecision(
    val target: Int,
    val offeredBonus: Int,
    val reasons: List<String>,
)

/**
 * Deterministic adaptive new-vocabulary count calculation.
 * Never pre-fills a hardcoded list of word names; returns ONLY target count + explainable rationale.
 */
fun computeAdaptiveNewVocabTarget(
    stageBaseCount: Int,
    config: PlannerConfig,
    inputs: PlannerInputs,
    isRest: Boolean,
    availableMinutes: Int,
): VocabTargetDecision {
    if (isRest || availableMinutes <= 0) {
        return VocabTargetDecision(0, 0, listOf("Rest day: 0 compulsory new words; overdue FSRS reviews are optional."))
    }
    val reasons = mutableListOf<String>()
    if (config.vocabTargetMode == VocabTargetMode.MANUAL) {
        val manual = config.manualNewVocabTarget.coerceIn(0, 50)
        reasons += "Manual daily new-word target set by learner ($manual words)."
        if (inputs.dueFsrsCount > (inputs.typicalDailyReviews * 1.5).coerceAtLeast(25.0)) {
            reasons += "Advisory: ${inputs.dueFsrsCount} FSRS reviews are due — clear reviews before adding all $manual new words."
        }
        return VocabTargetDecision(manual, 0, reasons)
    }

    var target = stageBaseCount.toDouble()
    reasons += "Stage baseline: $stageBaseCount new words."

    // Scale gently if study time is very short
    if (availableMinutes < 60) {
        target *= 0.55
        reasons += "Short study window ($availableMinutes min): trimmed new intake to protect reviews and reading."
    } else if (availableMinutes < 120) {
        target *= 0.80
    }

    // 7-day retention guard (<75% -> -20%)
    if (inputs.vocab7DayRecallPct != null && inputs.vocab7DayRecallPct < 75) {
        target *= 0.80
        reasons += "7-day recall is ${inputs.vocab7DayRecallPct}% (<75%): reduced new words by ~20% to stabilize retention."
    }

    // FSRS backlog guard (>1.5x typical daily reviews -> -25%)
    val backlogThreshold = (inputs.typicalDailyReviews * 1.5).coerceAtLeast(25.0)
    if (inputs.dueFsrsCount > backlogThreshold) {
        target *= 0.75
        reasons += "Due FSRS backlog (${inputs.dueFsrsCount} cards) exceeds 1.5× typical pace: reduced new words by ~25%."
    }

    // Low energy cap (Minimum Viable Day)
    if (config.energyLevel == EnergyLevel.LOW) {
        target = minOf(target, 5.0)
        reasons += "Low energy mode: capped new vocabulary at 5 words for an attainable minimum viable day."
    }

    var offeredBonus = 0
    if (
        config.energyLevel != EnergyLevel.LOW &&
        inputs.vocab7DayRecallPct != null && inputs.vocab7DayRecallPct >= 88 &&
        inputs.dueFsrsCount <= 15 &&
        inputs.activeDaysLast7 >= 5
    ) {
        offeredBonus = 3
        reasons += "Strong 7-day recall (${inputs.vocab7DayRecallPct}%), low backlog, and steady completion: optional +3 new words available with your consent."
    }

    val clamped = target.roundToInt().coerceIn(config.vocabMinBound.coerceIn(0, 50), config.vocabMaxBound.coerceIn(0, 50))
    return VocabTargetDecision(clamped, offeredBonus, reasons)
}

internal fun stageStartStudyDayOffset(stage: String): Int = when (stage) {
    "A2" -> 12   // Starts at Week 3 (A2 launch)
    "B1" -> 60   // Starts at Week 11 (B1 temporal relationships)
    "B2" -> 102  // Starts at Week 18 (B2 nominal & passive density)
    else -> 0    // Starts at Week 1 (A1 reset I)
}

/**
 * Generates an authoritative, explainable DailyPlanRecord for any calendar [date].
 * Preserves existing manual edits and completed task states when [existing] is supplied.
 */
internal fun generateDailyPlan(
    date: LocalDate,
    config: PlannerConfig,
    syllabus: List<SyllabusDay>,
    lessons: List<Lesson>,
    readings: List<Reading>,
    inputs: PlannerInputs,
    existing: DailyPlanRecord? = null,
    nowMs: Long = System.currentTimeMillis(),
): DailyPlanRecord {
    val dayStr = date.toString()
    val weekdayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)

    // Preserve a day explicitly marked missed
    if (existing != null && existing.missed) return existing

    val isRest = date.dayOfWeek in config.restWeekdays
    val baseMinutes = config.availableMinutesFor(date.dayOfWeek)
    // Bounded catch-up when missed days exist: at most +15% capped at +30m, never on rest or low energy
    val catchUpExtra = if (!isRest && config.energyLevel != EnergyLevel.LOW && inputs.missedCatchUpSlots > 0) {
        (baseMinutes * 0.15).roundToInt().coerceIn(10, 30)
    } else 0
    val availableMinutes = if (isRest) 0 else (baseMinutes + catchUpExtra).coerceAtMost(600)

    val breakdown = allocateDailyMinutes(
        availableMinutes = availableMinutes,
        isRest = isRest,
        energy = config.energyLevel,
        includeExternal = config.includeExternalExamSkills,
        sessionLengthMinutes = config.sessionLengthMinutes,
    )

    val studyDays = syllabus.filter { !it.isRestTemplate }
    val studyDayNumber = countStudyDaysInclusive(config.studyStartDate, date, config.restWeekdays)
    val stageOffset = stageStartStudyDayOffset(config.selfRatedStage)

    // Pace compression note if an exam date exists with fewer study days than remaining syllabus
    val examStudyDays = config.examDate?.let { exam ->
        if (!exam.isBefore(config.studyStartDate)) countStudyDaysInclusive(config.studyStartDate, exam, config.restWeekdays) else 0
    }
    val remainingSyllabusLength = (studyDays.size - stageOffset).coerceAtLeast(1)
    val paceRatio = if (examStudyDays != null && examStudyDays in 1 until remainingSyllabusLength) {
        remainingSyllabusLength.toDouble() / examStudyDays.toDouble()
    } else 1.0

    val mappedSyllabus: SyllabusDay? = if (isRest || studyDays.isEmpty()) {
        null
    } else if (studyDayNumber <= 0) {
        studyDays[stageOffset.coerceIn(studyDays.indices)]
    } else {
        val rawIdx = stageOffset + ((studyDayNumber - 1) * paceRatio).toInt()
        if (rawIdx < studyDays.size) studyDays[rawIdx] else studyDays.last()
    }

    val reasons = mutableListOf<String>()
    if (isRest) {
        reasons += "$weekdayName is configured as a rest day — zero compulsory work and no streak penalty."
    } else {
        reasons += "Mapped to ${date} ($weekdayName) · Study Day #$studyDayNumber from start date ${config.studyStartDate}."
        if (mappedSyllabus != null) {
            reasons += "Reference Week ${mappedSyllabus.week} (${mappedSyllabus.weekTitle}): ${mappedSyllabus.grammarTitle}."
        }
        if (paceRatio > 1.05 && config.examDate != null) {
            reasons += "Horizon note: ${examStudyDays} study days remain until ${config.examDate} vs $remainingSyllabusLength template study days (pace ${String.format(Locale.ENGLISH, "%.2f", paceRatio)}×) — syllabus milestones are paced to your real calendar, never assuming 190 days."
        }
        if (catchUpExtra > 0) {
            reasons += "Bounded catch-up: +${catchUpExtra} min spread smoothly from ${inputs.missedCatchUpSlots} missed day(s) without overloading tomorrow."
        }
        if (breakdown.externalWarning.isNotEmpty()) {
            reasons += breakdown.externalWarning
        }
    }

    // Resolve grammar topic & honest mapping disclosure
    val lessonById = lessons.associateBy { it.id }
    val rawGrammarId = mappedSyllabus?.grammarTopicId.orEmpty()
    val skippedByFamiliarity = rawGrammarId.isNotEmpty() && rawGrammarId in config.familiarGrammarIds
    val resolvedLesson = when {
        isRest -> null
        skippedByFamiliarity -> lessons.firstOrNull { it.id !in config.familiarGrammarIds && it.level == (mappedSyllabus?.cefrLevel ?: config.selfRatedStage) }
            ?: lessonById[rawGrammarId]
        else -> lessonById[rawGrammarId]
    }
    val grammarTopicId = if ("grammar" in existing?.lockedFields.orEmpty() && existing != null) {
        existing.grammarTopicId
    } else {
        resolvedLesson?.id ?: rawGrammarId
    }
    val grammarTitle = if ("grammar" in existing?.lockedFields.orEmpty() && existing != null) {
        existing.grammarTitle
    } else if (isRest) {
        "Rest day (no required grammar)"
    } else {
        mappedSyllabus?.grammarTitle ?: resolvedLesson?.title ?: "Targeted grammar review"
    }
    val grammarMappingNote = when {
        isRest -> ""
        skippedByFamiliarity -> "Self-reported familiar topic skipped (untested) → showing next ${resolvedLesson?.level ?: ""} topic: ${resolvedLesson?.title.orEmpty()}"
        mappedSyllabus?.mappingType == "cumulative" -> "Weekly cumulative checkpoint drawing mixed questions from Week ${mappedSyllabus.week} topics."
        mappedSyllabus?.mappingType == "applied" && resolvedLesson != null -> "Mapped to related lesson: ${resolvedLesson.title}."
        mappedSyllabus?.mappingType == "reassessment" -> "Day 190 reassessment: review all 4 Digital TestDaF evidence panels and generate next 30-day cycle."
        resolvedLesson == null && rawGrammarId.isNotEmpty() -> "Topic not yet available as a standalone lesson; open Grammar Academy for a recommended replacement."
        else -> ""
    }

    val grammarReviews = (inputs.dueGrammarRecallIds + inputs.weakGrammarIds + inputs.missedGrammarTopicIds)
        .filter { it.isNotBlank() && it != grammarTopicId && it in lessonById }
        .distinct()
        .take(3)
    if (grammarReviews.isNotEmpty() && !isRest) {
        reasons += "Prioritizing ${grammarReviews.size} due/weak grammar review topic(s): ${grammarReviews.mapNotNull { lessonById[it]?.title }.joinToString(", ")}."
    }

    // Adaptive new vocabulary target (ONLY counts, NEVER hardcoded word lists!)
    val stageBaseVocab = mappedSyllabus?.suggestedNewWords ?: when (config.selfRatedStage) {
        "A1" -> 12
        "A2" -> 18
        "B1" -> 24
        else -> 25
    }
    val vocabDecision = computeAdaptiveNewVocabTarget(stageBaseVocab, config, inputs, isRest, availableMinutes)
    reasons += vocabDecision.reasons
    val newVocabTarget = if ("vocab" in existing?.lockedFields.orEmpty() && existing != null) {
        existing.newVocabTarget
    } else {
        vocabDecision.target
    }

    // Select matching real offline Reading passage
    val desiredLevel = if (config.preferredReadingLevel != "Auto") config.preferredReadingLevel
    else mappedSyllabus?.cefrLevel ?: config.selfRatedStage
    val desiredTopic = if (config.preferredReadingTopic != "Auto") config.preferredReadingTopic
    else mappedSyllabus?.readingTopic ?: "Everyday life"
    val desiredLength = mappedSyllabus?.readingLengthBand ?: if (availableMinutes < 90) "Short" else "Medium"

    val pickedReading = if (isRest || readings.isEmpty()) {
        null
    } else {
        val sameLevelTopic = readings.filter { it.level == desiredLevel && it.topic == desiredTopic }
        val sameLevel = readings.filter { it.level == desiredLevel }
        val sameTopic = readings.filter { it.topic == desiredTopic }
        val pool = sameLevelTopic.ifEmpty { sameLevel }.ifEmpty { sameTopic }.ifEmpty { readings }
        val daySeed = (date.toEpochDay().toInt() and 0x7fffffff)
        pool[daySeed % pool.size]
    }
    val readingPassageId = if ("reading" in existing?.lockedFields.orEmpty() && existing != null) {
        existing.readingPassageId
    } else {
        pickedReading?.id.orEmpty()
    }
    val readingTitle = readings.find { it.id == readingPassageId }?.title ?: mappedSyllabus?.readingTheme.orEmpty()
    val readingQTarget = readings.find { it.id == readingPassageId }?.questions?.size?.takeIf { it > 0 }
        ?: mappedSyllabus?.comprehensionTarget ?: 5

    // Optional outside-app TestDaF skill task (never a new in-app teaching module!)
    val externalTasks = if (!isRest && config.includeExternalExamSkills && breakdown.externalMinutes > 0) {
        val skill = mappedSyllabus?.externalSkill?.ifBlank { "Hören" } ?: "Hören"
        listOf("Optional outside-app Digital TestDaF $skill practice (${breakdown.externalMinutes} min) — log score or time in Plan & TestDaF.")
    } else emptyList()

    // Build ordered actionable tasks in exact algorithm priority order:
    // (1) Due FSRS reviews, (2) Weak/due grammar recall, (3) Today's main grammar lesson,
    // (4) Substantive reading + comprehension, (5) New vocabulary intake (count only),
    // (6) Corrections & plan review, (7) Optional external exam-skills slot.
    val existingTasksById = existing?.tasks?.associateBy { it.id }.orEmpty()
    fun preserveTask(task: DailyPlanTask): DailyPlanTask {
        val prev = existingTasksById[task.id] ?: return task
        return if (prev.status == "completed" || prev.locked) {
            task.copy(
                status = prev.status,
                locked = prev.locked,
                activeMs = prev.activeMs,
                scoreNum = prev.scoreNum,
                scoreDen = prev.scoreDen,
                completedAt = prev.completedAt,
            )
        } else task
    }

    val tasks = mutableListOf<DailyPlanTask>()
    var order = 1
    if (isRest) {
        if (inputs.dueFsrsCount > 0) {
            tasks += preserveTask(
                DailyPlanTask(
                    id = "$dayStr:fsrs-opt",
                    planDay = dayStr,
                    sortOrder = order++,
                    skill = "Vocabulary",
                    title = "Optional overdue FSRS review",
                    subtitle = "${inputs.dueFsrsCount} due · 5–15 min light check (no penalty if skipped)",
                    targetCount = inputs.dueFsrsCount.coerceAtMost(20),
                    plannedMinutes = 10,
                    isOptional = true,
                    route = "Vocab:Review",
                ),
            )
        }
        tasks += preserveTask(
            DailyPlanTask(
                id = "$dayStr:rest-review",
                planDay = dayStr,
                sortOrder = order++,
                skill = "Planning",
                title = "Optional weekly plan check-in",
                subtitle = "Review next week's syllabus & rest without losing your streak.",
                targetCount = 1,
                plannedMinutes = 5,
                isOptional = true,
                route = "Plan:Calendar",
            ),
        )
    } else {
        // 1. Due FSRS & overdue items
        if (inputs.dueFsrsCount > 0) {
            val reviewMins = (breakdown.vocabMinutes * 0.55).roundToInt().coerceAtLeast(5)
            tasks += preserveTask(
                DailyPlanTask(
                    id = "$dayStr:fsrs",
                    planDay = dayStr,
                    sortOrder = order++,
                    skill = "Vocabulary",
                    title = "Clear due FSRS reviews (${inputs.dueFsrsCount} due)",
                    subtitle = "Priority #1: protect memory stability before new intake",
                    targetCount = inputs.dueFsrsCount,
                    plannedMinutes = reviewMins,
                    route = "Vocab:Review",
                ),
            )
        }
        // 2. Weakest grammar prerequisites / delayed recall
        if (grammarReviews.isNotEmpty()) {
            val firstRevId = grammarReviews.first()
            val firstTitle = lessonById[firstRevId]?.title ?: firstRevId
            tasks += preserveTask(
                DailyPlanTask(
                    id = "$dayStr:grammar-recall",
                    planDay = dayStr,
                    sortOrder = order++,
                    skill = "Grammar",
                    title = "Spaced grammar recall: $firstTitle",
                    subtitle = "${grammarReviews.size} topic(s) due or needing repair",
                    contentId = firstRevId,
                    targetCount = 1,
                    plannedMinutes = (breakdown.grammarMinutes * 0.30).roundToInt().coerceAtLeast(8),
                    route = "Grammar:Lesson:$firstRevId",
                ),
            )
        }
        // 3. Today's main grammar lesson
        tasks += preserveTask(
            DailyPlanTask(
                id = "$dayStr:grammar-main",
                planDay = dayStr,
                sortOrder = order++,
                skill = "Grammar",
                title = "Grammar: $grammarTitle",
                subtitle = grammarMappingNote.ifBlank { "${resolvedLesson?.level ?: desiredLevel} · Study guide + graded exercises" },
                contentId = grammarTopicId,
                targetCount = 1,
                plannedMinutes = if (grammarReviews.isEmpty()) breakdown.grammarMinutes else (breakdown.grammarMinutes * 0.70).roundToInt().coerceAtLeast(10),
                route = if (grammarTopicId.isNotBlank() && grammarTopicId in lessonById) "Grammar:Lesson:$grammarTopicId" else "Grammar:Hub",
            ),
        )
        // 4. Substantive reading + comprehension
        tasks += preserveTask(
            DailyPlanTask(
                id = "$dayStr:reading",
                planDay = dayStr,
                sortOrder = order++,
                skill = "Reading",
                title = "Reading: ${readingTitle.ifBlank { desiredTopic }}",
                subtitle = "$desiredLevel · $desiredTopic · $desiredLength · $readingQTarget questions",
                contentId = readingPassageId,
                targetCount = 1,
                plannedMinutes = breakdown.readingMinutes,
                route = if (readingPassageId.isNotBlank()) "Reading:Read:$readingPassageId" else "Reading:Builder",
            ),
        )
        // 5. New vocabulary intake (target count ONLY!)
        if (newVocabTarget > 0) {
            val newMins = if (inputs.dueFsrsCount > 0) (breakdown.vocabMinutes * 0.45).roundToInt().coerceAtLeast(5) else breakdown.vocabMinutes
            tasks += preserveTask(
                DailyPlanTask(
                    id = "$dayStr:vocab-new",
                    planDay = dayStr,
                    sortOrder = order++,
                    skill = "Vocabulary",
                    title = "New vocabulary target: $newVocabTarget words",
                    subtitle = "Discover fresh words or draw from Inbox (${inputs.inboxCount} saved) — chosen at session time",
                    targetCount = newVocabTarget,
                    plannedMinutes = newMins,
                    route = "Vocab:Discover",
                ),
            )
        }
        // 6. Error corrections & plan review
        tasks += preserveTask(
            DailyPlanTask(
                id = "$dayStr:review-log",
                planDay = dayStr,
                sortOrder = order++,
                skill = "Review",
                title = "Mistake corrections & daily log",
                subtitle = "Repair missed items & inspect today's progress",
                targetCount = 1,
                plannedMinutes = breakdown.reviewMinutes,
                route = "Vocab:Lab",
            ),
        )
        // 7. Optional outside-app Digital TestDaF exam-skill task
        if (externalTasks.isNotEmpty()) {
            tasks += preserveTask(
                DailyPlanTask(
                    id = "$dayStr:external",
                    planDay = dayStr,
                    sortOrder = order++,
                    skill = mappedSyllabus?.externalSkill?.ifBlank { "Hören" } ?: "Hören",
                    title = "External TestDaF slot: ${mappedSyllabus?.externalSkill?.ifBlank { "Hören" } ?: "Hören"}",
                    subtitle = "Optional outside-app practice (${breakdown.externalMinutes} min) · Log evidence in TestDaF tracker",
                    targetCount = 1,
                    plannedMinutes = breakdown.externalMinutes,
                    isOptional = true,
                    isExternal = true,
                    evidenceType = "self-reported",
                    route = "Plan:TestDaF",
                ),
            )
        }
    }

    return DailyPlanRecord(
        day = dayStr,
        planId = existing?.planId ?: UUID.randomUUID().toString(),
        version = (existing?.version ?: 0) + 1,
        weekday = weekdayName,
        isRest = isRest,
        availableMinutes = breakdown.totalMinutes,
        energy = config.energyLevel,
        syllabusDay = mappedSyllabus?.dayIndex,
        grammarTopicId = grammarTopicId,
        grammarTitle = grammarTitle,
        grammarMappingNote = grammarMappingNote,
        grammarReviewIds = grammarReviews,
        newVocabTarget = newVocabTarget,
        offeredBonusWords = vocabDecision.offeredBonus,
        dueFsrsCount = inputs.dueFsrsCount,
        readingPassageId = readingPassageId,
        readingPassageTitle = readingTitle,
        readingLevel = desiredLevel,
        readingTopic = desiredTopic,
        readingLength = desiredLength,
        readingQuestionTarget = readingQTarget,
        vocabMinutes = breakdown.vocabMinutes,
        grammarMinutes = breakdown.grammarMinutes,
        readingMinutes = breakdown.readingMinutes,
        reviewMinutes = breakdown.reviewMinutes,
        externalMinutes = breakdown.externalMinutes,
        externalTasks = externalTasks,
        source = existing?.source ?: "auto",
        lockedFields = existing?.lockedFields ?: emptySet(),
        rationale = reasons.joinToString("\n• ", prefix = "• "),
        missed = false,
        tasks = tasks,
        createdAt = existing?.createdAt?.takeIf { it > 0L } ?: nowMs,
        updatedAt = nowMs,
    )
}

// ==================== PERSISTENCE & EXPORT/IMPORT ====================

internal fun StudyRepository.loadPlannerConfig(today: LocalDate = LocalDate.parse(day())): PlannerConfig {
    val startStr = pref("focused.plan.startDate")
    val startDate = startStr.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
    val examStr = pref("academy.exam")
    val examDate = examStr.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val stage = pref("focused.plan.stage").takeIf { it in levels } ?: pref("level").takeIf { it in levels } ?: "A1"

    val rawRest = pref("focused.plan.restDays")
    val restWeekdays: Set<DayOfWeek> = if (rawRest.isNotBlank()) {
        if (rawRest == "none") emptySet()
        else rawRest.split(",").mapNotNull { it.toIntOrNull()?.let { n -> runCatching { DayOfWeek.of(n) }.getOrNull() } }.toSet()
    } else {
        val legacyDays = pref("academy.days")
        if (legacyDays.isNotBlank() && legacyDays != "1,2,3,4,5,6,7") {
            val active = if (legacyDays == "rest") emptySet() else legacyDays.split(",").mapNotNull { it.toIntOrNull() }.toSet()
            DayOfWeek.entries.filter { it.value !in active }.toSet()
        } else {
            // Saturday as optional default rest day for fresh setup
            setOf(DayOfWeek.SATURDAY)
        }
    }

    val weeklyHours = pref("focused.plan.weeklyHours").toDoubleOrNull()
        ?: pref("v61.exam.weeklyHours").toDoubleOrNull()
        ?: ((pref("academy.weekly").toIntOrNull() ?: 900) / 60.0)

    val weekdayMap = pref("focused.plan.weekdayMinutes").takeIf { it.isNotBlank() }?.let { raw ->
        runCatching {
            val o = JSONObject(raw)
            DayOfWeek.entries.mapNotNull { dow ->
                if (o.has(dow.value.toString())) dow to o.getInt(dow.value.toString()) else null
            }.toMap()
        }.getOrDefault(emptyMap())
    }.orEmpty()

    val familiar = pref("focused.plan.familiarGrammar").split(",").filter { it.isNotBlank() }.toSet()

    return PlannerConfig(
        studyStartDate = startDate,
        examDate = examDate,
        selfRatedStage = stage,
        restWeekdays = restWeekdays,
        weeklyTargetHours = weeklyHours.coerceIn(1.0, 45.0),
        weekdayMinutes = weekdayMap,
        obligationsNote = pref("focused.plan.obligations"),
        sessionLengthMinutes = pref("focused.plan.sessionLen").toIntOrNull()?.coerceIn(15, 90) ?: 45,
        breakMinutes = pref("focused.plan.breakLen").toIntOrNull()?.coerceIn(5, 30) ?: 10,
        energyLevel = EnergyLevel.fromCode(pref("focused.plan.energy")),
        vocabTargetMode = VocabTargetMode.fromCode(pref("focused.plan.vocabMode")),
        manualNewVocabTarget = pref("focused.plan.manualVocab").toIntOrNull()?.coerceIn(0, 50)
            ?: pref("goal").toIntOrNull()?.coerceIn(0, 50) ?: 20,
        vocabMinBound = pref("focused.plan.vocabMin").toIntOrNull()?.coerceIn(0, 50) ?: 0,
        vocabMaxBound = pref("focused.plan.vocabMax").toIntOrNull()?.coerceIn(1, 50) ?: 50,
        preferredReadingLevel = pref("focused.plan.readLevel").ifBlank { "Auto" },
        preferredReadingTopic = pref("focused.plan.readTopic").ifBlank { "Auto" },
        familiarGrammarIds = familiar,
        includeExternalExamSkills = pref("focused.plan.external") != "false",
        onboardingDone = pref("focused.plan.configured") == "true",
    )
}

internal fun StudyRepository.savePlannerConfig(cfg: PlannerConfig) = db.tx {
    set("focused.plan.startDate", cfg.studyStartDate.toString())
    set("focused.plan.stage", cfg.selfRatedStage)
    set("focused.plan.restDays", if (cfg.restWeekdays.isEmpty()) "none" else cfg.restWeekdays.map { it.value }.sorted().joinToString(","))
    set("focused.plan.weeklyHours", String.format(Locale.ENGLISH, "%.1f", cfg.weeklyTargetHours))
    val wm = JSONObject()
    cfg.weekdayMinutes.forEach { (dow, mins) -> wm.put(dow.value.toString(), mins) }
    set("focused.plan.weekdayMinutes", wm.toString())
    set("focused.plan.obligations", cfg.obligationsNote.trim().take(240))
    set("focused.plan.sessionLen", cfg.sessionLengthMinutes.toString())
    set("focused.plan.breakLen", cfg.breakMinutes.toString())
    set("focused.plan.energy", cfg.energyLevel.code)
    set("focused.plan.vocabMode", cfg.vocabTargetMode.code)
    set("focused.plan.manualVocab", cfg.manualNewVocabTarget.coerceIn(0, 50).toString())
    set("focused.plan.vocabMin", cfg.vocabMinBound.coerceIn(0, 50).toString())
    set("focused.plan.vocabMax", cfg.vocabMaxBound.coerceIn(1, 50).toString())
    set("focused.plan.readLevel", cfg.preferredReadingLevel)
    set("focused.plan.readTopic", cfg.preferredReadingTopic)
    set("focused.plan.familiarGrammar", cfg.familiarGrammarIds.sorted().joinToString(","))
    set("focused.plan.external", cfg.includeExternalExamSkills.toString())
    set("focused.plan.configured", "true")

    // Keep TestDaF Mission Control & legacy Academy schedule prefs in sync without wiping history!
    set("academy.exam", cfg.examDate?.toString().orEmpty())
    set("v61.exam.weeklyHours", String.format(Locale.ENGLISH, "%.1f", cfg.weeklyTargetHours))
    set("academy.weekly", (cfg.weeklyTargetHours * 60.0).roundToInt().coerceIn(30, 3000).toString())
    val activeDays = DayOfWeek.entries.filter { it !in cfg.restWeekdays }.map { it.value }.sorted()
    set("academy.days", if (activeDays.isEmpty()) "rest" else activeDays.joinToString(","))
    if (cfg.vocabTargetMode == VocabTargetMode.MANUAL && cfg.manualNewVocabTarget in 1..500) {
        setDailyGoal(cfg.manualNewVocabTarget)
    }
}

internal fun StudyRepository.saveDailyPlan(plan: DailyPlanRecord) = db.tx {
    db.execSQL(
        """INSERT OR REPLACE INTO daily_plan(
            day, plan_id, version, weekday, is_rest, available_minutes, energy, syllabus_day,
            grammar_topic_id, grammar_title, grammar_review_ids, new_vocab_target, due_fsrs_count,
            reading_passage_id, reading_level, reading_topic, reading_length, reading_q_target,
            vocab_minutes, grammar_minutes, reading_minutes, review_minutes, external_minutes,
            external_tasks, source, locked, rationale, missed, created_at, updated_at
        ) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
        arrayOf(
            plan.day,
            plan.planId,
            plan.version,
            plan.weekday,
            if (plan.isRest) 1 else 0,
            plan.availableMinutes,
            plan.energy.code,
            plan.syllabusDay,
            plan.grammarTopicId,
            plan.grammarTitle,
            JSONArray(plan.grammarReviewIds).toString(),
            plan.newVocabTarget,
            plan.dueFsrsCount,
            plan.readingPassageId,
            plan.readingLevel,
            plan.readingTopic,
            plan.readingLength,
            plan.readingQuestionTarget,
            plan.vocabMinutes,
            plan.grammarMinutes,
            plan.readingMinutes,
            plan.reviewMinutes,
            plan.externalMinutes,
            JSONArray(plan.externalTasks).toString(),
            plan.source,
            JSONArray(plan.lockedFields.toList()).toString(),
            plan.rationale,
            if (plan.missed) 1 else 0,
            plan.createdAt,
            plan.updatedAt,
        ),
    )
    db.delete("daily_plan_task", "plan_day=?", arrayOf(plan.day))
    for (t in plan.tasks) {
        db.execSQL(
            """INSERT OR REPLACE INTO daily_plan_task(
                id, plan_day, sort_order, skill, title, subtitle, content_id, content_version,
                target_count, planned_minutes, status, locked, is_optional, is_external,
                evidence_type, active_ms, score_num, score_den, completed_at, route
            ) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
            arrayOf(
                t.id,
                t.planDay,
                t.sortOrder,
                t.skill,
                t.title,
                t.subtitle,
                t.contentId,
                t.contentVersion,
                t.targetCount,
                t.plannedMinutes,
                t.status,
                if (t.locked) 1 else 0,
                if (t.isOptional) 1 else 0,
                if (t.isExternal) 1 else 0,
                t.evidenceType,
                t.activeMs,
                t.scoreNum,
                t.scoreDen,
                t.completedAt,
                t.route,
            ),
        )
    }
}

internal fun StudyRepository.loadDailyPlan(dayStr: String): DailyPlanRecord? {
    val rows = db.rows("SELECT * FROM daily_plan WHERE day=?", listOf(dayStr)) { c ->
        val tasks = db.rows("SELECT * FROM daily_plan_task WHERE plan_day=? ORDER BY sort_order", listOf(dayStr)) { tc ->
            DailyPlanTask(
                id = tc.getString(0),
                planDay = tc.getString(1),
                sortOrder = tc.getInt(2),
                skill = tc.getString(3),
                title = tc.getString(4),
                subtitle = tc.getString(5),
                contentId = tc.getString(6),
                contentVersion = tc.getInt(7),
                targetCount = tc.getInt(8),
                plannedMinutes = tc.getInt(9),
                status = tc.getString(10),
                locked = tc.getInt(11) != 0,
                isOptional = tc.getInt(12) != 0,
                isExternal = tc.getInt(13) != 0,
                evidenceType = tc.getString(14),
                activeMs = if (tc.isNull(15)) null else tc.getLong(15),
                scoreNum = if (tc.isNull(16)) null else tc.getInt(16),
                scoreDen = if (tc.isNull(17)) null else tc.getInt(17),
                completedAt = if (tc.isNull(18)) null else tc.getLong(18),
                route = tc.getString(19),
            )
        }
        val revArr = runCatching { JSONArray(c.getString(10)) }.getOrDefault(JSONArray())
        val extArr = runCatching { JSONArray(c.getString(23)) }.getOrDefault(JSONArray())
        val lockArr = runCatching { JSONArray(c.getString(25)) }.getOrDefault(JSONArray())
        DailyPlanRecord(
            day = c.getString(0),
            planId = c.getString(1),
            version = c.getInt(2),
            weekday = c.getString(3),
            isRest = c.getInt(4) != 0,
            availableMinutes = c.getInt(5),
            energy = EnergyLevel.fromCode(c.getString(6)),
            syllabusDay = if (c.isNull(7)) null else c.getInt(7),
            grammarTopicId = c.getString(8),
            grammarTitle = c.getString(9),
            grammarReviewIds = List(revArr.length()) { revArr.getString(it) },
            newVocabTarget = c.getInt(11),
            dueFsrsCount = c.getInt(12),
            readingPassageId = c.getString(13),
            readingLevel = c.getString(14),
            readingTopic = c.getString(15),
            readingLength = c.getString(16),
            readingQuestionTarget = c.getInt(17),
            vocabMinutes = c.getInt(18),
            grammarMinutes = c.getInt(19),
            readingMinutes = c.getInt(20),
            reviewMinutes = c.getInt(21),
            externalMinutes = c.getInt(22),
            externalTasks = List(extArr.length()) { extArr.getString(it) },
            source = c.getString(24),
            lockedFields = List(lockArr.length()) { lockArr.getString(it) }.toSet(),
            rationale = c.getString(26),
            missed = c.getInt(27) != 0,
            tasks = tasks,
            createdAt = c.getLong(28),
            updatedAt = c.getLong(29),
        )
    }
    return rows.firstOrNull()
}

internal fun StudyRepository.markPlanDayMissed(dayStr: String) = db.tx {
    db.execSQL("UPDATE daily_plan SET missed=1, updated_at=? WHERE day=?", arrayOf(now(), dayStr))
    db.execSQL(
        "UPDATE daily_plan_task SET status='missed' WHERE plan_day=? AND status='pending' AND is_optional=0",
        arrayOf(dayStr),
    )
}

internal fun StudyRepository.completePlanTask(
    taskId: String,
    activeMs: Long? = null,
    scoreNum: Int? = null,
    scoreDen: Int? = null,
) = db.tx {
    db.execSQL(
        """UPDATE daily_plan_task SET status='completed', active_ms=coalesce(?,active_ms),
            score_num=coalesce(?,score_num), score_den=coalesce(?,score_den), completed_at=? WHERE id=?""",
        arrayOf(activeMs, scoreNum, scoreDen, now(), taskId),
    )
}

internal fun StudyRepository.recentMissedPlanInfo(today: LocalDate): Pair<Int, List<String>> {
    val from = today.minusDays(7).toString()
    val yesterday = today.minusDays(1).toString()
    val rows = db.rows(
        "SELECT day, grammar_topic_id FROM daily_plan WHERE missed=1 AND day BETWEEN ? AND ? ORDER BY day DESC",
        listOf(from, yesterday),
    ) { it.getString(0) to it.getString(1) }
    return rows.size to rows.map { it.second }.filter { it.isNotBlank() }.distinct()
}

internal fun StudyRepository.computePlannerInputs(
    lessons: List<Lesson>,
    today: LocalDate = LocalDate.parse(day()),
): PlannerInputs {
    val due = db.long("SELECT count(*) FROM active_card WHERE due<=?", now().toString()).toInt()
    val weekFrom = today.minusDays(6).toString()
    val todayStr = today.toString()
    val reviews7d = db.long("SELECT count(*) FROM effective_event WHERE kind='review' AND detail='scheduled' AND day BETWEEN ? AND ?", weekFrom, todayStr).toInt()
    val passed7d = db.long("SELECT count(*) FROM effective_event WHERE kind='review' AND detail='scheduled' AND score>=3 AND day BETWEEN ? AND ?", weekFrom, todayStr).toInt()
    val recallPct = if (reviews7d >= 5) (passed7d * 100) / reviews7d else null
    val activeDays7 = db.long(
        "SELECT count(DISTINCT day) FROM (SELECT day FROM effective_event WHERE day BETWEEN ? AND ? UNION SELECT day FROM academy_event WHERE day BETWEEN ? AND ?)",
        weekFrom, todayStr, weekFrom, todayStr,
    ).toInt()
    val typicalDaily = (reviews7d / 7.0).roundToInt().coerceAtLeast(15)
    val inboxCount = db.long("SELECT count(*) FROM academy_inbox WHERE archived=0").toInt()

    val recallStates = grammarRecallStates()
    val dueRecall = recallStates.values
        .filter { !it.skippedDiagnostic && it.nextDueDay.isNotBlank() && it.nextDueDay <= todayStr }
        .map { it.topicId }
    val weakGrammar = lessons.map { it.id to topicProgress(it.id) }
        .filter { (_, p) -> p.status in listOf("Practice Needed", "Needs Review") }
        .sortedByDescending { it.second.errors }
        .map { it.first }
    val (missedCount, missedGrammar) = recentMissedPlanInfo(today)

    return PlannerInputs(
        dueFsrsCount = due,
        typicalDailyReviews = typicalDaily,
        vocab7DayRecallPct = recallPct,
        activeDaysLast7 = activeDays7,
        inboxCount = inboxCount,
        weakGrammarIds = weakGrammar,
        dueGrammarRecallIds = dueRecall,
        missedCatchUpSlots = missedCount,
        missedGrammarTopicIds = missedGrammar,
    )
}

/**
 * Syncs automatic real-activity completion into today's plan tasks (never fabricates completion!).
 */
internal fun StudyRepository.syncPlanTaskCompletions(plan: DailyPlanRecord): DailyPlanRecord {
    val dayStr = plan.day
    val learnedToday = db.long("SELECT count(*) FROM $successDays WHERE firstDay=?", dayStr).toInt()
    val reviewedToday = db.long("SELECT count(*) FROM effective_event WHERE kind='review' AND detail='scheduled' AND day=?", dayStr).toInt()
    val grammarDone = db.rows("SELECT DISTINCT content FROM academy_event WHERE skill='Grammar' AND activity IN ('Practice','Assessment','Delayed review','Lesson','Worksheet answer') AND day=?", listOf(dayStr)) { it.getString(0) }.toSet()
    val readingDone = db.rows("SELECT DISTINCT content FROM academy_event WHERE skill='Reading' AND activity='Comprehension' AND day=?", listOf(dayStr)) { it.getString(0) }.toSet()

    var changed = false
    val updated = plan.tasks.map { t ->
        if (t.status == "completed" || t.status == "missed") t
        else {
            val done = when {
                t.id.endsWith(":fsrs") && plan.dueFsrsCount == 0 && reviewedToday > 0 -> true
                t.id.endsWith(":vocab-new") && t.targetCount > 0 && learnedToday >= t.targetCount -> true
                t.id.endsWith(":grammar-main") && (t.contentId in grammarDone || grammarDone.isNotEmpty()) -> true
                t.id.endsWith(":grammar-recall") && t.contentId in grammarDone -> true
                t.id.endsWith(":reading") && (t.contentId in readingDone || readingDone.isNotEmpty()) -> true
                else -> false
            }
            if (done) {
                changed = true
                t.copy(status = "completed", completedAt = now())
            } else t
        }
    }
    return if (changed) {
        val next = plan.copy(tasks = updated, updatedAt = now())
        saveDailyPlan(next)
        next
    } else plan
}

internal fun StudyRepository.getOrBuildDailyPlan(
    date: LocalDate,
    syllabus: List<SyllabusDay>,
    lessons: List<Lesson>,
    readings: List<Reading>,
    persist: Boolean = true,
): DailyPlanRecord {
    val today = LocalDate.parse(day())
    val cfg = loadPlannerConfig(today)
    val existing = loadDailyPlan(date.toString())
    val inputs = computePlannerInputs(lessons, today)
    val built = if (existing != null && existing.missed) {
        existing
    } else if (existing != null && existing.source == "manual") {
        // Respect manual edits while refreshing live due count & reading title
        val rt = readings.find { it.id == existing.readingPassageId }?.title ?: existing.readingPassageTitle
        existing.copy(dueFsrsCount = inputs.dueFsrsCount, readingPassageTitle = rt)
    } else {
        generateDailyPlan(date, cfg, syllabus, lessons, readings, inputs, existing, now())
    }
    val synced = if (date == today) syncPlanTaskCompletions(built) else built
    if (persist && (existing == null || date == today)) {
        saveDailyPlan(synced)
    }
    return synced
}

fun exportPlansJson(config: PlannerConfig, plans: List<DailyPlanRecord>): String {
    val root = JSONObject()
        .put("format", "lexora-plan-v1")
        .put("studyStartDate", config.studyStartDate.toString())
        .put("examDate", config.examDate?.toString().orEmpty())
        .put("selfRatedStage", config.selfRatedStage)
        .put("weeklyTargetHours", config.weeklyTargetHours)
        .put("restWeekdays", JSONArray(config.restWeekdays.map { it.value }.sorted()))
        .put("includeExternalExamSkills", config.includeExternalExamSkills)
    val arr = JSONArray()
    for (p in plans) {
        arr.put(
            JSONObject()
                .put("day", p.day)
                .put("weekday", p.weekday)
                .put("isRest", p.isRest)
                .put("availableMinutes", p.availableMinutes)
                .put("grammarTopicId", p.grammarTopicId)
                .put("grammarTitle", p.grammarTitle)
                .put("newVocabTarget", p.newVocabTarget)
                .put("readingPassageId", p.readingPassageId)
                .put("readingLevel", p.readingLevel)
                .put("readingTopic", p.readingTopic)
                .put("readingLength", p.readingLength)
                .put("vocabMinutes", p.vocabMinutes)
                .put("grammarMinutes", p.grammarMinutes)
                .put("readingMinutes", p.readingMinutes)
                .put("reviewMinutes", p.reviewMinutes)
                .put("externalMinutes", p.externalMinutes)
                .put("source", p.source)
                .put("missed", p.missed),
        )
    }
    root.put("plans", arr)
    return root.toString(2)
}

internal fun StudyRepository.importPlansJson(rawJson: String): String = db.tx {
    val root = JSONObject(rawJson)
    require(root.optString("format") == "lexora-plan-v1") { "Unsupported plan file format." }
    val today = LocalDate.parse(day())
    val cur = loadPlannerConfig(today)
    val start = root.optString("studyStartDate").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) } ?: cur.studyStartDate
    val exam = root.optString("examDate").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
    val stage = root.optString("selfRatedStage").takeIf { it in levels } ?: cur.selfRatedStage
    val weekly = root.optDouble("weeklyTargetHours", cur.weeklyTargetHours).coerceIn(1.0, 45.0)
    val restArr = root.optJSONArray("restWeekdays")
    val rest = if (restArr != null) {
        List(restArr.length()) { DayOfWeek.of(restArr.getInt(it)) }.toSet()
    } else cur.restWeekdays
    val ext = root.optBoolean("includeExternalExamSkills", cur.includeExternalExamSkills)
    savePlannerConfig(cur.copy(studyStartDate = start, examDate = exam, selfRatedStage = stage, weeklyTargetHours = weekly, restWeekdays = rest, includeExternalExamSkills = ext))
    val arr = root.optJSONArray("plans") ?: JSONArray()
    var count = 0
    for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        val dayStr = LocalDate.parse(o.getString("day")).toString()
        val existing = loadDailyPlan(dayStr)
        val rec = DailyPlanRecord(
            day = dayStr,
            planId = existing?.planId ?: UUID.randomUUID().toString(),
            version = (existing?.version ?: 0) + 1,
            weekday = o.optString("weekday", LocalDate.parse(dayStr).dayOfWeek.name),
            isRest = o.optBoolean("isRest", false),
            availableMinutes = o.optInt("availableMinutes", 60),
            energy = existing?.energy ?: EnergyLevel.NORMAL,
            syllabusDay = existing?.syllabusDay,
            grammarTopicId = o.optString("grammarTopicId"),
            grammarTitle = o.optString("grammarTitle"),
            newVocabTarget = o.optInt("newVocabTarget", 0).coerceIn(0, 50),
            dueFsrsCount = existing?.dueFsrsCount ?: 0,
            readingPassageId = o.optString("readingPassageId"),
            readingLevel = o.optString("readingLevel", "A1"),
            readingTopic = o.optString("readingTopic", "Everyday life"),
            readingLength = o.optString("readingLength", "Short"),
            readingQuestionTarget = 5,
            vocabMinutes = o.optInt("vocabMinutes", 15),
            grammarMinutes = o.optInt("grammarMinutes", 20),
            readingMinutes = o.optInt("readingMinutes", 20),
            reviewMinutes = o.optInt("reviewMinutes", 5),
            externalMinutes = o.optInt("externalMinutes", 0),
            source = o.optString("source", "manual"),
            missed = o.optBoolean("missed", false),
            tasks = existing?.tasks.orEmpty(),
            createdAt = existing?.createdAt ?: now(),
            updatedAt = now(),
        )
        saveDailyPlan(rec)
        count++
    }
    "Imported study planner configuration and $count daily plan(s). Existing FSRS history preserved."
}
