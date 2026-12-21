package app.nexus.core.settings

import app.nexus.core.database.NexusDatabase
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal class SqlSettingsRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
) : SettingsRepository {
    private val queries = database.settingsQueries

    override suspend fun get(name: String): String? = withContext(ioDispatcher) {
        queries.settingValue(name).executeAsOneOrNull()
    }

    override suspend fun set(name: String, value: String) = withContext(ioDispatcher) {
        database.transaction {
            val now = clock.now().toEpochMilliseconds()
            if (queries.updateSetting(value, now, name).value == 0L) queries.insertSetting(name, value, now)
        }
    }
}
