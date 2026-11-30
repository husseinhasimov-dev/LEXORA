package org.lexora.study

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

internal data class FocusedSnapshot(
    val intelligence: IntelligenceSnapshot,
    val syllabus: List<SyllabusDay>,
    val plannerConfig: PlannerConfig,
    val todayPlan: DailyPlanRecord,
    val plannerInputs: PlannerInputs,
    val grammarRecall: Map<String, GrammarRecallState>,
)

@Composable
internal fun FocusedTodayScreen(
    state: ScreenState,
    vm: StudyModel,
    focused: FocusedSnapshot?,
    onOpenPlanHub: (String) -> Unit,
    onOpenFinder: () -> Unit,
    onNavigate: (String) -> Unit,
    onChangeEnergy: (EnergyLevel) -> Unit,
    onAcceptBonusWords: (Int) -> Unit,
    onMarkTodayMissed: () -> Unit,
    onStartWeeklyQuiz: (Int, List<String>) -> Unit,
) {
    val today = remember { LocalDate.now() }
    val fontScale = LocalDensity.current.fontScale
    val dateLabel = remember(today, fontScale) {
        val pat = if (fontScale > 1.2f) "EEE, MMM d" else "EEE, MMM d, yyyy"
        today.format(DateTimeFormatter.ofPattern(pat, Locale.ENGLISH))
    }
    var showWhy by rememberSaveable { mutableStateOf(false) }
    var showExtra by rememberSaveable { mutableStateOf(false) }
    var confirmMiss by rememberSaveable { mutableStateOf(false) }

    Page {
        // Compact phone-first header: LEXORA + 1-tap Plan & TestDaF + Feature Finder
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Label("LEXORA")
                Text(dateLabel, fontSize = 13.sp, color = faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onOpenPlanHub("Calendar") },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = "Plan and TestDaF", tint = blue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Plan & TestDaF", fontSize = 12.sp, color = blue, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenFinder,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Find feature", tint = blue, modifier = Modifier.size(16.dp))
                }
            }
        }

        Heading("Today's Study Plan")

        if (focused == null) {
            CircularProgressIndicator(color = blue)
            return@Page
        }

        val plan = focused.todayPlan
        val cfg = focused.plannerConfig
        val intel = focused.intelligence
        val sylDay = plan.syllabusDay?.let { idx -> focused.syllabus.find { it.dayIndex == idx } }

        // Optional non-blocking onboarding setup banner
        if (!cfg.onboardingDone) {
            Sheet(accentBorder = blueBorder, background = blueSurface) {
                Label("Personalize Your Daily Plan")
                Text("Set your start date, target Digital TestDaF date, rest weekday, weekly hours, and self-reported CEFR stage.", fontSize = 14.sp, color = textMain)
                Primary("Configure Study Planner") { onOpenPlanHub("Setup") }
            }
        }

        // Main Daily Plan Card: Minute split + Energy selector + Start Next Task
        val allRequiredDone = plan.requiredTasks.isNotEmpty() && plan.completedRequiredCount >= plan.requiredTasks.size
        Sheet(accentBorder = if (allRequiredDone) greenBorder else blueBorder) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Label(
                    if (plan.isRest) "Rest Day · ${plan.weekday}"
                    else if (plan.missed) "Marked Missed · ${plan.weekday}"
                    else "Planned · ${plan.availableMinutes} min",
                    color = if (allRequiredDone || plan.isRest) greenText else blue,
                )
                TextButton({ showWhy = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("Why this plan?", fontSize = 12.sp)
                }
            }

            if (plan.isRest) {
                Text("Scheduled rest day — zero compulsory work.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = greenText)
                Hint("Rest days protect long-term retention without breaking your streak. Optional light FSRS review or next-week preview is always available.")
                if (state.stats.due > 0) {
                    Secondary("Optional overdue FSRS (${state.stats.due} due)") { onNavigate("Vocab:Review") }
                }
                Secondary("Continue Extra Learning") { showExtra = true }
            } else {
                val reqCount = plan.requiredTasks.size.coerceAtLeast(1)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${plan.completedRequiredCount} / ${plan.requiredTasks.size} core tasks done",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = textMain,
                    )
                    if (allRequiredDone) BadgePill("Daily plan met ✓", color = greenText, background = greenBg)
                }
                Progress(plan.completedRequiredCount.toFloat() / reqCount, color = green)

                // Explicit minute allocation pills
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BadgePill("Vocab ${plan.vocabMinutes}m")
                    BadgePill("Grammar ${plan.grammarMinutes}m")
                    BadgePill("Reading ${plan.readingMinutes}m")
                    BadgePill("Review ${plan.reviewMinutes}m")
                    if (plan.externalMinutes > 0) {
                        BadgePill("External ${plan.externalMinutes}m", color = amber, background = amberBg)
                    }
                }

                if (!cfg.includeExternalExamSkills) {
                    Hint("App-only mode: Hören, Schreiben, and Sprechen remain untrained inside LEXORA.", color = amber)
                }

                // Energy quick switcher (Low / Normal / High)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Energy:", fontSize = 12.sp, color = faint)
                    EnergyLevel.entries.forEach { e ->
                        val short = when (e) { EnergyLevel.LOW -> "Low"; EnergyLevel.NORMAL -> "Normal"; EnergyLevel.HIGH -> "High" }
                        FilterChip(
                            selected = cfg.energyLevel == e,
                            onClick = { onChangeEnergy(e) },
                            label = { Text(short, fontSize = 12.sp) },
                        )
                    }
                }

                val nextTask = plan.nextActionTask
                if (nextTask != null) {
                    Primary("Start Next Task · ${nextTask.skill}") { onNavigate(nextTask.route) }
                } else {
                    SuccessPrimary("All planned tasks done · Continue Extra Learning") { showExtra = true }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ showExtra = true }) { Text("Continue extra learning") }
                    TextButton({ confirmMiss = true }) { Text("Mark day missed", color = faint) }
                }
            }
        }

        // Pillar 1: Today's Grammar
        if (!plan.isRest) {
            val lesson = intel.academy.lessons.find { it.id == plan.grammarTopicId }
            val prog = lesson?.let { intel.academy.progress[it.id] }
            Sheet {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Label("Today's Grammar · ${plan.grammarMinutes} min")
                    StatusPill(prog?.status ?: "Planned")
                }
                Text(plan.grammarTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = textMain)
                if (sylDay != null) {
                    Hint("Week ${sylDay.week} · ${sylDay.stage} · ${sylDay.weekTitle}")
                }
                if (plan.grammarMappingNote.isNotBlank()) {
                    Hint(plan.grammarMappingNote, color = blue)
                }
                if (plan.grammarReviewIds.isNotEmpty()) {
                    val revNames = plan.grammarReviewIds.mapNotNull { id -> intel.academy.lessons.find { it.id == id }?.title }
                    if (revNames.isNotEmpty()) Hint("Spaced recall due: ${revNames.joinToString(", ")}", color = amber)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lesson != null) {
                        Secondary("Open Lesson", modifier = Modifier.weight(1f)) { onNavigate("Grammar:Lesson:${lesson.id}") }
                    } else {
                        Secondary("Grammar Hub", modifier = Modifier.weight(1f)) { onNavigate("Grammar:Hub") }
                    }
                    if (sylDay != null && sylDay.isWeeklyCheckpoint) {
                        Primary("Weekly Quiz", modifier = Modifier.weight(1f)) {
                            onStartWeeklyQuiz(sylDay.week, sylDay.weekTopicIds)
                        }
                    }
                }
            }
        }

        // Pillar 2: Today's Words (COUNTS ONLY — never a giant pre-filled word list!)
        val activeInboxCount = intel.academy.inbox.count { !it.archived }
        Sheet {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Label("Today's Words · ${plan.vocabMinutes} min")
                BadgePill("${state.goalCounts.today} / ${plan.newVocabTarget.coerceAtLeast(1)} recalled", color = greenText, background = greenBg)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Metric("${plan.newVocabTarget}", "New target", Modifier.weight(1f), accent = blue)
                Metric("${state.stats.due}", "Due FSRS", Modifier.weight(1f), accent = if (state.stats.due >= 30) amber else textMain)
                Metric("$activeInboxCount", "Inbox", Modifier.weight(1f))
                Metric("${intel.analytics.vocabulary.knownCount}", "Known", Modifier.weight(1f), accent = greenText)
            }
            Hint("Words are chosen dynamically at session time by level, frequency, Inbox, and FSRS queue — never hardcoded on the calendar.")
            if (plan.offeredBonusWords > 0) {
                Secondary("Strong 7d recall · Add +${plan.offeredBonusWords} optional new words today") {
                    onAcceptBonusWords(plan.newVocabTarget + plan.offeredBonusWords)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.stats.due > 0) {
                    Primary("Review ${state.stats.due} due", modifier = Modifier.weight(1f)) { onNavigate("Vocab:Review") }
                    Secondary("Discover", modifier = Modifier.weight(1f)) { onNavigate("Vocab:Discover") }
                } else {
                    Primary("Discover words", modifier = Modifier.weight(1f)) { onNavigate("Vocab:Discover") }
                    Secondary("Inbox ($activeInboxCount)", modifier = Modifier.weight(1f)) { onNavigate("Vocab:Inbox") }
                }
            }
        }

        // Pillar 3: Today's Reading
        if (!plan.isRest) {
            val passage = intel.academy.readings.find { it.id == plan.readingPassageId }
            val savedPage = passage?.let { intel.academy.marks[it.id]?.paragraph }
            Sheet {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Label("Today's Reading · ${plan.readingMinutes} min")
                    BadgePill("${plan.readingLevel} · ${plan.readingLength}")
                }
                Text(
                    passage?.title ?: plan.readingPassageTitle.ifBlank { plan.readingTopic },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = textMain,
                )
                Hint("${plan.readingTopic} · ${passage?.tokens?.size ?: 0} words · ${plan.readingQuestionTarget} comprehension Qs")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (passage != null) {
                        Primary(
                            if (savedPage != null && savedPage > 0) "Resume (Page ${savedPage + 1})" else "Start Reading",
                            modifier = Modifier.weight(1f),
                        ) { onNavigate("Reading:Read:${passage.id}") }
                    }
                    Secondary("Builder", modifier = Modifier.weight(1f)) { onNavigate("Reading:Builder") }
                }
            }
        }

        // Ordered Daily Action Sequence
        if (plan.tasks.isNotEmpty()) {
            Sheet {
                Label("Daily Action Order")
                plan.tasks.forEach { task ->
                    val done = task.status == "completed"
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (done) greenBg else panelSubtle)
                            .border(1.dp, if (done) greenBorder else panelBorder, RoundedCornerShape(10.dp))
                            .clickable { onNavigate(task.route) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${task.sortOrder}. ${task.title}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (done) greenText else textMain,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${task.plannedMinutes}m · ${task.subtitle}",
                                fontSize = 12.sp,
                                color = faint,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BadgePill(
                            when {
                                done -> "Done ✓"
                                task.status == "missed" -> "Missed"
                                task.isOptional -> "Optional"
                                else -> "Open"
                            },
                            color = if (done) greenText else if (task.isOptional) amber else blue,
                            background = if (done) greenBg else if (task.isOptional) amberBg else blueSurface,
                        )
                    }
                }
            }
        }

        // Compact Exam Countdown & Honest Risk Insight Card (links to Plan & TestDaF)
        val mc = intel.mission
        val daysLeft = mc.config.daysUntil(today)
        val unassessedCount = mc.panels.count { it.status == SkillPrepStatus.INSUFFICIENT_EVIDENCE }
        val activeAlerts = intel.alerts.count { it.severity == AlertSeverity.HIGH || it.severity == AlertSeverity.MEDIUM }
        Sheet(accentBorder = if (activeAlerts > 0) amber else panelBorder) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Label("Digital TestDaF & Schedule Risk")
                StatusPill(mc.risk.examReadinessRisk.level.label)
            }
            Text(
                when {
                    mc.config.targetDate == null -> "No exam date selected (date-risk disabled)"
                    daysLeft != null && daysLeft < 0 -> "Exam date passed (${-daysLeft}d ago)"
                    daysLeft == 0L -> "Digital TestDaF — Today"
                    else -> "$daysLeft days until ${mc.config.targetDate}"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = textMain,
            )
            Hint("Schedule: ${mc.risk.scheduleRisk.level.label} · Unassessed exam skills: $unassessedCount/4 (Hören, Schreiben, Sprechen require external evidence).")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Secondary("Plan & Calendar", modifier = Modifier.weight(1f)) { onOpenPlanHub("Calendar") }
                Secondary(
                    if (activeAlerts > 0) "TestDaF ($activeAlerts!)" else "TestDaF & Risk",
                    modifier = Modifier.weight(1f),
                ) { onOpenPlanHub("TestDaF") }
            }
        }
    }

    if (showWhy && focused != null) {
        AlertDialog(
            onDismissRequest = { showWhy = false },
            title = { Text("Why this plan?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(focused.todayPlan.rationale.ifBlank { "Rule-based deterministic daily schedule built offline from your real calendar, FSRS queue, and grammar mastery." })
                    Hint("Priority order: (1) Due FSRS reviews → (2) Weak/due grammar recall → (3) Today's grammar lesson → (4) Substantive reading → (5) New vocabulary intake → (6) Error corrections → (7) Optional external TestDaF skill slot.")
                }
            },
            confirmButton = { TextButton({ showWhy = false }) { Text("Close") } },
        )
    }

    if (showExtra) {
        AlertDialog(
            onDismissRequest = { showExtra = false },
            title = { Text("Continue Extra Learning") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint("Daily targets are guidance, never punitive locks. Continue studying any pillar freely:")
                    Primary("Extra Vocabulary Discovery") { showExtra = false; onNavigate("Vocab:Discover") }
                    Secondary("Open Unknown Words Inbox") { showExtra = false; onNavigate("Vocab:Inbox") }
                    Secondary("Choose Another Reading Passage") { showExtra = false; onNavigate("Reading:Builder") }
                    Secondary("Browse Grammar Topics & Worksheets") { showExtra = false; onNavigate("Grammar:Hub") }
                }
            },
            confirmButton = { TextButton({ showExtra = false }) { Text("Close") } },
        )
    }

    if (confirmMiss) {
        Confirm(
            title = "Mark today as missed?",
            body = "LEXORA never silently marks missed work complete. Today will be recorded as missed, your history stays intact, and a bounded catch-up (+10–30m max/day) will spread gently across upcoming study days.",
            dismiss = { confirmMiss = false },
            accept = { onMarkTodayMissed() },
        )
    }
}

@Composable
internal fun FocusedVocabHub(
    state: ScreenState,
    vm: StudyModel,
    snapshot: IntelligenceSnapshot?,
    onNavigate: (String) -> Unit,
    onBegin: (Mode, Filters) -> Unit,
    onResume: () -> Unit,
    previewRequested: Boolean,
    consumePreview: () -> Unit,
    discoverRequested: Boolean,
    consumeDiscovery: () -> Unit,
) {
    var dateReview by rememberSaveable { mutableStateOf(false) }
    var level by rememberSaveable { mutableStateOf("All") }
    var deck by rememberSaveable { mutableStateOf("All") }
    var status by rememberSaveable { mutableStateOf("All") }
    var topic by rememberSaveable { mutableStateOf("All") }
    val available = state.session == null && !state.busy
    val va = snapshot?.analytics?.vocabulary
    val activeInbox = snapshot?.academy?.inbox?.count { !it.archived } ?: 0

    Page {
        Label("Vocabulary")
        Heading("Vocabulary & FSRS")

        if (state.session != null) {
            Sheet(accentBorder = blueBorder) {
                Label("Active Vocabulary Session")
                Text(state.session.mode.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Primary("Resume Session", !state.busy, onClick = onResume)
                var confirm by remember { mutableStateOf(false) }
                TextButton({ confirm = true }) { Text("End session") }
                if (confirm) Confirm("End this session?", "Completed ratings and answers are already saved.", { confirm = false }) { vm.run { save(null); null } }
            }
        }

        // Clear Vocabulary Lifecycle Counts Card (separating Encountered / Saved / Selected / Due / Retained / Known)
        if (va != null) {
            Sheet(background = panelSubtle) {
                Label("Vocabulary Lifecycle (${va.totalCatalog} Catalog Words)")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Metric("$activeInbox", "Saved Inbox", Modifier.weight(1f), accent = blue)
                    Metric("${va.selectedForLearning}", "Selected", Modifier.weight(1f))
                    Metric("${state.stats.due}", "Due FSRS", Modifier.weight(1f), accent = if (state.stats.due >= 30) amber else textMain)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Metric("${va.inFsrsReview}", "Retained", Modifier.weight(1f), accent = greenText)
                    Metric("${va.knownCount}", "Known", Modifier.weight(1f), accent = greenText)
                    Metric("${va.unknownEstimate}", "Unseen", Modifier.weight(1f))
                }
                Hint("Collected in Inbox ≠ mastered. Words enter FSRS only after active recall classification, and existing FSRS cards are linked rather than duplicated.")
            }
        }

        DailyLearning(state, vm, onResume, onBegin, previewRequested, consumePreview, discoverRequested, consumeDiscovery)

        Sheet {
            Label("Vocabulary Tools")
            Primary("Unknown Words Inbox ($activeInbox saved)") { onNavigate("Vocab:Inbox") }
            Secondary("Vocabulary Library (${state.stats.total} words)") { onNavigate("Vocab:Library") }
            Secondary("TestDaF Academic Dictionary") { onNavigate("Vocab:Academic") }
            Secondary("Review by Study Date", available) { dateReview = true }
            Secondary("Filter & Batch Discover") { onNavigate("Vocab:DiscoverAcademy") }
        }

        Sheet {
            Label("Custom & Quick Practice")
            Pick("Time limit (min)", state.prefs["duration"] ?: "0", listOf("0", "5", "10", "15")) { vm.preference("duration", it) }
            Secondary("Quick Study (5 words)", available) { onBegin(Mode.Quick, Filters()) }
            Pick("Level", level, listOf("All") + levels) { level = it }
            Pick("Group", status, listOf("All", "Favorites", "Missed", "Learning", "Known")) { status = it }
            Pick("Topic", topic, listOf("All") + state.topics) { topic = it }
            if (state.decks.isNotEmpty()) Pick("Deck", deck, listOf("All") + state.decks) { deck = it }
            Secondary("Start Custom Study", available) { onBegin(Mode.Custom, Filters(level = level, deck = deck, topic = topic, status = status)) }
        }
    }

    if (dateReview) {
        ReviewChooser({ dateReview = false }) { range, order, size, from, to ->
            onResume()
            vm.run { startDateReview(range, order, size, from, to) }
        }
    }
}

@Composable
internal fun FocusedGrammarHub(
    focused: FocusedSnapshot?,
    academyActions: AcademyActions,
    onOpenVocabTopic: (String) -> Unit,
    onSkipDiagnostic: (String, Boolean) -> Unit,
    onStartWeeklyQuiz: (Int, List<String>) -> Unit,
) {
    if (focused == null) {
        Page { Heading("Grammar"); CircularProgressIndicator(color = blue) }
        return
    }
    val d = focused.intelligence.academy
    val guides = focused.intelligence.catalog.guides
    val plan = focused.todayPlan
    val todayLesson = d.lessons.find { it.id == plan.grammarTopicId }
    val sylDay = plan.syllabusDay?.let { idx -> focused.syllabus.find { it.dayIndex == idx } }
    val todayRecall = todayLesson?.let { focused.grammarRecall[it.id] }

    Column(Modifier.fillMaxSize()) {
        // Highlighted Topic-of-the-Day header card above GrammarHubScreen
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            Sheet(accentBorder = blueBorder) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Label("Topic of the Day")
                    BadgePill(
                        when {
                            todayRecall?.skippedDiagnostic == true -> "Skipped (Untested)"
                            todayLesson != null -> d.progress[todayLesson.id]?.status ?: "Not Started"
                            else -> "Planned"
                        },
                    )
                }
                Text(plan.grammarTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = textMain)
                if (plan.grammarMappingNote.isNotBlank()) Hint(plan.grammarMappingNote, color = blue)
                if (todayRecall != null && todayRecall.nextDueDay.isNotBlank()) {
                    val intervalLabel = grammarRecallIntervalsDays.getOrElse(todayRecall.stageIndex) { 30 }
                    Hint("Delayed recall stage: ${intervalLabel}d interval · Next recall due ${todayRecall.nextDueDay}")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (todayLesson != null) {
                        Primary("Study Topic", modifier = Modifier.weight(1f)) { academyActions.go("Lesson:${todayLesson.id}") }
                        if (sylDay != null && sylDay.isWeeklyCheckpoint) {
                            Secondary("Weekly Quiz", modifier = Modifier.weight(1f)) {
                                onStartWeeklyQuiz(sylDay.week, sylDay.weekTopicIds)
                            }
                        } else {
                            Secondary(
                                if (todayRecall?.skippedDiagnostic == true) "Unskip" else "Skip (Untested)",
                                modifier = Modifier.weight(1f),
                            ) {
                                onSkipDiagnostic(todayLesson.id, todayRecall?.skippedDiagnostic != true)
                            }
                        }
                    }
                }
            }
        }
        GrammarHubScreen(d, guides, academyActions, onOpenVocabTopic, showBackButton = false)
    }
}

@Composable
internal fun PlanAndTestDaFHub(
    state: ScreenState,
    vm: StudyModel,
    focused: FocusedSnapshot?,
    initialSection: String,
    analyticsWindow: AnalyticsWindow,
    customFrom: LocalDate,
    customTo: LocalDate,
    onWindowChange: (AnalyticsWindow) -> Unit,
    onCustomRangeChange: (LocalDate, LocalDate) -> Unit,
    onSelectCalendarDay: (String) -> Unit,
    onOpenWord: (String) -> Unit,
    onLogManualStudy: (String, Int, String) -> Unit,
    onSavePlannerConfig: (PlannerConfig) -> Unit,
    onSaveManualPlan: (DailyPlanRecord) -> Unit,
    onMarkDayMissed: (String) -> Unit,
    onExportPlans: (String) -> Unit,
    onImportPlans: (String) -> Unit,
    onSaveExamConfig: (TestDaFConfig) -> Unit,
    onAddAssessment: (TestDaFAssessmentRecord) -> Unit,
    onDeleteAssessment: (String) -> Unit,
    onToggleAlertPref: (AlertCategory, Boolean) -> Unit,
    onAcknowledgeAlert: (String) -> Unit,
    onSnoozeAlert: (String) -> Unit,
    onDismissAlert: (String) -> Unit,
    onRestoreAlerts: () -> Unit,
    onAcceptProposal: (StudyPlanProposal, Boolean) -> Unit,
    onRejectProposal: (StudyPlanProposal) -> Unit,
    journalFrom: String,
    journalTo: String,
    onJournalRange: (String, String) -> Unit,
    academyActions: AcademyActions,
    onNavigate: (String) -> Unit,
    onClose: () -> Unit,
    onBeginPlacement: () -> Unit,
) {
    var section by rememberSaveable(initialSection) { mutableStateOf(initialSection.ifBlank { "Calendar" }) }
    val today = remember { LocalDate.now() }

    if (focused == null) {
        Page { TextButton(onClose) { Text("‹ Back to Today") }; Heading("Plan & TestDaF"); CircularProgressIndicator() }
        return
    }

    val intel = focused.intelligence
    if (section == "More") {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                TextButton(onClose) { Text("‹ Back to Today") }
                ChipStrip(listOf("Calendar", "Setup", "TestDaF", "Alerts", "Analytics", "More"), "More") { section = it }
                Sheet(background = panelSubtle) {
                    Label("Preserved Tools & Legacy Practice")
                    Hint("All existing LEXORA features remain accessible without cluttering your focused daily workflow.")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Secondary("Practice & Explore", modifier = Modifier.weight(1f)) { onNavigate("Legacy:Explore") }
                        Secondary("Recovery & Quests", modifier = Modifier.weight(1f)) { onNavigate("Legacy:Recovery") }
                    }
                }
            }
            Profile(state, vm, onBeginPlacement)
        }
        return
    }

    Page {
        TextButton(onClose) { Text("‹ Back to Today") }
        Label("Planner · Calendar · Digital TestDaF")
        Heading("Plan & TestDaF")
        ChipStrip(
            options = listOf("Calendar", "Setup", "TestDaF", "Alerts", "Analytics", "More"),
            selected = section,
            onSelect = { section = it },
        )

        when (section) {
            "Calendar" -> CalendarPlansTab(
                focused = focused,
                today = today,
                onSaveManualPlan = onSaveManualPlan,
                onMarkDayMissed = onMarkDayMissed,
                onNavigate = onNavigate,
                onExportPlans = onExportPlans,
                onImportPlans = onImportPlans,
            )
            "Setup" -> PlannerSetupTab(
                config = focused.plannerConfig,
                lessons = intel.academy.lessons,
                today = today,
                onSave = onSavePlannerConfig,
            )
            "TestDaF" -> TestDaFMissionControlTab(
                mission = intel.mission,
                today = today,
                onSaveConfig = onSaveExamConfig,
                onAddAssessment = onAddAssessment,
                onDeleteAssessment = onDeleteAssessment,
                proposals = intel.proposals,
                onAcceptProposal = onAcceptProposal,
                onRejectProposal = onRejectProposal,
                onOpenPlanSetup = { section = "Setup" },
            )
            "Alerts" -> AlertsCenterTab(
                alerts = intel.alerts,
                categoryPrefs = intel.alertCategoryPrefs,
                onToggleCategoryPref = onToggleAlertPref,
                onAcknowledge = onAcknowledgeAlert,
                onSnooze = onSnoozeAlert,
                onDismiss = onDismissAlert,
                onRestoreDismissed = onRestoreAlerts,
                onNavigate = onNavigate,
            )
            "Analytics" -> {
                var sub by rememberSaveable { mutableStateOf("Overview") }
                ChipStrip(listOf("Overview", "XP & Velocity", "Skills", "Journal"), sub) { sub = it }
                when (sub) {
                    "Overview" -> AnalyticsOverviewTab(
                        analytics = intel.analytics,
                        window = analyticsWindow,
                        customFrom = customFrom,
                        customTo = customTo,
                        onWindowChange = onWindowChange,
                        onCustomRangeChange = onCustomRangeChange,
                        state = state,
                        onSelectCalendarDay = onSelectCalendarDay,
                        onOpenWord = onOpenWord,
                        onLogManualStudy = onLogManualStudy,
                    )
                    "XP & Velocity" -> XpAndVelocityTab(intel.analytics, intel.mission)
                    "Skills" -> SkillsAnalyticsTab(intel.analytics)
                    else -> {
                        Hint("Journal range: $journalFrom — $journalTo")
                        Secondary("Open Full Learning Journal") { onNavigate("Legacy:Journal") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarPlansTab(
    focused: FocusedSnapshot,
    today: LocalDate,
    onSaveManualPlan: (DailyPlanRecord) -> Unit,
    onMarkDayMissed: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onExportPlans: (String) -> Unit,
    onImportPlans: (String) -> Unit,
) {
    val ctx = LocalContext.current
    var horizon by rememberSaveable { mutableStateOf("7 Days") }
    var pickedDateStr by rememberSaveable { mutableStateOf(today.toString()) }
    var whyPlan by remember { mutableStateOf<DailyPlanRecord?>(null) }
    var editingPlan by remember { mutableStateOf<DailyPlanRecord?>(null) }
    var ioNotice by rememberSaveable { mutableStateOf("") }

    val intel = focused.intelligence
    val pickedDate = runCatching { LocalDate.parse(pickedDateStr) }.getOrDefault(today)

    val dates: List<LocalDate> = remember(horizon, today, pickedDateStr) {
        when (horizon) {
            "Today" -> listOf(today)
            "Tomorrow" -> listOf(today.plusDays(1))
            "7 Days" -> (0L..6L).map { today.plusDays(it) }
            "30 Days" -> (0L..29L).map { today.plusDays(it) }
            else -> (0L..189L).map { focused.plannerConfig.studyStartDate.plusDays(it) }
        }
    }

    val previewPlans = remember(dates, focused.plannerConfig, focused.syllabus, focused.plannerInputs, focused.todayPlan) {
        val visibleDates = if (horizon == "Full Calendar") {
            val idx = dates.indexOfFirst { it == pickedDate }.takeIf { it >= 0 } ?: 0
            dates.drop(idx).take(14)
        } else dates
        visibleDates.map { d ->
            if (d == today) focused.todayPlan
            else generateDailyPlan(
                date = d,
                config = focused.plannerConfig,
                syllabus = focused.syllabus,
                lessons = intel.academy.lessons,
                readings = intel.academy.readings,
                inputs = focused.plannerInputs,
            )
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val payload = exportPlansJson(focused.plannerConfig, previewPlans)
            ctx.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(payload) }
            onExportPlans(payload)
            ioNotice = "Exported ${previewPlans.size} day plan(s) to JSON."
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            if (text != null) {
                onImportPlans(text)
                ioNotice = "Plan JSON imported without touching FSRS history."
            }
        }
    }

    Sheet(background = panelSubtle) {
        Label("Schedule Horizons & Date Picker")
        ChipStrip(listOf("Today", "Tomorrow", "7 Days", "30 Days", "Full Calendar"), horizon) { horizon = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Secondary("Pick any date · $pickedDateStr", modifier = Modifier.weight(1f)) {
                DatePickerDialog(ctx, { _, y, m, d ->
                    pickedDateStr = LocalDate.of(y, m + 1, d).toString()
                    horizon = "Full Calendar"
                }, pickedDate.year, pickedDate.monthValue - 1, pickedDate.dayOfMonth).show()
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Secondary("Export Plan JSON", modifier = Modifier.weight(1f)) { exportLauncher.launch("lexora-study-plan.json") }
            Secondary("Import Plan JSON", modifier = Modifier.weight(1f)) { importLauncher.launch(arrayOf("application/json", "*/*")) }
        }
        if (ioNotice.isNotEmpty()) Hint(ioNotice, color = greenText)
    }

    // Selected-date detailed inspection card when user picks a specific date outside Today/7d
    if (horizon == "Full Calendar") {
        val exact = remember(pickedDateStr, focused) {
            generateDailyPlan(pickedDate, focused.plannerConfig, focused.syllabus, intel.academy.lessons, intel.academy.readings, focused.plannerInputs)
        }
        Hint("Showing 14-day slice starting from $pickedDateStr (190-day reference syllabus mapped dynamically to your real calendar).")
        PlanDayCard(exact, today, { whyPlan = exact }, { editingPlan = exact }, { onMarkDayMissed(exact.day) }, onNavigate)
    }

    previewPlans.forEach { p ->
        if (horizon != "Full Calendar" || p.day != pickedDateStr) {
            PlanDayCard(p, today, { whyPlan = p }, { editingPlan = p }, { onMarkDayMissed(p.day) }, onNavigate)
        }
    }

    whyPlan?.let { p ->
        AlertDialog(
            onDismissRequest = { whyPlan = null },
            title = { Text("Why this plan · ${p.day}") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(p.rationale) } },
            confirmButton = { TextButton({ whyPlan = null }) { Text("Close") } },
        )
    }

    editingPlan?.let { p ->
        var minutesStr by rememberSaveable(p.day) { mutableStateOf(p.availableMinutes.toString()) }
        var vocabStr by rememberSaveable(p.day) { mutableStateOf(p.newVocabTarget.toString()) }
        var lockVocab by rememberSaveable(p.day) { mutableStateOf("vocab" in p.lockedFields) }
        var lockGrammar by rememberSaveable(p.day) { mutableStateOf("grammar" in p.lockedFields) }
        AlertDialog(
            onDismissRequest = { editingPlan = null },
            title = { Text("Edit Day · ${p.day}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint("Manual edits are saved with source='manual' and preserved across plan refreshes. FSRS history is never erased.")
                    OutlinedTextField(
                        value = minutesStr,
                        onValueChange = { minutesStr = it.filter(Char::isDigit).take(3) },
                        label = { Text("Available minutes (0–600)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = vocabStr,
                        onValueChange = { vocabStr = it.filter(Char::isDigit).take(2) },
                        label = { Text("New vocabulary count target (0–50)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    SwitchRow("Lock vocabulary target", lockVocab) { lockVocab = it }
                    SwitchRow("Lock grammar topic", lockGrammar) { lockGrammar = it }
                }
            },
            confirmButton = {
                TextButton({
                    val mins = (minutesStr.toIntOrNull() ?: p.availableMinutes).coerceIn(0, 600)
                    val vocab = (vocabStr.toIntOrNull() ?: p.newVocabTarget).coerceIn(0, 50)
                    val split = allocateDailyMinutes(mins, mins == 0, p.energy, focused.plannerConfig.includeExternalExamSkills)
                    val locks = buildSet {
                        if (lockVocab) add("vocab")
                        if (lockGrammar) add("grammar")
                    }
                    onSaveManualPlan(
                        p.copy(
                            isRest = mins == 0,
                            availableMinutes = split.totalMinutes,
                            newVocabTarget = vocab,
                            vocabMinutes = split.vocabMinutes,
                            grammarMinutes = split.grammarMinutes,
                            readingMinutes = split.readingMinutes,
                            reviewMinutes = split.reviewMinutes,
                            externalMinutes = split.externalMinutes,
                            source = "manual",
                            lockedFields = locks,
                        ),
                    )
                    editingPlan = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton({ editingPlan = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PlanDayCard(
    p: DailyPlanRecord,
    today: LocalDate,
    onWhy: () -> Unit,
    onEdit: () -> Unit,
    onMarkMissed: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val isToday = p.day == today.toString()
    Sheet(accentBorder = if (isToday) blueBorder else if (p.isRest) greenBorder else panelBorder) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${p.day} · ${p.weekday.take(3)}" + if (isToday) " (Today)" else "",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isToday) blue else textMain,
            )
            BadgePill(
                when {
                    p.missed -> "Missed"
                    p.isRest -> "Rest Day"
                    else -> "${p.availableMinutes}m"
                },
                color = if (p.missed) coral else if (p.isRest) greenText else blue,
                background = if (p.missed) coralBg else if (p.isRest) greenBg else blueSurface,
            )
        }
        if (p.isRest) {
            Hint("Zero compulsory new words or quizzes. Optional 5–15 min overdue FSRS review.")
        } else {
            Text("Grammar: ${p.grammarTitle}", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textMain)
            Text("Vocabulary: ${p.newVocabTarget} new target · ${p.dueFsrsCount} FSRS due", fontSize = 13.sp, color = faint)
            Text("Reading: ${p.readingPassageTitle.ifBlank { p.readingTopic }} (${p.readingLevel} · ${p.readingLength} · ${p.readingQuestionTarget} Qs)", fontSize = 13.sp, color = faint)
            Hint("Split: Vocab ${p.vocabMinutes}m · Grammar ${p.grammarMinutes}m · Reading ${p.readingMinutes}m · Review ${p.reviewMinutes}m" + if (p.externalMinutes > 0) " · External ${p.externalMinutes}m" else "")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onWhy) { Text("Why?", fontSize = 12.sp) }
            TextButton(onEdit) { Text("Edit", fontSize = 12.sp) }
            if (!p.isRest && !p.missed && p.day <= today.toString()) {
                TextButton(onMarkMissed) { Text("Missed", fontSize = 12.sp, color = amber) }
            }
            if (!p.isRest && p.grammarTopicId.isNotBlank()) {
                TextButton({ onNavigate("Grammar:Lesson:${p.grammarTopicId}") }) { Text("Open", fontSize = 12.sp) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlannerSetupTab(
    config: PlannerConfig,
    lessons: List<Lesson>,
    today: LocalDate,
    onSave: (PlannerConfig) -> Unit,
) {
    val ctx = LocalContext.current
    var startStr by rememberSaveable { mutableStateOf(config.studyStartDate.toString()) }
    var examStr by rememberSaveable { mutableStateOf(config.examDate?.toString().orEmpty()) }
    var stage by rememberSaveable { mutableStateOf(config.selfRatedStage) }
    var restDays by remember { mutableStateOf(config.restWeekdays) }
    var weeklyHours by rememberSaveable { mutableStateOf(String.format(Locale.ENGLISH, "%.1f", config.weeklyTargetHours)) }
    var obligations by rememberSaveable { mutableStateOf(config.obligationsNote) }
    var sessionLen by rememberSaveable { mutableStateOf(config.sessionLengthMinutes.toString()) }
    var breakLen by rememberSaveable { mutableStateOf(config.breakMinutes.toString()) }
    var energy by rememberSaveable { mutableStateOf(config.energyLevel.code) }
    var vocabMode by rememberSaveable { mutableStateOf(config.vocabTargetMode.code) }
    var manualVocab by rememberSaveable { mutableStateOf(config.manualNewVocabTarget.toString()) }
    var readLevel by rememberSaveable { mutableStateOf(config.preferredReadingLevel) }
    var readTopic by rememberSaveable { mutableStateOf(config.preferredReadingTopic) }
    var includeExternal by rememberSaveable { mutableStateOf(config.includeExternalExamSkills) }
    var savedMsg by rememberSaveable { mutableStateOf("") }

    Sheet {
        Label("Schedule & Exam Horizon")
        Secondary("Study Start Date · $startStr") {
            val base = runCatching { LocalDate.parse(startStr) }.getOrDefault(today)
            DatePickerDialog(ctx, { _, y, m, d -> startStr = LocalDate.of(y, m + 1, d).toString() }, base.year, base.monthValue - 1, base.dayOfMonth).show()
        }
        Secondary("Target Digital TestDaF Date · ${examStr.ifBlank { "Not set (date-risk off)" }}") {
            val base = examStr.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today.plusDays(190)
            DatePickerDialog(ctx, { _, y, m, d -> examStr = LocalDate.of(y, m + 1, d).toString() }, base.year, base.monthValue - 1, base.dayOfMonth).show()
        }
        if (examStr.isNotBlank()) TextButton({ examStr = "" }) { Text("Clear exam date") }
        Pick("Self-reported starting stage (not tested)", stage, levels) { stage = it }
        Hint("Self-reported stage sets your starting point in the reference syllabus. It is never treated as verified proficiency.")
    }

    Sheet {
        Label("Weekly Hours & Rest Weekdays")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("7.0" to "7h/wk", "15.0" to "15h/wk", "20.0" to "20h/wk", "30.0" to "30h/wk (5h×6d)").forEach { (v, lbl) ->
                FilterChip(selected = weeklyHours == v, onClick = { weeklyHours = v }, label = { Text(lbl) })
            }
        }
        OutlinedTextField(
            value = weeklyHours,
            onValueChange = { weeklyHours = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
            label = { Text("Weekly target hours (1–45, configurable)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Label("Preferred Rest Weekdays (Saturday optional default)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DayOfWeek.entries.forEach { d ->
                val isRest = d in restDays
                FilterChip(
                    selected = isRest,
                    onClick = { restDays = if (isRest) restDays - d else restDays + d },
                    label = { Text(d.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) },
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pick("Session (m)", sessionLen, listOf("25", "45", "60"), Modifier.weight(1f)) { sessionLen = it }
            Pick("Break (m)", breakLen, listOf("5", "10", "15"), Modifier.weight(1f)) { breakLen = it }
        }
        OutlinedTextField(
            value = obligations,
            onValueChange = { obligations = it.take(240) },
            label = { Text("Non-German obligations (optional note)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
    }

    Sheet {
        Label("Energy, Vocabulary Intake & Reading Preferences")
        Pick("Today's energy", EnergyLevel.fromCode(energy).label, EnergyLevel.entries.map { it.label }) { lbl ->
            energy = EnergyLevel.entries.first { it.label == lbl }.code
        }
        Pick("New vocabulary target mode", VocabTargetMode.fromCode(vocabMode).label, VocabTargetMode.entries.map { it.label }) { lbl ->
            vocabMode = VocabTargetMode.entries.first { it.label == lbl }.code
        }
        if (vocabMode == VocabTargetMode.MANUAL.code) {
            OutlinedTextField(
                value = manualVocab,
                onValueChange = { manualVocab = it.filter(Char::isDigit).take(2) },
                label = { Text("Manual new words per study day (0–50, e.g. 35)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Pick("Preferred reading difficulty", readLevel, listOf("Auto") + levels) { readLevel = it }
        Pick("Preferred reading topic", readTopic, listOf("Auto") + readingTopics) { readTopic = it }
        SwitchRow("Include optional external TestDaF skill slot (Hören/Schreiben/Sprechen)", includeExternal) { includeExternal = it }
        if (!includeExternal) {
            Hint("Warning: turning off external slots reallocates time to Vocabulary/Reading/Grammar, leaving Hören, Schreiben, and Sprechen untrained for official Digital TestDaF.", color = amber)
        }
    }

    val hrs = weeklyHours.toDoubleOrNull()
    Primary("Save Daily Planner Configuration", enabled = hrs != null && hrs in 1.0..45.0) {
        val parsedStart = runCatching { LocalDate.parse(startStr) }.getOrDefault(today)
        val parsedExam = examStr.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        onSave(
            config.copy(
                studyStartDate = parsedStart,
                examDate = parsedExam,
                selfRatedStage = stage,
                restWeekdays = restDays,
                weeklyTargetHours = (hrs ?: 15.0).coerceIn(1.0, 45.0),
                obligationsNote = obligations,
                sessionLengthMinutes = sessionLen.toIntOrNull() ?: 45,
                breakMinutes = breakLen.toIntOrNull() ?: 10,
                energyLevel = EnergyLevel.fromCode(energy),
                vocabTargetMode = VocabTargetMode.fromCode(vocabMode),
                manualNewVocabTarget = (manualVocab.toIntOrNull() ?: 20).coerceIn(0, 50),
                preferredReadingLevel = readLevel,
                preferredReadingTopic = readTopic,
                includeExternalExamSkills = includeExternal,
                onboardingDone = true,
            ),
        )
        savedMsg = "Study planner updated and recalculated for your calendar."
    }
    if (savedMsg.isNotEmpty()) Hint(savedMsg, color = greenText)
}
