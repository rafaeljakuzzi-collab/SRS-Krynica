package app.nexus.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import app.nexus.ui.components.NexusIcons

enum class Destination(val icon: ImageVector) {
    Dashboard(NexusIcons.Dashboard),
    KnowledgeBase(NexusIcons.Knowledge),
    Documents(NexusIcons.Document),
    Review(NexusIcons.Review),
    Assistant(NexusIcons.Assistant),
    Learn(NexusIcons.Learn),
}
