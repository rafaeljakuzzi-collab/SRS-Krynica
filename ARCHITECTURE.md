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

## Knowledge base

`KnowledgeRepository` in `core` holds the rules: names must not be blank, tags are unique regardless of case, and deleting a topic keeps its notes. Each change runs in one transaction.

`KnowledgeStore` in `ui` holds the state of the screen. The entry points create it, so it outlives the screen and, on Android, a rotation. It saves an edited note after a pause of 0.4 seconds, and always before another note replaces it. The entry points call `flush` when the app closes or goes to the background. If a save fails, the text stays open and a message explains why.

## Navigation

`Destination` lists the sidebar sections, and `NexusApp` holds the selected one. The sidebar shows labels in windows at least 720 dp wide and only icons in narrower ones. The Knowledge base shows three panes when there is room, and one at a time otherwise.

## Planned

These parts of the brief are not built yet:

- **AI:** an AI provider interface with an Ollama implementation, reached over a configurable HTTP address. The app must stay usable without it.
- **Sync:** exchange of records and events between devices. The database file itself is never synchronized. `sync_event` and the version columns exist, but nothing writes to `sync_event` yet.
