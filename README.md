# NEXUS

A personal, offline-first app for learning and knowledge management. It is planned to combine notes, documents, spaced repetition and local AI, on Windows and Android.

**Status:** Phase 1 (foundation). The app opens a window with a sidebar and a Dashboard that reads real counts from a local SQLite database. The other sections are placeholders. See [ROADMAP.md](ROADMAP.md).

## Run the Windows app

You need a JDK 17 or newer and an Android SDK. Set up the paths once, as described in [DEVELOPMENT.md](DEVELOPMENT.md). Then, in PowerShell from this folder:

```powershell
.\dev.cmd :desktopApp:run
```

## Build and test

```powershell
.\dev.cmd check
```

```powershell
.\dev.cmd :desktopApp:assemble :androidApp:assembleDebug
```

## Where your data is

The database is `nexus.db`, in the folder named by the `NEXUS_DATA_DIR` environment variable. Without that variable it is in `%LOCALAPPDATA%\NEXUS`. Before a new version of the Windows app changes the structure of an existing database, it saves a copy next to it, named `nexus.db.v<version>-<time>.bak`.

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md): modules and how they depend on each other
- [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md): tables and migrations
- [DECISIONS.md](DECISIONS.md): technical decisions and the reasons for them
- [DEVELOPMENT.md](DEVELOPMENT.md): setup, commands and troubleshooting
- [ROADMAP.md](ROADMAP.md): what is done and what comes next
