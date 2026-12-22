package app.nexus.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nexus.ui.language.LocalStrings

/** The sections on a phone, where a sidebar would take too much of the width. */
@Composable
internal fun BottomBar(destinations: List<Destination>, selected: Destination, onSelect: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(colors.surface).selectableGroup()) {
        destinations.forEach { destination ->
            val color = if (destination == selected) colors.primary else colors.onSurfaceVariant
            Column(
                modifier = Modifier
                    .weight(1f)
                    .selectable(destination == selected, role = Role.Tab, onClick = { onSelect(destination) })
                    .padding(vertical = 10.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(destination.icon, contentDescription = null, tint = color)
                Text(
                    text = LocalStrings.current.shortLabel(destination),
                    color = color,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
