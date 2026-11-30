package org.lexora.study

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val readingModeOptions = listOf(
    "Balanced (New learning)" to "Balanced",
    "Fluency (Mostly known)" to "Mostly known",
    "A few unfamiliar" to "A few unfamiliar",
    "Academic challenge" to "Academic",
    "Weak vocabulary" to "Weak FSRS",
    "Due for review" to "Due for review",
    "Previously missed" to "Previously missed",
    "Mostly unfamiliar" to "Mostly unfamiliar",
    "Personal inbox targets" to "Personal targets",
    "Custom mix" to "Custom mix",
)

@Composable
internal fun ReadingBuilder(
    d: AcademyData,
    a: AcademyActions,
    showBackButton: Boolean = true,
) {
    var level by rememberSaveable { mutableStateOf("A1") }
    var topic by rememberSaveable { mutableStateOf("Random topic") }
    var length by rememberSaveable { mutableStateOf("Any") }
    var modeLabel by rememberSaveable { mutableStateOf(readingModeOptions.first().first) }
    var known by rememberSaveable { mutableStateOf("60") }
    var weak by rememberSaveable { mutableStateOf("10") }
    var count by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var targets by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var seed by rememberSaveable { mutableIntStateOf(kotlin.random.Random.nextInt()) }

    val mix = readingModeOptions.firstOrNull { it.first == modeLabel }?.second ?: "Balanced"
    val prefs = ReadingPrefs(level, topic, length, mix, known.toInt(), weak.toInt(), count.toIntOrNull() ?: 0, targets.toSet())
    val ranked = remember(d.readings, d.index, prefs, seed, d.history) {
        recommend(d.readings, d.index, prefs, d.history, seed)
    }
    val exactMatches = ranked.count { it.misses.isEmpty() }

    Page {
        if (showBackButton) SectionTitle("Reading Library", a) else {
            Label("Reading")
            Heading("Reading Library")
        }
        d.lastRead?.let { id ->
            d.readings.find { it.id == id }?.let { p ->
                val pageNum = (d.marks[p.id]?.paragraph ?: 0) + 1
                SuccessPrimary("Resume · ${p.title} (Page $pageNum)") { a.go("Read:$id") }
            }
        }
        Sheet {
            Label("Personalized Passage Builder")
            Pick("Estimated CEFR", level, levels) { level = it }
            Pick("Topic", topic, listOf("Random topic") + readingTopics) { topic = it }
            Pick("Length", length, lengthBands.keys.toList()) { length = it }
            Pick("Reading mode", modeLabel, readingModeOptions.map { it.first }) { modeLabel = it }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({ advanced = !advanced }) {
                    Text(if (advanced) "Hide target controls" else "Target words & ratios")
                }
                TextButton({ showImport = true }) { Text("+ Import German text") }
            }
            if (advanced || mix == "Custom mix" || mix == "Personal targets") {
                if (mix == "Custom mix") {
                    Pick("Known %", known, (0..100 step 5).map(Int::toString)) {
                        known = it
                        if (weak.toInt() + known.toInt() > 100) weak = (100 - known.toInt()).toString()
                    }
                    Pick("Weak or missed %", weak, (0..100 - known.toInt() step 5).map(Int::toString)) { weak = it }
                    Hint("Unfamiliar preference · ${100 - known.toInt() - weak.toInt()}%")
                }
                EntryField("Target unfamiliar word count", count) { count = it.filter(Char::isDigit).take(3) }
                EntryField("Pick target words from Inbox or dictionary", query) { query = it }
                val choices = if (query.isBlank()) {
                    d.index.entries.filter { v -> d.inbox.any { it.id == v.word.id && !it.archived } }.take(12)
                } else {
                    d.index.entries.filter { it.word.lemma.contains(query, true) }.take(12)
                }
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (v in choices) {
                        FilterChip(
                            selected = v.word.id in targets,
                            onClick = { targets = ArrayList(if (v.word.id in targets) targets - v.word.id else targets + v.word.id) },
                            label = { Text(v.word.german) },
                        )
                    }
                }
                Hint("${targets.size} selected target word(s) · ${d.inbox.count { !it.archived }} word(s) in Inbox")
            }
            if (topic == "Random topic") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Secondary("Shuffle", modifier = Modifier.weight(1f)) { seed++ }
                    Secondary("Random match", enabled = ranked.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        val pick = ranked.random().p
                        a.edit({ readerPosition(pick.id, d.marks[pick.id]?.paragraph ?: 0) }, { a.go("Read:${pick.id}") })
                    }
                }
            }
        }

        if (exactMatches == 0 && ranked.isNotEmpty()) {
            Sheet(background = amberBg, accentBorder = amber) {
                Label("No exact library match", color = amber)
                Hint("No single offline passage matches every filter simultaneously ($level · $topic · $length). Showing closest available verified passages below with exact differences noted.", color = textMain)
            }
        }

        Label("Passages · $exactMatches exact / ${ranked.size} shown (${d.readings.size} total offline)")
        for (hit in ranked) {
            val p = hit.p
            val pageCount = p.paragraphs.size
            val savedPage = d.marks[p.id]?.paragraph
            Sheet {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(p.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = textMain)
                    BadgePill(p.level)
                }
                Hint("${p.topic} · ${p.tokens.size} words · $pageCount pages · ${p.sourceLabel}")
                if (hit.misses.isNotEmpty()) Hint("Closest match note · ${hit.misses.joinToString(" · ")}", color = amber)
                Hint("Vocabulary coverage · ${hit.known} familiar / ${hit.identifiable} catalog entries (${hit.matched} unfamiliar)")
                if (targets.isNotEmpty()) {
                    Hint("Selected targets present · " + d.index.entries.filter { it.word.id in hit.targets }.joinToString { it.word.lemma }.ifEmpty { "none" })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Primary(
                        if (savedPage != null && savedPage > 0) "Resume ${p.title} (p.${savedPage + 1})" else "Read ${p.title}",
                        modifier = Modifier.weight(1f),
                    ) {
                        a.edit({ readerPosition(p.id, d.marks[p.id]?.paragraph ?: 0) }, { a.go("Read:${p.id}") })
                    }
                    if (p.isUserImported) {
                        TextButton({ a.write { deleteUserReading(p.id) } }) { Text("Delete", color = coral) }
                    }
                }
            }
        }
        Sheet(background = panelSubtle) {
            Label("Offline Library Disclosure")
            Hint("LEXORA ranks and selects from verified local offline passages (${d.readings.count { !it.isUserImported }} curated + ${d.readings.count { it.isUserImported }} imported). It does not silently fabricate AI articles offline. Estimated CEFR levels are editorial guides.")
        }
    }

    if (showImport) {
        var title by rememberSaveable { mutableStateOf("") }
        var impLevel by rememberSaveable { mutableStateOf("B1") }
        var impTopic by rememberSaveable { mutableStateOf("Academic German") }
        var body by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text("Import Personal German Text") },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint("Paste German text you authored or legally obtained. Separate pages with a blank line. Word lookup and Unknown Inbox work offline; automatic comprehension grading is unavailable for unverified imports.")
                    EntryField("Passage title", title) { title = it.take(120) }
                    Pick("Estimated CEFR", impLevel, levels) { impLevel = it }
                    Pick("Topic", impTopic, readingTopics) { impTopic = it }
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(25_000) },
                        label = { Text("German text (blank line = new page)") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 240.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val t = title.trim()
                        val b = body.trim()
                        showImport = false
                        a.write { saveUserReading(t, impLevel, impTopic, b) }
                    },
                    enabled = title.trim().isNotEmpty() && body.trim().length >= 20,
                ) { Text("Import") }
            },
            dismissButton = { TextButton({ showImport = false }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun Reader(d: AcademyData, a: AcademyActions, voice: Voice, p: Reading) {
    val pages = remember(p.id, p.version, p.text, d.index) { buildReadingPages(p, d.index) }
    val mark = d.marks[p.id]
    val n = (mark?.paragraph ?: 0).coerceIn(pages.indices)
    val currentPage = pages[n]

    var focus by rememberSaveable(p.id) { mutableStateOf(false) }
    // Keyed strictly to (passageId, contentVersion, pageIndex) so advancing pages ALWAYS resets selection,
    // while rotation/font-size/process recreation on the SAME page preserves the exact selected token!
    var selectedTokenId by rememberSaveable(p.id, p.version, n) { mutableStateOf<String?>(null) }
    var wordList by rememberSaveable(p.id, n) { mutableStateOf(false) }
    val selectedToken = selectedTokenId?.let { currentPage.tokenById[it] }

    val font = d.prefs["academy.font"]?.toIntOrNull()?.coerceIn(16, 28) ?: 20
    val spacing = d.prefs["academy.spacing"]?.toIntOrNull()?.coerceIn(4, 18) ?: 10
    val inboxSurfaces = remember(d.inbox) {
        d.inbox.filter { !it.archived }.map { it.name }.toSet()
    }

    val display = remember(currentPage, inboxSurfaces, selectedTokenId, focus) {
        buildAnnotatedString {
            append(currentPage.text)
            for (tok in currentPage.tokens) {
                addStringAnnotation(tag = "tokenId", annotation = tok.tokenId, start = tok.startUtf16, end = tok.endUtf16)
                when {
                    tok.tokenId == selectedTokenId -> addStyle(
                        SpanStyle(color = ink, background = blue, fontWeight = FontWeight.Bold),
                        tok.startUtf16,
                        tok.endUtf16,
                    )
                    !focus && tok.surface in inboxSurfaces -> addStyle(
                        SpanStyle(color = greenText, fontWeight = FontWeight.Medium),
                        tok.startUtf16,
                        tok.endUtf16,
                    )
                }
            }
        }
    }

    Page {
        SectionTitle(p.title, a)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton({ focus = !focus }) { Text(if (focus) "Show reading tools" else "Focus mode") }
            BadgePill("Page ${n + 1} / ${pages.size}")
        }
        if (!focus) {
            Hint("${p.level} · ${p.tokens.size} words · ${p.topic} · ${p.sourceLabel}")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pick("Size", font.toString(), listOf("16", "18", "20", "24", "28"), Modifier.weight(1f)) {
                    a.write { set("academy.font", it) }
                }
                Pick("Spacing", spacing.toString(), listOf("4", "8", "10", "14", "18"), Modifier.weight(1f)) {
                    a.write { set("academy.spacing", it) }
                }
            }
            Secondary(if (voice.ready) "Listen to page ${n + 1}" else "German voice unavailable", voice.ready) {
                voice.playPassage(currentPage.text.split(Regex("(?<=[.!?])\\s+")), 1f)
            }
        }
        Label("Page ${n + 1} of ${pages.size}")
        Progress((n + 1f) / pages.size.coerceAtLeast(1), color = green)

        // Authoritative page-keyed text renderer: eliminates stale ClickableText/FunctionReference capture!
        key(p.id, p.version, n) {
            var textLayout by remember(p.id, p.version, n) { mutableStateOf<TextLayoutResult?>(null) }
            val latestPage by rememberUpdatedState(currentPage)
            val latestDisplay by rememberUpdatedState(display)
            val latestSelect by rememberUpdatedState<(ReadingTokenRef) -> Unit> { tok ->
                selectedTokenId = tok.tokenId
            }

            Sheet(background = panelSubtle) {
                BasicText(
                    text = display,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = font.sp,
                        lineHeight = (font + spacing).sp,
                    ),
                    onTextLayout = { textLayout = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reader_page_text_$n")
                        .semantics { contentDescription = "Reading page ${n + 1} text" }
                        .pointerInput(p.id, p.version, n, currentPage) {
                            detectTapGestures { tapOffset ->
                                val layout = textLayout ?: return@detectTapGestures
                                val charOffset = layout.getOffsetForPosition(tapOffset)
                                val page = latestPage
                                val ann = latestDisplay
                                    .getStringAnnotations(tag = "tokenId", start = charOffset, end = charOffset)
                                    .firstOrNull()
                                    ?.let { page.tokenById[it.item] }
                                val resolved = ann ?: page.tokenAtUtf16Offset(charOffset)
                                if (resolved != null) {
                                    latestSelect(resolved)
                                }
                            }
                        },
                )
            }
        }

        if (!focus) {
            TextButton({ wordList = !wordList }) {
                Text(if (wordList) "Hide page words" else "Words on page ${n + 1} (${currentPage.tokens.size})")
            }
            if (wordList) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    currentPage.tokens.distinctBy { it.surface }.forEach { tok ->
                        key(tok.tokenId) {
                            OutlinedButton(
                                onClick = { selectedTokenId = tok.tokenId },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text(tok.surface) }
                        }
                    }
                }
            } else {
                Hint("Tap any German word directly on page ${n + 1} to inspect or save it to your Unknown Words Inbox.")
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (n > 0) {
                Secondary("Previous page", modifier = Modifier.weight(1f)) {
                    selectedTokenId = null
                    a.write { readerPosition(p.id, n - 1) }
                }
            }
            if (n < pages.lastIndex) {
                Primary("Next page", modifier = Modifier.weight(1f)) {
                    selectedTokenId = null
                    a.write { readerPosition(p.id, n + 1) }
                }
            }
        }

        if (!focus) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Secondary("Bookmark page ${n + 1}", modifier = Modifier.weight(1f)) {
                    a.write { readerPosition(p.id, n, true) }
                }
                mark?.bookmark?.let { b ->
                    TextButton({
                        selectedTokenId = null
                        a.write { readerPosition(p.id, b) }
                    }) { Text("Go to p.${b + 1}") }
                }
            }
            if (p.grammar.isNotEmpty() && currentPage.text.contains(p.quote)) {
                d.lessons.find { it.id == p.grammar }?.let { l ->
                    Sheet {
                        Label("Grammar in context")
                        Text(p.quote, color = greenText, fontWeight = FontWeight.Medium)
                        Hint(l.explanation)
                        Secondary("${l.title} · ${d.progress[l.id]?.status ?: "Not Started"}") { a.go("Lesson:${l.id}") }
                    }
                }
            }
        }
        if (p.questions.isNotEmpty()) {
            SuccessPrimary("Start comprehension (${p.questions.size} Qs)") { a.quiz(p.activity()) }
        } else {
            Sheet(background = panelSubtle) {
                Label("Comprehension Quiz")
                Hint("User-imported passages do not include an automatically graded answer key. Use word inspection and Unknown Inbox to harvest vocabulary.")
            }
        }
    }

    if (selectedToken != null) {
        val tok = selectedToken
        val v = d.index.lookup(tok.surface, p)
        val w = v?.word
        AlertDialog(
            onDismissRequest = { selectedTokenId = null },
            title = {
                Column {
                    Text(w?.german ?: tok.surface)
                    Text(
                        "Page ${tok.pageIndex + 1} · Surface: ${tok.surface}",
                        fontSize = 12.sp,
                        color = faint,
                    )
                }
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (w != null) {
                        Text(w.meaning, fontWeight = FontWeight.Medium, color = textMain)
                        Hint(
                            listOfNotNull(
                                w.pos.takeIf { it.isNotBlank() },
                                w.level.takeIf { it.isNotBlank() },
                                w.plural.takeIf { it.isNotBlank() }?.let { "Plural $it" },
                                usageScore(w.rank)?.let { "Usage $it/100" },
                            ).joinToString(" · "),
                        )
                        if (w.grammar.isNotBlank()) Hint(w.grammar)
                        if (v.fsrs != null) Hint("FSRS · ${v.fsrs.lowercase()}")
                        if (w.example.isNotBlank()) Text(w.example, fontSize = 13.sp, color = faint)
                        BadgePill(
                            when {
                                v.due -> "FSRS review due"
                                v.weak -> "Learning or weak FSRS card"
                                v.known -> "Familiar"
                                v.unseen -> "Unseen"
                                else -> "Selected or learning"
                            },
                            color = if (v.known) greenText else blue,
                            background = if (v.known) greenBg else blueSurface,
                        )
                        Secondary("Pronounce", voice.ready) { voice.play(w.german, 1f) }
                    } else {
                        Hint("No unambiguous dictionary match. Save the exact surface form and page-${tok.pageIndex + 1} sentence to your Inbox.")
                    }
                    Sheet(background = panelSubtle) {
                        Label("Source sentence (Page ${tok.pageIndex + 1})")
                        Text(tok.sentence, color = textMain, fontSize = 14.sp)
                    }
                    fun collectFromPage(label: String) {
                        a.write {
                            val key = collect(
                                surface = tok.surface,
                                id = w?.id,
                                source = p.id,
                                sentence = tok.sentence,
                                topic = p.topic,
                                pageIndex = tok.pageIndex,
                            )
                            if (label.isNotBlank()) {
                                db.execSQL("UPDATE academy_inbox SET label=? WHERE id=?", arrayOf(label, key))
                            }
                        }
                        selectedTokenId = null
                    }
                    Primary("Save to Unknown Inbox") { collectFromPage("Unknown") }
                    Secondary("Save for later") { collectFromPage("") }
                    if (w != null) {
                        Secondary("Add to today's learning") {
                            a.write {
                                collect(tok.surface, w.id, p.id, tok.sentence, p.topic, pageIndex = tok.pageIndex)
                                enqueue(listOf(w.id))?.let { error(it) }
                            }
                            selectedTokenId = null
                        }
                        Secondary("I know this") {
                            a.write { reclassify(w.id, 4) }
                            selectedTokenId = null
                        }
                        Secondary("Full dictionary entry") {
                            selectedTokenId = null
                            a.detail(w.id)
                        }
                        Secondary("Practice word") {
                            selectedTokenId = null
                            a.edit({
                                check(session() == null) { "Resume or finish the current vocabulary session first." }
                                db.delete("undo_step", null, null)
                                save(Session(Mode.Custom, listOf(w.id), Stage.Recognize, limit = 1))
                            }, a.study)
                        }
                    }
                }
            },
            confirmButton = { TextButton({ selectedTokenId = null }) { Text("Close") } },
        )
    }
}

@Composable
internal fun InboxScreen(d: AcademyData, a: AcademyActions) {
    val ctx = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("All") }
    var listFilter by rememberSaveable { mutableStateOf("All") }
    var archived by rememberSaveable { mutableStateOf(false) }
    var showDeferred by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf("Priority") }
    var ids by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var batchSize by rememberSaveable { mutableStateOf("35") }
    var limit by rememberSaveable { mutableIntStateOf(35) }
    var editing by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    var listEdit by rememberSaveable { mutableStateOf("Inbox") }
    var exportNote by rememberSaveable { mutableStateOf("") }

    val todayStr = d.today
    val tomorrowStr = remember(todayStr) { runCatching { LocalDate.parse(todayStr).plusDays(1).toString() }.getOrDefault(todayStr) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            a.write {
                ctx.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { exportInboxCsv(it) }
            }
            exportNote = "Inbox exported to CSV."
        }
    }

    val allLists = remember(d.inbox) { listOf("All") + d.inbox.map { it.listName }.distinct().sorted() }
    val visible = d.inbox.filter { w ->
        w.archived == archived &&
            (showDeferred || w.deferredUntil.isBlank() || w.deferredUntil <= todayStr) &&
            (topic == "All" || w.topic == topic) &&
            (listFilter == "All" || w.listName == listFilter) &&
            (w.name.contains(query, true) || w.label.contains(query, true) || w.sentence.contains(query, true))
    }.let { list ->
        when (sort) {
            "Newest" -> list.sortedByDescending { it.at }
            "Alphabetical" -> list.sortedBy { it.name.lowercase() }
            "Passage" -> list.sortedBy { it.source }
            else -> list
        }
    }
    val readyForNewStudy = remember(visible) {
        visible.filter { it.id != null && it.status !in listOf("Learning", "FSRS review", "Known") }
    }
    val batchN = batchSize.toIntOrNull()?.coerceIn(1, 100) ?: 35

    Page {
        SectionTitle("Unknown Words Inbox", a)
        Sheet(background = panelSubtle) {
            Label("Inbox Queue · Collected ≠ Mastered")
            val activeTotal = d.inbox.count { !it.archived }
            val deferredTotal = d.inbox.count { !it.archived && it.deferredUntil > todayStr }
            val inFsrs = d.inbox.count { !it.archived && it.status in listOf("Learning", "FSRS review") }
            Text("$activeTotal saved · ${readyForNewStudy.size} eligible now · $deferredTotal deferred · $inFsrs linked in FSRS", fontSize = 13.sp, color = textMain)
            Hint("Collect 100+ words while reading, then study a manageable batch (e.g. 35 today, defer next 35 tomorrow) without resetting existing FSRS cards.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pick("Batch size", batchSize, listOf("15", "25", "35", "50"), Modifier.weight(1f)) { batchSize = it }
                Secondary("Export CSV", modifier = Modifier.weight(1f)) { exportLauncher.launch("lexora-inbox.csv") }
            }
            if (exportNote.isNotEmpty()) Hint(exportNote, color = greenText)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Primary("Study $batchN today", enabled = readyForNewStudy.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    val picked = readyForNewStudy.take(batchN).mapNotNull { it.id }
                    a.learn(picked)
                }
                Secondary("Defer next $batchN", enabled = readyForNewStudy.size > batchN, modifier = Modifier.weight(1f)) {
                    val toDefer = readyForNewStudy.drop(batchN).take(batchN).map { it.key }
                    a.write { deferInbox(toDefer, tomorrowStr) }
                }
            }
        }

        EntryField("Search words, labels, or sentences", query) { query = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pick("List", listFilter, allLists, Modifier.weight(1f)) { listFilter = it }
            Pick("Sort", sort, listOf("Priority", "Newest", "Alphabetical", "Passage"), Modifier.weight(1f)) { sort = it }
        }
        Pick("Topic", topic, listOf("All") + d.inbox.map { it.topic }.distinct()) { topic = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ archived = !archived; ids = arrayListOf() }) {
                Text(if (archived) "Show active inbox" else "Show archived")
            }
            TextButton({ showDeferred = !showDeferred }) {
                Text(if (showDeferred) "Hide deferred" else "Show deferred")
            }
        }

        Secondary("Check visible ($batchN max · ${ids.size} checked)") {
            ids = ArrayList((ids + readyForNewStudy.take(batchN).mapNotNull { it.id }).distinct())
        }
        if (ids.isNotEmpty()) {
            Primary("Study ${ids.size} checked words") { a.learn(ids) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Secondary("Add to queue", modifier = Modifier.weight(1f)) {
                    val chosen = ids.toList()
                    a.write { enqueue(chosen)?.let { error(it) } }
                    ids = arrayListOf()
                }
                Secondary("Defer to tomorrow", modifier = Modifier.weight(1f)) {
                    val keys = visible.filter { it.id in ids }.map { it.key }
                    a.write { deferInbox(keys, tomorrowStr) }
                    ids = arrayListOf()
                }
            }
            TextButton({ ids = arrayListOf() }) { Text("Clear selection") }
        }

        visible.take(limit).forEach { w ->
            key(w.key) {
                Sheet {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        if (w.id != null) {
                            FilterChip(
                                selected = w.id in ids,
                                onClick = { ids = ArrayList(if (w.id in ids) ids - w.id else ids + w.id) },
                                label = { Text(w.name) },
                            )
                        } else {
                            Text(w.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = textMain)
                        }
                        BadgePill(
                            w.status,
                            color = if (w.status in listOf("FSRS review", "Known")) greenText else blue,
                            background = if (w.status in listOf("FSRS review", "Known")) greenBg else blueSurface,
                        )
                    }
                    val pageNote = if (w.pageIndex >= 0) "Page ${w.pageIndex + 1}" else ""
                    val passageTitle = d.readings.find { it.id == w.source }?.title ?: w.source
                    Hint(
                        listOf(
                            w.level.ifEmpty { "Unmatched" },
                            w.listName,
                            w.label,
                            if (w.deferredUntil > todayStr) "Deferred until ${w.deferredUntil}" else "",
                        ).filter(String::isNotEmpty).joinToString(" · "),
                    )
                    Hint(
                        listOf(
                            Instant.ofEpochMilli(w.at).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
                            passageTitle,
                            pageNote,
                        ).filter(String::isNotEmpty).joinToString(" · "),
                    )
                    if (w.sentence.isNotBlank()) Text(w.sentence, fontSize = 13.sp, color = textMain)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton({ editing = w.key; label = w.label; listEdit = w.listName }) { Text("Edit") }
                        if (w.id != null) TextButton({ a.detail(w.id) }) { Text("Dictionary") }
                        if (w.deferredUntil > todayStr) {
                            TextButton({ a.write { deferInbox(listOf(w.key), "") } }) { Text("Bring to today") }
                        }
                    }
                }
            }
        }
        if (visible.size > limit) Secondary("Show more (${visible.size - limit} remaining)") { limit += 35 }
    }

    d.inbox.find { it.key == editing }?.let { w ->
        var lemma by rememberSaveable(w.key) { mutableStateOf("") }
        var personal by rememberSaveable(w.key) { mutableStateOf(false) }
        var meaning by rememberSaveable(w.key) { mutableStateOf("") }
        var pos by rememberSaveable(w.key) { mutableStateOf("noun") }
        var level by rememberSaveable(w.key) { mutableStateOf("A1") }
        var article by rememberSaveable(w.key) { mutableStateOf("der") }
        AlertDialog(
            onDismissRequest = { editing = "" },
            title = { Text(w.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EntryField("Personal label", label) { label = it }
                    EntryField("Custom list name", listEdit) { listEdit = it.take(40) }
                    Secondary("Save label & list") {
                        a.write {
                            db.execSQL("UPDATE academy_inbox SET label=? WHERE id=?", arrayOf(label, w.key))
                            setInboxList(w.key, listEdit)
                        }
                        editing = ""
                    }
                    Secondary(if (w.priority == 0) "Raise priority" else "Normal priority") {
                        a.write { db.execSQL("UPDATE academy_inbox SET priority=? WHERE id=?", arrayOf(1 - w.priority, w.key)) }
                        editing = ""
                    }
                    Secondary(if (w.deferredUntil > todayStr) "Schedule for today" else "Defer to tomorrow") {
                        val next = if (w.deferredUntil > todayStr) "" else tomorrowStr
                        a.write { deferInbox(listOf(w.key), next) }
                        editing = ""
                    }
                    Secondary(if (w.archived) "Restore to inbox" else "Archive") {
                        a.write { db.execSQL("UPDATE academy_inbox SET archived=? WHERE id=?", arrayOf(if (w.archived) 0 else 1, w.key)) }
                        editing = ""
                        ids = ArrayList(ids - w.key)
                    }
                    if (w.id != null) {
                        Secondary("Mark known") {
                            a.write { reclassify(w.id, 4) }
                            editing = ""
                        }
                    } else {
                        EntryField("Find the dictionary lemma", lemma) { lemma = it }
                        if (lemma.isNotBlank()) {
                            d.index.entries.filter { it.word.lemma.contains(lemma, true) }.take(8).forEach { v ->
                                Secondary("${v.word.german} · ${v.word.meaning.take(45)}") {
                                    a.write { resolveInbox(w, v.word.id) }
                                    editing = ""
                                }
                            }
                        }
                        TextButton({ personal = !personal; if (lemma.isBlank()) lemma = w.name }) {
                            Text("Create a personal dictionary entry")
                        }
                        if (personal) {
                            Hint("Enter the dictionary form and meaning you have checked.")
                            EntryField("English meaning", meaning) { meaning = it }
                            Pick("Part of speech", pos, classes.keys.toList()) { pos = it }
                            Pick("Estimated level", level, levels) { level = it }
                            if (pos == "noun") Pick("Article", article, listOf("der", "die", "das")) { article = it }
                            Secondary("Save personal word", lemma.isNotBlank() && meaning.isNotBlank()) {
                                val fields = listOf(lemma.trim(), meaning, level, pos, if (pos == "noun") article else "", "Personal")
                                a.write {
                                    require(this.personal(fields)) { "This lemma already exists. Choose its dictionary entry above." }
                                    val id = requireNotNull(
                                        db.str(
                                            "SELECT id FROM word WHERE lemma=? AND source='Personal'",
                                            java.text.Normalizer.normalize(fields[0], java.text.Normalizer.Form.NFC),
                                        ),
                                    )
                                    resolveInbox(w, id)
                                }
                                editing = ""
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ editing = "" }) { Text("Close") } },
        )
    }
}

@Composable
internal fun AcademyDiscover(d: AcademyData, a: AcademyActions) {
    var level by rememberSaveable { mutableStateOf("A1") }
    var topic by rememberSaveable { mutableStateOf("All") }
    var group by rememberSaveable { mutableStateOf("Unseen") }
    var count by rememberSaveable { mutableStateOf("10") }
    var band by rememberSaveable { mutableStateOf("All") }
    var academic by rememberSaveable { mutableStateOf(false) }
    val results = remember(d.index, level, topic, group, count, band, academic) {
        d.index.entries.filter {
            it.word.level == level && (!academic || it.academic) && (topic == "All" || it.word.topic == topic) &&
                (band == "All" || it.word.rank in 1..band.toInt()) && when (group) {
                    "Weak" -> it.weak
                    "Unknown" -> !it.known
                    else -> it.unseen
                }
        }.sortedBy { if (it.word.rank > 0) it.word.rank else Int.MAX_VALUE }
            .take(count.toIntOrNull()?.coerceIn(1, 500) ?: 10)
    }
    Page {
        SectionTitle("Discover vocabulary", a)
        Pick("Level", level, levels) { level = it }
        Pick("Group", group, listOf("Unseen", "Unknown", "Weak")) { group = it }
        Pick("Topic", topic, listOf("All") + d.index.entries.map { it.word.topic }.distinct().sorted()) { topic = it }
        Pick("Frequency rank", band, listOf("All", "1000", "5000", "10000")) { band = it }
        FilterChip(academic, { academic = !academic }, label = { Text("Academic vocabulary") })
        EntryField("Number of words", count) { count = it.filter(Char::isDigit).take(3) }
        Hint("${results.size} catalog matches")
        if (results.isNotEmpty()) {
            Primary("Save list to inbox") {
                a.write { results.forEach { v -> collect(v.word.lemma, v.word.id, "Discovery", v.word.example, v.word.topic) } }
            }
            val fresh = results.filter { it.fsrs == null }
            if (fresh.isNotEmpty()) Secondary("Study new words in selection") { a.learn(fresh.map { it.word.id }) }
            val practice = results.filter { it.fsrs != null }
            if (practice.isNotEmpty()) {
                Secondary("Practice existing cards") {
                    a.edit({
                        check(session() == null) { "Resume or finish the current vocabulary session first." }
                        val ids = practice.map { it.word.id }
                        db.delete("undo_step", null, null)
                        save(Session(Mode.Custom, ids, Stage.Recognize, limit = ids.size))
                    }, a.study)
                }
            }
        }
        results.forEach { v ->
            Sheet {
                Text(v.word.german)
                Hint(v.word.meaning)
                TextButton({ a.detail(v.word.id) }) { Text("Dictionary entry") }
            }
        }
    }
}
