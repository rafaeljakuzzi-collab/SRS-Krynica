package app.nexus.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.nexus.core.database.NexusDatabase
import app.nexus.core.documents.LocalDocumentFiles
import app.nexus.core.documents.parsePdf
import app.nexus.core.flashcards.FsrsScheduler
import app.nexus.core.flashcards.LocalCardImages
import java.io.File
import kotlinx.coroutines.Dispatchers

/** Phones give an app much less memory than Windows does. */
private const val MAX_DOCUMENT_BYTES = 50L * 1024 * 1024

/**
 * Opens the app's private database, creating it or migrating it to the current version when needed. This reads and
 * writes files, so it must not run on the main thread.
 */
fun openNexusCore(context: Context, databaseName: String = "nexus.db"): NexusCore {
    val app = context.applicationContext
    backUpBeforeMigration(app.getDatabasePath(databaseName))
    val driver = AndroidSqliteDriver(
        schema = NexusDatabase.Schema,
        context = app,
        name = databaseName,
        callback = object : AndroidSqliteDriver.Callback(NexusDatabase.Schema) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                super.onConfigure(db)
                db.setForeignKeyConstraintsEnabled(true)
            }
        },
    )
    try {
        // Android creates or migrates the database in one transaction at the first query, so a failure shows here.
        driver.executeQuery(null, "PRAGMA user_version", { QueryResult.Value(it.next().value) }, 0)
    } catch (failure: Exception) {
        driver.close()
        throw failure
    }
    val files = app.filesDir.toPath()
    return NexusCore(
        driver = driver,
        ioDispatcher = Dispatchers.IO,
        documentFiles = LocalDocumentFiles(files, MAX_DOCUMENT_BYTES) { parsePdf(it, app.cacheDir) },
        cardImages = LocalCardImages(files),
        scheduler = FsrsScheduler(),
        dayOf = ::localDay,
        aiTransport = null,
    )
}

private fun backUpBeforeMigration(file: File) {
    if (!file.exists()) return
    val supported = NexusDatabase.Schema.version
    val version = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
        // Moves recent changes from the write-ahead log into the file that is copied below.
        database.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        database.version.toLong()
    }
    if (version > supported) throw UnsupportedDatabaseVersionException(version, supported)
    if (version in 1 until supported) {
        file.copyTo(file.resolveSibling("${file.name}.v$version-${System.currentTimeMillis()}.bak"))
    }
}
