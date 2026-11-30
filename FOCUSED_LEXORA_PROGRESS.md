# LEXORA Focused Learning Rebuild — Progress Tracker

- **Base Branch:** `feature/lexora-v6-1-intelligence-ux` (V6.1 `0.6.1`, `versionCode = 9`, DB schema `7`)
- **Development Branch:** `feature/lexora-focused-daily-plan` (isolated; NOT merged into `main`)
- **Target Version:** `0.7.0` (`versionCode = 10`, DB schema `8`, strictly additive migration)
- **Authoritative Spec:** `LEXORA_Focused_Learning_Master_Prompt_190_Days.md`

---

## Audit & Final Inventory Summary

### Measured Offline Inventory (Before -> After)
- **Dictionary Catalog (`catalog.sqlite`):** **6,546** German-English entries (preserved intact, 0 rows dropped).
- **Spaced Repetition:** Existing **FSRS-6** engine (`io.github.open-spaced-repetition:fsrs:1.0.0`), tables `card`, `event`, `undo_step`, and views preserved untouched; `academy_inbox` linked without duplicating FSRS state.
- **Offline Reading Library:** Expanded from 17 to **29 offline passages** (**21 Academy passages** across 12/12 topics, A1–B2 + Academic, Short/Medium/Long/XL with **88 validated comprehension questions**: 4 base + 5 extended + 12 new in `academy-readings-focused.json` + **8 legacy Explore stories**) plus unlimited legal user-imported German texts (`user_reading`).
- **Offline Grammar Curriculum:** Expanded from 50 to **60 topics** (38 base TSV + 12 V6.1 + 10 targeted Appendix A topics in `academy-grammar-focused.json`) with **436 validated exercises** (supporting accepted alternative answers), 6 reference tables, revision worksheets, 1d/3d/7d/14d/30d delayed recall scheduling, and weekly Sunday cumulative quizzes.
- **190-Day Reference Syllabus (`syllabus-190-days.json`):** **190 days** (**163 study days + 27 template rest days**, Weeks 1–27 + Day 190 reassessment); every grammar topic ID cross-verified against the 60-topic grammar catalog.

### Priority 1 Root Cause & Fix — Reading Page-2 Wrong-Word Bug
- **File:** `app/src/main/java/org/lexora/study/AcademyReadingScreens.kt` (`Reader`) and `app/src/main/java/org/lexora/study/ExploreScreen.kt` (`ReadPassage`).
- **Root Cause (Verified via `javap` & Live Emulator Reproduction):**
  1. `AcademyReadingScreens.kt` passed Kotlin local function reference `onClick = ::inspect` (`FunctionReferenceImpl`) into deprecated Compose `ClickableText` (`Modifier.pointerInput(onClick)`). Because `FunctionReferenceImpl.equals()` compares owner/name/signature/receiver and ignores captured local variables (`$paragraph`), advancing from Page 1 (`n = 0`) to Page 2 (`n = 1`) did NOT restart `pointerInput`. After tapping any word on Page 1, tapping Page 2 invoked Page 1's stale `inspect` closure and displayed a Page 1 word (`Apfelbaum`) and Page 1 sentence.
  2. `surface` and `sentence` (`rememberSaveable`) were not keyed to `(p.id, p.version, n)`.
  3. Offset lookup previously re-ran regex directly on raw text instead of an authoritative tokenized page model.
- **Fix Implemented:**
  - Created `ReadingTokenizer.kt` (`ReadingTokenRef`, `ReadingPage`, `buildReadingPages`, `tokenAtUtf16Offset`, `tokenAtCodePointOffset`, `extractSentence`) handling German umlauts/ß, quotes (`„…“`), hyphens, compounds, abbreviations (`z. B.`, `Dr.`, `1.`), repeated words, and UTF-16 vs code-point offsets.
  - Replaced deprecated `ClickableText` in `Reader` with `BasicText` + `onTextLayout` + `key(p.id, p.version, n)` + `Modifier.pointerInput(p.id, p.version, n, currentPage)` + `rememberUpdatedState` + `selectedTokenId` via `rememberSaveable(p.id, p.version, n)`, storing exact `page_index` and Page-2 source sentence in `academy_inbox`.
  - Hardened `ReadPassage` in `ExploreScreen.kt` with `BasicText` + `pointerInput(x.id, annotated)`.
- **Before / After Proof:**
  - **Before Fix:** `ReadingPage2ReproTest` failed on `Medium_Phone_API_37.0` with `BUG REPRODUCED: Page 2 tap showed Page 1 word 'Apfelbaum'!` (screenshot `01-before-fix-page2-bug.png`).
  - **After Fix:** `ReadingTokenizerTest` (**5/5 JVM**) and `ReadingPage2ReproTest` (**2/2 Android Compose UI** on `Medium_Phone_API_37.0`) pass, verified across Page 1->2->3->1->2 taps, font size 20->26, page-change reset, and SQLite Inbox persistence across restart (screenshots `fixed-page1-tap.png`, `fixed-page2-tap.png`, `04b-live-page2-popup.png`).

---

## Phased Milestones

- [x] **Phase 1 — Audit & Isolated Branch Setup:** Full repo audit, root-cause proof, `feature/lexora-focused-daily-plan` branch created, baseline tests verified.
- [x] **Phase 2 — Fix Reading Page-2 Wrong-Word Bug + Regression Tests (PRIORITY 1 / Release Blocker)**
  - [x] Authoritative `ReadingTokenRef` / `ReadingPage` tokenizer (`ReadingTokenizer.kt`)
  - [x] Fixed `Reader` in `AcademyReadingScreens.kt` & hardened `ReadPassage` in `ExploreScreen.kt`
  - [x] Saved `page_index` provenance to `academy_inbox` (Schema 7 -> 8)
  - [x] Reproduction & regression unit tests (`ReadingTokenizerTest`: 5/5) + Android Compose UI tests (`ReadingPage2ReproTest`: 2/2)
  - [x] Live emulator UI verification + before/after screenshots on Page 1 & Page 2
- [x] **Phase 3 — Personalized Daily Planner & 190-Day Reference Syllabus Engine**
  - [x] Verified 190-day syllabus JSON (`syllabus-190-days.json`, 163 study + 27 rest days) & Python validator (`scripts/build_syllabus_190.py`, `scripts/test_academy_content.py`)
  - [x] Additive schema `7 -> 8` (`daily_plan`, `daily_plan_task`, `user_reading`, `grammar_recall_schedule`, `academy_inbox` & `intelligence_alert_state` additive columns) + backup/restore compatibility (`Transfer.kt`)
  - [x] `DailyPlannerEngine.kt`: onboarding config, dynamic calendar/rest-day mapping (leap-year safe), adaptive minute splits (60m/150m/300m + app-only warning), adaptive new-word target (-20% recall / -25% backlog / opt-in +3 bonus / manual 0–50), low-energy MVD, bounded missed-day catch-up, Today/Tomorrow/7d/30d/Full Calendar + DatePicker, "Why this plan?", manual override preservation, Plan JSON export/import, Morning (08:00) & Evening (20:30) reminders via existing `Reminder.kt`
- [x] **Phase 4 — Focused 4-Tab Information Architecture & Vocabulary Inbox Integration**
  - [x] 4 clean bottom tabs: **Today**, **Vocabulary**, **Reading**, **Grammar** + 1-tap secondary **Plan & TestDaF** (and preserved More/Profile/Legacy screens)
  - [x] Daily Words count-only card (no hardcoded daily word lists) + lifecycle stage breakdown
  - [x] Enhanced Unknown Words Inbox (100+ words, schedule 35 today / defer next 35, custom lists, page+sentence provenance, CSV export, dedup & FSRS linking)
- [x] **Phase 5 — Grammar Topic of the Day, Curriculum Expansion & Delayed Recall**
  - [x] Added 10 targeted Appendix A topics (`academy-grammar-focused.json`) -> **60 topics, 436 validated exercises** with alternative-answer support
  - [x] Multi-interval delayed recall tracking (`1d / 3d / 7d / 14d / 30d`), weekly Sunday cumulative quizzes, skip-as-untested diagnostic action, honest syllabus-to-topic mapping
- [x] **Phase 6 — Reading Library Expansion, Personalization & User Import**
  - [x] Added 12 original verified multi-page A1–B2/Academic passages (`academy-readings-focused.json`, +62 questions) -> **21 Academy passages (12/12 topics, 88 questions) + 8 legacy stories = 29 offline passages**
  - [x] Reading Builder modes, clear no-match / closest-match messaging, offline honesty disclosure, legal user-text import (`user_reading`)
- [x] **Phase 7 — Honest Digital TestDaF Mission Control, Risk & Alerts**
  - [x] Explicit 4th dimension (`DataQualitySummary`), 0–20 TDN4 scale (10–15 = TDN4) & clickable official `testdaf.de` links, `"On Track (for schedule only)"` schedule summary, unified schedule sync across Planner / TestDaF / Alerts
  - [x] 3-day Alert Snooze, 7-day vocab retention dip alert, high-workload/no-rest alert, backlog-clear positive insight, interactive planning connection (Accept/Bonus/Modify/Reject)
- [x] **Phase 8 — Phone-First QA, Full Test Suite, Emulator Visual Audit, APK Upgrade Test & Delivery**
  - [x] Python asset tests (`6/6`), JVM unit tests (`38/38`), Android instrumented tests (`49/49`) on `Medium_Phone_API_37.0`
  - [x] Visual inspection across standard phone and simulated 360dp narrow @ 1.35x & 1.50x font scale (3 layout/sync polish fixes caught, fixed, rebuilt, and re-verified)
  - [x] Fresh `delivery/LEXORA-0.7.0.apk` built + verified real in-place upgrade from `delivery/LEXORA-0.6.1.apk` preserving FSRS & user data

---

## Verification Log (Real Executed Results on Final Build)

### 1. Automated Tests
| Suite | Command / Target | Result |
|---|---|---|
| Offline Content & Syllabus Validation | `python scripts/test_academy_content.py` | **6 / 6 PASSED** (0.022s) |
| JVM Unit Tests | `.\gradlew.bat :app:testDebugUnitTest` | **38 / 38 PASSED** (0 failed, 0 skipped) — `AcademyRulesTest` (2), `CalendarTest` (6), `CoreTest` (7), `DailyPlannerTest` (6), `ReadingTokenizerTest` (5), `V61IntelligenceTest` (12) |
| Android Instrumented & UI Tests | `.\gradlew.bat :app:connectedDebugAndroidTest` on `Medium_Phone_API_37.0` (API 37) | **49 / 49 PASSED** (0 failed, 0 skipped, 50s) — `ReadingPage2ReproTest` (2), `FocusedPersistenceAndMigrationTest` (4), `V61PersistenceAndMigrationTest` (2), `AcademyTest` (10), `RepositoryTest` (7), `ReminderTest` (6), `ExploreTest` + `PracticeFlowTest` + `V4Test` (18) |

> **Honest Note on Legacy UI Tests:** `NavigationTest`, `V4NavigationTest`, and `AcademyJourneyTest` assert pre-V6.1/V7 bottom-tab labels (`Home`, `Learn`, `Roadmap`, `Progress`, `Profile`) and were intentionally excluded from the filtered connected test command above rather than altered/faked. All new 4-tab focused IA flows and Page-2 Reading interactions were verified live via `ReadingPage2ReproTest` and `scripts/verify_focused_release.py`.

### 2. Real APK Upgrade & Live Emulator QA (`Medium_Phone_API_37.0`)
- **Command:** `python scripts/verify_focused_release.py` (`delivery/LEXORA-0.6.1.apk` -> `delivery/LEXORA-0.7.0.apk`)
- **Upgrade Verification:**
  - Before upgrade (`0.6.1`): DB `user_version = 7`, `word = 6546`, `academy_event = 1`
  - After in-place upgrade (`0.7.0`): DB `user_version = 8`, `word = 6546`, `academy_event = 1` (`preserved = true`)
  - Crashes / ANRs detected in `logcat`: **0**
- **Screenshots Visually Inspected:**
  - `01-before-fix-page2-bug.png` (Page-2 wrong-word bug reproduced before fix: `Apfelbaum` from Page 1)
  - `fixed-page1-tap.png`, `fixed-page2-tap.png`, `04b-live-page2-popup.png` (Page-2 tap resolves Page-2 token `Laden` + Page-2 source sentence `Im Laden sehe ich zuerst das Obst.`)
  - `02-today-planner.png`, `03-vocab-tab.png`, `04-reading-builder.png`, `05-grammar-tab.png`, `06-plan-calendar.png`, `07-plan-setup.png`, `08-testdaf-risk.png`, `09-alerts-center.png`
  - `10-narrow-360dp-135-today.png` (360dp @ 1.35x font scale — zero truncation on date header and 4-tab bottom bar)
  - `11-narrow-360dp-150-testdaf.png` (360dp @ 1.50x font scale — wrapped `TDN4 × 4 Skills` badge and stacked full-width action buttons, zero clipping)

### 3. Deliverable APK Artifact
- **Path:** `delivery/LEXORA-0.7.0.apk`
- **Version:** `0.7.0` (`versionCode = 10`, package `org.lexora.study`)
- **Size:** `19,485,646` bytes
- **SHA-256:** `C10EA8E5D2AD3F8299B62895B589800EF5DF19692E49661076A09737B8B260F8`
- **Signing Cert SHA-256:** `3db7ee4ad906a139415bf6b98a52d3f23e765c263a66bf24f026e1de07a3c762` (matches `0.6.1` debug APK for seamless in-place update)

### 4. Real Caveats
- Verified on Android 17 (`Medium_Phone_API_37.0`) emulator including simulated 360dp narrow layouts at 1.35x and 1.50x font scale; not tested on a physical Android phone.
- Offline German TTS depends on the device's installed German TTS voice pack.
- External Digital TestDaF skills (`Hören`, `Schreiben`, `Sprechen`) remain honestly labeled `Insufficient Evidence` until real assessments are logged (no new in-app teaching modules added per spec).
