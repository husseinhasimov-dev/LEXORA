package org.lexora.study

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val model: StudyModel by viewModels()
    private lateinit var voice: Voice
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        voice = Voice(this)
        setContent { LexoraApp(model, voice) }
    }
    override fun onDestroy() { voice.close(); super.onDestroy() }
}

@Composable
fun LexoraApp(model: StudyModel, voice: Voice) {
    MaterialTheme(colorScheme = LexoraColorScheme) {
        App(model, voice)
    }
}

private data class ResourceBundle(
    val bundledReadings: List<Reading>,
    val catalog: GrammarCatalog,
    val index: ReadingIndex,
    val syllabus: List<SyllabusDay>,
)

@Composable
fun App(vm: StudyModel, voice: Voice) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Four clean top-level destinations: Today, Vocabulary, Reading, Grammar
    var tab by rememberSaveable { mutableStateOf("Today") }
    var vocabSub by rememberSaveable { mutableStateOf("") }      // "", Library, Academic, Inbox, DiscoverAcademy
    var readingSub by rememberSaveable { mutableStateOf("") }    // "", Read:<id>, Quiz:<key>
    var grammarSub by rememberSaveable { mutableStateOf("") }    // "", Lesson:<id>, Quiz:<key>, WeeklyQuiz:<week>:<csv>
    var planOverlay by rememberSaveable { mutableStateOf("") }   // "", Calendar, Setup, TestDaF, Alerts, Analytics, More
    var legacyOverlay by rememberSaveable { mutableStateOf("") } // "", Explore, Recovery, Quests, Journal

    var practice by rememberSaveable { mutableStateOf(false) }
    var discoverRequested by rememberSaveable { mutableStateOf(false) }
    var previewRequested by rememberSaveable { mutableStateOf(false) }
    var openedWelcome by rememberSaveable { mutableStateOf(true) }
    var showFinder by rememberSaveable { mutableStateOf(false) }

    // Shared Intelligence & Focused Daily Planner state
    var revision by remember { mutableIntStateOf(0) }
    val writeLock = remember { Mutex() }
    val scope = rememberCoroutineScope()
    var academyError by rememberSaveable { mutableStateOf("") }
    var analyticsWindow by rememberSaveable { mutableStateOf(AnalyticsWindow.LAST_30) }
    var customFromStr by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(13).toString()) }
    var customToStr by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var journalFrom by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(6).toString()) }
    var journalTo by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }

    val owner = Cloud.uid()
    var resourcesCache by remember(owner) { mutableStateOf<ResourceBundle?>(null) }
    var wordVersion by remember { mutableLongStateOf(-1L) }
    var focused by remember { mutableStateOf<FocusedSnapshot?>(null) }

    LaunchedEffect(
        state.ready, owner, revision, state.stats.started, state.stats.due, state.stats.todayReview,
        analyticsWindow, customFromStr, customToStr, journalFrom, journalTo,
    ) {
        if (!state.ready) return@LaunchedEffect
        withContext(Dispatchers.Main.immediate) {
            try {
                val old = resourcesCache
                val ver = vm.academyQuery { db.long("SELECT coalesce((SELECT max(rowid) FROM event),0)*1000000+(SELECT count(*) FROM word)") }
                val res = if (old != null && ver == wordVersion) old else vm.academyQuery {
                    ResourceBundle(
                        bundledReadings = old?.bundledReadings ?: OfflineReadings.passages(vm.app),
                        catalog = old?.catalog ?: loadGrammarCatalog(vm.app),
                        index = readingIndex(),
                        syllabus = old?.syllabus ?: loadReferenceSyllabus(vm.app),
                    )
                }.also { resourcesCache = it; wordVersion = ver }
                val customFrom = runCatching { LocalDate.parse(customFromStr) }.getOrDefault(LocalDate.now().minusDays(13))
                val customTo = runCatching { LocalDate.parse(customToStr) }.getOrDefault(LocalDate.now())
                focused = vm.academyQuery {
                    val allReadings = userReadings() + res.bundledReadings
                    val acData = academyData(allReadings, res.catalog.lessons, res.index, journalFrom, journalTo)
                    val an = computeAnalytics(analyticsWindow, allReadings, res.catalog.lessons, res.catalog.guides, customFrom, customTo)
                    val mc = computeMissionControl(an, allReadings)
                    val today = LocalDate.parse(day())
                    val pendingQuests = acData.quests.count { !it.first.bonus && it.second < it.first.target }
                    val statesWithSnooze = alertStatesWithSnooze()
                    val alertMap = statesWithSnooze.mapValues { it.value.first to it.value.second }
                    val snoozeMap = statesWithSnooze.mapValues { it.value.third }
                    val alerts = generateLearningAlerts(an, mc, alertMap, today, pendingQuests, snoozeMap)
                    val proposals = generateStudyPlanProposals(an, mc, proposalDecisions(), today)
                    val catPrefs = AlertCategory.entries.associateWith { cat ->
                        val v = pref(alertCategoryPrefKey(cat))
                        if (v.isEmpty()) cat == AlertCategory.EXAM || cat == AlertCategory.STUDY_PLANNING else v == "true"
                    }
                    val intel = IntelligenceSnapshot(res.catalog, acData, an, mc, alerts, proposals, catPrefs)
                    val pCfg = loadPlannerConfig(today)
                    val pInputs = computePlannerInputs(res.catalog.lessons, today)
                    val todayPlan = getOrBuildDailyPlan(today, res.syllabus, res.catalog.lessons, allReadings, persist = true)
                    val recallMap = grammarRecallStates()
                    FocusedSnapshot(intel, res.syllabus, pCfg, todayPlan, pInputs, recallMap)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                academyError = e.localizedMessage ?: "Could not load learning planner"
            }
        }
    }

    fun writeAcademy(op: StudyRepository.() -> Unit, done: () -> Unit = {}) {
        scope.launch(Dispatchers.Main.immediate) {
            writeLock.withLock {
                try {
                    vm.academyQuery { db.tx { op() } }
                    revision++
                    vm.run { null }
                    done()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    academyError = e.localizedMessage ?: "Could not save"
                }
            }
        }
    }

    val bars = listOf(
        "Today" to Icons.Default.Home,
        "Vocabulary" to Icons.Default.Star,
        "Reading" to Icons.AutoMirrored.Filled.List,
        "Grammar" to Icons.Default.Edit,
    )

    val session = state.session
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val active = if (practice && tab == "Vocabulary" && planOverlay.isEmpty() && legacyOverlay.isEmpty()) session?.current else null
    DisposableEffect(active, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.timing(active)
                Lifecycle.Event.ON_PAUSE -> vm.timing(null)
                else -> Unit
            }
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) vm.timing(active)
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); vm.timing(null) }
    }
    LaunchedEffect(state.ready, session == null) { if (state.ready && session == null && !state.busy) practice = false }

    fun begin(mode: Mode, f: Filters = Filters()) {
        if (state.busy) return
        planOverlay = ""
        legacyOverlay = ""
        tab = "Vocabulary"
        vocabSub = ""
        practice = true
        vm.start(mode, f)
    }

    fun navigate(route: String) {
        practice = false
        voice.stop()
        val head = route.substringBefore(':')
        val tail = route.substringAfter(':', "")
        when (head) {
            "Today", "Home" -> {
                planOverlay = ""; legacyOverlay = ""; tab = "Today"
            }
            "Plan" -> {
                legacyOverlay = ""
                planOverlay = tail.ifBlank { "Calendar" }
            }
            "Vocab" -> {
                planOverlay = ""; legacyOverlay = ""; tab = "Vocabulary"
                when (tail) {
                    "Review" -> begin(Mode.Review)
                    "Lab" -> begin(Mode.Lab)
                    "Discover" -> { vocabSub = ""; discoverRequested = true }
                    "Library", "Academic", "Inbox", "DiscoverAcademy" -> vocabSub = tail
                    else -> vocabSub = ""
                }
            }
            "Reading" -> {
                planOverlay = ""; legacyOverlay = ""; tab = "Reading"
                readingSub = when {
                    tail.startsWith("Read:") || tail.startsWith("Quiz:") -> tail
                    else -> ""
                }
            }
            "Grammar" -> {
                planOverlay = ""; legacyOverlay = ""; tab = "Grammar"
                grammarSub = when {
                    tail.startsWith("Lesson:") || tail.startsWith("Quiz:") || tail.startsWith("WeeklyQuiz:") -> tail
                    else -> ""
                }
            }
            "Legacy" -> {
                planOverlay = ""
                legacyOverlay = tail.ifBlank { "Explore" }
            }
            // Compatibility routing for V6.1 alert & proposal destination routes
            "Learn" -> when {
                tail == "Review" -> navigate("Vocab:Review")
                tail == "Lab" -> navigate("Vocab:Lab")
                tail == "Vocab" || tail.isEmpty() -> navigate("Vocab:")
                tail in listOf("Library", "Academic", "Inbox", "DiscoverAcademy") -> navigate("Vocab:$tail")
                tail == "Reading" || tail.startsWith("Read:") -> navigate("Reading:$tail")
                tail == "Grammar" || tail.startsWith("Lesson:") -> navigate("Grammar:$tail")
                tail.startsWith("Quiz:Reading/") -> navigate("Reading:$tail")
                tail.startsWith("Quiz:") -> navigate("Grammar:$tail")
                tail == "Explore" -> navigate("Legacy:Explore")
                tail == "Recovery" -> navigate("Legacy:Recovery")
                else -> navigate("Vocab:")
            }
            "Roadmap" -> when (tail) {
                "Quests" -> navigate("Legacy:Quests")
                "Recommendations", "Smart Plan" -> navigate("Plan:TestDaF")
                else -> navigate("Plan:Calendar")
            }
            "Progress" -> when (tail) {
                "TestDaF" -> navigate("Plan:TestDaF")
                "Alerts" -> navigate("Plan:Alerts")
                "Journal" -> navigate("Legacy:Journal")
                else -> navigate("Plan:Analytics")
            }
            "Profile" -> navigate("Plan:More")
        }
    }

    val academyActions = remember {
        AcademyActions(
            go = { next ->
                when {
                    next == "Reading" -> navigate("Reading:Builder")
                    next.startsWith("Read:") -> navigate("Reading:$next")
                    next == "Grammar" -> navigate("Grammar:Hub")
                    next.startsWith("Lesson:") -> navigate("Grammar:$next")
                    next.startsWith("Quiz:Reading/") -> navigate("Reading:$next")
                    next.startsWith("Quiz:") -> navigate("Grammar:$next")
                    next == "Inbox" -> navigate("Vocab:Inbox")
                    next == "Discover" -> navigate("Vocab:DiscoverAcademy")
                    next == "Quests" -> navigate("Legacy:Quests")
                    next == "Journal" -> navigate("Legacy:Journal")
                    next == "Recovery" -> navigate("Legacy:Recovery")
                    else -> navigate("Today")
                }
            },
            back = {
                voice.stop()
                when {
                    legacyOverlay.isNotEmpty() -> legacyOverlay = ""
                    planOverlay.isNotEmpty() -> planOverlay = ""
                    tab == "Reading" && readingSub.startsWith("Quiz:") -> {
                        val pid = readingSub.substringAfter("Quiz:Reading/").substringBefore('/')
                        readingSub = "Read:$pid"
                    }
                    tab == "Reading" && readingSub.isNotEmpty() -> readingSub = ""
                    tab == "Grammar" && grammarSub.startsWith("Quiz:Grammar/") -> {
                        val lid = grammarSub.substringAfter("Quiz:Grammar/").substringBefore('/')
                        grammarSub = if (lid.startsWith("week-")) "" else "Lesson:$lid"
                    }
                    tab == "Grammar" && grammarSub.isNotEmpty() -> grammarSub = ""
                    tab == "Vocabulary" && vocabSub.isNotEmpty() -> vocabSub = ""
                    else -> tab = "Today"
                }
            },
            edit = { op, done -> writeAcademy(op, done) },
            study = { planOverlay = ""; legacyOverlay = ""; tab = "Vocabulary"; vocabSub = ""; practice = true },
            detail = vm::detail,
            explore = { navigate("Legacy:Explore") },
            lab = { begin(Mode.Lab) },
            review = { begin(Mode.Review) },
        )
    }

    val hasInnerBack = state.detail != null || practice || legacyOverlay.isNotEmpty() || planOverlay.isNotEmpty() ||
        (tab == "Vocabulary" && vocabSub.isNotEmpty()) ||
        (tab == "Reading" && readingSub.isNotEmpty()) ||
        (tab == "Grammar" && grammarSub.isNotEmpty()) ||
        tab != "Today"

    BackHandler(enabled = hasInnerBack) {
        when {
            state.detail != null -> vm.detail(null)
            practice -> practice = false
            else -> academyActions.back()
        }
    }

    val hideBottomBar = (practice && session != null) || planOverlay.isNotEmpty() || legacyOverlay.isNotEmpty()

    Scaffold(
        containerColor = ink,
        bottomBar = {
            if (!hideBottomBar) {
                val navFontScale = LocalDensity.current.fontScale
                NavigationBar(containerColor = Color(0xff101b29)) {
                    bars.forEach { (name, icon) ->
                        val selected = name == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                voice.stop()
                                practice = false
                                planOverlay = ""
                                legacyOverlay = ""
                                if (name == tab) {
                                    when (name) {
                                        "Vocabulary" -> vocabSub = ""
                                        "Reading" -> readingSub = ""
                                        "Grammar" -> grammarSub = ""
                                    }
                                }
                                tab = name
                            },
                            icon = { Icon(icon, contentDescription = name) },
                            label = {
                                Text(
                                    name,
                                    fontSize = if (navFontScale > 1.25f) 9.5.sp else 11.sp,
                                    letterSpacing = if (navFontScale > 1.25f) (-0.25).sp else 0.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = blueSurface,
                                selectedIconColor = blue,
                                selectedTextColor = blue,
                                unselectedIconColor = faint,
                                unselectedTextColor = faint,
                            ),
                        )
                    }
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (!state.ready) {
                Box(Modifier.align(Alignment.Center).padding(24.dp)) {
                    if (state.error.isEmpty()) CircularProgressIndicator(color = blue)
                    else Primary("Retry opening library") { vm.clear(); vm.run { null } }
                }
            } else if (practice && session != null && state.word != null) {
                Exercise(state, vm, voice) { practice = false }
            } else if (legacyOverlay.isNotEmpty()) {
                val intel = focused?.intelligence
                when (legacyOverlay) {
                    "Explore" -> ExploreScreen(state, vm, voice) { legacyOverlay = "" }
                    "Recovery" -> if (intel != null) RecoveryScreen(intel.academy, academyActions) else CircularProgressIndicator()
                    "Quests" -> if (intel != null) QuestsScreen(intel.academy, academyActions) else CircularProgressIndicator()
                    "Journal" -> if (intel != null) JournalScreen(intel.academy, academyActions, journalFrom, journalTo) { f, t -> journalFrom = f; journalTo = t } else CircularProgressIndicator()
                    else -> legacyOverlay = ""
                }
            } else if (planOverlay.isNotEmpty()) {
                PlanAndTestDaFHub(
                    state = state,
                    vm = vm,
                    focused = focused,
                    initialSection = planOverlay,
                    analyticsWindow = analyticsWindow,
                    customFrom = runCatching { LocalDate.parse(customFromStr) }.getOrDefault(LocalDate.now().minusDays(13)),
                    customTo = runCatching { LocalDate.parse(customToStr) }.getOrDefault(LocalDate.now()),
                    onWindowChange = { analyticsWindow = it },
                    onCustomRangeChange = { f, t -> customFromStr = f.toString(); customToStr = t.toString() },
                    onSelectCalendarDay = vm::selectCalendarDay,
                    onOpenWord = vm::detail,
                    onLogManualStudy = { skill, mins, note ->
                        writeAcademy({
                            record(
                                Evidence(
                                    id = "manual/${UUID.randomUUID()}",
                                    skill = skill,
                                    activity = "Reported task",
                                    content = note.ifBlank { "$skill practice ($mins min)" },
                                    method = "self-reported",
                                    activeMs = mins * 60_000L,
                                    answer = note.takeIf { it.isNotBlank() },
                                ),
                            )
                        })
                    },
                    onSavePlannerConfig = { cfg -> writeAcademy({ savePlannerConfig(cfg) }) },
                    onSaveManualPlan = { rec -> writeAcademy({ saveDailyPlan(rec) }) },
                    onMarkDayMissed = { dayStr -> writeAcademy({ markPlanDayMissed(dayStr) }) },
                    onExportPlans = {},
                    onImportPlans = { raw -> writeAcademy({ importPlansJson(raw) }) },
                    onSaveExamConfig = { cfg -> writeAcademy({ saveTestDaFConfig(cfg) }) },
                    onAddAssessment = { rec -> writeAcademy({ saveTestDaFAssessment(rec) }) },
                    onDeleteAssessment = { id -> writeAcademy({ deleteTestDaFAssessment(id) }) },
                    onToggleAlertPref = { cat, enabled -> writeAcademy({ set(alertCategoryPrefKey(cat), enabled.toString()) }) },
                    onAcknowledgeAlert = { fp -> writeAcademy({ setAlertState(fp, "acknowledged") }) },
                    onSnoozeAlert = { fp -> writeAcademy({ snoozeAlert(fp, LocalDate.parse(day()).plusDays(3)) }) },
                    onDismissAlert = { fp -> writeAcademy({ setAlertState(fp, "dismissed") }) },
                    onRestoreAlerts = { writeAcademy({ clearAlertStates() }) },
                    onAcceptProposal = { p, bonus -> writeAcademy({ acceptProposal(p, bonus) }) },
                    onRejectProposal = { p -> writeAcademy({ rejectProposal(p) }) },
                    journalFrom = journalFrom,
                    journalTo = journalTo,
                    onJournalRange = { f, t -> journalFrom = f; journalTo = t },
                    academyActions = academyActions,
                    onNavigate = ::navigate,
                    onClose = { planOverlay = "" },
                    onBeginPlacement = { begin(Mode.Placement) },
                )
            } else {
                val intel = focused?.intelligence
                when (tab) {
                    "Today" -> FocusedTodayScreen(
                        state = state,
                        vm = vm,
                        focused = focused,
                        onOpenPlanHub = { sec -> planOverlay = sec },
                        onOpenFinder = { showFinder = true },
                        onNavigate = ::navigate,
                        onChangeEnergy = { energy ->
                            val cur = focused?.plannerConfig ?: return@FocusedTodayScreen
                            writeAcademy({ savePlannerConfig(cur.copy(energyLevel = energy)) })
                        },
                        onAcceptBonusWords = { newTarget ->
                            val cur = focused?.todayPlan ?: return@FocusedTodayScreen
                            writeAcademy({
                                saveDailyPlan(cur.copy(newVocabTarget = newTarget, lockedFields = cur.lockedFields + "vocab", source = "manual"))
                                setDailyGoal(newTarget.coerceIn(1, 500))
                            })
                        },
                        onMarkTodayMissed = {
                            val todayStr = focused?.todayPlan?.day ?: LocalDate.now().toString()
                            writeAcademy({ markPlanDayMissed(todayStr) })
                        },
                        onStartWeeklyQuiz = { wk, ids ->
                            val intelNow = focused?.intelligence ?: return@FocusedTodayScreen
                            val act = buildWeeklyCumulativeQuiz(wk, ids, intelNow.academy.lessons, intelNow.catalog.guides)
                            writeAcademy({ beginRound(act.key) }) {
                                tab = "Grammar"
                                grammarSub = "WeeklyQuiz:$wk:${ids.joinToString(",")}"
                            }
                        },
                    )

                    "Vocabulary" -> when (vocabSub) {
                        "Library" -> Column(Modifier.fillMaxSize()) {
                            TextButton({ vocabSub = "" }, Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { Text("‹ Back to Vocabulary") }
                            Library(state, vm, voice) { vocabSub = "Academic" }
                        }
                        "Academic" -> AcademicScreen(state, vm, voice) { vocabSub = "" }
                        "Inbox" -> if (intel != null) InboxScreen(intel.academy, academyActions) else CircularProgressIndicator()
                        "DiscoverAcademy" -> if (intel != null) AcademyDiscover(intel.academy, academyActions) else CircularProgressIndicator()
                        else -> FocusedVocabHub(
                            state = state,
                            vm = vm,
                            snapshot = intel,
                            onNavigate = ::navigate,
                            onBegin = ::begin,
                            onResume = { practice = true },
                            previewRequested = previewRequested,
                            consumePreview = { previewRequested = false },
                            discoverRequested = discoverRequested,
                            consumeDiscovery = { discoverRequested = false },
                        )
                    }

                    "Reading" -> if (intel == null) {
                        Page { Heading("Reading"); CircularProgressIndicator(color = blue) }
                    } else {
                        val d = intel.academy
                        when {
                            readingSub.startsWith("Read:") -> {
                                val p = d.readings.find { it.id == readingSub.substringAfter(':') }
                                if (p != null) Reader(d, academyActions, voice, p)
                                else ReadingBuilder(d, academyActions, showBackButton = false)
                            }
                            readingSub.startsWith("Quiz:") -> {
                                val parts = readingSub.substringAfter(':').split('/')
                                val passage = if (parts.size >= 2) d.readings.find { it.id == parts[1] } else null
                                if (passage != null) AcademyQuiz(d, academyActions, passage.activity())
                                else ReadingBuilder(d, academyActions, showBackButton = false)
                            }
                            else -> ReadingBuilder(d, academyActions, showBackButton = false)
                        }
                    }

                    "Grammar" -> if (intel == null) {
                        Page { Heading("Grammar"); CircularProgressIndicator(color = blue) }
                    } else {
                        val d = intel.academy
                        when {
                            grammarSub.startsWith("Lesson:") -> {
                                val l = d.lessons.find { it.id == grammarSub.substringAfter(':') }
                                if (l != null) {
                                    ExpandedLessonScreen(d, l, intel.catalog.guides[l.id], academyActions) { topicName ->
                                        vm.filters(Filters(topic = topicName))
                                        tab = "Vocabulary"
                                        vocabSub = "Library"
                                    }
                                } else {
                                    FocusedGrammarHub(focused, academyActions, { t -> vm.filters(Filters(topic = t)); tab = "Vocabulary"; vocabSub = "Library" }, { id, sk -> writeAcademy({ markGrammarDiagnosticSkipped(id, sk) }) }, { wk, ids ->
                                        val act = buildWeeklyCumulativeQuiz(wk, ids, d.lessons, intel.catalog.guides)
                                        writeAcademy({ beginRound(act.key) }) { grammarSub = "WeeklyQuiz:$wk:${ids.joinToString(",")}" }
                                    })
                                }
                            }
                            grammarSub.startsWith("WeeklyQuiz:") -> {
                                val parts = grammarSub.removePrefix("WeeklyQuiz:").split(':')
                                val wk = parts.getOrNull(0)?.toIntOrNull() ?: 1
                                val ids = parts.getOrNull(1)?.split(',')?.filter { it.isNotBlank() }.orEmpty()
                                val act = buildWeeklyCumulativeQuiz(wk, ids, d.lessons, intel.catalog.guides)
                                AcademyQuiz(d, academyActions, act)
                            }
                            grammarSub.startsWith("Quiz:") -> {
                                val parts = grammarSub.substringAfter(':').split('/')
                                if (parts.size >= 3) {
                                    val (skill, id, mode) = parts
                                    val activity = if (skill == "Reading") {
                                        d.readings.first { it.id == id }.activity()
                                    } else {
                                        val lesson = d.lessons.first { it.id == id }
                                        lesson.expandedActivity(mode, intel.catalog.guides[id])
                                    }
                                    AcademyQuiz(d, academyActions, activity)
                                }
                            }
                            else -> FocusedGrammarHub(
                                focused = focused,
                                academyActions = academyActions,
                                onOpenVocabTopic = { topicName ->
                                    vm.filters(Filters(topic = topicName))
                                    tab = "Vocabulary"
                                    vocabSub = "Library"
                                },
                                onSkipDiagnostic = { topicId, skipped ->
                                    writeAcademy({ markGrammarDiagnosticSkipped(topicId, skipped) })
                                },
                                onStartWeeklyQuiz = { wk, ids ->
                                    val act = buildWeeklyCumulativeQuiz(wk, ids, d.lessons, intel.catalog.guides)
                                    writeAcademy({ beginRound(act.key) }) {
                                        grammarSub = "WeeklyQuiz:$wk:${ids.joinToString(",")}"
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFinder) {
        FeatureFinderDialog({ showFinder = false }) { route -> navigate(route) }
    }

    if (state.ready && state.prefs["welcome"] == "true" && openedWelcome) {
        AlertDialog(
            onDismissRequest = { openedWelcome = false; vm.preference("welcome", "false") },
            title = { Text("Where would you like to start?") },
            text = { Text("Try eight vocabulary questions to choose a starting level, or begin at A1. You can configure your study planner and level anytime.") },
            confirmButton = {
                TextButton({ openedWelcome = false; vm.preference("welcome", "false"); begin(Mode.Placement) }) {
                    Text("Try assessment")
                }
            },
            dismissButton = {
                TextButton({ openedWelcome = false; vm.preference("welcome", "false") }) { Text("Start at A1") }
            },
        )
    }

    if (state.detail != null) WordDetail(state, vm, voice)

    val message = state.error.ifEmpty { state.notice }.ifEmpty { academyError }
    if (message.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { vm.clear(); academyError = "" },
            title = { Text(if (state.error.isNotEmpty() || academyError.isNotEmpty()) "Couldn’t finish" else "Study update") },
            text = { Text(message) },
            confirmButton = {
                TextButton({
                    vm.clear(); academyError = ""
                    if (message == selectionReady && state.selected.isNotEmpty()) {
                        planOverlay = ""; legacyOverlay = ""; tab = "Vocabulary"; vocabSub = ""; practice = false; previewRequested = true
                    }
                }) { Text(if (message == selectionReady && state.selected.isNotEmpty()) "Review selection" else "Done") }
            },
        )
    }
}

// Preserved composable entry points for existing UI tests & compatibility
@Composable
fun Home(
    state: ScreenState,
    vm: StudyModel,
    discover: () -> Unit,
    scheduled: () -> Unit,
    resume: () -> Unit,
    academic: () -> Unit,
    explore: () -> Unit = {},
    openStats: () -> Unit = {},
    academy: () -> Unit = {},
) {
    val stats = state.stats
    val goal = state.prefs.getValue("goal").toInt()
    val available = state.session == null && !state.busy
    val reviewing = state.session?.let { it.mode == Mode.Review || it.batch == "date-review" } == true
    var dateReview by rememberSaveable { mutableStateOf(false) }
    Page {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label("Lexora"); Hint(LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)))
        }
        Heading("Your study day")
        Sheet {
            Text("Today’s words", style = MaterialTheme.typography.headlineSmall)
            Text("${state.goalCounts.today} / $goal successfully recalled", style = MaterialTheme.typography.titleMedium)
            Progress(state.goalCounts.today.toFloat() / goal)
            if (state.session != null && !reviewing) Primary("Continue ${state.session.mode.label.lowercase()}", !state.busy, onClick = resume)
            else if (state.selected.isNotEmpty()) Primary("Learn selected words", available) { resume(); vm.run { startSelected() } }
            else Primary("Discover words", available, onClick = discover)
            EditDailyGoal(goal, !state.busy) { vm.preference("goal", it.toString()) }
        }
        Sheet {
            Text("Review words", style = MaterialTheme.typography.headlineSmall)
            if (reviewing) Primary("Continue review", !state.busy, onClick = resume) else Primary("Review by date", available) { dateReview = true }
            Secondary("Scheduled reviews · ${stats.due} due", available && stats.due > 0, onClick = scheduled)
        }
        Secondary("Learning Academy", onClick = academy)
        Secondary("TestDaF Academic Dictionary", onClick = academic)
        Secondary("Practice & Explore", onClick = explore)
        Secondary("Study calendar & daily table", onClick = openStats)
        PreparationGoal(state.goalCounts)
    }
    if (dateReview) ReviewChooser({ dateReview = false }) { range, order, size, from, to ->
        resume(); vm.run { startDateReview(range, order, size, from, to) }
    }
}

@Composable
fun Learn(
    state: ScreenState,
    vm: StudyModel,
    begin: (Mode, Filters) -> Unit,
    resume: () -> Unit,
    previewRequested: Boolean,
    consumePreview: () -> Unit,
    discoverRequested: Boolean,
    explore: () -> Unit,
    academy: () -> Unit = {},
    consumeDiscovery: () -> Unit,
) {
    var level by rememberSaveable { mutableStateOf("All") }
    var deck by rememberSaveable { mutableStateOf("All") }
    var status by rememberSaveable { mutableStateOf("All") }
    var topic by rememberSaveable { mutableStateOf("All") }
    Page {
        Label("Practice"); Heading("Learn")
        Secondary("Learning Academy", onClick = academy)
        if (state.session != null) Sheet {
            Text(state.session.mode.label)
            Primary("Resume session", !state.busy, onClick = resume)
        }
        DailyLearning(state, vm, resume, begin, previewRequested, consumePreview, discoverRequested, consumeDiscovery)
        Secondary("Practice & Explore", onClick = explore)
        for (mode in listOf(Mode.Quick, Mode.Custom, Mode.Placement)) {
            Sheet {
                Text(mode.label, style = MaterialTheme.typography.titleLarge)
                if (mode == Mode.Custom) {
                    Pick("Level", level, listOf("All") + levels) { level = it }
                    Pick("Deck", deck, listOf("All") + state.decks) { deck = it }
                    Pick("Group", status, listOf("All", "Favorites", "Missed", "Learning", "Known")) { status = it }
                    Pick("Topic", topic, listOf("All") + state.topics) { topic = it }
                }
                Secondary("Start ${mode.label.lowercase()}", !state.busy && state.session == null) {
                    begin(mode, Filters(level = level, deck = deck, topic = topic, status = status))
                }
            }
        }
    }
}

@Composable
fun Confirm(title: String, body: String, dismiss: () -> Unit, accept: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton({ dismiss(); accept() }) { Text("Confirm") } },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } },
    )
}
