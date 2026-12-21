package app.nexus.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.nexus.ui.NexusApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val nexus get() = application as NexusApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NexusApp(nexus.core.dashboard, nexus.knowledge, nexus.documents, nexus.study, nexus.cards, files = null)
        }
    }

    /** Android may end the process at any time after this. */
    override fun onStop() {
        super.onStop()
        nexus.scope.launch { nexus.knowledge.flush() }
    }
}
