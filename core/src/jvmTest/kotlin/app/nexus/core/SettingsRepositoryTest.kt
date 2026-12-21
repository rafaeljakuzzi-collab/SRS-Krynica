package app.nexus.core

import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalPathApi::class)
class SettingsRepositoryTest {
    private val directory: Path = createTempDirectory("nexus-settings")

    @AfterTest
    fun deleteFiles() = directory.deleteRecursively()

    @Test
    fun `keeps the last value after a restart`() = runBlocking {
        openNexusCore(directory.resolve("nexus.db")).use { core ->
            assertNull(core.settings.get("language"))
            core.settings.set("language", "en")
            core.settings.set("language", "pl")
        }

        openNexusCore(directory.resolve("nexus.db")).use { assertEquals("pl", it.settings.get("language")) }
    }
}
