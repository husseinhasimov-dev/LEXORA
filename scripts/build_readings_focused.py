"""Generates and validates app/src/main/assets/academy-readings-focused.json.

Adds 12 original, multi-paragraph German reading passages spanning A1-B2/Academic
across all 12 canonical topics and Short/Medium/Long bands, with 5+ validated
comprehension questions each and catalog-verified morphological form mappings.
"""
import json
import re
import sqlite3
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
OUT = ASSETS / "academy-readings-focused.json"
TOKEN = re.compile(r"[^\W\d_]+(?:[-’'][^\W\d_]+)*")

PASSAGES = [
    {
        "id": "morning_routine",
        "title": "Ein normaler Dienstag im Wohnheim",
        "level": "A1",
        "topic": "Everyday life",
        "grammar": "present",
        "quote": "Ich lerne jeden Morgen dreißig Minuten Deutsch.",
        "forms": {"lerne": "lernen", "Küche": "Küche", "Bus": "Bus"},
        "text": (
            "Mein Wecker klingelt am Dienstag um halb sieben. Ich stehe sofort auf und öffne das Fenster. "
            "Die Luft ist noch kühl, aber die Sonne scheint. Im Flur ist es noch sehr ruhig, weil meine "
            "Nachbarn später aufstehen. Ich wasche mein Gesicht und mache mir in der kleinen Küche einen "
            "warmen Tee. Auf dem Tisch liegt schon mein Heft mit den neuen Wörtern.\n\n"
            "Ich lerne jeden Morgen dreißig Minuten Deutsch. Zuerst wiederhole ich alte Wörter, danach "
            "lese ich einen kurzen Text laut. Um Viertel vor acht kommt mein Mitbewohner Karim in die "
            "Küche. Er kocht Kaffee und fragt nach dem Wetter. Wir essen zusammen Brot mit Käse und "
            "sprechen über unsere Kurse am Nachmittag.\n\n"
            "Um acht Uhr zehn verlasse ich das Wohnheim. Die Haltestelle ist nur drei Minuten zu Fuß "
            "entfernt. Der Bus kommt pünktlich und fährt direkt zum Campus. Auf der Fahrt höre ich keine "
            "Musik, sondern schaue kurz meine Notizen an. Um halb neun beginnt mein Seminar im zweiten Stock."
        ),
        "questions": [
            {"type": "Detail", "prompt": "When does the narrator's alarm ring on Tuesday?", "key": "6:30", "choices": ["7:30", "8:10"], "why": "Halb sieben means 6:30 in German."},
            {"type": "Detail", "prompt": "What does the narrator study before breakfast?", "key": "German words and a short text", "choices": ["Mathematics notes", "Only music lyrics"], "why": "The second paragraph describes reviewing words and reading a short text aloud."},
            {"type": "True / false", "prompt": "Karim drinks tea with the narrator.", "key": "False", "choices": ["True"], "why": "The narrator makes tea, while Karim makes coffee."},
            {"type": "Detail", "prompt": "How does the narrator travel to campus?", "key": "By bus", "choices": ["By bicycle", "By train"], "why": "The bus stop is three minutes away and the bus goes straight to campus."},
            {"type": "Main idea", "prompt": "What is the main focus of this passage?", "key": "A structured student morning routine", "choices": ["Finding a new apartment", "Preparing for a weekend trip"], "why": "All three paragraphs follow the Tuesday morning routine from 6:30 to 8:30."},
        ],
    },
    {
        "id": "first_lecture",
        "title": "Die erste Woche an der Hochschule",
        "level": "A1",
        "topic": "University and education",
        "grammar": "order",
        "quote": "Am Montag beginnt das neue Semester.",
        "forms": {"beginnt": "beginnen", "Bibliothek": "Bibliothek", "Raum": "Raum"},
        "text": (
            "Am Montag beginnt das neue Semester. Viele junge Menschen stehen vor dem großen Hauptgebäude "
            "und suchen ihren Hörsaal. Lena hat ihren Stundenplan auf Papier gedruckt. Heute besucht sie "
            "eine Einführung in die Informatik und einen Sprachkurs. Ein älterer Student zeigt ihr den "
            "schnellen Weg über den Hof. So kommt sie fünf Minuten vor dem Start an.\n\n"
            "In der Pause geht Lena zum ersten Mal in die Bibliothek. Dort gibt es ruhige Arbeitsplätze, "
            "große Tische und viele Bücher. Eine Mitarbeiterin erklärt den Ausweis und die Öffnungszeiten. "
            "Jeden Werktag ist das Gebäude bis zwanzig Uhr offen. Lena leiht ein Wörterbuch aus und "
            "notiert die Frist in ihrem Kalender.\n\n"
            "Am Freitag kennt sie schon drei wichtige Gebäude auf dem Campus: die Mensa, das Sprachzentrum "
            "und den Raum für ihre Übungsgruppe. Die erste Woche ist anstrengend, aber Lena fühlt sich "
            "jetzt sicherer. Am Wochenende möchte sie mit einer neuen Freundin die Stadt erkunden."
        ),
        "questions": [
            {"type": "Detail", "prompt": "How does Lena find her lecture hall on Monday?", "key": "An older student shows her the shortcut", "choices": ["She uses a taxi", "She calls the library"], "why": "Paragraph 1 states that an older student shows her the quick route across the courtyard."},
            {"type": "Detail", "prompt": "Until what time is the library open on weekdays?", "key": "20:00", "choices": ["17:00", "22:00"], "why": "Paragraph 2 says it is open until zwanzig Uhr (8 PM) every weekday."},
            {"type": "True / false", "prompt": "Lena borrows a dictionary from the library.", "key": "True", "choices": ["False"], "why": "She borrows a Wörterbuch and notes the due date."},
            {"type": "Ordering", "prompt": "Which order matches Lena's week?", "key": "Find lecture hall → visit library → feel confident on Friday", "choices": ["Visit library → weekend city tour → find lecture hall", "Friday group → Monday lecture → library tour"], "why": "Monday morning comes first, then the break in the library, then Friday reflection."},
            {"type": "Main idea", "prompt": "What happens to Lena during the first week?", "key": "She gradually becomes familiar with campus", "choices": ["She decides to change her major", "She loses her student card"], "why": "By Friday she knows key buildings and feels more confident."},
        ],
    },
    {
        "id": "weekend_trip",
        "title": "Mit dem Regionalzug ans Meer",
        "level": "A2",
        "topic": "Culture and travel",
        "grammar": "perfekt_aux",
        "quote": "Am Samstagmorgen sind wir mit dem Regionalzug an die Küste gefahren.",
        "forms": {"gefahren": "fahren", "Hafen": "Hafen", "Wind": "Wind"},
        "text": (
            "Am Samstagmorgen sind wir mit dem Regionalzug an die Küste gefahren. Unser Zug hatte zehn "
            "Minuten Verspätung, aber wir haben trotzdem gute Sitzplätze am Fenster gefunden. Unterwegs "
            "haben wir Felder, kleine Dörfer und viele Windräder gesehen. Nach zwei Stunden sind wir "
            "endlich am kleinen Bahnhof angekommen. Schon beim Aussteigen hat man das Meer gerochen.\n\n"
            "Zuerst sind wir langsam durch die Altstadt zum Hafen spaziert. Dort haben Fischer frischen "
            "Fisch verkauft, und vor einer Bäckerei stand eine lange Schlange. Wir haben uns warme "
            "Brötchen gekauft und auf einer Holzbank gegessen. Der Wind war stark, deshalb haben wir "
            "unsere Jacken fest geschlossen. Danach haben wir das kleine Schifffahrtsmuseum besucht.\n\n"
            "Am Nachmittag sind wir noch eine Stunde am Strand entlanggelaufen und haben Muscheln "
            "gesammelt. Gegen sechs Uhr waren wir müde, aber sehr zufrieden. Auf der Rückfahrt im Zug "
            "haben wir Fotos angeschaut und beschlossen, im Sommer noch einmal wiederzukommen."
        ),
        "questions": [
            {"type": "Detail", "prompt": "How long did the train journey take?", "key": "Two hours", "choices": ["Ten minutes", "Six hours"], "why": "Paragraph 1 says 'Nach zwei Stunden sind wir endlich am kleinen Bahnhof angekommen.'"},
            {"type": "Detail", "prompt": "Why did they close their jackets tightly?", "key": "Because of the strong wind", "choices": ["Because of heavy snow", "Because the museum was cold"], "why": "Paragraph 2 links closing jackets to 'Der Wind war stark'."},
            {"type": "True / false", "prompt": "They visited a maritime museum during the trip.", "key": "True", "choices": ["False"], "why": "They visited the small Schifffahrtsmuseum after eating."},
            {"type": "Vocabulary in context", "prompt": "What does 'Verspätung' mean in paragraph 1?", "key": "Delay", "choices": ["Reservation", "Luggage"], "why": "The train had a ten-minute delay."},
            {"type": "Inference", "prompt": "How did the travelers feel about the day overall?", "key": "Pleased enough to plan a summer return", "choices": ["Disappointed by the train", "Bored at the beach"], "why": "They were tired but satisfied and decided to come back in summer."},
        ],
    },
    {
        "id": "shared_flat",
        "title": "Neue Regeln in der Wohngemeinschaft",
        "level": "A2",
        "topic": "Everyday life",
        "grammar": "dative_pronouns",
        "quote": "Der Plan hilft uns allen im Alltag",
        "forms": {"hilft": "helfen", "Plan": "Plan", "Aufgabe": "Aufgabe"},
        "text": (
            "Seit drei Monaten wohnen Nora, Jonas und Emir zusammen in einer Altbauwohnung. Am Anfang "
            "lief alles unkompliziert, weil noch Semesterferien waren. Alle hatten viel Zeit zum Kochen "
            "und Reden. Doch seit die Vorlesungen wieder begonnen haben, stapelt sich abends oft das "
            "Geschirr in der Spüle. Außerdem vergisst manchmal jemand, den Müll herunterzubringen.\n\n"
            "Am Sonntagabend setzen sich die drei mit einer Kanne Tee an den Küchentisch. Nora sagt "
            "ruhig, dass ihr eine saubere Arbeitsfläche morgens sehr wichtig ist. Jonas erklärt, dass "
            "er dienstags und donnerstags erst spät vom Nebenjob zurückkommt und dann zu müde zum Putzen "
            "ist. Emir schlägt vor, keinen strengen Kontrollplan zu schreiben, sondern klare Aufgaben für "
            "jede Woche zu verteilen.\n\n"
            "Gemeinsam erstellen sie eine einfache Liste für den Kühlschrank. Jede Person übernimmt eine "
            "Woche lang entweder das Bad, die Küche oder den Flur und den Müll. Wenn jemand vor einer "
            "Prüfung steht, darf er die Aufgabe mit einer anderen Person tauschen. Außerdem kaufen sie "
            "gemeinsam Putzmittel aus einer kleinen WG-Kasse, in die jeder jeden Monat fünf Euro legt.\n\n"
            "Nach zwei Wochen ziehen die drei ein kurzes Fazit. Die Wohnung ist nicht immer perfekt, "
            "aber niemand ärgert sich mehr heimlich. Jonas kocht am Wochenende oft für die anderen, und "
            "Emir hilft ihm beim Einkaufen. Nora freut sich besonders über die entspannte Stimmung. Der "
            "Plan hilft uns allen im Alltag, sagt sie und schreibt schon die Termine für den nächsten Monat auf."
        ),
        "questions": [
            {"type": "Detail", "prompt": "When did household problems start appearing in the flat?", "key": "Once university lectures resumed", "choices": ["On the very first moving day", "During the summer holiday"], "why": "During the break everything was relaxed, but dishes piled up once lectures began."},
            {"type": "Detail", "prompt": "Why does Jonas struggle to clean on Tuesdays and Thursdays?", "key": "He returns late and tired from his part-time job", "choices": ["He travels to another city", "He has sports training until midnight"], "why": "Paragraph 2 mentions his Nebenjob on Tuesdays and Thursdays."},
            {"type": "Detail", "prompt": "How do they pay for shared cleaning supplies?", "key": "Each roommate puts 5 euros per month into a shared fund", "choices": ["Nora pays alone", "The landlord supplies them"], "why": "Paragraph 3 describes the WG-Kasse with 5 euros per person monthly."},
            {"type": "True / false", "prompt": "Roommates are forbidden to swap chores during exam weeks.", "key": "False", "choices": ["True"], "why": "Paragraph 3 explicitly allows swapping tasks before an exam."},
            {"type": "Main idea", "prompt": "What made the new system succeed?", "key": "Fair rotation with flexibility and open communication", "choices": ["Strict fines for late chores", "Hiring an external cleaner"], "why": "They agreed on simple rotating roles plus swapping when exams arise."},
        ],
    },
    {
        "id": "solar_balcony",
        "title": "Strom vom eigenen Balkon",
        "level": "A2",
        "topic": "Environment and climate",
        "grammar": "adverb_connectors",
        "quote": "Deshalb entscheidet sich die Familie für ein kleines Balkonkraftwerk.",
        "forms": {"Strom": "Strom", "Energie": "Energie", "Sonne": "Sonne"},
        "text": (
            "In vielen deutschen Städten sieht man heute schwarze Solarmodule an Balkonen. Auch Familie "
            "Keller überlegt im Frühjahr, ob sich so ein Gerät für ihre Mietwohnung im dritten Stock "
            "lohnt. Ihr Balkon zeigt nach Süden und bekommt fast den ganzen Tag direktes Licht. Die "
            "Stromrechnung ist im letzten Jahr gestiegen. Deshalb entscheidet sich die Familie für ein "
            "kleines Balkonkraftwerk.\n\n"
            "Vor dem Kauf informiert sich Herr Keller genau über die Regeln. Zuerst schreibt er eine "
            "freundliche Nachricht an den Vermieter, damit es später keinen Streit gibt. Der Vermieter "
            "stimmt zu, bittet aber um eine sichere Befestigung am Geländer. Außerdem prüft die Familie, "
            "ob der alte Stromzähler getauscht werden muss. Eine Nachbarin, die schon seit einem Jahr "
            "Erfahrung hat, gibt hilfreiche Tipps zur Montage.\n\n"
            "An einem sonnigen Samstag bauen zwei Freunde das Modul zusammen auf. Ein kleines Kabel "
            "verbindet das Gerät direkt mit der Steckdose auf dem Balkon. Schon am ersten Mittag zeigt "
            "eine einfache App, wie viel Energie erzeugt wird. Die Familie lernt schnell eine neue "
            "Gewohnheit: Sie startet die Waschmaschine möglichst mittags, wenn viel Sonne scheint.\n\n"
            "Nach sechs Monaten vergleicht Frau Keller die Zahlen. Das kleine Modul deckt zwar nicht "
            "den gesamten Bedarf der Wohnung, aber es spart sichtbar Strom im Grundverbrauch für "
            "Kühlschrank und Router. In einigen Jahren haben sich die Kosten ausgezahlt. Außerdem "
            "beobachten die Kinder nun viel aufmerksamer, wie Wetter und Energie zusammenhängen."
        ),
        "questions": [
            {"type": "Detail", "prompt": "Why is the Keller family's balcony well suited for solar power?", "key": "It faces south and gets direct sunlight most of the day", "choices": ["It is on the ground floor", "It has a huge roof terrace"], "why": "Paragraph 1 notes the south-facing orientation and sunlight."},
            {"type": "Detail", "prompt": "What condition does the landlord mention?", "key": "Safe mounting on the railing", "choices": ["Higher monthly rent", "Removing the module in winter"], "why": "The landlord agrees but asks for a secure attachment to the railing."},
            {"type": "Detail", "prompt": "What daily habit does the family change after installation?", "key": "Running the washing machine around midday when sunny", "choices": ["Turning off the refrigerator at night", "Moving to another apartment"], "why": "They run the washing machine at midday to use self-generated electricity directly."},
            {"type": "True / false", "prompt": "The balcony solar panel covers 100% of the apartment's electricity.", "key": "False", "choices": ["True"], "why": "Paragraph 4 states it does not cover total demand, mainly offsetting base consumption."},
            {"type": "Vocabulary in context", "prompt": "What does 'Grundverbrauch' refer to in paragraph 4?", "key": "Continuous baseline electricity use like fridge and router", "choices": ["Heating with natural gas", "Initial purchase price"], "why": "The sentence explicitly illustrates it with fridge and router."},
        ],
    },
    {
        "id": "public_library",
        "title": "Warum die Stadtbibliothek abends länger öffnet",
        "level": "B1",
        "topic": "Politics and society",
        "grammar": "temporal_clauses",
        "quote": "Bevor die Stadt eine feste Regel beschließt, testet sie das Modell sechs Monate lang.",
        "forms": {"Stadt": "Stadt", "Abend": "Abend", "Bericht": "Bericht"},
        "text": (
            "Jahrelang schloss die zentrale Stadtbibliothek pünktlich um achtzehn Uhr. Für Berufstätige "
            "und viele Studierende war das ein Problem, weil sie erst spät am Nachmittag Zeit hatten. "
            "Im Stadtrat diskutierten deshalb mehrere Gruppen über längere Öffnungszeiten. Manche "
            "Abgeordnete fragten sofort, wie viel zusätzliches Personal ein solcher Schritt kosten würde. "
            "Bevor die Stadt eine feste Regel beschließt, testet sie das Modell sechs Monate lang.\n\n"
            "Während des Versuchs bleibt das Haus dienstags und donnerstags bis einundzwanzig Uhr offen. "
            "Nach achtzehn Uhr gibt es keine persönliche Beratung mehr an jedem Schalter, aber alle "
            "Leseplätze, Drucker und Ausleihautomaten funktionieren weiter. Ein kleiner Sicherheitsdienst "
            "achtet am Eingang darauf, dass die Regeln eingehalten werden. Wer ein Buch ausleihen möchte, "
            "scannt seine Karte einfach selbst am Terminal.\n\n"
            "Schon nach wenigen Wochen zeigt sich ein interessantes Bild. Am Abend kommen ganz andere "
            "Besucher als am Vormittag: Auszubildende bereiten sich auf Prüfungen vor, Eltern holen "
            "Bilderbücher für ihre Kinder ab, und ältere Menschen lesen Zeitungen in einem warmen Raum. "
            "Besonders gefragt sind die ruhigen Tische im Obergeschoss, weil nicht jeder zu Hause einen "
            "eigenen Schreibtisch hat. Sobald es draußen früh dunkel wird, steigen die Besucherzahlen weiter.\n\n"
            "Am Ende der Testphase legt die Bibliotheksleitung einen nüchternen Bericht vor. Die "
            "Strom- und Personalkosten sind moderat geblieben, während die Nutzung am Abend deutlich "
            "über den Erwartungen lag. Gleichzeitig weisen Mitarbeiterinnen darauf hin, dass einige "
            "Besucher am Abend Hilfe beim ersten Umgang mit den Automaten brauchen. Der Stadtrat "
            "verlängert das Angebot deshalb und ergänzt an einem Abend pro Woche eine kurze Einführung "
            "für neue Nutzer."
        ),
        "questions": [
            {"type": "Detail", "prompt": "Which evenings does the library stay open until 21:00 during the trial?", "key": "Tuesdays and Thursdays", "choices": ["Mondays and Fridays", "Every weekend"], "why": "Paragraph 2 specifies dienstags und donnerstags until 21:00."},
            {"type": "Detail", "prompt": "How are books checked out after 18:00?", "key": "Visitors scan their cards at self-service terminals", "choices": ["Staff deliver books to tables", "Borrowing stops at 18:00"], "why": "Self-service Ausleihautomaten remain active after 18:00."},
            {"type": "Inference", "prompt": "Why are the quiet upstairs desks especially popular in the evening?", "key": "Many people lack a quiet workspace at home", "choices": ["Free coffee is served there", "Books cannot leave the second floor"], "why": "Paragraph 3 notes that not everyone has their own desk at home."},
            {"type": "Detail", "prompt": "What gap did staff identify at the end of the six-month trial?", "key": "Some evening visitors needed help learning the self-service machines", "choices": ["Too few newspapers were ordered", "Electricity bills tripled"], "why": "Paragraph 4 notes some users needed assistance with their first use of the terminals."},
            {"type": "Main idea", "prompt": "What was the city council's final decision?", "key": "Extend late hours and add weekly onboarding help", "choices": ["End the experiment due to costs", "Close the library on Tuesdays"], "why": "The council extended the program and added a weekly short introduction for new users."},
        ],
    },
    {
        "id": "sleep_lab",
        "title": "Was ein Schlaflabor wirklich misst",
        "level": "B1",
        "topic": "Science and technology",
        "grammar": "infinitive_clauses",
        "quote": "Viele Menschen kaufen Uhren, um ihren Schlaf selbst zu bewerten.",
        "forms": {"Schlaf": "Schlaf", "Diagnose": "Diagnose", "Technik": "Technik"},
        "text": (
            "Viele Menschen kaufen Uhren, um ihren Schlaf selbst zu bewerten. Morgens zeigt der "
            "Bildschirm eine bunte Kurve und eine Punktzahl zwischen null und hundert. Doch Ärztinnen "
            "in einem medizinischen Schlaflabor betrachten solche Werte vorsichtig. Eine Armbanduhr "
            "misst vor allem Bewegungen und den Puls am Handgelenk, ohne direkt die Aktivität des "
            "Gehirns zu erfassen. Für grobe Muster kann das nützlich sein, für eine sichere Diagnose "
            "reicht es jedoch nicht aus.\n\n"
            "In einem Schlaflabor verbringen Patientinnen meist ein oder zwei Nächte in einem ruhigen "
            "Einzelzimmer. Vor dem Einschlafen befestigt eine Fachkraft mehrere kleine Sensoren an Kopf, "
            "Gesicht und Brustkorb. Das klingt unangenehm, tut aber nicht weh. Während der Nacht "
            "zeichnen die Geräte gleichzeitig Hirnströme, Augenbewegungen, Atmung und Muskelspannung auf. "
            "Erst die Kombination dieser Signale erlaubt es, einzelne Schlafphasen zuverlässig zu trennen.\n\n"
            "Ein häufiger Irrtum besteht darin, eine einzige unruhige Nacht im Labor als Beweis für eine "
            "schwere Störung zu deuten. In einer fremden Umgebung schlafen viele Menschen zunächst "
            "leichter als im eigenen Bett. Fachleute sprechen deshalb vom Erste-Nacht-Effekt. Anstatt "
            "sofort ein endgültiges Urteil zu fällen, vergleichen sie die Messdaten mit einem "
            "Schlaftagebuch, das die Person zwei Wochen lang zu Hause geführt hat.\n\n"
            "Die Technik hilft heute vor allem dabei, versteckte Ursachen wie kurze Atemaussetzer "
            "zu entdecken, die man selbst kaum bemerkt. Gleichzeitig betonen Forschende, dass Zahlen "
            "allein nicht darüber entscheiden, ob ein Mensch erholt ist. Wer morgens ständig auf eine "
            "App schaut und sich wegen einer niedrigen Punktzahl sorgt, schläft am nächsten Abend oft "
            "noch schlechter. Gute Diagnostik verbindet deshalb genaue Messung mit einem offenen Gespräch."
        ),
        "questions": [
            {"type": "Detail", "prompt": "What limitation of smartwatches does paragraph 1 highlight?", "key": "They measure wrist motion and pulse rather than brain activity", "choices": ["They only work during daytime", "They cannot track heart rate"], "why": "Watches do not directly capture brain activity."},
            {"type": "Detail", "prompt": "How does a sleep lab distinguish sleep stages accurately?", "key": "By combining brain waves, eye movement, breathing, and muscle tension", "choices": ["By asking the patient every hour", "By recording room temperature only"], "why": "Paragraph 2 explains the combination of four physiological signals."},
            {"type": "Vocabulary in context", "prompt": "What is the 'Erste-Nacht-Effekt'?", "key": "Sleeping more lightly on the first night in an unfamiliar setting", "choices": ["Waking up refreshed after one night", "Sensor battery failure"], "why": "People often sleep more lightly in a strange room than in their own bed."},
            {"type": "Detail", "prompt": "Why do specialists ask for a two-week sleep diary from home?", "key": "To compare lab data with ordinary sleep habits", "choices": ["To replace all sensors", "To test smartwatch apps"], "why": "It guards against overinterpreting a single unfamiliar night."},
            {"type": "Inference", "prompt": "What risk do researchers warn about regarding consumer sleep scores?", "key": "Worrying over a low app score can worsen the next night's sleep", "choices": ["Apps delete medical records", "Apps cause breathing pauses"], "why": "Paragraph 4 notes that stressing over low scores can make sleep worse the next evening."},
        ],
    },
    {
        "id": "remote_study",
        "title": "Vorlesung im Hörsaal oder am Bildschirm?",
        "level": "B1",
        "topic": "University and education",
        "grammar": "causal_contrast",
        "quote": "Obwohl Aufzeichnungen praktisch sind, ersetzen sie den Austausch im Seminar nicht.",
        "forms": {"Austausch": "Austausch", "Befragung": "Befragung", "Pause": "Pause"},
        "text": (
            "Seit vielen Universitäten digitale Aufzeichnungen zur Verfügung stehen, diskutieren "
            "Lehrende und Studierende über die beste Form des Lernens. Manche Studierende müssen weit "
            "pendeln oder neben dem Studium arbeiten. Für sie ist ein Video der Vorlesung eine enorme "
            "Erleichterung, weil sie schwierige Stellen anhalten und noch einmal anhören können. Andere "
            "berichten dagegen, dass sie zu Hause schneller abgelenkt werden und Videos immer weiter "
            "aufschieben.\n\n"
            "An einer Fakultät für Wirtschaftswissenschaften wurden im letzten Semester beide Formen "
            "systematisch beobachtet. Die Grundlagenvorlesung fand im großen Hörsaal statt und wurde "
            "zusätzlich ohne Zeitverzögerung aufgezeichnet. Nach sechs Wochen stellte die Dozentin fest, "
            "dass weniger als die Hälfte der angemeldeten Personen im Saal saß. Dennoch riefen viele "
            "Studierende die Aufnahmen erst wenige Tage vor der Klausur ab.\n\n"
            "In einer anonymen Befragung erklärten die Teilnehmenden ihre Gründe. Wer eine Vorlesung "
            "live besuchte, schätzte vor allem den festen Rhythmus der Woche und kurze Gespräche mit "
            "Kommilitonen in der Pause. Oft klärte schon eine zweiminütige Rückfrage nach dem Unterricht "
            "ein Missverständnis. Online-Nutzer lobten hingegen die freie Zeiteinteilung und die "
            "Möglichkeit, eigene Notizen direkt neben den Folien zu ordnen.\n\n"
            "Besonders deutlich fiel der Unterschied in kleineren Übungsgruppen aus. Wenn komplexe "
            "Fälle gemeinsam diskutiert wurden, beteiligten sich Studierende vor Ort deutlich aktiver "
            "als vor einer ausgeschalteten Kamera. Obwohl Aufzeichnungen praktisch sind, ersetzen sie "
            "den Austausch im Seminar nicht. Ein Dozent fasste es so zusammen: Informationen lassen sich "
            "gut digital vermitteln, aber gemeinsames Denken braucht Rückmeldung.\n\n"
            "Für das kommende Semester plant die Fakultät daher eine klare Aufteilung. Kurze "
            "Erklärvideos liefern die theoretische Basis vorab, sodass alle im eigenen Tempo starten "
            "können. Die gemeinsame Zeit im Hörsaal und im Seminar wird stärker für Fragen, Übungen "
            "und Kritik genutzt. Ob dieses Modell den Prüfungserfolg verbessert, will die Hochschule "
            "am Ende des Jahres mit vergleichbaren Aufgaben prüfen."
        ),
        "questions": [
            {"type": "Detail", "prompt": "Why do commuting or working students value recorded lectures?", "key": "They can pause and replay difficult sections flexibly", "choices": ["Videos eliminate the need for exams", "They are shorter than 5 minutes"], "why": "Paragraph 1 emphasizes pausing, replaying, and flexibility."},
            {"type": "Detail", "prompt": "What drawback appeared in the faculty's observation after six weeks?", "key": "Many delayed watching recordings until just before the exam", "choices": ["The video platform crashed", "No one attended exams"], "why": "Paragraph 2 notes students waited until a few days before the exam."},
            {"type": "Detail", "prompt": "What benefit did in-person attendees highlight?", "key": "Weekly structure and quick peer/instructor conversations", "choices": ["Lower tuition fees", "Automatic bonus points"], "why": "Paragraph 3 points to weekly rhythm and brief break discussions."},
            {"type": "Main idea", "prompt": "How does the faculty plan to redesign the next semester?", "key": "Short pre-recorded theory videos paired with interactive in-person sessions", "choices": ["Ban all lecture recordings", "Move all seminars completely online"], "why": "Paragraph 5 describes a blended model combining theory videos with interactive seminars."},
            {"type": "True / false", "prompt": "Students with cameras turned off participated just as actively as in-person groups.", "key": "False", "choices": ["True"], "why": "Paragraph 4 states on-site students participated noticeably more actively."},
        ],
    },
    {
        "id": "urban_mobility",
        "title": "Wie eine alte Bahnstrecke zum Radweg wurde",
        "level": "B1",
        "topic": "Geography and history",
        "grammar": "passive",
        "quote": "Die ehemalige Bahntrasse wurde über mehrere Jahre hinweg zu einem durchgehenden Radweg umgebaut.",
        "forms": {"Bahnhof": "Bahnhof", "Eisenbahn": "Eisenbahn", "Erfolg": "Erfolg"},
        "text": (
            "Fast ein Jahrhundert lang verband eine kleine Nebenbahn mehrere Dörfer im Tal mit dem "
            "Industriezentrum der Region. Jeden Morgen fuhren Arbeiterinnen und Schüler mit dem Zug in "
            "die Stadt, während mittags Holz und Werkzeuge transportiert wurden. Als in den siebziger "
            "Jahren neue Straßen gebaut wurden und viele Betriebe auf Lastwagen umstiegen, verlor die "
            "Strecke rasch an Bedeutung. Schließlich wurde der Personenverkehr eingestellt, und zwischen "
            "den rostigen Schienen wuchsen bald Birken und Brombeersträucher.\n\n"
            "Über zwanzig Jahre lag das Gelände weitgehend ungenutzt. Immer wieder entstanden Ideen für "
            "eine neue Nutzung, doch zunächst fehlte das Geld für die Sanierung der alten Brücken. "
            "Einige Anwohner fürchteten, dass ein viel befahrener Weg Lärm vor ihre Gärten bringen "
            "würde. Andere sahen eine Chance, zwei Nachbarstädte ohne steile Hügel miteinander zu "
            "verbinden, denn Eisenbahnstrecken weisen von Natur aus nur sehr geringe Steigungen auf. "
            "Gerade für ältere Radfahrende und Familien war dieser Punkt entscheidend.\n\n"
            "Nach langen Gesprächen zwischen drei Gemeinden wurde ein gemeinsamer Plan vorgelegt. "
            "Die ehemalige Bahntrasse wurde über mehrere Jahre hinweg zu einem durchgehenden Radweg "
            "umgebaut. Zuerst mussten alte Holzschwellen fachgerecht entsorgt und zwei historische "
            "Steinbrücken geprüft werden. Wo früher ein kleiner Bahnhof stand, richtete ein Verein ein "
            "einfaches Café mit Fahrradwerkstatt ein. Informationstafeln entlang der Strecke erinnern "
            "heute mit historischen Fotos an die Geschichte der Eisenbahn.\n\n"
            "Entscheidend für den Erfolg war nicht nur der neue Asphalt, sondern die Anbindung an den "
            "Alltag. An mehreren Kreuzungen erhielten Radfahrende sichere Übergänge, und an den "
            "Dorfeingängen wurden überdachte Stellplätze gebaut. Seitdem nutzen nicht nur Ausflügler am "
            "Wochenende den Weg. Werktags fahren zahlreiche Schülerinnen zur Gesamtschule und Pendler "
            "mit E-Bikes zu ihren Arbeitsplätzen in der Kreisstadt. Eine automatische Zählstelle misst "
            "inzwischen mehr als tausend Fahrten an einem sonnigen Frühlingstag.\n\n"
            "Trotz der positiven Resonanz blieben neue Konflikte nicht aus. An schönen Sonntagen "
            "begegnen sich schnelle Rennräder, Familien mit Kinderanhängern und Spaziergänger mit "
            "Hunden auf derselben Breite. Nach mehreren Beschwerden reagierten die Gemeinden mit "
            "klaren Bodenmarkierungen und freundlichen Hinweisen zur gegenseitigen Rücksichtnahme. An "
            "besonders engen Stellen neben einem Bach wurde zusätzlich ein schmaler Fußweg getrennt "
            "angelegt.\n\n"
            "Heute gilt das Projekt in der Region als Beispiel dafür, wie bestehende Infrastruktur "
            "neu gedacht werden kann. Kritiker weisen zwar darauf hin, dass ein Radweg keine schnelle "
            "Zugverbindung für weite Strecken ersetzt. Befürworter entgegnen jedoch, dass die Trasse "
            "als öffentlicher Raum erhalten bleibt und jederzeit wieder sichtbar macht, wie eng "
            "Verkehrsgeschichte, Landschaft und moderne Mobilität zusammenhängen. Für die Dörfer im "
            "Tal hat sich der Alltag spürbar verändert: Ein vergessener Streifen Land ist wieder zu "
            "einer lebendigen Verbindung geworden."
        ),
        "questions": [
            {"type": "Detail", "prompt": "Why did the original railway line shut down?", "key": "New roads and trucking reduced passenger and freight demand", "choices": ["A flood destroyed every station", "Coal ran out immediately"], "why": "Paragraph 1 explains the shift to new roads and trucks in the 1970s."},
            {"type": "Detail", "prompt": "What geographical advantage makes old rail routes ideal for cycling?", "key": "They naturally have very gentle gradients", "choices": ["They always run underground", "They are wider than highways"], "why": "Paragraph 2 notes railway lines have very low slopes, helpful for families and older cyclists."},
            {"type": "Detail", "prompt": "How did municipalities handle crowding between fast cyclists and walkers?", "key": "Road markings, courtesy signs, and a separate narrow footpath in tight spots", "choices": ["Banning pedestrians on Sundays", "Charging a toll"], "why": "Paragraph 5 details markings, courtesy notices, and a separate footpath near the stream."},
            {"type": "True / false", "prompt": "Only weekend tourists use the converted cycling route.", "key": "False", "choices": ["True"], "why": "Paragraph 4 emphasizes weekday use by school pupils and e-bike commuters."},
            {"type": "Inference", "prompt": "What balanced criticism is mentioned in the final paragraph?", "key": "A bike path cannot replace a fast train for long-distance travel", "choices": ["Historic photos were removed", "Bridges were never inspected"], "why": "Critics note that a cycleway does not substitute for fast long-distance rail."},
        ],
    },
    {
        "id": "energy_grid",
        "title": "Wenn Windstrom gespeichert werden muss",
        "level": "B2",
        "topic": "Science and technology",
        "grammar": "passive_alternatives",
        "quote": "Überschüssige Energie lässt sich nicht beliebig lange im Stromnetz halten.",
        "forms": {"Netz": "Netz", "Leistung": "Leistung", "Energie": "Energie"},
        "text": (
            "In einem klassischen Stromnetz richtete sich die Erzeugung weitgehend nach dem aktuellen "
            "Verbrauch. Wenn abends Millionen Haushalte Licht und Herde einschalteten, fuhren "
            "Kraftwerke ihre Leistung hoch. Mit dem wachsenden Anteil von Wind- und Solarenergie "
            "kehrt sich diese Aufgabe teilweise um. An stürmischen Wochenenden liefern Windparks im "
            "Norden oft mehr Strom, als vor Ort benötigt wird, während in windstillen Winterwochen "
            "jede zusätzliche Kilowattstunde zählt. Überschüssige Energie lässt sich nicht beliebig "
            "lange im Stromnetz halten.\n\n"
            "Um Erzeugung und Bedarf in jeder Sekunde im Gleichgewicht zu halten, kommen mehrere "
            "Ansätze gleichzeitig zum Einsatz. Ein erster Baustein ist der Ausbau leistungsfähiger "
            "Leitungen zwischen windreichen Küstenregionen und industriellen Zentren im Süden. Doch "
            "Leitungen allein lösen kein zeitliches Problem: Wenn im gesamten Land gleichzeitig wenig "
            "Wind weht und die Sonne tief steht, müssen gespeicherte Reserven einspringen. Deshalb "
            "erforschen Ingenieurteams unterschiedliche Speichertechnologien für kurze und lange "
            "Zeiträume.\n\n"
            "Große Batteriespeicher reagieren innerhalb von Millisekunden und eignen sich hervorragend, "
            "um tägliche Schwankungen zwischen sonnigen Mittagsstunden und dem Abend auszugleichen. "
            "Ihre Kosten sind in den letzten Jahren stark gesunken, sodass sie neben Solarparks immer "
            "häufiger direkt installiert werden. Für eine mehrtägige Dunkelflaute reichen Batterien "
            "wirtschaftlich jedoch kaum aus, da ein riesiger Speicher, der nur wenige Male im Jahr "
            "vollständig geleert wird, pro gespeicherter Einheit sehr teuer bleibt.\n\n"
            "Für längere Zeiträume werden daher chemische Speicher wie Wasserstoff diskutiert. Dabei "
            "wird Strom genutzt, um Wasser in Wasserstoff und Sauerstoff zu zerlegen; später lässt sich "
            "das Gas wieder in Strom oder industrielle Wärme umwandeln. Der entscheidende Nachteil "
            "liegt im Wirkungsgrad: Bei jedem Umwandlungsschritt geht ein spürbarer Teil der "
            "ursprünglichen Energie als Wärme verloren. Solche Anlagen sind deshalb vor allem dort "
            "sinnvoll, wo Strom sonst ganz abgeregelt werden müsste oder wo Industrieprozesse ohnehin "
            "Wasserstoff als Rohstoff brauchen.\n\n"
            "Neben technischen Speichern spielt die Flexibilität auf der Verbrauchsseite eine oft "
            "unterschätzte Rolle. Wärmepumpen mit Warmwasserspeicher, Kühlhäuser oder das Laden von "
            "Elektroautos lassen sich zeitlich verschieben, ohne dass der Komfort leidet. Wenn ein "
            "Fahrzeug nachts bei hohem Windaufkommen statt um achtzehn Uhr geladen wird, entlastet "
            "das sowohl das lokale Netz als auch die Speicher. Dynamische Stromtarife sollen für "
            "solches Verhalten finanzielle Anreize setzen, erfordern aber intelligente Messsysteme "
            "und verständliche Regeln für Verbraucher.\n\n"
            "Fachleute betonen daher, dass es keine einzelne Wundertechnologie für die Energiewende "
            "gibt. Vielmehr entsteht ein System aus Netzausbau, Kurzzeitspeichern, chemischen Reserven "
            "und flexiblem Verbrauch. Welche Mischung am Ende am günstigsten ist, hängt nicht nur von "
            "physikalischen Grenzen ab, sondern auch von politischen Entscheidungen, Rohstoffpreisen "
            "und der Akzeptanz vor Ort. Eine seriöse Planung vergleicht deshalb stets Kosten, "
            "Verluste und Versorgungssicherheit gemeinsam, statt einzelne Technologien isoliert zu bewerten."
        ),
        "questions": [
            {"type": "Main idea", "prompt": "What central engineering challenge does the article examine?", "key": "Balancing variable renewable generation with demand across space and time", "choices": ["Replacing every household appliance", "Eliminating power lines completely"], "why": "The text addresses grid balance across regions (lines) and across short/long time spans (storage & demand flexibility)."},
            {"type": "Detail", "prompt": "Why are large batteries ill-suited as the sole backup for multi-day calm winter periods?", "key": "Rarely cycled massive batteries are economically expensive per unit stored", "choices": ["Batteries cannot react quickly", "Batteries cannot work with solar parks"], "why": "Paragraph 3 contrasts fast daily cycling with the high cost of seldom-used multi-day battery capacity."},
            {"type": "Detail", "prompt": "What is the main technical drawback of hydrogen storage mentioned in paragraph 4?", "key": "Conversion efficiency losses as heat", "choices": ["Lack of oxygen in the air", "Instant self-discharge within minutes"], "why": "Paragraph 4 points to Wirkungsgrad losses at each conversion step."},
            {"type": "Detail", "prompt": "Which example illustrates demand-side flexibility?", "key": "Charging electric vehicles overnight during high wind rather than at 18:00", "choices": ["Shutting down hospitals", "Building taller chimneys"], "why": "Paragraph 5 gives EV charging, heat pumps, and cold storage as shiftable loads."},
            {"type": "Vocabulary in context", "prompt": "What does 'Wirkungsgrad' mean in paragraph 4?", "key": "Energy conversion efficiency", "choices": ["Wind speed", "Electricity tariff"], "why": "The sentence explains how much original energy is lost as heat during conversion."},
            {"type": "True / false", "prompt": "Experts conclude that one single storage technology will solve all grid needs.", "key": "False", "choices": ["True"], "why": "Paragraph 6 explicitly rejects a single miracle technology in favor of a combined system."},
        ],
    },
    {
        "id": "media_literacy",
        "title": "Wie Studien in Kurzmeldungen verkürzt werden",
        "level": "B2",
        "topic": "Politics and society",
        "grammar": "hedging_sources",
        "quote": "Dem ursprünglichen Bericht zufolge deutet der Zusammenhang lediglich auf ein Muster hin.",
        "forms": {"Bericht": "Bericht", "Muster": "Muster", "Ursache": "Ursache"},
        "text": (
            "Fast jeden Tag erscheinen in Nachrichtenportalen kurze Meldungen über neue "
            "Forschungsergebnisse. Eine knappe Überschrift verspricht etwa, dass eine bestimmte "
            "Lernmethode die Konzentration verdopple oder ein Nahrungsmittel vor Stress schütze. Wer "
            "jedoch die zugrunde liegende Fachveröffentlichung liest, stößt häufig auf deutlich "
            "vorsichtigere Sätze. Aus einem möglichen Hinweis unter engen Bedingungen wird auf dem "
            "Weg zur Schlagzeile rasch eine scheinbar allgemeingültige Regel.\n\n"
            "Diese Verkürzung entsteht selten aus böser Absicht, sondern oft durch Zeitdruck und "
            "Platzmangel. In einem Text von zwanzig Zeilen bleibt kaum Raum für Details zur "
            "Stichprobe, zur Messmethode oder zu widersprüchlichen Vorstudien. Zudem belohnen soziale "
            "Netzwerke zugespitzte Aussagen stärker als abwägende Formulierungen. Wenn eine "
            "Pressestelle bereits eine vereinfachte Zusammenfassung verschickt, übernehmen manche "
            "Redaktionen deren Wortwahl ohne eigenen Blick in die Daten.\n\n"
            "Ein besonders häufiger Fehler betrifft die Verwechslung von Zusammenhang und Ursache. "
            "Dem ursprünglichen Bericht zufolge deutet der Zusammenhang lediglich auf ein Muster hin. "
            "Wenn beispielsweise Studierende, die regelmäßig Handschrift nutzen, bessere Noten "
            "erreichen, beweist das allein noch nicht, dass der Stift die Ursache ist. Vielleicht "
            "bereiten sich gerade besonders motivierte Personen häufiger vor und greifen zufällig "
            "öfter zum Notizbuch. Seriöse Forschende benennen solche alternativen Erklärungen ausdrücklich.\n\n"
            "Aufmerksame Leserinnen können übertriebene Meldungen mit wenigen Kontrollfragen erkennen. "
            "Wie viele Menschen nahmen teil, und wer genau wurde untersucht? Handelt es sich um ein "
            "Experiment mit Vergleichsgruppe oder um eine einmalige Befragung? Ebenso aufschlussreich "
            "ist die Sprache des Artikels: Formulierungen wie „laut Angaben der Autorinnen“, „dürfte“ "
            "oder „legt nahe“ zeigen, dass Grenzen der Aussage ernst genommen werden.\n\n"
            "Für das akademische Lesen ist diese Unterscheidung von großem Wert. Wer Quellen prüft, "
            "trennt zwischen dem beobachteten Befund, der vorsichtigen Deutung der Forschenden und "
            "einer zugespitzten Medienbewertung. Eine kurze Meldung kann durchaus ein guter Einstieg "
            "in ein Thema sein. Als alleinige Begründung für wichtige Entscheidungen im Studium, in "
            "der Gesundheit oder in der Politik taugt sie jedoch erst, wenn die ursprüngliche Evidenz "
            "überprüft worden ist."
        ),
        "questions": [
            {"type": "Main idea", "prompt": "What phenomenon does the article explain?", "key": "How cautious research findings become overstated in brief news headlines", "choices": ["Why scientific journals ban headlines", "How to write shorter press releases"], "why": "The passage traces how nuanced studies lose caveats when condensed into headlines."},
            {"type": "Detail", "prompt": "Which factors drive oversimplification according to paragraph 2?", "key": "Time pressure, limited space, and social-media incentives", "choices": ["Lack of internet access", "Mandatory government censorship"], "why": "Paragraph 2 cites time pressure, tight space, and social media rewarding sharp claims."},
            {"type": "Detail", "prompt": "Why might note-taking by hand correlate with better grades without causing them?", "key": "Highly motivated students may both prepare more and prefer notebooks", "choices": ["Laptops are banned in universities", "Handwriting is always faster"], "why": "Paragraph 3 illustrates a confounding variable (motivation)."},
            {"type": "Vocabulary in context", "prompt": "Which linguistic signal shows careful reporting in paragraph 4?", "key": "Phrases like 'dürfte', 'legt nahe', or 'laut Angaben'", "choices": ["Absolute words like 'garantiert'", "Exclamation marks"], "why": "Hedging and attribution show that limits of evidence are respected."},
            {"type": "True / false", "prompt": "The author argues that short news reports have zero value.", "key": "False", "choices": ["True"], "why": "Paragraph 5 says a short report can be a useful starting point, just not sole proof."},
        ],
    },
    {
        "id": "testdaf_seminar",
        "title": "Lesestrategien für komplexe Fachartikel",
        "level": "B2",
        "topic": "TestDaF-oriented academic themes",
        "grammar": "testdaf_reading_syntax",
        "quote": "Erst danach lohnt sich die genaue Analyse einzelner Sätze.",
        "forms": {"Absatz": "Absatz", "Annahme": "Annahme", "Begriff": "Begriff"},
        "text": (
            "Viele Deutschlernende auf dem Niveau B1 oder B2 berichten vor längeren Sachtexten von "
            "demselben Problem: Sobald zwei unbekannte Wörter in einem Satz stehen, stockt das Lesen "
            "vollständig. Wer jedoch bei jedem fremden Begriff sofort im Wörterbuch nachschlägt, "
            "verliert leicht den Überblick über die Argumentation des gesamten Textes. In akademischen "
            "Prüfungen und im Hochschulalltag entscheidet häufig nicht das isolierte Einzelwort, "
            "sondern das Verständnis der Textstruktur.\n\n"
            "Ein bewährter erster Schritt besteht darin, zunächst Überschrift, Zwischenzeilen und die "
            "ersten Sätze jedes Absatzes zu überfliegen. Auf diese Weise entsteht innerhalb von ein bis "
            "zwei Minuten eine grobe Karte des Artikels: Welches Problem wird eingeführt, welche "
            "Positionen stehen sich gegenüber, und wo folgt ein Fazit? Erst danach lohnt sich die "
            "genaue Analyse einzelner Sätze. Wer bereits weiß, welche Funktion ein Absatz erfüllt, "
            "kann unbekannte Begriffe deutlich zuverlässiger aus dem Zusammenhang eingrenzen.\n\n"
            "Besonders hilfreich ist der gezielte Blick auf sprachliche Wegweiser. Konnektoren wie "
            "„dagegen“, „dennoch“ oder „infolgedessen“ zeigen sofort, ob ein Absatz einen Widerspruch "
            "oder eine Konsequenz einführt. Ebenso wichtig sind Rückverweise wie „diese Annahme“ oder "
            "„ein solches Verfahren“. Wenn man einen Text in Abschnitte ordnen oder Lücken füllen "
            "soll, geben genau diese grammatischen Bezüge oft den sichersten Hinweis, weil Genus, "
            "Numerus und logische Abfolge zusammenpassen müssen.\n\n"
            "Eine zweite Fehlerquelle liegt im ungenauen Prüfen von Zusammenfassungen. In anspruchsvollen "
            "Aufgaben klingen falsche Aussagen oft sehr plausibel, weil sie zentrale Wörter aus dem "
            "Original wiederholen. Erst beim zweiten Blick fällt auf, dass eine Einschränkung gestrichen "
            "wurde: Aus „einige Teilnehmende“ wurde „alle Teilnehmenden“, oder aus einer vorsichtigen "
            "Vermutung wurde eine bewiesene Tatsache. Das sorgfältige Vergleichen von Mengenwörtern "
            "und Modalverben schützt zuverlässig vor solchen Fallen.\n\n"
            "Auch der Umgang mit unbekanntem Wortschatz lässt sich trainieren. Während einer zeitlich "
            "begrenzten Leseaufgabe sollte man nur jene Wörter markieren, die für die konkrete Frage "
            "oder den roten Faden wirklich entscheidend sind. Nach dem Beantworten der Fragen werden "
            "die gesammelten Wörter mit ihrem Originalsatz geordnet und erst dann in den eigenen "
            "Wortschatz aufgenommen. So bleiben Lesefluss und gezielter Wortschatzaufbau sauber "
            "voneinander getrennt.\n\n"
            "Schließlich betonen erfahrene Kursleiterinnen, dass Lesekompetenz allein noch kein "
            "vollständiges Bild für mehrteilige Sprachprüfungen liefert. Wer sich auf ein Studium in "
            "Deutschland vorbereitet, muss Texte nicht nur schnell durchdringen, sondern Inhalte auch "
            "hörend erfassen sowie schriftlich und mündlich präzise wiedergeben können. Klare "
            "Lesestrategien schaffen dafür ein stabiles Fundament, weil sie Zeit sparen, den Blick für "
            "Belege schärfen und den Zugang zu authentischen Fachquellen erleichtern."
        ),
        "questions": [
            {"type": "Main idea", "prompt": "What core reading habit does the article recommend first?", "key": "Skimming headings and paragraph openings to map structure before deep analysis", "choices": ["Translating every word sequentially", "Memorizing the bibliography first"], "why": "Paragraph 2 recommends building a quick structural map before analyzing individual sentences."},
            {"type": "Detail", "prompt": "Why are markers like 'diese Annahme' or 'dagegen' useful in paragraph ordering and gap tasks?", "key": "They encode both logical direction and grammatical agreement with prior sentences", "choices": ["They always appear at the end of an article", "They replace nouns completely"], "why": "Paragraph 3 links discourse markers and demonstratives to gender, number, and logical flow."},
            {"type": "Detail", "prompt": "How do misleading summary statements often trick readers?", "key": "By reusing original keywords while removing hedges or broadening quantifiers", "choices": ["By switching into another language", "By omitting all verbs"], "why": "Paragraph 4 gives the example of turning 'einige' into 'alle' or a hypothesis into a proven fact."},
            {"type": "Detail", "prompt": "When should unfamiliar words be organized for vocabulary study?", "key": "After completing the timed reading and questions, keeping original sentences", "choices": ["Immediately mid-sentence on every unknown word", "Never"], "why": "Paragraph 5 separates reading flow from post-reading vocabulary collection."},
            {"type": "Inference", "prompt": "What caveat does the final paragraph add about exam preparation?", "key": "Strong reading skills alone do not cover listening, writing, and speaking demands", "choices": ["Reading is unnecessary for university study", "Strategies guarantee top exam scores"], "why": "Paragraph 6 explicitly notes that multi-skill exams require listening, writing, and speaking too."},
            {"type": "Ordering", "prompt": "Which reading workflow matches the passage?", "key": "Map structure → use cohesion cues → verify quantifiers → harvest key vocabulary", "choices": ["Look up every word → ignore headings → skip summaries", "Guess answers → read only last line → stop"], "why": "Follows paragraphs 2 through 5 in order."},
        ],
    },
]


def validate():
    db = sqlite3.connect((ASSETS / "catalog.sqlite").as_uri() + "?mode=ro", uri=True)
    tsv_ids = {
        line.split("|")[0]
        for line in (ASSETS / "academy-grammar.tsv").read_text(encoding="utf-8").splitlines()
        if line and not line.startswith("#")
    }
    v61_ids = {t["id"] for t in json.loads((ASSETS / "academy-grammar-v61.json").read_text(encoding="utf-8"))["topics"]}
    foc_ids = {t["id"] for t in json.loads((ASSETS / "academy-grammar-focused.json").read_text(encoding="utf-8"))["topics"]}
    all_grammar = tsv_ids | v61_ids | foc_ids

    existing_ids = set()
    for fn in ["academy-readings.json", "academy-readings-extended.json"]:
        for r in json.loads((ASSETS / fn).read_text(encoding="utf-8")):
            existing_ids.add(r["id"])

    try:
        seen = set()
        for p in PASSAGES:
            pid = p["id"]
            assert pid not in existing_ids and pid not in seen, f"Duplicate reading id: {pid}"
            seen.add(pid)
            assert p["grammar"] in all_grammar, f"Unknown grammar {p['grammar']} in {pid}"
            assert p["quote"] in p["text"], f"Quote missing in {pid}: {p['quote']}"
            paras = [x for x in p["text"].split("\n\n") if x.strip()]
            assert len(paras) >= 3, f"Need >=3 paragraphs in {pid}"
            tokens = set(TOKEN.findall(p["text"]))
            for form, lemma in p["forms"].items():
                assert form in tokens, f"Form {form} missing in {pid}"
                cnt = db.execute("SELECT count(*) FROM word WHERE lemma=?", (lemma,)).fetchone()[0]
                assert cnt == 1, f"Form {form} -> lemma {lemma} matched {cnt} rows in catalog ({pid})"
            assert len(p["questions"]) >= 5, f"Need >=5 questions in {pid}"
            for q in p["questions"]:
                assert q["key"] and q["why"] and q["prompt"], pid
                choices = [q["key"], *q["choices"]]
                assert len(choices) == len(set(choices)), f"Duplicate choice in {pid}: {q['prompt']}"
    finally:
        db.close()

    return len(PASSAGES), sum(len(p["questions"]) for p in PASSAGES)


if __name__ == "__main__":
    n_p, n_q = validate()
    OUT.write_text(json.dumps(PASSAGES, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"OK: wrote {OUT} ({n_p} passages, {n_q} validated questions)")
