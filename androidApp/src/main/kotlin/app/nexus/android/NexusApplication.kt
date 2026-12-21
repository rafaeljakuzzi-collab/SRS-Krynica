package app.nexus.android

import android.app.Application
import app.nexus.core.NexusCore
import app.nexus.core.openNexusCore
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.StudyStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope

/** Holds what every activity shares, so that rotating the screen keeps the database and the open note. */
class NexusApplication : Application() {
    val scope: CoroutineScope = MainScope()
    val core: NexusCore by lazy { openNexusCore(this) }
    val knowledge: KnowledgeStore by lazy { KnowledgeStore(core.knowledge, scope) }
    val documents: DocumentsStore by lazy { DocumentsStore(core.documents, core.knowledge, scope) }
    val study: StudyStore by lazy { StudyStore(core.flashcards, scope) }
    val cards: CardsStore by lazy { CardsStore(core.flashcards, core.knowledge, scope) }
}
