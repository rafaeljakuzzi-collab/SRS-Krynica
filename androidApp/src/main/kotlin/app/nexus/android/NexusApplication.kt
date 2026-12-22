package app.nexus.android

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.NexusCore
import app.nexus.core.openNexusCore
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.language.LanguageStore
import app.nexus.ui.learn.LearnStore
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.StudyStore
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Holds what every activity shares, so that rotating the screen keeps the database and the open note. */
class NexusApplication : Application() {
    val scope: CoroutineScope = MainScope()
    val files: AndroidFiles by lazy { AndroidFiles(this, scope) }

    var start by mutableStateOf<Start>(Start.Opening)
        private set

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            start = try {
                Start.Ready(Session(withContext(Dispatchers.IO) { openNexusCore(this@NexusApplication) }, scope))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e("NEXUS", "The database could not be opened", failure)
                Start.Failed(failure)
            }
        }
    }
}

sealed interface Start {
    data object Opening : Start
    data class Ready(val session: Session) : Start
    data class Failed(val cause: Exception) : Start
}

/** The open database and the state of each screen. */
class Session(val core: NexusCore, scope: CoroutineScope) {
    val language = LanguageStore(core.settings, scope, Locale.getDefault().language)
    val knowledge = KnowledgeStore(core.knowledge, scope)
    val documents = DocumentsStore(core.documents, core.knowledge, scope)
    val study = StudyStore(core.flashcards, scope)
    val cards = CardsStore(core.flashcards, core.knowledge, scope)
    val learn = LearnStore(core.lessons, core.knowledge, core.documents, core.ai?.lessons, core.progress, scope)
}
