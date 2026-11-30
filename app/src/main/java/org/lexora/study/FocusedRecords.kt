package org.lexora.study

import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.time.DayOfWeek
import java.time.LocalDate

internal val focusedTables = listOf(
    "daily_plan",
    "daily_plan_task",
    "grammar_recall_schedule",
    "user_reading",
)

private fun SQLiteDatabase.hasColumn(table: String, column: String): Boolean =
    rows("PRAGMA table_info($table)") { it.getString(1) }.any { it == column }

internal fun createFocusedSchema(db: SQLiteDatabase) {
    db.execSQL(
        """CREATE TABLE IF NOT EXISTS daily_plan(
            day TEXT PRIMARY KEY,
            plan_id TEXT NOT NULL,
            version INTEGER NOT NULL DEFAULT 1,
            weekday TEXT NOT NULL,
            is_rest INTEGER NOT NULL DEFAULT 0,
            available_minutes INTEGER NOT NULL,
            energy TEXT NOT NULL DEFAULT 'NORMAL',
            syllabus_day INTEGER,
            grammar_topic_id TEXT NOT NULL DEFAULT '',
            grammar_title TEXT NOT NULL DEFAULT '',
            grammar_review_ids TEXT NOT NULL DEFAULT '[]',
            new_vocab_target INTEGER NOT NULL DEFAULT 0,
            due_fsrs_count INTEGER NOT NULL DEFAULT 0,
            reading_passage_id TEXT NOT NULL DEFAULT '',
            reading_level TEXT NOT NULL DEFAULT 'A1',
            reading_topic TEXT NOT NULL DEFAULT '',
            reading_length TEXT NOT NULL DEFAULT 'Short',
            reading_q_target INTEGER NOT NULL DEFAULT 5,
            vocab_minutes INTEGER NOT NULL DEFAULT 0,
            grammar_minutes INTEGER NOT NULL DEFAULT 0,
            reading_minutes INTEGER NOT NULL DEFAULT 0,
            review_minutes INTEGER NOT NULL DEFAULT 0,
            external_minutes INTEGER NOT NULL DEFAULT 0,
            external_tasks TEXT NOT NULL DEFAULT '[]',
            source TEXT NOT NULL DEFAULT 'auto',
            locked TEXT NOT NULL DEFAULT '[]',
            rationale TEXT NOT NULL DEFAULT '',
            missed INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )"""
    )
    db.execSQL(
        """CREATE TABLE IF NOT EXISTS daily_plan_task(
            id TEXT PRIMARY KEY,
            plan_day TEXT NOT NULL REFERENCES daily_plan(day) ON DELETE CASCADE,
            sort_order INTEGER NOT NULL,
            skill TEXT NOT NULL,
            title TEXT NOT NULL,
            subtitle TEXT NOT NULL DEFAULT '',
            content_id TEXT NOT NULL DEFAULT '',
            content_version INTEGER NOT NULL DEFAULT 1,
            target_count INTEGER NOT NULL DEFAULT 1,
            planned_minutes INTEGER NOT NULL DEFAULT 10,
            status TEXT NOT NULL DEFAULT 'pending',
            locked INTEGER NOT NULL DEFAULT 0,
            is_optional INTEGER NOT NULL DEFAULT 0,
            is_external INTEGER NOT NULL DEFAULT 0,
            evidence_type TEXT NOT NULL DEFAULT 'activity record',
            active_ms INTEGER,
            score_num INTEGER,
            score_den INTEGER,
            completed_at INTEGER,
            route TEXT NOT NULL DEFAULT ''
        )"""
    )
    db.execSQL("CREATE INDEX IF NOT EXISTS daily_plan_task_day ON daily_plan_task(plan_day, sort_order)")
    db.execSQL(
        """CREATE TABLE IF NOT EXISTS grammar_recall_schedule(
            topic_id TEXT PRIMARY KEY,
            stage_index INTEGER NOT NULL DEFAULT 0,
            next_due_day TEXT NOT NULL DEFAULT '',
            last_assessed_at INTEGER NOT NULL DEFAULT 0,
            last_score_num INTEGER NOT NULL DEFAULT 0,
            last_score_den INTEGER NOT NULL DEFAULT 0,
            skipped_diagnostic INTEGER NOT NULL DEFAULT 0,
            updated_at INTEGER NOT NULL
        )"""
    )
    db.execSQL(
        """CREATE TABLE IF NOT EXISTS user_reading(
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            level TEXT NOT NULL DEFAULT 'B1',
            topic TEXT NOT NULL DEFAULT 'Everyday life',
            text TEXT NOT NULL,
            source_label TEXT NOT NULL DEFAULT 'User imported',
            version INTEGER NOT NULL DEFAULT 1,
            created_at INTEGER NOT NULL
        )"""
    )
    if (db.str("SELECT name FROM sqlite_master WHERE type='table' AND name='academy_inbox'") != null) {
        if (!db.hasColumn("academy_inbox", "page_index")) {
            db.execSQL("ALTER TABLE academy_inbox ADD COLUMN page_index INTEGER NOT NULL DEFAULT -1")
        }
        if (!db.hasColumn("academy_inbox", "list_name")) {
            db.execSQL("ALTER TABLE academy_inbox ADD COLUMN list_name TEXT NOT NULL DEFAULT 'Inbox'")
        }
        if (!db.hasColumn("academy_inbox", "deferred_until")) {
            db.execSQL("ALTER TABLE academy_inbox ADD COLUMN deferred_until TEXT NOT NULL DEFAULT ''")
        }
    }
    if (db.str("SELECT name FROM sqlite_master WHERE type='table' AND name='intelligence_alert_state'") != null) {
        if (!db.hasColumn("intelligence_alert_state", "snoozed_until")) {
            db.execSQL("ALTER TABLE intelligence_alert_state ADD COLUMN snoozed_until TEXT NOT NULL DEFAULT ''")
        }
    }
}

internal val grammarRecallIntervalsDays = listOf(1, 3, 7, 14, 30)

internal data class GrammarRecallState(
    val topicId: String,
    val stageIndex: Int,
    val nextDueDay: String,
    val lastAssessedAt: Long,
    val lastScoreNum: Int,
    val lastScoreDen: Int,
    val skippedDiagnostic: Boolean,
)

internal fun StudyRepository.grammarRecallStates(): Map<String, GrammarRecallState> =
    db.rows("SELECT topic_id, stage_index, next_due_day, last_assessed_at, last_score_num, last_score_den, skipped_diagnostic FROM grammar_recall_schedule") { c ->
        GrammarRecallState(
            topicId = c.getString(0),
            stageIndex = c.getInt(1),
            nextDueDay = c.getString(2),
            lastAssessedAt = c.getLong(3),
            lastScoreNum = c.getInt(4),
            lastScoreDen = c.getInt(5),
            skippedDiagnostic = c.getInt(6) != 0,
        )
    }.associateBy { it.topicId }

internal fun StudyRepository.advanceGrammarRecall(
    topicId: String,
    passed: Boolean,
    scoreNum: Int,
    scoreDen: Int,
    today: LocalDate = LocalDate.parse(day()),
) = db.tx {
    val existing = grammarRecallStates()[topicId]
    val nextStage = if (passed) {
        ((existing?.stageIndex ?: -1) + 1).coerceIn(0, grammarRecallIntervalsDays.lastIndex)
    } else {
        0
    }
    val daysUntilNext = grammarRecallIntervalsDays[nextStage].toLong()
    val nextDue = today.plusDays(daysUntilNext).toString()
    db.execSQL(
        """INSERT OR REPLACE INTO grammar_recall_schedule(
            topic_id, stage_index, next_due_day, last_assessed_at, last_score_num, last_score_den, skipped_diagnostic, updated_at
        ) VALUES(?,?,?,?,?,?,0,?)""",
        arrayOf(topicId, nextStage, nextDue, now(), scoreNum, scoreDen, now()),
    )
}

internal fun StudyRepository.markGrammarDiagnosticSkipped(topicId: String, skipped: Boolean = true) = db.tx {
    val existing = grammarRecallStates()[topicId]
    db.execSQL(
        """INSERT OR REPLACE INTO grammar_recall_schedule(
            topic_id, stage_index, next_due_day, last_assessed_at, last_score_num, last_score_den, skipped_diagnostic, updated_at
        ) VALUES(?,?,?,?,?,?,?,?)""",
        arrayOf(
            topicId,
            existing?.stageIndex ?: 0,
            existing?.nextDueDay.orEmpty(),
            existing?.lastAssessedAt ?: 0L,
            existing?.lastScoreNum ?: 0,
            existing?.lastScoreDen ?: 0,
            if (skipped) 1 else 0,
            now(),
        ),
    )
}

internal fun StudyRepository.saveUserReading(
    title: String,
    level: String,
    topic: String,
    text: String,
    sourceLabel: String = "User imported (personal text)",
): Reading = db.tx {
    val cleanTitle = title.trim().take(120)
    val cleanText = text.trim()
    require(cleanTitle.isNotEmpty() && cleanText.length >= 20) { "Provide a title and at least 20 characters of German text." }
    val id = "user-" + java.util.UUID.randomUUID().toString().take(8)
    db.execSQL(
        "INSERT INTO user_reading(id, title, level, topic, text, source_label, version, created_at) VALUES(?,?,?,?,?,?,1,?)",
        arrayOf(id, cleanTitle, level.takeIf { it in levels } ?: "B1", topic.ifBlank { "Everyday life" }, cleanText, sourceLabel, now()),
    )
    Reading(id, cleanTitle, level.takeIf { it in levels } ?: "B1", topic.ifBlank { "Everyday life" }, cleanText, emptyList(), emptyMap(), "", "", 1, sourceLabel, true)
}

internal fun StudyRepository.deleteUserReading(id: String) = db.tx {
    db.delete("user_reading", "id=?", arrayOf(id))
}

internal fun StudyRepository.userReadings(): List<Reading> =
    db.rows("SELECT id, title, level, topic, text, source_label, version FROM user_reading ORDER BY created_at DESC") { c ->
        Reading(
            id = c.getString(0),
            title = c.getString(1),
            level = c.getString(2),
            topic = c.getString(3),
            text = c.getString(4),
            questions = emptyList(),
            forms = emptyMap(),
            grammar = "",
            quote = "",
            version = c.getInt(6),
            sourceLabel = c.getString(5),
            isUserImported = true,
        )
    }

internal fun StudyRepository.snoozeAlert(fingerprint: String, untilDay: LocalDate) {
    db.execSQL(
        "INSERT OR REPLACE INTO intelligence_alert_state(fingerprint, status, updated_at, snoozed_until) VALUES(?,?,?,?)",
        arrayOf(fingerprint, "snoozed", now(), untilDay.toString()),
    )
}

internal fun StudyRepository.alertStatesWithSnooze(): Map<String, Triple<String, Long, String>> =
    db.rows("SELECT fingerprint, status, updated_at, snoozed_until FROM intelligence_alert_state") { c ->
        c.getString(0) to Triple(c.getString(1), c.getLong(2), c.getString(3).orEmpty())
    }.toMap()
