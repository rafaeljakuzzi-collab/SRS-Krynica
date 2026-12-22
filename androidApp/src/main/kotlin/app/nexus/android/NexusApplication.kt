package app.nexus.android

import android.app.Application
import app.nexus.core.NexusCore
import app.nexus.core.openNexusCore
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.language.LanguageStore
import app.nexus.ui.learn.LearnStore
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.StudyStore
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope

/** Holds what every activity shares, so that rotating the screen keeps the database and the open note. */
class NexusApplication : Application() {
    val scope: CoroutineScope = MainScope()
    val core: NexusCore by lazy { openNexusCore(this) }
    val language: LanguageStore by lazy { LanguageStore(core.settings, scope, Locale.getDefault().language) }
    val knowledge: KnowledgeStore by lazy { KnowledgeStore(core.knowledge, scope) }
    val documents: DocumentsStore by lazy { DocumentsStore(core.documents, core.knowledge, scope) }
    val study: StudyStore by lazy { StudyStore(core.flashcards, scope) }
    val cards: CardsStore by lazy { CardsStore(core.flashcards, core.knowledge, scope) }
    val learn: LearnStore by lazy {
        LearnStore(core.lessons, core.knowledge, core.documents, core.ai?.lessons, core.progress, scope)
    }
}
