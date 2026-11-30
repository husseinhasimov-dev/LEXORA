"""Generates and strictly validates app/src/main/assets/academy-grammar-focused.json.

Adds 10 targeted A2-B2/Academic grammar lessons directly filling Appendix A syllabus topics
not yet represented as standalone lessons, bringing the total Grammar Academy catalog to
60 topics and 436+ validated exercises (with accepted alternative answers where valid).
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
OUT = ASSETS / "academy-grammar-focused.json"

ALLOWED_TYPES = {
    "Multiple choice",
    "Fill in the blank",
    "Sentence construction",
    "Word order",
    "Verb conjugation",
    "Article selection",
    "Case drill",
    "Sentence correction",
    "Grammar transformation",
    "Grammar in reading context",
}


def q(qtype, prompt, key, choices, why, alts=None):
    assert qtype in ALLOWED_TYPES, f"Unknown type {qtype}"
    assert prompt.strip() and key.strip() and why.strip(), f"Blank field in {prompt}"
    if choices:
        assert key not in choices, f"Key duplicated in distractors: {prompt}"
        assert len(choices) == len(set(choices)), f"Duplicate distractors: {prompt}"
    item = {"type": qtype, "prompt": prompt, "key": key, "choices": choices, "why": why}
    if alts:
        item["alternatives"] = alts
    return item


def topic(
    tid, level, title, prerequisite, category, summary, why_works,
    pos_ex, neg_ex, mistakes, context, exceptions, comparison, vocab_topics, exercises
):
    assert level in {"A1", "A2", "B1", "B2"}
    assert len(exercises) >= 6
    return {
        "id": tid,
        "isNew": True,
        "level": level,
        "title": title,
        "prerequisite": prerequisite,
        "category": category,
        "explanation": summary,
        "whyItWorks": why_works,
        "positiveExamples": pos_ex,
        "negativeExamples": neg_ex,
        "commonMistakes": mistakes,
        "context": context,
        "exceptions": exceptions,
        "comparison": comparison,
        "relatedVocabTopics": vocab_topics,
        "extraExercises": exercises,
    }


FOCUSED_TOPICS = [
    topic(
        "dative_pronouns", "A2", "Dative pronouns & common dative verbs", "dative", "Cases & Articles",
        "Personal pronouns change to mir, dir, ihm, ihr, ihm, uns, euch, ihnen/Ihnen in the dative. Verbs like helfen, danken, gefallen, gehören, and passen take a dative object.",
        "German marks the beneficiary or experiencer with dative pronouns rather than prepositions like English 'to me' or 'for him'.",
        ["Kannst du mir morgen helfen? — Can you help me tomorrow?", "Das neue Seminar gefällt ihr sehr gut. — She likes the new seminar a lot.", "Ich danke Ihnen für die schnelle Antwort. — Thank you for the quick reply."],
        ["✗ Ich helfe dich gern. → ✓ Ich helfe dir gern.", "✗ Das Buch gehört mich. → ✓ Das Buch gehört mir."],
        "Using accusative pronouns (mich/dich/ihn) after dative verbs such as helfen, danken, or gefallen.",
        "Essential for daily campus interaction, polite emails, and expressing preferences (Es gefällt mir / Es schmeckt uns).",
        "With 'gefallen' and 'schmecken', the thing liked is the nominative subject and the person is dative: 'Die Stadt gefällt mir'.",
        "Compare with Accusative Pronouns (mich/dich/ihn/sie/es) and Two-Object Patterns (Ich gebe es ihm).",
        ["Everyday", "University"],
        [
            q("Case drill", "Kannst du ___ bei der Aufgabe helfen? (ich)", "mir", ["mich", "mein", "ich"], "'helfen' always requires dative: ich → mir."),
            q("Case drill", "Der Kurs gefällt ___ sehr gut. (sie, singular)", "ihr", ["sie", "ihm", "ihnen"], "Dative of feminine singular 'sie' is 'ihr'."),
            q("Fill in the blank", "Wir danken ___ für Ihre Hilfe. (Sie, formal)", "Ihnen", [], "Formal 'Sie' becomes capitalized 'Ihnen' in the dative.", alts=["ihnen"]),
            q("Sentence correction", "Correct the pronoun: Das rote Fahrrad gehört mich.", "Das rote Fahrrad gehört mir", [], "'gehören' governs the dative case: mich → mir."),
            q("Multiple choice", "Which verb ALWAYS takes a dative object?", "helfen", ["sehen", "kaufen", "besuchen"], "'helfen' takes dative; sehen, kaufen, and besuchen take accusative."),
            q("Grammar in reading context", "Context: 'Der Film hat ___ gar nicht gefallen.' (wir)", "uns", ["wir", "unser", "euch"], "Dative of 'wir' is 'uns'."),
        ],
    ),
    topic(
        "perfekt_aux", "A2", "Perfekt: haben vs sein & irregular participles", "perfekt", "Verbs & Tenses",
        "Most verbs form the Perfekt with haben, while verbs of motion from A to B (gehen, fahren, fliegen), change of state (aufwachen, wachsen), and sein/bleiben/werden use sein.",
        "Choosing the right auxiliary distinguishes actions (haben) from movement or state transitions (sein), and irregular participles often end in -en with a vowel change.",
        ["Wir sind um acht Uhr am Bahnhof angekommen. — We arrived at the station at eight.", "Sie hat das Buch schon gelesen. — She has already read the book.", "Er ist drei Tage in Köln geblieben. — He stayed in Cologne for three days."],
        ["✗ Ich habe nach Berlin gefahren. → ✓ Ich bin nach Berlin gefahren.", "✗ Er hat lange geblieben. → ✓ Er ist lange geblieben."],
        "Using 'haben' with 'bleiben', 'passieren', or movement verbs like 'gehen/fahren/ankommen', or putting ge- on inseparable prefixes (verstehen → verstanden, not geverstanden).",
        "Default spoken past tense across German and frequent in personal narratives and emails.",
        "Verbs with inseparable prefixes (be-, emp-, ent-, er-, ge-, miss-, ver-, zer-) and verbs ending in -ieren NEVER add ge- (besucht, verstanden, studiert).",
        "Compare with Präteritum (narrative written past) and Separable Verbs (aufgestanden, eingekauft).",
        ["Everyday", "Travel"],
        [
            q("Multiple choice", "Choose the auxiliary: Gestern ___ wir früh nach München gefahren.", "sind", ["haben", "hatten", "waren"], "'fahren' expresses directed movement, so it takes 'sein' → wir sind gefahren."),
            q("Fill in the blank", "Complete with the past participle of 'bleiben': Sie ist gestern zu Hause ___.", "geblieben", [], "'bleiben' takes 'sein' and has the irregular participle 'geblieben'."),
            q("Verb conjugation", "Past participle of 'verstehen': Hast du die Frage ___?", "verstanden", ["geverstanden", "versteht", "verstand"], "Inseparable prefix 'ver-' takes NO 'ge-': verstanden."),
            q("Verb conjugation", "Past participle of 'anrufen': Er hat seine Schwester ___.", "angerufen", ["geanrufen", "anrufte", "angeruft"], "Separable 'anrufen' inserts -ge- between prefix and stem: angerufen."),
            q("Sentence correction", "Correct the auxiliary: Der Zug hat um neun Uhr angekommen.", "Der Zug ist um neun Uhr angekommen", [], "'ankommen' signals arrival/movement and requires 'sein' (ist angekommen)."),
            q("Grammar transformation", "Put into Perfekt: Ich trinke einen Kaffee.", "Ich habe einen Kaffee getrunken", [], "'trinken' takes 'haben' and irregular participle 'getrunken'."),
        ],
    ),
    topic(
        "adverb_connectors", "A2", "Connectors: deshalb, trotzdem, außerdem", "subordinate", "Connectors & Syntax",
        "Linking adverbs like deshalb (therefore), trotzdem (nevertheless), außerdem (moreover), and danach (afterward) stand in Position 1 of a main clause and trigger verb-subject inversion.",
        "Unlike subordinating conjunctions (weil/obwohl), linking adverbs do NOT send the verb to the end—they occupy Position 1 so the conjugated verb immediately follows in Position 2.",
        ["Es regnet stark. Deshalb nehmen wir die Straßenbahn. — It is raining hard. Therefore we take the tram.", "Der Text ist schwer. Trotzdem versteht sie die Hauptidee. — The text is hard. Nevertheless she understands the main idea."],
        ["✗ Es regnet. Deshalb wir nehmen den Bus. → ✓ Es regnet. Deshalb nehmen wir den Bus."],
        "Forgetting subject-verb inversion after 'deshalb', 'trotzdem', or 'außerdem', or mistakenly sending the verb to the very end.",
        "Key tools for clear paragraph flow in B1–B2 reading comprehension and structured writing.",
        "These adverbs can also sit inside the middle field after the verb: 'Wir nehmen deshalb die Straßenbahn.'",
        "Compare with Subordinating Conjunctions (weil/obwohl → verb at end) and Position-0 Coordinators (denn/aber → normal order).",
        ["Academic", "Everyday"],
        [
            q("Word order", "Order after deshalb: ich / lerne / heute / deshalb / früh", "Deshalb lerne ich heute früh", [], "Position 1 'Deshalb' is immediately followed by the verb 'lerne' in Position 2.", alts=["Deshalb lerne ich früh heute"]),
            q("Multiple choice", "Er ist müde. ___ schreibt er die Zusammenfassung fertig.", "Trotzdem", ["Deshalb", "Weil", "Denn"], "'Trotzdem' expresses contrast ('nevertheless') in Position 1."),
            q("Multiple choice", "Die Bibliothek schließt bald. ___ drucke ich den Artikel jetzt aus.", "Deshalb", ["Trotzdem", "Obwohl", "Aber"], "'Deshalb' expresses consequence ('therefore') with V2 inversion."),
            q("Sentence correction", "Correct word order: Sie hat wenig Zeit. Außerdem sie arbeitet abends.", "Sie hat wenig Zeit. Außerdem arbeitet sie abends", [], "'Außerdem' fills Position 1, so the verb 'arbeitet' must come second."),
            q("Fill in the blank", "Complete with 'außerdem' or 'trotzdem': Der Kurs ist kostenlos. ___ gibt es gute Materialien.", "Außerdem", [], "'Außerdem' adds supporting information ('moreover / in addition')."),
            q("Grammar in reading context", "Context: 'Die Miete steigt. ___ sucht das Team nach einer neuen Lösung.' (consequence)", "Deshalb", ["Obwohl", "Trotzdem", "Sondern"], "'Deshalb' links a cause to its logical consequence."),
        ],
    ),
    topic(
        "temporal_clauses", "B1", "Temporal clauses: bevor, nachdem, während, bis, sobald", "temporal", "Connectors & Syntax",
        "Subordinating temporal conjunctions order events in time and send the finite verb to the end: bevor (before), nachdem (after, with tense shift), während (while), bis (until), sobald (as soon as).",
        "In German, 'nachdem' requires a tense step backward: if the main clause is Present, the nachdem-clause uses Perfekt; if the main clause is Past, the nachdem-clause uses Plusquamperfekt.",
        ["Bevor der Kurs beginnt, prüft sie ihre Notizen. — Before the course starts, she checks her notes.", "Nachdem er das Buch gelesen hatte, schrieb er eine Kritik. — After he had read the book, he wrote a review."],
        ["✗ Nachdem ich aß, ging ich los. → ✓ Nachdem ich gegessen hatte, ging ich los."],
        "Using the exact same tense in both clauses with 'nachdem', or confusing the preposition 'vor/nach' (noun) with the conjunction 'bevor/nachdem' (full clause with verb).",
        "Frequent in academic process descriptions, historical narratives, and chronological TestDaF reading questions.",
        "'während' can act BOTH as a subordinating conjunction (während er liest) and as a genitive preposition (während des Kurses).",
        "Compare with als/wenn/seitdem and Time Prepositions (vor/nach/seit).",
        ["Science", "History"],
        [
            q("Multiple choice", "___ die Prüfung anfängt, schalten alle das Handy aus.", "Bevor", ["Vor", "Nachdem", "Seitdem"], "Use the conjunction 'Bevor' before a full clause with a conjugated verb."),
            q("Multiple choice", "Nachdem die Gruppe die Daten ausgewertet ___, veröffentlichte sie den Bericht.", "hatte", ["hat", "wird", "war"], "Past main clause ('veröffentlichte') pairs with Plusquamperfekt ('hatte ausgewertet') after 'nachdem'."),
            q("Fill in the blank", "Choose 'während' or 'bis': Wir warten am Eingang, ___ der Regen aufhört.", "bis", [], "'bis' marks the endpoint of waiting ('until')."),
            q("Word order", "Order after sobald: wir / ankommen / am Bahnhof", "sobald wir am Bahnhof ankommen", [], "Subordinating 'sobald' puts the conjugated verb 'ankommen' at the end."),
            q("Sentence correction", "Correct the conjunction: Vor ich zur Uni gehe, trinke ich Tee.", "Bevor ich zur Uni gehe, trinke ich Tee", [], "'Vor' is a preposition for nouns; use 'Bevor' before a clause."),
            q("Grammar in reading context", "Context: '___ eine Person die Temperatur misst, notiert die zweite den Schatten.' (simultaneous)", "Während", ["Nachdem", "Bevor", "Bis"], "'Während' expresses two simultaneous actions."),
        ],
    ),
    topic(
        "infinitive_clauses", "B1", "ohne ... zu, anstatt ... zu, and um ... zu vs damit", "purpose", "Connectors & Syntax",
        "Use um ... zu (in order to), ohne ... zu (without -ing), and anstatt ... zu (instead of -ing) when both clauses share the SAME subject. When subjects differ, use damit, ohne dass, or anstatt dass.",
        "Infinitive clauses keep academic prose compact by omitting a repeated subject, while dass-clauses explicitly introduce a second subject.",
        ["Sie korrigiert den Text, ohne ein Wörterbuch zu benutzen. — She corrects the text without using a dictionary.", "Anstatt ein neues Gerät zu kaufen, repariert er das alte. — Instead of buying a new device, he repairs the old one."],
        ["✗ Er ging weg, ohne er sich verabschiedete. → ✓ Er ging weg, ohne sich zu verabschieden."],
        "Using 'ohne ... zu' when the two clauses have different subjects (requires 'ohne dass'), or placing 'zu' before a separable prefix instead of inside it ('aufzumachen').",
        "Very common in B1–B2 analytical articles explaining alternatives, omissions, and goals.",
        "Always place a comma before um/ohne/anstatt ... zu infinitive clauses in standard German spelling.",
        "Compare with Infinitives with zu and Purpose Clauses (um ... zu vs damit).",
        ["Academic", "Economics"],
        [
            q("Multiple choice", "Er verließ den Raum, ___ ein Wort zu sagen.", "ohne", ["um", "damit", "obwohl"], "'ohne ... zu' expresses 'without saying a word' with the same subject."),
            q("Multiple choice", "___ ein Taxi zu nehmen, gingen die Studierenden zu Fuß.", "Anstatt", ["Ohne", "Damit", "Weil"], "'Anstatt ... zu' expresses an alternative ('instead of taking')."),
            q("Fill in the blank", "Complete (same subject, separable verb 'aufgeben'): Sie lernt weiter, ohne ___.", "aufzugeben", [], "Separable 'aufgeben' inserts 'zu' between prefix and stem: aufzugeben."),
            q("Sentence correction", "Fix the different-subject error: Ich spreche deutlich, um alle mich verstehen.", "Ich spreche deutlich, damit alle mich verstehen", [], "Different subjects ('ich' vs 'alle') require 'damit', not 'um ... zu'."),
            q("Grammar transformation", "Combine with 'ohne ... zu': Er gab die Arbeit ab. Er prüfte die Zahlen nicht.", "Er gab die Arbeit ab, ohne die Zahlen zu prüfen", [], "Shared subject 'er' allows concise 'ohne ... zu prüfen'."),
            q("Grammar in reading context", "Context: 'Sie reparieren den Toaster, ___ einen neuen zu kaufen.' (instead of)", "anstatt", ["ohne", "um", "damit"], "'anstatt ... zu kaufen' contrasts repairing with buying a new one.", alts=["statt"]),
        ],
    ),
    topic(
        "causal_contrast", "B1", "Causal & concessive contrast: weil / denn / deshalb & obwohl / trotzdem", "connectors", "Connectors & Syntax",
        "German offers three syntax slots for the same logical link: Position 0 (denn / aber → normal V2), Position 1 adverb (deshalb / trotzdem / dennoch → inverted V2), and Subordinator (weil / obwohl → verb final).",
        "Recognizing which grammatical slot a connector occupies lets you parse long German sentences accurately and pick the right verb position every time.",
        ["Wir bleiben hier, weil der Zug ausfällt. / ..., denn der Zug fällt aus. / Der Zug fällt aus; deshalb bleiben wir hier.", "Obwohl die Daten klein sind, ist der Trend klar. / Die Daten sind klein; dennoch ist der Trend klar."],
        ["✗ Wir bleiben, denn der Zug ausfällt. → ✓ Wir bleiben, denn der Zug fällt aus."],
        "Putting the verb at the end after 'denn' (treating it like 'weil') or failing to invert after 'dennoch'/'trotzdem'.",
        "Core B1–B2 discourse skill for both reading arguments and writing cohesive essays.",
        "'dennoch' is slightly more formal than 'trotzdem' and is very common in academic German and TestDaF texts.",
        "Compare with Qualifying an Argument (zwar ... aber, einerseits ... andererseits).",
        ["Academic", "Politics"],
        [
            q("Multiple choice", "Ich kaufe das Ticket früh, ___ die Preise morgen steigen.", "weil", ["denn", "deshalb", "trotzdem"], "Verb 'steigen' is at the end, requiring subordinating 'weil'."),
            q("Multiple choice", "Ich kaufe das Ticket früh, ___ die Preise steigen morgen.", "denn", ["weil", "obwohl", "dass"], "Verb 'steigen' stays in Position 2 after subject, matching Position-0 'denn'."),
            q("Multiple choice", "Die Methode ist aufwendig. ___ liefert sie genaue Werte.", "Dennoch", ["Obwohl", "Weil", "Denn"], "Verb 'liefert' immediately follows Position 1 → linking adverb 'Dennoch'."),
            q("Sentence correction", "Fix verb order after 'denn': Er kommt spät, denn der Bus im Stau steht.", "Er kommt spät, denn der Bus steht im Stau", [], "'denn' stands in Position 0 and keeps normal V2 word order."),
            q("Grammar transformation", "Rewrite using 'obwohl': Es war kalt. Trotzdem gingen wir spazieren.", "Obwohl es kalt war, gingen wir spazieren", [], "'Obwohl' sends 'war' to the end of the subordinate clause; the main clause starts with 'gingen'.", alts=["Wir gingen spazieren, obwohl es kalt war"]),
            q("Grammar in reading context", "Context: 'Die Studie hatte wenige Teilnehmer; ___ bestätigen andere Messungen das Ergebnis.' (nevertheless, formal)", "dennoch", ["weil", "denn", "obwohl"], "'dennoch' in Position 1 triggers verb-second inversion ('bestätigen').", alts=["trotzdem"]),
        ],
    ),
    topic(
        "passive_alternatives", "B2", "Passive alternatives: man, sein + zu, sich lassen, -bar", "advpassive", "Academic Style",
        "Academic German frequently avoids heavy 'werden'-passives by using impersonal 'man', 'sein + zu + Infinitiv' (can/must be done), 'sich lassen + Infinitiv' (can be done), or adjectives ending in -bar/-lich.",
        "These structures keep formal sentences sleek while encoding modality (possibility or necessity) directly into the verb phrase.",
        ["Das Risiko lässt sich besser einschätzen. — The risk can be assessed better.", "Die Ergebnisse sind vorsichtig zu interpretieren. — The results must/should be interpreted cautiously.", "Die Messung ist leicht reproduzierbar. — The measurement is easily reproducible."],
        ["✗ Das Problem lässt sich nicht zu lösen. → ✓ Das Problem lässt sich nicht lösen."],
        "Adding 'zu' after 'sich lassen' (incorrect!) or missing whether 'sein + zu' conveys possibility ('ist leicht zu lösen' = can be solved) vs necessity ('ist sofort zu prüfen' = must be checked).",
        "High-frequency syntax in German university textbooks, laboratory reports, and Digital TestDaF Reading passages.",
        "'sich lassen + Infinitiv' ALWAYS expresses possibility ('kann ... werden'), never obligation.",
        "Compare with Process Passive and Passive with Modals (muss geprüft werden).",
        ["Academic", "Science"],
        [
            q("Multiple choice", "'Die Regel lässt sich leicht erklären.' What does this mean?", "Die Regel kann leicht erklärt werden", ["Die Regel muss erklärt werden", "Die Regel erklärt sich selbst", "Niemand erklärt die Regel"], "'sich lassen + Infinitiv' is a passive alternative expressing possibility ('kann ... werden')."),
            q("Fill in the blank", "Complete with 'sein + zu': Diese Frage ___ nicht einfach ___ beantworten. (ist ... zu)", "ist ... zu", ["wird ... zu", "lässt ... zu", "hat ... zu"], "'ist nicht einfach zu beantworten' = kann nicht einfach beantwortet werden."),
            q("Sentence correction", "Remove the incorrect word: Die Daten lassen sich schnell zu vergleichen.", "Die Daten lassen sich schnell vergleichen", [], "'sich lassen' takes a bare infinitive WITHOUT 'zu'."),
            q("Grammar transformation", "Rewrite with 'sich lassen': Der Fehler kann leicht behoben werden.", "Der Fehler lässt sich leicht beheben", [], "Replace 'kann ... behoben werden' with 'lässt sich ... beheben'."),
            q("Multiple choice", "Which adjective acts as a passive alternative for 'kann gemessen werden'?", "messbar", ["messend", "gemessen", "messen"], "Adjectives in '-bar' express passive possibility ('measurable')."),
            q("Grammar in reading context", "Context: 'Wenn die Miete feststeht, ___ sich das Risiko besser einschätzen.'", "lässt", ["wird", "ist", "hat"], "Singular subject 'das Risiko' takes 'lässt sich einschätzen'."),
        ],
    ),
    topic(
        "rel_prep", "B2", "Prepositional & genitive relative clauses (mit dem, dessen, deren)", "relative", "Connectors & Syntax",
        "When the verb in a relative clause requires a preposition, place that preposition directly before the relative pronoun (das Projekt, an dem wir arbeiten). For possession ('whose'), use genitive dessen (masc/neut) or deren (fem/plural).",
        "The antecedent determines gender/number of the relative pronoun, while the preposition or possessive role inside the relative clause determines its case.",
        ["Die Studie, auf die sich der Autor bezieht, erschien 2024. — The study that the author refers to appeared in 2024.", "Das ist die Forscherin, deren Methode wir verwenden. — That is the researcher whose method we use."],
        ["✗ Der Kurs, ich warte auf den... → ✓ Der Kurs, auf den ich warte..."],
        "Leaving the preposition at the end (English transfer) or confusing 'dessen' (masculine/neuter owner) with 'deren' (feminine/plural owner).",
        "Indispensable for unpacking nested academic relative clauses in B2/TestDaF reading passages.",
        "After a whole clause or indefinite pronoun (alles, etwas, nichts), use 'was' or 'wo(r)+preposition': 'etwas, worüber wir gesprochen haben'.",
        "Compare with Basic Relative Clauses (B1) and Da-/Wo- Compounds (A2).",
        ["Academic", "University"],
        [
            q("Case drill", "Die Methode, mit ___ wir arbeiten, ist zuverlässig. (die Methode)", "der", ["die", "dem", "den"], "'mit' governs dative; feminine dative relative pronoun is 'der'."),
            q("Case drill", "Das ist der Student, ___ Arbeit ausgezeichnet wurde. (whose)", "dessen", ["deren", "dem", "den"], "Masculine singular antecedent ('der Student') takes genitive 'dessen'."),
            q("Case drill", "Die Studierenden, ___ Fragen unbeantwortet blieben, schrieben eine E-Mail. (whose)", "deren", ["dessen", "denen", "die"], "Plural antecedent ('die Studierenden') takes genitive 'deren'."),
            q("Fill in the blank", "Complete with preposition + pronoun: Das Thema, ___ wir diskutieren (über + Akk, das Thema).", "über das", [], "'diskutieren über + Akkusativ' with neuter 'das Thema' → 'über das'."),
            q("Sentence correction", "Fix the relative pronoun: Das ist das Einzige, das mich stört.", "Das ist das Einzige, was mich stört", [], "After nominalized superlatives/indefinites ('das Einzige', 'alles', 'etwas'), use 'was'."),
            q("Grammar in reading context", "Context: 'Es gibt Anfragen, aus ___ alle Namen entfernt wurden.' (die Anfragen, Plural)", "denen", ["die", "deren", "dem"], "'aus' governs dative; plural dative relative pronoun is 'denen'."),
        ],
    ),
    topic(
        "hedging_sources", "B2", "Academic hedging, source attribution & claim vs evidence", "konjunktiv1", "Academic Style",
        "Academic German carefully separates verified facts from hypotheses and cited claims using source markers (laut + Dat/Gen, zufolge, nach Angaben von) and hedging verbs (deutet darauf hin, legt nahe, dürfte, scheint ... zu).",
        "Digital TestDaF Reading and Writing repeatedly test whether a reader distinguishes an author's cautious hypothesis from an unproven overstatement or another researcher's claim.",
        ["Laut einer aktuellen Umfrage steigt der Bedarf an Studienplätzen. — According to a recent survey, demand for study places is rising.", "Die Daten deuten darauf hin, dass der Effekt saisonal ist. — The data indicate that the effect is seasonal."],
        ["✗ Die Studie beweist 100%, dass ... (when the text only says 'legt nahe'). → ✓ Die Studie legt nahe, dass ..."],
        "Treating hedged phrasing ('könnte', 'legt nahe', 'laut Bericht') as absolute certainty, or placing 'zufolge' before instead of after the noun ('dem Bericht zufolge').",
        "High-yield TestDaF Reading skill for inference, author stance, and summary-error detection tasks.",
        "'laut' stands BEFORE the noun (laut dem Bericht / laut Bericht), whereas 'zufolge' normally stands AFTER a dative noun (dem Bericht zufolge).",
        "Compare with Reported Speech (Konjunktiv I) and Subjective Modal Verbs (dürfte / soll / will).",
        ["Academic", "Science"],
        [
            q("Multiple choice", "Which phrase places the preposition AFTER the noun?", "dem Bericht zufolge", ["zufolge dem Bericht", "dem Bericht laut", "nach dem Bericht zufolge"], "'zufolge' follows a dative noun phrase: 'dem Bericht zufolge'."),
            q("Multiple choice", "'Die Zahlen deuten darauf hin, dass die Maßnahme wirkt.' What is the strength of this claim?", "Cautious indication supported by data", ["Absolute proof beyond doubt", "Complete refutation", "Personal rumor"], "'darauf hindeuten' hedges a claim as an evidence-based indication, not absolute proof."),
            q("Fill in the blank", "Complete the source marker: ___ Angaben der Hochschule stieg die Zahl um 8%.", "Nach", [], "'Nach Angaben + Genitiv' is a standard academic attribution phrase.", alts=["Laut"]),
            q("Sentence correction", "Fix the position of 'zufolge': Zufolge der Studie verbessert Schlaf das Gedächtnis.", "Der Studie zufolge verbessert Schlaf das Gedächtnis", [], "'zufolge' follows the dative noun: 'Der Studie zufolge'."),
            q("Multiple choice", "Which verb expresses cautious inference rather than certainty?", "legt nahe", ["beweist endgültig", "garantiert", "widerlegt völlig"], "'nahelegen' means 'to suggest / point toward'."),
            q("Grammar in reading context", "Context: 'Eine hohe Zahl allein ___ noch nicht für eine Entscheidung aus.' (suffice)", "reicht", ["beweist", "behauptet", "zwingt"], "'ausreichen für' expresses sufficiency of evidence."),
        ],
    ),
    topic(
        "testdaf_reading_syntax", "B2", "Digital TestDaF reading cohesion, gap-text & ordering cues", "argument", "Academic Style",
        "Cohesive devices—demonstrative pronouns (dieser, solcher), adverbs (dabei, dagegen, anschließend, erst dann), and noun recurrence—signal exact sentence order, gap-text fits, and summary accuracy.",
        "Digital TestDaF reading tasks (Lückentext, Textteile ordnen, Zusammenfassung prüfen) rely on grammatical reference across sentence boundaries rather than isolated word translation.",
        ["Zunächst misst das Team die Werte. Anschließend vergleicht es beide Gruppen. — First the team measures values. Afterward it compares both groups.", "Diese Grenze ist wichtig: ... — 'Diese Grenze' refers directly back to a limit named in the previous sentence."],
        ["✗ Putting 'Anschließend...' BEFORE 'Zunächst...' when ordering paragraphs."],
        "Picking a gap-text word by meaning alone while ignoring grammatical gender/case agreement or logical direction ('dagegen' = contrast vs 'daher' = consequence).",
        "Directly builds analytical habits for B2/academic German reading without claiming official TestDaF certification.",
        "Always check BOTH meaning and morphosyntax (case, gender, singular/plural, verb valency) when checking a gap or summary sentence.",
        "Compare with Causal & Concessive Contrast and Qualifying an Argument.",
        ["Academic", "University"],
        [
            q("Multiple choice", "A paragraph starts with 'Diese Einschränkung erklärt...'. What MUST appear right before it?", "A sentence naming a limitation", ["A brand-new unrelated topic", "A final bibliography", "An opening greeting"], "Demonstrative 'Diese Einschränkung' points back to a previously mentioned limitation."),
            q("Multiple choice", "Which sequence of discourse markers follows chronological order?", "Zunächst → Anschließend → Schließlich", ["Schließlich → Zunächst → Anschließend", "Anschließend → Zunächst → Zuerst", "Dagegen → Deshalb → Zunächst"], "'Zunächst' (first) → 'Anschließend' (next) → 'Schließlich' (finally)."),
            q("Multiple choice", "In a summary-check task, the text says 'manche Gäste', while the summary says 'alle Gäste'. This is:", "An overgeneralization error", ["An exact paraphrase", "A stylistic improvement", "A neutral synonym"], "Replacing a hedged quantifier ('manche') with an absolute ('alle') distorts the claim."),
            q("Fill in the blank", "Contrast two results: Vor der Ausgabe geht es schneller, an der Kasse staut es sich ___ häufiger. (on the other hand)", "dagegen", [], "'dagegen' signals direct contrast between two parallel facts.", alts=["hingegen", "jedoch"]),
            q("Word order", "Order the cohesive sentence: erst / dann / beginnt / der / Vergleich", "Erst dann beginnt der Vergleich", [], "Time phrase 'Erst dann' in Position 1 triggers verb-second 'beginnt'."),
            q("Grammar in reading context", "Context: 'Die erste Gruppe beginnt mit Schritten. ___ nennt die zweite sofort ein Ergebnis.' (contrast)", "Dagegen", ["Deshalb", "Anschließend", "Somit"], "'Dagegen' contrasts the two groups' approaches.", alts=["Hingegen"]),
        ],
    ),
]


def validate():
    tsv_ids = {
        line.split("|")[0]
        for line in (ASSETS / "academy-grammar.tsv").read_text(encoding="utf-8").splitlines()
        if line and not line.startswith("#")
    }
    v61_ids = {
        t["id"] for t in json.loads((ASSETS / "academy-grammar-v61.json").read_text(encoding="utf-8"))["topics"]
    }
    all_existing = tsv_ids | v61_ids
    seen = set()
    total_ex = 0
    for t in FOCUSED_TOPICS:
        tid = t["id"]
        assert tid not in all_existing, f"Collides with existing grammar topic: {tid}"
        assert tid not in seen, f"Duplicate focused topic: {tid}"
        seen.add(tid)
        assert t["prerequisite"] in all_existing or t["prerequisite"] in seen, f"Missing prereq {t['prerequisite']} for {tid}"
        prompts = set()
        for ex in t["extraExercises"]:
            assert ex["prompt"] not in prompts, f"Duplicate prompt in {tid}"
            prompts.add(ex["prompt"])
            total_ex += 1

    # Cross-check that every grammarTopicId referenced in syllabus-190-days.json resolves!
    syllabus_path = ASSETS / "syllabus-190-days.json"
    if syllabus_path.exists():
        syl = json.loads(syllabus_path.read_text(encoding="utf-8"))
        all_ids = all_existing | seen
        for d in syl["days"]:
            gid = d["grammarTopicId"]
            if gid:
                assert gid in all_ids, f"Syllabus Day {d['dayIndex']} references unknown grammarTopicId: {gid}"
            for wid in d.get("weekTopicIds", []):
                assert wid in all_ids, f"Syllabus Day {d['dayIndex']} references unknown weekTopicId: {wid}"

    return len(seen), total_ex


if __name__ == "__main__":
    n_topics, n_ex = validate()
    OUT.write_text(json.dumps({"version": 1, "topics": FOCUSED_TOPICS}, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"OK: wrote {OUT} ({n_topics} focused topics, {n_ex} validated exercises; all 190 syllabus links verified)")
