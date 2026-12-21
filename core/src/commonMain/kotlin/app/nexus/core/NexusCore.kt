package app.nexus.core

import app.cash.sqldelight.db.SqlDriver
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.SqlDashboardRepository
import app.nexus.core.database.NexusDatabase
import kotlinx.coroutines.CoroutineDispatcher

/** Owns the open database and the services built on it. Each platform has its own `openNexusCore`. */
class NexusCore internal constructor(
    private val driver: SqlDriver,
    ioDispatcher: CoroutineDispatcher,
) : AutoCloseable {
    private val database = NexusDatabase(driver)

    val dashboard: DashboardRepository = SqlDashboardRepository(database, ioDispatcher)

    override fun close() = driver.close()
}
