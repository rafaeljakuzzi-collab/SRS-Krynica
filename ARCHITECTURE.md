# Architecture

```
desktopApp ──┐
             ├──> ui ──> core ──> SQLite
androidApp ──┘
```

| Module | Responsibility | Depends on |
|---|---|---|
| `core` | Business logic, database schema, queries and migrations. Has no UI code. | SQLDelight, coroutines |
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

## Navigation

`Destination` lists the sidebar sections, and `NexusApp` holds the selected one. The sidebar shows labels in windows at least 720 dp wide and only icons in narrower ones.

## Planned

These parts of the brief are not built yet:

- **AI:** an AI provider interface with an Ollama implementation, reached over a configurable HTTP address. The app must stay usable without it.
- **Sync:** exchange of records and events between devices. The database file itself is never synchronized. `sync_event` and the version columns exist, but nothing writes to `sync_event` yet.
