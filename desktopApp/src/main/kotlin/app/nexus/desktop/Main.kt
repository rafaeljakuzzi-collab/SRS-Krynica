package app.nexus.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.nexus.core.openNexusCore
import app.nexus.ui.NexusApp
import app.nexus.ui.PlatformFiles
import app.nexus.ui.assistant.AssistantStore
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.language.LanguageStore
import app.nexus.ui.language.Strings
import app.nexus.ui.language.languageOf
import app.nexus.ui.learn.LearnStore
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.StudyStore
import java.awt.Desktop
import java.awt.Dimension
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.nio.file.Path
import java.util.Locale
import javax.swing.JOptionPane
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image

fun main() {
    val systemLanguage = Locale.getDefault().language
    val databaseFile = dataDirectory().resolve("nexus.db")
    // PDFBox saves a list of the installed fonts. Its default place is the user's home folder.
    System.setProperty("pdfbox.fontcache", databaseFile.parent.toString())
    val core = try {
        openNexusCore(databaseFile)
    } catch (failure: Exception) {
        failure.printStackTrace()
        JOptionPane.showMessageDialog(
            null,
            Strings(languageOf(systemLanguage)).databaseNotOpened("$databaseFile", failure),
            "NEXUS",
            JOptionPane.ERROR_MESSAGE,
        )
        exitProcess(1)
    }

    core.use {
        val scope = MainScope()
        val language = LanguageStore(core.settings, scope, systemLanguage)
        val knowledge = KnowledgeStore(core.knowledge, scope)
        val documents = DocumentsStore(core.documents, core.knowledge, scope)
        val study = StudyStore(core.flashcards, scope)
        val cards = CardsStore(core.flashcards, core.knowledge, scope)
        val learn = LearnStore(core.lessons, core.knowledge, core.documents, core.ai?.lessons, core.progress, scope)
        val assistant = core.ai?.let { AssistantStore(it, core.documents, core.knowledge, core.flashcards, scope) }
        application(exitProcessOnExit = false) {
            Window(
                onCloseRequest = {
                    scope.launch {
                        if (knowledge.flush() || confirmClosingUnsaved(language.strings, knowledge.error)) exitApplication()
                    }
                },
                state = rememberWindowState(size = DpSize(1200.dp, 800.dp)),
                title = "NEXUS",
            ) {
                window.minimumSize = Dimension(480, 480)
                val files = remember {
                    PlatformFiles(
                        pickDocuments = { title, onPicked -> pickDocuments(window, title, onPicked) },
                        open = { Desktop.getDesktop().open(File(it)) },
                        pickImage = { title, onPicked -> pickImage(window, title, onPicked) },
                        loadImage = ::loadImage,
                    )
                }
                NexusApp(language, core.dashboard, knowledge, documents, study, cards, learn, assistant, files)
            }
        }
        scope.cancel()
    }
    exitProcess(0)
}

private fun pickDocuments(window: Frame, title: String, onPicked: (List<String>) -> Unit) {
    val dialog = FileDialog(window, title, FileDialog.LOAD)
    dialog.isMultipleMode = true
    // On Windows, a pattern in the name field works as the file filter.
    dialog.file = "*.pdf;*.docx;*.txt;*.md;*.markdown"
    dialog.isVisible = true
    if (dialog.files.isNotEmpty()) onPicked(dialog.files.map { it.absolutePath })
}

private fun pickImage(window: Frame, title: String, onPicked: (String) -> Unit) {
    val dialog = FileDialog(window, title, FileDialog.LOAD)
    dialog.file = "*.png;*.jpg;*.jpeg;*.webp;*.gif;*.bmp"
    dialog.isVisible = true
    dialog.files.firstOrNull()?.let { onPicked(it.absolutePath) }
}

private suspend fun loadImage(path: String): ImageBitmap = withContext(Dispatchers.IO) {
    Image.makeFromEncoded(File(path).readBytes()).toComposeImageBitmap()
}

private fun confirmClosingUnsaved(strings: Strings, reason: Throwable?): Boolean {
    // The standard Yes and No buttons have no Polish version.
    val options = arrayOf(strings.closeAnyway, strings.cancel)
    val answer = JOptionPane.showOptionDialog(
        null,
        strings.closeUnsaved(reason),
        "NEXUS",
        JOptionPane.DEFAULT_OPTION,
        JOptionPane.WARNING_MESSAGE,
        null,
        options,
        strings.cancel,
    )
    return answer == options.indexOf(strings.closeAnyway)
}

/** NEXUS_DATA_DIR overrides the normal Windows location for application data. */
private fun dataDirectory(): Path {
    System.getenv("NEXUS_DATA_DIR")?.takeIf { it.isNotBlank() }?.let { return Path.of(it) }
    val localAppData = System.getenv("LOCALAPPDATA")
    return if (localAppData != null) Path.of(localAppData, "NEXUS") else Path.of(System.getProperty("user.home"), ".nexus")
}
