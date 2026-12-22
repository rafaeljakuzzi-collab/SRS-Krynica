package app.nexus.core

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.nexus.core.ai.JvmHttpTransport
import app.nexus.core.database.NexusDatabase
import app.nexus.core.documents.JvmDocumentFiles
import app.nexus.core.flashcards.FsrsScheduler
import app.nexus.core.flashcards.JvmCardImages
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.absolute
import kotlin.io.path.createDirectories
import kotlinx.coroutines.Dispatchers

class UnsupportedDatabaseVersionException(found: Long, supported: Long) :
    ProblemException(Problem.DATABASE_TOO_NEW, "found $found, supported $supported")

/** Opens the database at [file], creating it or migrating it to the current version when needed. */
fun openNexusCore(file: Path): NexusCore {
    val databaseFile = file.absolute()
    databaseFile.parent.createDirectories()
    val properties = Properties().apply { put("foreign_keys", "true") }
    val driver = JdbcSqliteDriver("jdbc:sqlite:$databaseFile", properties)
    try {
        prepareSchema(driver, databaseFile)
    } catch (failure: Exception) {
        driver.close()
        throw failure
    }
    return NexusCore(
        driver = driver,
        ioDispatcher = Dispatchers.IO,
        documentFiles = JvmDocumentFiles(databaseFile.parent),
        cardImages = JvmCardImages(databaseFile.parent),
        scheduler = FsrsScheduler(),
        dayOf = ::localDay,
        aiTransport = JvmHttpTransport(),
    )
}

private fun prepareSchema(driver: SqlDriver, file: Path) {
    val schema = NexusDatabase.Schema
    val version = driver.userVersion()
    when {
        version == schema.version -> return
        version > schema.version -> throw UnsupportedDatabaseVersionException(version, schema.version)
        version > 0 -> driver.backUpTo(file.resolveSibling("${file.fileName}.v$version-${System.currentTimeMillis()}.bak"))
    }
    // One transaction, so that a failed migration leaves the database as it was.
    object : TransacterImpl(driver) {}.transaction {
        if (version == 0L) schema.create(driver) else schema.migrate(driver, version, schema.version)
        driver.execute(null, "PRAGMA user_version = ${schema.version}", 0)
    }
}

private fun SqlDriver.userVersion(): Long = executeQuery(
    identifier = null,
    sql = "PRAGMA user_version",
    mapper = { cursor ->
        cursor.next()
        QueryResult.Value(checkNotNull(cursor.getLong(0)) { "SQLite returned no user_version" })
    },
    parameters = 0,
).value

private fun SqlDriver.backUpTo(file: Path) {
    execute(null, "VACUUM INTO ?", 1) { bindString(0, file.toString()) }
}
