# Architecture

```
desktopApp ──┐
             ├──> ui ──> core ──> SQLite
androidApp ──┘
```

| Module | Responsibility | Depends on |
|---|---|---|
| `core` | Business logic, database schema, queries and migrations. Has no UI code. | SQLDelight, coroutines, the FSRS library, PDFBox (Windows only) |
| `ui` | Theme, sidebar and screens, shared by both platforms. | `core`, Compose Multiplatform |
| `desktopApp` | Windows entry point: chooses the data folder, opens the database, shows the window. | `ui` |
| `androidApp` | Android entry point: opens the database, shows the activity. | `ui` |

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

`DocumentRepository` in `core` imports, stores and searches documents. `DocumentFiles` is the part that differs between platforms: it reads a file, extracts its text and keeps a copy. Only Windows has an implementation, `JvmDocumentFiles`. Android passes null, and its screen says that importing is not available.

An import reads the whole file first, so a file that cannot be read leaves nothing behind. The copy and the database rows are then stored together: if the database fails, the copy is removed.

The text is stored in parts of at most 2,000 characters, and a part never spans two PDF pages. Later phases can refer to a part as the source of a flashcard or question.

`DocumentsStore` in `ui` holds the state of the screen. `PlatformFiles` gives it the system's file picker and a way to open the original. `ActionQueue` runs the actions of a screen one after another and is shared with `KnowledgeStore`.

## Flashcards and reviews

`FlashcardRepository` in `core` stores cards, picks the next card to study and records answers. An answer changes the card and adds a row to the review history in one transaction. `CardContent` holds the rules for each card type, such as that a multiple-choice card needs a correct choice.

`ReviewScheduler` is the only thing the repository knows about scheduling. `FsrsScheduler` implements it with the Java library of the FSRS project. The library needs Java classes that Windows and Android both have, so this code is in the `jvmShared` source set of `core`, which both platforms use.

`CardImages` keeps copies of the images on cards. As with documents, only Windows has an implementation.

In `ui`, `StudyStore` holds the state of the Study tab and `CardsStore` that of the Cards tab. `StudyStore` hides the answer before it saves a rating, so that pressing a key twice cannot rate a card twice.

## Languages

`Strings` in `ui` holds every text of the interface, with English and Polish side by side. Screens read it from `LocalStrings`, so a new language shows at once. `LanguageStore` holds the chosen language and keeps it through `SettingsRepository`.

`core` contains no texts for the user. When something goes wrong that the user can understand, it throws a `ProblemException` with a `Problem`, and `Strings.describe` words it. Stores keep the exception, not a text, so a message on the screen also changes with the language.

## Navigation

`Destination` lists the sidebar sections, and `NexusApp` holds the selected one. The sidebar shows labels in windows at least 720 dp wide and only icons in narrower ones. The Knowledge base and Documents show their panes side by side when there is room, and one at a time otherwise.

## Planned

These parts of the brief are not built yet:

- **AI:** an AI provider interface with an Ollama implementation, reached over a configurable HTTP address. The app must stay usable without it.
- **Sync:** exchange of records and events between devices. The database file itself is never synchronized. `sync_event` and the version columns exist, but nothing writes to `sync_event` yet.
