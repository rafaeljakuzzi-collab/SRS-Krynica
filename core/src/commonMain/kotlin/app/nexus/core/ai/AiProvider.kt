package app.nexus.core.ai

import kotlinx.serialization.json.JsonObject

enum class AiRole { SYSTEM, USER, ASSISTANT }

data class AiMessage(val role: AiRole, val text: String)

/**
 * A program that runs AI models. [address] is where it listens, such as `http://localhost:11434`.
 * Every function throws a [app.nexus.core.ProblemException] when it fails.
 */
internal interface AiProvider {
    suspend fun models(address: String): List<String>

    /** With a [schema], the answer is asked to be JSON of that form. The caller must still check it. */
    suspend fun chat(address: String, model: String, messages: List<AiMessage>, schema: JsonObject? = null): String

    /** One vector for each text, in the same order. */
    suspend fun embed(address: String, model: String, texts: List<String>): List<FloatArray>
}

internal data class HttpReply(val status: Int, val body: String)

/** Sends a POST request when there is a [body][send], and a GET request otherwise. */
internal fun interface HttpTransport {
    suspend fun send(url: String, body: String?): HttpReply
}
