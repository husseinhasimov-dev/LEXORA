"""Generates and validates app/src/main/assets/syllabus-190-days.json from Appendix A
of LEXORA_Focused_Learning_Master_Prompt_190_Days.md.

Maps all 190 days (27 weeks + Day 190 reassessment) to validated in-app grammar lessons,
canonical reading topics, length bands, CEFR stages, weekly cumulative checkpoints,
and optional external Digital TestDaF skill slots.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SPEC = ROOT / "LEXORA_Focused_Learning_Master_Prompt_190_Days.md"
OUT = ROOT / "app/src/main/assets/syllabus-190-days.json"

CANONICAL_TOPICS = [
    "Everyday life",
    "University and education",
    "Science and technology",
    "Computer science and AI",
    "Economics and business",
    "Politics and society",
    "Geography and history",
    "Culture and travel",
    "Environment and climate",
    "Health and wellbeing",
    "Academic German",
    "TestDaF-oriented academic themes",
]

# Explicit mapping from Appendix A grammar titles -> (lessonId, mappingType)
# mappingType: "direct" (dedicated lesson), "cumulative" (weekly mixed quiz),
#              "applied" (mapped to closely related lesson, disclosed honestly), "reassessment"
GRAMMAR_MAP = {
    # Week 1
    "Personal pronouns and sein": ("pronouns", "direct"),
    "haben; singular and plural agreement": ("sein", "direct"),
    "Regular Präsens conjugation": ("present", "direct"),
    "Verb-second and basic sentence order": ("order", "direct"),
    "W-questions, yes/no questions": ("questions", "direct"),
    "Mixed A1 foundation quiz + corrections": ("pronouns", "cumulative"),
    # Week 2
    "der/die/das; noun gender patterns": ("articles", "direct"),
    "Noun plurals and articles": ("plural", "direct"),
    "nicht versus kein": ("negation", "direct"),
    "Nominativ versus Akkusativ": ("accusative", "direct"),
    "Accusative personal pronouns": ("pronouns", "applied"),
    "A1 noun/case checkpoint": ("accusative", "cumulative"),
    # Week 3
    "können and müssen": ("modals", "direct"),
    "wollen and möchten": ("modals", "direct"),
    "dürfen and sollen": ("modals", "direct"),
    "mögen and combined modal practice": ("modals", "applied"),
    "Separable verbs in main clauses": ("separable", "direct"),
    "Modal verbs delayed checkpoint": ("modals", "cumulative"),
    # Week 4
    "Dative articles and noun patterns": ("dative", "direct"),
    "Dative personal pronouns": ("dative_pronouns", "direct"),
    "Common dative verbs": ("dative_pronouns", "direct"),
    "Two-object verb patterns": ("cases", "direct"),
    "Two-way prepositions: location vs direction": ("location", "direct"),
    "Accusative/dative discrimination assessment": ("cases", "cumulative"),
    # Week 5
    "Perfekt with haben": ("perfekt", "direct"),
    "Perfekt with sein": ("perfekt_aux", "direct"),
    "Frequent irregular participles": ("perfekt_aux", "direct"),
    "Separable and inseparable past forms": ("perfekt_aux", "applied"),
    "Past-time adverbs and story sequencing": ("time_prepositions", "applied"),
    "Perfekt story reconstruction and test": ("perfekt", "cumulative"),
    # Week 6
    "weil clauses": ("subordinate", "direct"),
    "dass clauses": ("subordinate", "direct"),
    "wenn conditions and routines": ("temporal", "direct"),
    "als for single past events": ("temporal", "direct"),
    "obwohl contrast introduction": ("connectors", "applied"),
    "Mixed subordinate clause assessment": ("subordinate", "cumulative"),
    # Week 7
    "Comparative adjectives": ("comparison", "direct"),
    "Superlatives in context": ("comparison", "applied"),
    "Adjective endings: nominative basic": ("endings", "direct"),
    "Adjective endings: accusative basic": ("endings", "direct"),
    "Adjective endings: dative introduction": ("endings", "direct"),
    "Description and comparison checkpoint": ("endings", "cumulative"),
    # Week 8
    "Reflexive verbs in daily routines": ("reflexive", "direct"),
    "Verb + preposition combinations introduction": ("verbprep", "direct"),
    "Indirect questions (ob/w-)": ("indirect", "direct"),
    "Infinitive with zu introduction": ("infinitive", "direct"),
    "Connectors: deshalb, trotzdem, außerdem": ("adverb_connectors", "direct"),
    "A2 verb-pattern integrated test": ("adverb_connectors", "cumulative"),
    # Week 9
    "Mixed nominative/accusative/dative": ("cases", "applied"),
    "Perfekt versus common Präteritum": ("preterite", "direct"),
    "Adjective endings mixed": ("endings", "applied"),
    "Subordinate clauses mixed": ("subordinate", "applied"),
    "Word order with multiple clauses": ("middle", "applied"),
    "A2 cumulative diagnostic A": ("cases", "cumulative"),
    # Week 10
    "Genitive introduction": ("genitive", "direct"),
    "Relative clauses in nominative": ("relative", "direct"),
    "Relative clauses in accusative": ("relative", "direct"),
    "Relative clauses in dative introduction": ("relative", "direct"),
    "Passive present introduction": ("passive", "direct"),
    "A2→B1 transfer checkpoint": ("relative", "cumulative"),
    # Week 11
    "bevor and nachdem": ("temporal_clauses", "direct"),
    "während and seitdem": ("temporal_clauses", "direct"),
    "bis and sobald": ("temporal_clauses", "direct"),
    "wenn versus als revision": ("temporal", "direct"),
    "Past narrative: Präteritum + Perfekt": ("preterite", "applied"),
    "Temporal-clause test": ("temporal_clauses", "cumulative"),
    # Week 12
    "Konjunktiv II with würde": ("conditional", "direct"),
    "hätte and wäre": ("conditional", "direct"),
    "Modal verbs in Konjunktiv II": ("modal_perfekt", "applied"),
    "Polite requests and advice": ("conditional", "direct"),
    "Hypothetical situations and wishes": ("conditional", "applied"),
    "Konjunktiv II diagnostic": ("conditional", "cumulative"),
    # Week 13
    "Passive Präsens": ("passive", "direct"),
    "Passive Präteritum": ("passive", "direct"),
    "Passive with modals": ("advpassive", "direct"),
    "von versus durch": ("passive", "applied"),
    "Passive and active transformations": ("advpassive", "applied"),
    "Passive assessment": ("passive", "cumulative"),
    # Week 14
    "um ... zu": ("purpose", "direct"),
    "ohne ... zu": ("infinitive_clauses", "direct"),
    "anstatt ... zu": ("infinitive_clauses", "direct"),
    "Infinitive structures versus damit": ("infinitive_clauses", "direct"),
    "da-/wo- compounds": ("da_wo_compounds", "direct"),
    "Mixed infinitive and reference test": ("infinitive_clauses", "cumulative"),
    # Week 15
    "Adjective declension revision": ("endings", "applied"),
    "Genitive case in context": ("genitive", "direct"),
    "Relative pronouns and prepositions": ("rel_prep", "direct"),
    "Participles used as adjectives intro": ("participle_adjectives", "direct"),
    "Nominalization introduction": ("nominal", "direct"),
    "Complex noun phrase checkpoint": ("participle_adjectives", "cumulative"),
    # Week 16
    "weil, denn, deshalb contrast": ("causal_contrast", "direct"),
    "obwohl, trotzdem, dennoch": ("causal_contrast", "direct"),
    "einerseits ... andererseits": ("argument", "direct"),
    "deshalb, daher, somit": ("connectors", "direct"),
    "Reference across paragraphs": ("testdaf_reading_syntax", "applied"),
    "Argumentation and cohesion assessment": ("causal_contrast", "cumulative"),
    # Week 17
    "B1 case/tense mastery correction": ("n_declension", "applied"),
    "B1 subordinate clause reconstruction": ("causal_contrast", "applied"),
    "B1 argument structure practice": ("argument", "applied"),
    "B1 contextual grammar mixed test": ("relative", "cumulative"),
    "B1 timed reading analysis": ("testdaf_reading_syntax", "applied"),
    "B1 cumulative diagnostic B": ("causal_contrast", "cumulative"),
    # Week 18
    "Advanced passive and impersonal constructions": ("advpassive", "direct"),
    "Passive alternatives with man/sein + zu": ("passive_alternatives", "direct"),
    "Participial modifiers introduction": ("extended_attributes", "direct"),
    "Nominal phrase unpacking": ("nominal", "direct"),
    "Complex grammar identification in academic texts": ("extended_attributes", "applied"),
    "B2 passive and nominalization test": ("passive_alternatives", "cumulative"),
    # Week 19
    "Konjunktiv I recognition": ("konjunktiv1", "direct"),
    "Reported speech with dass": ("konjunktiv1", "direct"),
    "Konjunktiv II in past hypotheticals": ("pastconditional", "direct"),
    "Distancing and source attribution": ("hedging_sources", "direct"),
    "Reported claims and factual claims": ("subjective_modals", "direct"),
    "Reported speech checkpoint": ("konjunktiv1", "cumulative"),
    # Week 20
    "Advanced relative constructions": ("rel_prep", "direct"),
    "Prepositional relative clauses": ("rel_prep", "direct"),
    "Subordinate clause stacks": ("connectors", "applied"),
    "Participial clauses recognition": ("extended_attributes", "direct"),
    "Information structure and emphasis": ("proportional", "applied"),
    "Complex sentence comprehension test": ("rel_prep", "cumulative"),
    # Week 21
    "Verb-to-noun transformations": ("nominal", "direct"),
    "Noun-to-verb unpacking": ("nominal", "direct"),
    "Funktionsverbgefüge introduction": ("formal", "direct"),
    "Academic collocations": ("formal", "direct"),
    "Nominal style vs verbal style": ("nominal", "applied"),
    "Academic style comprehension test": ("formal", "cumulative"),
    # Week 22
    "Concession and qualification": ("argument", "direct"),
    "Cause-effect expressions": ("connectors", "direct"),
    "Comparison and contrast": ("proportional", "direct"),
    "Claim versus evidence": ("hedging_sources", "direct"),
    "Paragraph cohesion and reference": ("testdaf_reading_syntax", "direct"),
    "Argument mapping assessment": ("argument", "cumulative"),
    # Week 23
    "Mixed B2 grammar weaknesses": ("advpassive", "applied"),
    "Dense academic sentence analysis": ("extended_attributes", "applied"),
    "Timed comprehension and inference": ("testdaf_reading_syntax", "applied"),
    "Source comparison grammar": ("hedging_sources", "applied"),
    "B2 cumulative topic tests": ("formal", "cumulative"),
    "B2 reading diagnostic C": ("testdaf_reading_syntax", "cumulative"),
    # Week 24
    "Academic connectors and signposting": ("connectors", "applied"),
    "Nominalizations in research articles": ("nominal", "applied"),
    "Defining concepts precisely": ("formal", "applied"),
    "Descriptions of processes and findings": ("passive_alternatives", "applied"),
    "Recognizing hedging and qualification": ("hedging_sources", "direct"),
    "Academic reading checkpoint": ("hedging_sources", "cumulative"),
    # Week 25
    "Claims and counterclaims": ("argument", "applied"),
    "Evidence and citations": ("hedging_sources", "direct"),
    "Inferring purpose and stance": ("subjective_modals", "applied"),
    "Reading graphs alongside prose": ("proportional", "applied"),
    "Comparing two sources": ("hedging_sources", "applied"),
    "Academic multi-source assessment": ("argument", "cumulative"),
    # Week 26
    "Digital reading task: gap text": ("testdaf_reading_syntax", "direct"),
    "Arrange text sections": ("testdaf_reading_syntax", "direct"),
    "Read and answer multiple choice": ("testdaf_reading_syntax", "direct"),
    "Match speech acts and categories": ("hedging_sources", "applied"),
    "Match statements to concept pairs": ("formal", "applied"),
    "Find errors in summaries; weekly diagnostic": ("testdaf_reading_syntax", "cumulative"),
    # Week 27
    "Review strongest persistent grammar errors": ("cases", "cumulative"),
    "Revisit weakest reading level": ("testdaf_reading_syntax", "applied"),
    "Target vocabulary backlog and due reviews": ("formal", "applied"),
    "Timed mixed academic reading": ("extended_attributes", "applied"),
    "Unseen diagnostic plus analysis": ("hedging_sources", "cumulative"),
    "Complete summary and next 30-day plan": ("testdaf_reading_syntax", "cumulative"),
}


def infer_topic(reading_theme: str, stage: str) -> str:
    low = reading_theme.lower()
    if any(k in low for k in ["testdaf", "digital", "gap text", "categorization", "multi-text", "summary"]):
        return "TestDaF-oriented academic themes"
    if any(k in low for k in ["computer", "ai", "automation", "online", "technology", "technical"]):
        return "Computer science and AI"
    if any(k in low for k in ["climate", "environment", "recycling", "energy", "resources"]):
        return "Environment and climate"
    if any(k in low for k in ["econom", "budget", "labor", "business", "financing", "inequality", "shopping", "supermarket", "products"]):
        return "Economics and business"
    if any(k in low for k in ["university", "campus", "student", "course", "exam", "education", "teacher", "scholarship", "library", "enrollment", "study"]):
        return "University and education"
    if any(k in low for k in ["science", "research", "experiment", "stem", "methodology", "evidence", "statistics"]):
        return "Science and technology"
    if any(k in low for k in ["health", "healthy", "healthcare"]):
        return "Health and wellbeing"
    if any(k in low for k in ["history", "city", "transport", "train", "journey", "museum", "trip", "weekend", "urban"]):
        return "Geography and history"
    if any(k in low for k in ["politics", "policy", "societ", "migration", "community", "institution", "media", "public", "debate", "ethics", "viewpoints"]):
        return "Politics and society"
    if any(k in low for k in ["academic", "abstract", "citation", "report", "synthesis", "grant", "discipline"]):
        return "Academic German"
    if stage == "Academic":
        return "Academic German"
    return "Everyday life"


def infer_stage(week_num: int) -> str:
    if week_num <= 2:
        return "A1"
    if week_num <= 10:
        return "A2"
    if week_num <= 17:
        return "B1"
    if week_num <= 23:
        return "B2"
    return "Academic"


def infer_length(desc: str, week_num: int, weekday: str) -> str:
    low = desc.lower()
    if weekday == "Sunday" and week_num >= 18:
        return "Long"
    if "long/academic" in low or week_num >= 18:
        return "Long"
    if "medium/long" in low or week_num >= 9:
        return "Medium"
    return "Short"


def main():
    text = SPEC.read_text(encoding="utf-8")
    week_headers = {}
    current_week = 0
    week_emphasis = {}
    lines = text.splitlines()
    day_entries = []
    study_day_counter = 0
    ext_skills = ["Hören", "Schreiben", "Sprechen"]

    week_re = re.compile(r"^## Week (\d+): (.+)$")
    emph_re = re.compile(r"\*\*Weekly emphasis:\*\*\s*(.+)$")
    day_re = re.compile(r"^- \*\*Day (\d+) · (\w+)( \(rest\))?:\*\* (.+)$")

    for line in lines:
        wm = week_re.match(line)
        if wm:
            current_week = int(wm.group(1))
            week_headers[current_week] = wm.group(2).strip()
            continue
        em = emph_re.search(line)
        if em and current_week:
            week_emphasis[current_week] = em.group(1).strip()
            continue
        dm = day_re.match(line)
        if dm:
            day_num = int(dm.group(1))
            weekday = dm.group(2)
            is_rest = dm.group(3) is not None
            body = dm.group(4).strip()
            stage = infer_stage(current_week)

            if is_rest:
                day_entries.append({
                    "dayIndex": day_num,
                    "studyDayNumber": None,
                    "week": current_week,
                    "weekTitle": week_headers[current_week],
                    "weeklyEmphasis": week_emphasis.get(current_week, ""),
                    "templateWeekday": weekday,
                    "isRestTemplate": True,
                    "stage": stage,
                    "cefrLevel": "B2" if stage == "Academic" else stage,
                    "grammarTitle": "Rest & optional review",
                    "grammarTopicId": "",
                    "mappingType": "rest",
                    "readingTheme": "Optional light review",
                    "readingTopic": "Everyday life",
                    "readingLengthBand": "Short",
                    "suggestedNewWords": 0,
                    "comprehensionTarget": 0,
                    "isWeeklyCheckpoint": False,
                    "externalSkill": "",
                    "notes": body,
                })
            else:
                study_day_counter += 1
                gm = re.search(r"Grammar \*\*([^*]+)\*\*", body)
                rm = re.search(r"Reading \*\*([^*]+)\*\*", body)
                nm = re.search(r"\*\*(\d+) new words\*\*", body)
                assert gm and rm and nm, f"Failed parsing Day {day_num}: {body}"
                g_title = gm.group(1).strip()
                r_theme = rm.group(1).strip()
                new_words = int(nm.group(1))
                assert g_title in GRAMMAR_MAP, f"Unmapped grammar title on Day {day_num}: {g_title}"
                g_id, m_type = GRAMMAR_MAP[g_title]
                topic = infer_topic(r_theme, stage)
                assert topic in CANONICAL_TOPICS
                length_band = infer_length(body, current_week, weekday)
                is_sunday = weekday == "Sunday"
                day_entries.append({
                    "dayIndex": day_num,
                    "studyDayNumber": study_day_counter,
                    "week": current_week,
                    "weekTitle": week_headers[current_week],
                    "weeklyEmphasis": week_emphasis.get(current_week, ""),
                    "templateWeekday": weekday,
                    "isRestTemplate": False,
                    "stage": stage,
                    "cefrLevel": "B2" if stage == "Academic" else stage,
                    "grammarTitle": g_title,
                    "grammarTopicId": g_id,
                    "mappingType": m_type,
                    "readingTheme": r_theme,
                    "readingTopic": topic,
                    "readingLengthBand": length_band,
                    "suggestedNewWords": new_words,
                    "comprehensionTarget": 8 if is_sunday else 5,
                    "isWeeklyCheckpoint": is_sunday,
                    "externalSkill": ext_skills[(study_day_counter - 1) % 3],
                    "notes": "Weekly cumulative revision and timed reading checkpoint." if is_sunday else "Daily grammar lesson, reading comprehension, FSRS reviews, and error log.",
                })

    # Add Day 190 — Reassessment and next-cycle planning
    study_day_counter += 1
    day_entries.append({
        "dayIndex": 190,
        "studyDayNumber": study_day_counter,
        "week": 28,
        "weekTitle": "Reassessment and next-cycle planning",
        "weeklyEmphasis": "Recheck all 4 Digital TestDaF skill evidence categories and generate next 30-day editable plan.",
        "templateWeekday": "Monday",
        "isRestTemplate": False,
        "stage": "Academic",
        "cefrLevel": "B2",
        "grammarTitle": "4-skill reassessment & next 30-day cycle planning",
        "grammarTopicId": "testdaf_reading_syntax",
        "mappingType": "reassessment",
        "readingTheme": "Full diagnostic evidence review",
        "readingTopic": "TestDaF-oriented academic themes",
        "readingLengthBand": "Long",
        "suggestedNewWords": 10,
        "comprehensionTarget": 8,
        "isWeeklyCheckpoint": True,
        "externalSkill": "Hören / Schreiben / Sprechen external diagnostic check",
        "notes": "Recheck all 4 TestDaF skill evidence categories (unassessed = UNKNOWN), review 7/30/90-day trends, and generate editable next 30-day calendar. Do not guarantee TDN4.",
    })

    # Attach weekTopicIds to each weekly checkpoint so Sunday cumulative quizzes pull that week's real topics
    by_week = {}
    for e in day_entries:
        if not e["isRestTemplate"] and not e["isWeeklyCheckpoint"] and e["grammarTopicId"]:
            by_week.setdefault(e["week"], []).append(e["grammarTopicId"])
    for e in day_entries:
        if e["isWeeklyCheckpoint"]:
            wk_topics = list(dict.fromkeys(by_week.get(e["week"], [e["grammarTopicId"]])))
            e["weekTopicIds"] = wk_topics
        else:
            e["weekTopicIds"] = [e["grammarTopicId"]] if e["grammarTopicId"] else []

    assert len(day_entries) == 190, f"Expected 190 days, got {len(day_entries)}"
    assert [e["dayIndex"] for e in day_entries] == list(range(1, 191))
    study_days = [e for e in day_entries if not e["isRestTemplate"]]
    rest_days = [e for e in day_entries if e["isRestTemplate"]]
    assert len(rest_days) == 27
    assert len(study_days) == 163

    payload = {
        "version": 1,
        "totalDays": 190,
        "totalStudyDays": len(study_days),
        "totalTemplateRestDays": len(rest_days),
        "sourceNote": "Reference starter curriculum from Appendix A. Remapped dynamically to the learner's real calendar, rest weekdays, energy level, and target exam date. Not a promise of TDN4.",
        "days": day_entries,
    }
    OUT.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"OK: wrote {OUT} ({len(day_entries)} days: {len(study_days)} study + {len(rest_days)} template rest)")


if __name__ == "__main__":
    main()
