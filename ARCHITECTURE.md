# Architecture

```
desktopApp ──┐
             ├──> ui ──> core ──> SQLite
androidApp ──┘
```

| Module | Responsibility | Depends on |
|---|---|---|
| `core` | Business logic, database schema, queries and migrations. Has no UI code. | SQLDelight, coroutines, kotlinx.serialization (JSON), the FSRS library, PDFBox (Windows only) |
| `ui` | Theme, sidebar and screens, shared by both platforms. | `core`, Compose Multiplatform |
| `desktopApp` | Windows entry point: chooses the data folder, opens the database, shows the window. | `ui` |
| `androidApp` | Android entry point: opens the database, shows the activity, lets the user choose files. | `ui` |

Dependencies point one way. `core` cannot see Compose, so business logic cannot depend on the UI.

## How a screen gets its data

1. The platform entry point calls `openNexusCore`, which opens or migrates the database and returns a `NexusCore`.
2. `NexusCore` creates the repositories. This is the only place where they are wired together.
3. The entry point passes a repository interface, such as `DashboardRepository`, to `NexusApp`.
4. The screen calls the repository. Queries run on a background dispatcher.

SQLDelight is not exposed outside `core`. Screens see plain Kotlin types.

## Knowledge base

`KnowledgeRepository` in `core` holds the rules: names must not be blank, tags are unique regardless of case, and deleting a topic keeps its notes. Each change runs in one transaction.

`KnowledgeStore` in `ui` holds the state of the screen. The entry points create it, so it outlives the screen and, on Android, a rotation. It saves an edited note after a pause of 0.4 seconds, and always before another note replaces it. The entry points call `flush` when the app closes or goes to the background. If a save fails, the text stays open and a message explains why.

## Documents

`DocumentRepository` in `core` imports, stores and searches documents. `DocumentFiles` is the part that differs between platforms: it reads a file, extracts its text and keeps a copy. `LocalDocumentFiles` does this with the file functions of Java, so it is in `jvmShared` and serves both platforms. Only PDF files are read differently: with PDFBox on Windows and with the system's own reader on Android.

An import reads the whole file first, so a file that cannot be read leaves nothing behind. The copy and the database rows are then stored together: if the database fails, the copy is removed.

The text is stored in parts of at most 2,000 characters, and a part never spans two PDF pages. Later phases can refer to a part as the source of a flashcard or question.

`DocumentsStore` in `ui` holds the state of the screen. `PlatformFiles` gives it the system's file picker and a way to open the original. Choosing calls back with paths, because an Android app may be replaced on the screen while the user is choosing. `AndroidFiles` copies each chosen file to the cache first, since Android gives no path to it. `ActionQueue` runs the actions of a screen one after another and is shared with `KnowledgeStore`.

## Flashcards and reviews

`FlashcardRepository` in `core` stores cards, picks the next card to study and records answers. An answer changes the card and adds a row to the review history in one transaction. `CardContent` holds the rules for each card type, such as that a multiple-choice card needs a correct choice.

`ReviewScheduler` is the only thing the repository knows about scheduling. `FsrsScheduler` implements it with the Java library of the FSRS project. The library needs Java classes that Windows and Android both have, so this code is in the `jvmShared` source set of `core`, which both platforms use.

`CardImages` keeps copies of the images on cards. `LocalCardImages` serves both platforms.

In `ui`, `StudyStore` holds the state of the Study tab and `CardsStore` that of the Cards tab. `StudyStore` hides the answer before it saves a rating, so that pressing a key twice cannot rate a card twice.

## Lessons, exams and progress

`LessonRepository` in `core` stores lessons with their questions, the answers to them, and exams. `QuestionContent` holds the rules for a finished question, and `Attempt` grades a multiple-choice answer. `pickEvenly` draws the questions of an exam so that every skill is tested.

`ProgressRepository` calculates points, days, accuracy, the estimate for each topic and the weak areas from the stored reviews and answers. Only achievements are stored, because the time they were earned cannot always be calculated later.

In `ui`, `LearnStore` combines `LessonsStore`, which holds the open lesson, its editor, the practice and the drafting with AI, and `ExamStore`. Practice stores each answer when the user goes on. An exam is stored as a whole when the user saves the result.

## AI

```
AssistantStore ──> services ──> AiManager ──> AiProvider ──> LM Studio or Ollama
```

`NexusCore.ai` holds the AI services. It is null on Android, and nothing else in the app depends on it.

- `AiProvider` is a program that runs models. `OpenAiProvider` speaks the HTTP interface that both LM Studio and Ollama offer. It turns their errors into `Problem`s.
- `AiManager` knows the chosen address and models, and sends every request there. No model name is in the code. It asks once more when an answer is not the JSON that was requested.
- `AssistantService` answers questions, from documents or in general.
- `RetrievalService` finds the parts of documents for a question. It combines the search by meaning of `EmbeddingService` with a search by word.
- `DocumentAnalysisService` summarizes a document. A long one is read in batches, and then the summaries are summarized.
- `CardGenerationService` writes flashcards and quiz questions, and leaves out those that are not valid.
- `LessonGenerationService` drafts a lesson about one section of a document: first the text, then the questions, with a list for each skill.
- `Evidence` compares statements with the texts they should come from. References in answers and the sources of cards depend on it, not on the model alone.

`HttpTransport` is the part that differs between platforms. Only Windows has an implementation, `JvmHttpTransport`. Cancelling a request closes the connection, which stops the model.

`AssistantStore` in `ui` holds the state of the screen. The model does one thing at a time. Generated notes and cards stay in this store until the user saves them. A drafted lesson stays in the lesson editor of `LessonsStore`.

## Languages

`Strings` in `ui` holds every text of the interface, with English and Polish side by side. Screens read it from `LocalStrings`, so a new language shows at once. `LanguageStore` holds the chosen language and keeps it through `SettingsRepository`.

`core` contains no texts for the user. When something goes wrong that the user can understand, it throws a `ProblemException` with a `Problem`, and `Strings.describe` words it. Stores keep the exception, not a text, so a message on the screen also changes with the language.

## Navigation

`Destination` lists the sidebar sections, and `NexusApp` holds the selected one. The sidebar shows labels in windows at least 720 dp wide and only icons in narrower ones. Below 460 dp, as on a phone held upright, a bar at the bottom replaces it, which hides while the keyboard is open. The AI assistant is left out where it is not available. The Knowledge base and Documents show their panes side by side when there is room, and one at a time otherwise.

The back button of Android does what the arrow on the screen does. `BackButton` registers both, so a screen cannot forget one. Where there is no arrow, back leads to the Dashboard.

## Android

`NexusApplication` opens the database in the background and holds the `Session`, which is the database and the state of each screen. It outlives the activity, so rotating the phone loses nothing. When the database cannot be opened, `StartFailure` says why.

## Planned

This part of the brief is not built yet:

- **Sync:** exchange of records and events between devices. The database file itself is never synchronized. `sync_event` and the version columns exist, but nothing writes to `sync_event` yet.
