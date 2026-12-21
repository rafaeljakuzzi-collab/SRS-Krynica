# Decisions

## 1. Latest stable versions, checked together

Kotlin 2.5.0, Compose Multiplatform 1.13.0, Android Gradle plugin 9.5.3, SQLDelight 2.4.1 and Gradle 9.9.4 were the newest stable releases on 21 December 2026. No official statement was found that SQLDelight supports this Android Gradle plugin, so the combination was tested: both apps build and all tests pass. Versions are pinned in `gradle/libs.versions.toml`.

## 2. Four modules

`core` and `ui` are separate so that the compiler stops business logic from using Compose. The two app modules hold only platform start-up code. Splitting by feature was rejected for now, because each feature would be a nearly empty module.

## 3. Migrations define the schema

SQLDelight can keep a full schema file next to the migrations, or build the schema from the migrations alone. The second option is used, because the two can then never disagree.

SQLDelight's own migration check needs a saved database file for each version, so it is not used. Tests upgrade from every older version instead, and also check that the data survives.

## 4. Backup and transaction around desktop migrations

A migration runs in one transaction, so a failure leaves the database unchanged. A copy is also saved first, in case a migration succeeds but does the wrong thing. A database from a newer app version is refused, not modified.

## 5. Wiring by hand

`NexusCore` creates the repositories in its constructor. A dependency injection library would add a dependency and save nothing at this size.

## 6. Navigation without a library

The sidebar needs only a selected section, held in one state value. A navigation library can be added when screens need a back stack or parameters.

## 7. Soft deletion and a change log from the start

`version`, `deleted_at` and `sync_event` are in the first schema, because adding them after data exists is harder. Nothing uses them for sync before Phase 8.

## 8. Unbuilt features are labelled

Sections and Dashboard cards that do not work yet say which phase they belong to. The app never shows invented progress.

## 9. Notes survive the deletion of their topic

Deleting a subject or topic also deletes the topics below it, but moves their notes to Unfiled. Deleting the notes as well would make it too easy to lose writing by accident.

## 10. Autosave instead of a Save button

A Save button needs a warning at every place where the user can leave a note. Autosave needs only a flush when a note or the app closes. It waits for a short pause in typing, so that `version` does not increase with every key.

## 11. Filtering and sorting in Kotlin

SQLite compares only English letters without regard to case, so the tags "Źródła" and "źródła" would count as different. The app therefore reads the titles and previews of all notes and filters them in memory. This should be fast enough for a personal collection, but it has not been measured with thousands of notes. Names are not sorted by Polish alphabet rules yet. Searching note text should use an SQLite full-text index instead.

## 12. PDFBox, but not Tika

The brief suggests both. PDFBox reads PDF files. Tika would add Apache POI and many other libraries only for DOCX, whose text can be read with the XML and ZIP support in Java. That reader takes about 100 lines. Tika can be added if many more formats are needed.

## 13. FTS4 for search

FTS5 is newer, but Android does not guarantee that its SQLite includes it. FTS4 works on both platforms, and its `unicode61` tokenizer ignores the case of Polish letters. It finds beginnings of words, not other grammatical forms.

## 14. A text viewer first

The viewer shows the extracted text, because search results, page references and later the AI all work with that text. "Open original" shows the real layout in the program that Windows uses for the file.

## 15. Imported files are untrusted

DOCX files may not contain a DOCTYPE, so they cannot make the app read other files. The size of the unpacked XML and of every imported file is limited. Search words are quoted, so that they cannot act as search operators.

## 16. The official Java FSRS library

`io.github.open-spaced-repetition:fsrs` is published by the project that develops FSRS, has an MIT licence, implements FSRS-6 and runs on Windows and Android. FSRS-Kotlin has no licence, and the other multiplatform versions belong to single authors. The tests repeat the reference intervals from the library's own tests and check two results against the published formulas.

The library brings Jackson for its JSON export. NEXUS does not use that export, but the library's classes do not load without Jackson, so it cannot be left out.

## 17. FSRS settings

NEXUS uses the default parameters, a target of remembering 90% of the cards, and learning steps of 1 and 10 minutes. The library can move dates at random to spread reviews out. This is turned off, so that a card comes back exactly when the rating button says.

## 18. What is shown in a review

Cards that are due come first, the longest waiting one at the front. When none is left, cards still being learned are shown up to 20 minutes early, so that the user does not have to wait. A card is due at an exact time, not at the start of a day. There is no limit of new cards per day yet.

## 19. The user rates every answer

NEXUS shows whether a choice was right and puts a typed answer next to the expected one, but it does not choose the rating. Only the user knows whether an answer was easy or a guess, and FSRS needs that difference.

## 20. A reversed card is a card of its own

The two directions of a card are remembered differently, so each has its own schedule. Editing one does not change the other.

## 21. Days on the Dashboard follow the local time zone

Times are stored in UTC, but the streak and the upcoming reviews are counted by the day on the user's clock. A streak is not broken until a whole day has passed without a review.

## 22. Texts are Kotlin code, not resource files

Both languages stand next to each other in one class, so the compiler does not accept a text without its translation, and the language can change while the app runs. Compose resources would follow the language of the system and need a workaround for a choice inside the app. Resource files would be better if translators who do not program had to edit them.

## 23. The language is a setting of the device

It is stored in the database, in a table for settings that will not be synchronized. Until the user chooses, the system decides. Errors that NEXUS did not expect keep their technical message, which is usually English, because hiding it would make problems harder to solve.
