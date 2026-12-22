package app.nexus.ui.language

import androidx.compose.runtime.staticCompositionLocalOf
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.documents.ImportResult
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Rating
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.LessonSource
import app.nexus.core.lessons.QuestionProblemException
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.core.progress.Achievement
import app.nexus.core.progress.Share
import app.nexus.core.progress.TopicName
import app.nexus.ui.assistant.Creation
import app.nexus.ui.navigation.Destination
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.DurationUnit
import kotlin.time.Instant

private const val DAYS_PER_MONTH = 30.44
private const val DAYS_PER_YEAR = 365.25

enum class Language(val code: String, val ownName: String) {
    English("en", "English"),
    Polish("pl", "Polski"),
}

val LocalStrings = staticCompositionLocalOf { Strings(Language.English) }

/** Every text of the interface. Both languages stand next to each other, so that neither can be forgotten. */
class Strings(private val language: Language) {
    // Shared by several screens
    val save = text("Save", "Zapisz")
    val cancel = text("Cancel", "Anuluj")
    val close = text("Close", "Zamknij")
    val delete = text("Delete", "Usuń")
    val rename = text("Rename", "Zmień nazwę")
    val dismiss = text("Dismiss", "Ukryj")
    val back = text("Back", "Wstecz")
    val name = text("Name", "Nazwa")
    val unfiled = text("Unfiled", "Bez tematu")
    val languageLabel = text("Language", "Język")
    fun actionsFor(item: String) = text("Actions for $item", "Działania: $item")
    fun deleteQuestion(item: String) = text("Delete “$item”?", "Usunąć „$item”?")
    fun ago(duration: Duration) = text("${duration(duration)} ago", "${duration(duration)} temu")

    // Sections
    fun label(destination: Destination) = when (destination) {
        Destination.Dashboard -> text("Dashboard", "Pulpit")
        Destination.KnowledgeBase -> text("Knowledge base", "Baza wiedzy")
        Destination.Documents -> documents
        Destination.Review -> text("Review", "Powtórki")
        Destination.Assistant -> text("AI assistant", "Asystent AI")
        Destination.Learn -> text("Learn", "Nauka")
    }

    /** For the bar at the bottom of a phone, where long names do not fit. */
    fun shortLabel(destination: Destination) = when (destination) {
        Destination.KnowledgeBase -> text("Knowledge", "Wiedza")
        Destination.Assistant -> text("Assistant", "Asystent")
        else -> label(destination)
    }

    fun description(destination: Destination) = when (destination) {
        Destination.Dashboard -> text("Your learning at a glance.", "Twoja nauka w skrócie.")
        Destination.KnowledgeBase -> text("Your subjects, topics, notes and tags.", "Twoje przedmioty, tematy, notatki i tagi.")
        Destination.Documents -> text("Your imported files.", "Twoje zaimportowane pliki.")
        Destination.Review -> text("Flashcards scheduled with FSRS.", "Fiszki planowane przez FSRS.")
        Destination.Assistant -> text(
            "Answers, summaries and flashcards from a model on your computer.",
            "Odpowiedzi, streszczenia i fiszki z modelu na Twoim komputerze.",
        )
        Destination.Learn -> text("Interactive lessons, exercises and exams.", "Interaktywne lekcje, ćwiczenia i egzaminy.")
    }

    // Dashboard
    val loading = text("Loading…", "Wczytywanie…")
    val reviewsDue = text("Reviews due", "Do powtórki")
    val noFlashcards = text("You have no flashcards yet.", "Nie masz jeszcze fiszek.")
    val cardsReady = text("Cards ready to review now.", "Fiszki gotowe do powtórki.")
    val reviewNow = text("Review now", "Powtarzaj teraz")
    val reviewsToday = text("Reviews today", "Powtórki dzisiaj")
    val daysInARow = text("Days in a row", "Dni z rzędu")
    val subjects = text("Subjects", "Przedmioty")
    val notes = text("Notes", "Notatki")
    val documents = text("Documents", "Dokumenty")
    val flashcards = text("Flashcards", "Fiszki")
    val weakAreas = text("Weak areas", "Słabe punkty")
    val goToLessons = text("Go to lessons", "Przejdź do lekcji")
    val upcomingReviews = text("Upcoming reviews", "Nadchodzące powtórki")
    val tryAgain = text("Try again", "Spróbuj ponownie")
    fun upcomingDay(daysFromNow: Int) = if (daysFromNow == 0) text("Today", "Dziś") else "+$daysFromNow d"
    fun dashboardFailed(cause: Throwable) =
        text("The dashboard could not be loaded: ", "Nie udało się wczytać pulpitu: ") + describe(cause)

    // Knowledge base
    val openOrCreateNote = text("Open a note or create a new one.", "Otwórz notatkę lub utwórz nową.")
    val untitled = text("Untitled", "Bez tytułu")
    val deleteNote = text("Delete note", "Usuń notatkę")
    val deleteNoteConsequence = text("The note is removed from all lists.", "Notatka zniknie ze wszystkich list.")
    val title = text("Title", "Tytuł")
    val writeNote = text("Write your note…", "Napisz notatkę…")
    val addTag = text("Add tag", "Dodaj tag")
    val newNote = text("New note", "Nowa notatka")
    val noNotes = text("No notes here yet.", "Nie ma tu jeszcze notatek.")
    val allNotes = text("All notes", "Wszystkie notatki")
    val createSubject = text("Create subject", "Utwórz przedmiot")
    val newSubject = text("New subject", "Nowy przedmiot")
    val renameSubject = text("Rename subject", "Zmień nazwę przedmiotu")
    val deleteSubjectConsequence = text(
        "Its topics are deleted too. Their notes, documents, flashcards and lessons are kept under Unfiled.",
        "Jego tematy też zostaną usunięte. Ich notatki, dokumenty, fiszki i lekcje zostaną zachowane jako „Bez tematu”.",
    )
    val tags = text("Tags", "Tagi")
    val addTopic = text("Add topic", "Dodaj temat")
    val addSubtopic = text("Add subtopic", "Dodaj podtemat")
    val renameTopic = text("Rename topic", "Zmień nazwę tematu")
    val deleteTopicConsequence = text(
        "Its subtopics are deleted too. All their notes, documents, flashcards and lessons are kept under Unfiled.",
        "Jego podtematy też zostaną usunięte. Wszystkie ich notatki, dokumenty, fiszki i lekcje zostaną zachowane jako „Bez tematu”.",
    )
    val renameTag = text("Rename tag", "Zmień nazwę tagu")
    val deleteTagConsequence = text(
        "The tag is removed from every note. The notes are kept.",
        "Tag zniknie ze wszystkich notatek. Notatki zostaną zachowane.",
    )
    fun removeTag(tag: String) = text("Remove tag $tag", "Usuń tag $tag")
    fun newTopicIn(parent: String) = text("New topic in $parent", "Nowy temat w: $parent")

    // Documents
    val chooseDocument = text("Choose a document to read it.", "Wybierz dokument, aby go przeczytać.")
    val importFiles = text("Import files", "Importuj pliki")
    val importing = text("Importing…", "Importowanie…")
    val searchDocuments = text("Search in documents", "Szukaj w dokumentach")
    val noDocuments = text("No documents yet.", "Nie ma jeszcze dokumentów.")
    val nothingFound = text("Nothing found.", "Nic nie znaleziono.")
    val openOriginal = text("Open original", "Otwórz oryginał")
    val documentWithoutText = text(
        "This document has no text that NEXUS can show. Open the original to read it.",
        "Ten dokument nie ma tekstu, który NEXUS może pokazać. Otwórz oryginał, aby go przeczytać.",
    )
    val renameDocument = text("Rename document", "Zmień nazwę dokumentu")
    val deleteDocumentConsequence = text(
        "The copy that NEXUS keeps is deleted. The file you imported is not touched.",
        "Kopia przechowywana przez NEXUS zostanie usunięta. Zaimportowany plik pozostanie bez zmian.",
    )
    val chooseDocumentsTitle = text("Import documents", "Importuj dokumenty")
    fun page(number: Long) = text("Page $number", "Strona $number")
    fun titleWithPage(title: String, page: Long) = text("$title, page $page", "$title, strona $page")
    fun pageCount(count: Long) = "$count " + text(plural(count, "page", "pages"), polishPlural(count, "strona", "strony", "stron"))

    fun fileSize(bytes: Long): String {
        val kilobytes = bytes / 1024.0
        return if (kilobytes < 1024) "${kilobytes.roundToLong().coerceAtLeast(1)} KB" else "${oneDecimal(kilobytes / 1024)} MB"
    }

    /** One line for the number of imported files, and one for each file with something to tell. */
    fun importReport(results: List<Pair<String, ImportResult>>): List<String> {
        val count = results.count { it.second is ImportResult.Imported }.toLong()
        val total = text(
            "Imported $count ${plural(count, "document", "documents")}.",
            "Zaimportowano $count ${polishPlural(count, "dokument", "dokumenty", "dokumentów")}.",
        )
        return listOf(total) + results.mapNotNull { (file, result) -> importProblem(file, result) }
    }

    private fun importProblem(file: String, result: ImportResult): String? = when (result) {
        is ImportResult.Imported -> if (result.hasText) null else text(
            "$file has no text to search. If it is a scan, it needs OCR, which NEXUS cannot do yet.",
            "$file nie ma tekstu do przeszukania. Jeśli to skan, wymaga OCR, którego NEXUS jeszcze nie obsługuje.",
        )
        is ImportResult.AlreadyImported ->
            text("$file was already imported as “${result.title}”.", "$file jest już zaimportowany jako „${result.title}”.")
        is ImportResult.Failed -> text("$file was not imported. ", "Nie zaimportowano $file. ") + describe(result.cause)
    }

    // Studying
    val study = text("Study", "Ucz się")
    val nothingToReview = text("Nothing to review now.", "Teraz nie ma nic do powtórki.")
    val noCardsToStudy = text("No cards to study yet.", "Nie ma jeszcze fiszek do nauki.")
    val createOrResumeCard = text(
        "Create one under Cards, or resume a suspended one.",
        "Utwórz fiszkę w zakładce Fiszki albo wznów zawieszoną.",
    )
    val stillLearning = text("Still learning", "Nadal w nauce")
    val showAnswer = text("Show answer", "Pokaż odpowiedź")
    val correct = text("Correct", "Dobrze")
    val wrong = text("Wrong", "Źle")
    val yourAnswer = text("Your answer", "Twoja odpowiedź")
    val trueChoice = text("True", "Prawda")
    val falseChoice = text("False", "Fałsz")
    fun reviewedInSitting(count: Int) = text("Reviews in this sitting: $count", "Powtórki w tej sesji: $count")
    fun nextCardIn(wait: Duration) =
        text("The next card is due in ${duration(wait)}.", "Następna fiszka za ${duration(wait)}.")
    fun cardsDue(count: Long) = text("Cards due: $count", "Fiszki do powtórki: $count")
    fun youWrote(answer: String) = text("You wrote: $answer", "Twoja odpowiedź: $answer")

    fun label(rating: Rating) = when (rating) {
        Rating.AGAIN -> text("Again", "Powtórz")
        Rating.HARD -> text("Hard", "Trudne")
        Rating.GOOD -> text("Good", "Dobre")
        Rating.EASY -> text("Easy", "Łatwe")
    }

    // Assistant
    val ask = text("Ask", "Zapytaj")
    val create = text("Create", "Utwórz")
    val settings = text("Settings", "Ustawienia")
    val stop = text("Stop", "Zatrzymaj")
    val modelWorking = text("The model is working…", "Model pracuje…")
    val askHint = text(
        "Ask about your documents. The answer shows which pages it comes from.",
        "Zapytaj o swoje dokumenty. Odpowiedź pokaże, z których stron pochodzi.",
    )
    val yourQuestion = text("Your question", "Twoje pytanie")
    val useMyDocuments = text("Answer from my documents", "Odpowiadaj na podstawie moich dokumentów")
    val newConversation = text("New conversation", "Nowa rozmowa")
    val aiCanBeWrong = text(
        "AI can be wrong. Check important facts in the source.",
        "AI może się mylić. Ważne fakty sprawdź w źródle.",
    )
    val noSource = text("No source in your documents.", "Brak źródła w Twoich dokumentach.")
    fun preparingDocuments(done: Int, total: Int) = text(
        "Preparing documents for search: $done of $total parts",
        "Przygotowywanie dokumentów do wyszukiwania: $done z $total części",
    )
    fun sourceName(title: String, page: Long?) = if (page == null) title else titleWithPage(title, page)
    fun source(title: String, page: Long?) = text("Source: ", "Źródło: ") + sourceName(title, page)

    val importFirst = text("Import a document first, under Documents.", "Najpierw zaimportuj dokument w sekcji Dokumenty.")
    val fromDocument = text("From the document", "Z dokumentu")
    val chooseADocument = text("Choose a document", "Wybierz dokument")
    val howMany = text("How many", "Ile")
    val summary = text("Summary", "Streszczenie")
    val keyConcepts = text("Key concepts:", "Najważniejsze pojęcia:")
    val checkBeforeSaving = text(
        "Check and correct this before you save it. AI can be wrong.",
        "Sprawdź i popraw przed zapisaniem. AI może się mylić.",
    )
    val saveAsNote = text("Save as a note", "Zapisz jako notatkę")
    val keepCard = text("Keep this card", "Zachowaj tę fiszkę")
    val discard = text("Discard", "Odrzuć")
    val saved = text("Saved.", "Zapisano.")
    fun readingPart(number: Int, total: Int) = text("Working on part $number of $total", "Praca nad częścią $number z $total")
    fun saveCards(count: Int) = text("Save cards: $count", "Zapisz fiszki: $count")
    fun label(creation: Creation) = when (creation) {
        Creation.SUMMARY -> summary
        Creation.FLASHCARDS -> flashcards
        Creation.QUIZ -> text("Quiz questions", "Pytania quizowe")
    }

    val aiSettingsHint = text(
        "NEXUS uses models that run in LM Studio or Ollama. Start the server of that program and connect. " +
            "LM Studio shows its address in the Developer section.",
        "NEXUS korzysta z modeli działających w LM Studio lub Ollama. Uruchom serwer tego programu i połącz się. " +
            "LM Studio pokazuje adres w sekcji Developer.",
    )
    val address = text("Address", "Adres")
    val connect = text("Connect", "Połącz")
    val connected = text("Connected.", "Połączono.")
    val noModels = text("Connected, but no model is installed there.", "Połączono, ale nie ma tam żadnego modelu.")
    val leavesThisComputer = text(
        "This address is not on this computer. Your questions and texts from your documents will be sent there.",
        "Ten adres nie jest na tym komputerze. Będą tam wysyłane Twoje pytania i teksty z dokumentów.",
    )
    val writingModel = text("Model that writes", "Model, który pisze")
    val searchModel = text("Model that searches documents by meaning", "Model, który przeszukuje dokumenty według znaczenia")
    val searchByWordOnly = text("None, search by word", "Brak, szukaj według słów")
    val searchModelHint = text(
        "This must be an embedding model. Its name usually contains “embed”.",
        "To musi być model osadzeń (embedding). Jego nazwa zwykle zawiera „embed”.",
    )
    val chooseAModel = text("Choose a model", "Wybierz model")

    // Cards
    val cards = text("Cards", "Fiszki")
    val allTopics = text("All topics", "Wszystkie tematy")
    val newCard = text("New card", "Nowa fiszka")
    val noCards = text("No cards here yet.", "Nie ma tu jeszcze fiszek.")
    val edit = text("Edit", "Edytuj")
    val resume = text("Resume", "Wznów")
    val suspend = text("Suspend", "Zawieś")
    val suspended = text("Suspended", "Zawieszona")
    val setDueDate = text("Set due date", "Ustaw termin")
    val reviewHistory = text("Review history", "Historia powtórek")
    val deleteCardConsequence = text(
        "The card is not shown any more. Your past reviews still count.",
        "Fiszka nie będzie już pokazywana. Dotychczasowe powtórki nadal się liczą.",
    )
    val imageOnlyTitle = text("(Image)", "(Obraz)")
    val whenDue = text("When should this card come back?", "Kiedy ta fiszka ma wrócić?")
    val daysFromNow = text("Days from now", "Za ile dni")
    val dueDateHint = text(
        "0 makes it due now. The learning progress stays the same.",
        "0 oznacza teraz. Postęp nauki się nie zmieni.",
    )
    val set = text("Set", "Ustaw")
    val noReviews = text("This card has not been reviewed yet.", "Ta fiszka nie była jeszcze powtarzana.")
    fun due(dueAt: Instant, now: Instant) = when {
        dueAt <= now -> text("Due now", "Do powtórki teraz")
        else -> text("Due in ", "Powtórka za ") + duration(dueAt - now)
    }

    fun pastReview(rating: Rating, sinceReview: Duration, nextAfter: Duration?): String {
        val next = nextAfter?.let { text(", next after ", ", następny termin za ") + duration(it) }.orEmpty()
        return "${label(rating)}, ${ago(sinceReview)}$next"
    }

    fun label(type: CardType) = when (type) {
        CardType.BASIC -> text("Basic", "Podstawowa")
        CardType.MULTIPLE_CHOICE -> text("Multiple choice", "Wybór odpowiedzi")
        CardType.TRUE_FALSE -> text("True or false", "Prawda czy fałsz")
        CardType.FILL_IN -> text("Fill in the blanks", "Uzupełnij luki")
        CardType.SHORT_ANSWER -> text("Short answer", "Krótka odpowiedź")
        CardType.IMAGE -> text("Image", "Obraz")
    }

    // Card editor
    val question = text("Question", "Pytanie")
    val questionOptional = text("Question (optional)", "Pytanie (opcjonalne)")
    val answer = text("Answer", "Odpowiedź")
    val explanationOptional = text("Explanation (optional)", "Wyjaśnienie (opcjonalne)")
    val gapHint = text(
        "Put each answer in double braces: Rome was founded in {{753 BC}}.",
        "Wpisz każdą odpowiedź w podwójnych klamrach: Rzym założono w {{753 p.n.e.}}",
    )
    val alsoReversed = text("Also create a card in the other direction", "Utwórz też fiszkę w drugą stronę")
    val saveAndAddAnother = text("Save and add another", "Zapisz i dodaj kolejną")
    val chooseImage = text("Choose image", "Wybierz obraz")
    val changeImage = text("Change image", "Zmień obraz")
    val chooseImageTitle = text("Choose an image", "Wybierz obraz")
    val cardImage = text("Card image", "Obraz na fiszce")
    val imageNotShown = text("The image could not be shown.", "Nie udało się pokazać obrazu.")
    val tickCorrect = text("Tick every correct choice.", "Zaznacz wszystkie poprawne odpowiedzi.")
    val addChoice = text("Add choice", "Dodaj odpowiedź")
    fun choice(number: Int) = text("Choice $number", "Odpowiedź $number")
    fun choiceIsCorrect(number: Int) = text("Choice $number is correct", "Odpowiedź $number jest poprawna")

    // Lessons
    val lessons = text("Lessons", "Lekcje")
    val newLesson = text("New lesson", "Nowa lekcja")
    val lessonFromDocument = text("Create from a document", "Utwórz z dokumentu")
    val noLessons = text("No lessons here yet.", "Nie ma tu jeszcze lekcji.")
    val deleteLessonConsequence = text(
        "The lesson and its questions are not shown any more. Your past answers still count.",
        "Lekcja i jej pytania nie będą już pokazywane. Dotychczasowe odpowiedzi nadal się liczą.",
    )
    val notFinished = text("Not finished yet", "Jeszcze nieukończona")
    val markFinished = text("Mark as finished", "Oznacz jako ukończoną")
    val practise = text("Practise", "Ćwicz")
    val aboutWhichPart = text("About", "O czym")
    val lessonDraftHint = text(
        "The model writes a text and questions. You can change everything before you save the lesson.",
        "Model napisze tekst i pytania. Przed zapisaniem lekcji możesz wszystko zmienić.",
    )
    val writingText = text("Writing the text…", "Pisanie tekstu…")
    val writingQuestions = text("Writing the questions…", "Pisanie pytań…")
    fun finishedAgo(duration: Duration) = text("Finished ", "Ukończona ") + ago(duration)
    fun questionCount(count: Long) =
        "$count " + text(plural(count, "question", "questions"), polishPlural(count, "pytanie", "pytania", "pytań"))
    fun source(source: LessonSource) = text("Source: ", "Źródło: ") + source.documentTitle +
        pages(source.firstPage, source.lastPage)?.let { ", $it" }.orEmpty()

    /** Names a section by its pages, or by its number when the document has none. */
    fun section(number: Int, total: Int, firstPage: Long?, lastPage: Long?) =
        pages(firstPage, lastPage)?.replaceFirstChar { it.uppercase() } ?: text("Part $number of $total", "Część $number z $total")

    private fun pages(first: Long?, last: Long?): String? = when {
        first == null -> null
        last == null || last == first -> text("page $first", "strona $first")
        else -> text("pages $first–$last", "strony $first–$last")
    }

    val lessonText = text("Lesson text", "Tekst lekcji")
    val addQuestion = text("Add question", "Dodaj pytanie")
    val removeQuestion = text("Remove", "Usuń")
    val whatItTests = text("What it tests", "Co sprawdza")
    val discardLesson = text("Throw away your changes to this lesson?", "Odrzucić zmiany w tej lekcji?")
    fun questionNumber(number: Int) = text("Question $number", "Pytanie $number")
    fun label(type: QuestionType) = when (type) {
        QuestionType.CHOICE -> text("Multiple choice", "Wybór odpowiedzi")
        QuestionType.OPEN -> text("Open question", "Pytanie otwarte")
    }

    fun label(skill: Skill) = when (skill) {
        Skill.MEMORIZATION -> text("Memorization", "Zapamiętywanie")
        Skill.UNDERSTANDING -> text("Understanding", "Rozumienie")
        Skill.APPLICATION -> text("Practical application", "Zastosowanie w praktyce")
    }

    val lessonPractice = text("Practice", "Ćwiczenie")
    val check = text("Check", "Sprawdź")
    val next = text("Next", "Dalej")
    val severalCorrect = text("More than one choice is correct.", "Więcej niż jedna odpowiedź jest poprawna.")
    val judgeYourAnswer = text("Compare your answer with this one. It was:", "Porównaj swoją odpowiedź z tą. Była:")
    val lessonFinished = text("Lesson finished", "Lekcja ukończona")
    val backToLesson = text("Back to the lesson", "Wróć do lekcji")
    val practiseAgain = text("Practise again", "Ćwicz ponownie")
    fun questionOf(number: Int, total: Int) = text("Question $number of $total", "Pytanie $number z $total")
    fun points(points: Double, total: Int) = text("${upToOneDecimal(points)} of $total points", "${upToOneDecimal(points)} z $total pkt")
    fun label(result: AnswerResult) = when (result) {
        AnswerResult.RIGHT -> text("Right", "Dobra")
        AnswerResult.PARTLY -> text("Partly", "Częściowo dobra")
        AnswerResult.WRONG -> text("Wrong", "Zła")
    }

    // Exams
    val exams = text("Exams", "Egzaminy")
    val examHint = text(
        "An exam takes questions from your lessons, from easy to hard. You see the right answers at the end.",
        "Egzamin składa się z pytań z Twoich lekcji, od łatwych do trudnych. Poprawne odpowiedzi zobaczysz na końcu.",
    )
    val noQuestions = text(
        "There are no questions here yet. Add some to your lessons first.",
        "Nie ma tu jeszcze pytań. Najpierw dodaj je do lekcji.",
    )
    val startExam = text("Start exam", "Rozpocznij egzamin")
    val earlierExams = text("Earlier exams", "Wcześniejsze egzaminy")
    val handIn = text("Hand in", "Oddaj")
    val abandonExam = text("Give up", "Przerwij")
    val abandonQuestion = text("Discard this exam? Your answers are not saved.", "Odrzucić ten egzamin? Odpowiedzi nie zostaną zapisane.")
    val judgeOpenAnswers = text("Judge your open answers to see the result.", "Oceń swoje otwarte odpowiedzi, aby zobaczyć wynik.")
    val saveResult = text("Save result", "Zapisz wynik")
    fun questionsAvailable(count: Int) = text("Questions to draw from: $count", "Pytania do losowania: $count")

    // Progress
    val progress = text("Progress", "Postępy")
    val points = text("Points (XP)", "Punkty (XP)")
    val activeDays = text("Active days", "Aktywne dni")
    val timeSpent = text("Time spent answering", "Czas odpowiadania")
    val reviewsDone = text("Card reviews", "Powtórki fiszek")
    val questionsAnswered = text("Questions answered", "Odpowiedzi na pytania")
    val cardsRemembered = text("Cards remembered", "Zapamiętane fiszki")
    val answersRight = text("Accuracy of answers", "Poprawność odpowiedzi")
    val last30Days = text(
        "Active days, remembered cards and accuracy cover the last 30 days. " +
            "Cards count when at least a day has passed since their last review.",
        "Aktywne dni, zapamiętane fiszki i poprawność odpowiedzi dotyczą ostatnich 30 dni. " +
            "Fiszki liczą się, gdy od poprzedniej powtórki minął co najmniej dzień.",
    )
    val noWeakAreas = text(
        "None found so far. An area is judged after at least 3 answers.",
        "Na razie żadnych. Obszar jest oceniany po co najmniej 3 odpowiedziach.",
    )
    val byTopic = text("By topic", "Według tematów")
    val estimateHint = text(
        "This is an estimate from your answers, not a measurement of what you know.",
        "To szacunek na podstawie Twoich odpowiedzi, a nie pomiar wiedzy.",
    )
    val achievements = text("Achievements", "Osiągnięcia")
    val notYet = text("Not yet", "Jeszcze nie")
    fun progressFailed(cause: Throwable) =
        text("Your progress could not be loaded: ", "Nie udało się wczytać postępów: ") + describe(cause)
    fun topicName(topic: TopicName?) = topic?.let { "${it.subject} / ${it.name}" } ?: unfiled
    fun skillPoints(skill: Skill, share: Share) = "${label(skill)}: ${points(share.points, share.total)}"
    fun percent(share: Share?) = share?.let { "${(it.fraction * 100).roundToInt()}%" } ?: "–"
    fun timeSpent(time: Duration) = if (time < 1.hours) "${time.inWholeMinutes} min" else "${time.inWholeHours} h ${time.inWholeMinutes % 60} min"
    fun label(achievement: Achievement) = when (achievement) {
        Achievement.FIRST_REVIEW -> text("First card reviewed", "Pierwsza powtórzona fiszka")
        Achievement.FIRST_LESSON -> text("First lesson finished", "Pierwsza ukończona lekcja")
        Achievement.FIRST_EXAM -> text("First exam taken", "Pierwszy egzamin")
        Achievement.SEVEN_DAYS -> text("7 days in a row", "7 dni z rzędu")
        Achievement.THIRTY_DAYS -> text("30 days in a row", "30 dni z rzędu")
        Achievement.HUNDRED_REVIEWS -> text("100 card reviews", "100 powtórek fiszek")
        Achievement.THOUSAND_REVIEWS -> text("1000 card reviews", "1000 powtórek fiszek")
    }

    // Windows of the operating system
    val closeAnyway = text("Close anyway", "Zamknij mimo to")
    fun closeUnsaved(cause: Throwable?) = text(
        "The open note could not be saved: ${cause?.let(::describe).orEmpty()}\nClose NEXUS and lose the latest changes?",
        "Nie udało się zapisać otwartej notatki: ${cause?.let(::describe).orEmpty()}\nZamknąć NEXUS i utracić ostatnie zmiany?",
    )
    fun databaseNotOpened(path: String, cause: Throwable) =
        text("NEXUS could not open its database at $path.", "NEXUS nie może otworzyć swojej bazy danych: $path.") +
            "\n" + describe(cause)

    /** Errors that NEXUS did not expect keep the technical message, which is usually English. */
    fun describe(failure: Throwable): String = when (failure) {
        is QuestionProblemException -> "${questionNumber(failure.number)}: " + describe(failure.problem, failure.detail)
        is ProblemException -> describe(failure.problem, failure.detail)
        is NoSuchElementException -> text("This item no longer exists.", "Ten element już nie istnieje.")
        else -> failure.message ?: failure.toString()
    }

    private fun describe(problem: Problem, detail: String): String = when (problem) {
        Problem.NAME_MISSING -> text("The name must not be empty.", "Nazwa nie może być pusta.")
        Problem.TITLE_MISSING -> text("Write a title.", "Wpisz tytuł.")
        Problem.TAG_NAME_TAKEN -> text("A tag named “$detail” already exists.", "Tag „$detail” już istnieje.")
        Problem.QUESTION_MISSING -> text("Write the question.", "Wpisz pytanie.")
        Problem.ANSWER_MISSING -> text("Write the answer.", "Wpisz odpowiedź.")
        Problem.IMAGE_MISSING -> text("Choose an image.", "Wybierz obraz.")
        Problem.TRUE_OR_FALSE_MISSING -> text("Choose true or false.", "Wybierz prawdę lub fałsz.")
        Problem.GAP_MISSING -> text("Mark at least one gap, like {{this}}.", "Zaznacz co najmniej jedną lukę, {{tak}}.")
        Problem.TOO_FEW_CHOICES -> text("Add at least two choices.", "Dodaj co najmniej dwie odpowiedzi.")
        Problem.CHOICE_EMPTY -> text("Fill in every choice.", "Uzupełnij każdą odpowiedź.")
        Problem.NO_CORRECT_CHOICE -> text("Mark the correct choice.", "Zaznacz poprawną odpowiedź.")
        Problem.DOCUMENT_FORMAT -> text(
            "Only PDF, DOCX, TXT and Markdown files can be imported.",
            "Można importować tylko pliki PDF, DOCX, TXT i Markdown.",
        )
        Problem.IMAGE_FORMAT -> text(
            "Only PNG, JPG, WEBP, GIF and BMP images can be used.",
            "Można używać tylko obrazów PNG, JPG, WEBP, GIF i BMP.",
        )
        Problem.FILE_TOO_LARGE -> text("The file is larger than $detail MB.", "Plik jest większy niż $detail MB.")
        Problem.FILE_NOT_FOUND -> text("The file no longer exists.", "Plik już nie istnieje.")
        Problem.FILE_UNREADABLE -> text("The file could not be read: $detail", "Nie udało się odczytać pliku: $detail")
        Problem.NOT_A_DOCX -> text("The file is not a DOCX document.", "Plik nie jest dokumentem DOCX.")
        Problem.DOCX_DAMAGED -> text("The DOCX file is damaged.", "Plik DOCX jest uszkodzony.")
        Problem.DOCUMENT_TOO_LARGE -> text("The document is too large.", "Dokument jest za duży.")
        Problem.PDF_PASSWORD -> text("The PDF is protected with a password.", "Plik PDF jest chroniony hasłem.")
        Problem.PDF_DAMAGED -> text("The PDF is damaged or not a PDF.", "Plik PDF jest uszkodzony lub nie jest plikiem PDF.")
        Problem.PDF_COPY_FORBIDDEN ->
            text("The PDF does not allow its text to be copied.", "Ten PDF nie pozwala na kopiowanie tekstu.")
        Problem.PDF_NOT_ON_THIS_ANDROID -> text(
            "Reading PDF files needs Android 15 or newer. Import this file on Windows instead.",
            "Odczyt plików PDF wymaga Androida 15 lub nowszego. Zaimportuj ten plik w systemie Windows.",
        )
        Problem.NO_APP_FOR_FILE -> text(
            "No app on this device can open this file.",
            "Żadna aplikacja na tym urządzeniu nie otwiera tego pliku.",
        )
        Problem.DATABASE_TOO_NEW -> text(
            "The database was made by a newer version of NEXUS. Update the app.",
            "Bazę danych utworzyła nowsza wersja NEXUS. Zaktualizuj aplikację.",
        )
        Problem.DOCUMENT_WITHOUT_TEXT ->
            text("This document has no text to work with.", "Ten dokument nie ma tekstu, z którym można pracować.")
        Problem.AI_ADDRESS_INVALID -> text(
            "This is not a valid address. It should look like http://localhost:1234.",
            "To nie jest poprawny adres. Powinien wyglądać tak: http://localhost:1234.",
        )
        Problem.AI_NOT_RUNNING -> text(
            "The AI program does not answer. Check that its server is running and that the address in the settings is right.",
            "Program AI nie odpowiada. Sprawdź, czy jego serwer działa i czy adres w ustawieniach jest poprawny.",
        )
        Problem.AI_MODEL_NOT_CHOSEN ->
            text("Choose a model in the assistant's settings first.", "Najpierw wybierz model w ustawieniach asystenta.")
        Problem.AI_MODEL_MISSING -> text(
            "The model “$detail” is not available. Install or load it, or choose another one in the settings.",
            "Model „$detail” jest niedostępny. Zainstaluj go lub załaduj albo wybierz inny w ustawieniach.",
        )
        Problem.AI_ANSWER_UNUSABLE -> text(
            "The model gave an answer that NEXUS cannot use. Try again or choose another model.",
            "Model dał odpowiedź, której NEXUS nie może użyć. Spróbuj ponownie albo wybierz inny model.",
        )
        Problem.AI_TIMEOUT -> text("The model took too long to answer.", "Model zbyt długo nie odpowiadał.")
        Problem.AI_OUT_OF_MEMORY -> text(
            "There is not enough memory for this model. Close other programs or choose a smaller model.",
            "Za mało pamięci dla tego modelu. Zamknij inne programy albo wybierz mniejszy model.",
        )
        Problem.AI_FAILED -> text("The AI program reported an error: $detail", "Program AI zgłosił błąd: $detail")
    }

    fun duration(duration: Duration): String {
        val inDays = duration.toDouble(DurationUnit.DAYS)
        return when {
            duration < 1.hours -> "${duration.toDouble(DurationUnit.MINUTES).roundToInt().coerceAtLeast(1)} min"
            inDays < 0.98 -> "${duration.toDouble(DurationUnit.HOURS).roundToInt()} h"
            inDays < 45 -> inDays.roundToLong().let { "$it " + text(plural(it, "day", "days"), plural(it, "dzień", "dni")) }
            inDays < DAYS_PER_YEAR -> (inDays / DAYS_PER_MONTH).roundToLong().let {
                "$it " + text(plural(it, "month", "months"), polishPlural(it, "miesiąc", "miesiące", "miesięcy"))
            }
            else -> oneDecimal(inDays / DAYS_PER_YEAR) + text(" years", " roku")
        }
    }

    private fun oneDecimal(value: Double): String {
        val tenths = (value * 10).roundToLong()
        return "${tenths / 10}${text(".", ",")}${tenths % 10}"
    }

    private fun upToOneDecimal(value: Double): String = oneDecimal(value).removeSuffix(text(".0", ",0"))

    private fun text(english: String, polish: String): String = when (language) {
        Language.English -> english
        Language.Polish -> polish
    }
}

private fun plural(count: Long, one: String, many: String) = if (count == 1L) one else many

/** Such as 1 strona, 2 strony, 5 stron, 12 stron, 22 strony. */
private fun polishPlural(count: Long, one: String, few: String, many: String) = when {
    count == 1L -> one
    count % 10 in 2..4 && count % 100 !in 12..14 -> few
    else -> many
}
