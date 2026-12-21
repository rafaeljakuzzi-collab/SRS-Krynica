package app.nexus.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Runs the actions of a screen one after another and remembers the last failure for the user. */
internal class ActionQueue(private val scope: CoroutineScope, private val reload: suspend () -> Unit) {
    var error by mutableStateOf<String?>(null)
        private set

    private val mutex = Mutex()

    /** Runs [action] and then reloads what the screen shows, also when the action failed. */
    fun launch(action: suspend () -> Unit): Job = scope.launch {
        mutex.withLock {
            reportingErrors(action)
            reportingErrors(reload)
        }
    }

    /** Returns false when [action] failed. */
    suspend fun run(action: suspend () -> Unit): Boolean = mutex.withLock { reportingErrors(action) }

    fun dismissError() {
        error = null
    }

    private suspend fun reportingErrors(action: suspend () -> Unit): Boolean = try {
        action()
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        error = failure.message ?: failure.toString()
        false
    }
}
