# NEXUS

A personal, offline-first app for learning and knowledge management. It is planned to combine notes, documents, spaced repetition and local AI, on Windows and Android.

**Status:** Phase 4 (flashcards and reviews). You can create six kinds of flashcards and review them when FSRS says they are due. You can import PDF, DOCX, TXT and Markdown files, read their text, and search them by word. You can also organize notes in subjects and nested topics, tag them, and filter them. Notes save themselves as you type. The Dashboard shows counts from the local database. The interface is available in English and Polish. AI assistant and Learn are placeholders. See [ROADMAP.md](ROADMAP.md).

## Run the Windows app

You need a JDK 17 or newer and an Android SDK. Set up the paths once, as described in [DEVELOPMENT.md](DEVELOPMENT.md). Then, in PowerShell from this folder:

```powershell
.\dev.cmd :desktopApp:run
```

## Language

NEXUS starts in Polish on a Polish system and in English on any other. To change the language, choose it below the sections in the sidebar, next to the globe. NEXUS remembers the choice. Your own notes, documents and cards are not translated.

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
