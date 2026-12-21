package app.nexus.ui.review

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import app.nexus.ui.PlatformFiles
import app.nexus.ui.language.LocalStrings
import kotlin.coroutines.cancellation.CancellationException

private sealed interface ImageState {
    data object Loading : ImageState
    data class Loaded(val bitmap: ImageBitmap) : ImageState
    data object Failed : ImageState
}

@Composable
internal fun CardImage(path: String, files: PlatformFiles?) {
    val state by produceState<ImageState>(ImageState.Loading, path, files) {
        value = when (files) {
            null -> ImageState.Failed
            else -> try {
                ImageState.Loaded(files.loadImage(path))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ImageState.Failed
            }
        }
    }
    when (val current = state) {
        ImageState.Loading -> Unit
        is ImageState.Loaded ->
            Image(current.bitmap, contentDescription = LocalStrings.current.cardImage, Modifier.fillMaxWidth().heightIn(max = 320.dp))
        ImageState.Failed -> Text(LocalStrings.current.imageNotShown, color = MaterialTheme.colorScheme.error)
    }
}
