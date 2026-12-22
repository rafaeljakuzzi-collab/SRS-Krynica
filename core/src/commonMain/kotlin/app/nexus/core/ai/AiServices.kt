package app.nexus.core.ai

import app.nexus.core.database.NexusDatabase
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.settings.SettingsRepository
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineDispatcher

/** Everything that needs an AI model. The rest of the app works without it. */
class AiServices internal constructor(
    database: NexusDatabase,
    ioDispatcher: CoroutineDispatcher,
    clock: Clock,
    settings: SettingsRepository,
    documents: DocumentRepository,
    transport: HttpTransport,
) {
    val manager = AiManager(settings, OpenAiProvider(transport))
    val assistant = AssistantService(
        ai = manager,
        retrieval = RetrievalService(
            database,
            ioDispatcher,
            manager,
            EmbeddingService(database, ioDispatcher, clock, manager),
        ),
    )
    val analysis = DocumentAnalysisService(manager, documents)
    val cards = CardGenerationService(manager, documents)
    val lessons = LessonGenerationService(manager, documents)
}
