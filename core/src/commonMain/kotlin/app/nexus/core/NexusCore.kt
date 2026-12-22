package app.nexus.core

import app.cash.sqldelight.db.SqlDriver
import app.nexus.core.ai.AiServices
import app.nexus.core.ai.HttpTransport
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.SqlDashboardRepository
import app.nexus.core.database.NexusDatabase
import app.nexus.core.documents.DocumentFiles
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.documents.SqlDocumentRepository
import app.nexus.core.flashcards.CardImages
import app.nexus.core.flashcards.FlashcardRepository
import app.nexus.core.flashcards.ReviewScheduler
import app.nexus.core.flashcards.SqlFlashcardRepository
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.SqlKnowledgeRepository
import app.nexus.core.lessons.LessonRepository
import app.nexus.core.lessons.SqlLessonRepository
import app.nexus.core.progress.ProgressRepository
import app.nexus.core.progress.SqlProgressRepository
import app.nexus.core.settings.SettingsRepository
import app.nexus.core.settings.SqlSettingsRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher

/** Owns the open database and the services built on it. Each platform has its own `openNexusCore`. */
class NexusCore internal constructor(
    private val driver: SqlDriver,
    ioDispatcher: CoroutineDispatcher,
    documentFiles: DocumentFiles?,
    cardImages: CardImages?,
    scheduler: ReviewScheduler,
    dayOf: (Instant) -> Long,
    aiTransport: HttpTransport?,
) : AutoCloseable {
    private val database = NexusDatabase(driver)

    val dashboard: DashboardRepository = SqlDashboardRepository(database, ioDispatcher, dayOf)
    val knowledge: KnowledgeRepository = SqlKnowledgeRepository(database, ioDispatcher, Clock.System)
    val documents: DocumentRepository = SqlDocumentRepository(database, ioDispatcher, Clock.System, documentFiles)
    val flashcards: FlashcardRepository =
        SqlFlashcardRepository(database, ioDispatcher, Clock.System, scheduler, cardImages)
    val lessons: LessonRepository = SqlLessonRepository(database, ioDispatcher, Clock.System)
    val progress: ProgressRepository = SqlProgressRepository(database, ioDispatcher, dayOf)
    val settings: SettingsRepository = SqlSettingsRepository(database, ioDispatcher, Clock.System)

    /** Null on devices where AI is not available yet. */
    val ai: AiServices? =
        aiTransport?.let { AiServices(database, ioDispatcher, Clock.System, settings, documents, it) }

    override fun close() = driver.close()
}
