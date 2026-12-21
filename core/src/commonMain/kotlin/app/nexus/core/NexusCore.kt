package app.nexus.core

import app.cash.sqldelight.db.SqlDriver
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.SqlDashboardRepository
import app.nexus.core.database.NexusDatabase
import app.nexus.core.documents.DocumentFiles
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.documents.SqlDocumentRepository
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.SqlKnowledgeRepository
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineDispatcher

/** Owns the open database and the services built on it. Each platform has its own `openNexusCore`. */
class NexusCore internal constructor(
    private val driver: SqlDriver,
    ioDispatcher: CoroutineDispatcher,
    documentFiles: DocumentFiles?,
) : AutoCloseable {
    private val database = NexusDatabase(driver)

    val dashboard: DashboardRepository = SqlDashboardRepository(database, ioDispatcher)
    val knowledge: KnowledgeRepository = SqlKnowledgeRepository(database, ioDispatcher, Clock.System)
    val documents: DocumentRepository = SqlDocumentRepository(database, ioDispatcher, Clock.System, documentFiles)

    override fun close() = driver.close()
}
