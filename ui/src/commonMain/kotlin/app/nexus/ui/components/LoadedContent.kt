package app.nexus.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.nexus.ui.language.LocalStrings
import kotlin.coroutines.cancellation.CancellationException

private sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Loaded<T>(val value: T) : LoadState<T>
    data class Failed(val cause: Throwable) : LoadState<Nothing>
}

/** Loads something each time it appears, and offers another try when that fails. */
@Composable
internal fun <T> LoadedContent(load: suspend () -> T, describeFailure: (Throwable) -> String, content: @Composable (T) -> Unit) {
    var state by remember { mutableStateOf<LoadState<T>>(LoadState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        state = try {
            LoadState.Loaded(load())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            LoadState.Failed(failure)
        }
    }

    when (val current = state) {
        LoadState.Loading -> Text(LocalStrings.current.loading, color = MaterialTheme.colorScheme.onSurfaceVariant)
        is LoadState.Loaded -> content(current.value)
        is LoadState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(describeFailure(current.cause), color = MaterialTheme.colorScheme.error)
            Button(onClick = { attempt++ }) { Text(LocalStrings.current.tryAgain) }
        }
    }
}
