package app.nexus.ui.learn

import app.nexus.core.ai.LessonGenerationService
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.lessons.LessonRepository
import app.nexus.core.progress.ProgressRepository
import kotlinx.coroutines.CoroutineScope

/** State of the Learn screen. [generator] is null where AI is not available. */
class LearnStore(
    lessons: LessonRepository,
    knowledge: KnowledgeRepository,
    documents: DocumentRepository,
    generator: LessonGenerationService?,
    internal val progress: ProgressRepository,
    scope: CoroutineScope,
) {
    internal val lessons = LessonsStore(lessons, knowledge, documents, generator, scope)
    internal val exams = ExamStore(lessons, knowledge, scope)
}
