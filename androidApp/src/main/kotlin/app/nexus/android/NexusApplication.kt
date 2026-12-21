package app.nexus.android

import android.app.Application
import app.nexus.core.NexusCore
import app.nexus.core.openNexusCore

class NexusApplication : Application() {
    /** Shared by every activity, so that rotating the screen does not reopen the database. */
    val core: NexusCore by lazy { openNexusCore(this) }
}
