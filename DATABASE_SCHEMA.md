# Database schema

The schema is defined only by the migrations in `core/src/commonMain/sqldelight/app/nexus/core/database`:

| File | Upgrades | Adds |
|---|---|---|
| `1.sqm` | 1 to 2 | Knowledge base and documents |
| `2.sqm` | 2 to 3 | Learning material and review history |
| `3.sqm` | 3 to 4 | Achievements and the sync change log |
| `4.sqm` | 4 to 5 | Full-text search in documents |
| `5.sqm` | 5 to 6 | Flashcard scheduling state, topics, images and answer choices |
| `6.sqm` | 6 to 7 | Settings of the device |
| `7.sqm` | 7 to 8 | Vectors for searching documents by meaning |

The current version is 8. Version 1 is an empty database.

## Conventions

- `id` is a UUID created by the app, stored as text.
- Times are UTC epoch milliseconds.
- `version` starts at 1 and increases with every change, for conflict detection.
- `deleted_at` marks a row as deleted. The row stays, so that sync can pass the deletion on.
- Foreign keys are enforced on both platforms.

The app writes to `subject`, `topic`, `note`, `tag`, `note_tag`, `document`, `document_chunk`, `document_chunk_embedding`, `flashcard`, `flashcard_choice`, `review` and `setting`. The other tables are still empty.

When a topic is deleted, `topic_id` of its notes, documents and flashcards is set to null. When concepts and lessons get their screens, deleting a topic must handle them too.

## Document search

`document_search` is an FTS4 table with a copy of each part's text. A trigger fills it when a row is added to `document_chunk`. There is no trigger for changes, because the text of a part is never edited. If that changes, the index must be updated too.

Deleting a document deletes the stored file, but its text stays in the database and is left out of search results.

`document_chunk_embedding` holds one vector for each part and embedding model, as 32-bit floats in little-endian order, scaled to length 1. The vectors are calculated from the text when the assistant first needs them. They can be calculated again at any time, so they are not synchronized, and deleting a document removes them.

## Flashcards

- `card_type` is `BASIC`, `MULTIPLE_CHOICE`, `TRUE_FALSE`, `FILL_IN`, `SHORT_ANSWER` or `IMAGE`. `CardContent` explains what `front` and `back` mean for each.
- `state`, `step`, `stability`, `difficulty` and `last_reviewed_at` are what FSRS needs to schedule the next review. `state` has no CHECK, because SQLDelight does not accept one in `ALTER TABLE ... ADD COLUMN`.
- `source_chunk_id` is the part of a document that a generated card comes from. The review shows it below the answer, unless the document was deleted.
- A new card is due when it is created. `due_at` is never null for a card that the app made.
- `image_path` is relative to the folder of the database. Deleting a card deletes its image.
- Editing the choices of a card marks the old rows in `flashcard_choice` as deleted and adds new ones.

## Tables

| Table | Purpose | Refers to |
|---|---|---|
| `subject` | Top-level area of knowledge | |
| `topic` | Part of a subject; topics can be nested | `subject`, `topic` |
| `concept` | A single idea | `topic` (optional) |
| `concept_link` | Named relation between two concepts, also across subjects | `concept` twice |
| `note` | Text written by the user | `topic` (optional) |
| `tag` | Label; joined through `note_tag`, `concept_tag`, `document_tag`, `flashcard_tag` | |
| `document` | Imported file and its metadata | `topic` (optional) |
| `document_chunk` | Part of a document's text, with its page number when known | `document` |
| `document_chunk_embedding` | Vector of a part for one embedding model | `document_chunk` |
| `flashcard` | Card with its FSRS state and due date | `topic`, `concept`, `document_chunk` (all optional) |
| `flashcard_choice` | One choice of a multiple-choice card | `flashcard` |
| `review` | One answer to a card | `flashcard`, `learning_session` (optional) |
| `learning_session` | A period of learning | |
| `lesson` | Interactive lesson | `topic` (optional) |
| `question` | Quiz or exam question | `lesson`, `concept`, `document_chunk` (all optional) |
| `exercise` | Practical task, marked as memorization, understanding or application | `lesson`, `concept` (both optional) |
| `achievement` | Achievement the user earned | |
| `sync_event` | Change waiting to be synchronized | any table, by type and id |
| `setting` | Choice of the user for this device, such as the language, by name | |

`review` and `sync_event` are logs. Rows are meant to be added and not edited, so they have no `updated_at`, `version` or `deleted_at`.

`setting` belongs to one device and is not meant to be synchronized, so it has no `id`, `version` or `deleted_at`.

## Changing the schema

1. Add the next numbered file, such as `8.sqm`. Never edit a migration that a real database has already used.
2. Run `.\dev.cmd :core:jvmTest`. The tests upgrade a database from every older version, compare the result with a new database, and check that existing data is still there.
3. Update this document.
