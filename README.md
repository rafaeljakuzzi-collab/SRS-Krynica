# NEXUS

A personal, offline-first app for learning and knowledge management. It is planned to combine notes, documents, spaced repetition and local AI, on Windows and Android.

**Status:** Phase 7 (Android). NEXUS runs on Windows and on Android phones, each with its own data on the device. Under Learn, you can write lessons with questions, practise them, take exams, and see your progress and weak areas. On Windows, an assistant can answer questions from your documents, explain ideas, summarize a document write flashcards and quiz questions, and draft lessons, with a model that runs on your computer. You can create six kinds of flashcards and review them when FSRS says they are due. You can import PDF, DOCX, TXT and Markdown files, read their text, and search them by word. You can also organize notes in subjects and nested topics, tag them, and filter them. Notes save themselves as you type. The Dashboard shows counts from the local database. The interface is available in English and Polish. See [ROADMAP.md](ROADMAP.md).

## Run the Windows app

You need a JDK 17 or newer and an Android SDK. Set up the paths once, as described in [DEVELOPMENT.md](DEVELOPMENT.md). Then, in PowerShell from this folder:

```powershell
.\dev.cmd :desktopApp:run
```

## Install the Android app

You need Android 8 or newer. On the phone, turn on USB debugging in the developer options, connect the phone, and allow the computer. Then, in PowerShell from this folder:

```powershell
.\dev.cmd :androidApp:installDebug
```

The app has everything except the AI assistant, which needs a model on the computer. It works without internet. Importing PDF files needs Android 15 or newer.

The phone and the computer do not exchange data yet. That is Phase 8. Until then, **uninstalling the app deletes everything in it.** Installing a new version over the old one keeps the data.

## Language

NEXUS starts in Polish on a Polish system and in English on any other. To change the language, choose it next to the globe, below the sections in the sidebar or, on a phone, at the end of the Dashboard. NEXUS remembers the choice. Your own notes, documents and cards are not translated.

## AI assistant

The assistant is optional. Everything else works without it. It needs [LM Studio](https://lmstudio.ai) or [Ollama](https://ollama.com) with a model that writes, such as a Gemma model. An embedding model is not required, but with one the assistant also finds texts that use other words than your question.

1. Start the server: in LM Studio in the Developer section, or with `lms server start`. Ollama runs its server by itself.
2. In NEXUS, open AI assistant, then Settings. Enter the address, which LM Studio shows next to the server, and choose Connect.
3. Choose the models.

Your questions and texts are sent only to that address. NEXUS warns you when it is not on this computer. Summaries and cards are saved only after you have checked them.

If LM Studio answers slowly, turn off "Only Keep Last JIT Loaded Model" in its server settings. Otherwise it reloads a model each time NEXUS changes between searching and writing.

## Lessons and exams

A lesson has a text and questions. Each question tests memorization, understanding or practical application, and practice goes from easy to hard. NEXUS checks multiple-choice questions. You judge your own open answers by comparing them with the right one. An exam draws questions from the lessons of a topic and its subtopics, or from all lessons, and shows the right answers only at the end.

With the AI assistant connected, "Create from a document" drafts a lesson from a section of a document. You can change everything before you save it. Read the questions carefully: a small model sometimes writes a wrong choice that is also correct.

What the Progress tab says about a topic is an estimate from your latest answers. Points (XP) are given for work, whether or not the answers were right.

## Build and test

```powershell
.\dev.cmd check
```

```powershell
.\dev.cmd :desktopApp:assemble :androidApp:assembleDebug
```

## Where your data is

The database is `nexus.db`, in the folder named by the `NEXUS_DATA_DIR` environment variable. Without that variable it is in `%LOCALAPPDATA%\NEXUS`. On Android, it is in the private storage of the app, which other apps cannot read. Before a new version of NEXUS changes the structure of an existing database, it saves a copy next to it, named `nexus.db.v<version>-<time>.bak`.

Imported files are copied into the `documents` folder next to the database, and images on flashcards into `card-images`. The files you import from are never changed.

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md): modules and how they depend on each other
- [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md): tables and migrations
- [DECISIONS.md](DECISIONS.md): technical decisions and the reasons for them
- [DEVELOPMENT.md](DEVELOPMENT.md): setup, commands and troubleshooting
- [ROADMAP.md](ROADMAP.md): what is done and what comes next
