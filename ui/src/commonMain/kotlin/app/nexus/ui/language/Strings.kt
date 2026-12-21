package app.nexus.ui.language

import androidx.compose.runtime.staticCompositionLocalOf
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.documents.ImportResult
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Rating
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
    fun plannedFor(phase: Int) = text("Planned for Phase $phase", "Planowane w fazie $phase")

    // Sections
    fun label(destination: Destination) = when (destination) {
        Destination.Dashboard -> text("Dashboard", "Pulpit")
        Destination.KnowledgeBase -> text("Knowledge base", "Baza wiedzy")
        Destination.Documents -> documents
        Destination.Review -> text("Review", "Powtórki")
        Destination.Assistant -> text("AI assistant", "Asystent AI")
        Destination.Learn -> text("Learn", "Nauka")
    }

    fun description(destination: Destination) = when (destination) {
        Destination.Dashboard -> text("Your learning at a glance.", "Twoja nauka w skrócie.")
        Destination.KnowledgeBase -> text("Your subjects, topics, notes and tags.", "Twoje przedmioty, tematy, notatki i tagi.")
        Destination.Documents -> text("Your imported files.", "Twoje zaimportowane pliki.")
        Destination.Review -> text("Flashcards scheduled with FSRS.", "Fiszki planowane przez FSRS.")
        Destination.Assistant -> text(
            "Summaries, flashcards and quizzes from your local Ollama models.",
            "Streszczenia, fiszki i quizy z Twoich lokalnych modeli Ollama.",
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
    val weakAreas = text("Weak areas and achievements", "Słabe punkty i osiągnięcia")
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
        "Its topics are deleted too. Their notes, documents and flashcards are kept under Unfiled.",
        "Jego tematy też zostaną usunięte. Ich notatki, dokumenty i fiszki zostaną zachowane jako „Bez tematu”.",
    )
    val tags = text("Tags", "Tagi")
    val addTopic = text("Add topic", "Dodaj temat")
    val addSubtopic = text("Add subtopic", "Dodaj podtemat")
    val renameTopic = text("Rename topic", "Zmień nazwę tematu")
    val deleteTopicConsequence = text(
        "Its subtopics are deleted too. All their notes, documents and flashcards are kept under Unfiled.",
        "Jego podtematy też zostaną usunięte. Wszystkie ich notatki, dokumenty i fiszki zostaną zachowane jako „Bez tematu”.",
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
    val importOnlyOnWindows = text(
        "Files can only be imported in the Windows app for now.",
        "Na razie pliki można importować tylko w aplikacji na Windows.",
    )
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

    fun pastReview(rating: Rating, ago: Duration, nextAfter: Duration?): String {
        val next = nextAfter?.let { text(", next after ", ", następny termin za ") + duration(it) }.orEmpty()
        return "${label(rating)}, ${duration(ago)} ${text("ago", "temu")}$next"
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
        is ProblemException -> describe(failure.problem, failure.detail)
        is NoSuchElementException -> text("This item no longer exists.", "Ten element już nie istnieje.")
        else -> failure.message ?: failure.toString()
    }

    private fun describe(problem: Problem, detail: String): String = when (problem) {
        Problem.NAME_MISSING -> text("The name must not be empty.", "Nazwa nie może być pusta.")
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
        Problem.DATABASE_TOO_NEW -> text(
            "The database was made by a newer version of NEXUS. Update the app.",
            "Bazę danych utworzyła nowsza wersja NEXUS. Zaktualizuj aplikację.",
        )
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
