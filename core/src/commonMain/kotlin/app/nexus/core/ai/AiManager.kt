package app.nexus.core.ai

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.settings.SettingsRepository
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

private const val ADDRESS = "ai.address"
private const val CHAT_MODEL = "ai.chat_model"
private const val EMBEDDING_MODEL = "ai.embedding_model"
private const val ATTEMPTS = 2

/** The address where Ollama listens unless it is configured otherwise. */
const val OLLAMA_ADDRESS = "http://localhost:11434"

/** The address where LM Studio listens unless it is configured otherwise. */
const val LM_STUDIO_ADDRESS = "http://localhost:1234"

/** Without an [embeddingModel], documents are searched by word only. */
data class AiSettings(
    val address: String = OLLAMA_ADDRESS,
    val chatModel: String? = null,
    val embeddingModel: String? = null,
) {
    /** False when documents and questions would leave this computer. */
    val staysOnThisComputer: Boolean
        get() = Address.matchEntire(address.trim())?.groupValues?.get(2)?.lowercase() in LocalHosts
}

/** Knows which program and models the user chose, and sends every request there. */
class AiManager internal constructor(private val settings: SettingsRepository, private val provider: AiProvider) {
    suspend fun settings() = AiSettings(
        address = settings.get(ADDRESS) ?: OLLAMA_ADDRESS,
        chatModel = settings.get(CHAT_MODEL)?.ifEmpty { null },
        embeddingModel = settings.get(EMBEDDING_MODEL)?.ifEmpty { null },
    )

    suspend fun save(new: AiSettings) {
        settings.set(ADDRESS, normalized(new.address))
        settings.set(CHAT_MODEL, new.chatModel.orEmpty())
        settings.set(EMBEDDING_MODEL, new.embeddingModel.orEmpty())
    }

    /** The names of the models that the program at [address] offers. */
    suspend fun models(address: String): List<String> = provider.models(normalized(address))

    internal suspend fun chat(messages: List<AiMessage>): String = chat(messages, schema = null)

    /** Asks again when [read] cannot use the answer. [read] throws [IllegalArgumentException] or returns null for that. */
    internal suspend fun <T : Any> chatJson(
        messages: List<AiMessage>,
        schema: JsonObject,
        read: (JsonObject) -> T?,
    ): T {
        repeat(ATTEMPTS) {
            try {
                val answer = chat(messages, schema)
                // Models that ignore the schema like to wrap the JSON in a sentence or a code block.
                val json = answer.substring(answer.indexOf('{').coerceAtLeast(0), answer.lastIndexOf('}') + 1)
                read(Json.parseToJsonElement(json).jsonObject)?.let { return it }
            } catch (problem: ProblemException) {
                if (problem.problem != Problem.AI_ANSWER_UNUSABLE) throw problem
            } catch (_: IllegalArgumentException) {
                // The next attempt may be better. After the last one, the user is told.
            } catch (_: IndexOutOfBoundsException) {
                // As above: the braces came in the wrong order.
            }
        }
        throw ProblemException(Problem.AI_ANSWER_UNUSABLE)
    }

    internal suspend fun embed(model: String, texts: List<String>): List<FloatArray> =
        provider.embed(settings().address, model, texts)

    private suspend fun chat(messages: List<AiMessage>, schema: JsonObject?): String {
        val chosen = settings()
        val model = chosen.chatModel ?: throw ProblemException(Problem.AI_MODEL_NOT_CHOSEN)
        return provider.chat(chosen.address, model, messages, schema)
    }
}

private val Address = Regex("(?:(https?)://)?(\\[[0-9a-fA-F:]+]|[\\w.-]+)(:\\d{1,5})?(?:/v1)?/?")
private val LocalHosts = setOf("localhost", "127.0.0.1", "[::1]")

private fun normalized(address: String): String {
    val (scheme, host, port) = Address.matchEntire(address.trim())?.destructured
        ?: throw ProblemException(Problem.AI_ADDRESS_INVALID)
    return "${scheme.ifEmpty { "http" }}://$host$port"
}
