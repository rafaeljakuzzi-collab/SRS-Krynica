# NEXUS

A personal, offline-first app for learning and knowledge management. It is planned to combine notes, documents, spaced repetition and local AI, on Windows and Android.

**Status:** Phase 5 (local AI). On Windows, an assistant can answer questions from your documents, explain ideas, summarize a document and write flashcards and quiz questions, with a model that runs on your computer. You can create six kinds of flashcards and review them when FSRS says they are due. You can import PDF, DOCX, TXT and Markdown files, read their text, and search them by word. You can also organize notes in subjects and nested topics, tag them, and filter them. Notes save themselves as you type. The Dashboard shows counts from the local database. The interface is available in English and Polish. Learn is a placeholder. See [ROADMAP.md](ROADMAP.md).

## Run the Windows app

You need a JDK 17 or newer and an Android SDK. Set up the paths once, as described in [DEVELOPMENT.md](DEVELOPMENT.md). Then, in PowerShell from this folder:

```powershell
.\dev.cmd :desktopApp:run
```

## Language

NEXUS starts in Polish on a Polish system and in English on any other. To change the language, choose it below the sections in the sidebar, next to the globe. NEXUS remembers the choice. Your own notes, documents and cards are not translated.

## AI assistant

The assistant is optional. Everything else works without it. It needs [LM Studio](https://lmstudio.ai) or [Ollama](https://ollama.com) with a model that writes, such as a Gemma model. An embedding model is not required, but with one the assistant also finds texts that use other words than your question.

1. Start the server: in LM Studio in the Developer section, or with `lms server start`. Ollama runs its server by itself.
2. In NEXUS, open AI assistant, then Settings. Enter the address, which LM Studio shows next to the server, and choose Connect.
3. Choose the models.

Your questions and texts are sent only to that address. NEXUS warns you when it is not on this computer. Summaries and cards are saved only after you have checked them.

If LM Studio answers slowly, turn off "Only Keep Last JIT Loaded Model" in its server settings. Otherwise it reloads a model each time NEXUS changes between searching and writing.

## Build and test

```powershell
.\dev.cmd check
```

```powershell
.\dev.cmd :desktopApp:assemble :androidApp:assembleDebug
```

## Where your data is

The database is `nexus.db`, in the folder named by the `NEXUS_DATA_DIR` environment variable. Without that variable it is in `%LOCALAPPDATA%\NEXUS`. Before a new version of the Windows app changes the structure of an existing database, it saves a copy next to it, named `nexus.db.v<version>-<time>.bak`.

Imported files are copied into the `documents` folder next to the database, and images on flashcards into `card-images`. The files you import from are never changed.

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md): modules and how they depend on each other
- [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md): tables and migrations
- [DECISIONS.md](DECISIONS.md): technical decisions and the reasons for them
- [DEVELOPMENT.md](DEVELOPMENT.md): setup, commands and troubleshooting
- [ROADMAP.md](ROADMAP.md): what is done and what comes next
