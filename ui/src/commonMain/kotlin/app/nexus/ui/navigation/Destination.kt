package app.nexus.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import app.nexus.ui.components.NexusIcons

/** [plannedPhase] is the roadmap phase that builds the section, or null once it exists. */
enum class Destination(
    val label: String,
    val icon: ImageVector,
    val plannedPhase: Int?,
    val description: String,
) {
    Dashboard("Dashboard", NexusIcons.Dashboard, null, "Your learning at a glance."),
    KnowledgeBase("Knowledge base", NexusIcons.Knowledge, null, "Your subjects, topics, notes and tags."),
    Documents("Documents", NexusIcons.Document, null, "Your imported files."),
    Review("Review", NexusIcons.Review, null, "Flashcards scheduled with FSRS."),
    Assistant("AI assistant", NexusIcons.Assistant, 5, "Summaries, flashcards and quizzes from your local Ollama models."),
    Learn("Learn", NexusIcons.Learn, 6, "Interactive lessons, exercises and exams."),
}
