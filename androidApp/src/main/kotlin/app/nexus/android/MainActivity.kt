package app.nexus.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.nexus.ui.NexusApp
import app.nexus.ui.StartFailure
import app.nexus.ui.language.Strings
import app.nexus.ui.language.languageOf
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val nexus get() = application as NexusApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // NEXUS is always dark, whatever the theme of the phone.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        val files = nexus.files.attachTo(this)
        // The chosen language is in the database, which a failed start cannot read.
        val systemStrings = Strings(languageOf(Locale.getDefault().language))
        setContent {
            when (val start = nexus.start) {
                Start.Opening -> Unit
                is Start.Failed -> StartFailure(systemStrings.databaseNotOpened("nexus.db", start.cause))
                is Start.Ready -> with(start.session) {
                    NexusApp(
                        language = language,
                        dashboard = core.dashboard,
                        knowledge = knowledge,
                        documents = documents,
                        study = study,
                        cards = cards,
                        learn = learn,
                        assistant = null,
                        files = files,
                    )
                }
            }
        }
    }

    /** Android may end the process at any time after this. */
    override fun onStop() {
        super.onStop()
        (nexus.start as? Start.Ready)?.let { ready -> nexus.scope.launch { ready.session.knowledge.flush() } }
    }
}
