package app.nexus.ui.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

internal object NexusIcons {
    val Dashboard = outline("Dashboard", "M4 4h7v7H4z M13 4h7v4h-7z M13 11h7v9h-7z M4 14h7v6H4z")
    val Knowledge = outline("Knowledge", "M12 6v14 M12 6C10 4.5 7 4 3 4v14c4 0 7 .5 9 2 2-1.5 5-2 9-2V4c-4 0-7 .5-9 2z")
    val Document = outline("Document", "M6 3h8l4 4v14H6z M14 3v4h4 M9 12h6 M9 16h6")
    val Review = outline("Review", "M8 7h12v13H8z M4 16V3h12")
    val Assistant = outline("Assistant", "M12 3l2 7 7 2-7 2-2 7-2-7-7-2 7-2z")
    val Learn = outline("Learn", "M2 9l10-5 10 5-10 5z M6 11.5V17c3.5 2.5 8.5 2.5 12 0v-5.5")

    private fun outline(name: String, path: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
