package app.nexus.desktop

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.nexus.core.openNexusCore
import app.nexus.ui.NexusApp
import java.awt.Dimension
import java.nio.file.Path
import javax.swing.JOptionPane
import kotlin.system.exitProcess

fun main() {
    val databaseFile = dataDirectory().resolve("nexus.db")
    val core = try {
        openNexusCore(databaseFile)
    } catch (failure: Exception) {
        failure.printStackTrace()
        JOptionPane.showMessageDialog(
            null,
            "NEXUS could not open its database at $databaseFile.\n${failure.message}",
            "NEXUS",
            JOptionPane.ERROR_MESSAGE,
        )
        exitProcess(1)
    }

    core.use {
        application(exitProcessOnExit = false) {
            Window(
                onCloseRequest = ::exitApplication,
                state = rememberWindowState(size = DpSize(1200.dp, 800.dp)),
                title = "NEXUS",
            ) {
                window.minimumSize = Dimension(480, 480)
                NexusApp(core.dashboard)
            }
        }
    }
    exitProcess(0)
}

/** NEXUS_DATA_DIR overrides the normal Windows location for application data. */
private fun dataDirectory(): Path {
    System.getenv("NEXUS_DATA_DIR")?.takeIf { it.isNotBlank() }?.let { return Path.of(it) }
    val localAppData = System.getenv("LOCALAPPDATA")
    return if (localAppData != null) Path.of(localAppData, "NEXUS") else Path.of(System.getProperty("user.home"), ".nexus")
}
