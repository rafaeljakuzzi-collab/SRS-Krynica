package app.nexus.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector

/** [plannedPhase] is the roadmap phase that builds the section, or null once it exists. */
enum class Destination(
    val label: String,
    val icon: ImageVector,
    val plannedPhase: Int?,
    val description: String,
) {
    Dashboard("Dashboard", NexusIcons.Dashboard, null, "Your learning at a glance."),
    KnowledgeBase("Knowledge base", NexusIcons.Knowledge, 2, "Subjects, topics, notes and the links between concepts."),
    Documents("Documents", NexusIcons.Document, 3, "Import PDF, DOCX, Markdown and text files, and search them."),
    Review("Review", NexusIcons.Review, 4, "Flashcards scheduled with FSRS."),
    Assistant("AI assistant", NexusIcons.Assistant, 5, "Summaries, flashcards and quizzes from your local Ollama models."),
    Learn("Learn", NexusIcons.Learn, 6, "Interactive lessons, exercises and exams."),
}
