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
