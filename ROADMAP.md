# Roadmap

## Phase 1: Foundation

- [x] Git repository
- [x] Kotlin Multiplatform and Compose Multiplatform
- [x] Windows desktop app
- [x] Android target
- [x] SQLDelight, SQLite and migrations
- [x] Sidebar navigation
- [x] Basic Dashboard

## Phase 2: Knowledge base

- [x] Subjects and nested topics: create, rename and delete
- [x] Notes: create, edit with autosave, move and delete
- [x] Tags: add, remove, rename and delete
- [x] Filter notes by subject, topic or tag
- [ ] Concepts and links between them (in the brief's module list, but not in its Phase 2 list)
- [ ] Restore deleted items (the rows are kept, but there is no screen for it)

## Phase 3: Document import

- [x] PDF, DOCX, TXT and Markdown import on Windows
- [x] Text extraction, metadata and page references
- [x] Text viewer and full-text search
- [ ] Show PDF pages as they look on paper (the original opens in another program for now)
- [ ] OCR for scanned documents (a future extension in the brief)
- [x] Import on Android (Phase 7)

## Phase 4: SRS engine

- [x] Flashcards: create, edit, suspend, file under a topic and delete
- [x] Basic (also in both directions), multiple choice, true/false, fill in the blanks, short answer and image cards
- [x] FSRS scheduling, and setting a due date by hand
- [x] Review screen and history
- [x] Daily progress, streak and upcoming reviews on the Dashboard
- [x] Cards made from a document show their source (Phase 5)
- [ ] Create a card by hand from a part of a document
- [ ] Limit of new cards per day, and FSRS parameters fitted to your own reviews
- [x] Images on Android (Phase 7)

## Interface languages

- [x] English and Polish, with a switch that is remembered

## Phase 5: Local AI

- [x] Connection to LM Studio or Ollama, with a choice of models
- [x] Questions answered from documents (RAG), with references that can be opened
- [x] Explanations without documents
- [x] Document summaries with key concepts, saved as notes
- [x] Flashcard and quiz question generation, editable before saving
- [ ] Generation with a real model in Ollama (only the connection and the errors were tested; the features were tested with LM Studio)
- [ ] AI over notes
- [ ] AI on Android

## Phase 6: Interactive learning

- [x] Lessons with multiple-choice and open questions, for memorization, understanding and practical application
- [x] Practice from easy to hard, and exams with a history of results
- [x] Lessons drafted from a document by the local AI, editable before saving
- [x] Learning progress by topic and skill, weak areas, points and achievements
- [ ] Open answers judged by the AI (the user judges them for now)
- [ ] Recently imported documents on the Dashboard (in the brief's list for the Dashboard)

## Phase 7: Android

- [x] Phone layout with a bar at the bottom, the back button and the keyboard
- [x] Offline database, notes, reviews, lessons and exams
- [x] Images on cards, and import of DOCX, TXT, Markdown and PDF (PDF from Android 15)
- [x] Database backup before migrations
- [x] Tests that run on a phone
- [ ] Keep an unfinished exam, lesson or card when Android closes the app in the background
- [ ] Reminders of due reviews
- [ ] A signed release build

## Phase 8: Synchronization

- [ ] Device identity and change tracking
- [ ] Sync protocol and conflict resolution
- [ ] Backup and restore
