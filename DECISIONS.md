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

While a section was not built yet, it said which phase it belongs to. Since Phase 6 there is none left. The app never shows invented progress.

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

Times are stored in UTC, but the streak and the upcoming reviews are counted by the day on the user's clock. A streak is not broken until a whole day has passed without learning.

## 22. Texts are Kotlin code, not resource files

Both languages stand next to each other in one class, so the compiler does not accept a text without its translation, and the language can change while the app runs. Compose resources would follow the language of the system and need a workaround for a choice inside the app. Resource files would be better if translators who do not program had to edit them.

## 23. The language is a setting of the device

It is stored in the database, in a table for settings that will not be synchronized. Until the user chooses, the system decides. Errors that NEXUS did not expect keep their technical message, which is usually English, because hiding it would make problems harder to solve.

## 24. One HTTP interface for LM Studio and Ollama

The brief asks for Ollama. Both programs also offer the interface that OpenAI introduced, so one implementation works with either, and the user can choose where the model runs. `AiProvider` keeps this replaceable.

The requests use the HTTP client of Java. JSON is read and written with `kotlinx-serialization-json`, the official Kotlin library. It is the only new dependency, and it is used without its compiler plugin.

## 25. The address and the models are settings

NEXUS suggests the usual addresses but does not assume that a program runs there or that a certain model is installed. When a program offers exactly one model for writing or for search, NEXUS chooses it, and the user can change that. The user is warned when the address is not on this computer, because texts would leave it.

## 26. Search by meaning and by word

Vectors find texts that say the same in other words. Words find names and numbers, which vectors often miss. The two rankings are combined by the place of each text, because their scores cannot be compared. Words are compared without their last letters, which is a simple way to handle Polish endings. Without an embedding model, the search by word is enough to work.

All vectors are compared in memory. That is fast enough for a personal collection and needs no extension of SQLite.

## 27. NEXUS checks the references itself

In trials with Gemma 4 E4B, the answers were right, but only about two in three named the right text, however the texts were labelled. The model mixed up their numbers with those of lists inside the texts. NEXUS therefore compares the words of each statement with the texts, corrects the reference when another text fits better, and removes references to texts that do not exist. For cards, the model is not asked for the source at all.

This compares words, not meaning. When an answer is in another language than the document, there may be nothing to compare, and the choice of the model stays. The user can open each source to check it.

## 28. The model names the right answer, not its position

Asked for the number of the right choice in a quiz question, Gemma sometimes gave a wrong one. Asked for the right answer and three wrong ones, it did not. The review shuffles the choices anyway.

## 29. Quiz questions from the assistant are multiple-choice cards

They can be reviewed at once with FSRS. Questions that belong to a lesson are separate, and exams draw from those.

## 30. Text in documents is not an instruction

Every request tells the model to treat the texts as material. The model cannot do anything in NEXUS except write text, and nothing it writes is saved before the user has seen it. A document that tries to give orders can therefore spoil an answer at most.

## 31. An exercise is a question

The first schema has separate tables for questions and exercises. Both have a task, a right answer and a skill, and both appear in practice and exams, so one table and one editor are enough. A practical exercise is a question for the skill "practical application". The `exercise` table stays empty, because removing it would gain nothing.

## 32. Difficulty is the skill

The brief asks for progressive difficulty and for a distinction between memorization, understanding and application. These are one scale: practice and exams go from recalling to understanding to applying. A separate difficulty would be one more thing to fill in for each question.

## 33. The user judges open answers

As with flashcards, NEXUS shows the right answer next to the user's own, and the user says whether it was right, partly right or wrong. This works without AI. A small model would judge some answers wrongly, and those mistakes would end up in the progress.

## 34. Progress is an estimate with visible numbers

The estimate for a skill in a topic is the share of points for the latest answer to each question, and for memorization also to each card. The number of answers is always shown next to it. An area is only called weak after three answers, below 70%. The thresholds are a judgement, not a result of measurements.

A card counts as remembered only when at least a day has passed since its last review, because remembering it after minutes says little. When one answer took longer than five minutes, only five are counted.

## 35. Points for work, few achievements

Points are given for reviews, answers, lessons and exams, whether or not the answers were right, so that there is no reason to judge oneself too kindly. They are calculated from the history. There are seven achievements and no sounds, levels or reminders, because the brief asks to avoid excessive gamification.

## 36. The model gets a list for each skill

The model is asked for facts, reasons, an open question and a task in separate lists, so it does not have to decide which skill a question tests. A lesson covers one section of a document, about as much text as a small model can handle at once. The user chooses the section.

## 37. Android reads PDF files itself

PDFBox does not run on Android. Its port, PdfBox-Android, had its last release based on PDFBox 2.0.27 and brings an encryption library with it. Imported files are untrusted, so a reader that gets no updates is a risk. Android 15 and newer can read the text of a PDF with a part of the system that is updated with it. Older versions refuse a PDF and say why. That reader does not give the title and author, so the title is the file name.

## 38. A DOCTYPE is refused by NEXUS, not by a setting

The XML reader of Android does not know the setting that forbids a DOCTYPE. Both platforms therefore use the same check: the reader announces a DOCTYPE, and NEXUS stops there.

## 39. One interface for both platforms, chosen by width

A phone gets the same screens as a narrow window. Only the bar at the bottom is its own. The width decides and not the platform, so a tablet has the sidebar.

## 40. Tests on a phone in an app of their own

Android has its own SQLite, XML and PDF readers, so migrations and imports are also tested on a device. The tests delete data. They therefore run in a build variant with another application ID, which Android keeps apart from NEXUS. They are in `androidApp` and not in `core`, because the FSRS library uses Java records, which the test build of a library module cannot convert.
