package app.nexus.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import app.nexus.ui.components.NexusIcons

/** [plannedPhase] is the roadmap phase that builds the section, or null once it exists. */
enum class Destination(
    val icon: ImageVector,
    val plannedPhase: Int?,
) {
    Dashboard(NexusIcons.Dashboard, null),
    KnowledgeBase(NexusIcons.Knowledge, null),
    Documents(NexusIcons.Document, null),
    Review(NexusIcons.Review, null),
    Assistant(NexusIcons.Assistant, null),
    Learn(NexusIcons.Learn, 6),
}
