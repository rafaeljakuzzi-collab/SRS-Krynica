package app.nexus.ui

import app.nexus.core.NexusCore
import app.nexus.core.openNexusCore
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively

/** A real database in a temporary folder. */
internal class TemporaryCore : AutoCloseable {
    private val directory: Path = createTempDirectory("nexus-ui-test")
    val core: NexusCore = openNexusCore(directory.resolve("nexus.db"))

    @OptIn(ExperimentalPathApi::class)
    override fun close() {
        core.close()
        directory.deleteRecursively()
    }
}
