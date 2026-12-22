package app.nexus.core

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.nexus.core.database.NexusDatabase
import app.nexus.core.flashcards.FsrsScheduler
import kotlinx.coroutines.Dispatchers

/** Opens the app's private database. Android creates or migrates it in one transaction. */
fun openNexusCore(context: Context): NexusCore {
    val driver = AndroidSqliteDriver(
        schema = NexusDatabase.Schema,
        context = context.applicationContext,
        name = "nexus.db",
        callback = object : AndroidSqliteDriver.Callback(NexusDatabase.Schema) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                super.onConfigure(db)
                db.setForeignKeyConstraintsEnabled(true)
            }
        },
    )
    return NexusCore(
        driver = driver,
        ioDispatcher = Dispatchers.IO,
        documentFiles = null,
        cardImages = null,
        scheduler = FsrsScheduler(),
        dayOf = ::localDay,
        aiTransport = null,
    )
}
